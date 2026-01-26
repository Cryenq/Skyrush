package com.cryenq.skyrushcore;

import com.cryenq.skyrushcore.command.JoinArenaCommand;
import com.cryenq.skyrushcore.command.LobbyCommand;
import com.cryenq.skyrushcore.command.SetLobbyCommand;
import com.cryenq.skyrushcore.command.SkyrushDashboardCommand;
import com.cryenq.skyrushcore.command.StartCommand;
import com.cryenq.skyrushcore.command.EndRoundCommand;
import com.cryenq.skyrushcore.config.ConfigManager;
import com.cryenq.skyrushcore.game.GameLoopSystem;
import com.cryenq.skyrushcore.game.GameManager;
import com.cryenq.skyrushcore.interactions.OpenLobbySelectorPageInteraction;
import com.cryenq.skyrushcore.listener.BlockProtectionListener;
import com.cryenq.skyrushcore.listener.PlayerDismissListener;
import com.cryenq.skyrushcore.listener.PlayerJoinListener;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent;

import com.cryenq.skyrushcore.manager.InstanceManager;
import com.cryenq.skyrushcore.manager.LobbyInventoryManager;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import com.hypixel.hytale.server.core.event.events.player.PlayerReadyEvent;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.Interaction;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

import java.nio.file.Path;

/**
 * SkyrushCorePlugin - The foundation for the Skyrush minigame network.
 * <p>
 * ARCHITECTURE NOTES:
 * - Implements Singleton pattern for global access via get()
 * - Manages core services: InstanceManager, ConfigManager,
 * LobbyInventoryManager
 * - Provides lobby system, minigame menu, and player management infrastructure
 * <p>
 * THREAD-SAFETY GUARANTEE:
 * All entity modifications and world access use proper Hytale patterns:
 * - PlayerConnectEvent for setting spawn world (before join)
 * - PlayerReadyEvent for giving items (after fully loaded)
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
    private LobbyInventoryManager lobbyInventoryManager;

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

        // Initialize LobbyInventoryManager
        this.lobbyInventoryManager = new LobbyInventoryManager();
        LOGGER.atInfo().log("[SkyrushCore] LobbyInventoryManager initialized");

        // Register player join event listener (using EventRegistry, NOT RefSystem!)
        // PlayerConnectEvent fires BEFORE player spawns - we can set their spawn world
        PlayerJoinListener playerJoinListener = new PlayerJoinListener(this);
        this.getEventRegistry().register(PlayerConnectEvent.class, playerJoinListener::onPlayerConnect);
        LOGGER.atInfo().log("[SkyrushCore] PlayerJoinListener registered via EventRegistry");

        // Register PlayerReadyEvent for giving lobby items AFTER player is fully loaded
        this.getEventRegistry().registerGlobal(PlayerReadyEvent.class, this::onPlayerReady);
        LOGGER.atInfo().log("[SkyrushCore] PlayerReadyEvent listener registered");

        // Register custom interactions (Legacy/Command support)
        registerInteractions();

        // Register commands
        registerCommands();

        // Initialize GameManager singleton
        GameManager.get();
        LOGGER.atInfo().log("[SkyrushCore] GameManager initialized");

        // Register GameLoopSystem for minigame tick updates
        this.getEntityStoreRegistry().registerSystem(new GameLoopSystem());
        // Register PlayerDeathSystem to track player deaths
        this.getEntityStoreRegistry().registerSystem(new com.cryenq.skyrushcore.game.PlayerDeathSystem());
        // Register disconnect listener
        // Register disconnect listener
        PlayerDismissListener dismissListener = new PlayerDismissListener();
        this.getEventRegistry().register(PlayerDisconnectEvent.class, e -> dismissListener.onPlayerDisconnect(e));

        // Register lobby protection
        BlockProtectionListener blockProtection = new BlockProtectionListener();
        this.getEventRegistry().<Void, PlayerMouseButtonEvent>registerGlobal(PlayerMouseButtonEvent.class,
                blockProtection::onPlayerClick);

        LOGGER.atInfo().log("[SkyrushCore] Listeners registered");

        LOGGER.atInfo().log("[SkyrushCore] Plugin setup complete! Ready to serve minigames.");
    }

    /**
     * Called when a player is fully loaded and ready to interact.
     * This is the safe time to modify their inventory.
     */
    private void onPlayerReady(PlayerReadyEvent event) {
        assert event != null;
        Player player = event.getPlayer();
        // Check if this is the lobby world
        assert player.getWorld() != null;
        String worldName = player.getWorld().getName();

        var lobbySpawn = instanceManager.getLobbySpawn();

        if (lobbySpawn != null && lobbySpawn.getWorldName().equals(worldName)) {
            // Player is in lobby world - prepare their inventory
            lobbyInventoryManager.prepareLobbyInventory(player);
            LOGGER.atInfo().log("[SkyrushCore] Prepared lobby inventory for player in %s", worldName);
        }
    }

    /**
     * Registers custom interactions (item right-click handlers).
     */
    private void registerInteractions() {
        this.getCodecRegistry(Interaction.CODEC)
                .register("OpenLobbySelectorPage", OpenLobbySelectorPageInteraction.class,
                        OpenLobbySelectorPageInteraction.CODEC);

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

        this.getCommandRegistry().registerCommand(new SkyrushDashboardCommand());
        LOGGER.atInfo().log("[SkyrushCore] Registered /dashboard command for Dashboard!");

        // Minigame commands
        this.getCommandRegistry().registerCommand(new JoinArenaCommand());
        LOGGER.atInfo().log("[SkyrushCore] Registered /join command");

        this.getCommandRegistry().registerCommand(new StartCommand());
        LOGGER.atInfo().log("[SkyrushCore] Registered /start command");

        this.getCommandRegistry().registerCommand(new EndRoundCommand());
        LOGGER.atInfo().log("[SkyrushCore] Registered /endround command");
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
