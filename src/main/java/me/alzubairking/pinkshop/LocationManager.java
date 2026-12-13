package me.alzubairking.pinkshop;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Homes (/sethome /home /delhome /homes) and the server spawn (/spawn /setspawn). */
public class LocationManager {
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]{1,16}");

    private final PinkShop plugin;
    private final Store homes;
    private final Store spawn;

    public LocationManager(PinkShop plugin) {
        this.plugin = plugin;
        this.homes = new Store(plugin, "homes.yml");
        this.spawn = new Store(plugin, "spawn.yml");
    }

    public static boolean validName(String name) {
        return NAME.matcher(name).matches();
    }

    private String path(Player p, String name) {
        return p.getUniqueId() + "." + name.toLowerCase(Locale.ROOT);
    }

    public List<String> names(Player p) {
        ConfigurationSection sec = homes.yaml.getConfigurationSection(p.getUniqueId().toString());
        return sec == null ? new ArrayList<>() : new ArrayList<>(sec.getKeys(false));
    }

    public void setHome(Player p, String name) {
        if (!validName(name)) {
            Util.error(p, "Home names can use letters, numbers, - and _ (max 16 characters).");
            return;
        }
        boolean exists = homes.yaml.contains(path(p, name));
        int max = plugin.getConfig().getInt("homes.max", 3);
        if (!exists && names(p).size() >= max && !p.hasPermission("pinkshop.homes.unlimited")) {
            Util.error(p, "You can only have " + max + " homes. Delete one with /delhome <name>.");
            return;
        }
        homes.yaml.set(path(p, name), p.getLocation());
        homes.save();
        Util.info(p, "Home \"" + name.toLowerCase(Locale.ROOT) + "\" set.");
    }

    public void teleportHome(Player p, String name) {
        Location loc = homes.yaml.getLocation(path(p, name));
        if (loc == null || loc.getWorld() == null) {
            Util.error(p, "You don't have a home called \"" + name + "\". Your homes: " + String.join(", ", names(p)));
            return;
        }
        p.teleportAsync(loc);
        Util.info(p, "Teleporting home...");
    }

    public void deleteHome(Player p, String name) {
        if (!homes.yaml.contains(path(p, name))) {
            Util.error(p, "You don't have a home called \"" + name + "\".");
            return;
        }
        homes.yaml.set(path(p, name), null);
        homes.save();
        Util.info(p, "Home \"" + name.toLowerCase(Locale.ROOT) + "\" deleted.");
    }

    public void listHomes(Player p) {
        List<String> list = names(p);
        if (list.isEmpty()) Util.info(p, "You have no homes. Use /sethome <name>.");
        else Util.info(p, "Your homes: " + String.join(", ", list));
    }

    public Location spawn() {
        Location loc = spawn.yaml.getLocation("spawn");
        if (loc != null && loc.getWorld() != null) return loc;
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    public void setSpawn(Location loc) {
        spawn.yaml.set("spawn", loc);
        spawn.save();
    }
}
