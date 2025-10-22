package net.joellithgow.distance.gauntlets;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.champions.ChampionManager;
import net.joellithgow.distance.champions.ChampionType;
import net.joellithgow.distance.squads.SquadManager;
import net.joellithgow.distance.squads.SquadComposition;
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

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Handles mob spawning and encounter progression for gauntlet arenas.
 * Manages waves, phases, and boss encounters specific to each gauntlet type.
 */
public class GauntletEncounter {

    /**
     * Starts the encounter for the given gauntlet type.
     * Returns list of spawned mob UUIDs.
     */
    public static List<UUID> startEncounter(ServerWorld world, ServerPlayerEntity player,
                                            GauntletType type, BlockPos centerPos,
                                            GauntletData data) {
        List<UUID> spawnedMobs = new ArrayList<>();

        switch (type) {
            case THE_APPROACH -> spawnApproachEncounter(world, centerPos, spawnedMobs);
            case THE_CRUCIBLE -> spawnCrucibleWave(world, centerPos, data.getCurrentWave(), spawnedMobs);
            case THE_GAUNTLET -> spawnGauntletAmbush(world, centerPos, data.getCurrentPhase(), spawnedMobs);
            case THE_COLOSSEUM -> spawnColosseumChampion(world, centerPos, data.getCurrentPhase(), spawnedMobs);
            case THE_ABYSS -> spawnAbyssTitan(world, centerPos, spawnedMobs);
        }

        GoingTheDistance.LOGGER.info("Spawned {} encounter mobs for {} (wave/phase: {})",
            spawnedMobs.size(), type.getDisplayName(), Math.max(data.getCurrentWave(), data.getCurrentPhase()));

        return spawnedMobs;
    }

    /**
     * The Approach: 2 squads + 1 champion boss
     */
    private static void spawnApproachEncounter(ServerWorld world, BlockPos centerPos, List<UUID> spawnedMobs) {
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_APPROACH, centerPos);

        // Spawn 2 squads (first two positions)
        for (int i = 0; i < 2; i++) {
            // Attempt squad spawn multiple times to ensure success
            boolean squadSpawned = false;
            for (int attempt = 0; attempt < 5 && !squadSpawned; attempt++) {
                squadSpawned = SquadManager.trySpawnSquad(world, spawnPositions[i], 3000.0, 1.0);
            }
            // If squad didn't spawn, spawn individual mobs as fallback
            if (!squadSpawned) {
                for (int j = 0; j < 4; j++) {
                    Entity mob = EntityType.ZOMBIE.spawn(world,
                        spawnPositions[i].add((j % 2) * 3 - 1, 0, (j / 2) * 3 - 1),
                        SpawnReason.EVENT);
                    if (mob != null) spawnedMobs.add(mob.getUuid());
                }
            }
        }

