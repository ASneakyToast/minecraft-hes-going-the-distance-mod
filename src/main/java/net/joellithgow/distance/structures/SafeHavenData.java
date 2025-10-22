package net.joellithgow.distance.structures;

import net.minecraft.util.math.BlockPos;

/**
 * Data class representing a generated Safe Haven structure.
 * Used for tracking and persistence.
 */
public class SafeHavenData {
    private final BlockPos centerPos;
    private final double distanceFromSpawn;
    private final long generationTime;

    public SafeHavenData(BlockPos centerPos, double distanceFromSpawn, long generationTime) {
        this.centerPos = centerPos;
        this.distanceFromSpawn = distanceFromSpawn;
        this.generationTime = generationTime;
    }

    public BlockPos getCenterPos() {
        return centerPos;
    }

    public double getDistanceFromSpawn() {
        return distanceFromSpawn;
    }

    public long getGenerationTime() {
        return generationTime;
    }

    /**
     * Checks if a position is within the safe zone radius of this haven.
     *
     * @param pos Position to check
     * @param radius Safe zone radius
     * @return true if within safe zone
     */
    public boolean isInSafeZone(BlockPos pos, int radius) {
        double dx = pos.getX() - centerPos.getX();
        double dz = pos.getZ() - centerPos.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        return distance <= radius;
    }

    /**
     * Checks if a position is within the detection radius (for "sanctuary nearby" messages).
     *
     * @param pos Position to check
     * @param radius Detection radius
     * @return true if within detection range
     */
    public boolean isNearby(BlockPos pos, int radius) {
        double dx = pos.getX() - centerPos.getX();
        double dz = pos.getZ() - centerPos.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        return distance <= radius;
    }

    @Override
    public String toString() {
        return String.format("SafeHaven{pos=%s, distance=%.0f, time=%d}",
            centerPos, distanceFromSpawn, generationTime);
    }
}
