package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class Listeners implements Listener {
    private final PinkShop plugin;

    public Listeners(PinkShop plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.auction().notifyStash(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.teleports().clear(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) return;
        double amount = plugin.bounties().take(victim.getUniqueId());
        if (amount <= 0) return;
        plugin.money().deposit(killer, amount);
        Bukkit.broadcast(Component.text(killer.getName() + " claimed the " + plugin.money().format(amount)
                + " bounty on " + victim.getName() + "!", Gui.PINK));
    }
}
