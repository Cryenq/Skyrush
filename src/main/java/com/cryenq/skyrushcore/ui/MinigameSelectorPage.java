package com.cryenq.skyrushcore.ui;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.packets.interface_.CustomPageLifetime;
import com.hypixel.hytale.server.core.entity.entities.player.pages.BasicCustomUIPage;
import com.hypixel.hytale.server.core.ui.builder.UICommandBuilder;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import javax.annotation.Nonnull;

/**
 * MinigameSelectorPage - Custom UI page for selecting minigames.
 * <p>
 * This page is displayed when a player right-clicks the Voidheart item.
 * Using BasicCustomUIPage for simple static display (per TroubleDev tutorial).
 * 
 * @author Cryenq
 */
public class MinigameSelectorPage extends BasicCustomUIPage {

    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public MinigameSelectorPage(@Nonnull PlayerRef playerRef) {
        // CanDismiss - player can close with ESC key
        super(playerRef, CustomPageLifetime.CanDismiss);
    }

    /**
     * Builds the UI layout.
     * Path is relative to: resources/Common/UI/Custom/
     */
    @Override
    public void build(@Nonnull UICommandBuilder cmd) {
        // Load the simple test UI file
        cmd.append("Pages/GameMenu_Simple.ui");
        LOGGER.atInfo().log("[MinigameSelectorPage] Loading UI file Pages/GameMenu_Simple.ui");
    }
}
