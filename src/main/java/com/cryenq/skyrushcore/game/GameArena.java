package com.cryenq.skyrushcore.game;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.hypixel.hytale.builtin.instances.InstancesPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import com.hypixel.hytale.server.core.universe.Universe;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Represents a single minigame arena instance.
 * Manages state transitions, player collection, and game lifecycle.
 */
public class GameArena {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final int TICKS_PER_SECOND = 20;

    private final String arenaId;
    private final ArenaConfig config;
    private final List<PlayerRef> players;
    private final java.util.Map<PlayerRef, Integer> playerLives; // Track lives
    private final Random random;

    private GameState state;
    private World instanceWorld;
    private String instanceWorldName; // Store name for safe deletion
    private int countdownTicks;
    private int endingTicks;

    public GameArena(@Nonnull ArenaConfig config) {
        this.arenaId = "arena-" + UUID.randomUUID().toString().substring(0, 8);
        this.config = config;
        this.players = new CopyOnWriteArrayList<>();
        this.playerLives = new ConcurrentHashMap<>();
        this.random = new Random();
        this.state = GameState.WAITING;
        this.countdownTicks = 0;
        this.endingTicks = 0;

        LOGGER.atInfo().log("[GameArena] Created arena %s with template %s", arenaId, config.getTemplateName());
    }

    // === Player Management ===

    public boolean addPlayer(@Nonnull PlayerRef playerRef, @Nonnull Store<EntityStore> store) {
        if (players.size() >= config.getMaxPlayers()) {
            return false;
        }
        if (state != GameState.WAITING && state != GameState.STARTING) {
            return false;
        }

        players.add(playerRef);
        playerLives.put(playerRef, 2); // Initial lives: 2
        broadcastMessage(
                "§a" + playerRef.getUsername() + " joined! §7(" + players.size() + "/" + config.getMaxPlayers() + ")");

        // Check if we need to shorten the timer
        if (state == GameState.STARTING && players.size() >= config.getMaxPlayers()) {
            int shortCountdown = 5 * TICKS_PER_SECOND;
            int totalTicks = config.getCountdownSeconds() * TICKS_PER_SECOND;
            int targetTicks = totalTicks - shortCountdown;

            if (countdownTicks < targetTicks) {
                countdownTicks = targetTicks;
                broadcastMessage("§eTimer shortened! Starting soon...");
            }
        }

        LOGGER.atInfo().log("[GameArena] Player %s joined arena %s (%d/%d)",
                playerRef.getUsername(), arenaId, players.size(), config.getMaxPlayers());

        // Correctly teleport to lobby if instance exists
        if (instanceWorld != null) {
            Ref<EntityStore> playerEntity = playerRef.getReference();
            if (playerEntity != null) {
                // Fixed "Lobby" spawn in the arena instance
                teleportPlayer(store, playerRef, new Vector3d(41.5, 21.0, 63.5), 0f);
            }
        }

        return true;
    }

    public void removePlayer(@Nonnull PlayerRef playerRef) {
        players.remove(playerRef);
        playerLives.remove(playerRef);
        LOGGER.atInfo().log("[GameArena] Player %s left arena %s", playerRef.getUsername(), arenaId);

        // If game is in progress/starting, check if we need to end it
        if (state == GameState.INGAME || state == GameState.STARTING) {
            checkWinCondition();
        }
    }

    /**
     * Handles player death.
     */
    private final java.util.Queue<Ref<EntityStore>> pendingDeaths = new java.util.concurrent.ConcurrentLinkedQueue<>();

    /**
     * Handles player death by queuing it for processing in the next tick.
     * This avoids "Store is currently processing" exceptions.
     */
    public void onPlayerDeath(@Nonnull Ref<EntityStore> playerEntityRef, @Nonnull Store<EntityStore> store) {
        pendingDeaths.add(playerEntityRef);
    }

    private void processPendingDeaths(@Nonnull Store<EntityStore> store) {
        Ref<EntityStore> playerEntityRef;
        while ((playerEntityRef = pendingDeaths.poll()) != null) {
            handleDeathLogic(playerEntityRef, store);
        }
    }

