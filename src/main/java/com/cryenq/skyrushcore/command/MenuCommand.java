package com.cryenq.skyrushcore.command;

import com.cryenq.skyrushcore.ui.MinigameSelectorPage;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.command.system.CommandContext;
import com.hypixel.hytale.server.core.command.system.basecommands.AbstractPlayerCommand;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.jetbrains.annotations.NotNull;

/**
 * MenuCommand - Opens the Minigame Selector UI.
 * Accessible via /menu or /games.
 */
public class MenuCommand extends AbstractPlayerCommand {

    public MenuCommand() {
        super("menu", "Opens the Minigame Menu");
    }

    @Override
    protected void execute(@NotNull CommandContext ctx, @NotNull Store<EntityStore> store,
            @NotNull Ref<EntityStore> ref, @NotNull PlayerRef playerRef, @NotNull World world) {
        // Fetch the player entity object
        Player player = ctx.senderAs(Player.class);

        if (player == null) {
            return;
        }

        // Open the Minigame Selector Page
        // Assuming test pattern: player.getPageManager().openCustomPage(...)
        player.getPageManager().openCustomPage(ref, store, new MinigameSelectorPage(playerRef));
    }
}
