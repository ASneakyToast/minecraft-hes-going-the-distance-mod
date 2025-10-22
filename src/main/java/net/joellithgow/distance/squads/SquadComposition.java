package net.joellithgow.distance.squads;

import net.minecraft.entity.EntityType;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Defines a squad composition with mob types and tactical positioning.
 * Squads spawn as coordinated groups with formation-based placement.
 */
public class SquadComposition {
    private final String name;
    private final List<SquadMember> members;
    private final double minDistance;

    private SquadComposition(String name, List<SquadMember> members, double minDistance) {
        this.name = name;
        this.members = members;
        this.minDistance = minDistance;
    }

    public String getName() {
        return name;
    }

    public List<SquadMember> getMembers() {
        return members;
    }

    public double getMinDistance() {
        return minDistance;
    }

    /**
     * Represents a single squad member with entity type and relative position.
     */
    public static class SquadMember {
        private final EntityType<?> entityType;
        private final Vec3d relativePosition;
        private final boolean isLeader;

        public SquadMember(EntityType<?> entityType, Vec3d relativePosition, boolean isLeader) {
            this.entityType = entityType;
            this.relativePosition = relativePosition;
            this.isLeader = isLeader;
        }

        public EntityType<?> getEntityType() {
            return entityType;
        }

        public Vec3d getRelativePosition() {
            return relativePosition;
        }

        public boolean isLeader() {
            return isLeader;
        }
    }

    /**
     * Creates all predefined squad compositions.
     * Returns list sorted by minimum distance requirement.
     */
    public static List<SquadComposition> createAllSquads() {
        List<SquadComposition> squads = new ArrayList<>();

        // 1000-1999 blocks: Zombie Tanks only (no formation, fallback to individual)
        squads.add(createZombieTankSquad());

        // 2000-2999 blocks: Skeleton Archers + Zombie Tanks
        squads.add(createArcherTankSquad());

        // 3000-4999 blocks: Creeper Bombers + Spider Rushers
        squads.add(createBomberRusherSquad());

        // 3000-4999 blocks: Alternative formation
        squads.add(createMixedAssaultSquad());

        // 5000+ blocks: Enderman Teleport Squad
        squads.add(createEndermanSquad());

        return squads;
    }

    /**
     * Zombie Tank Squad - 3-4 zombies in tight formation
     * 1000+ blocks minimum
     */
    private static SquadComposition createZombieTankSquad() {
        List<SquadMember> members = new ArrayList<>();

        // Leader zombie in front
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(0, 0, 0), true));

        // Flanking zombies on sides
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(-3, 0, 1), false));
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(3, 0, 1), false));

        // Rear zombie
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(0, 0, -2), false));

        return new SquadComposition("Zombie Tanks", members, 1000.0);
    }

    /**
     * Skeleton Archers + Zombie Tanks - Tactical formation with ranged support
     * 2000+ blocks minimum
     */
    private static SquadComposition createArcherTankSquad() {
        List<SquadMember> members = new ArrayList<>();

        // Front line: 3 zombie tanks
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(0, 0, 3), true)); // Leader
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(-3, 0, 3), false));
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(3, 0, 3), false));

        // Back line: 2-3 skeleton archers (8 blocks behind front line)
        members.add(new SquadMember(EntityType.SKELETON, new Vec3d(-2, 0, -5), false));
        members.add(new SquadMember(EntityType.SKELETON, new Vec3d(2, 0, -5), false));
        members.add(new SquadMember(EntityType.SKELETON, new Vec3d(0, 0, -6), false));

        return new SquadComposition("Archer-Tank Formation", members, 2000.0);
    }

    /**
     * Creeper Bombers + Spider Rushers - Explosive assault with fast flankers
     * 3000+ blocks minimum
     */
    private static SquadComposition createBomberRusherSquad() {
        List<SquadMember> members = new ArrayList<>();

        // Center: 1-2 creepers
        members.add(new SquadMember(EntityType.CREEPER, new Vec3d(0, 0, 0), true)); // Leader
        members.add(new SquadMember(EntityType.CREEPER, new Vec3d(-2, 0, -1), false));

        // Flankers: 3-4 spiders spread out
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(-5, 0, 2), false));
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(5, 0, 2), false));
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(-4, 0, -3), false));
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(4, 0, -3), false));

        return new SquadComposition("Bomber-Rusher Swarm", members, 3000.0);
    }

    /**
     * Mixed Assault - One of each type in balanced formation
     * 3000+ blocks minimum
     */
    private static SquadComposition createMixedAssaultSquad() {
        List<SquadMember> members = new ArrayList<>();

        // Front: Zombie tank
        members.add(new SquadMember(EntityType.ZOMBIE, new Vec3d(0, 0, 3), true)); // Leader

        // Flanks: Spiders
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(-4, 0, 1), false));
        members.add(new SquadMember(EntityType.SPIDER, new Vec3d(4, 0, 1), false));

        // Mid: Creeper
        members.add(new SquadMember(EntityType.CREEPER, new Vec3d(0, 0, -1), false));

        // Back: Skeleton archer
        members.add(new SquadMember(EntityType.SKELETON, new Vec3d(0, 0, -5), false));

        return new SquadComposition("Mixed Assault", members, 3000.0);
    }

    /**
     * Enderman Teleport Squad - Coordinated endermen group
     * 5000+ blocks minimum
     */
    private static SquadComposition createEndermanSquad() {
        List<SquadMember> members = new ArrayList<>();

        // Triangle formation - allows for coordinated teleportation
        members.add(new SquadMember(EntityType.ENDERMAN, new Vec3d(0, 0, 4), true)); // Leader
        members.add(new SquadMember(EntityType.ENDERMAN, new Vec3d(-4, 0, 0), false));
        members.add(new SquadMember(EntityType.ENDERMAN, new Vec3d(4, 0, 0), false));

        return new SquadComposition("Teleport Squad", members, 5000.0);
    }
}
