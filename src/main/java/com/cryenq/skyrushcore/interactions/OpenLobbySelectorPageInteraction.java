package com.cryenq.skyrushcore.interactions;

import com.cryenq.skyrushcore.pages.LobbySelectorPage;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.jetbrains.annotations.NotNull;

public class OpenLobbySelectorPageInteraction extends SimpleInteraction {




    @Override
    protected void tick0(boolean firstRun, float time, @NotNull InteractionType type, @NotNull InteractionContext context, @NotNull CooldownHandler cooldownHandler) {
        Ref<EntityStore> owningEntity = context.getOwningEntity();
        Store<EntityStore> store = owningEntity.getStore();
        Player player = store.getComponent(owningEntity, Player.getComponentType());


        if (player == null)
            return;
        PlayerRef playerRef = store.getComponent(owningEntity, PlayerRef.getComponentType());
        if (playerRef == null)
            return;
        // Pass dynamic data to the page
        // In a real plugin, these would come from your server/game state

        LobbySelectorPage page = new LobbySelectorPage(
                playerRef,
                42,           // playersOnline
                7,            // questCount
                "3h 24m"      // uptime
        );

        player.getPageManager().openCustomPage(owningEntity, store, page);
    }
}
