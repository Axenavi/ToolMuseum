package com.axena.toolmuseum;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.HexFormat;
import java.util.UUID;

/** Offers players the textures for broken tools. Without them, broken tools look like normal ones. */
final class BrokenToolsPack implements Listener {

    /** Points at a tag, so the file never changes and always fits the hash. */
    static final String URL = "https://raw.githubusercontent.com/Axenavi/ToolMuseum/v1.1.0/resource-pack/broken-tools.zip";
    static final String SHA1 = "3d5d6612adc6802e748a7046965ef23cb67b5e63";
    private static final UUID ID = UUID.fromString("5b8f0f0e-6c0e-4c53-9d0b-7a4d1f6f2a11");

    private boolean enabled;

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (enabled) offer(event.getPlayer());
    }

    private static void offer(Player player) {
        player.addResourcePack(ID, URL, HexFormat.of().parseHex(SHA1), "Shows broken tools with their own look.", false);
    }
}
