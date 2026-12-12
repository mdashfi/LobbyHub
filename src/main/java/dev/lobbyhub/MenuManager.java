package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class MenuManager implements Listener {

    public static class Holder implements InventoryHolder {
        final String id;
        final Map<Integer, ConfigurationSection> slots = new HashMap<>();
        Inventory inv;

        Holder(String id) {
            this.id = id;
        }

        @Override
        public Inventory getInventory() {
            return inv;
        }
    }

    private final LobbyHub pl;
    private final Map<String, YamlConfiguration> menus = new LinkedHashMap<>();
    private final Map<UUID, Holder> opened = new HashMap<>();

    public MenuManager(LobbyHub pl) {
        this.pl = pl;
    }

    public Set<String> ids() {
        return menus.keySet();
    }

    public void load() {
        menus.clear();
        File dir = new File(pl.getDataFolder(), "menus");
        dir.mkdirs();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".yml"));
        if (files == null) return;
        for (File f : files) {
            String id = f.getName().substring(0, f.getName().length() - 4).toLowerCase();
            menus.put(id, YamlConfiguration.loadConfiguration(f));
        }
        pl.getLogger().info("Loaded " + menus.size() + " menu(s).");
    }

    public boolean open(Player p, String id) {
        YamlConfiguration cfg = menus.get(id.toLowerCase());
        if (cfg == null) return false;
        int rows = Math.max(1, Math.min(6, cfg.getInt("rows", 3)));
        Holder h = new Holder(id.toLowerCase());
        h.inv = Bukkit.createInventory(h, rows * 9, Util.ph(pl, p, cfg.getString("title", "Menu")));
        fill(p, cfg, h);
        p.openInventory(h.inv);
        opened.put(p.getUniqueId(), h);
        Util.run(pl, p, cfg.getStringList("open_actions"));
        return true;
    }

    private void fill(Player p, YamlConfiguration cfg, Holder h) {
        h.slots.clear();
        Inventory inv = h.inv;
        inv.clear();
        ConfigurationSection fill = cfg.getConfigurationSection("filler");
        if (fill != null) {
            ItemStack f = Util.item(pl, p, fill);
            for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, f);
        }
        ConfigurationSection items = cfg.getConfigurationSection("items");
        if (items == null) return;
        for (String key : items.getKeys(false)) {
            ConfigurationSection s = items.getConfigurationSection(key);
            if (s == null) continue;
            ItemStack it = Util.item(pl, p, s);
            List<Integer> slots = new ArrayList<>();
            if (s.isList("slots")) slots.addAll(s.getIntegerList("slots"));
            else slots.add(s.getInt("slot", 0));
            for (int sl : slots) {
                if (sl >= 0 && sl < inv.getSize()) {
                    inv.setItem(sl, it);
                    h.slots.put(sl, s);
                }
            }
        }
    }

    /** Refresh placeholders of open menus (menu option "update: true"). */
    public void refresh() {
        for (Map.Entry<UUID, Holder> en : new HashMap<>(opened).entrySet()) {
            Player p = Bukkit.getPlayer(en.getKey());
            YamlConfiguration cfg = menus.get(en.getValue().id);
            if (p == null || cfg == null) continue;
            if (cfg.getBoolean("update", false)) fill(p, cfg, en.getValue());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getInventory();
        if (!(top.getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != top) return;
        Player p = (Player) e.getWhoClicked();
        Holder h = (Holder) top.getHolder();
        ConfigurationSection s = h.slots.get(e.getSlot());
        if (s == null) return;
        String perm = s.getString("permission", "");
        if (perm != null && !perm.isEmpty() && !p.hasPermission(perm)) {
            pl.msg(p, "no_permission");
            return;
        }
        List<String> acts;
        if (e.isRightClick() && s.contains("right_click_actions")) acts = s.getStringList("right_click_actions");
        else if (e.isLeftClick() && s.contains("left_click_actions")) acts = s.getStringList("left_click_actions");
        else acts = s.getStringList("actions");
        Util.run(pl, p, acts);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getInventory().getHolder() instanceof Holder) {
            Holder cur = opened.get(e.getPlayer().getUniqueId());
            if (cur == e.getInventory().getHolder()) opened.remove(e.getPlayer().getUniqueId());
        }
    }
}
