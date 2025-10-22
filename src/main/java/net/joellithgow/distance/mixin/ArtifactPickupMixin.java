package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to detect when a player picks up an artifact item.
 * Triggers artifact activation and applies power-up effects.
 */
@Mixin(ItemEntity.class)
public abstract class ArtifactPickupMixin {
    @Shadow
    public abstract ItemStack getStack();

    /**
     * Intercepts item pickup to check for artifact items
     */
    @Inject(method = "onPlayerCollision", at = @At("HEAD"))
    private void onArtifactPickup(PlayerEntity player, CallbackInfo ci) {
        // Only process on server side
        if (!(player instanceof ServerPlayerEntity serverPlayer)) {
            return;
        }

        ItemEntity itemEntity = (ItemEntity) (Object) this;
        ItemStack stack = this.getStack();

        // Fix (Compilation Attempt 1): Use CUSTOM_DATA component instead of getNbt()
        // Check if this is an artifact item
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData != null) {
            NbtCompound nbt = customData.copyNbt();
            if (nbt.contains("ArtifactType")) {
                // Trigger artifact pickup handler
                ServerWorld world = (ServerWorld) serverPlayer.getWorld();
                GoingTheDistance.getArtifactManager().onArtifactPickup(serverPlayer, stack, world);

                // Consume the item (prevent it from going into inventory)
                itemEntity.setStack(ItemStack.EMPTY);
                itemEntity.discard();
            }
        }
    }
}
