package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** /sell - drop items in a menu to sell them, or /sell hand. */
public class SellManager implements Listener {
    public static final class SellHolder implements InventoryHolder {
        public Inventory inv;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final PinkShop plugin;
    private final Money money;
    private final Map<Material, Double> prices = new EnumMap<>(Material.class);

    public SellManager(PinkShop plugin, Money money) {
        this.plugin = plugin;
        this.money = money;
        reload();
    }

    /** Sell prices = explicit sell-prices entries, otherwise shop price x sell.shop-ratio. */
    public void reload() {
        prices.clear();
        FileConfiguration cfg = plugin.getConfig();
        double ratio = cfg.getDouble("sell.shop-ratio", 0.5);
        ConfigurationSection cats = cfg.getConfigurationSection("categories");
        if (cats != null) {
            for (String cat : cats.getKeys(false)) {
                ConfigurationSection items = cats.getConfigurationSection(cat + ".items");
                if (items == null) continue;
                for (String key : items.getKeys(false)) {
                    Material m = Material.matchMaterial(key);
                    if (m != null) prices.put(m, Util.round2(items.getDouble(key) * ratio));
                }
            }
        }
        ConfigurationSection custom = cfg.getConfigurationSection("sell-prices");
        if (custom != null) {
            for (String key : custom.getKeys(false)) {
                Material m = Material.matchMaterial(key);
                if (m != null) prices.put(m, custom.getDouble(key));
            }
        }
    }

    public void open(Player p) {
        SellHolder h = new SellHolder();
        h.inv = Bukkit.createInventory(h, 54, Component.text("SELL - put items here", Gui.PINK, TextDecoration.BOLD));
        p.openInventory(h.inv);
        Util.info(p, "Put the items you want to sell in the menu, then close it.");
    }

    public void sellHand(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) {
            Util.error(p, "Hold the item you want to sell.");
            return;
        }
        Double price = hand.hasItemMeta() ? null : prices.get(hand.getType());
        if (price == null) {
            Util.error(p, "That item can't be sold.");
            return;
        }
        double total = Util.round2(price * hand.getAmount());
        int amount = hand.getAmount();
        p.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        money.deposit(p, total);
        Util.info(p, "Sold " + amount + "x " + Gui.pretty(hand.getType()) + " for " + money.format(total) + ".");
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof SellHolder h)) return;
        if (!(e.getPlayer() instanceof Player p)) return;
        double total = 0;
        int count = 0;
        List<ItemStack> back = new ArrayList<>();
        for (ItemStack it : h.inv.getContents()) {
            if (it == null || it.getType().isAir()) continue;
            Double price = it.hasItemMeta() ? null : prices.get(it.getType());
            if (price == null) {
                back.add(it);
            } else {
                total += price * it.getAmount();
                count += it.getAmount();
            }
        }
        h.inv.clear();
        for (ItemStack it : back) {
            Map<Integer, ItemStack> left = p.getInventory().addItem(it);
            for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
        }
        if (count > 0) {
            total = Util.round2(total);
            money.deposit(p, total);
            Util.info(p, "Sold " + count + " item(s) for " + money.format(total) + ".");
        }
        if (!back.isEmpty()) Util.error(p, "Some items can't be sold and were returned to you.");
    }
}
