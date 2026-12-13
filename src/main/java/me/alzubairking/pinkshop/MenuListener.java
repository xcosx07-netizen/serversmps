package me.alzubairking.pinkshop;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class MenuListener implements Listener {
    private final PinkShop plugin;

    public MenuListener(PinkShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Gui.Menu m)) return;
        e.setCancelled(true);
        Runnable action = m.buttons.get(e.getRawSlot());
        if (action == null) return;
        // ignore extra clicks that arrive before the first one has been handled (prevents double buys)
        if (m.clicked) return;
        m.clicked = true;
        // run next tick: opening inventories inside a click event is unsafe
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                action.run();
            } finally {
                m.clicked = false;
            }
        });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Gui.Menu) e.setCancelled(true);
    }
}
