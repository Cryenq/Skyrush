package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.game.GameArena;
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
 * Command: /endround
 * Admin command to force-end the current round.
 */
public class EndRoundCommand extends AbstractPlayerCommand {

    public EndRoundCommand() {
        super("endround", "Force-end the round (Admin only).");
        this.setPermissionGroup(GameMode.Creative); // Admin only
    }

    @Override
    protected void execute(
            @Nonnull CommandContext ctx,
            @Nonnull Store<EntityStore> store,
            @Nonnull Ref<EntityStore> ref,
            @Nonnull PlayerRef playerRef,
            @Nonnull World world) {

        // Find the arena the player is in
        GameArena arena = GameManager.get().findArenaForPlayer(playerRef);

        if (arena == null) {
            ctx.sendMessage(Message.raw("§cYou are not in an arena!"));
            return;
        }

        // Force end
        arena.forceEnd();
        ctx.sendMessage(Message.raw("§a§lRound force-ended!"));
    }
}
