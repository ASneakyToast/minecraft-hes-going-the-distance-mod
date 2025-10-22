package net.joellithgow.distance.merchants;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Handles Warding Totem zones and their effects.
 *
 * Responsibilities:
 * - Track active warding zones
 * - Apply spawn reduction in zones
 * - Spawn visual particle effects
 * - Handle zone expiration
 */
public class WardingTotemHandler {
    // Active warding zones (position -> expiration time)
    private final Map<BlockPos, Long> activeZones = new HashMap<>();
    private final Map<BlockPos, UUID> zoneOwners = new HashMap<>();

    // Configuration
    private static final int ZONE_RADIUS = 40;
    private static final int ZONE_DURATION_TICKS = 5 * 60 * 20; // 5 minutes
    private static final double SPAWN_REDUCTION = 0.80; // 80% reduction

    /**
     * Activates a warding totem at the given position.
     */
    public void activateWardingTotem(ServerWorld world, BlockPos pos, UUID playerUuid) {
        long expirationTime = world.getTime() + ZONE_DURATION_TICKS;

        activeZones.put(pos, expirationTime);
        zoneOwners.put(pos, playerUuid);

        // Spawn activation effects
        spawnActivationEffects(world, pos);

        GoingTheDistance.LOGGER.info("Warding Totem activated at {} by player {}",
            pos, playerUuid);
    }

    /**
     * Spawns visual effects when totem is activated.
     */
    private void spawnActivationEffects(ServerWorld world, BlockPos pos) {
        // Play sound
        world.playSound(
            null,
            pos,
            SoundEvents.BLOCK_BEACON_ACTIVATE,
            SoundCategory.BLOCKS,
            1.0f,
            1.2f
        );

        // Spawn explosion particles at center
        world.spawnParticles(
            ParticleTypes.EXPLOSION_EMITTER,
            pos.getX() + 0.5,
            pos.getY() + 1,
            pos.getZ() + 0.5,
            1,
            0, 0, 0, 0
        );

        // Spawn dome particles at perimeter
        for (int angle = 0; angle < 360; angle += 15) {
            double radians = Math.toRadians(angle);
            double x = pos.getX() + 0.5 + Math.cos(radians) * ZONE_RADIUS;
            double z = pos.getZ() + 0.5 + Math.sin(radians) * ZONE_RADIUS;

            for (int y = 0; y < 3; y++) {
                world.spawnParticles(
                    ParticleTypes.DRAGON_BREATH,
                    x,
                    pos.getY() + y,
                    z,
                    2,
                    0.2, 0.2, 0.2,
                    0.02
                );
            }
        }
    }

    /**
     * Ticks all active warding zones.
     * Called every tick from world tick handler.
     */
    public void tick(ServerWorld world) {
        long currentTime = world.getTime();

        // Remove expired zones
        Iterator<Map.Entry<BlockPos, Long>> iterator = activeZones.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Long> entry = iterator.next();
            BlockPos pos = entry.getKey();
            long expirationTime = entry.getValue();

            if (currentTime >= expirationTime) {
                // Zone expired
                iterator.remove();
                zoneOwners.remove(pos);

                // Spawn expiration effects
                spawnExpirationEffects(world, pos);

                GoingTheDistance.LOGGER.info("Warding Totem zone expired at {}", pos);
            } else {
                // Spawn visual particles every second (every 20 ticks)
                if (currentTime % 20 == 0) {
                    spawnZoneParticles(world, pos);
                }
            }
        }
    }

    /**
     * Spawns visual particles for active zone perimeter.
     */
    private void spawnZoneParticles(ServerWorld world, BlockPos pos) {
        // Spawn purple particles in a dome around the perimeter
        for (int angle = 0; angle < 360; angle += 30) {
            double radians = Math.toRadians(angle);
            double x = pos.getX() + 0.5 + Math.cos(radians) * ZONE_RADIUS;
            double z = pos.getZ() + 0.5 + Math.sin(radians) * ZONE_RADIUS;
            double y = world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, (int) x, (int) z);

            world.spawnParticles(
                ParticleTypes.WITCH,
                x,
                y + 1,
                z,
                2,
                0.2, 0.5, 0.2,
                0.02
            );
        }
    }

    /**
     * Spawns effects when zone expires.
     */
    private void spawnExpirationEffects(ServerWorld world, BlockPos pos) {
        // Play sound
        world.playSound(
            null,
            pos,
            SoundEvents.BLOCK_BEACON_DEACTIVATE,
            SoundCategory.BLOCKS,
            0.5f,
            0.8f
        );

        // Spawn smoke particles
        for (int i = 0; i < 10; i++) {
            double offsetX = (world.getRandom().nextDouble() - 0.5) * 2;
            double offsetZ = (world.getRandom().nextDouble() - 0.5) * 2;

            world.spawnParticles(
                ParticleTypes.SMOKE,
                pos.getX() + 0.5 + offsetX,
                pos.getY() + 1,
                pos.getZ() + 0.5 + offsetZ,
                1,
                0, 0.1, 0,
                0.02
            );
        }
    }

    /**
     * Checks if a position is within an active warding zone.
     */
    public boolean isInWardingZone(BlockPos pos) {
        for (BlockPos zonePos : activeZones.keySet()) {
            double distance = Math.sqrt(
                Math.pow(pos.getX() - zonePos.getX(), 2) +
                Math.pow(pos.getZ() - zonePos.getZ(), 2)
            );

            if (distance <= ZONE_RADIUS) {
                return true;
            }
        }

        return false;
    }

    /**
     * Gets the spawn reduction multiplier for a position.
     * Returns 1.0 if not in warding zone, 0.2 if in zone (80% reduction).
     */
    public double getSpawnMultiplier(BlockPos pos) {
        return isInWardingZone(pos) ? (1.0 - SPAWN_REDUCTION) : 1.0;
    }

    /**
     * Gets the number of active zones.
     */
    public int getActiveZoneCount() {
        return activeZones.size();
    }

    /**
     * Clears all active zones (for cleanup).
     */
    public void clear() {
        activeZones.clear();
        zoneOwners.clear();
    }
}
