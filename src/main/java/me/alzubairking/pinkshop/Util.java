package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;

public final class Util {
    private Util() {}

    public static void info(CommandSender to, String text) {
        to.sendMessage(Component.text(text, Gui.PINK));
    }

    public static void error(CommandSender to, String text) {
        to.sendMessage(Component.text(text, NamedTextColor.RED));
    }

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    /** Parses 100, 1.5k, 2m, 3b. Returns -1 when the text is not a valid positive amount. */
    public static double parseAmount(String raw) {
        if (raw == null || raw.isEmpty()) return -1;
        String s = raw.trim().toLowerCase(Locale.ROOT).replace(",", "");
        if (s.isEmpty()) return -1;
        double mult = 1;
        char last = s.charAt(s.length() - 1);
        if (last == 'k') mult = 1_000;
        else if (last == 'm') mult = 1_000_000;
        else if (last == 'b') mult = 1_000_000_000;
        if (mult != 1) s = s.substring(0, s.length() - 1);
        try {
            double v = Double.parseDouble(s) * mult;
            if (Double.isNaN(v) || Double.isInfinite(v) || v <= 0) return -1;
            double r = round2(v);
            return r <= 0 ? -1 : r;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static String duration(long seconds) {
        if (seconds < 0) seconds = 0;
        long d = seconds / 86400;
        long h = (seconds % 86400) / 3600;
        long m = (seconds % 3600) / 60;
        long s = seconds % 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) sb.append(d).append("d ");
        if (h > 0) sb.append(h).append("h ");
        if (m > 0) sb.append(m).append("m ");
        if (s > 0 || sb.length() == 0) sb.append(s).append("s");
        return sb.toString().trim();
    }

    /** Online player first, then any player the server has seen before. */
    public static OfflinePlayer findPlayer(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;
        return Bukkit.getOfflinePlayerIfCached(name);
    }
}
