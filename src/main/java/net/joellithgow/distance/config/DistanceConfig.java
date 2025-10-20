package net.joellithgow.distance.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.joellithgow.distance.GoingTheDistance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Configuration class for distance-based difficulty scaling.
 *
 * All values can be tweaked in the config file to adjust difficulty.
 */
public class DistanceConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG_PATH = FabricLoader.getInstance()
			.getConfigDir()
			.resolve("going_the_distance.json");

	// Distance scaling (every X blocks = 1 tier increase)
	private double baseDistance = 500.0;

	// Mob stat multipliers per tier
	private double healthMultiplierPerTier = 0.5;  // +50% health per tier
	private double damageMultiplierPerTier = 0.3;  // +30% damage per tier

	// Spawn rate multiplier per tier
	private double spawnRateMultiplierPerTier = 0.8;  // +80% spawn rate per tier (very aggressive)

	// Maximum multipliers (to prevent insane values at extreme distances)
	private double maxHealthMultiplier = 20.0;  // Max 20x health
	private double maxDamageMultiplier = 10.0;  // Max 10x damage
	private double maxSpawnRateMultiplier = 50.0;  // Max 50x spawn rate

	/**
	 * Loads the configuration from file, or creates a default one if it doesn't exist.
	 */
	public static DistanceConfig load() {
		try {
			if (Files.exists(CONFIG_PATH)) {
				String json = Files.readString(CONFIG_PATH);
				DistanceConfig config = GSON.fromJson(json, DistanceConfig.class);
				GoingTheDistance.LOGGER.info("Loaded config from {}", CONFIG_PATH);
				return config;
			} else {
				DistanceConfig config = new DistanceConfig();
				config.save();
				GoingTheDistance.LOGGER.info("Created default config at {}", CONFIG_PATH);
				return config;
			}
		} catch (IOException e) {
			GoingTheDistance.LOGGER.error("Failed to load config, using defaults", e);
			return new DistanceConfig();
		}
	}

	/**
	 * Saves the current configuration to file.
	 */
	public void save() {
		try {
			Files.createDirectories(CONFIG_PATH.getParent());
			String json = GSON.toJson(this);
			Files.writeString(CONFIG_PATH, json);
		} catch (IOException e) {
			GoingTheDistance.LOGGER.error("Failed to save config", e);
		}
	}

	// Getters

	public double getBaseDistance() {
		return baseDistance;
	}

	public double getHealthMultiplierPerTier() {
		return healthMultiplierPerTier;
	}

	public double getDamageMultiplierPerTier() {
		return damageMultiplierPerTier;
	}

	public double getSpawnRateMultiplierPerTier() {
		return spawnRateMultiplierPerTier;
	}

	public double getMaxHealthMultiplier() {
		return maxHealthMultiplier;
	}

	public double getMaxDamageMultiplier() {
		return maxDamageMultiplier;
	}

	public double getMaxSpawnRateMultiplier() {
		return maxSpawnRateMultiplier;
	}
}
