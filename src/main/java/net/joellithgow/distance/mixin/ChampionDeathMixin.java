package net.joellithgow.distance.mixin;

import net.joellithgow.distance.champions.ChampionAbilityHandler;
import net.joellithgow.distance.champions.ChampionComponent;
import net.joellithgow.distance.champions.ChampionManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to handle champion death effects.
 * Injects into the damage method to detect when a champion dies.
 */
@Mixin(LivingEntity.class)
public abstract class ChampionDeathMixin {
    @Inject(method = "onDeath", at = @At("HEAD"))
    private void onChampionDeath(DamageSource damageSource, CallbackInfo ci) {
        // Cast to LivingEntity
        LivingEntity entity = (LivingEntity) (Object) this;

        // Only process MobEntity on server side
        if (!(entity instanceof MobEntity mob) || entity.getWorld().isClient()) {
            return;
        }

        // Check if this is a champion
        ChampionComponent component = ChampionManager.getChampionComponent(mob);
        if (component == null) {
            return;
        }

        // Create death effects
        ChampionAbilityHandler.onChampionDeath(mob, component, (ServerWorld) entity.getWorld());
    }
}
