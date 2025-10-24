package net.joellithgow.distance.mixin;

import net.joellithgow.distance.voidtouched.VoidTouchedManager;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to prevent void-touched mobs from burning in sunlight.
 * Intercepts the burning check for all mob entities.
 */
@Mixin(MobEntity.class)
public class VoidTouchedSunlightMixin {

    /**
     * Prevents void-touched mobs from burning in sunlight.
     * Cancels the burning check if mob is marked as void-touched.
     */
    @Inject(method = "isAffectedByDaylight", at = @At("HEAD"), cancellable = true)
    private void preventVoidTouchedBurning(CallbackInfoReturnable<Boolean> cir) {
        MobEntity mob = (MobEntity) (Object) this;

        // If mob is void-touched, it's immune to daylight
        if (VoidTouchedManager.isVoidTouched(mob)) {
            cir.setReturnValue(false); // Not affected by daylight
        }
    }
}
