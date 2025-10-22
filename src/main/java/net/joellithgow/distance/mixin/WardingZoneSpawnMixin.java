package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to reduce mob spawning in Warding Totem zones.
 * Cancels 80% of natural spawns within active warding zones.
 */
@Mixin(EntityType.class)
public class WardingZoneSpawnMixin {

    @Inject(
        method = "spawn(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/SpawnReason;)Lnet/minecraft/entity/Entity;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void onMobSpawn(ServerWorld world, BlockPos pos, SpawnReason reason,
                           CallbackInfoReturnable<?> cir) {
        // Only affect natural spawns
        if (reason != SpawnReason.NATURAL && reason != SpawnReason.CHUNK_GENERATION) {
            return;
        }

        // Check if merchants system is enabled
        if (!GoingTheDistance.getConfig().isMerchantsEnabled()) {
            return;
        }

        // Check if spawn position is in warding zone
        double spawnMultiplier = GoingTheDistance.getWardingTotemHandler()
            .getSpawnMultiplier(pos);

        // If in warding zone (multiplier = 0.2), cancel 80% of spawns
        if (spawnMultiplier < 1.0) {
            if (world.getRandom().nextDouble() > spawnMultiplier) {
                cir.setReturnValue(null); // Cancel spawn
            }
        }
    }
}
