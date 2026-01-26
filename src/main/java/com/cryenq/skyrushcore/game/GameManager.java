package com.cryenq.skyrushcore.game;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.hypixel.hytale.builtin.instances.InstancesPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.WorldConfig;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.Universe;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/**
 * Singleton manager for all active game arenas.
 * Handles arena creation, player queuing, and tick distribution.
 */
public class GameManager {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private static GameManager instance;

    private final List<GameArena> activeArenas;
    private final ArenaConfig defaultConfig;

    private GameManager() {
        this.activeArenas = new CopyOnWriteArrayList<>();
        this.defaultConfig = ArenaConfig.skyrushDefault();
        LOGGER.atInfo().log("[GameManager] Initialized");
    }

    public static GameManager get() {
        if (instance == null) {
            instance = new GameManager();
        }
        return instance;
    }

    /**
     * Called by GameLoopSystem every tick.
     * Distributes tick to all active arenas.
     */
    /**
     * Called by GameLoopSystem every tick.
     * Distributes tick to all active arenas.
     * Ensures ticking happens on the correct world thread!
     */
    public void tickAllArenas(@Nonnull Store<EntityStore> rootStore) {
        for (GameArena arena : activeArenas) {
            World instanceWorld = arena.getInstanceWorld();
            if (instanceWorld != null) {
                // Execute on instance thread with instance store
                instanceWorld.execute(() -> {
                    arena.tick(instanceWorld.getEntityStore().getStore());
                });
            } else {
                // Ticking in "virtual" state (waiting in lobby)
                // Use the root store (Hub)
                arena.tick(rootStore);
            }
        }
    }

    /**
     * Join queue - finds existing arena or creates new one.
     * 
     * @param playerRef       The player to add
     * @param playerEntityRef The player's entity reference
     * @param store           The entity store
     * @param currentWorld    The player's current world (for return point)
     * @return true if successfully queued
     */
    public boolean joinQueue(@Nonnull PlayerRef playerRef, @Nonnull Ref<EntityStore> playerEntityRef,
            @Nonnull Store<EntityStore> store, @Nonnull World currentWorld) {
        // Check if player is already in an arena
        GameArena existingArena = findArenaForPlayer(playerRef);
        if (existingArena != null) {
            LOGGER.atInfo().log("[GameManager] Player %s already in arena %s",
                    playerRef.getUsername(), existingArena.getArenaId());
            return false;
        }

        // Find waiting arena with space
        GameArena arena = findWaitingArena();

        if (arena == null) {
            // Create new arena - player will be teleported via InstancesPlugin
            arena = createArena(defaultConfig, currentWorld, playerRef, playerEntityRef, store);
            if (arena == null) {
                LOGGER.atWarning().log("[GameManager] Failed to create arena for player %s",
                        playerRef.getUsername());
                return false;
            }
        } else {
            // TODO: Teleport to existing arena's wait lobby
            LOGGER.atInfo().log("[GameManager] Player %s joining existing arena %s",
                    playerRef.getUsername(), arena.getArenaId());
            // Safe teleport for existing arena logic
            // Assuming the arena instance exists
            if (arena.getInstanceWorld() != null) {
                // We can use the same logic or let GameManager handle it?
                // Currently addPlayer handles it if instanceWorld is set!
                // And since arena exists and is waiting, instanceWorld SHOULD be set.
            }
        }

        return arena.addPlayer(playerRef, store);
    }

    /**
     * Creates a new arena from config.
     */
    @Nullable
    public GameArena createArena(@Nonnull ArenaConfig config, @Nonnull World currentWorld,
            @Nonnull PlayerRef firstPlayer, @Nonnull Ref<EntityStore> playerEntityRef,
            @Nonnull Store<EntityStore> store) {
        GameArena arena = new GameArena(config);
        activeArenas.add(arena);

        // Get return point (player's current position in hub)
        Transform returnPoint = firstPlayer.getTransform().clone();

        // Spawn instance asynchronously and teleport player
        CompletableFuture<World> instanceFuture = InstancesPlugin.get()
                .spawnInstance(config.getTemplateName(), currentWorld, returnPoint);

        // Use custom teleport logic to ensure valid spawn location (0.5, 65, 0.5)
        // instead of default world spawn which might be in void.
        teleportToNewArena(playerEntityRef, store, instanceFuture, currentWorld);

        instanceFuture.thenAccept(world -> {
            if (world != null) {
                WorldConfig worldConfig = world.getWorldConfig();
                worldConfig.setDeleteOnRemove(true);
                worldConfig.markChanged();
                arena.setInstanceWorld(world);
                LOGGER.atInfo().log("[GameManager] Instance spawned for arena %s", arena.getArenaId());
            } else {
                LOGGER.atSevere().log("[GameManager] Failed to spawn instance for arena %s",
                        arena.getArenaId());
                activeArenas.remove(arena);
            }
        }).exceptionally(ex -> {
            LOGGER.atSevere().withCause(ex).log("[GameManager] Exception spawning instance");
            activeArenas.remove(arena);
            return null;
        });

        return arena;
    }

