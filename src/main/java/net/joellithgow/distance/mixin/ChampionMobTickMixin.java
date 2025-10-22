package net.joellithgow.distance.mixin;

import net.joellithgow.distance.champions.ChampionAbilityHandler;
import net.joellithgow.distance.champions.ChampionManager;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to process champion abilities every tick.
 */
@Mixin(MobEntity.class)
public abstract class ChampionMobTickMixin extends LivingEntity {
    protected ChampionMobTickMixin(EntityType<? extends LivingEntity> entityType, World world) {
        super(entityType, world);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        // Only process on server side
        if (this.getWorld().isClient()) {
            return;
        }

        // Check if this is a champion
        if (!ChampionManager.isChampion(this)) {
            return;
        }

        // Process champion abilities
        MobEntity mob = (MobEntity) (Object) this;
        ChampionAbilityHandler.processAbilities(mob, (ServerWorld) this.getWorld());
    }
}
