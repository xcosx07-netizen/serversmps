package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /ah - player auction house with sell, search, buy, cancel, expiry and a stash for returned items. */
public class AuctionHouse {
    private static final String[] SORTS = {"Price: low to high", "Price: high to low", "Newest first"};

    private static final class Listing {
        final int id;
        final UUID seller;
        final String sellerName;
        final double price;
        final ItemStack item;
        final long created;

        Listing(int id, UUID seller, String sellerName, double price, ItemStack item, long created) {
            this.id = id;
            this.seller = seller;
            this.sellerName = sellerName;
            this.price = price;
            this.item = item;
            this.created = created;
        }
    }

    private final PinkShop plugin;
    private final Money money;
    private final Store store;
    private final List<Listing> listings = new ArrayList<>();
    private final Map<UUID, List<ItemStack>> stash = new HashMap<>();
    private final Map<UUID, Integer> sortMode = new HashMap<>();
    private int nextId = 1;

    public AuctionHouse(PinkShop plugin, Money money) {
        this.plugin = plugin;
        this.money = money;
        this.store = new Store(plugin, "auction.yml");
        load();
    }

    // ---------------------------------------------------------------- storage

    private void load() {
        YamlConfiguration y = store.yaml;
        nextId = y.getInt("next-id", 1);
        ConfigurationSection sec = y.getConfigurationSection("listings");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    ConfigurationSection l = sec.getConfigurationSection(key);
                    if (l == null) continue;
                    ItemStack item = l.getItemStack("item");
                    if (item == null) continue;
                    listings.add(new Listing(Integer.parseInt(key), UUID.fromString(l.getString("seller", "")),
                            l.getString("name", "?"), l.getDouble("price"), item, l.getLong("created")));
                } catch (IllegalArgumentException ignored) {
                    // skip broken entry
                }
            }
        }
        ConfigurationSection st = y.getConfigurationSection("stash");
        if (st != null) {
            for (String key : st.getKeys(false)) {
                try {
                    UUID id = UUID.fromString(key);
                    List<ItemStack> items = new ArrayList<>();
                    for (Object o : st.getList(key, new ArrayList<>())) {
                        if (o instanceof ItemStack is) items.add(is);
                    }
                    if (!items.isEmpty()) stash.put(id, items);
                } catch (IllegalArgumentException ignored) {
                    // skip broken entry
                }
            }
        }
    }

    public void save() {
        YamlConfiguration y = store.yaml;
        y.set("next-id", nextId);
        y.set("listings", null);
        for (Listing l : listings) {
            String p = "listings." + l.id;
            y.set(p + ".seller", l.seller.toString());
            y.set(p + ".name", l.sellerName);
            y.set(p + ".price", l.price);
            y.set(p + ".created", l.created);
            y.set(p + ".item", l.item);
        }
        y.set("stash", null);
        for (Map.Entry<UUID, List<ItemStack>> e : stash.entrySet()) {
            if (!e.getValue().isEmpty()) y.set("stash." + e.getKey(), e.getValue());
        }
        store.save();
    }

    // ---------------------------------------------------------------- actions

    public void sell(Player p, double price) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Util.error(p, "Hold the item you want to sell in your hand.");
            return;
        }
        double min = plugin.getConfig().getDouble("ah.min-price", 1);
        double max = plugin.getConfig().getDouble("ah.max-price", 1_000_000_000_000.0);
        if (price < min) {
            Util.error(p, "The minimum price is " + money.format(min) + ".");
            return;
        }
        if (price > max) {
            Util.error(p, "The maximum price is " + money.format(max) + ".");
            return;
        }
        int maxListings = plugin.getConfig().getInt("ah.max-listings", 10);
        long mine = listings.stream().filter(l -> l.seller.equals(p.getUniqueId())).count();
        if (mine >= maxListings && !p.hasPermission("pinkshop.ah.unlimited")) {
            Util.error(p, "You can only have " + maxListings + " listings at once.");
            return;
        }
        ItemStack copy = hand.clone();
        p.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        listings.add(new Listing(nextId++, p.getUniqueId(), p.getName(), price, copy, System.currentTimeMillis()));
        save();
        Util.info(p, "Listed " + copy.getAmount() + "x " + Gui.pretty(copy.getType()) + " for " + money.format(price) + ".");
    }

    public void search(Player p, String text) {
        List<Listing> matches = visible(text, false, p);
        if (matches.isEmpty()) {
            Util.error(p, "No listings found for \"" + text + "\".");
            return;
        }
        open(p, text, false, 0);
    }

    private void buy(Player p, Listing l) {
        if (!listings.contains(l)) {
            Util.error(p, "That listing is no longer available.");
            return;
        }
        if (l.seller.equals(p.getUniqueId())) {
            cancel(p, l);
            return;
        }
        if (p.getInventory().firstEmpty() == -1) {
            Util.error(p, "Your inventory is full.");
            return;
        }
        if (!money.withdraw(p, l.price)) {
            Util.error(p, "Not enough money.");
            return;
        }
        double tax = plugin.getConfig().getDouble("ah.tax-percent", 0);
        double payout = Util.round2(l.price * (1 - tax / 100.0));
        OfflinePlayer seller = Bukkit.getOfflinePlayer(l.seller);
        money.deposit(seller, payout);
        listings.remove(l);
        p.getInventory().addItem(l.item.clone());
        save();
        String what = l.item.getAmount() + "x " + Gui.pretty(l.item.getType());
        Util.info(p, "Bought " + what + " for " + money.format(l.price) + ".");
        Player online = Bukkit.getPlayer(l.seller);
        if (online != null) {
            Util.info(online, p.getName() + " bought your " + what + " for " + money.format(payout) + ".");
        }
    }

    private void cancel(Player p, Listing l) {
        if (!listings.remove(l)) {
            Util.error(p, "That listing is no longer available.");
            return;
        }
        if (p.getInventory().firstEmpty() != -1) {
            p.getInventory().addItem(l.item.clone());
            Util.info(p, "Listing cancelled, item returned.");
        } else {
            stash.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(l.item.clone());
            Util.info(p, "Listing cancelled. Your inventory is full, use /ah claim to collect the item.");
        }
        save();
    }

    public void claim(Player p) {
        List<ItemStack> items = stash.get(p.getUniqueId());
        if (items == null || items.isEmpty()) {
            Util.error(p, "You have nothing to claim.");
            return;
        }
        int given = 0;
        Iterator<ItemStack> it = items.iterator();
        while (it.hasNext()) {
            if (p.getInventory().firstEmpty() == -1) break;
            p.getInventory().addItem(it.next().clone());
            it.remove();
            given++;
        }
        if (items.isEmpty()) stash.remove(p.getUniqueId());
        save();
        if (given > 0) Util.info(p, "Claimed " + given + " item stack(s).");
        if (stash.containsKey(p.getUniqueId())) {
            Util.error(p, "Your inventory is full, some items are still waiting. Use /ah claim again.");
        }
    }

    public void notifyStash(Player p) {
        List<ItemStack> items = stash.get(p.getUniqueId());
        if (items != null && !items.isEmpty()) {
            Util.info(p, "You have " + items.size() + " item stack(s) waiting. Use /ah claim to collect them.");
        }
    }

    public void expireOld() {
        long hours = plugin.getConfig().getLong("ah.expire-hours", 48);
        if (hours <= 0) return;
        long cutoff = System.currentTimeMillis() - hours * 3_600_000L;
        boolean changed = false;
        Iterator<Listing> it = listings.iterator();
        while (it.hasNext()) {
            Listing l = it.next();
            if (l.created < cutoff) {
                it.remove();
                stash.computeIfAbsent(l.seller, k -> new ArrayList<>()).add(l.item.clone());
                changed = true;
                Player online = Bukkit.getPlayer(l.seller);
                if (online != null) Util.info(online, "One of your listings expired. Use /ah claim to collect it.");
            }
        }
        if (changed) save();
    }

    // ---------------------------------------------------------------- menus

    private List<Listing> visible(String filter, boolean mineOnly, Player p) {
        String f = filter == null ? "" : filter.toLowerCase(Locale.ROOT).trim().replace(' ', '_');
        List<Listing> out = new ArrayList<>();
        for (Listing l : listings) {
            if (mineOnly && !l.seller.equals(p.getUniqueId())) continue;
            if (!f.isEmpty() && !l.item.getType().name().toLowerCase(Locale.ROOT).contains(f)) continue;
            out.add(l);
        }
        int mode = sortMode.getOrDefault(p.getUniqueId(), 0);
        if (mode == 0) out.sort(Comparator.comparingDouble((Listing l) -> l.price));
        else if (mode == 1) out.sort(Comparator.comparingDouble((Listing l) -> l.price).reversed());
        else out.sort(Comparator.comparingLong((Listing l) -> l.created).reversed());
        return out;
    }

    public void open(Player p, String filter, boolean mineOnly, int page) {
        List<Listing> view = visible(filter, mineOnly, p);
        int pages = Math.max(1, (view.size() + 44) / 45);
        int pg = Math.max(0, Math.min(page, pages - 1));
        String title = (mineOnly ? "MY LISTINGS" : "AUCTION HOUSE")
                + (filter == null || filter.isEmpty() ? "" : " - " + filter)
                + " (" + (pg + 1) + "/" + pages + ")";
        Gui.Menu m = Gui.menu(title, 6);
        for (int i = 0; i < 45; i++) m.inv.setItem(i, null);

        int start = pg * 45;
        for (int i = 0; i < 45 && start + i < view.size(); i++) {
            Listing l = view.get(start + i);
            boolean own = l.seller.equals(p.getUniqueId());
            Gui.button(m, i, listingIcon(l, own), () -> {
                if (own) {
                    cancel(p, l);
                    open(p, filter, mineOnly, pg);
                } else {
                    openConfirm(p, l, filter, mineOnly, pg);
                }
            });
        }

        if (pg > 0) {
            Gui.button(m, 45, Gui.item(Material.ARROW, "Previous page"), () -> open(p, filter, mineOnly, pg - 1));
        }
        int mode = sortMode.getOrDefault(p.getUniqueId(), 0);
        Gui.button(m, 48, Gui.item(Material.HOPPER, "Sort", "Now: " + SORTS[mode], "Click to change"), () -> {
            sortMode.put(p.getUniqueId(), (mode + 1) % SORTS.length);
            open(p, filter, mineOnly, 0);
        });
        m.inv.setItem(49, Gui.item(Material.PAPER, "Page " + (pg + 1) + "/" + pages, view.size() + " listing(s)"));
        Gui.button(m, 50, Gui.item(Material.CHEST, mineOnly ? "All listings" : "My listings"),
                () -> open(p, filter, !mineOnly, 0));
        if (pg < pages - 1) {
            Gui.button(m, 53, Gui.item(Material.ARROW, "Next page"), () -> open(p, filter, mineOnly, pg + 1));
        }
        p.openInventory(m.inv);
    }

    private ItemStack listingIcon(Listing l, boolean own) {
        ItemStack icon = l.item.clone();
        ItemMeta meta = icon.getItemMeta();
        List<Component> lore = new ArrayList<>();
        if (meta != null && meta.hasLore() && meta.lore() != null) lore.addAll(meta.lore());
        lore.add(Component.empty());
        lore.add(Gui.line("Price: " + money.format(l.price), Gui.PINK));
        lore.add(Gui.line("Seller: " + l.sellerName, NamedTextColor.WHITE));
        lore.add(Gui.line(own ? "Click to cancel your listing" : "Click to buy", NamedTextColor.GRAY));
        if (meta != null) {
            meta.lore(lore);
            icon.setItemMeta(meta);
        }
        return icon;
    }

    private void openConfirm(Player p, Listing l, String filter, boolean mineOnly, int pg) {
        Gui.Menu m = Gui.menu("CONFIRM PURCHASE", 3);
        ItemStack icon = listingIcon(l, false);
        m.inv.setItem(13, icon);
        Gui.button(m, 11, Gui.item(Material.BARRIER, "Cancel"), () -> open(p, filter, mineOnly, pg));
        Gui.button(m, 15, Gui.item(Material.PINK_CONCRETE, "Confirm", "Pay " + money.format(l.price)), () -> {
            buy(p, l);
            open(p, filter, mineOnly, pg);
        });
        p.openInventory(m.inv);
    }
}
