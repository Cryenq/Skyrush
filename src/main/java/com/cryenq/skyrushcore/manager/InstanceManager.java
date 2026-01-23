package com.cryenq.skyrushcore.manager;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.cryenq.skyrushcore.config.ConfigManager;
import com.cryenq.skyrushcore.config.LobbySpawnData;
import com.hypixel.hytale.builtin.instances.InstancesPlugin;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * InstanceManager - Core service for world instance management and player
 * teleportation.
 * <p>
 * THREAD-SAFETY GUARANTEES:
 * - Uses ConcurrentHashMap for tracking active instances (multiple
 * world-threads may access)
 * - Uses AtomicReference for lobby spawn data (safe cross-thread reads)
 * - ALL entity modifications (teleports, inventory changes) use the Teleport
 * component
 * <p>
 * CRITICAL: When called from a RefSystem, use the CommandBuffer overload for
 * deferred writes!
 * Direct store.addComponent() within a system causes IllegalStateException.
 * 
 * @author Cryenq
 */
public class InstanceManager {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final SkyrushCorePlugin plugin;
    private final ConfigManager configManager;

    /**
     * THREAD-SAFETY: ConcurrentHashMap for storing active world instances.
     * Multiple world-threads may read/write simultaneously when games start/end.
     * Key: Instance ID (unique identifier)
     * Value: The World instance
     */
    private final ConcurrentHashMap<String, World> activeInstances;

    /**
     * THREAD-SAFETY: AtomicReference for the lobby spawn configuration.
     * Allows lock-free reads from any thread while ensuring atomic updates.
     */
    private final AtomicReference<LobbySpawnData> lobbySpawn;

    public InstanceManager(SkyrushCorePlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.activeInstances = new ConcurrentHashMap<>();
        this.lobbySpawn = new AtomicReference<>(configManager.loadLobbySpawn());

        LOGGER.atInfo().log("[InstanceManager] Initialized with %d tracked instances",
                activeInstances.size());
    }

    /**
     * Creates a new world instance from a template.
     * Uses InstancesPlugin for efficient world cloning.
     * <p>
     * THREAD-SAFETY: This method can be called from any thread.
     * The actual instance creation is handled by InstancesPlugin internally.
     * 
     * @param templateName The name/ID of the template world to clone
     * @param forWorld     The world the player is currently in (for return point)
     * @param returnPoint  The position to return to when exiting the instance
     * @return CompletableFuture containing the newly created World instance
     */
    public CompletableFuture<World> createInstance(String templateName, World forWorld, Transform returnPoint) {
        LOGGER.atInfo().log("[InstanceManager] Creating instance from template: %s", templateName);

        // Use InstancesPlugin to spawn a dynamic copy of the template world
        // This is more efficient than static loading (reuses templates in memory)
        return InstancesPlugin.get().spawnInstance(templateName, forWorld, returnPoint)
                .thenApply(newInstance -> {
                    if (newInstance != null) {
                        // Generate unique instance ID and track it
                        String instanceId = templateName + "_" + System.currentTimeMillis();
                        activeInstances.put(instanceId, newInstance);
                        LOGGER.atInfo().log("[InstanceManager] Successfully created instance: %s", instanceId);
                    } else {
                        LOGGER.atWarning().log("[InstanceManager] Failed to create instance from template: %s",
                                templateName);
                    }
                    return newInstance;
                })
                .exceptionally(e -> {
                    LOGGER.atSevere().withCause(e).log("[InstanceManager] Error creating instance: %s",
                            templateName);
                    return null;
                });
    }

    /**
     * Safely teleports a player to the hub/lobby world using CommandBuffer
     * (deferred write).
     * <p>
     * CRITICAL: Use this overload when calling from a RefSystem
     * (onEntityAdded/onEntityRemove)!
     * The CommandBuffer defers the component addition until the end of the tick
     * cycle,
     * preventing "Store is currently processing" errors.
     * 
     * @param commandBuffer The command buffer for deferred writes
     * @param ref           The entity reference for the player
     * @param playerRef     The player reference component
     * @return true if teleport was initiated, false if lobby not configured
     */
    public boolean sendToHub(CommandBuffer<EntityStore> commandBuffer, Ref<EntityStore> ref, PlayerRef playerRef) {
        LobbySpawnData spawnData = lobbySpawn.get();

        if (spawnData == null) {
            LOGGER.atWarning().log("[InstanceManager] Cannot send player to hub - lobby spawn not configured!");
            return false;
        }

        // Get the lobby world
        World lobbyWorld = Universe.get().getWorld(spawnData.getWorldName());

        if (lobbyWorld == null) {
            LOGGER.atWarning().log("[InstanceManager] Lobby world '%s' not found!",
                    spawnData.getWorldName());
            return false;
        }

        // Create position and rotation vectors
        Vector3d position = new Vector3d(spawnData.getX(), spawnData.getY(), spawnData.getZ());
        Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f); // Default rotation

