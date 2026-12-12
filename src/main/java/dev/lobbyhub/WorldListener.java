package dev.lobbyhub;

import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.weather.WeatherChangeEvent;
import org.bukkit.projectiles.ProjectileSource;

import java.util.List;

public class WorldListener implements Listener {

    private final LobbyHub pl;

    public WorldListener(LobbyHub pl) {
        this.pl = pl;
    }

    private boolean on(String key, World w) {
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("world_settings." + key)) return false;
        List<String> ws = c.getStringList("world_settings.worlds");
        if (ws.isEmpty() || w == null) return true;
        for (String s : ws) if (s.equalsIgnoreCase(w.getName())) return true;
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (on("disable_block_break", e.getBlock().getWorld()) && !e.getPlayer().hasPermission("lobbyhub.build"))
            e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (on("disable_block_place", e.getBlock().getWorld()) && !e.getPlayer().hasPermission("lobbyhub.build"))
            e.setCancelled(true);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_BLOCK && a != Action.LEFT_CLICK_BLOCK) return;
        if (e.getClickedBlock() == null) return;
        Player p = e.getPlayer();
        if (!on("disable_block_interact", p.getWorld()) || p.hasPermission("lobbyhub.build")) return;
        String type = e.getClickedBlock().getType().name();
        for (String s : pl.getConfig().getStringList("world_settings.allowed_interact_blocks")) {
            if (s.equalsIgnoreCase(type)) return;
        }
        e.setCancelled(true);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Player p = (Player) e.getEntity();
        switch (e.getCause()) {
            case VOID:
                if (on("disable_void_death", p.getWorld())) {
                    e.setCancelled(true);
                    p.setFallDistance(0f);
                    p.teleport(pl.getSpawn());
                }
                break;
            case FALL:
                if (pl.launched.remove(p.getUniqueId()) || on("disable_fall_damage", p.getWorld()))
                    e.setCancelled(true);
                break;
            default:
                break;
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player)) return;
        Entity d = e.getDamager();
        Player att = null;
        if (d instanceof Player) {
            att = (Player) d;
        } else if (d instanceof Projectile) {
            ProjectileSource src = ((Projectile) d).getShooter();
            if (src instanceof Player) att = (Player) src;
        }
        if (att != null && on("disable_player_pvp", e.getEntity().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onWeather(WeatherChangeEvent e) {
        if (e.toWeatherState() && on("disable_weather_change", e.getWorld())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player && on("disable_item_pickup", e.getEntity().getWorld())
                && !e.getEntity().hasPermission("lobbyhub.build")) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (on("disable_item_drop", e.getPlayer().getWorld()) && !e.getPlayer().hasPermission("lobbyhub.build"))
            e.setCancelled(true);
    }

    @EventHandler
    public void onHunger(FoodLevelChangeEvent e) {
        HumanEntity h = e.getEntity();
        if (h instanceof Player && on("disable_hunger_loss", h.getWorld()) && e.getFoodLevel() < h.getFoodLevel()) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        String r = e.getSpawnReason().name();
        if (r.equals("CUSTOM") || r.equals("SPAWNER_EGG") || r.equals("COMMAND")) return;
        if (on("disable_mob_spawning", e.getLocation().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onSpread(BlockSpreadEvent e) {
        if (e.getNewState().getType().name().contains("FIRE") && on("disable_fire_spread", e.getBlock().getWorld()))
            e.setCancelled(true);
    }

    @EventHandler
    public void onIgnite(BlockIgniteEvent e) {
        BlockIgniteEvent.IgniteCause c = e.getCause();
        if ((c == BlockIgniteEvent.IgniteCause.SPREAD || c == BlockIgniteEvent.IgniteCause.LAVA)
                && on("disable_fire_spread", e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onBurn(BlockBurnEvent e) {
        if (on("disable_block_burning", e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onLeaves(LeavesDecayEvent e) {
        if (on("disable_leaf_decay", e.getBlock().getWorld())) e.setCancelled(true);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        if (on("disable_death_messages", e.getEntity().getWorld())) e.setDeathMessage(null);
    }
}
