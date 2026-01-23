package com.cryenq.skyrushcore.ui;

import com.hypixel.hytale.codec.builder.BuilderCodec;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.server.core.entity.entities.player.pages.InteractiveCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.ui.builder.UIEventBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import javax.annotation.Nonnull;

/**
 * MinigameSelectorPage - Interactive UI for selecting minigames.
 * Adapted to use the InteractiveCustomUIPage pattern (like Test1Ui).
 */
public class MinigameSelectorPage extends InteractiveCustomUIPage<MinigameSelectorPage.BindingData> {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public MinigameSelectorPage(@Nonnull PlayerRef playerRef) {
        super(playerRef, CustomPageLifetime.CanDismiss, BindingData.CODEC);
    }

    public static class BindingData {
        // Codec for data binding - empty for now as we have no dynamic data yet
        public static final BuilderCodec<BindingData> CODEC = BuilderCodec.builder(BindingData.class, BindingData::new)
                .build();
    }

    @Override
    public void build(@Nonnull Ref<EntityStore> ref, @Nonnull UICommandBuilder uiCommandBuilder, @Nonnull UIEventBuilder uiEventBuilder, @Nonnull Store<EntityStore> store) {
        // Load the UI file relative to Common/UI/Custom/
        uiCommandBuilder.append("Pages/gamemenu.ui");
        LOGGER.atInfo().log("[MinigameSelectorPage] Loading UI file Pages/gamemenu.ui");
    }

    @Override
    public void handleDataEvent(@Nonnull Ref<EntityStore> ref, @Nonnull Store<EntityStore> store, @Nonnull BindingData data) {
        super.handleDataEvent(ref, store, data);
        // Handle input events here later
    }
}
