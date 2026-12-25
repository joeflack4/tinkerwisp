package dev.tinkerwisp.client.relay;

/** The game's "join a server" call, which proves the account to the relay through Mojang. */
public interface Joiner {
    /** @throws Exception if Mojang does not accept it */
    void join(String serverId) throws Exception;
}
