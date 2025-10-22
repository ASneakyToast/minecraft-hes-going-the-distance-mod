package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.retreat.DeathPenaltyHandler;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to render particle effects on empowered mobs.
 */
@Mixin(MobEntity.class)
public abstract class EmpoweredMobParticleMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void onMobTick(CallbackInfo ci) {
        MobEntity mob = (MobEntity) (Object) this;

        if (mob.getWorld() instanceof ServerWorld world) {
            DeathPenaltyHandler handler = GoingTheDistance.getDeathPenaltyHandler();
            if (handler != null && world.getTime() % 10 == 0) {
                handler.spawnEmpoweredMobParticles(mob, world);
            }
        }
    }
}
