package com.cryenq.skyrushcore.config;

/**
 * Data class holding lobby spawn point configuration.
 * Immutable for thread-safe reads.
 * <p>
 * Note: Uses primitive coordinates instead of Vector3d for serialization
 * compatibility.
 * 
 * @author Cryenq
 */
public class LobbySpawnData {

    private final String worldName;
    private final double x;
    private final double y;
    private final double z;

    public LobbySpawnData(String worldName, double x, double y, double z) {
        this.worldName = worldName;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public String getWorldName() {
        return worldName;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    @Override
    public String toString() {
        return String.format("LobbySpawnData{world=%s, pos=(%.2f, %.2f, %.2f)}",
                worldName, x, y, z);
    }
}
