package net.joellithgow.distance.mixin;

import net.joellithgow.distance.champions.ChampionComponent;
import net.joellithgow.distance.champions.ChampionManager;
import net.joellithgow.distance.champions.ChampionType;
import net.minecraft.block.Blocks;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mixin to enhance Volatile Bomber creeper explosions.
 */
@Mixin(CreeperEntity.class)
public abstract class CreeperExplosionMixin {
    @Shadow
    public abstract void explode();

    /**
     * Increases explosion power for Volatile Bomber champions.
     */
    @ModifyVariable(
        method = "explode",
        at = @At("STORE"),
        ordinal = 0
    )
    private float modifyExplosionPower(float originalPower) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        ChampionComponent component = ChampionManager.getChampionComponent(creeper);

        if (component != null && component.championType() == ChampionType.VOLATILE_CREEPER) {
            // 1.5x explosion radius and damage
            return originalPower * 1.5f;
        }

        return originalPower;
    }

    /**
     * Leaves fire after Volatile Bomber explosion.
     */
    @ModifyVariable(
        method = "explode",
        at = @At("TAIL")
    )
    private void createFireAfterExplosion(float power) {
        CreeperEntity creeper = (CreeperEntity) (Object) this;
        ChampionComponent component = ChampionManager.getChampionComponent(creeper);

        if (component != null && component.championType() == ChampionType.VOLATILE_CREEPER) {
            if (creeper.getWorld() instanceof ServerWorld world) {
                BlockPos center = creeper.getBlockPos();

                // Create fire in 5-block radius
                for (int x = -5; x <= 5; x++) {
                    for (int z = -5; z <= 5; z++) {
                        if (world.random.nextFloat() < 0.3f) {
                            BlockPos firePos = center.add(x, 0, z);

                            // Find surface
                            while (world.getBlockState(firePos).isAir() && firePos.getY() > world.getBottomY()) {
                                firePos = firePos.down();
                            }
                            firePos = firePos.up();

                            // Place fire if air
                            if (world.getBlockState(firePos).isAir()) {
                                world.setBlockState(firePos, Blocks.FIRE.getDefaultState());
                            }
                        }
                    }
                }
            }
        }
    }
}
