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

	// Wave system configuration
	private double minDistanceForWaves = 3000.0;  // Distance to start wave system
	private int waveIntervalSeconds = 120;  // Time between waves (2 minutes)
	private int breathingRoomSeconds = 30;  // Reduced spawning after wave
	private int minWaveSize = 5;  // Minimum mobs per wave
	private int maxWaveSize = 15;  // Maximum mobs per wave
	private int bossWaveInterval = 10;  // Boss wave every N waves

	// Squad system configuration
	private double squadSpawnChance = 0.4;  // 40% chance to spawn squad instead of individual mob
	private int squadBonusStrength = 0;  // Strength level for formation bonuses (0 = Strength I, 1 = Strength II)

	// Safe Haven system configuration
	private boolean safeHavensEnabled = true;  // Enable/disable safe haven generation
	private int safeHavenInterval = 2500;  // Blocks between safe havens
	private int safeZoneRadius = 50;  // Radius of safe zone protection
	private int safeHavenMinDistance = 2000;  // Minimum distance from spawn for first haven
	private int regenerationAmplifier = 0;  // Regeneration buff level (0 = Regen I, 1 = Regen II)

	// Retreat Mechanics system configuration
	private boolean retreatMechanicsEnabled = true;  // Enable/disable Last Stand buff system
	private boolean deathPenaltiesEnabled = true;  // Enable/disable distance-based death penalties
	private double lastStandHealthThreshold = 0.3;  // Health % to activate Last Stand (0.3 = 30%)
	private double zone2ScatterRadiusMultiplier = 1.0;  // Multiplier for Zone 2 scatter radius
	private double zone3ScatterRadiusMultiplier = 1.0;  // Multiplier for Zone 3 scatter radius
	private double zone4ScatterRadiusMultiplier = 1.0;  // Multiplier for Zone 4 scatter radius
	private float zone2XpLossPercent = 0.25f;  // XP loss % for Zone 2 deaths
	private float zone3XpLossPercent = 0.50f;  // XP loss % for Zone 3 deaths
	private float zone4XpLossPercent = 0.75f;  // XP loss % for Zone 4 deaths
	private int zone3MobEmpowermentDuration = 300;  // Mob empowerment duration in seconds (Zone 3)
	private int zone4MobEmpowermentDuration = 600;  // Mob empowerment duration in seconds (Zone 4)
	private float zone4ItemDeletionChance = 0.10f;  // Item deletion chance at extreme distances

	// Artifact system configuration
	private boolean artifactsEnabled = true;  // Enable/disable artifact power-up system
	private double artifactMinDistance = 3000.0;  // Minimum distance for artifact spawns
	private double artifactSpawnChanceNormal = 0.005;  // Normal spawn chance per second (3000-7999 blocks)
	private double artifactSpawnChanceHigh = 0.014;  // High spawn chance per second (8000+ blocks)
	private int artifactDespawnMinutes = 5;  // Minutes before uncollected artifacts despawn

	// Environmental Corruption system configuration
	private boolean corruptionEnabled = true;  // Enable/disable environmental corruption effects
	private boolean corruptionSkyEffects = true;  // Enable/disable sky color changes
	private boolean corruptionParticles = true;  // Enable/disable ambient particles
	private boolean corruptionSounds = true;  // Enable/disable ambient sounds
	private double corruptionIntensityMultiplier = 1.0;  // Multiplier for corruption intensity (0.0-2.0)
	private double corruptionParticleDensity = 1.0;  // Multiplier for particle spawn rate (0.0-2.0)

	// Merchant Traveler system configuration
	private boolean merchantsEnabled = true;  // Enable/disable merchant NPC system
	private int merchantSpawnIntervalMinutes = 10;  // Minimum minutes between merchant spawns
	private int merchantDespawnMinutes = 10;  // Minutes before merchant despawns with no interaction
	private double merchantTradePriceMultiplier = 1.0;  // Multiplier for all merchant trade prices (0.5-2.0)
	private boolean merchantVulnerability = true;  // Enable/disable merchants being vulnerable to mobs

	// Supply Line Outpost system configuration
	private boolean outpostsEnabled = true;  // Enable/disable outpost system
	private int siegeIntervalMinutes = 5;  // Minutes between siege events
	private double siegeDifficultyMultiplier = 1.0;  // Multiplier for siege difficulty (0.5-2.0)
	private int maxOutpostsPerPlayer = 5;  // Maximum outposts per player
	private float waystoneMaxHealth = 200.0f;  // Maximum health for waystone blocks
	private int supplyRefillIntervalMinutes = 10;  // Minutes between supply chest refills
	private int outpostSafeZoneRadius = 60;  // Radius of safe zone around outpost
	private int outpostChainDistance = 1000;  // Maximum distance for outpost chain connections

	// Gauntlet Encounter Arena system configuration
	private boolean gauntletsEnabled = true;  // Enable/disable gauntlet encounter arenas
	private double gauntletDifficultyMultiplier = 1.0;  // Multiplier for gauntlet encounter difficulty (0.5-2.0)
	private int gauntletRetryCooldownMinutes = 10;  // Minutes before can retry failed gauntlet
	private boolean gauntletBarriers = true;  // Enable/disable arena barriers (prevent escape)
	private double gauntletLootMultiplier = 1.0;  // Multiplier for gauntlet loot quantity (0.5-2.0)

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

	public double getMinDistanceForWaves() {
		return minDistanceForWaves;
	}

	public int getWaveIntervalSeconds() {
		return waveIntervalSeconds;
	}

	public int getBreathingRoomSeconds() {
		return breathingRoomSeconds;
	}

	public int getMinWaveSize() {
		return minWaveSize;
	}

	public int getMaxWaveSize() {
		return maxWaveSize;
	}

	public int getBossWaveInterval() {
		return bossWaveInterval;
	}

	public double getSquadSpawnChance() {
		return squadSpawnChance;
	}

	public int getSquadBonusStrength() {
		return squadBonusStrength;
	}

	public boolean isSafeHavensEnabled() {
		return safeHavensEnabled;
	}

	public int getSafeHavenInterval() {
		return safeHavenInterval;
	}

	public int getSafeZoneRadius() {
		return safeZoneRadius;
	}

	public int getSafeHavenMinDistance() {
		return safeHavenMinDistance;
	}

	public int getRegenerationAmplifier() {
		return regenerationAmplifier;
	}

	public boolean isRetreatMechanicsEnabled() {
		return retreatMechanicsEnabled;
	}

	public boolean isDeathPenaltiesEnabled() {
		return deathPenaltiesEnabled;
	}

	public double getLastStandHealthThreshold() {
		return lastStandHealthThreshold;
	}

	public double getZone2ScatterRadiusMultiplier() {
		return zone2ScatterRadiusMultiplier;
	}

	public double getZone3ScatterRadiusMultiplier() {
		return zone3ScatterRadiusMultiplier;
	}

	public double getZone4ScatterRadiusMultiplier() {
		return zone4ScatterRadiusMultiplier;
	}

	public float getZone2XpLossPercent() {
		return zone2XpLossPercent;
	}

	public float getZone3XpLossPercent() {
		return zone3XpLossPercent;
	}

	public float getZone4XpLossPercent() {
		return zone4XpLossPercent;
	}

	public int getZone3MobEmpowermentDuration() {
		return zone3MobEmpowermentDuration;
	}

	public int getZone4MobEmpowermentDuration() {
		return zone4MobEmpowermentDuration;
	}

	public float getZone4ItemDeletionChance() {
		return zone4ItemDeletionChance;
	}

	public boolean isArtifactsEnabled() {
		return artifactsEnabled;
	}

	public double getArtifactMinDistance() {
		return artifactMinDistance;
	}

	public double getArtifactSpawnChanceNormal() {
		return artifactSpawnChanceNormal;
	}

	public double getArtifactSpawnChanceHigh() {
		return artifactSpawnChanceHigh;
	}

	public int getArtifactDespawnMinutes() {
		return artifactDespawnMinutes;
	}

	public boolean isCorruptionEnabled() {
		return corruptionEnabled;
	}

	public boolean isCorruptionSkyEffects() {
		return corruptionSkyEffects;
	}

	public boolean isCorruptionParticles() {
		return corruptionParticles;
	}

	public boolean isCorruptionSounds() {
		return corruptionSounds;
	}

	public double getCorruptionIntensityMultiplier() {
		return corruptionIntensityMultiplier;
	}

	public double getCorruptionParticleDensity() {
		return corruptionParticleDensity;
	}

	public boolean isMerchantsEnabled() {
		return merchantsEnabled;
	}

	public int getMerchantSpawnIntervalMinutes() {
		return merchantSpawnIntervalMinutes;
	}

	public int getMerchantDespawnMinutes() {
		return merchantDespawnMinutes;
	}

	public double getMerchantTradePriceMultiplier() {
		return merchantTradePriceMultiplier;
	}

	public boolean isMerchantVulnerability() {
		return merchantVulnerability;
	}

	public boolean isOutpostsEnabled() {
		return outpostsEnabled;
	}

	public int getSiegeIntervalMinutes() {
		return siegeIntervalMinutes;
	}

	public double getSiegeDifficultyMultiplier() {
		return siegeDifficultyMultiplier;
	}

	public int getMaxOutpostsPerPlayer() {
		return maxOutpostsPerPlayer;
	}

	public float getWaystoneMaxHealth() {
		return waystoneMaxHealth;
	}

	public int getSupplyRefillIntervalMinutes() {
		return supplyRefillIntervalMinutes;
	}

	public int getOutpostSafeZoneRadius() {
		return outpostSafeZoneRadius;
	}

	public int getOutpostChainDistance() {
		return outpostChainDistance;
	}

	public boolean isGauntletsEnabled() {
		return gauntletsEnabled;
	}

	public double getGauntletDifficultyMultiplier() {
		return gauntletDifficultyMultiplier;
	}

	public int getGauntletRetryCooldownMinutes() {
		return gauntletRetryCooldownMinutes;
	}

	public boolean isGauntletBarriers() {
		return gauntletBarriers;
	}

	public double getGauntletLootMultiplier() {
		return gauntletLootMultiplier;
	}
}
