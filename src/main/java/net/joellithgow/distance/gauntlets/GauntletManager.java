package net.joellithgow.distance.gauntlets;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.Entity;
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
import net.minecraft.world.Heightmap;

import java.nio.file.Path;
import java.util.*;

/**
 * Central manager for the Gauntlet Encounter Arena System.
 * Handles discovery, activation, structure generation, and encounter progression.
 */
public class GauntletManager {
    private final Map<UUID, GauntletData> playerGauntletData;
    private final Path dataDirectory;

    // Constants
    private static final int DISCOVERY_RADIUS = 200; // Discovery when within this range
    private static final int MARKER_VISIBILITY_RADIUS = 300; // Particle beam visible from here
    private static final int GENERATION_RADIUS = 150; // Generate structure when within this range
    private static final long RETRY_COOLDOWN_TICKS = 12000; // 10 minutes (600 seconds * 20 ticks)
    private static final long WAVE_DELAY_TICKS = 200; // 10 seconds between waves
    private static final long COLOSSEUM_BREAK_TICKS = 600; // 30 seconds between champions
    private static final long ABYSS_SUPPORT_SPAWN_TICKS = 1200; // 60 seconds for support spawns

    // Timing tracking
    private long currentTick = 0;
    private final Map<UUID, Long> nextWaveTime = new HashMap<>();
    private final Map<UUID, Long> abyssLastSupportSpawn = new HashMap<>();

    public GauntletManager(Path dataDirectory) {
        this.playerGauntletData = new HashMap<>();
        this.dataDirectory = dataDirectory;
    }

    /**
     * Get or load player gauntlet data.
     */
    public GauntletData getPlayerData(UUID playerUuid) {
        if (!playerGauntletData.containsKey(playerUuid)) {
            GauntletData data = GauntletData.load(playerUuid, dataDirectory);
            playerGauntletData.put(playerUuid, data);
        }
        return playerGauntletData.get(playerUuid);
    }

    /**
     * Main tick handler - called every tick for each player.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world) {
        currentTick++;

        GauntletData data = getPlayerData(player.getUuid());
        BlockPos playerPos = player.getBlockPos();

        // Check for gauntlet discovery and structure generation
        for (GauntletType type : GauntletType.values()) {
            // Get surface Y coordinate for gauntlet position
            int surfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE,
                type.getBasePosition().getX(),
                type.getBasePosition().getZ());
            BlockPos gauntletPos = type.getActualPosition(surfaceY);

            double distance = playerPos.getSquaredDistance(gauntletPos);

            // Discovery check
            if (!data.isDiscovered(type) && distance <= DISCOVERY_RADIUS * DISCOVERY_RADIUS) {
                discoverGauntlet(player, type, data);
            }

            // Structure generation check
            if (data.isDiscovered(type) && !data.isGenerated(type) &&
                distance <= GENERATION_RADIUS * GENERATION_RADIUS) {
                generateGauntlet(world, type, gauntletPos, data);
            }

            // Particle marker rendering (only if discovered and not completed)
            if (data.isDiscovered(type) && !data.isCompleted(type) &&
                distance <= MARKER_VISIBILITY_RADIUS * MARKER_VISIBILITY_RADIUS) {
                spawnMarkerParticles(world, gauntletPos, type);
            }
        }

        // Handle active encounters
        if (data.hasActiveEncounter()) {
            handleActiveEncounter(player, world, data);
        }
    }

    /**
     * Discovers a gauntlet for the player.
     */
    private void discoverGauntlet(ServerPlayerEntity player, GauntletType type, GauntletData data) {
        data.setState(type, GauntletState.DISCOVERED);

        // Flash particles and bell sound
        BlockPos playerPos = player.getBlockPos();
        ServerWorld world = player.getServerWorld();

        for (int i = 0; i < 50; i++) {
            double offsetX = world.random.nextGaussian() * 2;
            double offsetY = world.random.nextGaussian() * 2;
            double offsetZ = world.random.nextGaussian() * 2;
            world.spawnParticles(
                ParticleTypes.END_ROD,
                playerPos.getX() + offsetX,
                playerPos.getY() + 1 + offsetY,
                playerPos.getZ() + offsetZ,
                1, 0, 0, 0, 0.1
            );
        }

        world.playSound(null, playerPos, SoundEvents.BLOCK_BELL_USE,
            SoundCategory.PLAYERS, 1.0f, 1.0f);

        player.sendMessage(
            Text.literal("§6⚡ You have discovered: " + type.getDisplayName())
                .append(Text.literal("\n§7\"" + type.getTheme() + "\"")),
            false
        );

        GoingTheDistance.LOGGER.info("Player {} discovered {}", player.getName().getString(), type.getDisplayName());
    }

