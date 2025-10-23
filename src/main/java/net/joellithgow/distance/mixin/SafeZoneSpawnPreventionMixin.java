package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents hostile mob spawning in Safe Haven zones.
 *
 * Cancels natural spawns of hostile entities within safe zone radius.
 */
@Mixin(HostileEntity.class)
public class SafeZoneSpawnPreventionMixin {

    /**
     * Intercepts hostile mob spawn attempts to check if location is in a safe zone.
     */
    @Inject(
        method = "canSpawnInDark",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void preventSafeZoneSpawn(
        EntityType<? extends HostileEntity> type,
        ServerWorldAccess world,
        SpawnReason spawnReason,
        BlockPos pos,
        net.minecraft.util.math.random.Random random,
        CallbackInfoReturnable<Boolean> cir
    ) {
        // Only check natural spawns (not spawners, commands, or mod-spawned mobs)
        if (spawnReason != SpawnReason.NATURAL &&
            spawnReason != SpawnReason.CHUNK_GENERATION &&
            spawnReason != SpawnReason.PATROL) {
            return;
        }

        // Check if position is in a safe zone
        if (world instanceof ServerWorld serverWorld) {
            if (GoingTheDistance.getSafeHavenManager() != null) {
                if (GoingTheDistance.getSafeHavenManager().isInSafeZone(serverWorld, pos)) {
                    // Cancel spawn - safe zone protection
                    cir.setReturnValue(false);
                }
            }
        }
    }
}
