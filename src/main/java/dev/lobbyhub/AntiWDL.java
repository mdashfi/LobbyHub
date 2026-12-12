package dev.lobbyhub;

import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * Tells the WorldDownloader mod (channel "wdl:init") that downloading is
 * not permitted, and optionally kicks users of the mod.
 */
public class AntiWDL implements PluginMessageListener {

    private final LobbyHub pl;

    public AntiWDL(LobbyHub pl) {
        this.pl = pl;
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!pl.getConfig().getBoolean("anti_world_downloader.enabled")) return;
        if (player.hasPermission("lobbyhub.wdl.bypass")) return;

        sendDisable(player);

        if (pl.getConfig().getBoolean("anti_world_downloader.kick")) {
            String reason = Util.color(pl.getConfig().getString("messages.wdl_kick", "World downloaders are not allowed."));
            player.getServer().getScheduler().runTask(pl, () -> {
                if (player.isOnline()) player.kickPlayer(reason);
            });
        }
    }

    private void sendDisable(Player p) {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            out.writeByte(0);        // packet id 0 (control)
            out.writeBoolean(false); // downloading allowed = false
            out.writeInt(0);         // save radius
            out.writeBoolean(false); // cancel on leave
            out.writeBoolean(false); // save chunks
            out.writeBoolean(false); // save tile entities
            out.writeBoolean(false); // save map data
            p.sendPluginMessage(pl, "wdl:control", bos.toByteArray());
        } catch (IOException e) {
            pl.getLogger().warning("Could not send WDL control packet: " + e.getMessage());
        }
    }
}
