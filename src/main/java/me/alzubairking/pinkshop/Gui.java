package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Shared helpers for the pink chest menus. */
public final class Gui {
    public static final TextColor PINK = TextColor.color(0xFF69B4);

    private Gui() {}

    public static final class Menu implements InventoryHolder {
        public final Map<Integer, Runnable> buttons = new HashMap<>();
        public Inventory inv;
        public volatile boolean clicked;

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    public static Menu menu(String title, int rows) {
        Menu m = new Menu();
        m.inv = Bukkit.createInventory(m, rows * 9, Component.text(title, PINK, TextDecoration.BOLD));
        ItemStack pane = item(Material.PINK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < rows * 9; i++) m.inv.setItem(i, pane);
        return m;
    }

    public static ItemStack item(Material type, String name, String... lore) {
        ItemStack stack = new ItemStack(type);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Component.text(name, PINK).decoration(TextDecoration.ITALIC, false));
        List<Component> lines = new ArrayList<>();
        for (String l : lore) {
            lines.add(Component.text(l, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lines);
        stack.setItemMeta(meta);
        return stack;
    }

    public static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static void button(Menu m, int slot, ItemStack icon, Runnable action) {
        m.inv.setItem(slot, icon);
        m.buttons.put(slot, action);
    }

    public static String pretty(Material type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
