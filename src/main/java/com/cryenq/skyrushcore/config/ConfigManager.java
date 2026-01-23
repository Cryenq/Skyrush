package com.cryenq.skyrushcore.config;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.logger.HytaleLogger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * ConfigManager - Handles loading and saving plugin configuration.
 * Currently manages lobby spawn point persistence via JSON.
 * <p>
 * THREAD-SAFETY: File I/O operations are synchronized to prevent concurrent
 * writes.
 * 
 * @author Cryenq
 */
public class ConfigManager {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final String CONFIG_FILENAME = "skyrushcore_config.json";

    private final SkyrushCorePlugin plugin;
    private final Gson gson;
    private final Path configPath;

    // Lock object for synchronized file access
    private final Object fileLock = new Object();

    public ConfigManager(SkyrushCorePlugin plugin, Path dataFolder) {
        this.plugin = plugin;
        this.gson = new GsonBuilder().setPrettyPrinting().create();

        // Config file stored in plugin's data folder
        this.configPath = dataFolder.resolve(CONFIG_FILENAME);

        // Ensure data folder exists
        try {
            Files.createDirectories(dataFolder);
        } catch (IOException e) {
            LOGGER.atSevere().withCause(e).log("[ConfigManager] Failed to create data folder!");
        }

        LOGGER.atInfo().log("[ConfigManager] Config path: %s", configPath);
    }

    /**
     * Saves the lobby spawn configuration to file.
     * Thread-safe via synchronized file access.
     * 
     * @param spawnData The lobby spawn data to save
     */
    public void saveLobbySpawn(LobbySpawnData spawnData) {
        synchronized (fileLock) {
            try {
                CoreConfig config = loadOrCreateConfig();
                config.lobbySpawn = spawnData;

                String json = gson.toJson(config);
                Files.writeString(configPath, json);

                LOGGER.atInfo().log("[ConfigManager] Saved lobby spawn: %s", spawnData);
            } catch (IOException e) {
                LOGGER.atSevere().withCause(e).log("[ConfigManager] Failed to save config!");
            }
        }
    }

    /**
     * Loads the lobby spawn configuration from file.
     * 
     * @return The loaded LobbySpawnData, or null if not configured
     */
    public LobbySpawnData loadLobbySpawn() {
        synchronized (fileLock) {
            CoreConfig config = loadOrCreateConfig();
            return config.lobbySpawn;
        }
    }

    /**
     * Loads existing config or creates a new default config.
     */
    private CoreConfig loadOrCreateConfig() {
        try {
            if (Files.exists(configPath)) {
                String json = Files.readString(configPath);
                CoreConfig config = gson.fromJson(json, CoreConfig.class);
                if (config != null) {
                    return config;
                }
            }
        } catch (IOException e) {
            LOGGER.atWarning().withCause(e).log("[ConfigManager] Failed to load config, using default");
        }

        return new CoreConfig();
    }

    /**
     * Internal config structure for JSON serialization.
     */
    private static class CoreConfig {
        LobbySpawnData lobbySpawn = null;
    }
}
