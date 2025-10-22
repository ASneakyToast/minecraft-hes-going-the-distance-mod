package net.joellithgow.distance.squads;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages squad spawning, tracking, and formation bonuses.
 * Handles tactical mob group coordination and buff application.
 */
public class SquadManager {
    private static final List<SquadComposition> ALL_SQUADS = SquadComposition.createAllSquads();

    // Data attachment type for squad membership
    public static final AttachmentType<SquadMemberComponent> SQUAD_MEMBER = AttachmentRegistry.<SquadMemberComponent>builder()
        .persistent(SquadMemberComponent.CODEC)
        .buildAndRegister(Identifier.of(GoingTheDistance.MOD_ID, "squad_member"));

    // Squad configuration constants
    private static final double SQUAD_BONUS_RANGE = 10.0; // Blocks
    private static final int BONUS_DURATION_TICKS = 600; // 30 seconds
    private static final int BONUS_CHECK_INTERVAL = 100; // Every 5 seconds
    private static final double LEADER_GLOWING_DURATION = 100; // 5 seconds

    /**
     * Attempts to spawn a squad at the given location.
     * Returns true if a squad was spawned, false if individual mob should spawn instead.
     *
     * @param world The server world
     * @param centerPos The center position for squad spawning
     * @param distanceFromSpawn Distance from world spawn
     * @param squadSpawnChance Probability of spawning squad vs individual mob (0.0-1.0)
     * @return true if squad was spawned
     */
    public static boolean trySpawnSquad(ServerWorld world, BlockPos centerPos, double distanceFromSpawn, double squadSpawnChance) {
        // Check if we should spawn a squad
        if (world.random.nextFloat() > squadSpawnChance) {
            return false;
        }

        // Select appropriate squad based on distance
        SquadComposition selectedSquad = selectSquadForDistance(distanceFromSpawn, world.random);

        if (selectedSquad == null) {
            return false;
        }

        // Generate unique squad ID
        UUID squadId = UUID.randomUUID();
        List<UUID> memberUuids = new ArrayList<>();

        GoingTheDistance.LOGGER.debug("Spawning squad '{}' at distance {} blocks", selectedSquad.getName(), (int) distanceFromSpawn);

        // Spawn all squad members
        List<MobEntity> spawnedMembers = new ArrayList<>();

        for (SquadComposition.SquadMember memberConfig : selectedSquad.getMembers()) {
            // Calculate spawn position relative to center
            Vec3d relativePos = memberConfig.getRelativePosition();
            int x = centerPos.getX() + (int) relativePos.x;
            int z = centerPos.getZ() + (int) relativePos.z;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            // Spawn the mob
            Entity entity = memberConfig.getEntityType().spawn(world, spawnPos, SpawnReason.NATURAL);

            if (entity instanceof MobEntity mob) {
                spawnedMembers.add(mob);
                memberUuids.add(mob.getUuid());

                // Mark as leader with glowing effect
                if (memberConfig.isLeader()) {
                    mob.addStatusEffect(new StatusEffectInstance(
                        StatusEffects.GLOWING,
                        (int) LEADER_GLOWING_DURATION,
                        0,
                        false,
                        false
                    ));

                    GoingTheDistance.LOGGER.debug("Squad leader spawned: {}", mob.getType().getName().getString());
                }
            }
        }

        // Attach squad component to all spawned members
        for (MobEntity mob : spawnedMembers) {
            boolean isLeader = mob.hasStatusEffect(StatusEffects.GLOWING);
            SquadMemberComponent component = new SquadMemberComponent(
                squadId,
                selectedSquad.getName(),
                memberUuids,
                isLeader
            );

            mob.setAttached(SQUAD_MEMBER, component);
        }

        GoingTheDistance.LOGGER.info("Squad '{}' spawned with {} members at ({}, {}, {})",
            selectedSquad.getName(),
            spawnedMembers.size(),
            centerPos.getX(),
            centerPos.getY(),
            centerPos.getZ()
        );

        return true;
    }

    /**
     * Selects an appropriate squad composition based on distance from spawn.
     * Uses weighted random selection for variety.
     *
     * @param distanceFromSpawn Distance from world spawn
     * @param random Random instance for selection
     * @return Selected squad composition or null if no valid squads
     */
    private static SquadComposition selectSquadForDistance(double distanceFromSpawn, net.minecraft.util.math.random.Random random) {
        // Get all squads available at this distance
        List<SquadComposition> availableSquads = new ArrayList<>();

        for (SquadComposition squad : ALL_SQUADS) {
            if (distanceFromSpawn >= squad.getMinDistance()) {
                availableSquads.add(squad);
            }
        }

        if (availableSquads.isEmpty()) {
            return null;
        }

        // Weighted selection (later squads are rarer)
        // Early squads have higher weight to appear more frequently
        int totalWeight = 0;
        for (int i = 0; i < availableSquads.size(); i++) {
            totalWeight += (availableSquads.size() - i);
        }

        int randomWeight = random.nextInt(totalWeight);
        int currentWeight = 0;

        for (int i = 0; i < availableSquads.size(); i++) {
            currentWeight += (availableSquads.size() - i);
            if (randomWeight < currentWeight) {
                return availableSquads.get(i);
            }
        }

        // Fallback to last squad
        return availableSquads.get(availableSquads.size() - 1);
    }

    /**
     * Applies formation bonuses to a squad member if nearby squadmates are present.
     * Called periodically from tick event.
     *
     * @param mob The mob to check and buff
     * @param tickCount Current world tick count for interval checking
     * @param bonusStrength Strength level for status effects (0 or 1)
     */
    public static void applySquadBonuses(MobEntity mob, long tickCount, int bonusStrength) {
        // Only check every BONUS_CHECK_INTERVAL ticks
        if (tickCount % BONUS_CHECK_INTERVAL != 0) {
            return;
        }

        // Check if mob has squad component
        SquadMemberComponent component = getSquadComponent(mob);
        if (component == null) {
            return;
        }

        // Count nearby squad members
        int nearbyMembers = component.countNearbySquadMembers(mob, SQUAD_BONUS_RANGE);

        // Apply bonuses if at least 2 squad members are nearby (including self)
        if (nearbyMembers >= 2) {
            // Apply Strength buff
            mob.addStatusEffect(new StatusEffectInstance(
                StatusEffects.STRENGTH,
                BONUS_DURATION_TICKS,
                bonusStrength,
                false,
                false
            ));

            // Apply Resistance buff
            mob.addStatusEffect(new StatusEffectInstance(
                StatusEffects.RESISTANCE,
                BONUS_DURATION_TICKS,
                bonusStrength,
                false,
                false
            ));

            // Spawn subtle particle effect to indicate buffed state
            if (mob.getWorld() instanceof ServerWorld serverWorld) {
                serverWorld.spawnParticles(
                    ParticleTypes.ENCHANTED_HIT,
                    mob.getX(),
                    mob.getY() + mob.getHeight() / 2,
                    mob.getZ(),
                    2,
                    0.3, 0.3, 0.3,
                    0.0
                );
            }
        }
    }

    /**
     * Retrieves the squad component attached to an entity.
     *
     * @param entity The entity to check
     * @return SquadMemberComponent or null if not a squad member
     */
    public static SquadMemberComponent getSquadComponent(Entity entity) {
        return entity.getAttached(SQUAD_MEMBER);
    }

    /**
     * Checks if an entity is a squad member.
     *
     * @param entity The entity to check
     * @return true if entity is part of a squad
     */
    public static boolean isSquadMember(Entity entity) {
        return getSquadComponent(entity) != null;
    }
}