        // Spawn champion boss at third position
        Entity championEntity = EntityType.ZOMBIE.spawn(world, spawnPositions[2], SpawnReason.EVENT);
        if (championEntity instanceof MobEntity champion) {
            ChampionManager.makeChampion(champion, ChampionType.BLIGHTED_ZOMBIE, world);
            spawnedMobs.add(champion.getUuid());

            // Spawn 4 minions around champion
            for (int i = 0; i < 4; i++) {
                int offsetX = (i % 2 == 0 ? 2 : -2);
                int offsetZ = (i / 2 == 0 ? 2 : -2);
                Entity minionEntity = EntityType.ZOMBIE.spawn(
                    world,
                    spawnPositions[2].add(offsetX, 0, offsetZ),
                    SpawnReason.EVENT
                );
                if (minionEntity != null) {
                    spawnedMobs.add(minionEntity.getUuid());
                }
            }
        }
    }

    /**
     * The Crucible: Wave-based encounter (3 waves)
     */
    private static void spawnCrucibleWave(ServerWorld world, BlockPos centerPos, int wave, List<UUID> spawnedMobs) {
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_CRUCIBLE, centerPos);

        switch (wave) {
            case 1 -> {
                // Wave 1: 6 zombies spread across spawn points
                for (int i = 0; i < 6; i++) {
                    BlockPos spawnPos = spawnPositions[i % spawnPositions.length];
                    Entity entity = EntityType.ZOMBIE.spawn(world, spawnPos, SpawnReason.EVENT);
                    if (entity != null) spawnedMobs.add(entity.getUuid());
                }
            }
            case 2 -> {
                // Wave 2: 4 skeletons + 3 creepers
                for (int i = 0; i < 4; i++) {
                    BlockPos spawnPos = spawnPositions[i % spawnPositions.length];
                    Entity entity = EntityType.SKELETON.spawn(world, spawnPos, SpawnReason.EVENT);
                    if (entity != null) spawnedMobs.add(entity.getUuid());
                }
                for (int i = 0; i < 3; i++) {
                    BlockPos spawnPos = spawnPositions[i % spawnPositions.length];
                    Entity entity = EntityType.CREEPER.spawn(world, spawnPos, SpawnReason.EVENT);
                    if (entity != null) spawnedMobs.add(entity.getUuid());
                }
            }
            case 3 -> {
                // Wave 3: 2 champions + 6 support mobs
                for (int i = 0; i < 2; i++) {
                    Entity championEntity = (i == 0 ? EntityType.ZOMBIE : EntityType.SKELETON)
                        .spawn(world, spawnPositions[i], SpawnReason.EVENT);
                    if (championEntity instanceof MobEntity champion) {
                        ChampionType type = i == 0 ? ChampionType.BLIGHTED_ZOMBIE : ChampionType.CURSED_SKELETON;
                        ChampionManager.makeChampion(champion, type, world);
                        spawnedMobs.add(champion.getUuid());
                    }
                }
                // Support mobs
                for (int i = 0; i < 6; i++) {
                    BlockPos spawnPos = spawnPositions[i % spawnPositions.length];
                    EntityType<?> type = world.random.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
                    Entity entity = type.spawn(world, spawnPos, SpawnReason.EVENT);
                    if (entity != null) spawnedMobs.add(entity.getUuid());
                }
            }
        }
    }

    /**
     * The Gauntlet: Ambush encounters from alcoves
     */
    private static void spawnGauntletAmbush(ServerWorld world, BlockPos startPos, int phase, List<UUID> spawnedMobs) {
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_GAUNTLET, startPos);

        if (phase < 3) {
            // Ambush phases 0-2: Spawn squad at ambush point
            boolean squadSpawned = false;
            for (int attempt = 0; attempt < 5 && !squadSpawned; attempt++) {
                squadSpawned = SquadManager.trySpawnSquad(world, spawnPositions[phase], 6500.0, 1.0);
            }
            // Fallback to individual mobs
            if (!squadSpawned) {
                for (int j = 0; j < 5; j++) {
                    Entity mob = EntityType.SKELETON.spawn(world,
                        spawnPositions[phase].add((j % 3) * 2 - 2, 0, (j / 3) * 2),
                        SpawnReason.EVENT);
                    if (mob != null) spawnedMobs.add(mob.getUuid());
                }
            }
        } else {
            // Phase 3: Boss at end
            Entity championEntity = EntityType.SKELETON.spawn(world, spawnPositions[3], SpawnReason.EVENT);
            if (championEntity instanceof MobEntity champion) {
                ChampionManager.makeChampion(champion, ChampionType.CURSED_SKELETON, world);
                spawnedMobs.add(champion.getUuid());

                // 2 spider minions
                for (int i = 0; i < 2; i++) {
                    Entity spider = EntityType.SPIDER.spawn(
                        world,
                        spawnPositions[3].add(i == 0 ? 2 : -2, 0, 0),
                        SpawnReason.EVENT
                    );
                    if (spider != null) spawnedMobs.add(spider.getUuid());
                }
            }
        }
    }

    /**
     * The Colosseum: Boss rush - 3 champions sequential
     */
    private static void spawnColosseumChampion(ServerWorld world, BlockPos centerPos, int phase, List<UUID> spawnedMobs) {
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_COLOSSEUM, centerPos);

        if (phase >= 3) return; // Only 3 champions

        // Spawn different champion type for each phase
        ChampionType[] championTypes = {ChampionType.BLIGHTED_ZOMBIE, ChampionType.CURSED_SKELETON, ChampionType.BROODMOTHER_SPIDER};
        EntityType<?>[] entityTypes = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER};

        Entity championEntity = entityTypes[phase].spawn(world, spawnPositions[phase], SpawnReason.EVENT);
        if (championEntity instanceof MobEntity champion) {
            ChampionManager.makeChampion(champion, championTypes[phase], world);
            spawnedMobs.add(champion.getUuid());
        }
    }

    /**
     * The Abyss: Titan boss (enhanced stats beyond normal titans)
     */
    private static void spawnAbyssTitan(ServerWorld world, BlockPos centerPos, List<UUID> spawnedMobs) {
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_ABYSS, centerPos);

        // Spawn titan boss
        EntityType<?> titanType = world.random.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
        Entity entity = titanType.spawn(world, spawnPositions[0], SpawnReason.EVENT);

        if (entity instanceof MobEntity titan) {
            // Custom titan name
            titan.setCustomName(Text.literal("§4§lVoid Titan"));
            titan.setCustomNameVisible(true);

            // Massive health (15x base)
            if (titan.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
                double baseHealth = titan.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
                double titanHealth = baseHealth * 15.0;
                titan.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(titanHealth);
                titan.setHealth((float) titanHealth);
            }

            // Increased damage (4x)
            if (titan.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
                double baseDamage = titan.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();
                titan.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(baseDamage * 4.0);
            }

            // Netherite equipment
            titan.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            titan.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
            titan.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
            titan.equipStack(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            titan.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));

            // Special effects
            titan.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));
            titan.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, Integer.MAX_VALUE, 2, false, false));
            titan.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, Integer.MAX_VALUE, 2, false, false));
            titan.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, Integer.MAX_VALUE, 1, false, false));

            titan.setPersistent();
            spawnedMobs.add(titan.getUuid());

            GoingTheDistance.LOGGER.info("Spawned Void Titan for The Abyss encounter!");
        }
    }

    /**
     * Spawns support champions for The Abyss encounter (called periodically).
     */
    public static List<UUID> spawnAbyssSupport(ServerWorld world, BlockPos centerPos) {
        List<UUID> spawnedMobs = new ArrayList<>();
        BlockPos[] spawnPositions = GauntletStructure.getSpawnPositions(GauntletType.THE_ABYSS, centerPos);

        // Spawn 2 champions as support
        for (int i = 1; i <= 2; i++) {
            Entity championEntity = (i == 1 ? EntityType.ZOMBIE : EntityType.SKELETON)
                .spawn(world, spawnPositions[i], SpawnReason.EVENT);
            if (championEntity instanceof MobEntity champion) {
                ChampionType type = i == 1 ? ChampionType.BLIGHTED_ZOMBIE : ChampionType.CURSED_SKELETON;
                ChampionManager.makeChampion(champion, type, world);
                spawnedMobs.add(champion.getUuid());
            }
        }

        return spawnedMobs;
    }

    /**
     * Checks if encounter wave/phase is complete and advances if needed.
     * Returns true if entire encounter is finished.
     */
    public static boolean checkEncounterProgress(GauntletType type, GauntletData data,
                                                 ServerPlayerEntity player, ServerWorld world,
                                                 BlockPos centerPos) {
        // Check if all mobs are defeated
        if (!data.areAllMobsDefeated()) {
            return false;
        }

        // Handle progression based on encounter type
        switch (type) {
            case THE_APPROACH -> {
                // Single-phase encounter - completed
                return true;
            }
            case THE_CRUCIBLE -> {
                // 3-wave encounter
                if (data.getCurrentWave() < 3) {
                    // Start next wave after delay
                    player.sendMessage(
                        Text.literal("§eWave " + data.getCurrentWave() + " Complete! Next wave in 10 seconds..."),
                        false
                    );
                    data.incrementWave();

                    // Spawn next wave (will be handled by tick system)
                    return false;
                } else {
                    // All waves complete
                    return true;
                }
            }
            case THE_GAUNTLET -> {
                // 4-phase ambush corridor
                if (data.getCurrentPhase() < 3) {
                    player.sendMessage(
                        Text.literal("§eAmbush " + (data.getCurrentPhase() + 1) + " Defeated!"),
                        false
                    );
                    data.incrementPhase();
                    return false;
                } else {
                    // All ambushes + boss defeated
                    return true;
                }
            }
            case THE_COLOSSEUM -> {
                // 3-champion boss rush
                if (data.getCurrentPhase() < 2) {
                    // Give 30-second break between champions
                    player.sendMessage(
                        Text.literal("§eChampion Defeated! Next challenger in 30 seconds..."),
                        false
                    );

                    // Heal player partially between fights
                    player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 10.0f));

                    data.incrementPhase();
                    return false;
                } else {
                    // All champions defeated
                    return true;
                }
            }
            case THE_ABYSS -> {
                // Single titan boss - completed
                return true;
            }
        }

        return true;
    }

    /**
     * Gets total number of waves/phases for an encounter type.
     */
    public static int getTotalPhases(GauntletType type) {
        return switch (type) {
            case THE_APPROACH -> 1;
            case THE_CRUCIBLE -> 3;  // 3 waves
            case THE_GAUNTLET -> 4;  // 3 ambushes + 1 boss
            case THE_COLOSSEUM -> 3; // 3 champions
            case THE_ABYSS -> 1;     // 1 titan (but spawns support periodically)
        };
    }
}
