package me.alzubairking.pinkshop;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** /rtp - random teleport. World names, radius and cooldown all come from config.yml. */
public class RtpManager {
    private static final Set<Material> UNSAFE = EnumSet.of(
            Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.FIRE, Material.SOUL_FIRE, Material.LAVA, Material.POWDER_SNOW,
            Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE, Material.COBWEB);

    private final PinkShop plugin;
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private final Set<UUID> searching = new HashSet<>();

    public RtpManager(PinkShop plugin) {
        this.plugin = plugin;
    }

    public void openMenu(Player p) {
        FileConfiguration cfg = plugin.getConfig();
        Gui.Menu m = Gui.menu("RANDOM TELEPORT", 3);
        Gui.button(m, 11, Gui.item(Material.GRASS_BLOCK, "Overworld", radiusLine(cfg, "overworld")),
                () -> start(p, "overworld"));
        Gui.button(m, 13, Gui.item(Material.NETHERRACK, "Nether", radiusLine(cfg, "nether")),
                () -> start(p, "nether"));
        Gui.button(m, 15, Gui.item(Material.END_STONE, "End", radiusLine(cfg, "end")),
                () -> start(p, "end"));
        p.openInventory(m.inv);
    }

    private String radiusLine(FileConfiguration cfg, String dim) {
        return "Range: " + cfg.getInt("rtp.radius." + dim + ".min", 200) + " - "
                + cfg.getInt("rtp.radius." + dim + ".max", 5000) + " blocks";
    }

    private String normalize(String arg) {
        String a = arg.toLowerCase(Locale.ROOT);
        return switch (a) {
            case "overworld", "world", "normal" -> "overworld";
            case "nether" -> "nether";
            case "end", "the_end", "theend" -> "end";
            default -> null;
        };
    }

    public void start(Player p, String dimArg) {
        String dim = normalize(dimArg);
        if (dim == null) {
            Util.error(p, "Unknown world. Use: overworld, nether or end.");
            return;
        }
        p.closeInventory();
        UUID id = p.getUniqueId();
        if (searching.contains(id)) {
            Util.error(p, "Already searching for a location, please wait.");
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        long cooldown = cfg.getLong("rtp.cooldown", 60);
        if (cooldown > 0 && !p.hasPermission("pinkshop.rtp.bypass")) {
            Long last = lastUse.get(id);
            if (last != null) {
                long left = cooldown - (System.currentTimeMillis() - last) / 1000;
                if (left > 0) {
                    Util.error(p, "You can use /rtp again in " + Util.duration(left) + ".");
                    return;
                }
            }
        }
        String worldName = cfg.getString("rtp.worlds." + dim, "");
        World w = Bukkit.getWorld(worldName);
        if (w == null) {
            Util.error(p, "The world \"" + worldName + "\" isn't loaded. Check rtp.worlds." + dim + " in config.yml.");
            return;
        }
        searching.add(id);
        Util.info(p, "Searching for a safe location...");
        attempt(p, w, dim, 0);
    }

    private void attempt(Player p, World w, String dim, int tries) {
        UUID id = p.getUniqueId();
        if (!p.isOnline()) {
            searching.remove(id);
            return;
        }
        if (tries >= 20) {
            searching.remove(id);
            Util.error(p, "Couldn't find a safe location. Try again.");
            return;
        }
        FileConfiguration cfg = plugin.getConfig();
        int min = Math.max(0, cfg.getInt("rtp.radius." + dim + ".min", 200));
        int max = Math.max(min + 1, cfg.getInt("rtp.radius." + dim + ".max", 5000));
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double angle = rnd.nextDouble() * Math.PI * 2;
        double dist = min + rnd.nextDouble() * (max - min);
        Location center = w.getWorldBorder().getCenter();
        final int x = center.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
        final int z = center.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
        if (!w.getWorldBorder().isInside(new Location(w, x, 64, z))) {
            attempt(p, w, dim, tries + 1);
            return;
        }
        w.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> {
            Location spot = findSafe(w, dim, x, z);
            if (spot == null) {
                attempt(p, w, dim, tries + 1);
                return;
            }
            spot.setYaw(p.getLocation().getYaw());
            p.teleportAsync(spot).thenAccept(ok -> {
                searching.remove(id);
                if (ok) {
                    lastUse.put(id, System.currentTimeMillis());
                    Util.info(p, "Teleported to " + spot.getBlockX() + ", " + spot.getBlockY() + ", " + spot.getBlockZ() + ".");
                } else {
                    Util.error(p, "Teleport failed, try again.");
                }
            });
        }).exceptionally(ex -> {
            searching.remove(id);
            plugin.getLogger().warning("RTP failed: " + ex.getMessage());
            return null;
        });
    }

    private Location findSafe(World w, String dim, int x, int z) {
        if (dim.equals("nether")) {
            int start = 40 + ThreadLocalRandom.current().nextInt(80);
            for (int y = start; y >= 32; y--) {
                if (isSafe(w.getBlockAt(x, y, z), w.getBlockAt(x, y + 1, z), w.getBlockAt(x, y + 2, z))) {
                    return new Location(w, x + 0.5, y + 1, z + 0.5);
                }
            }
            return null;
        }
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (y <= w.getMinHeight()) return null;
        if (isSafe(w.getBlockAt(x, y, z), w.getBlockAt(x, y + 1, z), w.getBlockAt(x, y + 2, z))) {
            return new Location(w, x + 0.5, y + 1, z + 0.5);
        }
        return null;
    }

    private boolean isSafe(Block ground, Block feet, Block head) {
        Material g = ground.getType();
        if (!g.isSolid() || ground.isLiquid() || UNSAFE.contains(g) || Tag.LEAVES.isTagged(g)) return false;
        return clear(feet) && clear(head);
    }

    private boolean clear(Block b) {
        return b.isPassable() && !b.isLiquid() && !UNSAFE.contains(b.getType());
    }
}
