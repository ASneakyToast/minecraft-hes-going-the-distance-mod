package net.joellithgow.distance.champions;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.CaveSpiderEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Handles unique abilities for champion mobs.
 * Called during tick events to process champion-specific mechanics.
 */
public class ChampionAbilityHandler {
    /**
     * Processes champion abilities for a mob.
     * Should be called every tick for champions.
     *
     * @param mob The champion mob
     * @param world The server world
     */
    public static void processAbilities(MobEntity mob, ServerWorld world) {
        ChampionComponent component = ChampionManager.getChampionComponent(mob);
        if (component == null) {
            return;
        }

        long currentTime = world.getTime();

        // Spawn continuous particle trail
        spawnParticleTrail(mob, component.championType(), world);

        // Get target player
        LivingEntity target = mob.getTarget();
        if (!(target instanceof PlayerEntity player)) {
            return;
        }

        // Process ability based on champion type
        switch (component.championType()) {
            case BLIGHTED_ZOMBIE -> processBlightedZombieAbility(mob, player, component, currentTime, world);
            case CURSED_SKELETON -> processCursedSkeletonAbility(mob, player, component, currentTime, world);
            case VOLATILE_CREEPER -> processVolatileCreeperAbility(mob, player, component, currentTime, world);
            case BROODMOTHER_SPIDER -> processBroodmotherAbility(mob, player, component, currentTime, world);
            case VOID_REAVER_ENDERMAN -> processVoidReaverAbility(mob, player, component, currentTime, world);
        }
    }

    /**
     * Spawns particle trail around champion.
     */
    private static void spawnParticleTrail(MobEntity mob, ChampionType championType, ServerWorld world) {
        // Spawn particles around champion (every tick but with randomness)
        if (world.random.nextFloat() < 0.3f) {
            world.spawnParticles(
                championType.getParticleEffect(),
                mob.getX() + (world.random.nextDouble() - 0.5) * mob.getWidth(),
                mob.getY() + world.random.nextDouble() * mob.getHeight(),
                mob.getZ() + (world.random.nextDouble() - 0.5) * mob.getWidth(),
                1,
                0.1, 0.1, 0.1,
                0.02
            );
        }
    }

    /**
     * Blighted Brute: Leap attack and Wither infliction
     */
    private static void processBlightedZombieAbility(MobEntity mob, PlayerEntity player,
                                                     ChampionComponent component, long currentTime, ServerWorld world) {
        // Check if we can leap attack
        if (!component.canLeapAttack(currentTime)) {
            return;
        }

        // Check if close enough to player (within 6 blocks)
        double distance = mob.distanceTo(player);
        if (distance > 6.0 || distance < 2.0) {
            return;
        }

        // Perform leap attack
        Vec3d direction = player.getPos().subtract(mob.getPos()).normalize();
        Vec3d velocity = new Vec3d(direction.x * 0.8, 0.5, direction.z * 0.8);
        mob.setVelocity(velocity);
        mob.velocityModified = true;

        // Update component
        mob.setAttached(ChampionManager.CHAMPION_DATA, component.withLastLeapAttack(currentTime));

        // Particle effect
        world.spawnParticles(
            ParticleTypes.LARGE_SMOKE,
            mob.getX(), mob.getY(), mob.getZ(),
            10,
            0.3, 0.3, 0.3,
            0.1
        );

        // Sound effect
        world.playSound(null, mob.getBlockPos(), SoundEvents.ENTITY_RAVAGER_ATTACK, SoundCategory.HOSTILE, 1.0f, 1.2f);

        GoingTheDistance.LOGGER.debug("Blighted Brute performed leap attack!");
    }

    /**
     * Cursed Archer: Explosive arrows (handled in mixin)
     * This method is for future expansion
     */
    private static void processCursedSkeletonAbility(MobEntity mob, PlayerEntity player,
                                                     ChampionComponent component, long currentTime, ServerWorld world) {
        // Arrow explosion and slowness are handled in ProjectileHitMixin
        // This method reserved for future abilities
    }

