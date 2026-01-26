package com.cryenq.skyrushcore.listener;

import com.cryenq.skyrushcore.game.GameArena;
import com.cryenq.skyrushcore.game.GameManager;
import com.hypixel.hytale.server.core.event.events.player.PlayerDisconnectEvent;

/**
 * Listener to handle player disconnects and clean up arena state.
 */
public class PlayerDismissListener {

    public void onPlayerDisconnect(PlayerDisconnectEvent event) {
        handleLeave(event.getPlayerRef());
    }

    private void handleLeave(com.hypixel.hytale.server.core.universe.PlayerRef playerRef) {
        if (playerRef == null)
            return;

        // Check if player was in an arena
        GameArena arena = GameManager.get().findArenaForPlayer(playerRef);

        if (arena != null) {
            // Remove player from arena
            arena.removePlayer(playerRef);

            // Check win condition (if game was running) could happen here or next tick
            // Arena tick will handle "remaining players" check
        }
    }
}
