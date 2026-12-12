package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Simple armor-stand based holograms (BETA). */
public class HologramManager {

    private static class Holo {
        final String name;
        Location loc;
        List<String> lines;
        final List<UUID> stands = new ArrayList<>();

        Holo(String name, Location loc, List<String> lines) {
            this.name = name;
            this.loc = loc;
            this.lines = lines;
        }
    }

    private final LobbyHub pl;
    private final Map<String, Holo> holos = new LinkedHashMap<>();
    private File file;

    public HologramManager(LobbyHub pl) {
        this.pl = pl;
    }

    public List<String> names() {
        return new ArrayList<>(holos.keySet());
    }

    public void load() {
        despawnAll();
        holos.clear();
        file = new File(pl.getDataFolder(), "holograms.yml");
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("holograms");
        if (s == null) return;
        for (String key : s.getKeys(false)) {
            ConfigurationSection h = s.getConfigurationSection(key);
            if (h == null) continue;
            World w = Bukkit.getWorld(h.getString("world", ""));
            if (w == null) continue;
            Location l = new Location(w, h.getDouble("x"), h.getDouble("y"), h.getDouble("z"));
            holos.put(key.toLowerCase(), new Holo(key.toLowerCase(), l, new ArrayList<>(h.getStringList("lines"))));
        }
        ensure();
    }

    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Holo h : holos.values()) {
            String b = "holograms." + h.name + ".";
            y.set(b + "world", h.loc.getWorld().getName());
            y.set(b + "x", h.loc.getX());
            y.set(b + "y", h.loc.getY());
            y.set(b + "z", h.loc.getZ());
            y.set(b + "lines", h.lines);
        }
        try {
            y.save(file);
        } catch (IOException e) {
            pl.getLogger().warning("Could not save holograms.yml: " + e.getMessage());
        }
    }

    private boolean chunkLoaded(Location l) {
        World w = l.getWorld();
        return w != null && w.isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4);
    }

    private void despawn(Holo h) {
        for (UUID id : h.stands) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        h.stands.clear();
    }

    public void despawnAll() {
        for (Holo h : holos.values()) despawn(h);
    }

    private void spawn(Holo h) {
        despawn(h);
        if (!chunkLoaded(h.loc)) return;
        World w = h.loc.getWorld();
        double y = h.loc.getY();
        for (String line : h.lines) {
            final String text = Util.ph(pl, null, line);
            Location l = new Location(w, h.loc.getX(), y, h.loc.getZ());
            ArmorStand as = w.spawn(l, ArmorStand.class, a -> {
                a.setMarker(true);
                a.setVisible(false);
                a.setGravity(false);
                a.setInvulnerable(true);
                a.setSmall(true);
                a.setCustomName(text);
                a.setCustomNameVisible(true);
                a.setPersistent(false);
            });
            h.stands.add(as.getUniqueId());
            y -= 0.27;
        }
    }

    /** Re-spawns holograms whose entities are missing (chunk reloads etc.). */
    public void ensure() {
        for (Holo h : holos.values()) {
            if (h.lines.isEmpty() || !chunkLoaded(h.loc)) continue;
            boolean ok = h.stands.size() == h.lines.size();
            if (ok) {
                for (UUID id : h.stands) {
                    Entity e = Bukkit.getEntity(id);
                    if (e == null || e.isDead()) {
                        ok = false;
                        break;
                    }
                }
            }
            if (!ok) spawn(h);
        }
    }

    // ---------- API for commands ----------
    public boolean create(String name, Location loc) {
        name = name.toLowerCase();
        if (holos.containsKey(name)) return false;
        List<String> lines = new ArrayList<>();
        lines.add("&bNew hologram &7- &f/hologram addline " + name + " <text>");
        Holo h = new Holo(name, loc.clone(), lines);
        holos.put(name, h);
        spawn(h);
        save();
        return true;
    }

    public boolean delete(String name) {
        Holo h = holos.remove(name.toLowerCase());
        if (h == null) return false;
        despawn(h);
        save();
        return true;
    }

    public boolean addLine(String name, String text) {
        Holo h = holos.get(name.toLowerCase());
        if (h == null) return false;
        h.lines.add(text);
        spawn(h);
        save();
        return true;
    }

    public boolean setLine(String name, int line, String text) {
        Holo h = holos.get(name.toLowerCase());
        if (h == null || line < 1 || line > h.lines.size()) return false;
        h.lines.set(line - 1, text);
        spawn(h);
        save();
        return true;
    }

    public boolean removeLine(String name, int line) {
        Holo h = holos.get(name.toLowerCase());
        if (h == null || line < 1 || line > h.lines.size()) return false;
        h.lines.remove(line - 1);
        spawn(h);
        save();
        return true;
    }

    public boolean move(String name, Location loc) {
        Holo h = holos.get(name.toLowerCase());
        if (h == null) return false;
        h.loc = loc.clone();
        spawn(h);
        save();
        return true;
    }

    public int lineCount(String name) {
        Holo h = holos.get(name.toLowerCase());
        return h == null ? -1 : h.lines.size();
    }
}
