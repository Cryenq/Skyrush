package com.cryenq.skyrushcore.game;

import com.hypixel.hytale.math.vector.Vector3d;

/**
 * Configuration for a minigame arena.
 * Contains all settings for player limits, spawn positions, and timing.
 */
public class ArenaConfig {

    private final String templateName;
    private final int minPlayers;
    private final int maxPlayers;
    private final Vector3d waitLobbyPos;
    private final Vector3d fightCenterPos;
    private final double spawnRadius;
    private final int countdownSeconds;

    private ArenaConfig(Builder builder) {
        this.templateName = builder.templateName;
        this.minPlayers = builder.minPlayers;
        this.maxPlayers = builder.maxPlayers;
        this.waitLobbyPos = builder.waitLobbyPos;
        this.fightCenterPos = builder.fightCenterPos;
        this.spawnRadius = builder.spawnRadius;
        this.countdownSeconds = builder.countdownSeconds;
    }

    // Getters
    public String getTemplateName() {
        return templateName;
    }

    public int getMinPlayers() {
        return minPlayers;
    }

    public int getMaxPlayers() {
        return maxPlayers;
    }

    public Vector3d getWaitLobbyPos() {
        return waitLobbyPos;
    }

    public Vector3d getFightCenterPos() {
        return fightCenterPos;
    }

    public double getSpawnRadius() {
        return spawnRadius;
    }

    public int getCountdownSeconds() {
        return countdownSeconds;
    }

    /**
     * Default config for SkyrushMap1
     */
    public static ArenaConfig skyrushDefault() {
        return new Builder("SkyrushMap1")
                .minPlayers(2)
                .maxPlayers(4)
                .waitLobbyPos(new Vector3d(41.5, 20.0, 63.5))
                .fightCenterPos(new Vector3d(41.5, 100.0, -463.5)) // Correct: -463.5
                .spawnRadius(18.0)
                .countdownSeconds(10)
                .build();
    }

    public static class Builder {
        private final String templateName;
        private int minPlayers = 2;
        private int maxPlayers = 4;
        private Vector3d waitLobbyPos = new Vector3d(0, 100, 0);
        private Vector3d fightCenterPos = new Vector3d(0, 100, 0);
        private double spawnRadius = 10.0;
        private int countdownSeconds = 10;

        public Builder(String templateName) {
            this.templateName = templateName;
        }

        public Builder minPlayers(int min) {
            this.minPlayers = min;
            return this;
        }

        public Builder maxPlayers(int max) {
            this.maxPlayers = max;
            return this;
        }

        public Builder waitLobbyPos(Vector3d pos) {
            this.waitLobbyPos = pos;
            return this;
        }

        public Builder fightCenterPos(Vector3d pos) {
            this.fightCenterPos = pos;
            return this;
        }

        public Builder spawnRadius(double radius) {
            this.spawnRadius = radius;
            return this;
        }

        public Builder countdownSeconds(int seconds) {
            this.countdownSeconds = seconds;
            return this;
        }

        public ArenaConfig build() {
            return new ArenaConfig(this);
        }
    }
}
