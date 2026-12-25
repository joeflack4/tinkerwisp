package dev.tinkerwisp.server;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Who may ask the helper for what. */
public final class Permissions {
    private Permissions() {
    }

    /** The host of a singleplayer (or LAN) world, an operator, or anyone if the config says so. */
    public static boolean mayUse(boolean host, boolean operator, boolean allowEveryone) {
        return host || operator || allowEveryone;
    }

    /** Blocks, time and weather are cheats outside creative mode. */
    public static boolean mayCheat(boolean creative, boolean operator, boolean cheatsOn) {
        return creative || operator || cheatsOn;
    }

    static boolean mayUse(ServerPlayer player, ServerConfig config) {
        MinecraftServer server = player.server;
        return !player.isSpectator() && mayUse(server.isSingleplayerOwner(player.getGameProfile()),
                player.hasPermissions(2), config.allowEveryone);
    }

    static boolean mayCheat(ServerPlayer player) {
        return mayCheat(player.isCreative(), player.hasPermissions(2), player.server.getWorldData().isAllowCommands());
    }
}
