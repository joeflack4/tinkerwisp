package dev.tinkerwisp.client.relay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/tinkerwisp-client.json: the player's answer and, if changed, the relay's address. */
public final class ClientSettings {
    public static final String FILE = "tinkerwisp-client.json";
    public static final String PROPERTY = "tinkerwisp.relayUrl";
    public static final String DEFAULT_RELAY = "https://tinkerwisp-relay-358109219573.us-central1.run.app";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final class Data {
        String relayUrl;
        /** null until the player has answered. */
        Boolean online;
    }

    private final Path file;
    private final Data data;

    private ClientSettings(Path file, Data data) {
        this.file = file;
        this.data = data;
    }

    /** A missing or broken file means nothing has been agreed to. */
    public static ClientSettings load(Path dir) {
        Path file = dir.resolve(FILE);
        Data data = null;
        try {
            if (Files.exists(file)) data = GSON.fromJson(Files.readString(file), Data.class);
        } catch (IOException | RuntimeException ignored) {
            // Ask again rather than guess.
        }
        return new ClientSettings(file, data == null ? new Data() : data);
    }

    public Boolean online() {
        return data.online;
    }

    /** @return false if the answer could not be saved; it still holds until the game closes */
    public boolean online(boolean value) {
        data.online = value;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(data));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public String relayUrl() {
        String property = System.getProperty(PROPERTY);
        if (property != null && !property.isBlank()) return property;
        return data.relayUrl != null && !data.relayUrl.isBlank() ? data.relayUrl : DEFAULT_RELAY;
    }
}
