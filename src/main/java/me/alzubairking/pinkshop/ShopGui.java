package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** The pink /shop: categories -> items -> amount -> confirm. */
public class ShopGui {
    private final PinkShop plugin;
    private final Money money;

    public ShopGui(PinkShop plugin, Money money) {
        this.plugin = plugin;
        this.money = money;
    }

    public void open(Player p) {
        Gui.Menu m = Gui.menu("SHOP", 3);
        ConfigurationSection cats = plugin.getConfig().getConfigurationSection("categories");
        if (cats == null) {
            Util.error(p, "The shop has no categories yet.");
            return;
        }
        int slot = 10;
        for (String name : cats.getKeys(false)) {
            if (slot > 16) break;
            Material icon = Material.matchMaterial(cats.getString(name + ".icon", "CHEST"));
            Gui.button(m, slot, Gui.item(icon == null ? Material.CHEST : icon, name), () -> openCategory(p, name));
            slot += 2;
        }
        p.openInventory(m.inv);
    }

    private void openCategory(Player p, String name) {
        Gui.Menu m = Gui.menu("SHOP - " + name, 3);
        ConfigurationSection items = plugin.getConfig().getConfigurationSection("categories." + name + ".items");
        int slot = 9;
        if (items != null) {
            for (String key : items.getKeys(false)) {
                if (slot > 17) break;
                Material type = Material.matchMaterial(key);
                if (type == null) continue;
                double price = items.getDouble(key);
                Gui.button(m, slot++, Gui.item(type, Gui.pretty(type), "Price: " + money.format(price)),
                        () -> openBuy(p, name, type, price, 1));
            }
        }
        Gui.button(m, 22, Gui.item(Material.ARROW, "Back"), () -> open(p));
        p.openInventory(m.inv);
    }

    private void openBuy(Player p, String category, Material type, double price, int amount) {
        Gui.Menu m = Gui.menu("BUY " + Gui.pretty(type), 3);
        int max = type.getMaxStackSize();
        ItemStack shown = Gui.item(type, Gui.pretty(type), "Amount: " + amount,
                "Total: " + money.format(Util.round2(price * amount)));
        shown.setAmount(amount);
        m.inv.setItem(13, shown);
        int[][] steps = {{10, -10}, {11, -1}, {15, 1}, {16, 10}};
        for (int[] s : steps) {
            int next = Math.max(1, Math.min(max, amount + s[1]));
            Material color = s[1] < 0 ? Material.RED_DYE : Material.LIME_DYE;
            Gui.button(m, s[0], Gui.item(color, (s[1] > 0 ? "+" : "") + s[1]),
                    () -> openBuy(p, category, type, price, next));
        }
        Gui.button(m, 21, Gui.item(Material.BARRIER, "Cancel"), () -> openCategory(p, category));
        Gui.button(m, 23, Gui.item(Material.PINK_CONCRETE, "Confirm"), () -> buy(p, type, price, amount));
        p.openInventory(m.inv);
    }

    private void buy(Player p, Material type, double price, int amount) {
        if (p.getInventory().firstEmpty() == -1) {
            Util.error(p, "Your inventory is full.");
            return;
        }
        double total = Util.round2(price * amount);
        if (!money.withdraw(p, total)) {
            Util.error(p, "Not enough money.");
            return;
        }
        p.getInventory().addItem(new ItemStack(type, amount));
        p.sendMessage(Component.text("Bought " + amount + " " + Gui.pretty(type) + " for " + money.format(total), Gui.PINK));
    }
}
