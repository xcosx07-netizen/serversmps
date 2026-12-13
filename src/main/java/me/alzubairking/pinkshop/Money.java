package me.alzubairking.pinkshop;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Money for every feature. Uses the Vault economy when one is installed,
 * otherwise falls back to a built-in economy saved in balances.yml.
 */
public class Money {
    private final PinkShop plugin;
    private final Store store;
    private final Map<UUID, Double> balances = new HashMap<>();
    private boolean dirty;

    public Money(PinkShop plugin) {
        this.plugin = plugin;
        this.store = new Store(plugin, "balances.yml");
        for (String key : store.yaml.getKeys(false)) {
            try {
                balances.put(UUID.fromString(key), store.yaml.getDouble(key));
            } catch (IllegalArgumentException ignored) {
                // not a player entry
            }
        }
    }

    private boolean vault() {
        return plugin.getServer().getPluginManager().getPlugin("Vault") != null && VaultHook.available(plugin);
    }

    public boolean usingVault() {
        return vault();
    }

    public double balance(OfflinePlayer p) {
        if (vault()) return VaultHook.balance(plugin, p);
        return balances.getOrDefault(p.getUniqueId(), plugin.getConfig().getDouble("economy.starting-balance", 0));
    }

    public boolean has(OfflinePlayer p, double amount) {
        return balance(p) + 0.000001 >= amount;
    }

    public boolean withdraw(OfflinePlayer p, double amount) {
        if (amount < 0) return false;
        if (vault()) return VaultHook.withdraw(plugin, p, amount);
        double bal = balance(p);
        if (bal + 0.000001 < amount) return false;
        put(p.getUniqueId(), Util.round2(Math.max(0, bal - amount)));
        return true;
    }

    public boolean deposit(OfflinePlayer p, double amount) {
        if (amount < 0) return false;
        if (vault()) return VaultHook.deposit(plugin, p, amount);
        put(p.getUniqueId(), Util.round2(balance(p) + amount));
        return true;
    }

    public void setBalance(OfflinePlayer p, double amount) {
        double target = Math.max(0, amount);
        if (vault()) {
            double cur = VaultHook.balance(plugin, p);
            if (target > cur) deposit(p, target - cur);
            else if (target < cur) withdraw(p, cur - target);
            return;
        }
        put(p.getUniqueId(), Util.round2(target));
    }

    private void put(UUID id, double value) {
        balances.put(id, value);
        dirty = true;
    }

    public String format(double amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    /** Richest players first. */
    public List<Map.Entry<UUID, Double>> top(int limit) {
        List<Map.Entry<UUID, Double>> all = new ArrayList<>();
        if (vault()) {
            for (OfflinePlayer op : Bukkit.getOfflinePlayers()) {
                double bal = VaultHook.balance(plugin, op);
                if (bal > 0) all.add(Map.entry(op.getUniqueId(), bal));
            }
        } else {
            for (Map.Entry<UUID, Double> e : balances.entrySet()) {
                if (e.getValue() > 0) all.add(Map.entry(e.getKey(), e.getValue()));
            }
        }
        all.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }

    public void autosave() {
        if (dirty) save();
    }

    public void save() {
        for (Map.Entry<UUID, Double> e : balances.entrySet()) {
            store.yaml.set(e.getKey().toString(), e.getValue());
        }
        store.save();
        dirty = false;
    }
}
