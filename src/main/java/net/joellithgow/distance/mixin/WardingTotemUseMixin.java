package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.merchants.MerchantItems;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to handle Warding Totem right-click usage.
 * Activates the warding zone when player right-clicks with the totem.
 */
@Mixin(net.minecraft.item.Item.class)
public class WardingTotemUseMixin {

    @Inject(
        method = "use",
        at = @At("HEAD"),
        cancellable = true
    )
    private void onItemUse(World world, PlayerEntity user, Hand hand,
                          CallbackInfoReturnable<net.minecraft.item.ItemStack> cir) {
        if (world.isClient) {
            return; // Client-side, do nothing
        }

        ItemStack stack = user.getStackInHand(hand);

        // Check if it's a Warding Totem
        if (MerchantItems.isWardingTotem(stack)) {
            ServerWorld serverWorld = (ServerWorld) world;
            ServerPlayerEntity player = (ServerPlayerEntity) user;

            // Activate warding zone at player's position
            GoingTheDistance.getWardingTotemHandler().activateWardingTotem(
                serverWorld,
                player.getBlockPos(),
                player.getUuid()
            );

            // Send message
            player.sendMessage(
                Text.literal("Warding Totem activated! Mob spawns reduced in 40-block radius for 5 minutes.")
                    .formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD),
                true
            );

            // Play sound
            player.playSoundToPlayer(
                SoundEvents.ITEM_TOTEM_USE,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
            );

            // Consume the item
            if (!player.isCreative()) {
                stack.decrement(1);
            }

            cir.setReturnValue(stack);
        }
    }
}
