package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.retreat.DeathPenaltyHandler;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Mixin to override death item drop behavior with distance-based scattering.
 */
@Mixin(ServerPlayerEntity.class)
public abstract class PlayerDeathItemDropMixin {

    @Inject(method = "onDeath", at = @At("HEAD"))
    private void onPlayerDeath(DamageSource damageSource, CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        BlockPos deathPos = player.getBlockPos();
        BlockPos spawnPos = player.getServerWorld().getSpawnPos();

        // Calculate distance from spawn
        double distanceFromSpawn = Math.sqrt(
            Math.pow(deathPos.getX() - spawnPos.getX(), 2) +
            Math.pow(deathPos.getZ() - spawnPos.getZ(), 2)
        );

        // Process death penalties through handler
        DeathPenaltyHandler handler = GoingTheDistance.getDeathPenaltyHandler();
        if (handler != null) {
            List<ItemStack> itemsToScatter = handler.processPlayerDeath(player, deathPos, distanceFromSpawn);

            // Note: Actual item scattering is handled by the DeathPenaltyHandler
            // This mixin just triggers the processing
            // The vanilla drop behavior will be modified by the handler's return value
        }
    }
}
