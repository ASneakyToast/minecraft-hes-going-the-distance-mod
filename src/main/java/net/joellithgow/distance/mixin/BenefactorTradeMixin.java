package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.benefactor.BenefactorManager;
import net.joellithgow.distance.benefactor.StarterLoadout;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/**
 * Mixin to detect when a player trades with The Benefactor NPC.
 *
 * When a trade is completed with a benefactor, this mixin:
 * 1. Detects which loadout was chosen (based on the trade offer)
 * 2. Notifies the BenefactorManager to grant the loadout
 * 3. Triggers benefactor despawn
 */
@Mixin(MerchantEntity.class)
public class BenefactorTradeMixin {

    @Inject(
        method = "trade",
        at = @At("HEAD")
    )
    private void onTrade(TradeOffer offer, CallbackInfo ci) {
        MerchantEntity merchant = (MerchantEntity) (Object) this;
        UUID merchantUuid = merchant.getUuid();

        // Check if this is a benefactor
        BenefactorManager benefactorManager = GoingTheDistance.getBenefactorManager();
        if (benefactorManager == null || !benefactorManager.isBenefactor(merchantUuid)) {
            return;
        }

        // Get the player (current customer)
        PlayerEntity player = merchant.getCustomer();
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        // Determine which loadout was chosen based on the trade offer
        StarterLoadout chosenLoadout = determineLoadout(offer);
        if (chosenLoadout == null) {
            GoingTheDistance.LOGGER.warn("Could not determine loadout from benefactor trade");
            return;
        }

        // Notify benefactor manager
        benefactorManager.onTrade(serverPlayer, merchantUuid, chosenLoadout);
    }

    /**
     * Determines which starter loadout was chosen based on the trade offer.
     *
     * This is done by checking the display item in the sell slot.
     */
    private StarterLoadout determineLoadout(TradeOffer offer) {
        ItemStack sellItem = offer.getSellItem();
        if (sellItem.isEmpty()) {
            return null;
        }

        // Check custom name to match loadout
        String displayName = sellItem.getName().getString();

        for (StarterLoadout loadout : StarterLoadout.values()) {
            if (displayName.contains(loadout.getDisplayName())) {
                return loadout;
            }
        }

        return null;
    }
}
