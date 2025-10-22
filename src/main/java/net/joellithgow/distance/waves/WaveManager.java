package net.joellithgow.distance.waves;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.config.DistanceConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Central coordinator for the wave assault system.
 * Manages wave timing, progression, and coordinated mob spawning.
 */
public class WaveManager {
    private final Map<UUID, WaveData> playerWaveData;
    private final Path dataDirectory;
    private long currentTick;

    // Wave timing constants (configurable via DistanceConfig)
    private static final long WAVE_INTERVAL_TICKS = 2400; // 2 minutes (120 seconds * 20 ticks)
    private static final long EARLY_WARNING_TICKS = 1200; // 1 minute before wave
    private static final long FINAL_WARNING_TICKS = 200; // 10 seconds before wave
    private static final long BREATHING_ROOM_TICKS = 600; // 30 seconds after wave
    private static final double MIN_DISTANCE_FOR_WAVES = 3000.0; // Start waves at 3000+ blocks

    public WaveManager(Path dataDirectory) {
        this.playerWaveData = new HashMap<>();
        this.dataDirectory = dataDirectory;
        this.currentTick = 0;
    }

    /**
     * Get or load player wave data.
     */
    public WaveData getPlayerData(UUID playerUuid) {
        if (!playerWaveData.containsKey(playerUuid)) {
            WaveData data = WaveData.load(playerUuid, dataDirectory);
            playerWaveData.put(playerUuid, data);
        }
        return playerWaveData.get(playerUuid);
    }

    /**
     * Main tick handler - checks wave timers and triggers waves.
     * Should be called every tick for each player.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn) {
        currentTick++;

        // Only process waves at 3000+ blocks from spawn
        if (distanceFromSpawn < MIN_DISTANCE_FOR_WAVES) {
            // Reset wave data if player returns to safe zone
            WaveData data = getPlayerData(player.getUuid());
            if (data.getCurrentWaveNumber() > 0) {
                data.reset();
                player.sendMessage(
                    Text.literal("You return to safer ground... for now.").formatted(Formatting.GREEN),
                    true
                );
            }
            return;
        }

        WaveData data = getPlayerData(player.getUuid());

        // Handle breathing room period
        if (data.isInBreathingRoom()) {
            long timeSinceBreathing = currentTick - data.getBreathingRoomStartTime();
            if (timeSinceBreathing >= BREATHING_ROOM_TICKS) {
                data.setInBreathingRoom(false);
                data.setLastWaveTime(currentTick); // Reset wave timer
            } else {
                // Still in breathing room - reduced spawning handled elsewhere
                return;
            }
        }

        // Initialize wave timer if this is the first time at this distance
        if (data.getLastWaveTime() == 0) {
            data.setLastWaveTime(currentTick);
            data.setLastWarningTime(currentTick);
            player.sendMessage(
                Text.literal("The horde is stirring in the distance...").formatted(Formatting.GRAY),
                true
            );
            return;
        }

        long timeSinceLastWave = currentTick - data.getLastWaveTime();

        // Early warning (1 minute before)
        if (timeSinceLastWave >= (WAVE_INTERVAL_TICKS - EARLY_WARNING_TICKS) &&
            currentTick - data.getLastWarningTime() >= EARLY_WARNING_TICKS) {

            sendEarlyWarning(player, world);
            data.setLastWarningTime(currentTick);
        }

        // Final warning with countdown (10 seconds before)
        if (timeSinceLastWave >= (WAVE_INTERVAL_TICKS - FINAL_WARNING_TICKS) &&
            timeSinceLastWave < WAVE_INTERVAL_TICKS) {

            long secondsRemaining = (WAVE_INTERVAL_TICKS - timeSinceLastWave) / 20;
            if (timeSinceLastWave % 20 == 0 && secondsRemaining <= 10) { // Update every second
                sendFinalWarning(player, world, secondsRemaining);
            }
        }

        // Trigger wave
        if (timeSinceLastWave >= WAVE_INTERVAL_TICKS) {
            triggerWave(player, world, data, distanceFromSpawn);
        }
    }

    /**
     * Send early warning about upcoming wave.
     */
    private void sendEarlyWarning(ServerPlayerEntity player, ServerWorld world) {
        BlockPos playerPos = player.getBlockPos();

        player.sendMessage(
            Text.literal("The horde gathers...").formatted(Formatting.GRAY),
            true
        );

        world.playSound(null, playerPos, SoundEvents.AMBIENT_CAVE.value(),
            SoundCategory.AMBIENT, 0.8f, 0.7f);

        // Subtle smoke particles
        spawnParticles(world, playerPos, ParticleTypes.SMOKE, 10);
    }