    /**
     * Handles player death IMMEDIATELY using CommandBuffer.
     * bypasses the pending queue for instant respawn.
     */
    public void onPlayerDeath(@Nonnull Ref<EntityStore> playerEntityRef, @Nonnull Store<EntityStore> store,
            @Nonnull CommandBuffer<EntityStore> commandBuffer) {

        // Logic duplicated/adapted from handleDeathLogic but using CommandBuffer
        if (state != GameState.INGAME && state != GameState.ENDING) {
            // instant revive if not in game
            commandBuffer.removeComponent(playerEntityRef, DeathComponent.getComponentType());

            // We can't easily modify EntityStatMap via CommandBuffer directly if we don't
            // have the component value
            // But we can retrieve it from store (safe to read) and then use commandBuffer
            // to set it back or use a modification?
            // CommandBuffer doesn't have "modifyComponent", it has set/add.
            // Actually, for stats, we might need to wait?
            // WAIT: We can use the store to GET the component, modify it, and then SET it
            // via CommandBuffer.
            // BUT: Modifying the object directly might be unsafe if it's being used?
            // Usually, Hytale components are immutable or should be treated as such if
            // using set?
            // EntityStatMap is likely mutable.
            // Let's try: Get from store, modify, set via buffer.

            EntityStatMap stats = store.getComponent(playerEntityRef, EntityStatMap.getComponentType());
            if (stats != null) {
                // Cloning is safer if we are treating as immutable, but maximizeStatValue
                // modifies in place?
                // If we modify in place, we technically don't need command buffer to SET it,
                // BUT we are modifying it while system might be iterating.
                // Best practice: Use CommandBuffer to set a NEW stat map or modifying it in a
                // safe way?
                // Actually, often systems modifying stats directly on the retrieved object
                // works if it's thread safe.
                // But to be SAFE and "Instant", let's try to modify it.
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            } else {
                // If null, maybe we can't heal.
            }

            // Teleport back to lobby spawn
            for (PlayerRef p : players) {
                if (playerEntityRef.equals(p.getReference())) {
                    teleportPlayerBuffered(commandBuffer, p, new Vector3d(41.5, 21.0, 63.5), 0f);
                    break;
                }
            }
            return;
        }

        PlayerRef playerRef = null;
        for (PlayerRef p : players) {
            if (playerEntityRef.equals(p.getReference())) {
                playerRef = p;
                break;
            }
        }

        if (playerRef == null)
            return;

        int lives = playerLives.getOrDefault(playerRef, 0);
        lives--;
        playerLives.put(playerRef, lives);

        if (lives > 0) {
            broadcastMessage("§e" + playerRef.getUsername() + " died! §c" + lives + " lives remaining.");

            ArenaConfig.SpawnPoint safeSpawn = getSafestSpawnPoint(playerRef);
            if (safeSpawn != null) {
                teleportPlayerBuffered(commandBuffer, playerRef, safeSpawn.getPosition(), safeSpawn.getYaw());
            } else {
                teleportPlayerBuffered(commandBuffer, playerRef, config.getFightCenterPos(), 0f);
            }

            // Revive Player
            commandBuffer.removeComponent(playerEntityRef, DeathComponent.getComponentType());
            EntityStatMap stats = store.getComponent(playerEntityRef, EntityStatMap.getComponentType());
            if (stats != null) {
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            }

        } else {
            // Eliminate - Use buffer to send to hub?
            // eliminatePlayer uses InstanceManager which uses store.addComponent.
            // We need a buffered eliminatePlayer.
            eliminatePlayerBuffered(playerRef, store, commandBuffer);
        }

        checkWinCondition();
    }

    private void teleportPlayerBuffered(@Nonnull CommandBuffer<EntityStore> buffer, @Nonnull PlayerRef playerRef,
            @Nonnull Vector3d position, float yaw) {
        if (instanceWorld == null)
            return;

        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity == null)
            return;

        Vector3f rotation = new Vector3f(0f, yaw, 0f);
        Teleport teleport = Teleport.createForPlayer(instanceWorld, position, rotation);
        buffer.addComponent(playerEntity, Teleport.getComponentType(), teleport);

