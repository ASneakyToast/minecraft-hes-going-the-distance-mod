package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.outposts.OutpostManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to reduce natural mob spawning within outpost safe zones.
 *
 * Applies a 90% spawn rate reduction within 60 blocks of an active outpost waystone.
 */
@Mixin(MobEntity.class)
public class OutpostSafeZoneSpawnMixin {

    @Inject(method = "canMobSpawn", at = @At("HEAD"), cancellable = true)
    private static void preventSpawnInOutpostSafeZone(
        EntityType<? extends MobEntity> type,
        ServerWorldAccess world,
        SpawnReason spawnReason,
        BlockPos pos,
        net.minecraft.util.math.random.Random random,
        CallbackInfoReturnable<Boolean> cir
    ) {
        // Only affect natural spawns
        if (spawnReason != SpawnReason.NATURAL && spawnReason != SpawnReason.CHUNK_GENERATION) {
            return;
        }

        // Check if outpost system is enabled
        if (!GoingTheDistance.getConfig().isOutpostsEnabled()) {
            return;
        }

        OutpostManager manager = GoingTheDistance.getOutpostManager();
        if (manager == null) {
            return;
        }

        // Get spawn multiplier for this position (0.1 in safe zones, 1.0 elsewhere)
        double spawnMultiplier = manager.getSafeZoneSpawnMultiplier(pos);

        // If in safe zone, apply 90% spawn reduction
        if (spawnMultiplier < 1.0) {
            // 10% chance to spawn (90% reduction)
            if (random.nextFloat() >= spawnMultiplier) {
                cir.setReturnValue(false);
            }
        }
    }
}
