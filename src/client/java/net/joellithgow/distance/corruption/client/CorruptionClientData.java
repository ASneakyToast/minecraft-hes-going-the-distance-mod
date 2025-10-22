package net.joellithgow.distance.corruption.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/**
 * Stores client-side corruption data and calculates corruption levels.
 *
 * This class maintains the current corruption level for rendering effects
 * without requiring constant server communication.
 */
@Environment(EnvType.CLIENT)
public class CorruptionClientData {

    private static float currentCorruptionLevel = 0.0f;
    private static int currentCorruptionTier = 0;
    private static long lastUpdateTick = 0;

    // Distance thresholds (synced with server-side CorruptionManager)
    private static final double CORRUPTION_START = 3000.0;
    private static final double TIER_2_START = 5000.0;
    private static final double TIER_3_START = 8000.0;

    /**
     * Initializes the client-side corruption data system.
     */
    public static void initialize() {
        // Reset on client initialization
        currentCorruptionLevel = 0.0f;
        currentCorruptionTier = 0;
    }

    /**
     * Updates corruption data based on player's current position.
     * Should be called every frame or every few ticks.
     */
    public static void update() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            currentCorruptionLevel = 0.0f;
            currentCorruptionTier = 0;
            return;
        }

        // Calculate distance from spawn
        BlockPos playerPos = client.player.getBlockPos();
        BlockPos spawnPos = client.world.getSpawnPos();

        double distanceFromSpawn = Math.sqrt(
            Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
            Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
        );

        // Update corruption level
        currentCorruptionLevel = calculateCorruptionLevel(distanceFromSpawn);
        currentCorruptionTier = calculateCorruptionTier(distanceFromSpawn);
        lastUpdateTick = client.world.getTime();
    }

    /**
     * Gets the current corruption level (0.0 to 1.0).
     *
     * @return Corruption level
     */
    public static float getCorruptionLevel() {
        // Auto-update if data is stale (more than 20 ticks old)
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.world.getTime() - lastUpdateTick > 20) {
            update();
        }
        return currentCorruptionLevel;
    }

    /**
     * Gets the current corruption tier (0-3).
     *
     * @return Corruption tier
     */
    public static int getCorruptionTier() {
        return currentCorruptionTier;
    }

    /**
     * Calculates corruption level from distance (client-side version).
     *
     * @param distanceFromSpawn Distance from spawn
     * @return Corruption level 0.0-1.0
     */
    private static float calculateCorruptionLevel(double distanceFromSpawn) {
        if (distanceFromSpawn < CORRUPTION_START) {
            return 0.0f;
        } else if (distanceFromSpawn < TIER_2_START) {
            return (float) ((distanceFromSpawn - CORRUPTION_START) / (TIER_2_START - CORRUPTION_START) * 0.33);
        } else if (distanceFromSpawn < TIER_3_START) {
            return 0.33f + (float) ((distanceFromSpawn - TIER_2_START) / (TIER_3_START - TIER_2_START) * 0.33);
        } else {
            return Math.min(1.0f, 0.66f + (float) ((distanceFromSpawn - TIER_3_START) / 2000.0 * 0.34));
        }
    }

    /**
     * Calculates corruption tier from distance (client-side version).
     *
     * @param distanceFromSpawn Distance from spawn
     * @return Corruption tier 0-3
     */
    private static int calculateCorruptionTier(double distanceFromSpawn) {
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
     * Forces an immediate update of corruption data.
     */
    public static void forceUpdate() {
        update();
    }
}
