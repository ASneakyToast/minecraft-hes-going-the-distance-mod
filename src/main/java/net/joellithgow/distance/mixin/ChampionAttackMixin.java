package net.joellithgow.distance.mixin;

import net.joellithgow.distance.champions.ChampionAbilityHandler;
import net.joellithgow.distance.champions.ChampionComponent;
import net.joellithgow.distance.champions.ChampionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to handle champion attack effects.
 */
@Mixin(MobEntity.class)
public abstract class ChampionAttackMixin extends LivingEntity {
    protected ChampionAttackMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(method = "tryAttack", at = @At("RETURN"))
    private void onAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        // Only process if attack was successful
        if (!cir.getReturnValue()) {
            return;
        }

        // Only process on server side
        if (this.getWorld().isClient()) {
            return;
        }

        // Check if this is a champion
        ChampionComponent component = ChampionManager.getChampionComponent(this);
        if (component == null) {
            return;
        }

        // Apply champion attack effects
        if (target instanceof LivingEntity livingTarget) {
            MobEntity mob = (MobEntity) (Object) this;
            ChampionAbilityHandler.onChampionAttack(mob, livingTarget, component);
        }
    }
}
