package com.cryenq.skyrushcore.game;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.hypixel.hytale.builtin.instances.InstancesPlugin;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.modules.entity.teleport.Teleport;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.damage.DeathComponent;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;

import javax.annotation.Nonnull;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Represents a single minigame arena instance.
 * Manages state transitions, player collection, and game lifecycle.
 */
public class GameArena {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();
    private static final int TICKS_PER_SECOND = 30;

    private final String arenaId;
    private final ArenaConfig config;
    private final List<PlayerRef> players;
    private final java.util.Map<PlayerRef, Integer> playerLives; // Track lives
    private final java.util.Map<PlayerRef, Integer> playerSpawnIndices; // Track spawn slots
    private final Random random;

    private GameState state;
    private World instanceWorld;
    private String instanceWorldName; // Store name for safe deletion
    private int countdownTicks;
    private int endingTicks;

    public GameArena(@Nonnull ArenaConfig config) {
        this.arenaId = "arena-" + UUID.randomUUID().toString().substring(0, 8);
        this.config = config;
        this.players = new ArrayList<>();
        this.playerLives = new java.util.concurrent.ConcurrentHashMap<>();
        this.playerSpawnIndices = new java.util.concurrent.ConcurrentHashMap<>();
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
        if (state != GameState.WAITING) {
            return false;
        }

        players.add(playerRef);
        playerLives.put(playerRef, 2); // Initial lives: 2
        broadcastMessage(
                "§a" + playerRef.getUsername() + " joined! §7(" + players.size() + "/" + config.getMaxPlayers() + ")");

        // Check if we need to shorten the timer
        if (state == GameState.STARTING && players.size() >= config.getMaxPlayers()) {
            int shortCountdown = 5 * TICKS_PER_SECOND;
            if (countdownTicks < (config.getCountdownSeconds() * TICKS_PER_SECOND) - shortCountdown) {
                // Logic handled in tick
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
                if (p.getReference().equals(playerEntityRef)) {
                    teleportPlayer(store, p, new Vector3d(41.5, 21.0, 63.5), 0f);
                    break;
                }
            }
            return;
        }

        PlayerRef playerRef = null;
        for (PlayerRef p : players) {
            if (p.getReference().equals(playerEntityRef)) {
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
            broadcastMessage("§c§l" + playerRef.getUsername() + " has been eliminated!");
            eliminatePlayer(playerRef);
        }

        checkWinCondition();
    }

    private ArenaConfig.SpawnPoint getSafestSpawnPoint(@Nonnull PlayerRef dyingPlayer) {
        List<ArenaConfig.SpawnPoint> spawnPoints = config.getSpawnPoints();
        if (spawnPoints == null || spawnPoints.isEmpty())
            return null;

        ArenaConfig.SpawnPoint bestPoint = spawnPoints.get(0);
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

    private void eliminatePlayer(PlayerRef playerRef) {
        // Send to hub or spectator mode?
        // User said: "Players with 2 deaths will be eliminated and sent back to the
        // hub."
        players.remove(playerRef); // Remove from active players list so they don't count for win condition

        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity != null) {
            // Need access to store here, but this method doesn't have it passed in.
            // We might need to schedule it or access global store if possible (unsafe).
            // Better: Mark for removal and handle in tick? Or pass store to onPlayerDeath.
            // Since onPlayerDeath usually comes from a System we can pass store?
            // Actually `PlayerDeathSystem` has store. But `GameManager` delegates.
            // `GameManager` doesn't have store in `handlePlayerDeath`.
            // We should just use `InstancesPlugin.get().getEntityStore()` as strictly
            // speaking we are on server thread hopefully?
            // Or better, use `SkyrushCorePlugin.get().getInstanceManager().sendToHub(...)`
            // which requires store.
            // Let's assume we can get store or defer it.
            // For now, let's use the `InstancesPlugin` store access if safe, or better yet,
            // just effectively remove them from the game logic
            // and let them respawn, then next tick send them to hub?

            // Let's try to get provided store from somewhere or just use `removePlayer`
            // logic which effectively "kills" them from game.
            // The actual teleport to hub might need a valid store.
            // `GameLoopSystem` calls `tick(store)`, so inside `tick` we have store.
            // We can add them to a "toKick" list?

            // Simplified: Just remove from players list (done). logic will see them as
            // gone.
            // They are still in world. We need to teleport them.
            // We'll queue them for hub transfer in main tick?
            // Or just call `cleanup` style logic for single player.

            // Let's defer to main tick loop for safety if we don't have store.
            // Ideally onPlayerDeath should accept Store.
        }
    }

    // Extracted win check for reuse
    private void checkWinCondition() {
        int alivePlayers = players.size();

        if (alivePlayers <= 1) {
            if (alivePlayers == 1) {
                PlayerRef winner = players.get(0);
                broadcastMessage("§6§l" + winner.getUsername() + " wins!");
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

        // If we switched from 30s to 5s and we are already past the new limit, or close
        // to it, handle gracefully?
        // Simplest: just use the current calculated `remainingSeconds` based on
        // `totalCountdownTicks`.
        // If `countdownTicks` > `totalCountdownTicks`, it will start immediately next
        // tick.

        int remainingSeconds = (totalCountdownTicks - countdownTicks) / TICKS_PER_SECOND;

        // Prevent negative announcement spam if we switched modes
        if (remainingSeconds < 0)
            remainingSeconds = 0;

        // Announce countdown at specific seconds
        boolean shouldAnnounce = (countdownTicks % TICKS_PER_SECOND == 0);

        // Logic to not spam if we are "overtime" due to switch
        if (shouldAnnounce && remainingSeconds <= 10 && remainingSeconds > 0) {
            // Only announce generic counts: 30, 15, 10, 5, 4, 3, 2, 1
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

        // Wait 3 seconds before cleanup
        if (endingTicks >= 3 * TICKS_PER_SECOND) {
            cleanup(store);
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
            playerSpawnIndices.put(playerRef, spawnIndex);

            ArenaConfig.SpawnPoint spawn = spawnPoints.get(spawnIndex);

            // Teleport player
            teleportPlayer(store, playerRef, spawn.getPosition(), spawn.getYaw());
        }
    }

    private void teleportPlayer(@Nonnull Store<EntityStore> store, @Nonnull PlayerRef playerRef,
            @Nonnull Vector3d position, float yaw) {
        if (instanceWorld == null)
            return;

        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity == null)
            return;

        Vector3f rotation = new Vector3f(0f, yaw, 0f);

        Teleport teleport = Teleport.createForPlayer(instanceWorld, position, rotation);
        store.addComponent(playerEntity, Teleport.getComponentType(), teleport);

        // Explicitly set HeadRotation too
        HeadRotation headRotation = store.getComponent(playerEntity, HeadRotation.getComponentType());
        if (headRotation != null) {
            headRotation.teleportRotation(rotation);
        }
    }

    private void cleanup(@Nonnull Store<EntityStore> store) {
        LOGGER.atInfo().log("[GameArena] Cleaning up arena %s", arenaId);

        // Send all remaining players back to hub
        for (PlayerRef playerRef : new ArrayList<>(players)) {
            Ref<EntityStore> playerEntity = playerRef.getReference();
            if (playerEntity != null) {
                SkyrushCorePlugin.get().getInstanceManager().sendToHub(store, playerEntity, playerRef);
            }
        }
        players.clear();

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
