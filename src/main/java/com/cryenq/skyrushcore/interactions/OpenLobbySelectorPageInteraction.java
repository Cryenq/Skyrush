package com.cryenq.skyrushcore.interactions;

import com.cryenq.skyrushcore.pages.LobbySelectorPage;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.WaitForDataFrom;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import javax.annotation.Nonnull;

/**
 * Custom Interaction for opening the LobbySelector UI.
 * Uses SimpleInstantInteraction pattern from Hytale API.
 */
public class OpenLobbySelectorPageInteraction extends SimpleInstantInteraction {

    public static final BuilderCodec<OpenLobbySelectorPageInteraction> CODEC = BuilderCodec.builder(
            OpenLobbySelectorPageInteraction.class,
            OpenLobbySelectorPageInteraction::new,
            SimpleInstantInteraction.CODEC).build();

    public OpenLobbySelectorPageInteraction() {
    }

    @Nonnull
    @Override
    public WaitForDataFrom getWaitForDataFrom() {
        return WaitForDataFrom.Server;
    }

    @Override
    protected void firstRun(@Nonnull InteractionType type, @Nonnull InteractionContext context,
            @Nonnull CooldownHandler cooldownHandler) {
        Ref<EntityStore> ref = context.getEntity();
        var commandBuffer = context.getCommandBuffer();

        // Get Player component
        Player player = commandBuffer.getComponent(ref, Player.getComponentType());
        if (player == null) {
            System.out.println("[OpenLobbySelectorPage] Player component is null!");
            return;
        }

        // Get PlayerRef component
        PlayerRef playerRef = commandBuffer.getComponent(ref, PlayerRef.getComponentType());
        if (playerRef == null) {
            System.out.println("[OpenLobbySelectorPage] PlayerRef is null!");
            return;
        }

        // Send debug message to player
        playerRef.sendMessage(Message.raw("[Skyrush] Opening Lobby Selector..."));
        System.out.println("[OpenLobbySelectorPage] Right-click detected! Opening UI for: " + playerRef.getUsername());

        // Create and open the page
        LobbySelectorPage page = new LobbySelectorPage(
                playerRef,
                42, // playersOnline
                7, // questCount
                "3h 24m" // uptime
        );

        player.getPageManager().openCustomPage(ref, commandBuffer.getStore(), page);
    }
}
