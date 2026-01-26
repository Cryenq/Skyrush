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
        this.random = new Random();
        this.state = GameState.WAITING;
        this.countdownTicks = 0;
        this.endingTicks = 0;

        LOGGER.atInfo().log("[GameArena] Created arena %s with template %s", arenaId, config.getTemplateName());
    }

    // === Player Management ===

    public boolean addPlayer(@Nonnull PlayerRef playerRef) {
        if (players.size() >= config.getMaxPlayers()) {
            return false;
        }
        if (state != GameState.WAITING) {
            return false;
        }

        players.add(playerRef);
        broadcastMessage(
                "§a" + playerRef.getUsername() + " joined! §7(" + players.size() + "/" + config.getMaxPlayers() + ")");

        LOGGER.atInfo().log("[GameArena] Player %s joined arena %s (%d/%d)",
                playerRef.getUsername(), arenaId, players.size(), config.getMaxPlayers());

        return true;
    }

    public void removePlayer(@Nonnull PlayerRef playerRef) {
        players.remove(playerRef);
        LOGGER.atInfo().log("[GameArena] Player %s left arena %s", playerRef.getUsername(), arenaId);

        // If game is in progress/starting, check if we need to end it
        if (state == GameState.INGAME || state == GameState.STARTING) {
            checkWinCondition();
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

        int totalCountdownTicks = config.getCountdownSeconds() * TICKS_PER_SECOND;
        int remainingSeconds = (totalCountdownTicks - countdownTicks) / TICKS_PER_SECOND;

        // Announce countdown at specific seconds
        if (countdownTicks % TICKS_PER_SECOND == 0 && remainingSeconds > 0 && remainingSeconds <= 10) {
            String color = remainingSeconds <= 3 ? "§c" : "§e";
            broadcastMessage(color + "Starting in " + remainingSeconds + "...");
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
        Vector3d center = config.getFightCenterPos();
        double radius = config.getSpawnRadius();
        int playerCount = players.size();

        for (int i = 0; i < playerCount; i++) {
            PlayerRef playerRef = players.get(i);

            // Distribute players around the center
            double angle = (2 * Math.PI * i) / playerCount;
            double x = center.getX() + Math.cos(angle) * radius;
            double z = center.getZ() + Math.sin(angle) * radius;
            Vector3d spawnPos = new Vector3d(x, center.getY(), z);

            // Teleport player
            teleportPlayer(store, playerRef, spawnPos);
        }
    }

    private void teleportPlayer(@Nonnull Store<EntityStore> store, @Nonnull PlayerRef playerRef,
            @Nonnull Vector3d position) {
        if (instanceWorld == null)
            return;

        Ref<EntityStore> playerEntity = playerRef.getReference();
        if (playerEntity == null)
            return;

        Vector3f rotation = new Vector3f(0, 0, 0);
        Teleport teleport = Teleport.createForPlayer(instanceWorld, position, rotation);
        store.addComponent(playerEntity, Teleport.getComponentType(), teleport);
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
