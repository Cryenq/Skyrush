package com.cryenq.skyrushcore.ui;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.protocol.packets.interface_.CustomUIEventBindingType;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.EventData;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * MinigameSelectorPage - Interactive custom UI page for selecting minigames.
 * <p>
 * This page is displayed when a player right-clicks the Voidheart item.
 * It shows available minigames and handles player clicks.
 * <p>
 * Pattern from: OpenCustomUIInteraction and InteractiveCustomUIPage in
 * decompile.
 * 
 * @author Cryenq
 */
public class MinigameSelectorPage extends InteractiveCustomUIPage<MenuEventData> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public MinigameSelectorPage(@Nonnull PlayerRef playerRef) {
        // CanDismiss - player can close with ESC key
        super(playerRef, CustomPageLifetime.CanDismiss, MenuEventData.CODEC);
    }

    /**
     * Builds the UI layout and registers event bindings.
     * Called when the page is opened.
     * 
     * @param ref    Entity reference for the player
     * @param cmd    UICommandBuilder for loading UI files and setting data
     * @param events UIEventBuilder for registering button click handlers
     * @param store  Entity store for accessing components
     */
    @Override
    public void build(@Nonnull Ref<EntityStore> ref, @Nonnull UICommandBuilder cmd,
            @Nonnull UIEventBuilder events, @Nonnull Store<EntityStore> store) {

        // Load the UI definition file
        // Path is relative to: resources/Common/UI/Custom/
        cmd.append("Pages/GameMenu.ui");

        // Register click handlers for game buttons
        // When button is activated (clicked), send event data back to server

        // Skyrush button
        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#BtnSkyrush",
                EventData.of("Action", "play").append("Game", "skyrush"));

        // Bedwars button (placeholder for future)
        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#BtnBedwars",
                EventData.of("Action", "play").append("Game", "bedwars"));

        LOGGER.atInfo().log("[MinigameSelectorPage] Built UI for player %s", playerRef.getUsername());
    }

    /**
     * Handles button click events from the UI.
     * Called when a player clicks a bound element.
     * 
     * @param ref   Entity reference for the player
     * @param store Entity store
     * @param data  The deserialized event data from the UI
     */
    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store,
            @Nonnull MenuEventData data) {

        LOGGER.atInfo().log("[MinigameSelectorPage] Received event: action=%s, game=%s",
                data.action, data.game);

        if ("play".equals(data.action)) {
            // Close the menu first
            this.close();

            // Handle game selection
            if ("skyrush".equals(data.game)) {
                handleSkyrushClick(ref, store);
            } else if ("bedwars".equals(data.game)) {
                handleBedwarsClick(ref, store);
            }
        }
    }

    private void handleSkyrushClick(Ref<EntityStore> ref, Store<EntityStore> store) {
        LOGGER.atInfo().log("[MinigameSelectorPage] Player selected Skyrush");

        // Execute on world thread for thread-safety
        store.getExternalData().getWorld().execute(() -> {
            if (ref.isValid()) {
                // TODO: Implement game queue/matchmaking
                // For now, just log the selection
                LOGGER.atInfo().log("[MinigameSelectorPage] Would send player to Skyrush game...");
            }
        });
    }

    private void handleBedwarsClick(Ref<EntityStore> ref, Store<EntityStore> store) {
        LOGGER.atInfo().log("[MinigameSelectorPage] Player selected Bedwars (not implemented yet)");

        // TODO: Implement Bedwars queue
    }
}
