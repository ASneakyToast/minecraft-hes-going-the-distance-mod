package net.joellithgow.distance.mixin;

import net.joellithgow.distance.benefactor.LoadoutPassiveEffects;
import net.joellithgow.distance.benefactor.LoadoutVisualEffects;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Modifies block break speed based on loadout bonuses.
 */
@Mixin(PlayerEntity.class)
public class LoadoutMiningSpeedMixin {

    /**
     * Modifies the block break speed multiplier.
     */
    @Inject(
        method = "getBlockBreakingSpeed",
        at = @At("RETURN"),
        cancellable = true
    )
    private void modifyMiningSpeed(BlockState block, CallbackInfoReturnable<Float> cir) {
        PlayerEntity player = (PlayerEntity) (Object) this;

        // Only apply on server side
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        // Get mining speed multiplier from loadout
        float multiplier = LoadoutPassiveEffects.getMiningSpeedMultiplier(
            serverPlayer,
            player.getMainHandStack()
        );

        if (multiplier != 1.0f) {
            float originalSpeed = cir.getReturnValue();
            cir.setReturnValue(originalSpeed * multiplier);

            // Show visual feedback occasionally
            LoadoutVisualEffects.showMiningSpeedBonus(
                serverPlayer,
                getLoadout(serverPlayer)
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
