package net.joellithgow.distance.corruption;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

/**
 * Manages environmental corruption levels based on distance from spawn.
 *
 * Corruption creates a progressively ominous atmosphere as players venture farther,
 * communicating danger through visual and audio effects without words.
 *
 * Corruption Tiers:
 * - Tier 1 (3000-4999 blocks): Early corruption - subtle gray tint, occasional ash
 * - Tier 2 (5000-7999 blocks): Moderate corruption - darker sky, smoke particles, eerie sounds
 * - Tier 3 (8000+ blocks): Extreme corruption - red-gray oppressive sky, thick particles, constant ominous sounds
 */
public class CorruptionManager {

    // Distance thresholds for corruption tiers
    public static final double CORRUPTION_START = 3000.0;
    public static final double TIER_2_START = 5000.0;
    public static final double TIER_3_START = 8000.0;

    /**
     * Calculates the corruption level based on distance from spawn.
     *
     * @param distanceFromSpawn Distance in blocks from world spawn
     * @return Corruption level from 0.0 (no corruption) to 1.0 (maximum corruption)
     */
    public static float getCorruptionLevel(double distanceFromSpawn) {
        if (distanceFromSpawn < CORRUPTION_START) {
            return 0.0f; // No corruption
        } else if (distanceFromSpawn < TIER_2_START) {
            // Tier 1: 0.0 → 0.33 (gradual introduction)
            return (float) ((distanceFromSpawn - CORRUPTION_START) / (TIER_2_START - CORRUPTION_START) * 0.33);
        } else if (distanceFromSpawn < TIER_3_START) {
            // Tier 2: 0.33 → 0.66 (moderate corruption)
            return 0.33f + (float) ((distanceFromSpawn - TIER_2_START) / (TIER_3_START - TIER_2_START) * 0.33);
        } else {
            // Tier 3: 0.66 → 1.0 (extreme corruption, caps at 1.0)
            return Math.min(1.0f, 0.66f + (float) ((distanceFromSpawn - TIER_3_START) / 2000.0 * 0.34));
        }
    }

    /**
     * Gets the corruption tier (0-3) for a given distance.
     *
     * @param distanceFromSpawn Distance in blocks from world spawn
     * @return Corruption tier: 0 (none), 1 (early), 2 (moderate), 3 (extreme)
     */
    public static int getCorruptionTier(double distanceFromSpawn) {
        if (distanceFromSpawn < CORRUPTION_START) {
            return 0;
        } else if (distanceFromSpawn < TIER_2_START) {
            return 1;
        } else if (distanceFromSpawn < TIER_3_START) {
            return 2;
        } else {
            return 3;
        }
    }

    /**
     * Calculates distance from spawn for a player.
     *
     * @param player The player
     * @return Distance from spawn in blocks (XZ plane only)
     */
    public static double getDistanceFromSpawn(ServerPlayerEntity player) {
        BlockPos playerPos = player.getBlockPos();
        BlockPos spawnPos = player.getServerWorld().getSpawnPos();

        return Math.sqrt(
            Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
            Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
        );
    }

    /**
     * Checks if corruption effects should be active for a player.
     *
     * @param player The player to check
     * @return true if player is in corrupted area
     */
    public static boolean isPlayerInCorruptedArea(ServerPlayerEntity player) {
        return getDistanceFromSpawn(player) >= CORRUPTION_START;
    }

    /**
     * Gets a descriptive name for the corruption tier.
     *
     * @param tier Corruption tier (0-3)
     * @return Human-readable tier name
     */
    public static String getCorruptionTierName(int tier) {
        return switch (tier) {
            case 0 -> "None";
            case 1 -> "Early Corruption";
            case 2 -> "Moderate Corruption";
            case 3 -> "Extreme Corruption";
            default -> "Unknown";
        };
    }
}
