package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.game.GameManager;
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
 * Command: /join
 * Adds the player to the minigame queue.
 * Will find an existing waiting arena or create a new one.
 */
public class JoinArenaCommand extends AbstractPlayerCommand {

    public JoinArenaCommand() {
        super("join", "Join a minigame arena.");
        this.setPermissionGroup(GameMode.Adventure);
    }

    @Override
    protected void execute(
            @Nonnull CommandContext ctx,
            @Nonnull Store<EntityStore> store,
            @Nonnull Ref<EntityStore> ref,
            @Nonnull PlayerRef playerRef,
            @Nonnull World world) {

        boolean success = GameManager.get().joinQueue(playerRef, ref, store, world);

        if (success) {
            ctx.sendMessage(Message.raw("§aJoining arena... Please wait."));
        } else {
            ctx.sendMessage(Message.raw("§cCould not join arena. You may already be in one."));
        }
    }
}
