package net.joellithgow.distance.outposts;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

import java.util.*;

/**
 * Handles siege wave spawning and progression for outposts.
 *
 * Sieges occur every 5 minutes with increasing difficulty based on:
 * - Distance from spawn
 * - Number of outposts owned
 * - Age of outpost
 */
public class OutpostSiegeHandler {
    private static final int SIEGE_INTERVAL_MS = 5 * 60 * 1000; // 5 minutes
    private static final int WARNING_TIME_MS = 30 * 1000; // 30 seconds
    private static final int WAVE_INTERVAL_SECONDS = 30; // 30 seconds between waves
    private static final int SIEGE_SPAWN_RADIUS_MIN = 70; // Minimum spawn distance from waystone
    private static final int SIEGE_SPAWN_RADIUS_MAX = 80; // Maximum spawn distance from waystone

    /**
     * Processes siege logic for an outpost.
     * Called every tick from OutpostManager.
     */
    public static void processSiege(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        long currentTime = System.currentTimeMillis();
        long timeSinceLastSiege = outpost.getTimeSinceLastSiege();

        switch (outpost.getSiegeState()) {
            case IDLE -> {
                // Check if it's time to start a siege warning
                if (timeSinceLastSiege >= SIEGE_INTERVAL_MS) {
                    startSiegeWarning(world, outpost, manager);
                }
            }
            case WARNING -> {
                // Check if warning period is over
                if (timeSinceLastSiege >= SIEGE_INTERVAL_MS + WARNING_TIME_MS) {
                    startSiege(world, outpost, manager);
                }
            }
            case ACTIVE -> {
                // Spawn waves and check for victory/defeat
                processSiegeWaves(world, outpost, manager);
            }
            case VICTORY -> {
                // Brief celebration, then move to cooldown
                if (timeSinceLastSiege >= SIEGE_INTERVAL_MS + WARNING_TIME_MS + 5000) {
                    outpost.setSiegeState(OutpostData.SiegeState.COOLDOWN);
                }
            }
            case COOLDOWN -> {
                // Short cooldown, then back to idle
                if (timeSinceLastSiege >= SIEGE_INTERVAL_MS + WARNING_TIME_MS + 10000) {
                    outpost.setSiegeState(OutpostData.SiegeState.IDLE);
                    outpost.setLastSiegeTime(currentTime);
                    outpost.setSiegeWaveNumber(0);
                    outpost.getSiegeMobsSpawned().clear();
                    outpost.setSiegeWarningSent(false);
                }
            }
            case DEFEAT -> {
                // Outpost destroyed, handled elsewhere
            }
        }
    }

    private static void startSiegeWarning(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        outpost.setSiegeState(OutpostData.SiegeState.WARNING);

        // Notify owner
        manager.notifyPlayer(outpost.getOwnerUuid(), world,
            Text.literal("§c⚠ OUTPOST UNDER SIEGE IN 30s!"));

        // Play warning sound
        BlockPos pos = outpost.getPosition();
        world.playSound(null, pos.getX(), pos.getY(), pos.getZ(), SoundEvents.EVENT_RAID_HORN,
            SoundCategory.HOSTILE, 1.0f, 0.8f);

        // Spawn red warning particles at perimeter
        for (int angle = 0; angle < 360; angle += 10) {
            double rad = Math.toRadians(angle);
            double x = pos.getX() + 0.5 + Math.cos(rad) * 60;
            double z = pos.getZ() + 0.5 + Math.sin(rad) * 60;
            double y = world.getTopY(Heightmap.Type.WORLD_SURFACE, (int) x, (int) z);
            world.spawnParticles(ParticleTypes.FLAME, x, y + 1, z, 1, 0, 0, 0, 0);
        }

        GoingTheDistance.LOGGER.debug("Siege warning started for outpost at {}", outpost.getPosition());
    }

