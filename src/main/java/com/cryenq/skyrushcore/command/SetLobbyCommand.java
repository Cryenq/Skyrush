package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.config.LobbySpawnData;
import com.cryenq.skyrushcore.manager.InstanceManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Vector3d;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * SetLobbyCommand - Admin command to set the global lobby spawn point.
 * Sets the spawn to the player's current position and world.
 * <p>
 * THREAD-SAFETY: Extends AbstractPlayerCommand which ensures execution on the
 * correct world thread.
 * Position reading from TransformComponent is safe within this context.
 * 
 * @author Cryenq
 */
public class SetLobbyCommand extends AbstractPlayerCommand {

    private final InstanceManager instanceManager;

    public SetLobbyCommand(InstanceManager instanceManager) {
        super("setlobby", "Sets the lobby spawn point to your current position. (Admin)");
        this.instanceManager = instanceManager;

        // Admin only - requires operator permissions (Creative mode)
        this.setPermissionGroup(GameMode.Creative);
    }

    /**
     * Executed on the player's world thread.
     * 
     * @param ctx       The command context
     * @param store     The entity store
     * @param ref       The entity reference
     * @param playerRef The player reference component
     * @param world     The player's current world
     */
    @Override
    protected void execute(
            @Nonnull CommandContext ctx,
            @Nonnull Store<EntityStore> store,
            @Nonnull Ref<EntityStore> ref,
            @Nonnull PlayerRef playerRef,
            @Nonnull World world) {
        /*
         * THREAD-SAFETY NOTE:
         * AbstractPlayerCommand guarantees this method runs on the player's world
         * thread.
         * We can safely read TransformComponent here without any additional wrappers.
         */

        // Get player's current world name
        String worldName = world.getName();

        // Get player's current position from TransformComponent
        TransformComponent transform = store.getComponent(ref, TransformComponent.getComponentType());

        if (transform == null) {
            ctx.sendMessage(Message.raw("§cError: Could not read your position."));
            return;
        }

        Vector3d position = transform.getPosition();

        // Create and save the new lobby spawn data
        LobbySpawnData spawnData = new LobbySpawnData(
                worldName,
                position.getX(),
                position.getY(),
                position.getZ());

        // Update InstanceManager (thread-safe via AtomicReference)
        instanceManager.setLobbySpawn(spawnData);

        // Confirm to admin
        ctx.sendMessage(Message.raw(String.format(
                "§aLobby spawn point set to: §e%s §aat §e(%.2f, %.2f, %.2f)",
                worldName, position.getX(), position.getY(), position.getZ())));
    }
}
