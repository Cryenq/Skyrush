package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.manager.InstanceManager;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.GameMode;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * LobbyCommand - Teleports the executing player to the hub/lobby.
 * Command: /hub (or /lobby - register separately with same InstanceManager)
 * <p>
 * THREAD-SAFETY: Extends AbstractPlayerCommand which ensures execution on the
 * correct world thread.
 * The actual teleportation uses the Teleport component for safe cross-world
 * transfers.
 * 
 * @author Cryenq
 */
public class LobbyCommand extends AbstractPlayerCommand {

    private final InstanceManager instanceManager;

    public LobbyCommand(InstanceManager instanceManager, String commandName) {
        super(commandName, "Teleports you to the lobby.");
        this.instanceManager = instanceManager;

        // Available to all players (not just operators)
        this.setPermissionGroup(GameMode.Adventure);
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
         * We can safely access store and components here.
         * sendToHub() adds a Teleport component which is processed by the teleportation
         * system.
         */

        ctx.sendMessage(Message.raw("§aTeleporting to lobby..."));

        // Delegate to InstanceManager for safe teleportation via Teleport component
        boolean success = instanceManager.sendToHub(store, ref, playerRef);

        if (!success) {
            ctx.sendMessage(Message.raw("§cLobby spawn not configured! An admin needs to use /setlobby first."));
        }
    }
}
