package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** /tpa, /tpahere, /tpaccept, /tpdeny. */
public class TeleportManager {
    private static final class Request {
        final boolean here;
        final long expires;

        Request(boolean here, long expires) {
            this.here = here;
            this.expires = expires;
        }
    }

    private final PinkShop plugin;
    // target -> (requester -> request)
    private final Map<UUID, Map<UUID, Request>> pending = new LinkedHashMap<>();

    public TeleportManager(PinkShop plugin) {
        this.plugin = plugin;
    }

    public void send(Player from, Player to, boolean here, boolean quiet) {
        if (from.equals(to)) {
            Util.error(from, "You can't send a request to yourself.");
            return;
        }
        long ttl = plugin.getConfig().getLong("tpa.timeout", 60) * 1000L;
        pending.computeIfAbsent(to.getUniqueId(), k -> new LinkedHashMap<>())
                .put(from.getUniqueId(), new Request(here, System.currentTimeMillis() + ttl));
        if (!quiet) Util.info(from, "Teleport request sent to " + to.getName() + ".");
        Component msg = Component.text(from.getName()
                        + (here ? " wants you to teleport to them. " : " wants to teleport to you. "), Gui.PINK)
                .append(Component.text("[ACCEPT] ", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.runCommand("/tpaccept " + from.getName())))
                .append(Component.text("[DENY]", NamedTextColor.RED)
                        .clickEvent(ClickEvent.runCommand("/tpdeny " + from.getName())));
        to.sendMessage(msg);
    }

    private Map.Entry<UUID, Request> find(Player target, String name) {
        Map<UUID, Request> map = pending.get(target.getUniqueId());
        if (map == null) return null;
        long now = System.currentTimeMillis();
        map.values().removeIf(r -> r.expires < now);
        if (map.isEmpty()) {
            pending.remove(target.getUniqueId());
            return null;
        }
        if (name != null) {
            Player from = Bukkit.getPlayerExact(name);
            if (from == null) return null;
            Request r = map.get(from.getUniqueId());
            return r == null ? null : Map.entry(from.getUniqueId(), r);
        }
        Map.Entry<UUID, Request> last = null;
        for (Map.Entry<UUID, Request> e : map.entrySet()) last = e;
        return last;
    }

    private void remove(Player target, UUID from) {
        Map<UUID, Request> map = pending.get(target.getUniqueId());
        if (map == null) return;
        map.remove(from);
        if (map.isEmpty()) pending.remove(target.getUniqueId());
    }

    public void accept(Player target, String name) {
        Map.Entry<UUID, Request> entry = find(target, name);
        if (entry == null) {
            Util.error(target, "You have no pending teleport request" + (name == null ? "." : " from " + name + "."));
            return;
        }
        UUID fromId = entry.getKey();
        boolean here = entry.getValue().here;
        remove(target, fromId);
        Player from = Bukkit.getPlayer(fromId);
        if (from == null) {
            Util.error(target, "That player is no longer online.");
            return;
        }
        Player mover = here ? target : from;
        Player waiting = here ? from : target;
        Location dest = waiting.getLocation();
        mover.teleportAsync(dest);
        Util.info(mover, "Teleporting...");
        Util.info(waiting, "Request accepted.");
    }

    public void deny(Player target, String name) {
        Map.Entry<UUID, Request> entry = find(target, name);
        if (entry == null) {
            Util.error(target, "You have no pending teleport request" + (name == null ? "." : " from " + name + "."));
            return;
        }
        remove(target, entry.getKey());
        Util.info(target, "Request denied.");
        Player from = Bukkit.getPlayer(entry.getKey());
        if (from != null) Util.error(from, target.getName() + " denied your teleport request.");
    }

    public void clear(UUID id) {
        pending.remove(id);
        for (Map<UUID, Request> map : pending.values()) map.remove(id);
    }
}
