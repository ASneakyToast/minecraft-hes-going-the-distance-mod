package net.joellithgow.distance.mixin;

import net.joellithgow.distance.benefactor.LoadoutPassiveEffects;
import net.joellithgow.distance.benefactor.LoadoutVisualEffects;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shows visual feedback when player takes reduced damage from loadout bonuses.
 * Note: Actual damage modification requires more complex implementation.
 */
@Mixin(LivingEntity.class)
public class LoadoutDamageModifierMixin {

    /**
     * Shows visual feedback when damage is taken.
     */
    @Inject(
        method = "damage",
        at = @At("HEAD"),
        require = 0
    )
    private void onDamage(net.minecraft.server.world.ServerWorld world, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;

        // Only check for server-side players
        if (!(entity instanceof ServerPlayerEntity defender)) {
            return;
        }

        // Get damage multiplier from loadout (for visual effects)
        float multiplier = LoadoutPassiveEffects.getIncomingDamageMultiplier(defender, source, amount);

        // Show visual feedback if damage was reduced
        if (multiplier < 1.0f) {
            LoadoutVisualEffects.showDefenseBonusActivated(
                defender,
                getLoadout(defender),
                multiplier
            );
        }
    }

    /**
     * Helper to get loadout from player data.
     */
    private net.joellithgow.distance.benefactor.StarterLoadout getLoadout(ServerPlayerEntity player) {
        var data = net.joellithgow.distance.GoingTheDistance.getBenefactorManager()
            .getOrCreateData(player.getUuid());
        String loadoutName = data.getChosenLoadout();
        if (loadoutName == null) return null;
        try {
            return net.joellithgow.distance.benefactor.StarterLoadout.valueOf(loadoutName);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
