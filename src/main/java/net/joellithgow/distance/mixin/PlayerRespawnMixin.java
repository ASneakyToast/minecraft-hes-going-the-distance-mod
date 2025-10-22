package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.retreat.DeathPenaltyHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to apply respawn debuffs for extreme distance deaths.
 */
@Mixin(ServerPlayerEntity.class)
public abstract class PlayerRespawnMixin {

    @Inject(method = "onSpawn", at = @At("TAIL"))
    private void onPlayerRespawn(CallbackInfo ci) {
        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;

        // Apply respawn debuff if died at extreme distance
        DeathPenaltyHandler handler = GoingTheDistance.getDeathPenaltyHandler();
        if (handler != null) {
            handler.applyRespawnDebuff(player);
        }
    }
}
