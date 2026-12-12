package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class CommandHandler implements TabExecutor {

    private final LobbyHub pl;

    public CommandHandler(LobbyHub pl) {
        this.pl = pl;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String n = cmd.getName().toLowerCase(Locale.ROOT);
        if (!n.equals("lobbyhub")) {
            for (String d : pl.getConfig().getStringList("command_manager.disabled_commands")) {
                if (d.equalsIgnoreCase(n)) {
                    pl.msg(s, "command_disabled");
                    return true;
                }
            }
        }
        switch (n) {
            case "lobbyhub": return main(s, a);
            case "lobby": return lobby(s);
            case "setlobby": return setLobby(s);
            case "gamemode": return gamemode(s, a);
            case "fly": return fly(s, a);
            case "vanish": return vanish(s);
            case "lockchat": return lockChat(s);
            case "clearchat": return clearChat(s);
            case "hologram": return hologram(s, a);
            case "menu": return menu(s, a);
            default: return false;
        }
    }

    private boolean perm(CommandSender s, String p) {
        if (s.hasPermission(p)) return true;
        pl.msg(s, "no_permission");
        return false;
    }

    private Player player(CommandSender s) {
        if (s instanceof Player) return (Player) s;
        pl.msg(s, "player_only");
        return null;
    }

    private boolean usage(CommandSender s, String u) {
        pl.msg(s, "usage", "%usage%", u);
        return true;
    }

    // ---------- /lobbyhub ----------
    private boolean main(CommandSender s, String[] a) {
        if (a.length >= 1 && a[0].equalsIgnoreCase("reload")) {
            if (!perm(s, "lobbyhub.admin")) return true;
            pl.reload();
            pl.msg(s, "reloaded");
            return true;
        }
        s.sendMessage(Util.color("&b&lLobbyHub &7v" + pl.getDescription().getVersion()));
        s.sendMessage(Util.color("&7/lobbyhub reload &8- &fReload config & menus"));
        s.sendMessage(Util.color("&7/lobby, /setlobby, /gamemode, /fly, /vanish"));
        s.sendMessage(Util.color("&7/lockchat, /clearchat, /hologram, /menu"));
        return true;
    }

    // ---------- /lobby /setlobby ----------
    private boolean lobby(CommandSender s) {
        Player p = player(s);
        if (p == null) return true;
        p.teleport(pl.getSpawn());
        pl.msg(p, "teleported");
        return true;
    }

    private boolean setLobby(CommandSender s) {
        Player p = player(s);
        if (p == null || !perm(s, "lobbyhub.setlobby")) return true;
        pl.setSpawn(p.getLocation());
        pl.msg(p, "spawn_set");
        return true;
    }

    // ---------- /gamemode ----------
    private GameMode parseGm(String s) {
        switch (s.toLowerCase(Locale.ROOT)) {
            case "0": case "s": case "survival": return GameMode.SURVIVAL;
            case "1": case "c": case "creative": return GameMode.CREATIVE;
            case "2": case "a": case "adventure": return GameMode.ADVENTURE;
            case "3": case "sp": case "spectator": return GameMode.SPECTATOR;
            default: return null;
        }
    }

    private boolean gamemode(CommandSender s, String[] a) {
        if (!perm(s, "lobbyhub.gamemode")) return true;
        if (a.length < 1) return usage(s, "/gamemode <mode> [player]");
        GameMode gm = parseGm(a[0]);
        if (gm == null) return usage(s, "/gamemode <survival|creative|adventure|spectator> [player]");
        Player t;
        if (a.length >= 2) {
            if (!perm(s, "lobbyhub.gamemode.others")) return true;
            t = Bukkit.getPlayerExact(a[1]);
            if (t == null) {
                pl.msg(s, "unknown_player");
                return true;
            }
        } else {
            t = player(s);
            if (t == null) return true;
        }
        t.setGameMode(gm);
        String mode = gm.name().toLowerCase(Locale.ROOT);
        pl.msg(t, "gamemode_set", "%mode%", mode);
        if (!t.equals(s)) pl.msg(s, "gamemode_other", "%player%", t.getName(), "%mode%", mode);
        return true;
    }

    // ---------- /fly ----------
    private boolean fly(CommandSender s, String[] a) {
        if (!perm(s, "lobbyhub.fly")) return true;
        Player t;
        if (a.length >= 1) {
            if (!perm(s, "lobbyhub.fly.others")) return true;
            t = Bukkit.getPlayerExact(a[0]);
            if (t == null) {
                pl.msg(s, "unknown_player");
                return true;
            }
        } else {
            t = player(s);
            if (t == null) return true;
        }
        boolean on = pl.toggleFly(t);
        pl.msg(t, on ? "fly_on" : "fly_off");
        if (!t.equals(s)) pl.msg(s, on ? "fly_on" : "fly_off");
        return true;
    }

    // ---------- /vanish ----------
    private boolean vanish(CommandSender s) {
        Player p = player(s);
        if (p == null || !perm(s, "lobbyhub.vanish")) return true;
        pl.msg(p, pl.toggleVanish(p) ? "vanish_on" : "vanish_off");
        return true;
    }

    // ---------- /lockchat /clearchat ----------
    private boolean lockChat(CommandSender s) {
        if (!perm(s, "lobbyhub.lockchat")) return true;
        pl.chatLocked = !pl.chatLocked;
        String key = pl.chatLocked ? "chat_locked" : "chat_unlocked";
        for (Player o : Bukkit.getOnlinePlayers()) pl.msg(o, key);
        if (!(s instanceof Player)) pl.msg(s, key);
        return true;
    }

    private boolean clearChat(CommandSender s) {
        if (!perm(s, "lobbyhub.clearchat")) return true;
        int lines = pl.getConfig().getInt("chat.clear_chat_lines", 100);
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.hasPermission("lobbyhub.chat.bypass")) for (int i = 0; i < lines; i++) o.sendMessage(" ");
            pl.msg(o, "chat_cleared", "%player%", s.getName());
        }
        return true;
    }

    // ---------- /menu ----------
    private boolean menu(CommandSender s, String[] a) {
        Player p = player(s);
        if (p == null) return true;
        if (a.length < 1) return usage(s, "/menu <id>");
        if (!pl.menus.open(p, a[0])) pl.msg(p, "menu_not_found");
        return true;
    }

    // ---------- /hologram ----------
    private String join(String[] a, int from) {
        return String.join(" ", Arrays.copyOfRange(a, from, a.length));
    }

    private boolean hologram(CommandSender s, String[] a) {
        if (!perm(s, "lobbyhub.hologram")) return true;
        if (a.length < 1) {
            s.sendMessage(Util.color("&b/hologram &7create|delete|addline|setline|removeline|movehere|list"));
            return true;
        }
        HologramManager hm = pl.holograms;
        String sub = a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list":
                s.sendMessage(Util.color("&bHolograms: &f" + String.join(", ", hm.names())));
                return true;
            case "create": {
                Player p = player(s);
                if (p == null) return true;
                if (a.length < 2) return usage(s, "/hologram create <name>");
                s.sendMessage(Util.color(hm.create(a[1], p.getLocation()) ? "&aHologram created." : "&cAlready exists."));
                return true;
            }
            case "delete":
                if (a.length < 2) return usage(s, "/hologram delete <name>");
                s.sendMessage(Util.color(hm.delete(a[1]) ? "&aHologram deleted." : "&cNot found."));
                return true;
            case "addline":
                if (a.length < 3) return usage(s, "/hologram addline <name> <text>");
                s.sendMessage(Util.color(hm.addLine(a[1], join(a, 2)) ? "&aLine added." : "&cNot found."));
                return true;
            case "setline":
                if (a.length < 4) return usage(s, "/hologram setline <name> <line> <text>");
                try {
                    boolean ok = hm.setLine(a[1], Integer.parseInt(a[2]), join(a, 3));
                    s.sendMessage(Util.color(ok ? "&aLine updated." : "&cInvalid hologram or line."));
                } catch (NumberFormatException e) {
                    s.sendMessage(Util.color("&cLine must be a number."));
                }
                return true;
            case "removeline":
                if (a.length < 3) return usage(s, "/hologram removeline <name> <line>");
                try {
                    boolean ok = hm.removeLine(a[1], Integer.parseInt(a[2]));
                    s.sendMessage(Util.color(ok ? "&aLine removed." : "&cInvalid hologram or line."));
                } catch (NumberFormatException e) {
                    s.sendMessage(Util.color("&cLine must be a number."));
                }
                return true;
            case "movehere": {
                Player p = player(s);
                if (p == null) return true;
                if (a.length < 2) return usage(s, "/hologram movehere <name>");
                s.sendMessage(Util.color(hm.move(a[1], p.getLocation()) ? "&aHologram moved." : "&cNot found."));
                return true;
            }
            default:
                return usage(s, "/hologram <create|delete|addline|setline|removeline|movehere|list>");
        }
    }

    // ---------- tab complete ----------
    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        String n = cmd.getName().toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        if (n.equals("gamemode") && a.length == 1) out.addAll(Arrays.asList("survival", "creative", "adventure", "spectator"));
        else if ((n.equals("gamemode") && a.length == 2) || (n.equals("fly") && a.length == 1)) return null;
        else if (n.equals("lobbyhub") && a.length == 1) out.addAll(Arrays.asList("reload", "help"));
        else if (n.equals("menu") && a.length == 1) out.addAll(pl.menus.ids());
        else if (n.equals("hologram")) {
            if (a.length == 1) out.addAll(Arrays.asList("create", "delete", "addline", "setline", "removeline", "movehere", "list"));
            else if (a.length == 2 && !a[0].equalsIgnoreCase("create") && !a[0].equalsIgnoreCase("list")) out.addAll(pl.holograms.names());
        }
        String last = a.length > 0 ? a[a.length - 1].toLowerCase(Locale.ROOT) : "";
        out.removeIf(x -> !x.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}
