package net.joellithgow.distance.mixin;

import net.joellithgow.distance.benefactor.LoadoutPassiveEffects;
import net.joellithgow.distance.benefactor.LoadoutVisualEffects;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shows visual feedback when player attacks with loadout bonuses.
 * Note: Actual damage modification is handled by LoadoutDamageModifierMixin.
 */
@Mixin(PlayerEntity.class)
public class LoadoutAttackDamageMixin {

    /**
     * Shows visual feedback when player attacks.
     */
    @Inject(
        method = "attack",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/Entity;damage(Lnet/minecraft/entity/damage/DamageSource;F)Z",
            shift = At.Shift.BEFORE
        ),
        require = 0
    )
    private void onAttack(Entity target, CallbackInfo ci) {
        PlayerEntity player = (PlayerEntity) (Object) this;

        // Only apply on server side
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        // Only check living entities
        if (!(target instanceof LivingEntity livingTarget)) {
            return;
        }

        // Get damage multiplier from loadout (for visual effects)
        float multiplier = LoadoutPassiveEffects.getOutgoingDamageMultiplier(
            serverPlayer,
            livingTarget,
            1.0f // Base damage for checking multiplier
        );

        // Show visual feedback if bonus damage applies
        if (multiplier > 1.0f) {
            LoadoutVisualEffects.showDamageBonusActivated(
                serverPlayer,
                getLoadout(serverPlayer),
                multiplier
            );
        }

        // Check for life steal (visual only here, actual healing in damage event)
        float lifeSteal = LoadoutPassiveEffects.getLifeStealAmount(serverPlayer, 1.0f);
        if (lifeSteal > 0) {
            // Life steal visual will be shown when damage is actually dealt
            // This is just to trigger the effect check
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
