package dev.tinkerwisp.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.tinkerwisp.Tinkerwisp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** config/tinkerwisp-server.json */
public final class ServerConfig {
    public static final String FILE = "tinkerwisp-server.json";
    public static final int MAX_BLOCKS = 6000;

    public boolean allowEveryone = false;
    public int maxBlocks = MAX_BLOCKS;
    public boolean enableTimeWeather = true;
    public boolean enableGive = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Reads the file, writing the defaults if there is none. A broken file gives the defaults and stays. */
    public static ServerConfig load(Path dir) {
        Path file = dir.resolve(FILE);
        try {
            if (Files.exists(file)) {
                ServerConfig config = GSON.fromJson(Files.readString(file), ServerConfig.class);
                if (config == null) return new ServerConfig();
                config.maxBlocks = Math.clamp(config.maxBlocks, 0, MAX_BLOCKS);
                return config;
            }
            Files.createDirectories(dir);
            Files.writeString(file, GSON.toJson(new ServerConfig()));
        } catch (IOException | RuntimeException e) {
            Tinkerwisp.LOG.warn("Could not read {}; using the defaults", file, e);
        }
        return new ServerConfig();
    }
}
