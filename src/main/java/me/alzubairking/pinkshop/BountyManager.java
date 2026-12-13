package me.alzubairking.pinkshop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Money placed on a player's head, paid to whoever kills them. */
public class BountyManager {
    private final Store store;
    private final Map<UUID, Double> bounties = new HashMap<>();

    public BountyManager(PinkShop plugin) {
        this.store = new Store(plugin, "bounties.yml");
        for (String key : store.yaml.getKeys(false)) {
            try {
                bounties.put(UUID.fromString(key), store.yaml.getDouble(key));
            } catch (IllegalArgumentException ignored) {
                // skip broken entry
            }
        }
    }

    private void save() {
        store.yaml = new org.bukkit.configuration.file.YamlConfiguration();
        for (Map.Entry<UUID, Double> e : bounties.entrySet()) {
            store.yaml.set(e.getKey().toString(), e.getValue());
        }
        store.save();
    }

    public double get(UUID id) {
        return bounties.getOrDefault(id, 0.0);
    }

    public void add(UUID id, double amount) {
        bounties.merge(id, amount, Double::sum);
        save();
    }

    /** Removes and returns the bounty on this player (0 if none). */
    public double take(UUID id) {
        Double v = bounties.remove(id);
        if (v == null) return 0;
        save();
        return v;
    }

    public List<Map.Entry<UUID, Double>> top(int limit) {
        List<Map.Entry<UUID, Double>> all = new ArrayList<>();
        for (Map.Entry<UUID, Double> e : bounties.entrySet()) all.add(Map.entry(e.getKey(), e.getValue()));
        all.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        return all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all;
    }
}
