package com.cryenq.skyrushcore.interaction;

import com.cryenq.skyrushcore.ui.MinigameSelectorPage;
import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.CommandBuffer;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.server.core.entity.InteractionContext;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.entity.entities.player.pages.PageManager;
import com.hypixel.hytale.server.core.modules.interaction.interaction.CooldownHandler;
import com.hypixel.hytale.server.core.modules.interaction.interaction.config.SimpleInstantInteraction;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * OpenMenuInteraction - Opens the minigame selector menu.
 * <p>
 * This interaction is triggered when a player right-clicks the Voidheart item.
 * It extends SimpleInstantInteraction for single-action execution.
 * <p>
 * Pattern from: OpenCustomUIInteraction, HubPortalInteraction in decompile.
 * 
 * @author Cryenq
 */
public class OpenMenuInteraction extends SimpleInstantInteraction {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    /**
     * Codec for JSON configuration of this interaction.
     * Extends the base SimpleInstantInteraction codec.
     */
    public static final BuilderCodec<OpenMenuInteraction> CODEC = BuilderCodec.builder(
            OpenMenuInteraction.class,
            OpenMenuInteraction::new,
            SimpleInstantInteraction.CODEC).build();

    public OpenMenuInteraction() {
        // Default constructor required for codec
    }

    /**
     * Called when the interaction is triggered (item right-click).
     * Opens the minigame selector UI for the player.
     * 
     * @param type            The interaction type (Primary, Secondary, etc.)
     * @param context         The interaction context with entity/world data
     * @param cooldownHandler Handler for interaction cooldowns
     */
    @Override
    protected void firstRun(@Nonnull InteractionType type, @Nonnull InteractionContext context,
            @Nonnull CooldownHandler cooldownHandler) {

        Ref<EntityStore> entityRef = context.getEntity();
        CommandBuffer<EntityStore> commandBuffer = context.getCommandBuffer();

        // Get player component
        Player player = commandBuffer.getComponent(entityRef, Player.getComponentType());
        if (player == null) {
            LOGGER.atWarning().log("[OpenMenuInteraction] No player component found");
            return;
        }

        // Get player ref for the UI page
        PlayerRef playerRef = commandBuffer.getComponent(entityRef, PlayerRef.getComponentType());
        if (playerRef == null) {
            LOGGER.atWarning().log("[OpenMenuInteraction] No PlayerRef component found");
            return;
        }

        // Check if a custom page is already open
        PageManager pageManager = player.getPageManager();
        if (pageManager.getCustomPage() != null) {
            LOGGER.atInfo().log("[OpenMenuInteraction] A page is already open, skipping");
            return;
        }

        // Open the minigame selector page
        MinigameSelectorPage selectorPage = new MinigameSelectorPage(playerRef);
        pageManager.openCustomPage(entityRef, commandBuffer.getStore(), selectorPage);

        LOGGER.atInfo().log("[OpenMenuInteraction] Opened minigame selector for %s", playerRef.getUsername());
    }
}