    /**
     * Generates the gauntlet structure.
     */
    private void generateGauntlet(ServerWorld world, GauntletType type, BlockPos gauntletPos, GauntletData data) {
        GauntletStructure.generate(world, type, gauntletPos);
        data.markGenerated(type);
    }

    /**
     * Spawns particle beam marker for gauntlet location.
     */
    private void spawnMarkerParticles(ServerWorld world, BlockPos gauntletPos, GauntletType type) {
        // Only spawn particles every 20 ticks (once per second)
        if (currentTick % 20 != 0) return;

        // Vertical beam of particles
        for (int y = 0; y < 30; y += 2) {
            world.spawnParticles(
                type.getMarkerParticle(),
                gauntletPos.getX(),
                gauntletPos.getY() + y,
                gauntletPos.getZ(),
                1, 0.2, 0, 0.2, 0
            );
        }
    }

    /**
     * Attempts to activate a gauntlet encounter.
     */
    public void tryActivateGauntlet(ServerPlayerEntity player, ServerWorld world, GauntletType type) {
        GauntletData data = getPlayerData(player.getUuid());

        // Check if already completed
        if (data.isCompleted(type)) {
            player.sendMessage(
                Text.literal("§7You have already completed this gauntlet."),
                true
            );
            return;
        }

        // Check if on cooldown
        if (data.isOnCooldown(currentTick, RETRY_COOLDOWN_TICKS)) {
            long remainingTicks = RETRY_COOLDOWN_TICKS - (currentTick - data.getLastAttemptTime());
            int remainingMinutes = (int) (remainingTicks / 1200); // 1200 ticks = 1 minute
            player.sendMessage(
                Text.literal("§cYou must wait " + remainingMinutes + " more minutes before retrying."),
                true
            );
            return;
        }

        // Check if already active
        if (data.hasActiveEncounter()) {
            player.sendMessage(
                Text.literal("§cYou are already in an active gauntlet encounter!"),
                true
            );
            return;
        }

        // Activate the gauntlet!
        activateGauntlet(player, world, type, data);
    }

    /**
     * Activates a gauntlet encounter.
     */
    private void activateGauntlet(ServerPlayerEntity player, ServerWorld world, GauntletType type, GauntletData data) {
        // Get gauntlet position
        int surfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE,
            type.getBasePosition().getX(),
            type.getBasePosition().getZ());
        BlockPos gauntletPos = type.getActualPosition(surfaceY);

        // Set state to active
        data.setState(type, GauntletState.ACTIVE);
        data.setActiveGauntlet(type);
        data.setEncounterStartTime(currentTick);
        data.setCurrentWave(type == GauntletType.THE_CRUCIBLE ? 1 : 0);
        data.setCurrentPhase(0);

        // Place arena barriers
        placeArenaBarriers(world, type, gauntletPos);

        // Spawn initial encounter mobs
        List<UUID> spawnedMobs = GauntletEncounter.startEncounter(world, player, type, gauntletPos, data);
        for (UUID mobUuid : spawnedMobs) {
            data.addEncounterMob(mobUuid);
        }

        // Activation effects
        // Lightning strike
        world.playSound(null, gauntletPos, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
            SoundCategory.HOSTILE, 2.0f, 1.0f);