    private static void startSiege(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        outpost.setSiegeState(OutpostData.SiegeState.ACTIVE);
        outpost.setSiegeWaveNumber(1);

        // Notify owner
        manager.notifyPlayer(outpost.getOwnerUuid(), world,
            Text.literal("§4⚔ SIEGE BEGINS!"));

        // Play siege start sound
        BlockPos pos = outpost.getPosition();
        world.playSound(null, pos.getX(), pos.getY(), pos.getZ(), SoundEvents.EVENT_RAID_HORN,
            SoundCategory.HOSTILE, 1.0f, 0.5f);

        // Spawn first wave immediately
        spawnSiegeWave(world, outpost, manager, 1);

        GoingTheDistance.LOGGER.info("Siege started for outpost at {}", outpost.getPosition());
    }

    private static void processSiegeWaves(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        long timeSinceLastSiege = outpost.getTimeSinceLastSiege();
        long siegeStartTime = SIEGE_INTERVAL_MS + WARNING_TIME_MS;
        long timeInSiege = timeSinceLastSiege - siegeStartTime;

        // Calculate which wave should be active
        int expectedWave = (int) (timeInSiege / (WAVE_INTERVAL_SECONDS * 1000)) + 1;

        // Check if we need to spawn next wave
        if (expectedWave > outpost.getSiegeWaveNumber() && expectedWave <= 4) {
            spawnSiegeWave(world, outpost, manager, expectedWave);
            outpost.setSiegeWaveNumber(expectedWave);
        }

        // Check for victory (all waves spawned and all mobs dead)
        if (outpost.getSiegeWaveNumber() >= 4) {
            // Check if all siege mobs are dead
            boolean allMobsDead = true;
            for (UUID mobUuid : outpost.getSiegeMobsSpawned()) {
                Entity entity = world.getEntity(mobUuid);
                if (entity != null && entity.isAlive()) {
                    allMobsDead = false;
                    break;
                }
            }

            if (allMobsDead) {
                siegeVictory(world, outpost, manager);
            }
        }
    }

    private static void spawnSiegeWave(ServerWorld world, OutpostData outpost, OutpostManager manager, int waveNumber) {
        BlockPos center = outpost.getPosition();
        BlockPos spawnPos = world.getSpawnPos();

        // Calculate distance from spawn for difficulty scaling
        double distanceFromSpawn = Math.sqrt(
            Math.pow(center.getX() - spawnPos.getX(), 2) +
            Math.pow(center.getZ() - spawnPos.getZ(), 2)
        );

        // Calculate siege difficulty
        int totalOutposts = manager.getOutpostCount(outpost.getOwnerUuid());
        long outpostAgeHours = outpost.getAge() / (1000 * 60 * 60);
        double difficultyMultiplier = 1.0 + (totalOutposts * 0.2) + (outpostAgeHours * 0.1);

        // Determine wave composition
        List<EntityType<?>> mobTypes = new ArrayList<>();
        int mobCount;

        switch (waveNumber) {
            case 1 -> {
                // Wave 1: Zombies from north
                mobCount = (int) (6 * difficultyMultiplier);
                for (int i = 0; i < mobCount; i++) {
                    mobTypes.add(EntityType.ZOMBIE);
                }
            }
            case 2 -> {
                // Wave 2: Skeletons from east
                mobCount = (int) (4 * difficultyMultiplier);
                for (int i = 0; i < mobCount; i++) {
                    mobTypes.add(EntityType.SKELETON);
                }
            }
            case 3 -> {
                // Wave 3: Creepers + Spiders from south/west
                mobCount = (int) (5 * difficultyMultiplier);
                for (int i = 0; i < mobCount / 2; i++) {
                    mobTypes.add(EntityType.CREEPER);
                }
                for (int i = mobCount / 2; i < mobCount; i++) {
                    mobTypes.add(EntityType.SPIDER);
                }
            }
            case 4 -> {
                // Boss Wave: Mixed composition with elite mobs
                mobCount = (int) (5 * difficultyMultiplier);
                mobTypes.add(EntityType.ZOMBIE); // Champion mob
                for (int i = 1; i < mobCount; i++) {
                    EntityType<?> type = world.random.nextBoolean() ? EntityType.SKELETON : EntityType.ZOMBIE;
                    mobTypes.add(type);
                }
            }
            default -> {
                return;
            }
        }

        // Spawn mobs around perimeter
        for (EntityType<?> mobType : mobTypes) {
            // Random position on perimeter
            double angle = world.random.nextDouble() * 2 * Math.PI;
            int radius = SIEGE_SPAWN_RADIUS_MIN +
                world.random.nextInt(SIEGE_SPAWN_RADIUS_MAX - SIEGE_SPAWN_RADIUS_MIN);

            int x = center.getX() + (int) (Math.cos(angle) * radius);
            int z = center.getZ() + (int) (Math.sin(angle) * radius);
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnAtPos = new BlockPos(x, y, z);
            Entity entity = mobType.spawn(world, spawnAtPos, SpawnReason.EVENT);

            if (entity instanceof MobEntity mob) {
                // Scale mob stats based on distance
                double healthMultiplier = GoingTheDistance.getHealthMultiplier(distanceFromSpawn);
                double damageMultiplier = GoingTheDistance.getDamageMultiplier(distanceFromSpawn);

                if (mob.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
                    double baseHealth = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
                    double scaledHealth = baseHealth * healthMultiplier;
                    mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(scaledHealth);
                    mob.setHealth((float) scaledHealth);
                }

                if (mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
                    double baseDamage = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();
                    mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(baseDamage * damageMultiplier);
                }

                // Make mob persistent and track it
                mob.setPersistent();
                outpost.addSiegeMob(mob.getUuid());

                // Set mob target towards waystone
                mob.setTarget(null); // Let AI find player naturally
            }
        }

        // Notify owner
        manager.notifyPlayer(outpost.getOwnerUuid(), world,
            Text.literal(String.format("§c⚔ WAVE %d APPROACHING!", waveNumber)));

        // Play wave sound
        world.playSound(null, center.getX(), center.getY(), center.getZ(), SoundEvents.EVENT_RAID_HORN,
            SoundCategory.HOSTILE, 1.0f, 1.0f + (waveNumber * 0.1f));

        GoingTheDistance.LOGGER.debug("Spawned siege wave {} for outpost at {} ({} mobs)",
            waveNumber, center, mobTypes.size());
    }

