package net.joellithgow.distance.corruption;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.joellithgow.distance.GoingTheDistance;

/**
 * Handles server-side corruption particle and sound effects.
 *
 * Spawns ambient particles and plays ominous sounds based on corruption level.
 * All effects are reversible and fade when returning toward spawn.
 */
public class CorruptionEffects {

    private static final int PARTICLE_RADIUS = 30; // Radius around player to spawn particles
    private static final int MAX_PARTICLES_PER_TICK = 5; // Performance cap

    /**
     * Spawns corruption particles around a player based on their corruption level.
     * Called every tick from the main tick handler.
     *
     * @param world The server world
     * @param player The player
     * @param distanceFromSpawn Distance from spawn
     */
    public static void spawnCorruptionParticles(ServerWorld world, ServerPlayerEntity player, double distanceFromSpawn) {
        int tier = CorruptionManager.getCorruptionTier(distanceFromSpawn);
        if (tier == 0) {
            return; // No corruption effects
        }

        BlockPos playerPos = player.getBlockPos();

        // Determine particle spawn chance based on tier
        float spawnChance = switch (tier) {
            case 1 -> 0.05f;  // 5% chance - occasional particles
            case 2 -> 0.15f;  // 15% chance - moderate particles
            case 3 -> 0.30f;  // 30% chance - heavy particles
            default -> 0.0f;
        };

        if (world.random.nextFloat() > spawnChance) {
            return;
        }

        // Determine how many particles to spawn
        int particleCount = switch (tier) {
            case 1 -> 1;      // Single particles
            case 2 -> 2;      // Small clusters
            case 3 -> Math.min(MAX_PARTICLES_PER_TICK, 3); // Larger clusters, capped for performance
            default -> 0;
        };

        for (int i = 0; i < particleCount; i++) {
            // Random position within radius
            double offsetX = (world.random.nextDouble() - 0.5) * PARTICLE_RADIUS * 2;
            double offsetY = world.random.nextDouble() * 5;
            double offsetZ = (world.random.nextDouble() - 0.5) * PARTICLE_RADIUS * 2;

            double x = playerPos.getX() + offsetX;
            double y = playerPos.getY() + offsetY;
            double z = playerPos.getZ() + offsetZ;

            // Select particle type based on tier
            ParticleEffect particle = selectParticleForTier(tier, world);

            // Spawn particle with slight velocity for natural movement
            world.spawnParticles(
                particle,
                x, y, z,
                1, // count
                0.05, 0.05, 0.05, // spread
                0.01 // speed
            );
        }
    }

    /**
     * Selects an appropriate particle type for the corruption tier.
     *
     * @param tier Corruption tier (1-3)
     * @param world World for randomization
     * @return Particle effect to spawn
     */
    private static ParticleEffect selectParticleForTier(int tier, ServerWorld world) {
        return switch (tier) {
            case 1 -> {
                // Tier 1: Mostly ash, occasional smoke
                yield world.random.nextFloat() < 0.8 ? ParticleTypes.ASH : ParticleTypes.SMOKE;
            }
            case 2 -> {
                // Tier 2: Mix of ash, smoke, and soul fire
                float rand = world.random.nextFloat();
                if (rand < 0.5) yield ParticleTypes.ASH;
                else if (rand < 0.8) yield ParticleTypes.LARGE_SMOKE;
                else yield ParticleTypes.SOUL_FIRE_FLAME;
            }
            case 3 -> {
                // Tier 3: Dense mix of all ominous particles
                float rand = world.random.nextFloat();
                if (rand < 0.3) yield ParticleTypes.ASH;
                else if (rand < 0.5) yield ParticleTypes.LARGE_SMOKE;
                else if (rand < 0.7) yield ParticleTypes.SOUL_FIRE_FLAME;
                else yield ParticleTypes.SQUID_INK; // Red fog effect
            }
            default -> ParticleTypes.ASH;
        };
    }

    /**
     * Plays ambient corruption sounds for a player based on their corruption level.
     * Called periodically (every few seconds) from the main tick handler.
     *
     * @param player The player
     * @param distanceFromSpawn Distance from spawn
     */
    public static void playCorruptionAmbience(ServerPlayerEntity player, double distanceFromSpawn) {
        int tier = CorruptionManager.getCorruptionTier(distanceFromSpawn);
        if (tier == 0) {
            return; // No corruption sounds
        }

        // Determine sound chance based on tier
        float soundChance = switch (tier) {
            case 1 -> 0.05f;  // 5% - occasional sounds
            case 2 -> 0.08f;  // 8% - more frequent
            case 3 -> 0.12f;  // 12% - constant ambience
            default -> 0.0f;
        };

        if (player.getWorld().random.nextFloat() > soundChance) {
            return;
        }

        // Select sound based on tier
        float volume = 0.3f + (tier * 0.1f); // Volume increases with tier
        float pitch = 0.6f + (player.getWorld().random.nextFloat() * 0.4f); // Varied pitch

        switch (tier) {
            case 1 -> {
                // Tier 1: Subtle cave ambience
                player.playSoundToPlayer(
                    SoundEvents.AMBIENT_CAVE.value(),
                    SoundCategory.AMBIENT,
                    volume,
                    pitch
                );
            }
            case 2 -> {
                // Tier 2: Mix of nether ambience and wither sounds
                if (player.getWorld().random.nextBoolean()) {
                    player.playSoundToPlayer(
                        SoundEvents.ENTITY_WITHER_AMBIENT,
                        SoundCategory.HOSTILE,
                        volume,
                        pitch
                    );
                } else {
                    player.playSoundToPlayer(
                        SoundEvents.AMBIENT_NETHER_WASTES_MOOD.value(),
                        SoundCategory.AMBIENT,
                        volume,
                        pitch
                    );
                }
            }
            case 3 -> {
                // Tier 3: Terrifying mix of all ominous sounds
                float rand = player.getWorld().random.nextFloat();
                if (rand < 0.3f) {
                    player.playSoundToPlayer(
                        SoundEvents.ENTITY_WITHER_AMBIENT,
                        SoundCategory.HOSTILE,
                        volume,
                        0.5f
                    );
                } else if (rand < 0.6f) {
                    player.playSoundToPlayer(
                        SoundEvents.ENTITY_ENDER_DRAGON_GROWL,
                        SoundCategory.HOSTILE,
                        volume,
                        0.7f
                    );
                } else if (rand < 0.85f) {
                    player.playSoundToPlayer(
                        SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value(),
                        SoundCategory.AMBIENT,
                        volume,
                        pitch
                    );
                } else {
                    player.playSoundToPlayer(
                        SoundEvents.BLOCK_PORTAL_AMBIENT,
                        SoundCategory.AMBIENT,
                        volume * 0.8f,
                        0.8f
                    );
                }
            }
        }

        GoingTheDistance.LOGGER.debug("Playing corruption ambience for player at tier {}", tier);
    }
}
