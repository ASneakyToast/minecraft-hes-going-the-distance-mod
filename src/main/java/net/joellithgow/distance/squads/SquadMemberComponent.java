package net.joellithgow.distance.squads;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Uuids;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Data component attached to squad members to track squad membership.
 * Uses Fabric's data attachment API for persistent squad tracking.
 */
public class SquadMemberComponent {
    public static final Codec<SquadMemberComponent> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Uuids.CODEC.fieldOf("squadId").forGetter(SquadMemberComponent::getSquadId),
            Codec.STRING.fieldOf("squadName").forGetter(SquadMemberComponent::getSquadName),
            Uuids.CODEC.listOf().fieldOf("memberUuids").forGetter(SquadMemberComponent::getMemberUuids),
            Codec.BOOL.fieldOf("isLeader").forGetter(SquadMemberComponent::isLeader)
        ).apply(instance, SquadMemberComponent::new)
    );

    private final UUID squadId;
    private final String squadName;
    private final List<UUID> memberUuids;
    private final boolean isLeader;

    public SquadMemberComponent(UUID squadId, String squadName, List<UUID> memberUuids, boolean isLeader) {
        this.squadId = squadId;
        this.squadName = squadName;
        this.memberUuids = new ArrayList<>(memberUuids);
        this.isLeader = isLeader;
    }

    public UUID getSquadId() {
        return squadId;
    }

    public String getSquadName() {
        return squadName;
    }

    public List<UUID> getMemberUuids() {
        return memberUuids;
    }

    public boolean isLeader() {
        return isLeader;
    }

    /**
     * Counts how many squad members are alive and within range.
     *
     * @param entity The entity checking for nearby squadmates
     * @param range The detection range in blocks
     * @return Number of nearby squad members (including self)
     */
    public int countNearbySquadMembers(LivingEntity entity, double range) {
        if (entity.getWorld() == null) {
            return 0;
        }

        int count = 0;
        double rangeSq = range * range;

        for (Entity worldEntity : entity.getWorld().getOtherEntities(entity, entity.getBoundingBox().expand(range))) {
            if (worldEntity instanceof LivingEntity livingEntity) {
                // Check if this entity has squad component
                if (SquadManager.getSquadComponent(livingEntity) instanceof SquadMemberComponent otherComponent) {
                    // Check if same squad
                    if (otherComponent.getSquadId().equals(this.squadId)) {
                        // Check distance (squared to avoid sqrt)
                        double distSq = entity.squaredDistanceTo(livingEntity);
                        if (distSq <= rangeSq) {
                            count++;
                        }
                    }
                }
            }
        }

        // Include self
        return count + 1;
    }
}
