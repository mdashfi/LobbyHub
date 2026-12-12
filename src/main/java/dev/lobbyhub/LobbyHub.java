package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.Messenger;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LobbyHub extends JavaPlugin {

    public boolean papi;
    public final Set<UUID> hiders = ConcurrentHashMap.newKeySet();
    public final Set<UUID> vanished = ConcurrentHashMap.newKeySet();
    public final Set<UUID> flyMode = ConcurrentHashMap.newKeySet();
    public final Set<UUID> launched = ConcurrentHashMap.newKeySet();
    public volatile boolean chatLocked;

    public MenuManager menus;
    public HologramManager holograms;
    public BoardManager boards;
    public AntiWDL antiWdl;

    private File dataFile;
    private FileConfiguration data;
    private int announceIndex = 0;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "menus/server_selector.yml").exists()) {
            saveResource("menus/server_selector.yml", false);
        }
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
        papi = getServer().getPluginManager().getPlugin("PlaceholderAPI") != null;
        chatLocked = getConfig().getBoolean("chat.lock_on_start");

        menus = new MenuManager(this);
        holograms = new HologramManager(this);
        boards = new BoardManager(this);
        antiWdl = new AntiWDL(this);
        menus.load();
        holograms.load();

        getServer().getPluginManager().registerEvents(new WorldListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(menus, this);

        Messenger m = getServer().getMessenger();
        m.registerOutgoingPluginChannel(this, "BungeeCord");
        m.registerOutgoingPluginChannel(this, "wdl:control");
        m.registerIncomingPluginChannel(this, "wdl:init", antiWdl);

        CommandHandler h = new CommandHandler(this);
        for (String c : new String[]{"lobbyhub", "lobby", "setlobby", "gamemode", "fly", "vanish",
                "lockchat", "clearchat", "hologram", "menu"}) {
            PluginCommand pc = getCommand(c);
            if (pc != null) {
                pc.setExecutor(h);
                pc.setTabCompleter(h);
            }
        }
        startTasks();
        getLogger().info("LobbyHub enabled (PlaceholderAPI: " + papi + ")");
    }

    @Override
    public void onDisable() {
        if (holograms != null) holograms.despawnAll();
        if (boards != null) boards.clearAll();
    }

    public void reload() {
        reloadConfig();
        menus.load();
        holograms.load();
        boards.clearAll();
        startTasks();
    }

    public void startTasks() {
        getServer().getScheduler().cancelTasks(this);
        FileConfiguration c = getConfig();
        if (c.getBoolean("scoreboard.enabled")) {
            long t = Math.max(1L, c.getLong("scoreboard.update_ticks", 20L));
            getServer().getScheduler().runTaskTimer(this, boards::updateScoreboards, 20L, t);
        }
        if (c.getBoolean("tablist.enabled")) {
            long t = Math.max(1L, c.getLong("tablist.update_ticks", 40L));
            getServer().getScheduler().runTaskTimer(this, boards::updateTabs, 20L, t);
        }
        if (c.getBoolean("announcements.enabled")) {
            long iv = Math.max(1L, c.getLong("announcements.interval", 120L)) * 20L;
            getServer().getScheduler().runTaskTimer(this, this::announce, iv, iv);
        }
        getServer().getScheduler().runTaskTimer(this, holograms::ensure, 40L, 100L);
        getServer().getScheduler().runTaskTimer(this, menus::refresh, 20L, 20L);
    }

    private void announce() {
        ConfigurationSection l = getConfig().getConfigurationSection("announcements.list");
        if (l == null) return;
        List<String> keys = new ArrayList<>(l.getKeys(false));
        if (keys.isEmpty()) return;
        String k;
        if (getConfig().getBoolean("announcements.random")) {
            k = keys.get(new Random().nextInt(keys.size()));
        } else {
            k = keys.get(announceIndex % keys.size());
            announceIndex++;
        }
        List<String> acts = l.getStringList(k + ".actions");
        for (Player p : Bukkit.getOnlinePlayers()) Util.run(this, p, acts);
    }

    // ---------------- spawn ----------------
    public Location getSpawn() {
        ConfigurationSection s = data.getConfigurationSection("spawn");
        if (s != null) {
            World w = Bukkit.getWorld(s.getString("world", ""));
            if (w != null) {
                return new Location(w, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                        (float) s.getDouble("yaw"), (float) s.getDouble("pitch"));
            }
        }
        return Bukkit.getWorlds().get(0).getSpawnLocation();
    }

    public void setSpawn(Location l) {
        data.set("spawn.world", l.getWorld().getName());
        data.set("spawn.x", l.getX());
        data.set("spawn.y", l.getY());
        data.set("spawn.z", l.getZ());
        data.set("spawn.yaw", l.getYaw());
        data.set("spawn.pitch", l.getPitch());
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().warning("Could not save data.yml: " + e.getMessage());
        }
    }

    // ---------------- messages ----------------
    public void msg(CommandSender s, String key, String... r) {
        String m = getConfig().getString("messages." + key, key);
        for (int i = 0; i + 1 < r.length; i += 2) m = m.replace(r[i], r[i + 1]);
        s.sendMessage(Util.color(getConfig().getString("messages.prefix", "") + m));
    }

    // ---------------- toggles ----------------
    public boolean toggleHider(Player p) {
        if (hiders.remove(p.getUniqueId())) {
            for (Player o : Bukkit.getOnlinePlayers()) {
                if (o.equals(p)) continue;
                if (vanished.contains(o.getUniqueId()) && !p.hasPermission("lobbyhub.vanish.see")) continue;
                p.showPlayer(this, o);
            }
            msg(p, "hider_shown");
            return false;
        }
        hiders.add(p.getUniqueId());
        for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) p.hidePlayer(this, o);
        msg(p, "hider_hidden");
        return true;
    }

    public boolean toggleVanish(Player p) {
        if (vanished.remove(p.getUniqueId())) {
            for (Player o : Bukkit.getOnlinePlayers()) {
                if (!o.equals(p) && !hiders.contains(o.getUniqueId())) o.showPlayer(this, p);
            }
            return false;
        }
        vanished.add(p.getUniqueId());
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.equals(p) && !o.hasPermission("lobbyhub.vanish.see")) o.hidePlayer(this, p);
        }
        return true;
    }

    public boolean toggleFly(Player p) {
        if (flyMode.remove(p.getUniqueId())) {
            p.setFlying(false);
            GameMode gm = p.getGameMode();
            boolean keep = gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR
                    || getConfig().getBoolean("double_jump.enabled");
            p.setAllowFlight(keep);
            return false;
        }
        flyMode.add(p.getUniqueId());
        p.setAllowFlight(true);
        p.setFlying(true);
        return true;
    }
}