        /*
         * CRITICAL: Using CommandBuffer for deferred component addition!
         * 
         * When called from a RefSystem (onEntityAdded), the store is processing.
         * Direct store.addComponent() would cause IllegalStateException.
         * CommandBuffer.addComponent() defers the write until the tick cycle ends.
         * 
         * Per Technische Spezifikation:
         * "Schreiben (Deferred) → commandBuffer.addComponent(...)"
         */
        Teleport teleportComponent = Teleport.createForPlayer(lobbyWorld, position, rotation);
        commandBuffer.addComponent(ref, Teleport.getComponentType(), teleportComponent);

        LOGGER.atInfo().log("[InstanceManager] Teleporting player %s to hub at (%.2f, %.2f, %.2f)",
                playerRef.getUsername(), position.getX(), position.getY(), position.getZ());

        return true;
    }

    /**
     * Safely teleports a player to the hub/lobby world (direct write).
     * <p>
     * WARNING: Do NOT call this from a RefSystem! Use the CommandBuffer overload
     * instead.
     * This is for use from commands (AbstractPlayerCommand) which run outside the
     * processing loop.
     * 
     * @param store     The entity store (must be called from world thread, NOT from
     *                  a system)
     * @param ref       The entity reference for the player
     * @param playerRef The player reference component
     * @return true if teleport was initiated, false if lobby not configured
     */
    public boolean sendToHub(Store<EntityStore> store, Ref<EntityStore> ref, PlayerRef playerRef) {
        LobbySpawnData spawnData = lobbySpawn.get();

        if (spawnData == null) {
            LOGGER.atWarning().log("[InstanceManager] Cannot send player to hub - lobby spawn not configured!");
            return false;
        }

        // Get the lobby world
        World lobbyWorld = Universe.get().getWorld(spawnData.getWorldName());

        if (lobbyWorld == null) {
            LOGGER.atWarning().log("[InstanceManager] Lobby world '%s' not found!",
                    spawnData.getWorldName());
            return false;
        }

        // Create position and rotation vectors
        Vector3d position = new Vector3d(spawnData.getX(), spawnData.getY(), spawnData.getZ());
        Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f); // Default rotation

        /*
         * Direct store write - only safe from commands, NOT from systems!
         */
        Teleport teleportComponent = Teleport.createForPlayer(lobbyWorld, position, rotation);
        store.addComponent(ref, Teleport.getComponentType(), teleportComponent);

        LOGGER.atInfo().log("[InstanceManager] Teleporting player %s to hub at (%.2f, %.2f, %.2f)",
                playerRef.getUsername(), position.getX(), position.getY(), position.getZ());

        return true;
    }

    /**
     * Updates the lobby spawn configuration.
     * Thread-safe via AtomicReference.
     * 
     * @param spawnData The new lobby spawn configuration
     */
    public void setLobbySpawn(LobbySpawnData spawnData) {
        // Atomic update - safe for concurrent reads
        this.lobbySpawn.set(spawnData);

        // Persist to config file
        configManager.saveLobbySpawn(spawnData);

        LOGGER.atInfo().log("[InstanceManager] Lobby spawn updated: world=%s, pos=(%.2f, %.2f, %.2f)",
                spawnData.getWorldName(), spawnData.getX(), spawnData.getY(), spawnData.getZ());
    }

    /**
     * @return Current lobby spawn configuration, or null if not set
     */
    public LobbySpawnData getLobbySpawn() {
        return lobbySpawn.get();
    }

    /**
     * Removes and cleans up a tracked instance.
     * 
     * @param instanceId The ID of the instance to remove
     * @return The removed World, or null if not found
     */
    public World removeInstance(String instanceId) {
        World removed = activeInstances.remove(instanceId);
        if (removed != null) {
            LOGGER.atInfo().log("[InstanceManager] Removed instance: %s", instanceId);
        }
        return removed;
    }

    /**
     * @return Number of currently active game instances
     */
    public int getActiveInstanceCount() {
        return activeInstances.size();
    }

    /**
     * Teleports a player to a specific game instance/world.
     * 
     * @param store     The entity store (required for component addition)
     * @param ref       The player entity reference
     * @param worldName The name/ID of the world to teleport to
     */
    public void sendToGame(Store<EntityStore> store, Ref<EntityStore> ref, String worldName) {
        World world = Universe.get().getWorld(worldName);
        if (world == null) {
            // Check active instances
            world = activeInstances.get(worldName);
        }

        if (world != null) {
            Vector3d position = new Vector3d(0, 100, 0);
            Vector3f rotation = new Vector3f(0f, 0f, 0f);

            Teleport teleport = Teleport.createForPlayer(world, position, rotation);
            store.addComponent(ref, Teleport.getComponentType(), teleport);

            LOGGER.atInfo().log("[InstanceManager] Sending player to game world: %s", worldName);
        } else {
            LOGGER.atWarning().log("[InstanceManager] Could not find world/instance: %s", worldName);
        }
    }
}