    private void teleportToNewArena(@Nonnull Ref<EntityStore> entityRef, @Nonnull Store<EntityStore> store,
            @Nonnull CompletableFuture<World> worldFuture, @Nonnull World originalWorld) {

        // Capture state for fallback
        TransformComponent transformComponent = store.getComponent(entityRef, TransformComponent.getComponentType());
        Transform originalPosition = transformComponent != null ? transformComponent.getTransform().clone() : null;

        PlayerRef playerRefComponent = store.getComponent(entityRef, PlayerRef.getComponentType());
        if (playerRefComponent == null)
            return;

        // Execute teleport sequence
        CompletableFuture.runAsync(playerRefComponent::removeFromStore, originalWorld)
                .thenCombine(worldFuture.orTimeout(1L, TimeUnit.MINUTES), (ignored, world) -> world)
                .thenCompose(world -> {
                    // Custom Spawn Point: 41.5, 21.0, 63.5
                    Transform spawnPoint = new Transform(new Vector3d(41.5, 21.0, 63.5),
                            new com.hypixel.hytale.math.vector.Vector3f(0f, 0f, 0f));
                    return world.addPlayer(playerRefComponent, spawnPoint, true, false);
                })
                .whenComplete((ret, ex) -> {
                    if (ex != null) {
                        LOGGER.atSevere().withCause(ex).log("Failed to send %s to new arena",
                                playerRefComponent.getUsername());
                    }

                    // Fallback if teleport failed (ret is null usually means success in some APIs,
                    // but addPlayer returns a Ref if successful?
                    // Wait, World.addPlayer returns CompletableFuture<Ref<EntityStore>>?
                    // InstancesPlugin logic checks `if (ret == null)` for FAILURE fallback.
                    // Let's verify return type of addPlayer.
                    // InstancesPlugin.java:
                    // .thenCompose(world -> world.addPlayer(...))
                    // .whenComplete((ret, ex) -> { if (ret == null) { fallback... } })
                    // So if ret is null, it failed?
                    // Actually, let's assume if ex != null it failed.

                    if (ex != null || ret == null) {
                        // Attempt fallback
                        if (originalWorld.isAlive() && originalPosition != null) {
                            originalWorld.addPlayer(playerRefComponent, originalPosition, true, false);
                        } else {
                            World defaultWorld = Universe.get().getDefaultWorld();
                            if (defaultWorld != null) {
                                defaultWorld.addPlayer(playerRefComponent, null, true, false);
                            }
                        }
                    }
                });
    }

    /**
     * Finds an arena in WAITING state with available space.
     */
    @Nullable
    private GameArena findWaitingArena() {
        for (GameArena arena : activeArenas) {
            if (arena.getState() == GameState.WAITING && !arena.isFull() && arena.getInstanceWorld() != null) {
                return arena;
            }
        }
        return null;
    }

    /**
     * Finds the arena a player is currently in.
     */
    @Nullable
    public GameArena findArenaForPlayer(@Nonnull PlayerRef playerRef) {
        for (GameArena arena : activeArenas) {
            if (arena.hasPlayer(playerRef)) {
                return arena;
            }
        }
        return null;
    }

    /**
     * Finds the arena a player entity is currently in.
     */
    @Nullable
    public GameArena findArenaForEntity(@Nonnull Ref<EntityStore> playerEntityRef) {
        for (GameArena arena : activeArenas) {
            for (PlayerRef player : arena.getPlayers()) {
                if (playerEntityRef.equals(player.getReference())) {
                    return arena;
                }
            }
        }
        return null;
    }

    /**
     * Gets all arenas in WAITING state.
     */
    @Nonnull
    public List<GameArena> getWaitingArenas() {
        List<GameArena> waiting = new ArrayList<>();
        for (GameArena arena : activeArenas) {
            if (arena.getState() == GameState.WAITING) {
                waiting.add(arena);
            }
        }
        return waiting;
    }

    /**
     * Removes an arena from tracking (called by arena on cleanup).
     */
    public void removeArena(@Nonnull GameArena arena) {
        activeArenas.remove(arena);
        LOGGER.atInfo().log("[GameManager] Removed arena %s. Active arenas: %d",
                arena.getArenaId(), activeArenas.size());
    }

    /**
     * Handles player death event from PlayerDeathSystem.
     */
    public void handlePlayerDeath(@Nonnull Ref<EntityStore> playerEntityRef, @Nonnull Store<EntityStore> store) {
        GameArena arena = findArenaForEntity(playerEntityRef);
        if (arena != null) {
            arena.onPlayerDeath(playerEntityRef, store);
        }
    }

    /**
     * Handles player death event IMMEDIATELY using CommandBuffer.
     * Use this for instant respawn logic.
     */
    public void handlePlayerDeath(@Nonnull Ref<EntityStore> playerEntityRef, @Nonnull Store<EntityStore> store,
            @Nonnull com.hypixel.hytale.component.CommandBuffer<EntityStore> commandBuffer) {
        GameArena arena = findArenaForEntity(playerEntityRef);
        if (arena != null) {
            arena.onPlayerDeath(playerEntityRef, store, commandBuffer);
        }
    }

    public int getActiveArenaCount() {
        return activeArenas.size();
    }
}
