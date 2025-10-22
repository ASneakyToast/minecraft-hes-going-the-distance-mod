package net.joellithgow.distance.mixin;

import net.joellithgow.distance.champions.ChampionComponent;
import net.joellithgow.distance.champions.ChampionManager;
import net.joellithgow.distance.champions.ChampionType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to make Cursed Archer arrows explode on impact.
 */
@Mixin(PersistentProjectileEntity.class)
public abstract class ProjectileHitMixin {
    @Inject(method = "onCollision", at = @At("HEAD"))
    private void onArrowHit(HitResult hitResult, CallbackInfo ci) {
        PersistentProjectileEntity projectile = (PersistentProjectileEntity) (Object) this;

        // Only process on server
        if (projectile.getWorld().isClient()) {
            return;
        }

        // Only process arrows
        if (!(projectile instanceof ArrowEntity)) {
            return;
        }

        // Check if shot by a champion skeleton
        Entity owner = projectile.getOwner();
        if (owner == null) {
            return;
        }

        ChampionComponent component = ChampionManager.getChampionComponent(owner);
        if (component == null || component.championType() != ChampionType.CURSED_SKELETON) {
            return;
        }

        // Create small explosion at impact point
        World.ExplosionSourceType sourceType = World.ExplosionSourceType.MOB;
        projectile.getWorld().createExplosion(
            projectile,
            projectile.getX(),
            projectile.getY(),
            projectile.getZ(),
            1.5f, // Small explosion
            false, // Don't cause fire
            sourceType
        );
    }
}
