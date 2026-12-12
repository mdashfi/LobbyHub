package dev.lobbyhub;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Per-player flicker-free sidebar scoreboard + tablist header/footer. */
public class BoardManager {

    private final LobbyHub pl;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private int frame = 0;

    public BoardManager(LobbyHub pl) {
        this.pl = pl;
    }

    public void updateScoreboards() {
        frame++;
        for (Player p : Bukkit.getOnlinePlayers()) update(p);
    }

    public void updateTabs() {
        for (Player p : Bukkit.getOnlinePlayers()) updateTab(p);
    }

    private static String entry(int i) {
        return "\u00a7" + Integer.toHexString(i) + "\u00a7r";
    }

    public void update(Player p) {
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("scoreboard.enabled") || Bukkit.getScoreboardManager() == null) return;

        List<String> lines = c.getStringList("scoreboard.lines");
        if (lines.size() > 15) lines = lines.subList(0, 15);

        Scoreboard sb = boards.get(p.getUniqueId());
        if (sb == null) {
            sb = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective created = sb.registerNewObjective("lobbyhub", Criteria.DUMMY, "Lobby");
            created.setDisplaySlot(DisplaySlot.SIDEBAR);
            boards.put(p.getUniqueId(), sb);
            p.setScoreboard(sb);
        }
        Objective o = sb.getObjective("lobbyhub");
        if (o == null) return;

        List<String> titles = new ArrayList<>();
        if (c.isList("scoreboard.title")) titles.addAll(c.getStringList("scoreboard.title"));
        else titles.add(c.getString("scoreboard.title", "&bLobby"));
        if (titles.isEmpty()) titles.add("&bLobby");
        o.setDisplayName(Util.ph(pl, p, titles.get(frame % titles.size())));

        for (int i = 0; i < lines.size(); i++) {
            String e = entry(i);
            Team t = sb.getTeam("l" + i);
            if (t == null) {
                t = sb.registerNewTeam("l" + i);
                t.addEntry(e);
            }
            try {
                t.setPrefix(Util.ph(pl, p, lines.get(i)));
            } catch (IllegalArgumentException ignored) {
                // line too long for this server version
            }
            o.getScore(e).setScore(lines.size() - i);
        }
        for (int i = lines.size(); i < 15; i++) {
            Team t = sb.getTeam("l" + i);
            if (t != null) {
                sb.resetScores(entry(i));
                t.unregister();
            }
        }
    }

    public void updateTab(Player p) {
        FileConfiguration c = pl.getConfig();
        if (!c.getBoolean("tablist.enabled")) return;
        StringBuilder h = new StringBuilder();
        StringBuilder f = new StringBuilder();
        List<String> hl = c.getStringList("tablist.header");
        List<String> fl = c.getStringList("tablist.footer");
        for (int i = 0; i < hl.size(); i++) h.append(i > 0 ? "\n" : "").append(Util.ph(pl, p, hl.get(i)));
        for (int i = 0; i < fl.size(); i++) f.append(i > 0 ? "\n" : "").append(Util.ph(pl, p, fl.get(i)));
        p.setPlayerListHeaderFooter(h.toString(), f.toString());
    }

    public void remove(Player p) {
        boards.remove(p.getUniqueId());
    }

    public void clearAll() {
        if (Bukkit.getScoreboardManager() != null) {
            for (UUID id : boards.keySet()) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
            }
        }
        boards.clear();
    }
}
