package com.cryenq.skyrushcore.listener;

import com.cryenq.skyrushcore.game.GameArena;
import com.cryenq.skyrushcore.game.GameManager;
import com.cryenq.skyrushcore.game.GameState;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.protocol.MouseButtonState;
import com.hypixel.hytale.server.core.event.events.player.PlayerMouseButtonEvent;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

/**
 * Listener to protect the lobby from player interactions (block
 * breaking/placing).
 */
public class BlockProtectionListener {

    public void onPlayerClick(PlayerMouseButtonEvent event) {
        if (event.getMouseButton().state != MouseButtonState.Pressed) {
            return;
        }

        Ref<EntityStore> playerEntityRef = event.getPlayerRef();

        // Check if player is in an arena using entity ref
        GameArena arena = GameManager.get().findArenaForEntity(playerEntityRef);

        if (arena != null) {
            // Allow building only in Creative mode or if Game is INGAME (for gameplay)
            // But strict wait lobby protection
            if (arena.getState() == GameState.WAITING || arena.getState() == GameState.STARTING
                    || arena.getState() == GameState.ENDING) {
                // Cancel interaction (block break/place)
                event.setCancelled(true);
            }
        }
    }
}
