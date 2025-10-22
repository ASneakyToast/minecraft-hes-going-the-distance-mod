package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to detect when a player trades with a merchant.
 * Tracks trade counts for loyalty system.
 */
@Mixin(MerchantEntity.class)
public class MerchantTradeMixin {

    @Inject(
        method = "trade",
        at = @At("TAIL")
    )
    private void onTrade(TradeOffer offer, CallbackInfo ci) {
        MerchantEntity merchant = (MerchantEntity) (Object) this;

        // Get current customer
        PlayerEntity customer = merchant.getCustomer();
        if (customer instanceof ServerPlayerEntity serverPlayer) {
            // Notify merchant manager of trade
            if (GoingTheDistance.getConfig().isMerchantsEnabled()) {
                GoingTheDistance.getMerchantManager().onTrade(
                    serverPlayer,
                    merchant.getUuid()
                );
            }
        }
    }
}
