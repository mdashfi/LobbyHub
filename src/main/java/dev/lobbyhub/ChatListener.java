package dev.lobbyhub;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerCommandSendEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatListener implements Listener {

    private final LobbyHub pl;

    public ChatListener(LobbyHub pl) {
        this.pl = pl;
    }

    // ---------- chat lock + anti swear ----------
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        if (pl.chatLocked && !p.hasPermission("lobbyhub.chat.bypass")) {
            e.setCancelled(true);
            pl.msg(p, "chat_is_locked");
            return;
        }
        FileConfiguration c = pl.getConfig();
        if (c.getBoolean("chat.anti_swear.enabled") && !p.hasPermission("lobbyhub.swear.bypass")
                && containsSwear(e.getMessage())) {
            e.setCancelled(true);
            pl.msg(p, "swear_blocked");
        }
    }

    private boolean containsSwear(String message) {
        FileConfiguration c = pl.getConfig();
        List<String> words = c.getStringList("chat.anti_swear.blocked_words");
        boolean partial = c.getBoolean("chat.anti_swear.partial_match");
        String s = message.toLowerCase(Locale.ROOT)
                .replace('0', 'o').replace('1', 'i').replace('3', 'e')
                .replace('4', 'a').replace('5', 's').replace('@', 'a').replace('$', 's');
        String compact = s.replaceAll("[^a-z]", "");
        String[] tokens = s.split("[^a-z]+");
        for (String w : words) {
            String word = w.toLowerCase(Locale.ROOT).trim();
            if (word.isEmpty()) continue;
            if (partial && compact.contains(word)) return true;
            for (String t : tokens) if (t.equals(word)) return true;
        }
        return false;
    }

    // ---------- custom commands + command blocker ----------
    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        String msg = e.getMessage();
        if (msg.length() < 2) return;
        String label = msg.substring(1).split(" ")[0].toLowerCase(Locale.ROOT);

        // custom commands
        ConfigurationSection cc = pl.getConfig().getConfigurationSection("custom_commands");
        if (cc != null) {
            for (String key : cc.getKeys(false)) {
                boolean match = key.equalsIgnoreCase(label);
                if (!match) {
                    for (String al : cc.getStringList(key + ".aliases")) {
                        if (al.equalsIgnoreCase(label)) {
                            match = true;
                            break;
                        }
                    }
                }
                if (!match) continue;
                e.setCancelled(true);
                String perm = cc.getString(key + ".permission", "");
                if (perm != null && !perm.isEmpty() && !p.hasPermission(perm)) {
                    pl.msg(p, "no_permission");
                    return;
                }
                Util.run(pl, p, cc.getStringList(key + ".actions"));
                return;
            }
        }

        // command blocker
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("chat.command_blocker.enabled") || p.hasPermission("lobbyhub.command.bypass")) return;
        boolean blocked = false;
        if (label.contains(":") && c.getBoolean("chat.command_blocker.block_namespaced", true)) blocked = true;
        if (!blocked) {
            for (String b : c.getStringList("chat.command_blocker.blocked_commands")) {
                if (b.equalsIgnoreCase(label)) {
                    blocked = true;
                    break;
                }
            }
        }
        if (blocked) {
            e.setCancelled(true);
            pl.msg(p, "command_blocked");
        }
    }

    // hide blocked commands from tab-complete
    @EventHandler
    public void onSend(PlayerCommandSendEvent e) {
        FileConfiguration c = pl.getConfig();
        Player p = e.getPlayer();
        if (!c.getBoolean("chat.command_blocker.enabled") || p.hasPermission("lobbyhub.command.bypass")) return;
        Set<String> blocked = new HashSet<>();
        for (String b : c.getStringList("chat.command_blocker.blocked_commands")) blocked.add(b.toLowerCase(Locale.ROOT));
        boolean ns = c.getBoolean("chat.command_blocker.block_namespaced", true);
        e.getCommands().removeIf(cmd -> blocked.contains(cmd.toLowerCase(Locale.ROOT)) || (ns && cmd.contains(":")));
    }
}
