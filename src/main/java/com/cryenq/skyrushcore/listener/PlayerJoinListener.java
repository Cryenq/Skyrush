package com.cryenq.skyrushcore.listener;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.cryenq.skyrushcore.config.LobbySpawnData;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;

/**
 * PlayerJoinListener - Handles player join events using PlayerConnectEvent.
 * <p>
 * This is the CORRECT way to handle player spawning in a custom world:
 * - PlayerConnectEvent fires BEFORE the player is added to any world
 * - event.setWorld() sets the target world for initial spawn
 * - This avoids teleport conflicts and is more performant (no double load)
 * <p>
 * NOTE: This is NOT an ECS System (RefSystem). It's a simple event listener
 * registered via EventRegistry.
 * 
 * @author Cryenq
 */
public class PlayerJoinListener {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final SkyrushCorePlugin plugin;

    public PlayerJoinListener(SkyrushCorePlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Called when a player connects to the server, BEFORE they spawn.
     * This is the ideal place to redirect them to the lobby world.
     * 
     * @param event The player connect event
     */
    public void onPlayerConnect(PlayerConnectEvent event) {
        // Get lobby spawn configuration
        LobbySpawnData lobbySpawn = plugin.getInstanceManager().getLobbySpawn();

        if (lobbySpawn == null) {
            LOGGER.atInfo().log("[PlayerJoinListener] Player %s connecting - no lobby configured, using default world",
                    event.getPlayerRef().getUsername());
            return; // Let them spawn in default world
        }

        // Get the lobby world
        World lobbyWorld = Universe.get().getWorld(lobbySpawn.getWorldName());

        if (lobbyWorld == null) {
            LOGGER.atWarning().log(
                    "[PlayerJoinListener] Lobby world '%s' not found! Player %s will spawn in default world.",
                    lobbySpawn.getWorldName(), event.getPlayerRef().getUsername());
            return; // Fallback to default world
        }

        /*
         * IMPORTANT: setWorld() changes where the player will spawn.
         * This happens BEFORE the player is added to any world store,
         * so there are no threading/timing conflicts.
         * 
         * This is much cleaner than teleporting after spawn!
         */
        event.setWorld(lobbyWorld);

        LOGGER.atInfo().log("[PlayerJoinListener] Player %s will spawn in lobby world '%s'",
                event.getPlayerRef().getUsername(), lobbySpawn.getWorldName());
    }
}
