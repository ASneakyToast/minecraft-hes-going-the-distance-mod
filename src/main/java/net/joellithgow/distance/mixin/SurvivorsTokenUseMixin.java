package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.merchants.MerchantItems;
import net.joellithgow.distance.retreat.RetreatData;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to handle Survivor's Token right-click usage.
 * Provides emergency healing when player is below 50% health.
 */
@Mixin(net.minecraft.item.Item.class)
public class SurvivorsTokenUseMixin {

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

        // Check if it's a Survivor's Token
        if (MerchantItems.isSurvivorsToken(stack)) {
            ServerWorld serverWorld = (ServerWorld) world;
            ServerPlayerEntity player = (ServerPlayerEntity) user;

            // Check health threshold (must be below 50%)
            float currentHealth = player.getHealth();
            float maxHealth = player.getMaxHealth();
            float healthPercent = currentHealth / maxHealth;

            if (healthPercent >= 0.5f) {
                // Too much health to use
                player.sendMessage(
                    Text.literal("You're not injured enough to use this! (Requires <50% health)")
                        .formatted(Formatting.RED),
                    true
                );
                cir.setReturnValue(stack);
                return;
            }

            // Apply healing and effects
            player.setHealth(maxHealth); // Full heal

            // Regeneration II for 10 seconds (200 ticks)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.REGENERATION,
                200, // 10 seconds
                1,   // Level II (amplifier 1)
                false,
                true,
                true
            ));

            // Absorption II for 20 seconds (400 ticks)
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.ABSORPTION,
                400, // 20 seconds
                1,   // Level II (amplifier 1)
                false,
                true,
                true
            ));

            // Spawn Totem of Undying particles in sphere around player
            for (int i = 0; i < 100; i++) {
                double offsetX = (world.random.nextDouble() - 0.5) * 2.0;
                double offsetY = world.random.nextDouble() * 2.0;
                double offsetZ = (world.random.nextDouble() - 0.5) * 2.0;

                serverWorld.spawnParticles(
                    ParticleTypes.TOTEM_OF_UNDYING,
                    player.getX() + offsetX,
                    player.getY() + offsetY,
                    player.getZ() + offsetZ,
                    1,
                    0, 0, 0,
                    0.1
                );
            }

            // Play dramatic sound
            serverWorld.playSound(
                null,
                player.getBlockPos(),
                SoundEvents.ITEM_TOTEM_USE,
                SoundCategory.PLAYERS,
                1.0f,
                1.0f
            );

            // Send success message
            player.sendMessage(
                Text.literal("⚡ SURVIVOR'S TOKEN ACTIVATED! ⚡")
                    .formatted(Formatting.GOLD, Formatting.BOLD),
                true
            );

            // Consume the item
            if (!player.isCreative()) {
                stack.decrement(1);
            }

            // Update retreat data flag
            RetreatData data = GoingTheDistance.getRetreatManager().getPlayerData(player.getUuid());
            if (data != null) {
                data.consumeSurvivorsToken();
            }

            GoingTheDistance.LOGGER.info("Player {} used Survivor's Token at {}% health",
                player.getName().getString(),
                (int)(healthPercent * 100));

            cir.setReturnValue(stack);
        }
    }
}
