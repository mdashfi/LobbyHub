package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public class PlayerListener implements Listener {

    private final LobbyHub pl;
    private final NamespacedKey itemKey;
    private final Map<UUID, Long> cooldown = new HashMap<>();

    public PlayerListener(LobbyHub pl) {
        this.pl = pl;
        this.itemKey = new NamespacedKey(pl, "join_item");
    }

    // ===================== JOIN / QUIT =====================
    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        String jm = pl.getConfig().getString("join_events.join_message", "");
        e.setJoinMessage(jm == null || jm.isEmpty() ? null : Util.ph(pl, p, jm));

        for (UUID id : pl.hiders) {
            Player o = Bukkit.getPlayer(id);
            if (o != null && !o.equals(p)) o.hidePlayer(pl, p);
        }
        if (!p.hasPermission("lobbyhub.vanish.see")) {
            for (UUID id : pl.vanished) {
                Player v = Bukkit.getPlayer(id);
                if (v != null) p.hidePlayer(pl, v);
            }
        }
        Bukkit.getScheduler().runTaskLater(pl, () -> setup(p), 2L);
    }

    private void setup(Player p) {
        if (!p.isOnline()) return;
        FileConfiguration c = pl.getConfig();

        if (c.getBoolean("join_events.teleport_to_spawn", true)) p.teleport(pl.getSpawn());
        String gm = c.getString("join_events.gamemode", "");
        if (gm != null && !gm.isEmpty()) {
            try {
                p.setGameMode(GameMode.valueOf(gm.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (c.getBoolean("join_events.heal", true)) {
            p.setHealth(p.getMaxHealth());
            p.setFoodLevel(20);
            p.setFireTicks(0);
        }
        if (c.getBoolean("join_events.clear_chat")) {
            for (int i = 0; i < 100; i++) p.sendMessage(" ");
        }
        if (c.getBoolean("join_items.enabled", true)) giveItems(p);

        if (c.getBoolean("join_events.motd.enabled")) {
            for (String l : c.getStringList("join_events.motd.lines")) p.sendMessage(Util.ph(pl, p, l));
        }
        if (c.getBoolean("join_events.title.enabled")) {
            p.sendTitle(Util.ph(pl, p, c.getString("join_events.title.title", "")),
                    Util.ph(pl, p, c.getString("join_events.title.subtitle", "")),
                    c.getInt("join_events.title.fade_in", 10),
                    c.getInt("join_events.title.stay", 60),
                    c.getInt("join_events.title.fade_out", 10));
        }
        if (c.getBoolean("join_events.sound.enabled")) {
            p.playSound(p.getLocation(),
                    c.getString("join_events.sound.name", "entity.player.levelup").toLowerCase(Locale.ROOT),
                    (float) c.getDouble("join_events.sound.volume", 1.0),
                    (float) c.getDouble("join_events.sound.pitch", 1.0));
        }
        if (c.getBoolean("join_events.firework.enabled")) {
            ConfigurationSection fs = c.getConfigurationSection("join_events.firework");
            if (fs != null) Util.firework(pl, p.getLocation(), fs);
        }
        if (c.getBoolean("double_jump.enabled") && isSurvivalLike(p)) p.setAllowFlight(true);

        pl.boards.update(p);
        pl.boards.updateTab(p);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        String qm = pl.getConfig().getString("join_events.quit_message", "");
        e.setQuitMessage(qm == null || qm.isEmpty() ? null : Util.ph(pl, p, qm));
        UUID id = p.getUniqueId();
        pl.hiders.remove(id);
        pl.vanished.remove(id);
        pl.flyMode.remove(id);
        pl.launched.remove(id);
        cooldown.remove(id);
        pl.boards.remove(p);
    }

    // ===================== JOIN ITEMS =====================
    public void giveItems(Player p) {
        ConfigurationSection items = pl.getConfig().getConfigurationSection("join_items.items");
        if (items == null) return;
        if (pl.getConfig().getBoolean("join_items.clear_inventory")) p.getInventory().clear();
        for (String id : items.getKeys(false)) {
            ConfigurationSection s = items.getConfigurationSection(id);
            if (s == null || !s.getBoolean("give_on_join", true)) continue;
            String perm = s.getString("permission", "");
            if (perm != null && !perm.isEmpty() && !p.hasPermission(perm)) continue;
            ItemStack it = Util.item(pl, p, s);
            ItemMeta m = it.getItemMeta();
            if (m != null) {
                m.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id);
                it.setItemMeta(m);
            }
            int slot = s.getInt("slot", 0);
            if (slot >= 0 && slot <= 40) p.getInventory().setItem(slot, it);
        }
    }

    private String itemId(ItemStack it) {
        if (it == null || !it.hasItemMeta()) return null;
        ItemMeta m = it.getItemMeta();
        return m == null ? null : m.getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
    }

    private boolean locked(Player p) {
        return pl.getConfig().getBoolean("join_items.lock_items", true) && !p.hasPermission("lobbyhub.items.bypass");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUseItem(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        String id = itemId(e.getItem());
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        long now = System.currentTimeMillis();
        Long last = cooldown.get(p.getUniqueId());
        if (last != null && now - last < 300) return;
        cooldown.put(p.getUniqueId(), now);
        ConfigurationSection s = pl.getConfig().getConfigurationSection("join_items.items." + id);
        if (s != null) Util.run(pl, p, s.getStringList("actions"));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        if (!locked(p)) return;
        if (itemId(e.getCurrentItem()) != null || itemId(e.getCursor()) != null) {
            e.setCancelled(true);
            return;
        }
        if (e.getClick() == ClickType.NUMBER_KEY && e.getHotbarButton() >= 0
                && itemId(p.getInventory().getItem(e.getHotbarButton())) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onDropItem(PlayerDropItemEvent e) {
        if (locked(e.getPlayer()) && itemId(e.getItemDrop().getItemStack()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (locked(e.getPlayer())
                && (itemId(e.getMainHandItem()) != null || itemId(e.getOffHandItem()) != null)) e.setCancelled(true);
    }

    // ===================== DOUBLE JUMP =====================
    private boolean isSurvivalLike(Player p) {
        GameMode g = p.getGameMode();
        return g == GameMode.SURVIVAL || g == GameMode.ADVENTURE;
    }

    @EventHandler
    public void onToggleFlight(PlayerToggleFlightEvent e) {
        Player p = e.getPlayer();
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("double_jump.enabled") || !e.isFlying()) return;
        if (pl.flyMode.contains(p.getUniqueId()) || !isSurvivalLike(p)) return;
        e.setCancelled(true);
        p.setAllowFlight(false);
        p.setFlying(false);
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() > 0) v.normalize();
        v.multiply(c.getDouble("double_jump.power", 1.2)).setY(c.getDouble("double_jump.height", 0.9));
        p.setVelocity(v);
        String snd = c.getString("double_jump.sound", "");
        if (snd != null && !snd.isEmpty()) p.playSound(p.getLocation(), snd.toLowerCase(Locale.ROOT), 1f, 1f);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!pl.getConfig().getBoolean("double_jump.enabled") || p.getAllowFlight()) return;
        if (pl.flyMode.contains(p.getUniqueId()) || !isSurvivalLike(p)) return;
        Block below = p.getLocation().clone().subtract(0, 0.1, 0).getBlock();
        if (below.getType().isSolid()) p.setAllowFlight(true);
    }

    // ===================== LAUNCHPADS =====================
    @EventHandler
    public void onPlate(PlayerInteractEvent e) {
        if (e.getAction() != Action.PHYSICAL) return;
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("launchpad.enabled")) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Material plate = Material.matchMaterial(c.getString("launchpad.plate_material", "STONE_PRESSURE_PLATE"));
        if (plate == null || b.getType() != plate) return;
        String below = c.getString("launchpad.block_below", "");
        if (below != null && !below.isEmpty()
                && !b.getRelative(BlockFace.DOWN).getType().name().equalsIgnoreCase(below)) return;

        Player p = e.getPlayer();
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() > 0) v.normalize();
        v.multiply(c.getDouble("launchpad.power", 2.0)).setY(c.getDouble("launchpad.height", 1.0));
        p.setVelocity(v);
        pl.launched.add(p.getUniqueId());
        Bukkit.getScheduler().runTaskLater(pl, () -> pl.launched.remove(p.getUniqueId()), 100L);
        Util.run(pl, p, c.getStringList("launchpad.actions"));
    }
}
