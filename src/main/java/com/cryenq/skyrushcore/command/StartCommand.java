package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.game.GameArena;
import com.cryenq.skyrushcore.game.GameManager;
import com.cryenq.skyrushcore.game.GameState;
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
 * Command: /start
 * Admin command to force-start an arena even with fewer than minPlayers.
 */
public class StartCommand extends AbstractPlayerCommand {

    public StartCommand() {
        super("start", "Force-start the arena (Admin only).");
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
            ctx.sendMessage(Message.raw("§cYou are not in an arena! Use /join first."));
            return;
        }

        if (arena.getState() != GameState.WAITING) {
            ctx.sendMessage(Message.raw("§cArena is not in waiting state. Current: " + arena.getState()));
            return;
        }

        if (arena.getPlayerCount() < 1) {
            ctx.sendMessage(Message.raw("§cNeed at least 1 player to start!"));
            return;
        }

        // Force start
        arena.forceStart();
        ctx.sendMessage(Message.raw("§a§lForce-starting arena!"));
    }
}
