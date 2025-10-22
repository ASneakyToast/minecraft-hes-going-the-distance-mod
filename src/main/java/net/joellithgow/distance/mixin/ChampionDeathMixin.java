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
 */
@Mixin(MobEntity.class)
public abstract class ChampionDeathMixin extends LivingEntity {
    protected ChampionDeathMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(method = "onDeath", at = @At("HEAD"))
    private void onDeath(DamageSource damageSource, CallbackInfo ci) {
        // Only process on server side
        if (this.getWorld().isClient()) {
            return;
        }

        // Check if this is a champion
        ChampionComponent component = ChampionManager.getChampionComponent(this);
        if (component == null) {
            return;
        }

        // Create death effects
        MobEntity mob = (MobEntity) (Object) this;
        ChampionAbilityHandler.onChampionDeath(mob, component, (ServerWorld) this.getWorld());
    }
}