    private static void siegeVictory(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        outpost.setSiegeState(OutpostData.SiegeState.VICTORY);

        // Notify owner
        manager.notifyPlayer(outpost.getOwnerUuid(), world,
            Text.literal("§a⚡ SIEGE DEFEATED! Victory!"));

        // Play victory sound
        BlockPos pos = outpost.getPosition();
        world.playSound(null, pos.getX(), pos.getY(), pos.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
            SoundCategory.PLAYERS, 1.0f, 1.0f);

        // Spawn victory particles
        for (int angle = 0; angle < 360; angle += 10) {
            double rad = Math.toRadians(angle);
            double x = pos.getX() + 0.5 + Math.cos(rad) * 60;
            double z = pos.getZ() + 0.5 + Math.sin(rad) * 60;
            double y = world.getTopY(Heightmap.Type.WORLD_SURFACE, (int) x, (int) z);
            world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y + 1, z, 1, 0, 0, 0, 0);
        }

        GoingTheDistance.LOGGER.info("Siege victory for outpost at {}", outpost.getPosition());
    }

    public static void siegeDefeat(ServerWorld world, OutpostData outpost, OutpostManager manager) {
        outpost.setSiegeState(OutpostData.SiegeState.DEFEAT);
        outpost.setActive(false);

        // Notify owner
        manager.notifyPlayer(outpost.getOwnerUuid(), world,
            Text.literal("§4⚠ OUTPOST LOST!"));

        // Play defeat sound
        BlockPos pos = outpost.getPosition();
        world.playSound(null, pos.getX(), pos.getY(), pos.getZ(), SoundEvents.ENTITY_WITHER_DEATH,
            SoundCategory.HOSTILE, 1.0f, 0.5f);

        // Spawn explosion particles
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
            pos.getX() + 0.5,
            pos.getY() + 1,
            pos.getZ() + 0.5,
            10, 0.5, 0.5, 0.5, 0.1);

        GoingTheDistance.LOGGER.info("Siege defeat for outpost at {}", pos);
    }
}
