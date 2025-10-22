package net.joellithgow.distance.mixin;

import com.mojang.authlib.GameProfile;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to detect when players set their spawn point (bed/respawn anchor).
 * Tracks for the "distant_home" achievement.
 */
@Mixin(ServerPlayerEntity.class)
public abstract class SpawnPointMixin extends PlayerEntity {
    public SpawnPointMixin(World world, BlockPos pos, float yaw, GameProfile gameProfile) {
        super(world, pos, yaw, gameProfile);
    }

    @Inject(method = "setSpawnPoint", at = @At("TAIL"))
    private void onSpawnPointSet(RegistryKey<World> dimension, BlockPos pos, float angle, boolean forced, boolean sendMessage, CallbackInfo ci) {
        if (this.getWorld().isClient() || pos == null) {
            return;
        }

        ServerPlayerEntity player = (ServerPlayerEntity) (Object) this;
        BlockPos spawnPos = this.getWorld().getSpawnPos();

        // Calculate distance from world spawn
        double distanceFromSpawn = Math.sqrt(
                Math.pow(pos.getX() - spawnPos.getX(), 2) +
                Math.pow(pos.getZ() - spawnPos.getZ(), 2)
        );

        // Check for distant home achievement
        GoingTheDistance.getAdvancementManager().onSpawnPointSet(player, distanceFromSpawn);
    }
}
