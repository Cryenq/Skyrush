package com.cryenq.skyrushcore.listener;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.cryenq.skyrushcore.config.LobbySpawnData;
import com.hypixel.hytale.component.Holder;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.math.vector.Vector3f;
import com.hypixel.hytale.server.core.event.events.player.PlayerConnectEvent;
import com.hypixel.hytale.server.core.modules.entity.component.HeadRotation;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/**
 * PlayerJoinListener - Handles player join events using PlayerConnectEvent.
 * <p>
 * This is the CORRECT way to handle player spawning in a custom world:
 * - PlayerConnectEvent fires BEFORE the player is added to any world
 * - event.setWorld() sets the target world for initial spawn
 * - holder.ensureAndGetComponent(TransformComponent) sets spawn position
 * - This avoids teleport conflicts and is more performant (no double load)
 * <p>
 * Pattern learned from InstancesPlugin.onPlayerConnect() in decompile.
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
     * This is the ideal place to redirect them to the lobby world and set spawn
     * position.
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
         * Set the spawn world - this happens BEFORE the player is added to any world
         * store.
         */
        event.setWorld(lobbyWorld);

        /*
         * Set the spawn position via TransformComponent on the Holder.
         * 
         * Pattern from InstancesPlugin.onPlayerConnect():
         * TransformComponent transformComponent =
         * holder.ensureAndGetComponent(TransformComponent.getComponentType());
         * transformComponent.setPosition(transform.getPosition());
         * 
         * This sets WHERE in the world the player will spawn, not just WHICH world.
         */
        Holder<EntityStore> holder = event.getHolder();
        TransformComponent transformComponent = holder.ensureAndGetComponent(TransformComponent.getComponentType());

        // Set spawn position from lobby config
        Vector3d spawnPosition = new Vector3d(lobbySpawn.getX(), lobbySpawn.getY(), lobbySpawn.getZ());
        transformComponent.setPosition(spawnPosition);

        // Optionally set rotation (facing direction) - default to 0
        Vector3f rotation = new Vector3f(0.0f, 0.0f, 0.0f);
        transformComponent.setRotation(rotation);

        // CRITICAL FIX: Ensure HeadRotation component exists to prevent NPE in
        // TargetUtil.getLook
        // This stops the "Hub world removed exceptionally" crash.
        HeadRotation headRotation = holder.ensureAndGetComponent(HeadRotation.getComponentType());
        headRotation.teleportRotation(rotation);

        LOGGER.atInfo().log("[PlayerJoinListener] Player %s will spawn in lobby '%s' at (%.2f, %.2f, %.2f)",
                event.getPlayerRef().getUsername(),
                lobbySpawn.getWorldName(),
                lobbySpawn.getX(), lobbySpawn.getY(), lobbySpawn.getZ());
    }
}
