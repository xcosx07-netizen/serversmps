package me.alzubairking.pinkshop;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The only class that touches the Vault API. It is only ever used when the Vault plugin
 * is installed, so the server never tries to load it otherwise.
 */
final class VaultHook {
    private VaultHook() {}

    private static Economy get(JavaPlugin plugin) {
        RegisteredServiceProvider<Economy> rsp = plugin.getServer().getServicesManager().getRegistration(Economy.class);
        return rsp == null ? null : rsp.getProvider();
    }

    static boolean available(JavaPlugin plugin) {
        return get(plugin) != null;
    }

    static double balance(JavaPlugin plugin, OfflinePlayer p) {
        Economy eco = get(plugin);
        return eco == null ? 0 : eco.getBalance(p);
    }

    static boolean withdraw(JavaPlugin plugin, OfflinePlayer p, double amount) {
        Economy eco = get(plugin);
        return eco != null && eco.has(p, amount) && eco.withdrawPlayer(p, amount).transactionSuccess();
    }

    static boolean deposit(JavaPlugin plugin, OfflinePlayer p, double amount) {
        Economy eco = get(plugin);
        return eco != null && eco.depositPlayer(p, amount).transactionSuccess();
    }
}
