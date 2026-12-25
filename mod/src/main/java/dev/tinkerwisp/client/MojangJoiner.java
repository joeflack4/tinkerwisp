package dev.tinkerwisp.client;

import dev.tinkerwisp.client.relay.Joiner;
import net.minecraft.client.Minecraft;

/** The game's own join call. The access token goes to Mojang's session service and nowhere else. */
final class MojangJoiner implements Joiner {
    @Override
    public void join(String serverId) throws Exception {
        Minecraft game = Minecraft.getInstance();
        game.getMinecraftSessionService().joinServer(
                game.getUser().getProfileId(), game.getUser().getAccessToken(), serverId);
    }
}
