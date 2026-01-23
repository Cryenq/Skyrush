package com.cryenq.skyrushcore.ui;

import com.cryenq.skyrushcore.SkyrushCorePlugin;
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
 * MinigameSelectorPage - Interactive UI for selecting minigames.
 */
public class MinigameSelectorPage extends InteractiveCustomUIPage<MenuEventData> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public MinigameSelectorPage(@Nonnull PlayerRef playerRef) {
        // CanDismiss: ESC closes the menu
        super(playerRef, CustomPageLifetime.CanDismiss, MenuEventData.CODEC);
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref, @Nonnull UICommandBuilder cmd,
            @Nonnull UIEventBuilder events, @Nonnull Store<EntityStore> store) {
        // 1. Load UI Layout
        cmd.append("Pages/GameMenu.ui");

        // 2. Bind Events
        // When #BtnSkyrush is clicked, send gameName="Skyrush"
        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#BtnSkyrush",
                EventData.of("GameName", "Skyrush"));

        // When #BtnBedwars is clicked, send gameName="Bedwars"
        events.addEventBinding(
                CustomUIEventBindingType.Activating,
                "#BtnBedwars",
                EventData.of("GameName", "Bedwars"));

        LOGGER.atInfo().log("[MinigameSelectorPage] Built interactive UI for player");
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store,
            @Nonnull MenuEventData data) {
        String game = data.gameName;
        LOGGER.atInfo().log("[MinigameSelectorPage] Received click event for: %s", game);

        if (game != null) {
            // Close menu
            this.close();

            // Execute logic on World Thread (Thread-Safety)
            store.getExternalData().getWorld().execute(() -> {
                if ("Skyrush".equals(game)) {
                    // Send to Skyrush instance
                    if (ref.isValid()) {
                        SkyrushCorePlugin.get().getInstanceManager().sendToGame(store, ref, "skyrush_hub");
                        LOGGER.atInfo().log("Sending player to Skyrush...");
                    }
                } else if ("Bedwars".equals(game)) {
                    LOGGER.atInfo().log("Bedwars not implemented yet.");
                }
            });
        }
    }
}
