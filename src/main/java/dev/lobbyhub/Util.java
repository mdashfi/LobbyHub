package dev.lobbyhub;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Util {

    private Util() {}

    private static final Pattern HEX = Pattern.compile("&#([A-Fa-f0-9]{6})");

    // ---------- text ----------
    public static String color(String s) {
        if (s == null) return "";
        Matcher m = HEX.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            m.appendReplacement(sb, Matcher.quoteReplacement(ChatColor.of("#" + m.group(1)).toString()));
        }
        m.appendTail(sb);
        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    public static String rawPh(LobbyHub pl, Player p, String s) {
        if (s == null) return "";
        if (p != null) {
            s = s.replace("%player%", p.getName())
                    .replace("%displayname%", p.getDisplayName())
                    .replace("%world%", p.getWorld().getName());
        }
        s = s.replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%max%", String.valueOf(Bukkit.getMaxPlayers()));
        if (pl.papi) {
            try {
                s = me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(p, s);
            } catch (Throwable ignored) {
            }
        }
        return s;
    }

    public static String ph(LobbyHub pl, Player p, String s) {
        return color(rawPh(pl, p, s));
    }

    public static List<String> ph(LobbyHub pl, Player p, List<String> l) {
        List<String> out = new ArrayList<>();
        for (String s : l) out.add(ph(pl, p, s));
        return out;
    }

    private static float f(String s, float def) {
        try {
            return Float.parseFloat(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    // ---------- reflection helper (works on class AND interface registries) ----------
    private static Object byKey(String cls, String key) {
        try {
            Class<?> c = Class.forName(cls);
            return c.getMethod("getByKey", NamespacedKey.class).invoke(null, NamespacedKey.minecraft(key));
        } catch (Throwable t) {
            return null;
        }
    }

    // ---------- items ----------
    public static ItemStack item(LobbyHub pl, Player p, ConfigurationSection s) {
        Material m = Material.matchMaterial(s.getString("material", "STONE"));
        if (m == null || m.isAir()) m = Material.STONE;
        ItemStack it = new ItemStack(m, Math.max(1, s.getInt("amount", 1)));
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        String name = s.getString("name");
        if (name != null) meta.setDisplayName(ph(pl, p, name));
        List<String> lore = s.getStringList("lore");
        if (!lore.isEmpty()) meta.setLore(ph(pl, p, lore));
        if (s.getBoolean("glow")) {
            Object e = byKey("org.bukkit.enchantments.Enchantment", "unbreaking");
            if (e instanceof Enchantment) meta.addEnchant((Enchantment) e, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (meta instanceof SkullMeta && s.contains("skull_owner")) {
            String owner = rawPh(pl, p, s.getString("skull_owner", ""));
            try {
                ((SkullMeta) meta).setOwningPlayer(Bukkit.getOfflinePlayer(owner));
            } catch (Throwable ignored) {
            }
        }
        it.setItemMeta(meta);
        return it;
    }

    // ---------- firework ----------
    public static void firework(LobbyHub pl, Location loc, ConfigurationSection s) {
        if (loc.getWorld() == null) return;
        FireworkEffect.Builder b = FireworkEffect.builder();
        List<String> cols = s.getStringList("colors");
        if (cols.isEmpty()) cols.add("RED");
        for (String n : cols) {
            try {
                b.withColor(DyeColor.valueOf(n.toUpperCase(Locale.ROOT)).getFireworkColor());
            } catch (IllegalArgumentException ignored) {
            }
        }
        try {
            b.with(FireworkEffect.Type.valueOf(s.getString("type", "BALL_LARGE").toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
        }
        b.flicker(s.getBoolean("flicker", true)).trail(s.getBoolean("trail", false));
        Firework fw = loc.getWorld().spawn(loc, Firework.class);
        FireworkMeta fm = fw.getFireworkMeta();
        fm.addEffect(b.build());
        int power = s.getInt("power", 0);
        fm.setPower(Math.max(0, power));
        fw.setFireworkMeta(fm);
        if (power <= 0) Bukkit.getScheduler().runTaskLater(pl, fw::detonate, 2L);
    }

    // ---------- actions ----------
    public static void run(LobbyHub pl, Player p, List<String> actions) {
        if (actions == null) return;
        for (String a : actions) run(pl, p, a);
    }

    public static void run(LobbyHub pl, Player p, String raw) {
        if (raw == null || raw.trim().isEmpty()) return;
        String tag = "";
        String arg = raw.trim();
        if (arg.startsWith("[")) {
            int e = arg.indexOf(']');
            if (e > 0) {
                tag = arg.substring(1, e).toUpperCase(Locale.ROOT);
                arg = arg.substring(e + 1).trim();
            }
        }
        String text = ph(pl, p, arg);
        String cmd = rawPh(pl, p, arg);
        if (cmd.startsWith("/")) cmd = cmd.substring(1);

        if (tag.equals("CONSOLE")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
            return;
        }
        if (tag.equals("BROADCAST")) {
            Bukkit.broadcastMessage(text);
            return;
        }
        if (p == null) return;

        switch (tag) {
            case "PLAYER":
                p.performCommand(cmd);
                break;
            case "TITLE": {
                String[] a = text.split(";", 2);
                p.sendTitle(a[0], a.length > 1 ? a[1] : "", 10, 60, 10);
                break;
            }
            case "ACTIONBAR":
                p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(text));
                break;
            case "SOUND": {
                String[] a = arg.split(";");
                p.playSound(p.getLocation(), a[0].trim().toLowerCase(Locale.ROOT),
                        a.length > 1 ? f(a[1], 1f) : 1f, a.length > 2 ? f(a[2], 1f) : 1f);
                break;
            }
            case "SERVER":
                connect(pl, p, arg);
                break;
            case "MENU":
                if (!pl.menus.open(p, arg)) pl.msg(p, "menu_not_found");
                break;
            case "CLOSE":
                p.closeInventory();
                break;
            case "GAMEMODE":
                try {
                    p.setGameMode(GameMode.valueOf(arg.toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException ignored) {
                }
                break;
            case "TELEPORT":
                p.teleport(pl.getSpawn());
                break;
            case "EFFECT": {
                String[] a = arg.split(";");
                Object t = byKey("org.bukkit.potion.PotionEffectType", a[0].trim().toLowerCase(Locale.ROOT));
                if (t instanceof PotionEffectType) {
                    int dur = a.length > 1 ? (int) f(a[1], 10) : 10;
                    int amp = a.length > 2 ? (int) f(a[2], 0) : 0;
                    p.addPotionEffect(new PotionEffect((PotionEffectType) t, dur * 20, amp));
                }
                break;
            }
            case "FIREWORK": {
                ConfigurationSection fs = pl.getConfig().getConfigurationSection("join_events.firework");
                if (fs != null) firework(pl, p.getLocation(), fs);
                break;
            }
            case "HIDER":
                pl.toggleHider(p);
                break;
            default:
                p.sendMessage(text);
        }
    }

    public static void connect(LobbyHub pl, Player p, String server) {
        try {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(b);
            o.writeUTF("Connect");
            o.writeUTF(server.trim());
            p.sendPluginMessage(pl, "BungeeCord", b.toByteArray());
        } catch (Exception e) {
            pl.getLogger().warning("Could not connect to server " + server + ": " + e.getMessage());
        }
    }
}
