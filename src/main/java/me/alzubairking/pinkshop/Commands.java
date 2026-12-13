package me.alzubairking.pinkshop;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Every command of the plugin lives here. */
public class Commands implements CommandExecutor, TabCompleter {
    private final PinkShop plugin;

    public Commands(PinkShop plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "shop" -> {
                Player p = player(sender);
                if (p != null) plugin.shop().open(p);
            }
            case "ah" -> ah(sender, args);
            case "tpa" -> tpa(sender, args, false);
            case "tpahere" -> tpa(sender, args, true);
            case "tpaccept" -> {
                Player p = player(sender);
                if (p != null) plugin.teleports().accept(p, args.length > 0 ? args[0] : null);
            }
            case "tpdeny" -> {
                Player p = player(sender);
                if (p != null) plugin.teleports().deny(p, args.length > 0 ? args[0] : null);
            }
            case "rtp" -> {
                Player p = player(sender);
                if (p == null) return true;
                if (args.length == 0) plugin.rtp().openMenu(p);
                else plugin.rtp().start(p, args[0]);
            }
            case "pay" -> pay(sender, args);
            case "bal" -> bal(sender, args);
            case "baltop" -> baltop(sender);
            case "eco" -> eco(sender, args);
            case "sell" -> {
                Player p = player(sender);
                if (p == null) return true;
                if (args.length > 0 && args[0].equalsIgnoreCase("hand")) plugin.sell().sellHand(p);
                else plugin.sell().open(p);
            }
            case "sethome" -> {
                Player p = player(sender);
                if (p != null) plugin.locations().setHome(p, args.length > 0 ? args[0] : "home");
            }
            case "home" -> {
                Player p = player(sender);
                if (p != null) plugin.locations().teleportHome(p, args.length > 0 ? args[0] : "home");
            }
            case "delhome" -> {
                Player p = player(sender);
                if (p == null) return true;
                if (args.length == 0) usage(p, "/delhome <name>");
                else plugin.locations().deleteHome(p, args[0]);
            }
            case "homes" -> {
                Player p = player(sender);
                if (p != null) plugin.locations().listHomes(p);
            }
            case "spawn" -> {
                Player p = player(sender);
                if (p == null) return true;
                p.teleportAsync(plugin.locations().spawn());
                Util.info(p, "Teleporting to spawn...");
            }
            case "setspawn" -> {
                Player p = player(sender);
                if (p == null) return true;
                if (!p.hasPermission("pinkshop.admin")) {
                    Util.error(p, "You don't have permission.");
                    return true;
                }
                plugin.locations().setSpawn(p.getLocation());
                Util.info(p, "Spawn set.");
            }
            case "bounty" -> bounty(sender, args);
            case "stats" -> stats(sender, args);
            case "pinkshop" -> {
                if (!sender.hasPermission("pinkshop.admin")) {
                    Util.error(sender, "You don't have permission.");
                    return true;
                }
                if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
                    plugin.reload();
                    Util.info(sender, "Config reloaded.");
                } else {
                    usage(sender, "/pinkshop reload");
                }
            }
            default -> { }
        }
        return true;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player p) return p;
        Util.error(sender, "Only players can use this command.");
        return null;
    }

    private void usage(CommandSender sender, String text) {
        Util.error(sender, "Usage: " + text);
    }

    // ---------------------------------------------------------------- auction house

    private void ah(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length == 0) {
            plugin.auction().open(p, null, false, 0);
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "sell" -> {
                if (args.length < 2) {
                    usage(p, "/ah sell <price>");
                    return;
                }
                double price = Util.parseAmount(args[1]);
                if (price < 0) Util.error(p, "Invalid price.");
                else plugin.auction().sell(p, price);
            }
            case "search" -> {
                if (args.length < 2) {
                    usage(p, "/ah search <item>");
                    return;
                }
                plugin.auction().search(p, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
            }
            case "claim" -> plugin.auction().claim(p);
            case "list", "mine" -> plugin.auction().open(p, null, true, 0);
            default -> usage(p, "/ah [sell <price> | search <item> | claim | list]");
        }
    }

    // ---------------------------------------------------------------- teleport requests

    private void tpa(CommandSender sender, String[] args, boolean here) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length < 1) {
            usage(p, here ? "/tpahere <player|all>" : "/tpa <player>");
            return;
        }
        if (here && args[0].equalsIgnoreCase("all")) {
            if (!p.hasPermission("pinkshop.tpahere.all")) {
                Util.error(p, "You don't have permission.");
                return;
            }
            int sent = 0;
            for (Player t : Bukkit.getOnlinePlayers()) {
                if (t.equals(p)) continue;
                plugin.teleports().send(p, t, true, true);
                sent++;
            }
            Util.info(p, "Teleport request sent to " + sent + " player(s).");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            Util.error(p, "Player not found.");
            return;
        }
        plugin.teleports().send(p, target, here, false);
    }

    // ---------------------------------------------------------------- money

    private void pay(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (args.length < 2) {
            usage(p, "/pay <player> <amount>");
            return;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            Util.error(p, "Player not found (they must be online).");
            return;
        }
        if (target.equals(p)) {
            Util.error(p, "You can't pay yourself.");
            return;
        }
        double amount = Util.parseAmount(args[1]);
        if (amount < 0) {
            Util.error(p, "Invalid amount.");
            return;
        }
        Money money = plugin.money();
        if (!money.withdraw(p, amount)) {
            Util.error(p, "Not enough money.");
            return;
        }
        money.deposit(target, amount);
        Util.info(p, "You paid " + target.getName() + " " + money.format(amount) + ".");
        Util.info(target, p.getName() + " paid you " + money.format(amount) + ".");
    }

    private void bal(CommandSender sender, String[] args) {
        OfflinePlayer target;
        if (args.length > 0) {
            target = Util.findPlayer(args[0]);
            if (target == null) {
                Util.error(sender, "Player not found.");
                return;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            usage(sender, "/bal <player>");
            return;
        }
        boolean mine = sender instanceof Player sp && sp.getUniqueId().equals(target.getUniqueId());
        String who = mine ? "Your balance" : target.getName() + "'s balance";
        Util.info(sender, who + ": " + plugin.money().format(plugin.money().balance(target)));
    }

    private void baltop(CommandSender sender) {
        List<Map.Entry<UUID, Double>> top = plugin.money().top(10);
        if (top.isEmpty()) {
            Util.info(sender, "Nobody has any money yet.");
            return;
        }
        Util.info(sender, "--- Richest players ---");
        int rank = 1;
        for (Map.Entry<UUID, Double> e : top) {
            String name = Bukkit.getOfflinePlayer(e.getKey()).getName();
            Util.info(sender, "#" + rank + " " + (name == null ? "Unknown" : name) + " - " + plugin.money().format(e.getValue()));
            rank++;
        }
    }

    private void eco(CommandSender sender, String[] args) {
        if (!sender.hasPermission("pinkshop.admin")) {
            Util.error(sender, "You don't have permission.");
            return;
        }
        if (args.length < 3) {
            usage(sender, "/eco <give|take|set> <player> <amount>");
            return;
        }
        OfflinePlayer target = Util.findPlayer(args[1]);
        if (target == null) {
            Util.error(sender, "Player not found.");
            return;
        }
        double amount = args[2].equals("0") ? 0 : Util.parseAmount(args[2]);
        if (amount < 0) {
            Util.error(sender, "Invalid amount.");
            return;
        }
        Money money = plugin.money();
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> {
                money.deposit(target, amount);
                Util.info(sender, "Gave " + money.format(amount) + " to " + target.getName() + ".");
            }
            case "take" -> {
                if (money.withdraw(target, amount)) Util.info(sender, "Took " + money.format(amount) + " from " + target.getName() + ".");
                else Util.error(sender, target.getName() + " doesn't have that much.");
            }
            case "set" -> {
                money.setBalance(target, amount);
                Util.info(sender, "Set " + target.getName() + "'s balance to " + money.format(amount) + ".");
            }
            default -> usage(sender, "/eco <give|take|set> <player> <amount>");
        }
    }

    // ---------------------------------------------------------------- bounty

    private void bounty(CommandSender sender, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("list")) {
            List<Map.Entry<UUID, Double>> top = plugin.bounties().top(10);
            if (top.isEmpty()) {
                Util.info(sender, "There are no bounties right now.");
                return;
            }
            Util.info(sender, "--- Top bounties ---");
            int rank = 1;
            for (Map.Entry<UUID, Double> e : top) {
                String name = Bukkit.getOfflinePlayer(e.getKey()).getName();
                Util.info(sender, "#" + rank + " " + (name == null ? "Unknown" : name) + " - " + plugin.money().format(e.getValue()));
                rank++;
            }
            return;
        }
        Player p = player(sender);
        if (p == null) return;
        if (args.length < 2) {
            usage(p, "/bounty <player> <amount>");
            return;
        }
        OfflinePlayer target = Util.findPlayer(args[0]);
        if (target == null) {
            Util.error(p, "Player not found.");
            return;
        }
        if (target.getUniqueId().equals(p.getUniqueId())) {
            Util.error(p, "You can't place a bounty on yourself.");
            return;
        }
        double amount = Util.parseAmount(args[1]);
        double min = plugin.getConfig().getDouble("bounty.min", 100);
        if (amount < 0) {
            Util.error(p, "Invalid amount.");
            return;
        }
        if (amount < min) {
            Util.error(p, "The minimum bounty is " + plugin.money().format(min) + ".");
            return;
        }
        if (!plugin.money().withdraw(p, amount)) {
            Util.error(p, "Not enough money.");
            return;
        }
        plugin.bounties().add(target.getUniqueId(), amount);
        Bukkit.broadcast(Component.text(p.getName() + " placed a " + plugin.money().format(amount)
                + " bounty on " + target.getName() + "!", Gui.PINK));
    }

    // ---------------------------------------------------------------- stats

    private void stats(CommandSender sender, String[] args) {
        OfflinePlayer target;
        if (args.length > 0) {
            target = Util.findPlayer(args[0]);
            if (target == null) {
                Util.error(sender, "Player not found.");
                return;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            usage(sender, "/stats <player>");
            return;
        }
        int kills = target.getStatistic(Statistic.PLAYER_KILLS);
        int mobKills = target.getStatistic(Statistic.MOB_KILLS);
        int deaths = target.getStatistic(Statistic.DEATHS);
        long seconds = target.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L;
        double kd = deaths == 0 ? kills : (double) kills / deaths;
        Util.info(sender, "--- Stats: " + target.getName() + " ---");
        Util.info(sender, "Money: " + plugin.money().format(plugin.money().balance(target)));
        Util.info(sender, "Player kills: " + kills + "  |  Deaths: " + deaths + "  |  K/D: " + String.format(Locale.US, "%.2f", kd));
        Util.info(sender, "Mob kills: " + mobKills);
        Util.info(sender, "Playtime: " + Util.duration(seconds));
        double bounty = plugin.bounties().get(target.getUniqueId());
        if (bounty > 0) Util.info(sender, "Bounty on their head: " + plugin.money().format(bounty));
    }

    // ---------------------------------------------------------------- tab completion

    private List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return names;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 0) return options;
        String cur = args[args.length - 1].toLowerCase(Locale.ROOT);
        switch (cmd.getName().toLowerCase(Locale.ROOT)) {
            case "ah" -> {
                if (args.length == 1) options.addAll(List.of("sell", "search", "claim", "list"));
            }
            case "tpa", "tpaccept", "tpdeny", "pay", "bal", "stats" -> {
                if (args.length == 1) options.addAll(onlineNames());
            }
            case "tpahere" -> {
                if (args.length == 1) {
                    options.addAll(onlineNames());
                    if (sender.hasPermission("pinkshop.tpahere.all")) options.add("all");
                }
            }
            case "bounty" -> {
                if (args.length == 1) {
                    options.add("list");
                    options.addAll(onlineNames());
                }
            }
            case "eco" -> {
                if (args.length == 1) options.addAll(List.of("give", "take", "set"));
                else if (args.length == 2) options.addAll(onlineNames());
            }
            case "rtp" -> {
                if (args.length == 1) options.addAll(List.of("overworld", "nether", "end"));
            }
            case "sell" -> {
                if (args.length == 1) options.add("hand");
            }
            case "home", "delhome" -> {
                if (args.length == 1 && sender instanceof Player p) options.addAll(plugin.locations().names(p));
            }
            case "pinkshop" -> {
                if (args.length == 1) options.add("reload");
            }
            default -> { }
        }
        options.removeIf(o -> !o.toLowerCase(Locale.ROOT).startsWith(cur));
        return options;
    }
}
