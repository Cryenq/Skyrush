package com.cryenq.skyrushcore.listener;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
import com.hypixel.hytale.component.AddReason;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.dependency.Dependency;
import com.hypixel.hytale.component.query.Query;
import com.hypixel.hytale.component.system.RefSystem;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;
import java.util.Collections;
import java.util.Set;

/**
 * PlayerConnectionListener - Handles player join events.
 * Automatically sends new players to the lobby.
 * <p>
 * IMPLEMENTATION: Uses RefSystem to react to player entity creation.
 * RefSystem events fire on the world thread where the entity was added.
 * <p>
 * THREAD-SAFETY:
 * - onEntityAdded runs on the world thread (safe to access ECS data)
 * - sendToHub uses Teleport component for cross-world teleportation
 * 
 * @author Cryenq
 */
public class PlayerConnectionListener extends RefSystem<EntityStore> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private final SkyrushCorePlugin plugin;

    public PlayerConnectionListener(SkyrushCorePlugin plugin) {
        this.plugin = plugin;
    }

    @Nonnull
    @Override
    public Set<Dependency<EntityStore>> getDependencies() {
        return Collections.emptySet();
    }

    @Override
    public Query<EntityStore> getQuery() {
        // Filter for entities with PlayerRef component (= players)
        return PlayerRef.getComponentType();
    }

    /**
     * Called when a new entity matching our query is added to the world.
     * This fires when a player joins the server/world.
     * <p>
     * THREAD-SAFETY: This method runs on the world thread where the player joined.
     * We can safely access ECS data here.
     * 
     * @param ref           The entity reference (the player)
     * @param reason        The reason for adding
     * @param store         The entity store
     * @param commandBuffer Command buffer for deferred entity changes
     */
    @Override
    public void onEntityAdded(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull AddReason reason,
            @Nonnull Store<EntityStore> store,
            @Nonnull CommandBuffer<EntityStore> commandBuffer) {
        // Get PlayerRef component
        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());

        if (playerRef == null) {
            return;
        }

        LOGGER.atInfo().log("[PlayerConnectionListener] Player joined: %s", playerRef.getUsername());

        /*
         * THREAD-SAFETY:
         * We're inside a RefSystem (onEntityAdded), so the Store is processing.
         * We MUST use the CommandBuffer for deferred component writes!
         * 
         * Per Technische Spezifikation:
         * "Schreiben (Deferred) → commandBuffer.addComponent(entityRef, new MyComponent())"
         */

        boolean success = plugin.getInstanceManager().sendToHub(commandBuffer, ref, playerRef);

        if (success) {
            LOGGER.atInfo().log("[PlayerConnectionListener] Queued teleport to lobby for player %s",
                    playerRef.getUsername());
        } else {
            LOGGER.atInfo().log("[PlayerConnectionListener] Could not send %s to lobby (not configured)",
                    playerRef.getUsername());
        }
    }

    /**
     * Called when an entity matching our query is removed from the world.
     * This fires when a player leaves the server/world.
     * 
     * @param ref           The entity reference (the player)
     * @param reason        The reason for removal
     * @param store         The entity store
     * @param commandBuffer Command buffer for deferred entity changes
     */
    @Override
    public void onEntityRemove(
            @Nonnull Ref<EntityStore> ref,
            @Nonnull com.hypixel.hytale.component.RemoveReason reason,
            @Nonnull Store<EntityStore> store,
            @Nonnull CommandBuffer<EntityStore> commandBuffer) {
        // Get PlayerRef component
        PlayerRef playerRef = store.getComponent(ref, PlayerRef.getComponentType());

        if (playerRef != null) {
            LOGGER.atInfo().log("[PlayerConnectionListener] Player left: %s", playerRef.getUsername());
            // Future: Clean up player data, save stats, etc.
        }
    }
}
