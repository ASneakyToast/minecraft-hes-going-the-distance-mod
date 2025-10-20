package net.joellithgow.distance.mixin;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to modify mob stats based on distance from spawn.
 *
 * Increases health and damage for mobs that spawn farther from world spawn (0, 0).
 */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin extends LivingEntity {

	protected MobEntityMixin(EntityType<? extends LivingEntity> entityType, World world) {
		super(entityType, world);
	}

	/**
	 * Called when a mob is initialized. We use this to scale stats based on spawn distance.
	 */
	@Inject(method = "initGoals", at = @At("TAIL"))
	private void onInitGoals(CallbackInfo ci) {
		// Only modify on server side
		if (this.getWorld().isClient()) {
			return;
		}

		// Calculate distance from world spawn (0, 0) - only XZ plane
		BlockPos spawnPos = this.getWorld().getSpawnPos();
		BlockPos mobPos = this.getBlockPos();

		// Distance calculation (ignoring Y coordinate for fairness)
		double distanceFromSpawn = Math.sqrt(
				Math.pow(mobPos.getX() - spawnPos.getX(), 2) +
				Math.pow(mobPos.getZ() - spawnPos.getZ(), 2)
		);

		// Apply distance-based scaling
		applyDistanceScaling(distanceFromSpawn);
	}

	/**
	 * Applies stat multipliers based on distance from spawn.
	 */
	private void applyDistanceScaling(double distanceFromSpawn) {
		// Get config values
		double healthMultiplier = GoingTheDistance.getHealthMultiplier(distanceFromSpawn);
		double damageMultiplier = GoingTheDistance.getDamageMultiplier(distanceFromSpawn);

		// Cap multipliers at maximum values
		healthMultiplier = Math.min(healthMultiplier, GoingTheDistance.getConfig().getMaxHealthMultiplier());
		damageMultiplier = Math.min(damageMultiplier, GoingTheDistance.getConfig().getMaxDamageMultiplier());

		// Apply health multiplier
		if (this.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
			double baseHealth = this.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
			double newHealth = baseHealth * healthMultiplier;
			this.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(newHealth);
			this.setHealth((float) newHealth);
		}

		// Apply damage multiplier
		if (this.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
			double baseDamage = this.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();
			double newDamage = baseDamage * damageMultiplier;
			this.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(newDamage);
		}

		// Log for debugging (only for significant distances)
		if (distanceFromSpawn > 1000) {
			int tier = GoingTheDistance.getDifficultyTier(distanceFromSpawn);
			GoingTheDistance.LOGGER.debug(
					"Scaled mob {} at distance {} (tier {}): health x{}, damage x{}",
					this.getType().getName().getString(),
					(int) distanceFromSpawn,
					tier,
					String.format("%.1f", healthMultiplier),
					String.format("%.1f", damageMultiplier)
			);
		}
	}
}