    /**
     * Volatile Bomber: Enhanced explosion (handled in mixin)
     * Movement speed already applied in ChampionManager
     */
    private static void processVolatileCreeperAbility(MobEntity mob, PlayerEntity player,
                                                      ChampionComponent component, long currentTime, ServerWorld world) {
        // Explosion enhancement handled in CreeperExplosionMixin
        // Movement speed already applied
    }

    /**
     * Broodmother: Spawn cave spiders and shoot webs
     */
    private static void processBroodmotherAbility(MobEntity mob, PlayerEntity player,
                                                  ChampionComponent component, long currentTime, ServerWorld world) {
        // Web shooting ability
        if (component.canWebShot(currentTime)) {
            double distance = mob.distanceTo(player);
            if (distance <= 10.0 && mob.canSee(player)) {
                // Place cobweb at player's feet
                BlockPos playerFeetPos = player.getBlockPos();
                if (world.getBlockState(playerFeetPos).isReplaceable()) {
                    world.setBlockState(playerFeetPos, Blocks.COBWEB.getDefaultState());

                    // Update component
                    mob.setAttached(ChampionManager.CHAMPION_DATA, component.withLastWebShot(currentTime));

                    // Visual effect
                    world.spawnParticles(
                        ParticleTypes.SQUID_INK,
                        playerFeetPos.getX() + 0.5,
                        playerFeetPos.getY() + 0.5,
                        playerFeetPos.getZ() + 0.5,
                        10,
                        0.3, 0.3, 0.3,
                        0.05
                    );

                    // Sound effect
                    world.playSound(null, playerFeetPos, SoundEvents.BLOCK_COBWEB_PLACE, SoundCategory.HOSTILE, 1.0f, 0.8f);

                    GoingTheDistance.LOGGER.debug("Broodmother shot web at player!");
                }
            }
        }
    }