        // Helper to set head rotation if possible via buffer?
        // We can't easily "get and modify" via buffer for HeadRotation purely.
        // We can constructing a new HeadRotation? No, it's complex.
        // For now, Teleport component usually handles position. HeadRotation might lag
        // a bit but it's fine.
    }

    private void eliminatePlayerBuffered(PlayerRef playerRef, Store<EntityStore> store,
            CommandBuffer<EntityStore> buffer) {
        broadcastMessage("§c§l" + playerRef.getUsername() + " has been eliminated!");

        players.remove(playerRef);
        playerLives.remove(playerRef);

        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity != null) {
            buffer.removeComponent(playerEntity, DeathComponent.getComponentType());
            EntityStatMap stats = store.getComponent(playerEntity, EntityStatMap.getComponentType());
            if (stats != null) {
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            }

            // Send to hub using buffer? InstanceManager.sendToHub uses store.addComponent
            // directly.
            // We should create a buffered version or just manually add the teleport
            // component here.
            // Manually is safer for this context.
            var lobbySpawn = SkyrushCorePlugin.get().getInstanceManager().getLobbySpawn(); // Access spawn data
            if (lobbySpawn != null) {
                // We need to find the world. Accessing Universe is safe? Yes.
                // But we need the WORLD object.
                com.hypixel.hytale.server.core.universe.world.World lobbyWorld = Universe.get()
                        .getWorld(lobbySpawn.getWorldName());

                if (lobbyWorld != null) {
                    Vector3d position = new Vector3d(lobbySpawn.getX(), lobbySpawn.getY(), lobbySpawn.getZ());
                    Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f);
                    Teleport teleport = Teleport.createForPlayer(lobbyWorld, position, rotation);
                    buffer.addComponent(playerEntity, Teleport.getComponentType(), teleport);
                }
            }
        }
    }

    private void handleDeathLogic(@Nonnull Ref<EntityStore> playerEntityRef, @Nonnull Store<EntityStore> store) {
        if (state != GameState.INGAME && state != GameState.ENDING) {
            // instant revive if not in game (e.g. falling in lobby)
            store.removeComponent(playerEntityRef, DeathComponent.getComponentType());
            EntityStatMap stats = store.getComponent(playerEntityRef, EntityStatMap.getComponentType());
            if (stats != null) {
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            }
            // Teleport back to lobby spawn
            for (PlayerRef p : players) {
                if (playerEntityRef.equals(p.getReference())) {
                    teleportPlayer(store, p, new Vector3d(41.5, 21.0, 63.5), 0f);
                    break;
                }
            }
            return;
        }

        PlayerRef playerRef = null;
        for (PlayerRef p : players) {
            if (playerEntityRef.equals(p.getReference())) {
                playerRef = p;
                break;
            }
        }

        if (playerRef == null)
            return;

        int lives = playerLives.getOrDefault(playerRef, 0);
        lives--;
        playerLives.put(playerRef, lives);

        if (lives > 0) {
            broadcastMessage("§e" + playerRef.getUsername() + " died! §c" + lives + " lives remaining.");

            // Smart Respawn Logic: Furthest from other players (using fixed config points)
            ArenaConfig.SpawnPoint safeSpawn = getSafestSpawnPoint(playerRef);
            if (safeSpawn != null) {
                teleportPlayer(store, playerRef, safeSpawn.getPosition(), safeSpawn.getYaw());
            } else {
                teleportPlayer(store, playerRef, config.getFightCenterPos(), 0f);
            }

            // Revive Player
            store.removeComponent(playerEntityRef, DeathComponent.getComponentType());
            EntityStatMap stats = store.getComponent(playerEntityRef, EntityStatMap.getComponentType());
            if (stats != null) {
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            }

        } else {
            eliminatePlayer(playerRef, store);
        }

        checkWinCondition();
    }

    private ArenaConfig.SpawnPoint getSafestSpawnPoint(@Nonnull PlayerRef dyingPlayer) {
        List<ArenaConfig.SpawnPoint> spawnPoints = config.getSpawnPoints();
        if (spawnPoints == null || spawnPoints.isEmpty())
            return null;

        ArenaConfig.SpawnPoint bestPoint = spawnPoints.getFirst();
        double maxMinDist = -1.0;
        boolean solo = true;

        for (ArenaConfig.SpawnPoint spawn : spawnPoints) {
            double currentMinDist = Double.MAX_VALUE;

            for (PlayerRef p : players) {
                if (p.equals(dyingPlayer))
                    continue;
                solo = false;

                double dist = spawn.getPosition().distanceTo(p.getTransform().getPosition());
                if (dist < currentMinDist) {
                    currentMinDist = dist;
                }
            }

            if (solo) {
                return spawnPoints.get(random.nextInt(spawnPoints.size()));
            }

            if (currentMinDist > maxMinDist) {
                maxMinDist = currentMinDist;
                bestPoint = spawn;
            }
        }
        return bestPoint;
    }

    // Extracted win check for reuse
    private void checkWinCondition() {
        int alivePlayers = players.size();

        if (alivePlayers <= 1) {
            if (alivePlayers == 1) {
                PlayerRef winner = players.getFirst();
                broadcastMessage("§6§l" + winner.getUsername() + " wins!");
                // winner logic here if needed
            } else {
                broadcastMessage("§7No winner - game ended.");
            }
            state = GameState.ENDING;
            endingTicks = 0;
        }
    }

    public boolean hasPlayer(@Nonnull PlayerRef playerRef) {
        return players.contains(playerRef);
    }

    // === State Machine Tick ===

    public void tick(@Nonnull Store<EntityStore> store) {
        processPendingDeaths(store);

        switch (state) {
            case WAITING -> tickWaiting();
            case STARTING -> tickStarting(store);
            case INGAME -> tickInGame();
            case ENDING -> tickEnding(store);
        }
    }

    private void tickWaiting() {
        // Auto-start when minimum players reached
        if (players.size() >= config.getMinPlayers()) {
            startCountdown();
        }
    }

    private void tickStarting(@Nonnull Store<EntityStore> store) {
        countdownTicks++;

        // Dynamic timer logic
        int requiredSeconds = 30;
        if (players.size() >= config.getMaxPlayers()) {
            requiredSeconds = 5;
        }

        int totalCountdownTicks = requiredSeconds * TICKS_PER_SECOND;

        int remainingSeconds = (totalCountdownTicks - countdownTicks) / TICKS_PER_SECOND;

        // Prevent negative announcement spam if we switched modes
        if (remainingSeconds < 0)
            remainingSeconds = 0;

        // Announce countdown at specific seconds
        boolean shouldAnnounce = (countdownTicks % TICKS_PER_SECOND == 0);

        if (shouldAnnounce && remainingSeconds > 0) {
            if (remainingSeconds == 30 || remainingSeconds == 15 || remainingSeconds <= 10) {
                String color = remainingSeconds <= 3 ? "§c" : "§e";
                broadcastMessage(color + "Starting in " + remainingSeconds + "...");
            }
        }

        // Countdown finished
        if (countdownTicks >= totalCountdownTicks) {
            startGame(store);
        }
    }

    private void tickInGame() {
        // Check win condition - last player standing
        checkWinCondition();
    }

    private void tickEnding(@Nonnull Store<EntityStore> store) {
        endingTicks++;

        // At 3 seconds: Send everyone to hub
        if (endingTicks == 3 * TICKS_PER_SECOND) {
            LOGGER.atInfo().log("[GameArena] Ending game, sending players to hub...");
            for (PlayerRef playerRef : new ArrayList<>(players)) {
                try {
                    Ref<EntityStore> playerEntity = playerRef.getReference();
                    if (playerEntity != null) {
                        // Safe transfer: Reset state
                        // CommandBuffer restricted, using direct removal + try-catch
                        try {
                            store.removeComponent(playerEntity, DeathComponent.getComponentType());
                        } catch (Exception e) {
                            // Ignored - component might not exist or archetype mismatch
                        }

                        try {
                            EntityStatMap stats = store.getComponent(playerEntity, EntityStatMap.getComponentType());
                            if (stats != null) {
                                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
                            }
                        } catch (Exception e) {
                            LOGGER.atWarning().log("Failed to reset stats for %s", playerRef.getUsername());
                        }

                        SkyrushCorePlugin.get().getInstanceManager().sendToHub(store, playerEntity, playerRef);
                    }
                } catch (Exception e) {
                    LOGGER.atSevere().withCause(e).log("Error sending player %s to hub", playerRef.getUsername());
                }
            }
            players.clear();
        }

        // Wait for world to be empty before cleanup (prevents
        // IndexOutOfBoundsException)
        if (endingTicks >= 4 * TICKS_PER_SECOND) {
            // Check if world is actually empty
            boolean isWorldEmpty = true;
            if (instanceWorld != null) {
                // Check physical entity count in store
                // This ensures we don't delete world if players are still logically present in
                // ECS
                int playerCount = instanceWorld.getEntityStore().getStore()
                        .getEntityCountFor(com.hypixel.hytale.server.core.entity.entities.Player.getComponentType());
                if (playerCount > 0) {
                    isWorldEmpty = false;
                }
            }

            // Clean up if empty OR forced timeout (e.g. 10 seconds)
            if (isWorldEmpty || endingTicks >= 10 * TICKS_PER_SECOND) {
                if (!isWorldEmpty) {
                    LOGGER.atWarning().log("Force cleaning up arena %s despite players remaining!", arenaId);
                }
                cleanup();
            }
        }
    }

    // === State Transitions ===

    public void startCountdown() {
        if (state != GameState.WAITING)
            return;

        state = GameState.STARTING;
        countdownTicks = 0;
        broadcastMessage("§a§lGame starting!");

        LOGGER.atInfo().log("[GameArena] Arena %s starting countdown", arenaId);
    }

    /**
     * Force start by admin, even with fewer than minPlayers
     */
    public void forceStart() {
        if (state != GameState.WAITING)
            return;
        if (players.isEmpty())
            return;

        broadcastMessage("§6Admin force-started the game!");
        startCountdown();
    }

    /**
     * Force end by admin
     */
    public void forceEnd() {
        if (state == GameState.ENDING)
            return;

        broadcastMessage("§c§lRound force-ended by admin!");
        state = GameState.ENDING;
        endingTicks = 0;
    }

    private void startGame(@Nonnull Store<EntityStore> store) {
        state = GameState.INGAME;
        broadcastMessage("§c§lFIGHT!");

        // Teleport all players to distributed spawn positions
        teleportPlayersToSpawns(store);

        // Enable PvP for combat
        if (instanceWorld != null) {
            instanceWorld.getWorldConfig().setPvpEnabled(true);
            LOGGER.atInfo().log("[GameArena] PvP enabled for arena %s", arenaId);
        }

        LOGGER.atInfo().log("[GameArena] Arena %s game started with %d players", arenaId, players.size());
    }

    private void teleportPlayersToSpawns(@Nonnull Store<EntityStore> store) {
        List<ArenaConfig.SpawnPoint> spawnPoints = config.getSpawnPoints();
        if (spawnPoints == null || spawnPoints.isEmpty()) {
            LOGGER.atWarning().log("No spawn points configured for arena %s", arenaId);
            return;
        }

        int playerCount = players.size();
        for (int i = 0; i < playerCount; i++) {
            PlayerRef playerRef = players.get(i);

            // Assign spawn index (round robin)
            int spawnIndex = i % spawnPoints.size();
            ArenaConfig.SpawnPoint spawn = spawnPoints.get(spawnIndex);

            // Teleport player
            teleportPlayer(store, playerRef, spawn.getPosition(), spawn.getYaw());
        }
    }

    private void teleportPlayer(@Nonnull Store<EntityStore> store, @Nonnull PlayerRef playerRef,
            @Nonnull Vector3d position, float yaw) {
        if (instanceWorld == null)
            return;

        // CRITICAL FIX: Resolve Ref from the Store we are using!
        // playerRef.getReference() might return a Ref for a DIFFERENT world/store if
        // cached/stale.
        // We know 'store' is where the player CURRENTLY is (e.g. Hub).
        Ref<EntityStore> playerEntity = null;

        // Try to look up by UUID to ensure we get the Ref for THIS store
        try {
            EntityStore es = store.getExternalData();
            if (es != null) {
                playerEntity = es.getRefFromUUID(playerRef.getUuid());
            }
        } catch (Exception e) {
            // Fallback to playerRef if access fails
            playerEntity = playerRef.getReference();
        }

        if (playerEntity == null) {
            // Last resort
            playerEntity = playerRef.getReference();
        }

        if (playerEntity == null) {
            LOGGER.atWarning().log("Could not find entity ref for player %s", playerRef.getUsername());
            return;
        }

        // Validate Ref belongs to Store (if method exists) or just try
        // The crash comes from Store.getComponent calling Ref.validate.

        Vector3f rotation = new Vector3f(0f, yaw, 0f);
        Teleport teleport = Teleport.createForPlayer(instanceWorld, position, rotation);

        try {
            store.addComponent(playerEntity, Teleport.getComponentType(), teleport);

            // Explicitly set HeadRotation too
            HeadRotation headRotation = store.getComponent(playerEntity, HeadRotation.getComponentType());
            if (headRotation != null) {
                headRotation.teleportRotation(rotation);
            }
        } catch (Exception e) {
            LOGGER.atSevere().withCause(e).log("Failed to teleport player %s", playerRef.getUsername());
        }
    }

    private void eliminatePlayer(PlayerRef playerRef, Store<EntityStore> store) {
        broadcastMessage("§c§l" + playerRef.getUsername() + " has been eliminated!");

        // Remove from active game logic
        players.remove(playerRef);
        playerLives.remove(playerRef);

        // Revive before sending to avoid ghosting/desync
        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity != null) {
            // Remove DeathComponent if present
            store.removeComponent(playerEntity, DeathComponent.getComponentType());

            // Maximize Health
            EntityStatMap stats = store.getComponent(playerEntity, EntityStatMap.getComponentType());
            if (stats != null) {
                stats.maximizeStatValue(DefaultEntityStatTypes.getHealth());
            }

            // Send back to hub immediately
            SkyrushCorePlugin.get().getInstanceManager().sendToHub(store, playerEntity, playerRef);
        }
    }

    private void cleanup() {
        LOGGER.atInfo().log("[GameArena] Cleaning up arena %s", arenaId);

        // SAFELY remove instance - verify it's actually an instance world!
        if (instanceWorldName != null && instanceWorldName.startsWith("instance-")) {
            LOGGER.atInfo().log("[GameArena] Removing instance world: %s", instanceWorldName);
            InstancesPlugin.safeRemoveInstance(instanceWorldName);
        } else {
            LOGGER.atWarning().log("[GameArena] NOT removing world '%s' - doesn't look like an instance!",
                    instanceWorldName);
        }
        instanceWorld = null;
        instanceWorldName = null;

        // Remove from GameManager
        GameManager.get().removeArena(this);
    }

    // === Helpers ===

    private void broadcastMessage(@Nonnull String message) {
        Message msg = Message.raw(message);
        for (PlayerRef playerRef : players) {
            playerRef.sendMessage(msg);
        }
    }

    // === Getters & Setters ===

    public String getArenaId() {
        return arenaId;
    }

    public GameState getState() {
        return state;
    }

    public ArenaConfig getConfig() {
        return config;
    }

    public int getPlayerCount() {
        return players.size();
    }

    public boolean isFull() {
        return players.size() >= config.getMaxPlayers();
    }

    public void setInstanceWorld(@Nonnull World world) {
        this.instanceWorld = world;
        this.instanceWorldName = world.getName(); // Store name for safe deletion
        LOGGER.atInfo().log("[GameArena] Instance world set: %s", instanceWorldName);
    }

    public World getInstanceWorld() {
        return instanceWorld;
    }

    public List<PlayerRef> getPlayers() {
        return players;
    }
}
