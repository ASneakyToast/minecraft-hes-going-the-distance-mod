package net.joellithgow.distance.retreat;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.nio.file.Path;
import java.util.*;

/**
 * Handles distance-based death penalties.
 * Implements item scattering, XP loss, mob empowerment, and grave markers.
 */
public class DeathPenaltyHandler {
    private final Map<UUID, RetreatData> playerData;
    private final Path dataDirectory;

    // Empowered mobs tracking (mobUuid -> expirationTime)
    private final Map<UUID, Long> empoweredMobs = new HashMap<>();

    // Grave markers tracking (location -> expirationTime)
    private final Map<BlockPos, Long> graveMarkers = new HashMap<>();

    // Death zone thresholds
    private static final double ZONE_2_THRESHOLD = 2000.0;
    private static final double ZONE_3_THRESHOLD = 5000.0;
    private static final double ZONE_4_THRESHOLD = 8000.0;

    // Item scatter radii
    private static final int ZONE_2_SCATTER_RADIUS = 15;
    private static final int ZONE_3_SCATTER_RADIUS = 25;
    private static final int ZONE_4_SCATTER_RADIUS = 40;

    // XP loss percentages
    private static final float ZONE_2_XP_LOSS = 0.25f;
    private static final float ZONE_3_XP_LOSS = 0.50f;
    private static final float ZONE_4_XP_LOSS = 0.75f;

    // Mob empowerment durations (in ticks)
    private static final int ZONE_3_EMPOWERMENT_DURATION = 6000; // 5 minutes
    private static final int ZONE_4_EMPOWERMENT_DURATION = 12000; // 10 minutes

    // Item deletion chance at extreme distances
    private static final float ZONE_4_ITEM_DELETE_CHANCE = 0.10f;

    // Grave marker lifetime (in ticks)
    private static final int GRAVE_MARKER_LIFETIME = 36000; // 30 minutes

    public DeathPenaltyHandler(Path dataDirectory) {
        this.playerData = new HashMap<>();
        this.dataDirectory = dataDirectory;
    }

    /**
     * Get or load player retreat data.
     */
    public RetreatData getPlayerData(UUID playerUuid) {
        if (!playerData.containsKey(playerUuid)) {
            RetreatData data = RetreatData.load(playerUuid, dataDirectory);
            playerData.put(playerUuid, data);
        }
        return playerData.get(playerUuid);
    }

    /**
     * Process player death and apply appropriate penalties based on distance.
     * Returns list of ItemStacks that should be dropped (after scattering/deletion).
     */
    public List<ItemStack> processPlayerDeath(ServerPlayerEntity player, BlockPos deathPos, double distanceFromSpawn) {
        ServerWorld world = (ServerWorld) player.getWorld();
        RetreatData data = getPlayerData(player.getUuid());

        // Record death
        data.recordDeath(deathPos, distanceFromSpawn, world.getTime());

        // Determine death zone
        int deathZone = data.getDeathZone();

        GoingTheDistance.LOGGER.info("Player {} died at distance {} (Zone {})",
            player.getName().getString(), (int) distanceFromSpawn, deathZone);

        // Collect player items before they drop naturally
        List<ItemStack> playerItems = collectPlayerItems(player);

        // Apply zone-specific penalties
        switch (deathZone) {
            case 1: // 0-1999 blocks - Normal death
                handleZone1Death(player, world, deathPos);
                return playerItems; // Drop normally

            case 2: // 2000-4999 blocks - Moderate penalty
                handleZone2Death(player, world, deathPos, distanceFromSpawn);
                return scatterItems(world, deathPos, playerItems, ZONE_2_SCATTER_RADIUS, false);

            case 3: // 5000-7999 blocks - Heavy penalty
                handleZone3Death(player, world, deathPos, distanceFromSpawn);
                return scatterItems(world, deathPos, playerItems, ZONE_3_SCATTER_RADIUS, false);

            case 4: // 8000+ blocks - Extreme penalty
                handleZone4Death(player, world, deathPos, distanceFromSpawn);
                return scatterItems(world, deathPos, playerItems, ZONE_4_SCATTER_RADIUS, true);

            default:
                return playerItems;
        }
    }

