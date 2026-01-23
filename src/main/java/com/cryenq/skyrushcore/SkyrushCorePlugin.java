package com.cryenq.skyrushcore;

import com.cryenq.skyrushcore.command.LobbyCommand;
import com.cryenq.skyrushcore.command.SetLobbyCommand;
import com.cryenq.skyrushcore.config.ConfigManager;
import com.cryenq.skyrushcore.listener.PlayerJoinListener;
import com.cryenq.skyrushcore.manager.InstanceManager;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

import java.nio.file.Path;

/**
 * SkyrushCorePlugin - The foundation for the Skyrush minigame network.
 * <p>
 * ARCHITECTURE NOTES:
 * - Implements Singleton pattern for global access via get()
 * - Manages core services: InstanceManager, ConfigManager
 * - Provides lobby system and player management infrastructure
 * <p>
 * THREAD-SAFETY GUARANTEE:
 * All entity modifications and world access use proper Hytale patterns:
 * - PlayerConnectEvent for setting spawn world (before join)
 * - Teleport component for cross-world transfers
 * - CommandBuffer for deferred writes in systems
 * 
 * @author Cryenq
 */
public class SkyrushCorePlugin extends JavaPlugin {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    // Singleton instance - thread-safe due to single initialization during plugin
    // load
    private static SkyrushCorePlugin instance;

    // Core managers
    private InstanceManager instanceManager;
    private ConfigManager configManager;

    // Data folder for config storage
    private Path dataFolder;

    /**
     * Returns the singleton instance of SkyrushCorePlugin.
     * Other plugins can use this to access core functionality.
     * 
     * @return The singleton plugin instance
     * @throws IllegalStateException if called before plugin initialization
     */
    public static SkyrushCorePlugin get() {
        if (instance == null) {
            throw new IllegalStateException("SkyrushCorePlugin has not been initialized yet!");
        }
        return instance;
    }

    public SkyrushCorePlugin(JavaPluginInit init) {
        super(init);
        LOGGER.atInfo().log("[SkyrushCore] Loading %s version %s",
                this.getName(),
                this.getManifest().getVersion().toString());
    }

    @Override
    protected void setup() {
        // Set singleton instance - this is thread-safe as setup() is called on the main
        // thread
        instance = this;

        LOGGER.atInfo().log("[SkyrushCore] Initializing core services...");

        // Initialize data folder for config storage
        this.dataFolder = Path.of("plugins", "SkyrushCore");

        // Initialize ConfigManager first (required by InstanceManager)
        this.configManager = new ConfigManager(this, dataFolder);
        LOGGER.atInfo().log("[SkyrushCore] ConfigManager initialized");

        // Initialize InstanceManager with thread-safe collections
        this.instanceManager = new InstanceManager(this, configManager);
        LOGGER.atInfo().log("[SkyrushCore] InstanceManager initialized");

        // Register player join event listener (using EventRegistry, NOT RefSystem!)
        // PlayerConnectEvent fires BEFORE player spawns - we can set their spawn world
        PlayerJoinListener playerJoinListener = new PlayerJoinListener(this);
        this.getEventRegistry().register(PlayerConnectEvent.class, playerJoinListener::onPlayerConnect);
        LOGGER.atInfo().log("[SkyrushCore] PlayerJoinListener registered via EventRegistry");

        // Register commands
        registerCommands();

        LOGGER.atInfo().log("[SkyrushCore] Plugin setup complete! Ready to serve minigames.");
    }

    /**
     * Registers all plugin commands.
     */
    private void registerCommands() {
        // /hub command - teleports player to lobby
        this.getCommandRegistry().registerCommand(new LobbyCommand(instanceManager, "hub"));
        LOGGER.atInfo().log("[SkyrushCore] Registered /hub command");

        // /lobby command - alias for /hub
        this.getCommandRegistry().registerCommand(new LobbyCommand(instanceManager, "lobby"));
        LOGGER.atInfo().log("[SkyrushCore] Registered /lobby command");

        // /setlobby command - admin command to set spawn point
        this.getCommandRegistry().registerCommand(new SetLobbyCommand(instanceManager));
        LOGGER.atInfo().log("[SkyrushCore] Registered /setlobby command!");
    }

    /**
     * @return The InstanceManager for world instance operations
     */
    public InstanceManager getInstanceManager() {
        return instanceManager;
    }

    /**
     * @return The ConfigManager for configuration operations
     */
    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * @return Path to the plugin's data folder
     */
    public Path getDataFolder() {
        return dataFolder;
    }
}