    /**
     * Send final warning with countdown and escalating effects.
     */
    private void sendFinalWarning(ServerPlayerEntity player, ServerWorld world, long secondsRemaining) {
        BlockPos playerPos = player.getBlockPos();

        // Escalating countdown message
        String countdownText = "INCOMING WAVE! " + secondsRemaining + "s";
        player.sendMessage(
            Text.literal(countdownText).formatted(Formatting.RED, Formatting.BOLD),
            true
        );

        // Escalating sound (gets deeper and louder)
        float pitch = 0.5f + (10 - secondsRemaining) * 0.05f;
        float volume = 0.5f + (10 - secondsRemaining) * 0.05f;

        if (secondsRemaining > 5) {
            world.playSound(null, playerPos, SoundEvents.AMBIENT_CAVE.value(),
                SoundCategory.AMBIENT, volume, pitch);
        } else {
            world.playSound(null, playerPos, SoundEvents.ENTITY_WITHER_AMBIENT,
                SoundCategory.HOSTILE, volume, pitch);
        }

        // Escalating particles
        if (secondsRemaining > 5) {
            spawnParticles(world, playerPos, ParticleTypes.SMOKE, 20);
        } else {
            spawnParticles(world, playerPos, ParticleTypes.SOUL_FIRE_FLAME, 30);
        }
    }

    /**
     * Trigger a coordinated mob assault wave.
     */
    private void triggerWave(ServerPlayerEntity player, ServerWorld world, WaveData data, double distanceFromSpawn) {
        BlockPos playerPos = player.getBlockPos();
        data.incrementWaveNumber();
        int waveNumber = data.getCurrentWaveNumber();

        // Determine if this is a boss wave (every 10th wave)
        boolean isBossWave = (waveNumber % 10 == 0);

        // Calculate wave size based on distance and wave number
        DistanceConfig config = GoingTheDistance.getConfig();
        int tier = GoingTheDistance.getDifficultyTier(distanceFromSpawn);
        int baseWaveSize = 5 + (tier * 2); // 5 at 3000 blocks, scales with distance
        int waveSize = Math.min(baseWaveSize + (waveNumber / 2), 15); // Cap at 15 mobs

        // Boss wave announcement
        if (isBossWave) {
            player.sendMessage(
                Text.literal("BOSS WAVE " + waveNumber + "!").formatted(Formatting.DARK_RED, Formatting.BOLD),
                false
            );
            world.playSound(null, playerPos, SoundEvents.ENTITY_WITHER_SPAWN,
                SoundCategory.HOSTILE, 2.0f, 0.5f);

            // Spawn boss with support mobs
            spawnBossWave(player, world, data, playerPos, distanceFromSpawn, waveSize);
        } else {
            // Normal wave announcement
            player.sendMessage(
                Text.literal("WAVE " + waveNumber + " ASSAULT!").formatted(Formatting.RED, Formatting.BOLD),
                false
            );
            world.playSound(null, playerPos, SoundEvents.ENTITY_ENDER_DRAGON_GROWL,
                SoundCategory.HOSTILE, 1.5f, 0.6f);

            // Spawn normal wave
            spawnWave(player, world, data, playerPos, distanceFromSpawn, waveSize);
        }

        // Massive particle burst
        spawnParticles(world, playerPos, ParticleTypes.SOUL_FIRE_FLAME, 100);
        spawnParticles(world, playerPos, ParticleTypes.LARGE_SMOKE, 50);

        // Update wave tracking
        data.setLastWaveTime(currentTick);
        data.setMobsRemaining(waveSize + (isBossWave ? 1 : 0)); // +1 for boss
        data.clearWaveEntities();

        GoingTheDistance.LOGGER.info("Triggered wave {} for player {} at distance {} (size: {})",
            waveNumber, player.getName().getString(), (int) distanceFromSpawn, waveSize);
    }

