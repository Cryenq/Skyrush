package com.cryenq.skyrushcore.game;

/**
 * Represents the state of a minigame arena.
 */
public enum GameState {
    /**
     * Waiting for players to join. Auto-starts when minPlayers reached.
     */
    WAITING,

    /**
     * Countdown phase. Teleporting players to spawn positions.
     */
    STARTING,

    /**
     * Active gameplay. PvP enabled, checking win conditions.
     */
    INGAME,

    /**
     * Game ended. Sending players back to hub, cleaning up instance.
     */
    ENDING
}
