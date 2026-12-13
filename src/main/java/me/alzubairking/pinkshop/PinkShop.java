package me.alzubairking.pinkshop;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class PinkShop extends JavaPlugin {
    private static final String[] COMMANDS = {
            "shop", "ah", "tpa", "tpahere", "tpaccept", "tpdeny", "rtp", "pay", "bal", "baltop", "eco",
            "sell", "sethome", "home", "delhome", "homes", "spawn", "setspawn", "bounty", "stats", "pinkshop"
    };

    private Money money;
    private ShopGui shop;
    private AuctionHouse auction;
    private TeleportManager teleports;
    private LocationManager locations;
    private RtpManager rtp;
    private BountyManager bounties;
    private SellManager sell;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        money = new Money(this);
        shop = new ShopGui(this, money);
        auction = new AuctionHouse(this, money);
        teleports = new TeleportManager(this);
        locations = new LocationManager(this);
        rtp = new RtpManager(this);
        bounties = new BountyManager(this);
        sell = new SellManager(this, money);

        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        getServer().getPluginManager().registerEvents(sell, this);

        Commands commands = new Commands(this);
        for (String name : COMMANDS) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(commands);
                pc.setTabCompleter(commands);
            }
        }

        getServer().getScheduler().runTaskTimer(this, () -> money.autosave(), 20L * 30, 20L * 30);
        getServer().getScheduler().runTaskTimer(this, () -> auction.expireOld(), 20L * 60, 20L * 60);

        if (getServer().getPluginManager().getPlugin("Vault") != null) {
            getLogger().info("Vault found: using its economy when one is installed, otherwise the built-in one.");
        } else {
            getLogger().info("Vault not found: using the built-in economy.");
        }
    }

    @Override
    public void onDisable() {
        // close open sell menus first so the items are paid or returned
        for (Player p : getServer().getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder() instanceof SellManager.SellHolder) {
                p.closeInventory();
            }
        }
        if (money != null) money.save();
        if (auction != null) auction.save();
    }

    public void reload() {
        reloadConfig();
        sell.reload();
    }

    public Money money() { return money; }
    public ShopGui shop() { return shop; }
    public AuctionHouse auction() { return auction; }
    public TeleportManager teleports() { return teleports; }
    public LocationManager locations() { return locations; }
    public RtpManager rtp() { return rtp; }
    public BountyManager bounties() { return bounties; }
    public SellManager sell() { return sell; }
}