    /**
     * Spawn a normal coordinated mob wave.
     */
    private void spawnWave(ServerPlayerEntity player, ServerWorld world, WaveData data,
                          BlockPos playerPos, double distanceFromSpawn, int waveSize) {
        Random random = world.getRandom();

        for (int i = 0; i < waveSize; i++) {
            // Spawn in a circle around the player (25-45 blocks away)
            double angle = (2 * Math.PI * i) / waveSize; // Evenly distributed
            int distance = 25 + random.nextInt(20);

            int x = playerPos.getX() + (int) (Math.cos(angle) * distance);
            int z = playerPos.getZ() + (int) (Math.sin(angle) * distance);
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            // Select mob type based on distance
            EntityType<?> mobType = getMobTypeForDistance(distanceFromSpawn, random);
            Entity entity = mobType.spawn(world, spawnPos, SpawnReason.EVENT);

            if (entity instanceof MobEntity mob) {
                // Track this entity as part of the wave
                data.addWaveEntity(mob.getUuid());

                // Add glowing effect so players can see the wave
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 400, 0, false, false));

                // Set custom name to identify wave mobs
                mob.setCustomName(Text.literal("§6Wave Mob"));
                mob.setCustomNameVisible(false); // Don't show name unless targeted
            }
        }
    }

    /**
     * Spawn a boss wave with a mini-boss and support mobs.
     */
    private void spawnBossWave(ServerPlayerEntity player, ServerWorld world, WaveData data,
                              BlockPos playerPos, double distanceFromSpawn, int supportMobCount) {
        Random random = world.getRandom();

        // Spawn the mini-boss directly in front of player (30 blocks away)
        int bossX = playerPos.getX() + random.nextInt(10) - 5;
        int bossZ = playerPos.getZ() + 30;
        int bossY = world.getTopY(Heightmap.Type.WORLD_SURFACE, bossX, bossZ);
        BlockPos bossSpawnPos = new BlockPos(bossX, bossY, bossZ);

        // Select boss type
        EntityType<?> bossType = random.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
        Entity bossEntity = bossType.spawn(world, bossSpawnPos, SpawnReason.EVENT);

        if (bossEntity instanceof MobEntity boss) {
            // Track boss as wave entity
            data.addWaveEntity(boss.getUuid());

            // Set custom name
            String[] bossNames = {"Wave Champion", "Horde Leader", "Assault Commander", "Battle Warden"};
            String bossName = bossNames[random.nextInt(bossNames.length)];
            boss.setCustomName(Text.literal("§c§l" + bossName)); // Red, bold
            boss.setCustomNameVisible(true);

            // Enhanced health (5x normal)
            if (boss.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
                double baseHealth = boss.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
                double bossHealth = baseHealth * 5.0;
                boss.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(bossHealth);
                boss.setHealth((float) bossHealth);
            }

            // Enhanced damage (2x normal)
            if (boss.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
                double baseDamage = boss.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();
                boss.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(baseDamage * 2.0);
            }

            // Iron equipment
            boss.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            boss.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            boss.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            boss.equipStack(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            boss.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));

            // Don't drop equipment
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                boss.setEquipmentDropChance(slot, 0.0f);
            }

            // Add effects
            boss.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            boss.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            boss.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, Integer.MAX_VALUE, 0, false, false));

            // Prevent despawning
            boss.setPersistent();
        }

        // Spawn support mobs around the boss
        for (int i = 0; i < supportMobCount; i++) {
            // Spawn near the boss
            int offsetX = random.nextInt(20) - 10;
            int offsetZ = random.nextInt(20) - 10;

            int x = bossSpawnPos.getX() + offsetX;
            int z = bossSpawnPos.getZ() + offsetZ;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            EntityType<?> mobType = getMobTypeForDistance(distanceFromSpawn, random);
            Entity entity = mobType.spawn(world, spawnPos, SpawnReason.EVENT);

            if (entity instanceof MobEntity mob) {
                data.addWaveEntity(mob.getUuid());
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 400, 0, false, false));
                mob.setCustomName(Text.literal("§6Wave Mob"));
                mob.setCustomNameVisible(false);
            }
        }
    }

    /**
     * Handle wave mob death - track progress and trigger breathing room.
     */
    public void onWaveMobKilled(UUID playerUuid, UUID mobUuid) {
        WaveData data = playerWaveData.get(playerUuid);
        if (data == null) return;

        if (data.isWaveEntity(mobUuid)) {
            data.decrementMobsRemaining();

            // Check if wave is complete
            if (data.getMobsRemaining() <= 0) {
                data.setInBreathingRoom(true);
                data.setBreathingRoomStartTime(currentTick);
                data.clearWaveEntities();
            }
        }
    }

    /**
     * Check if player is in breathing room period (reduced spawning).
     */
    public boolean isInBreathingRoom(UUID playerUuid) {
        WaveData data = playerWaveData.get(playerUuid);
        return data != null && data.isInBreathingRoom();
    }

    /**
     * Select mob type based on distance from spawn.
     */
    private EntityType<?> getMobTypeForDistance(double distanceFromSpawn, Random random) {
        // Use the same logic as main spawning system
        if (distanceFromSpawn < 4000) {
            // Tier 6-7: Zombies, Creepers, Skeletons
            float rand = random.nextFloat();
            if (rand < 0.4) return EntityType.ZOMBIE;
            if (rand < 0.7) return EntityType.CREEPER;
            return EntityType.SKELETON;
        } else if (distanceFromSpawn < 6000) {
            // Tier 8-11: Add Spiders
            float rand = random.nextFloat();
            if (rand < 0.3) return EntityType.ZOMBIE;
            if (rand < 0.5) return EntityType.CREEPER;
            if (rand < 0.7) return EntityType.SKELETON;
            return EntityType.SPIDER;
        } else {
            // Tier 12+: All hostile mobs including Endermen
            float rand = random.nextFloat();
            if (rand < 0.25) return EntityType.ZOMBIE;
            if (rand < 0.45) return EntityType.CREEPER;
            if (rand < 0.65) return EntityType.SKELETON;
            if (rand < 0.85) return EntityType.SPIDER;
            return EntityType.ENDERMAN;
        }
    }

    /**
     * Spawn atmospheric particles.
     */
    private void spawnParticles(ServerWorld world, BlockPos center,
                               net.minecraft.particle.ParticleEffect particleType, int count) {
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            double offsetX = (random.nextDouble() - 0.5) * 15;
            double offsetY = random.nextDouble() * 5;
            double offsetZ = (random.nextDouble() - 0.5) * 15;

            world.spawnParticles(particleType,
                center.getX() + offsetX,
                center.getY() + offsetY,
                center.getZ() + offsetZ,
                1, 0.1, 0.1, 0.1, 0.05);
        }
    }

    /**
     * Save all player wave data to disk.
     */
    public void saveAllPlayerData() {
        for (WaveData data : playerWaveData.values()) {
            data.save(dataDirectory);
        }
    }

    /**
     * Save specific player wave data.
     */
    public void savePlayerData(UUID playerUuid) {
        WaveData data = playerWaveData.get(playerUuid);
        if (data != null) {
            data.save(dataDirectory);
        }
    }

    /**
     * Clean up player data when they disconnect.
     */
    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerWaveData.remove(playerUuid);
    }
}