    /**
     * Void Reaver: Teleport player randomly
     */
    private static void processVoidReaverAbility(MobEntity mob, PlayerEntity player,
                                                 ChampionComponent component, long currentTime, ServerWorld world) {
        // Check if we can teleport
        if (!component.canTeleportAttack(currentTime)) {
            return;
        }

        // Check if close enough (within 8 blocks)
        double distance = mob.distanceTo(player);
        if (distance > 8.0) {
            return;
        }

        // Random teleport location within 15 blocks
        double angle = world.random.nextDouble() * 2 * Math.PI;
        double teleportDistance = 5.0 + world.random.nextDouble() * 10.0;
        double offsetX = Math.cos(angle) * teleportDistance;
        double offsetZ = Math.sin(angle) * teleportDistance;

        Vec3d currentPos = player.getPos();
        BlockPos newPos = BlockPos.ofFloored(
            currentPos.x + offsetX,
            currentPos.y,
            currentPos.z + offsetZ
        );

        // Find safe ground level
        newPos = world.getTopPosition(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, newPos);

        // Teleport player (1.21.4 API)
        player.teleport(world, newPos.getX() + 0.5, newPos.getY(), newPos.getZ() + 0.5,
            java.util.Set.of(), player.getYaw(), player.getPitch(), false);

        // Leave wither rose at departure location
        BlockPos departurePos = BlockPos.ofFloored(currentPos);
        if (world.getBlockState(departurePos).isReplaceable()) {
            world.setBlockState(departurePos, Blocks.WITHER_ROSE.getDefaultState());
        }

        // Apply levitation
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 40, 0)); // 2 seconds

        // Update component
        mob.setAttached(ChampionManager.CHAMPION_DATA, component.withLastTeleportAttack(currentTime));

        // Visual effects at both locations
        world.spawnParticles(
            ParticleTypes.END_ROD,
            currentPos.x, currentPos.y + 1, currentPos.z,
            20,
            0.5, 1.0, 0.5,
            0.1
        );

        world.spawnParticles(
            ParticleTypes.END_ROD,
            newPos.getX() + 0.5, newPos.getY() + 1, newPos.getZ() + 0.5,
            20,
            0.5, 1.0, 0.5,
            0.1
        );

        // Sound effects
        world.playSound(null, departurePos, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1.0f, 1.0f);
        world.playSound(null, newPos, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1.0f, 1.0f);

        GoingTheDistance.LOGGER.debug("Void Reaver teleported player!");
    }

    /**
     * Called when a champion damages a player to apply special effects.
     */
    public static void onChampionAttack(MobEntity mob, LivingEntity target, ChampionComponent component) {
        if (!(target instanceof PlayerEntity player)) {
            return;
        }

        // Apply status effects based on champion type
        switch (component.championType()) {
            case BLIGHTED_ZOMBIE -> {
                // Inflict Wither I for 5 seconds
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 100, 0));
            }
            case CURSED_SKELETON -> {
                // Inflict Slowness II for 3 seconds
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 1));
            }
            case BROODMOTHER_SPIDER -> {
                // Inflict Poison II for 5 seconds
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 100, 1));

                // 10% chance to spawn cave spiders
                if (mob.getWorld().random.nextFloat() < 0.1f && mob.getWorld() instanceof ServerWorld world) {
                    spawnCaveSpiders(mob, world);
                }
            }
            case VOID_REAVER_ENDERMAN -> {
                // Levitation already applied in ability handler
                // Additional effect: Blindness
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 40, 0));
            }
        }
    }

    /**
     * Spawns 1-2 cave spiders near the broodmother.
     */
    private static void spawnCaveSpiders(MobEntity mob, ServerWorld world) {
        int count = 1 + world.random.nextInt(2); // 1-2 spiders

        for (int i = 0; i < count; i++) {
            // Random offset around broodmother
            double offsetX = (world.random.nextDouble() - 0.5) * 3;
            double offsetZ = (world.random.nextDouble() - 0.5) * 3;

            BlockPos spawnPos = mob.getBlockPos().add((int) offsetX, 0, (int) offsetZ);

            // Spawn cave spider (1.21.4 API)
            CaveSpiderEntity caveSpider = EntityType.CAVE_SPIDER.create(world, SpawnReason.MOB_SUMMONED);
            if (caveSpider != null) {
                caveSpider.refreshPositionAndAngles(
                    spawnPos.getX() + 0.5,
                    spawnPos.getY(),
                    spawnPos.getZ() + 0.5,
                    world.random.nextFloat() * 360,
                    0
                );
                world.spawnEntity(caveSpider);

                // Particle effect
                world.spawnParticles(
                    ParticleTypes.SQUID_INK,
                    caveSpider.getX(), caveSpider.getY() + 0.5, caveSpider.getZ(),
                    5,
                    0.2, 0.2, 0.2,
                    0.02
                );

                GoingTheDistance.LOGGER.debug("Broodmother spawned cave spider!");
            }
        }

        // Sound effect
        world.playSound(null, mob.getBlockPos(), SoundEvents.ENTITY_SPIDER_AMBIENT, SoundCategory.HOSTILE, 1.0f, 1.5f);
    }

    /**
     * Called when a champion dies to create special death effects.
     */
    public static void onChampionDeath(MobEntity mob, ChampionComponent component, ServerWorld world) {
        BlockPos pos = mob.getBlockPos();

        // Large particle explosion
        world.spawnParticles(
            component.championType().getParticleEffect(),
            pos.getX() + 0.5,
            pos.getY() + 1.0,
            pos.getZ() + 0.5,
            80,
            1.0, 1.0, 1.0,
            0.2
        );

        // Flash effect
        world.spawnParticles(
            ParticleTypes.EXPLOSION_EMITTER,
            pos.getX() + 0.5,
            pos.getY() + 1.0,
            pos.getZ() + 0.5,
            1,
            0, 0, 0,
            0
        );

        // Death sound
        world.playSound(
            null,
            pos,
            SoundEvents.ENTITY_WITHER_DEATH,
            SoundCategory.HOSTILE,
            1.0f,
            1.5f
        );

        GoingTheDistance.LOGGER.info("Champion '{}' has been slain!", component.championType().getDisplayName());
    }
}