    /**
     * Collect all items from player inventory and equipment.
     */
    private List<ItemStack> collectPlayerItems(ServerPlayerEntity player) {
        List<ItemStack> items = new ArrayList<>();

        // Inventory items
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }

        return items;
    }

    /**
     * Zone 1: Normal death (0-1999 blocks)
     */
    private void handleZone1Death(ServerPlayerEntity player, ServerWorld world, BlockPos deathPos) {
        // No special penalties, standard death mechanics
    }

    /**
     * Zone 2: Moderate penalty (2000-4999 blocks)
     */
    private void handleZone2Death(ServerPlayerEntity player, ServerWorld world, BlockPos deathPos, double distanceFromSpawn) {
        // Lose 25% of XP
        applyXpLoss(player, ZONE_2_XP_LOSS);

        // Death message
        player.sendMessage(Text.literal("§cYou died far from home..."), false);

        // Spawn smoke particles
        for (int i = 0; i < 20; i++) {
            world.spawnParticles(
                ParticleTypes.LARGE_SMOKE,
                deathPos.getX() + (world.random.nextDouble() - 0.5) * 2,
                deathPos.getY() + world.random.nextDouble() * 2,
                deathPos.getZ() + (world.random.nextDouble() - 0.5) * 2,
                1, 0, 0, 0, 0.05
            );
        }

        // Cave ambience sound
        world.playSound(null, deathPos, SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, 1.0f, 0.8f);

        GoingTheDistance.LOGGER.debug("Applied Zone 2 death penalties to player {}", player.getName().getString());
    }

    /**
     * Zone 3: Heavy penalty (5000-7999 blocks)
     */
    private void handleZone3Death(ServerPlayerEntity player, ServerWorld world, BlockPos deathPos, double distanceFromSpawn) {
        // Lose 50% of XP
        applyXpLoss(player, ZONE_3_XP_LOSS);

        // Death message
        player.sendMessage(Text.literal("§4You perished in the deep wastes..."), false);

        // Empower nearby mobs
        empowerNearbyMobs(world, deathPos, 80, 0, ZONE_3_EMPOWERMENT_DURATION);

        // Create corruption zone (wither roses + particles)
        createCorruptionZone(world, deathPos);

        // Soul fire flames and wither sounds
        for (int i = 0; i < 30; i++) {
            world.spawnParticles(
                ParticleTypes.SOUL_FIRE_FLAME,
                deathPos.getX() + (world.random.nextDouble() - 0.5) * 5,
                deathPos.getY() + world.random.nextDouble() * 3,
                deathPos.getZ() + (world.random.nextDouble() - 0.5) * 5,
                1, 0, 0.1, 0, 0.05
            );
        }

        world.playSound(null, deathPos, SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 1.0f, 0.6f);

        GoingTheDistance.LOGGER.debug("Applied Zone 3 death penalties to player {}", player.getName().getString());
    }

    /**
     * Zone 4: Extreme penalty (8000+ blocks)
     */
    private void handleZone4Death(ServerPlayerEntity player, ServerWorld world, BlockPos deathPos, double distanceFromSpawn) {
        // Lose 75% of XP
        applyXpLoss(player, ZONE_4_XP_LOSS);

        // Death message
        player.sendMessage(Text.literal("§4§l⚠ YOU DIED AT THE EDGE OF THE WORLD"), false);

        // Heavily empower nearby mobs
        empowerNearbyMobs(world, deathPos, 80, 1, ZONE_4_EMPOWERMENT_DURATION);

        // Create grave marker structure
        createGraveMarker(world, deathPos, player.getName().getString(), distanceFromSpawn);

        // Heavy particle effects
        for (int i = 0; i < 50; i++) {
            world.spawnParticles(
                ParticleTypes.SOUL_FIRE_FLAME,
                deathPos.getX() + (world.random.nextDouble() - 0.5) * 8,
                deathPos.getY() + world.random.nextDouble() * 4,
                deathPos.getZ() + (world.random.nextDouble() - 0.5) * 8,
                1, 0, 0.1, 0, 0.1
            );

            world.spawnParticles(
                ParticleTypes.LAVA,
                deathPos.getX() + (world.random.nextDouble() - 0.5) * 6,
                deathPos.getY() + world.random.nextDouble() * 3,
                deathPos.getZ() + (world.random.nextDouble() - 0.5) * 6,
                1, 0, 0, 0, 0.05
            );
        }

        world.playSound(null, deathPos, SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.HOSTILE, 1.0f, 0.5f);

        GoingTheDistance.LOGGER.info("Applied Zone 4 EXTREME death penalties to player {} at distance {}",
            player.getName().getString(), (int) distanceFromSpawn);
    }

    /**
     * Apply XP loss to player.
     */
    private void applyXpLoss(ServerPlayerEntity player, float lossPercent) {
        int currentLevels = player.experienceLevel;
        int levelsToLose = (int) (currentLevels * lossPercent);

        player.addExperienceLevels(-levelsToLose);

        if (levelsToLose > 0) {
            player.sendMessage(Text.literal("§c§l⚠ Lost " + levelsToLose + " XP levels!"), false);
        }
    }

    /**
     * Scatter items in a radius around death location.
     * Returns list of items that survived (not deleted).
     */
    private List<ItemStack> scatterItems(ServerWorld world, BlockPos center, List<ItemStack> items, int radius, boolean allowDeletion) {
        List<ItemStack> survivingItems = new ArrayList<>();

        for (ItemStack stack : items) {
            // Important items never get deleted
            boolean isImportant = stack.isOf(Items.TOTEM_OF_UNDYING) || stack.isOf(Items.ELYTRA);

            // 10% chance to delete item at extreme distances (unless important)
            if (allowDeletion && !isImportant && world.random.nextFloat() < ZONE_4_ITEM_DELETE_CHANCE) {
                GoingTheDistance.LOGGER.debug("Item {} was lost to the void!", stack.getItem().getName().getString());
                continue; // Item deleted
            }

            survivingItems.add(stack);
        }

        return survivingItems;
    }

    /**
     * Empower nearby hostile mobs with buffs.
     */
    private void empowerNearbyMobs(ServerWorld world, BlockPos center, int radius, int strengthLevel, int duration) {
        Box searchBox = new Box(center).expand(radius);
        List<MobEntity> nearbyMobs = world.getEntitiesByClass(MobEntity.class, searchBox,
            mob -> mob.isAlive() && mob.getType().getSpawnGroup().isPeaceful() == false);

        int empoweredCount = 0;
        for (MobEntity mob : nearbyMobs) {
            // Apply buffs based on zone
            if (strengthLevel == 0) {
                // Zone 3: Strength I, Speed I
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, duration, 0, false, true));
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, duration, 0, false, true));
            } else {
                // Zone 4: Strength II, Speed II, Resistance I
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, duration, 1, false, true));
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, duration, 1, false, true));
                mob.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, duration, 0, false, true));
            }

            // Track empowered mob
            empoweredMobs.put(mob.getUuid(), world.getTime() + duration);
            empoweredCount++;
        }

        if (empoweredCount > 0) {
            GoingTheDistance.LOGGER.debug("Empowered {} mobs near death location", empoweredCount);
        }
    }

    /**
     * Create corruption zone with wither roses.
     */
    private void createCorruptionZone(ServerWorld world, BlockPos center) {
        // Spawn 5-8 wither roses in area
        int roseCount = 5 + world.random.nextInt(4);

        for (int i = 0; i < roseCount; i++) {
            int offsetX = world.random.nextInt(6) - 3;
            int offsetZ = world.random.nextInt(6) - 3;
            BlockPos rosePos = center.add(offsetX, 0, offsetZ);

            // Find ground level
            while (world.isAir(rosePos) && rosePos.getY() > world.getBottomY()) {
                rosePos = rosePos.down();
            }
            rosePos = rosePos.up();

            // Place wither rose if air above ground
            if (world.isAir(rosePos) && world.getBlockState(rosePos.down()).isSolidBlock(world, rosePos.down())) {
                world.setBlockState(rosePos, Blocks.WITHER_ROSE.getDefaultState());
            }
        }
    }

    /**
     * Create grave marker structure at death location.
     */
    private void createGraveMarker(ServerWorld world, BlockPos center, String playerName, double distance) {
        // Find ground level
        BlockPos groundPos = center;
        while (world.isAir(groundPos) && groundPos.getY() > world.getBottomY()) {
            groundPos = groundPos.down();
        }

        // Build 3x3 netherrack platform
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockPos platformPos = groundPos.add(x, 1, z);
                world.setBlockState(platformPos, Blocks.NETHERRACK.getDefaultState());
            }
        }

        // Place soul fire in center
        BlockPos firePos = groundPos.add(0, 2, 0);
        world.setBlockState(firePos, Blocks.SOUL_FIRE.getDefaultState());

        // Track grave marker for cleanup
        graveMarkers.put(groundPos, world.getTime() + GRAVE_MARKER_LIFETIME);

        GoingTheDistance.LOGGER.info("Created grave marker for {} at distance {}", playerName, (int) distance);
    }

    /**
     * Spawn visual indicator particles around empowered mob.
     */
    public void spawnEmpoweredMobParticles(MobEntity mob, ServerWorld world) {
        if (empoweredMobs.containsKey(mob.getUuid())) {
            // Check if empowerment expired
            if (world.getTime() > empoweredMobs.get(mob.getUuid())) {
                empoweredMobs.remove(mob.getUuid());
                return;
            }

            // Spawn red angry particles
            world.spawnParticles(
                ParticleTypes.ANGRY_VILLAGER,
                mob.getX(),
                mob.getY() + mob.getHeight() / 2,
                mob.getZ(),
                1, 0.3, 0.3, 0.3, 0
            );
        }
    }

    /**
     * Tick method for cleanup of expired grave markers.
     */
    public void tick(ServerWorld world) {
        // Clean up expired grave markers
        Iterator<Map.Entry<BlockPos, Long>> iterator = graveMarkers.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, Long> entry = iterator.next();
            if (world.getTime() > entry.getValue()) {
                // Remove grave marker blocks
                BlockPos groundPos = entry.getKey();
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        BlockPos platformPos = groundPos.add(x, 1, z);
                        if (world.getBlockState(platformPos).isOf(Blocks.NETHERRACK)) {
                            world.setBlockState(platformPos, Blocks.AIR.getDefaultState());
                        }
                    }
                }

                // Remove soul fire
                BlockPos firePos = groundPos.add(0, 2, 0);
                if (world.getBlockState(firePos).isOf(Blocks.SOUL_FIRE)) {
                    world.setBlockState(firePos, Blocks.AIR.getDefaultState());
                }

                iterator.remove();
            }
        }
    }

    /**
     * Apply respawn debuff for Zone 4 deaths.
     */
    public void applyRespawnDebuff(ServerPlayerEntity player) {
        RetreatData data = getPlayerData(player.getUuid());

        if (data.getDeathZone() == 4) {
            // Apply Weakness I for 60 seconds
            player.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 1200, 0, false, true));
            player.sendMessage(Text.literal("§c§lWeakness afflicts you from dying at the edge of the world..."), false);
        }
    }

    /**
     * Check if a mob is empowered.
     */
    public boolean isEmpowered(UUID mobUuid, long currentTime) {
        Long expirationTime = empoweredMobs.get(mobUuid);
        if (expirationTime == null) {
            return false;
        }

        if (currentTime > expirationTime) {
            empoweredMobs.remove(mobUuid);
            return false;
        }

        return true;
    }

    /**
     * Save all player data to disk.
     */
    public void saveAllPlayerData() {
        for (RetreatData data : playerData.values()) {
            data.save(dataDirectory);
        }
    }

    /**
     * Save specific player data.
     */
    public void savePlayerData(UUID playerUuid) {
        RetreatData data = playerData.get(playerUuid);
        if (data != null) {
            data.save(dataDirectory);
        }
    }

    /**
     * Clean up player data when they disconnect.
     */
    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerData.remove(playerUuid);
    }
}
