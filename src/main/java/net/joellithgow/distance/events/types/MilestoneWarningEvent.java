package net.joellithgow.distance.events.types;

import net.joellithgow.distance.events.DistanceEvent;
import net.joellithgow.distance.events.PlayerEventData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;

/**
 * Warning system that triggers at specific distance milestones.
 * Provides escalating warnings with visual/audio effects and mob spawns.
 */
public class MilestoneWarningEvent extends DistanceEvent {
    private final int milestoneDistance;
    private final String warningMessage;
    private final MilestoneType type;

    private enum MilestoneType {
        WARNING_1000,
        WARNING_2000,
        WARNING_3000,
        WARNING_5000,
        WARNING_8000
    }

    private MilestoneWarningEvent(int distance, String message, MilestoneType type) {
        super("milestone_" + distance, true, 0); // One-time event, no cooldown
        this.milestoneDistance = distance;
        this.warningMessage = message;
        this.type = type;
    }

    /**
     * Create all milestone warning events.
     */
    public static MilestoneWarningEvent[] createAll() {
        return new MilestoneWarningEvent[] {
            new MilestoneWarningEvent(1000, "The air grows heavy...", MilestoneType.WARNING_1000),
            new MilestoneWarningEvent(2000, "You feel watched...", MilestoneType.WARNING_2000),
            new MilestoneWarningEvent(3000, "The ground trembles...", MilestoneType.WARNING_3000),
            new MilestoneWarningEvent(5000, "You have ventured too far...", MilestoneType.WARNING_5000),
            new MilestoneWarningEvent(8000, "A TITAN AWAKENS", MilestoneType.WARNING_8000)
        };
    }

    @Override
    public boolean shouldTrigger(ServerPlayerEntity player, double distanceFromSpawn, PlayerEventData eventData) {
        // Trigger when player first crosses this distance threshold
        return distanceFromSpawn >= milestoneDistance &&
               eventData.getMaxDistanceReached() >= milestoneDistance;
    }

    @Override
    public void execute(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn, PlayerEventData eventData) {
        BlockPos playerPos = player.getBlockPos();

        switch (type) {
            case WARNING_1000:
                // Subtle warning
                sendWarning(player, warningMessage, Formatting.GRAY);
                world.playSound(null, playerPos, SoundEvents.AMBIENT_CAVE.value(),
                    SoundCategory.AMBIENT, 1.0F, 0.8F);
                spawnParticles(world, playerPos, ParticleTypes.SMOKE, 20);
                break;

            case WARNING_2000:
                // Moderate warning with blindness and creeper
                sendWarning(player, warningMessage, Formatting.YELLOW);
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 60, 0));
                world.playSound(null, playerPos, SoundEvents.ENTITY_CREEPER_PRIMED,
                    SoundCategory.HOSTILE, 1.0F, 0.7F);
                spawnCreeper(world, playerPos);
                spawnParticles(world, playerPos, ParticleTypes.LARGE_SMOKE, 30);
                break;

            case WARNING_3000:
                // Strong warning with skeleton army
                sendWarning(player, warningMessage, Formatting.GOLD);
                world.playSound(null, playerPos, SoundEvents.ENTITY_WITHER_AMBIENT,
                    SoundCategory.HOSTILE, 1.0F, 0.5F);
                spawnSkeletonHorde(world, playerPos, 5);
                spawnParticles(world, playerPos, ParticleTypes.SOUL_FIRE_FLAME, 50);
                break;

            case WARNING_5000:
                // Severe warning with large mob wave
                sendWarning(player, warningMessage, Formatting.RED);
                world.playSound(null, playerPos, SoundEvents.ENTITY_ENDER_DRAGON_GROWL,
                    SoundCategory.HOSTILE, 1.5F, 0.6F);
                spawnMobWave(world, playerPos, 8);
                spawnParticles(world, playerPos, ParticleTypes.SQUID_INK, 100);
                // Screen shake effect via levitation
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 10, 1));
                break;

            case WARNING_8000:
                // Ultimate warning with titan boss and lightning
                sendWarning(player, warningMessage, Formatting.DARK_RED, true);
                world.playSound(null, playerPos, SoundEvents.ENTITY_WITHER_SPAWN,
                    SoundCategory.HOSTILE, 2.0F, 0.5F);

                // Lightning strikes around player
                for (int i = 0; i < 5; i++) {
                    BlockPos strikePos = playerPos.add(
                        world.getRandom().nextInt(20) - 10,
                        0,
                        world.getRandom().nextInt(20) - 10
                    );
                    world.addFireworkParticle(strikePos.getX(), strikePos.getY(), strikePos.getZ(),
                        0, 0, 0, null);
                }

                spawnParticles(world, playerPos, ParticleTypes.SOUL_FIRE_FLAME, 200);
                break;
        }
    }

    private void sendWarning(ServerPlayerEntity player, String message, Formatting color) {
        sendWarning(player, message, color, false);
    }

    private void sendWarning(ServerPlayerEntity player, String message, Formatting color, boolean bold) {
        net.minecraft.text.MutableText text = Text.literal(message).formatted(color);
        if (bold) {
            text = text.formatted(Formatting.BOLD);
        }
        player.sendMessage(text, true); // Show in action bar
    }

    private void spawnParticles(ServerWorld world, BlockPos center, net.minecraft.particle.ParticleEffect particleType, int count) {
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            double offsetX = (random.nextDouble() - 0.5) * 10;
            double offsetY = random.nextDouble() * 3;
            double offsetZ = (random.nextDouble() - 0.5) * 10;

            world.spawnParticles(particleType,
                center.getX() + offsetX,
                center.getY() + offsetY,
                center.getZ() + offsetZ,
                1, 0, 0, 0, 0.05);
        }
    }

    private void spawnCreeper(ServerWorld world, BlockPos playerPos) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return;

        Random random = world.getRandom();
        BlockPos spawnPos = playerPos.add(
            random.nextInt(10) - 5,
            0,
            random.nextInt(10) - 5
        );

        EntityType.CREEPER.spawn(world, spawnPos, SpawnReason.EVENT);
    }

    private void spawnSkeletonHorde(ServerWorld world, BlockPos playerPos, int count) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return;

        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            BlockPos spawnPos = playerPos.add(
                random.nextInt(20) - 10,
                0,
                random.nextInt(20) - 10
            );

            EntityType.SKELETON.spawn(world, spawnPos, SpawnReason.EVENT);
        }
    }

    private void spawnMobWave(ServerWorld world, BlockPos playerPos, int count) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) return;

        Random random = world.getRandom();
        EntityType<?>[] mobTypes = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER, EntityType.SPIDER};

        for (int i = 0; i < count; i++) {
            BlockPos spawnPos = playerPos.add(
                random.nextInt(30) - 15,
                0,
                random.nextInt(30) - 15
            );

            EntityType<?> mobType = mobTypes[random.nextInt(mobTypes.length)];
            mobType.spawn(world, spawnPos, SpawnReason.EVENT);
        }
    }
}
