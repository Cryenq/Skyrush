package com.cryenq.skyrushcore.game;

import com.hypixel.hytale.math.vector.Vector3d;
import java.util.ArrayList;
import java.util.List;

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
    private final List<SpawnPoint> spawnPoints;

    public List<SpawnPoint> getSpawnPoints() {
        return spawnPoints;
    }

    public static class SpawnPoint {
        private final Vector3d position;
        private final float yaw;

        public SpawnPoint(Vector3d position, float yaw) {
            this.position = position;
            this.yaw = yaw;
        }

        public Vector3d getPosition() {
            return position;
        }

        public float getYaw() {
            return yaw;
        }
    }

    private ArenaConfig(Builder builder) {
        this.templateName = builder.templateName;
        this.minPlayers = builder.minPlayers;
        this.maxPlayers = builder.maxPlayers;
        this.waitLobbyPos = builder.waitLobbyPos;
        this.fightCenterPos = builder.fightCenterPos;
        this.spawnRadius = builder.spawnRadius;
        this.countdownSeconds = builder.countdownSeconds;
        this.spawnPoints = builder.spawnPoints;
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

    // ... existing getters ...

    /**
     * Default config for SkyrushMap1
     */
    public static ArenaConfig skyrushDefault() {
        List<SpawnPoint> spawns = new ArrayList<>();
        // 59.5 100 -463.5 richtung westen (90)
        spawns.add(new SpawnPoint(new Vector3d(59.5, 100, -463.5), 90f));
        // 41.5 100 -481.5 richtung eher norden, muss nach süden schauen (180)
        spawns.add(new SpawnPoint(new Vector3d(41.5, 100, -481.5), 180f));
        // 41.5 100 -445.5 richtung eher süden, muss nach norden schauen (0)
        spawns.add(new SpawnPoint(new Vector3d(41.5, 100, -445.5), 0f));
        // 23.5 100 -463.5 richtung osten (-90)
        spawns.add(new SpawnPoint(new Vector3d(23.5, 100, -463.5), -90f));

        return new Builder("SkyrushMap1")
                .minPlayers(2)
                .maxPlayers(4)
                .waitLobbyPos(new Vector3d(41.5, 21.0, 63.5))
                .fightCenterPos(new Vector3d(41.5, 101.0, -463.5))
                .spawnRadius(18.0)
                .countdownSeconds(10)
                .spawnPoints(spawns)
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
        private List<SpawnPoint> spawnPoints = new ArrayList<>();

        public Builder(String templateName) {
            this.templateName = templateName;
        }

        public Builder minPlayers(int minPlayers) {
            this.minPlayers = minPlayers;
            return this;
        }

        public Builder maxPlayers(int maxPlayers) {
            this.maxPlayers = maxPlayers;
            return this;
        }

        public Builder waitLobbyPos(Vector3d waitLobbyPos) {
            this.waitLobbyPos = waitLobbyPos;
            return this;
        }

        public Builder fightCenterPos(Vector3d fightCenterPos) {
            this.fightCenterPos = fightCenterPos;
            return this;
        }

        public Builder spawnRadius(double spawnRadius) {
            this.spawnRadius = spawnRadius;
            return this;
        }

        public Builder countdownSeconds(int countdownSeconds) {
            this.countdownSeconds = countdownSeconds;
            return this;
        }

        public Builder spawnPoints(List<SpawnPoint> spawns) {
            this.spawnPoints = spawns;
            return this;
        }

        public ArenaConfig build() {
            return new ArenaConfig(this);
        }
    }
}
