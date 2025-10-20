package net.joellithgow.distance;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.joellithgow.distance.config.DistanceConfig;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main mod class for "He's Going the Distance"
 *
 * Makes the game progressively harder the farther you get from spawn (0, 0).
 * Distance is calculated in the XZ plane only (Y coordinate is ignored).
 */
public class GoingTheDistance implements ModInitializer {
	public static final String MOD_ID = "going_the_distance";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static DistanceConfig config;
	private static int tickCounter = 0;

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing He's Going the Distance mod...");

		// Load configuration
		config = DistanceConfig.load();

		LOGGER.info("Distance difficulty scaling enabled!");
		LOGGER.info("Base distance: {} blocks", config.getBaseDistance());
		LOGGER.info("Health multiplier per tier: {}", config.getHealthMultiplierPerTier());
		LOGGER.info("Damage multiplier per tier: {}", config.getDamageMultiplierPerTier());
		LOGGER.info("Spawn rate multiplier per tier: {}", config.getSpawnRateMultiplierPerTier());

		// Register tick event for extra spawns
		ServerTickEvents.END_WORLD_TICK.register(GoingTheDistance::onWorldTick);
	}

	private static void onWorldTick(ServerWorld world) {
		// Only process every 20 ticks (1 second)
		tickCounter++;
		if (tickCounter < 20) {
			return;
		}
		tickCounter = 0;

		// Spawn extra mobs around each player based on their distance from spawn
		for (ServerPlayerEntity player : world.getPlayers()) {
			BlockPos playerPos = player.getBlockPos();
			BlockPos spawnPos = world.getSpawnPos();

			// Calculate distance from spawn
			double distanceFromSpawn = Math.sqrt(
					Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
					Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
			);

			// Only spawn extra mobs if far from spawn
			if (distanceFromSpawn < 1000) {
				continue;
			}

			// Get spawn rate multiplier
			double spawnMultiplier = getSpawnRateMultiplier(distanceFromSpawn);
			spawnMultiplier = Math.min(spawnMultiplier, config.getMaxSpawnRateMultiplier());

			// Calculate extra spawns (at 9x multiplier, spawn 8 extra mobs per second)
			int extraSpawns = (int) Math.max(0, spawnMultiplier - 1.0);

			// Random chance for additional spawn
			if (world.random.nextFloat() < (spawnMultiplier - 1.0 - extraSpawns)) {
				extraSpawns++;
			}

			// Spawn extra mobs around the player
			for (int i = 0; i < extraSpawns; i++) {
				// Random position within 32 blocks of player
				int offsetX = world.random.nextInt(64) - 32;
				int offsetZ = world.random.nextInt(64) - 32;

				int x = playerPos.getX() + offsetX;
				int z = playerPos.getZ() + offsetZ;
				int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

				BlockPos spawnAtPos = new BlockPos(x, y, z);

				// 30% chance per attempt to avoid excessive lag
				if (world.random.nextFloat() < 0.3) {
					EntityType.ZOMBIE.spawn(world, spawnAtPos, SpawnReason.NATURAL);
				}
			}
		}
	}

	public static DistanceConfig getConfig() {
		return config;
	}

	/**
	 * Calculates the difficulty tier based on distance from spawn.
	 * Tier 0 = 0-499 blocks, Tier 1 = 500-999 blocks, etc.
	 *
	 * @param distanceFromSpawn Distance in blocks from world spawn (0, 0)
	 * @return The difficulty tier (0, 1, 2, 3, ...)
	 */
	public static int getDifficultyTier(double distanceFromSpawn) {
		return (int) (distanceFromSpawn / config.getBaseDistance());
	}

	/**
	 * Calculates the health multiplier for a given distance from spawn.
	 *
	 * @param distanceFromSpawn Distance in blocks from world spawn (0, 0)
	 * @return Health multiplier (1.0 at spawn, increases with distance)
	 */
	public static double getHealthMultiplier(double distanceFromSpawn) {
		int tier = getDifficultyTier(distanceFromSpawn);
		return 1.0 + (tier * config.getHealthMultiplierPerTier());
	}

	/**
	 * Calculates the damage multiplier for a given distance from spawn.
	 *
	 * @param distanceFromSpawn Distance in blocks from world spawn (0, 0)
	 * @return Damage multiplier (1.0 at spawn, increases with distance)
	 */
	public static double getDamageMultiplier(double distanceFromSpawn) {
		int tier = getDifficultyTier(distanceFromSpawn);
		return 1.0 + (tier * config.getDamageMultiplierPerTier());
	}

	/**
	 * Calculates the spawn rate multiplier for a given distance from spawn.
	 *
	 * @param distanceFromSpawn Distance in blocks from world spawn (0, 0)
	 * @return Spawn rate multiplier (1.0 at spawn, increases dramatically with distance)
	 */
	public static double getSpawnRateMultiplier(double distanceFromSpawn) {
		int tier = getDifficultyTier(distanceFromSpawn);
		return 1.0 + (tier * config.getSpawnRateMultiplierPerTier());
	}
}