        // Wither spawn sound for dramatic effect
        world.playSound(null, gauntletPos, SoundEvents.ENTITY_WITHER_SPAWN,
            SoundCategory.HOSTILE, 1.5f, 0.8f);

        // Red particle walls
        spawnArenaActivationParticles(world, type, gauntletPos);

        // Message
        player.sendMessage(
            Text.literal("§c⚔ THE GAUNTLET BEGINS!")
                .append(Text.literal("\n§7" + type.getDisplayName() + " - " + type.getTheme())),
            false
        );

        GoingTheDistance.LOGGER.info("Player {} activated {}", player.getName().getString(), type.getDisplayName());
    }

    /**
     * Places invisible barrier blocks around arena perimeter.
     */
    private void placeArenaBarriers(ServerWorld world, GauntletType type, BlockPos centerPos) {
        int size = type.getArenaSize();
        int halfSize = size / 2;
        int height = 15; // Barrier wall height

        // Create barrier perimeter
        for (int x = -halfSize - 1; x <= halfSize + 1; x++) {
            for (int z = -halfSize - 1; z <= halfSize + 1; z++) {
                // Only place barriers on the edge
                if (Math.abs(x) == halfSize + 1 || Math.abs(z) == halfSize + 1) {
                    for (int y = 0; y < height; y++) {
                        BlockPos barrierPos = centerPos.add(x, y, z);
                        world.setBlockState(barrierPos, Blocks.BARRIER.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Removes arena barriers.
     */
    private void removeArenaBarriers(ServerWorld world, GauntletType type, BlockPos centerPos) {
        int size = type.getArenaSize();
        int halfSize = size / 2;
        int height = 15;

        for (int x = -halfSize - 1; x <= halfSize + 1; x++) {
            for (int z = -halfSize - 1; z <= halfSize + 1; z++) {
                if (Math.abs(x) == halfSize + 1 || Math.abs(z) == halfSize + 1) {
                    for (int y = 0; y < height; y++) {
                        BlockPos barrierPos = centerPos.add(x, y, z);
                        if (world.getBlockState(barrierPos).isOf(Blocks.BARRIER)) {
                            world.setBlockState(barrierPos, Blocks.AIR.getDefaultState());
                        }
                    }
                }
            }
        }
    }

    /**
     * Spawns red particles around arena perimeter on activation.
     */
    private void spawnArenaActivationParticles(ServerWorld world, GauntletType type, BlockPos centerPos) {
        int size = type.getArenaSize();
        int halfSize = size / 2;

        // Spawn particles around perimeter
        for (int angle = 0; angle < 360; angle += 5) {
            double radian = Math.toRadians(angle);
            double x = Math.cos(radian) * halfSize;
            double z = Math.sin(radian) * halfSize;

            for (int y = 0; y < 15; y++) {
                world.spawnParticles(
                    ParticleTypes.FLAME,
                    centerPos.getX() + x,
                    centerPos.getY() + y,
                    centerPos.getZ() + z,
                    3, 0.1, 0.1, 0.1, 0.05
                );
            }
        }
    }

    /**
     * Handles active encounter progression.
     */
    private void handleActiveEncounter(ServerPlayerEntity player, ServerWorld world, GauntletData data) {
        GauntletType type = GauntletType.valueOf(data.getActiveGauntlet());

        // Get gauntlet position
        int surfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE,
            type.getBasePosition().getX(),
            type.getBasePosition().getZ());
        BlockPos gauntletPos = type.getActualPosition(surfaceY);

        // Clean up dead mobs from tracking
        cleanupDeadMobs(world, data);

        // Check for player death/escape
        if (player.isDead() || player.getBlockPos().getSquaredDistance(gauntletPos) > 200 * 200) {
            handleEncounterDefeat(player, world, type, gauntletPos, data);
            return;
        }

        // Handle wave/phase delays for multi-stage encounters
        if (type == GauntletType.THE_CRUCIBLE && data.areAllMobsDefeated()) {
            handleCrucibleWaveProgression(player, world, type, gauntletPos, data);
            return;
        }

        if (type == GauntletType.THE_COLOSSEUM && data.areAllMobsDefeated()) {
            handleColosseumChampionProgression(player, world, type, gauntletPos, data);
            return;
        }

        if (type == GauntletType.THE_GAUNTLET && data.areAllMobsDefeated()) {
            handleGauntletAmbushProgression(player, world, type, gauntletPos, data);
            return;
        }

        // The Abyss: spawn support champions periodically
        if (type == GauntletType.THE_ABYSS) {
            handleAbyssSupportSpawning(player, world, gauntletPos, data);
        }

        // Check for encounter completion
        if (GauntletEncounter.checkEncounterProgress(type, data, player, world, gauntletPos)) {
            handleEncounterVictory(player, world, type, gauntletPos, data);
        }
    }

    /**
     * Removes dead mobs from tracking.
     */
    private void cleanupDeadMobs(ServerWorld world, GauntletData data) {
        Set<UUID> toRemove = new HashSet<>();

        for (UUID mobUuid : data.getActiveEncounterMobs()) {
            Entity entity = world.getEntity(mobUuid);
            if (entity == null || !entity.isAlive()) {
                toRemove.add(mobUuid);
            }
        }

        for (UUID uuid : toRemove) {
            data.removeEncounterMob(uuid);
        }
    }

    /**
     * Handles wave progression for The Crucible.
     */
    private void handleCrucibleWaveProgression(ServerPlayerEntity player, ServerWorld world,
                                               GauntletType type, BlockPos gauntletPos, GauntletData data) {
        // Check if we're waiting for next wave
        Long nextWave = nextWaveTime.get(player.getUuid());
        if (nextWave != null) {
            if (currentTick >= nextWave) {
                // Spawn next wave
                List<UUID> spawnedMobs = GauntletEncounter.startEncounter(world, player, type, gauntletPos, data);
                for (UUID mobUuid : spawnedMobs) {
                    data.addEncounterMob(mobUuid);
                }
                nextWaveTime.remove(player.getUuid());

                player.sendMessage(
                    Text.literal("§c⚔ WAVE " + data.getCurrentWave() + " BEGINS!"),
                    false
                );

                // Horn sound (using wither spawn as substitute)
                world.playSound(null, gauntletPos, SoundEvents.ENTITY_WITHER_SPAWN,
                    SoundCategory.HOSTILE, 1.5f, 1.5f);
            }
        } else if (data.getCurrentWave() < 3) {
            // Schedule next wave
            nextWaveTime.put(player.getUuid(), currentTick + WAVE_DELAY_TICKS);

            player.sendMessage(
                Text.literal("§eWave " + (data.getCurrentWave() - 1) + " Complete! Next wave in 10 seconds..."),
                false
            );
        }
    }

    /**
     * Handles champion progression for The Colosseum.
     */
    private void handleColosseumChampionProgression(ServerPlayerEntity player, ServerWorld world,
                                                   GauntletType type, BlockPos gauntletPos, GauntletData data) {
        Long nextChampion = nextWaveTime.get(player.getUuid());
        if (nextChampion != null) {
            if (currentTick >= nextChampion) {
                // Spawn next champion
                List<UUID> spawnedMobs = GauntletEncounter.startEncounter(world, player, type, gauntletPos, data);
                for (UUID mobUuid : spawnedMobs) {
                    data.addEncounterMob(mobUuid);
                }
                nextWaveTime.remove(player.getUuid());

                player.sendMessage(
                    Text.literal("§c⚔ CHAMPION " + (data.getCurrentPhase() + 1) + " APPROACHES!"),
                    false
                );

                world.playSound(null, gauntletPos, SoundEvents.ENTITY_ENDER_DRAGON_GROWL,
                    SoundCategory.HOSTILE, 1.5f, 1.0f);
            }
        } else if (data.getCurrentPhase() < 2) {
            // Schedule next champion
            nextWaveTime.put(player.getUuid(), currentTick + COLOSSEUM_BREAK_TICKS);

            // Heal player between fights
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 10.0f));

            player.sendMessage(
                Text.literal("§eChampion Defeated! Next challenger in 30 seconds...")
                    .append(Text.literal("\n§a+5 Hearts")),
                false
            );
        }
    }

    /**
     * Handles ambush progression for The Gauntlet.
     */
    private void handleGauntletAmbushProgression(ServerPlayerEntity player, ServerWorld world,
                                                 GauntletType type, BlockPos gauntletPos, GauntletData data) {
        if (data.getCurrentPhase() < 3) {
            // Spawn next ambush immediately (triggered by player position)
            List<UUID> spawnedMobs = GauntletEncounter.startEncounter(world, player, type, gauntletPos, data);
            for (UUID mobUuid : spawnedMobs) {
                data.addEncounterMob(mobUuid);
            }

            player.sendMessage(
                Text.literal("§c⚔ AMBUSH!"),
                true
            );

            // Ambush sound (using ravager roar as substitute)
            world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ROAR,
                SoundCategory.HOSTILE, 2.0f, 0.8f);
        }
    }

    /**
     * Handles periodic support spawning for The Abyss.
     */
    private void handleAbyssSupportSpawning(ServerPlayerEntity player, ServerWorld world,
                                           BlockPos gauntletPos, GauntletData data) {
        Long lastSupport = abyssLastSupportSpawn.get(player.getUuid());
        if (lastSupport == null) {
            abyssLastSupportSpawn.put(player.getUuid(), currentTick);
            return;
        }

        // Spawn support every 60 seconds
        if (currentTick - lastSupport >= ABYSS_SUPPORT_SPAWN_TICKS) {
            List<UUID> supportMobs = GauntletEncounter.spawnAbyssSupport(world, gauntletPos);
            for (UUID mobUuid : supportMobs) {
                data.addEncounterMob(mobUuid);
            }

            abyssLastSupportSpawn.put(player.getUuid(), currentTick);

            player.sendMessage(
                Text.literal("§c⚔ The Void Titan summons reinforcements!"),
                true
            );

            world.playSound(null, gauntletPos, SoundEvents.ENTITY_WITHER_SPAWN,
                SoundCategory.HOSTILE, 1.0f, 0.7f);
        }
    }

    /**
     * Handles encounter victory.
     */
    private void handleEncounterVictory(ServerPlayerEntity player, ServerWorld world,
                                       GauntletType type, BlockPos gauntletPos, GauntletData data) {
        // Set state to completed
        data.setState(type, GauntletState.COMPLETED);
        data.resetEncounter();

        // Remove barriers
        removeArenaBarriers(world, type, gauntletPos);

        // Unlock loot chest
        unlockLootChest(world, type, gauntletPos, player);

        // Victory effects
        // Fireworks
        for (int i = 0; i < 50; i++) {
            world.spawnParticles(
                ParticleTypes.FIREWORK,
                gauntletPos.getX(),
                gauntletPos.getY() + 10,
                gauntletPos.getZ(),
                1,
                world.random.nextDouble() * 10 - 5,
                world.random.nextDouble() * 10,
                world.random.nextDouble() * 10 - 5,
                0.1
            );
        }

        // Totem particles
        for (int i = 0; i < 30; i++) {
            world.spawnParticles(
                ParticleTypes.TOTEM_OF_UNDYING,
                player.getX(),
                player.getY() + 1,
                player.getZ(),
                1,
                world.random.nextDouble() * 2 - 1,
                world.random.nextDouble() * 2,
                world.random.nextDouble() * 2 - 1,
                0.1
            );
        }

        // Dragon death sound
        world.playSound(null, gauntletPos, SoundEvents.ENTITY_ENDER_DRAGON_DEATH,
            SoundCategory.PLAYERS, 1.5f, 1.0f);

        // Victory message
        player.sendMessage(
            Text.literal("§6§l⚡ GAUNTLET COMPLETED! ⚡")
                .append(Text.literal("\n§a" + type.getDisplayName() + " has been conquered!"))
                .append(Text.literal("\n§eThe chest has been unlocked!")),
            false
        );

        // Award XP (convert points to levels - approximately 1 level per 100 points)
        int xpReward = getXpReward(type);
        int levels = xpReward / 100;
        player.addExperienceLevels(levels);

        // Cleanup
        nextWaveTime.remove(player.getUuid());
        abyssLastSupportSpawn.remove(player.getUuid());

        GoingTheDistance.LOGGER.info("Player {} completed {}!", player.getName().getString(), type.getDisplayName());
    }

    /**
     * Handles encounter defeat (death or escape).
     */
    private void handleEncounterDefeat(ServerPlayerEntity player, ServerWorld world,
                                      GauntletType type, BlockPos gauntletPos, GauntletData data) {
        // Set state to inactive (can retry after cooldown)
        data.setState(type, GauntletState.INACTIVE);
        data.setLastAttemptTime(currentTick);
        data.resetEncounter();

        // Remove barriers
        removeArenaBarriers(world, type, gauntletPos);

        // Clear remaining encounter mobs
        for (UUID mobUuid : data.getActiveEncounterMobs()) {
            Entity entity = world.getEntity(mobUuid);
            if (entity != null) {
                entity.discard();
            }
        }

        // Smoke particles
        for (int i = 0; i < 30; i++) {
            world.spawnParticles(
                ParticleTypes.LARGE_SMOKE,
                gauntletPos.getX(),
                gauntletPos.getY(),
                gauntletPos.getZ(),
                1,
                world.random.nextDouble() * 5 - 2.5,
                world.random.nextDouble() * 3,
                world.random.nextDouble() * 5 - 2.5,
                0.05
            );
        }

        if (!player.isDead()) {
            player.sendMessage(
                Text.literal("§cGauntlet Failed!")
                    .append(Text.literal("\n§7You can retry in 10 minutes.")),
                false
            );
        }

        // Cleanup
        nextWaveTime.remove(player.getUuid());
        abyssLastSupportSpawn.remove(player.getUuid());

        GoingTheDistance.LOGGER.info("Player {} failed {} encounter", player.getName().getString(), type.getDisplayName());
    }

    /**
     * Unlocks and fills the loot chest with rewards.
     */
    private void unlockLootChest(ServerWorld world, GauntletType type, BlockPos gauntletPos, ServerPlayerEntity player) {
        // Find chest position (at center for most arenas)
        BlockPos chestPos = gauntletPos;

        // Search nearby for chest
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = -2; y <= 2; y++) {
                    BlockPos searchPos = gauntletPos.add(x, y, z);
                    BlockState state = world.getBlockState(searchPos);
                    if (state.isOf(Blocks.CHEST)) {
                        chestPos = searchPos;
                        break;
                    }
                }
            }
        }

        // Fill chest with loot
        if (world.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            fillChestWithLoot(chest, type, world);

            player.sendMessage(
                Text.literal("§a⚡ The chest has been unlocked!"),
                true
            );
        }
    }

    /**
     * Fills chest with appropriate loot for gauntlet type.
     */
    private void fillChestWithLoot(ChestBlockEntity chest, GauntletType type, ServerWorld world) {
        chest.clear();

        switch (type) {
            case THE_APPROACH -> {
                chest.setStack(0, new ItemStack(Items.IRON_HELMET));
                chest.setStack(1, new ItemStack(Items.IRON_CHESTPLATE));
                chest.setStack(2, new ItemStack(Items.IRON_LEGGINGS));
                chest.setStack(3, new ItemStack(Items.IRON_BOOTS));
                chest.setStack(4, new ItemStack(Items.IRON_SWORD));
                chest.setStack(5, new ItemStack(Items.ARROW, 32));
                chest.setStack(6, new ItemStack(Items.GOLDEN_CARROT, 16));
                chest.setStack(7, new ItemStack(Items.EXPERIENCE_BOTTLE, 10));
            }
            case THE_CRUCIBLE -> {
                chest.setStack(0, new ItemStack(Items.GOLDEN_HELMET));
                chest.setStack(1, new ItemStack(Items.GOLDEN_CHESTPLATE));
                chest.setStack(2, new ItemStack(Items.GOLDEN_LEGGINGS));
                chest.setStack(3, new ItemStack(Items.GOLDEN_BOOTS));
                chest.setStack(4, new ItemStack(Items.POTION)); // Fire resistance (would need NBT)
                chest.setStack(5, new ItemStack(Items.ENDER_PEARL, 4));
                chest.setStack(6, new ItemStack(Items.GOLDEN_APPLE, 4));
                chest.setStack(7, new ItemStack(Items.EXPERIENCE_BOTTLE, 20));
            }
            case THE_GAUNTLET -> {
                chest.setStack(0, new ItemStack(Items.DIAMOND_SWORD));
                chest.setStack(1, new ItemStack(Items.DIAMOND_HELMET));
                chest.setStack(2, new ItemStack(Items.ENCHANTED_BOOK)); // Would need enchantments
                chest.setStack(3, new ItemStack(Items.ENDER_PEARL, 8));
                chest.setStack(4, new ItemStack(Items.GOLDEN_APPLE, 8));
                chest.setStack(5, new ItemStack(Items.EXPERIENCE_BOTTLE, 30));
            }
            case THE_COLOSSEUM -> {
                chest.setStack(0, new ItemStack(Items.DIAMOND_HELMET));
                chest.setStack(1, new ItemStack(Items.DIAMOND_CHESTPLATE));
                chest.setStack(2, new ItemStack(Items.DIAMOND_LEGGINGS));
                chest.setStack(3, new ItemStack(Items.DIAMOND_BOOTS));
                chest.setStack(4, new ItemStack(Items.DIAMOND_SWORD));
                chest.setStack(5, new ItemStack(Items.ENCHANTED_BOOK, 3));
                chest.setStack(6, new ItemStack(Items.GOLDEN_APPLE, 16));
                chest.setStack(7, new ItemStack(Items.EXPERIENCE_BOTTLE, 50));
            }
            case THE_ABYSS -> {
                chest.setStack(0, new ItemStack(Items.NETHERITE_HELMET));
                chest.setStack(1, new ItemStack(Items.NETHERITE_SWORD));
                chest.setStack(2, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
                chest.setStack(3, new ItemStack(Items.TOTEM_OF_UNDYING, 2));
                chest.setStack(4, new ItemStack(Items.ENDER_PEARL, 16));
                chest.setStack(5, new ItemStack(Items.ENCHANTED_BOOK, 5));
                chest.setStack(6, new ItemStack(Items.EXPERIENCE_BOTTLE, 100));
            }
        }
    }

    /**
     * Gets XP reward for completing gauntlet.
     */
    private int getXpReward(GauntletType type) {
        return switch (type) {
            case THE_APPROACH -> 500;
            case THE_CRUCIBLE -> 1000;
            case THE_GAUNTLET -> 1500;
            case THE_COLOSSEUM -> 2500;
            case THE_ABYSS -> 5000;
        };
    }

    // Persistence methods

    public void savePlayerData(UUID playerUuid) {
        GauntletData data = playerGauntletData.get(playerUuid);
        if (data != null) {
            data.save(playerUuid, dataDirectory);
        }
    }

    public void saveAllPlayerData() {
        for (Map.Entry<UUID, GauntletData> entry : playerGauntletData.entrySet()) {
            entry.getValue().save(entry.getKey(), dataDirectory);
        }
    }

    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerGauntletData.remove(playerUuid);
        nextWaveTime.remove(playerUuid);
        abyssLastSupportSpawn.remove(playerUuid);
    }
}
