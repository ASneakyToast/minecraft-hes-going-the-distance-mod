package net.joellithgow.distance;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.joellithgow.distance.achievements.AdvancementManager;
import net.joellithgow.distance.artifacts.ArtifactManager;
import net.joellithgow.distance.benefactor.BenefactorManager;
import net.joellithgow.distance.champions.ChampionManager;
import net.joellithgow.distance.config.DistanceConfig;
import net.joellithgow.distance.merchants.MerchantManager;
import net.joellithgow.distance.merchants.WardingTotemHandler;
import net.joellithgow.distance.corruption.CorruptionEffects;
import net.joellithgow.distance.corruption.CorruptionManager;
import net.joellithgow.distance.events.DistanceEventManager;
import net.joellithgow.distance.events.types.MilestoneWarningEvent;
import net.joellithgow.distance.events.types.WandererTaleEvent;
import net.joellithgow.distance.outposts.OutpostBlocks;
import net.joellithgow.distance.outposts.OutpostManager;
import net.joellithgow.distance.retreat.DeathPenaltyHandler;
import net.joellithgow.distance.retreat.RetreatManager;
import net.joellithgow.distance.gauntlets.GauntletManager;
import net.joellithgow.distance.squads.SquadManager;
import net.joellithgow.distance.structures.SafeHavenManager;
import net.joellithgow.distance.waves.WaveManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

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
	private static DistanceEventManager eventManager;
	private static AdvancementManager advancementManager;
	private static WaveManager waveManager;
	private static SafeHavenManager safeHavenManager;
	private static RetreatManager retreatManager;
	private static DeathPenaltyHandler deathPenaltyHandler;
	private static ArtifactManager artifactManager;
	private static MerchantManager merchantManager;
	private static WardingTotemHandler wardingTotemHandler;
	private static OutpostManager outpostManager;
	private static GauntletManager gauntletManager;
	private static BenefactorManager benefactorManager;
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

		// Initialize event manager
		Path eventDataPath = Paths.get("config", MOD_ID, "event_data");
		eventManager = new DistanceEventManager(eventDataPath);

		// Initialize advancement manager
		Path achievementDataPath = Paths.get("config", MOD_ID, "achievement_data");
		advancementManager = new AdvancementManager(achievementDataPath);
		LOGGER.info("Achievement system initialized!");

		// Initialize wave manager
		Path waveDataPath = Paths.get("config", MOD_ID, "wave_data");
		waveManager = new WaveManager(waveDataPath);
		LOGGER.info("Wave assault system initialized!");

		// Initialize safe haven manager
		Path safeHavenDataPath = Paths.get("config", MOD_ID, "safe_haven_data");
		safeHavenManager = new SafeHavenManager(safeHavenDataPath);
		if (config.isSafeHavensEnabled()) {
			LOGGER.info("Safe Haven system initialized!");
			LOGGER.info("Safe havens will spawn every {} blocks", config.getSafeHavenInterval());
			LOGGER.info("Safe zone radius: {} blocks", config.getSafeZoneRadius());
		} else {
			LOGGER.info("Safe Haven system is DISABLED in config");
		}

		// Initialize retreat mechanics system
		Path retreatDataPath = Paths.get("config", MOD_ID, "retreat_data");
		retreatManager = new RetreatManager(retreatDataPath);
		deathPenaltyHandler = new DeathPenaltyHandler(retreatDataPath);
		if (config.isRetreatMechanicsEnabled()) {
			LOGGER.info("Retreat Mechanics system initialized!");
			LOGGER.info("Last Stand health threshold: {}%", (int)(config.getLastStandHealthThreshold() * 100));
		} else {
			LOGGER.info("Retreat Mechanics system is DISABLED in config");
		}
		if (config.isDeathPenaltiesEnabled()) {
			LOGGER.info("Death Penalties system initialized!");
			LOGGER.info("Zone 2 XP loss: {}%", (int)(config.getZone2XpLossPercent() * 100));
			LOGGER.info("Zone 3 XP loss: {}%", (int)(config.getZone3XpLossPercent() * 100));
			LOGGER.info("Zone 4 XP loss: {}%", (int)(config.getZone4XpLossPercent() * 100));
		} else {
			LOGGER.info("Death Penalties system is DISABLED in config");
		}

		// Initialize artifact power-up system
		Path artifactDataPath = Paths.get("config", MOD_ID, "artifact_data");
		artifactManager = new ArtifactManager(artifactDataPath);
		if (config.isArtifactsEnabled()) {
			LOGGER.info("Artifact Power-Up system initialized!");
			LOGGER.info("Artifact minimum distance: {} blocks", (int)config.getArtifactMinDistance());
			LOGGER.info("Normal spawn chance: {}% per second", config.getArtifactSpawnChanceNormal() * 100);
			LOGGER.info("High spawn chance: {}% per second", config.getArtifactSpawnChanceHigh() * 100);
		} else {
			LOGGER.info("Artifact Power-Up system is DISABLED in config");
		}

		// Initialize merchant traveler system
		Path merchantDataPath = Paths.get("config", MOD_ID, "merchant_data");
		merchantManager = new MerchantManager(merchantDataPath);
		wardingTotemHandler = new WardingTotemHandler();
		if (config.isMerchantsEnabled()) {
			LOGGER.info("Merchant Traveler system initialized!");
			LOGGER.info("Merchant spawn interval: {} minutes", config.getMerchantSpawnIntervalMinutes());
			LOGGER.info("Merchant despawn time: {} minutes", config.getMerchantDespawnMinutes());
			LOGGER.info("Trade price multiplier: {}x", config.getMerchantTradePriceMultiplier());
			LOGGER.info("Merchant vulnerability: {}", config.isMerchantVulnerability() ? "ENABLED" : "DISABLED");
		} else {
			LOGGER.info("Merchant Traveler system is DISABLED in config");
		}

		// Initialize supply line outpost system
		Path outpostDataPath = Paths.get("config", MOD_ID, "outpost_data");
		outpostManager = new OutpostManager(outpostDataPath);
		if (config.isOutpostsEnabled()) {
			LOGGER.info("Supply Line Outpost system initialized!");
			LOGGER.info("Siege interval: {} minutes", config.getSiegeIntervalMinutes());
			LOGGER.info("Max outposts per player: {}", config.getMaxOutpostsPerPlayer());
			LOGGER.info("Waystone health: {} HP", (int)config.getWaystoneMaxHealth());
			LOGGER.info("Safe zone radius: {} blocks", config.getOutpostSafeZoneRadius());
			LOGGER.info("Outpost chain distance: {} blocks", config.getOutpostChainDistance());

			// Register outpost blocks
			OutpostBlocks.initialize();
		} else {
			LOGGER.info("Supply Line Outpost system is DISABLED in config");
		}

		// Initialize gauntlet encounter arena system
		Path gauntletDataPath = Paths.get("config", MOD_ID, "gauntlet_data");
		gauntletManager = new GauntletManager(gauntletDataPath);
		if (config.isGauntletsEnabled()) {
			LOGGER.info("Gauntlet Encounter Arena system initialized!");
			LOGGER.info("Gauntlet locations: The Approach (3000), The Crucible (5000), The Gauntlet (6500), The Colosseum (8000), The Abyss (10000)");
			LOGGER.info("Retry cooldown: {} minutes", config.getGauntletRetryCooldownMinutes());
			LOGGER.info("Difficulty multiplier: {}x", config.getGauntletDifficultyMultiplier());
			LOGGER.info("Arena barriers: {}", config.isGauntletBarriers() ? "ENABLED" : "DISABLED");
		} else {
			LOGGER.info("Gauntlet Encounter Arena system is DISABLED in config");
		}

		// Initialize benefactor starter loadout system
		Path benefactorDataPath = Paths.get("config", MOD_ID, "benefactor_data");
		benefactorManager = new BenefactorManager(benefactorDataPath);
		if (config.isBenefactorEnabled()) {
			LOGGER.info("Benefactor Starter Loadout system initialized!");
			LOGGER.info("Spawn delay: {} ticks ({} seconds)", config.getBenefactorSpawnDelayTicks(), config.getBenefactorSpawnDelayTicks() / 20.0);
		} else {
			LOGGER.info("Benefactor Starter Loadout system is DISABLED in config");
		}

		// Initialize environmental corruption system
		if (config.isCorruptionEnabled()) {
			LOGGER.info("Environmental Corruption system initialized!");
			LOGGER.info("Corruption starts at distance: {} blocks", (int)CorruptionManager.CORRUPTION_START);
			LOGGER.info("Sky effects: {}", config.isCorruptionSkyEffects() ? "ENABLED" : "DISABLED");
			LOGGER.info("Particle effects: {}", config.isCorruptionParticles() ? "ENABLED" : "DISABLED");
			LOGGER.info("Sound effects: {}", config.isCorruptionSounds() ? "ENABLED" : "DISABLED");
			LOGGER.info("Corruption intensity: {}x", config.getCorruptionIntensityMultiplier());
		} else {
			LOGGER.info("Environmental Corruption system is DISABLED in config");
		}

		// Register milestone warning events
		for (MilestoneWarningEvent event : MilestoneWarningEvent.createAll()) {
			eventManager.registerEvent(event);
		}

		// Register wanderer tale event
		eventManager.registerEvent(new WandererTaleEvent());

		LOGGER.info("Registered {} distance events", 6); // 5 milestones + 1 wanderer tale

		// Register entity death event for combat achievements and wave tracking
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
			// Check if killed by a player and if it's a scaled mob
			if (damageSource.getAttacker() instanceof ServerPlayerEntity player) {
				if (entity instanceof MobEntity) {
					BlockPos mobPos = entity.getBlockPos();
					BlockPos spawnPos = entity.getWorld().getSpawnPos();
					double distanceFromSpawn = Math.sqrt(
							Math.pow(mobPos.getX() - spawnPos.getX(), 2) +
							Math.pow(mobPos.getZ() - spawnPos.getZ(), 2)
					);

					// Track wave mob death
					waveManager.onWaveMobKilled(player.getUuid(), entity.getUuid());

					// Check if it's a Champion (has champion component)
					boolean isChampion = ChampionManager.isChampion(entity);

					// Check if it's a Titan boss (has custom name starting with color code)
					String customName = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
					boolean isTitan = customName.contains("§4§l");

					if (isChampion) {
						// Champions count as special combat achievements
						advancementManager.checkCombatAchievements(player, distanceFromSpawn);
						LOGGER.debug("Player {} defeated champion!", player.getName().getString());
					} else if (isTitan) {
						advancementManager.onTitanKilled(player);
					} else {
						advancementManager.checkCombatAchievements(player, distanceFromSpawn);
					}
				}
			}
		});

		// Register player join event for benefactor system and guidebook
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayerEntity player = handler.getPlayer();

			// Give guidebook on first join
			giveGuidebook(player);

			// Benefactor loadout menu
			if (config.isBenefactorEnabled()) {
				benefactorManager.onPlayerJoin(player);
			}
		});

		// Register player respawn event for achievement data and benefactor
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			// Save data periodically on respawn
			advancementManager.savePlayerData(newPlayer.getUuid());

			// Spawn benefactor loadout menu on respawn
			if (config.isBenefactorEnabled()) {
				benefactorManager.onPlayerRespawn(newPlayer);
			}
		});

		// Register player disconnect to save and cleanup achievement, wave, retreat, artifact, merchant, and gauntlet data
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			UUID playerUuid = handler.getPlayer().getUuid();
			advancementManager.onPlayerDisconnect(playerUuid);
			waveManager.onPlayerDisconnect(playerUuid);
			safeHavenManager.onPlayerDisconnect(playerUuid);
			retreatManager.onPlayerDisconnect(playerUuid);
			deathPenaltyHandler.onPlayerDisconnect(playerUuid);
			artifactManager.onPlayerDisconnect(playerUuid);
			if (config.isMerchantsEnabled()) {
				merchantManager.onPlayerDisconnect(playerUuid);
			}
			if (config.isOutpostsEnabled()) {
				outpostManager.onPlayerDisconnect(playerUuid);
			}
			if (config.isGauntletsEnabled()) {
				gauntletManager.onPlayerDisconnect(playerUuid);
			}
			if (config.isBenefactorEnabled()) {
				benefactorManager.onPlayerDisconnect(playerUuid);
			}
			LOGGER.debug("Saved player data for disconnecting player: {}", handler.getPlayer().getName().getString());
		});

		// Register server shutdown to save all player data
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LOGGER.info("Server stopping - saving all player data...");
			advancementManager.saveAllPlayerData();
			waveManager.saveAllPlayerData();
			safeHavenManager.saveAllPlayerData();
			retreatManager.saveAllPlayerData();
			deathPenaltyHandler.saveAllPlayerData();
			artifactManager.saveAllPlayerData();
			if (config.isMerchantsEnabled()) {
				merchantManager.saveAllPlayerData();
			}
			if (config.isOutpostsEnabled()) {
				outpostManager.saveAllPlayerData();
			}
			if (config.isGauntletsEnabled()) {
				gauntletManager.saveAllPlayerData();
			}
			if (config.isBenefactorEnabled()) {
				benefactorManager.saveAllPlayerData();
			}
			LOGGER.info("All player data saved successfully");
		});

		// Register tick event for extra spawns, squad bonuses, and event checking
		ServerTickEvents.END_WORLD_TICK.register(GoingTheDistance::onWorldTick);

		LOGGER.info("Squad system initialized with formation-based tactics!");
		LOGGER.info("Squad spawn chance: {}%", (int)(config.getSquadSpawnChance() * 100));
		LOGGER.info("Squad bonus strength: Level {}", config.getSquadBonusStrength() + 1);

		LOGGER.info("Champion system initialized with elite mob variants!");
		LOGGER.info("Champion spawn chance: {}%", (int)(ChampionManager.getDefaultSpawnChance() * 100));

		// Check for Patchouli in-game documentation
		if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("patchouli")) {
			LOGGER.info("Patchouli detected! In-game guidebook available.");
		} else {
			LOGGER.info("Patchouli not detected. In-game documentation will be available when Patchouli for 1.21.4 is released.");
		}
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
			// Check distance events for this player
			eventManager.checkEvents(player, world);

			BlockPos playerPos = player.getBlockPos();
			BlockPos spawnPos = world.getSpawnPos();

			// Calculate distance from spawn
			double distanceFromSpawn = Math.sqrt(
					Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
					Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
			);

			// Check and grant achievements
			advancementManager.checkDistanceMilestones(player, distanceFromSpawn);
			advancementManager.checkSurvivalAchievements(player, distanceFromSpawn);
			advancementManager.checkExplorationAchievements(player, distanceFromSpawn, playerPos.getX(), playerPos.getZ());

			// Tick wave manager for this player
			waveManager.tick(player, world, distanceFromSpawn);

			// Tick safe haven manager for this player
			if (config.isSafeHavensEnabled()) {
				safeHavenManager.tick(player, world);
			}

			// Tick retreat manager for this player (Last Stand buff system)
			if (config.isRetreatMechanicsEnabled()) {
				retreatManager.tick(player, world, distanceFromSpawn);
			}

			// Tick artifact manager for this player (power-up system)
			if (config.isArtifactsEnabled()) {
				artifactManager.tick(player, world, distanceFromSpawn);
			}

			// Tick merchant manager for this player (merchant NPC system)
			if (config.isMerchantsEnabled()) {
				merchantManager.tick(player, world, distanceFromSpawn);
			}

			// Tick outpost manager for this player (outpost system)
			if (config.isOutpostsEnabled()) {
				outpostManager.tick(player, world);
			}

			// Tick gauntlet manager for this player (gauntlet encounter arenas)
			if (config.isGauntletsEnabled()) {
				gauntletManager.tick(player, world);
			}

			// Tick benefactor manager for this player (starter loadout system)
			if (config.isBenefactorEnabled()) {
				benefactorManager.tick(player, world);
			}

			// Extra spawns happen everywhere - no safe zone!
			// The void corruption reaches even spawn point

			// Check if player is in breathing room (reduced spawning after wave)
			boolean inBreathingRoom = waveManager.isInBreathingRoom(player.getUuid());

			// Get spawn rate multiplier
			double spawnMultiplier = getSpawnRateMultiplier(distanceFromSpawn);
			spawnMultiplier = Math.min(spawnMultiplier, config.getMaxSpawnRateMultiplier());

			// Reduce spawning during breathing room period (25% normal rate)
			if (inBreathingRoom) {
				spawnMultiplier *= 0.25;
			}

			// Calculate extra spawns (at 9x multiplier, spawn 8 extra mobs per second)
			int extraSpawns = (int) Math.max(0, spawnMultiplier - 1.0);

			// Random chance for additional spawn
			if (world.random.nextFloat() < (spawnMultiplier - 1.0 - extraSpawns)) {
				extraSpawns++;
			}

			// Spawn extra mobs around the player (either squads or individuals)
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
					// Try to spawn champion first (5% chance at 3000+ blocks)
					// Champions don't spawn in squads and never during waves or breathing room
					boolean isInBreathingRoom = waveManager.isInBreathingRoom(player.getUuid());
					boolean championSpawned = false;

					// Champions can only spawn when not in wave aftermath (breathing room)
					if (!isInBreathingRoom) {
						championSpawned = ChampionManager.trySpawnChampion(
							world,
							spawnAtPos,
							distanceFromSpawn,
							-1 // Use default spawn chance
						);
					}

					// If no champion spawned, try squad
					if (!championSpawned) {
						boolean squadSpawned = SquadManager.trySpawnSquad(
							world,
							spawnAtPos,
							distanceFromSpawn,
							config.getSquadSpawnChance()
						);

						// If no squad spawned, spawn individual mob
						if (!squadSpawned) {
							EntityType<?> mobType = getMobTypeForDistance(distanceFromSpawn, world.random);
							Entity entity = mobType.spawn(world, spawnAtPos, SpawnReason.NATURAL);

							// Prevent sunlight burning for undead mobs
							if (entity instanceof MobEntity mob) {
								preventSunlightBurning(mob, world, distanceFromSpawn);
							}
						}
					}
				}
			}

			// Boss mob spawning at extreme distances (8000+ blocks)
			if (distanceFromSpawn >= 8000) {
				// 1% chance per second to spawn a boss
				if (world.random.nextFloat() < 0.01) {
					spawnTitanBoss(world, playerPos, distanceFromSpawn);
				}
			}

			// Environmental corruption effects based on distance
			if (config.isCorruptionEnabled()) {
				// Spawn corruption particles (if enabled)
				if (config.isCorruptionParticles()) {
					CorruptionEffects.spawnCorruptionParticles(world, player, distanceFromSpawn);
				}

				// Play corruption ambient sounds (if enabled)
				if (config.isCorruptionSounds()) {
					CorruptionEffects.playCorruptionAmbience(player, distanceFromSpawn);
				}
			}
		}

		// Apply squad bonuses to all squad members in the world
		// This runs every tick but the manager only processes every 5 seconds
		for (Entity entity : world.iterateEntities()) {
			if (entity instanceof MobEntity mob) {
				SquadManager.applySquadBonuses(mob, world.getTime(), config.getSquadBonusStrength());
			}
		}

		// Tick death penalty handler for grave marker cleanup
		if (config.isDeathPenaltiesEnabled()) {
			deathPenaltyHandler.tick(world);
		}

		// Tick warding totem handler for active zones
		if (config.isMerchantsEnabled()) {
			wardingTotemHandler.tick(world);
		}
	}


	/**
	 * Spawns a powerful "Titan" boss mob at extreme distances.
	 * Titans have massive health, enchanted equipment, and drop special loot.
	 *
	 * @param world The server world
	 * @param playerPos Player position for spawning near
	 * @param distanceFromSpawn Distance from spawn for scaling
	 */
	private static void spawnTitanBoss(ServerWorld world, BlockPos playerPos, double distanceFromSpawn) {
		// Random position 20-40 blocks from player
		int offsetX = (world.random.nextInt(40) + 20) * (world.random.nextBoolean() ? 1 : -1);
		int offsetZ = (world.random.nextInt(40) + 20) * (world.random.nextBoolean() ? 1 : -1);

		int x = playerPos.getX() + offsetX;
		int z = playerPos.getZ() + offsetZ;
		int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

		BlockPos spawnPos = new BlockPos(x, y, z);

		// Select boss type (Giant Zombie or Armored Skeleton)
		EntityType<?> bossType = world.random.nextBoolean() ? EntityType.ZOMBIE : EntityType.SKELETON;
		Entity entity = bossType.spawn(world, spawnPos, SpawnReason.EVENT);

		if (entity instanceof MobEntity mob) {
			// Set custom name
			String[] titanNames = {"Titan Warlord", "Ancient Guardian", "Void Reaver", "Dread Champion", "Eternal Sentinel"};
			String bossName = titanNames[world.random.nextInt(titanNames.length)];
			mob.setCustomName(Text.literal("§4§l" + bossName)); // Red, bold text
			mob.setCustomNameVisible(true);

			// Massive health boost (10x base health)
			if (mob.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
				double baseHealth = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
				double bossHealth = baseHealth * 10.0;
				mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(bossHealth);
				mob.setHealth((float) bossHealth);
			}

			// Increased damage
			if (mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
				double baseDamage = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();
				mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(baseDamage * 3.0);
			}

			// Diamond equipment (powerful enough without enchantments due to boss stats)
			mob.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
			mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
			mob.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
			mob.equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
			mob.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));

			// Make equipment not drop (keep for visual effect)
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				mob.setEquipmentDropChance(slot, 0.1f); // 10% chance to drop gear
			}

			// Add glowing effect
			mob.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));

			// Add resistance and strength
			mob.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, Integer.MAX_VALUE, 1, false, false));
			mob.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, Integer.MAX_VALUE, 1, false, false));

			// Prevent despawning
			mob.setPersistent();

			LOGGER.info("Spawned Titan Boss '{}' at distance {} blocks from spawn!", bossName, (int) distanceFromSpawn);
		}
	}

	/**
	 * Selects a mob type to spawn based on distance from spawn.
	 * Uses configurable progression thresholds from MobProgressionPreset.
	 *
	 * @param distanceFromSpawn Distance from world spawn
	 * @param random Random instance for mob selection
	 * @return EntityType to spawn
	 */
	private static EntityType<?> getMobTypeForDistance(double distanceFromSpawn, net.minecraft.util.math.random.Random random) {
		// Get dynamic thresholds from config
		var thresholds = config.getMobThresholds();

		// Slimes only (before zombies threshold)
		if (distanceFromSpawn < thresholds.zombies()) {
			return EntityType.SLIME;
		}

		// Slimes + Zombies (before creepers threshold)
		if (distanceFromSpawn < thresholds.creepers()) {
			return random.nextFloat() < 0.5 ? EntityType.SLIME : EntityType.ZOMBIE;
		}

		// Slimes + Zombies + Creepers (before skeletons threshold)
		if (distanceFromSpawn < thresholds.skeletons()) {
			float rand = random.nextFloat();
			if (rand < 0.35) return EntityType.SLIME;
			if (rand < 0.7) return EntityType.ZOMBIE;
			return EntityType.CREEPER;
		}

		// Add Skeletons (before spiders threshold)
		if (distanceFromSpawn < thresholds.spiders()) {
			float rand = random.nextFloat();
			if (rand < 0.25) return EntityType.SLIME;
			if (rand < 0.5) return EntityType.ZOMBIE;
			if (rand < 0.75) return EntityType.CREEPER;
			return EntityType.SKELETON;
		}

		// Add Spiders (before endermen threshold)
		if (distanceFromSpawn < thresholds.endermen()) {
			float rand = random.nextFloat();
			if (rand < 0.2) return EntityType.SLIME;
			if (rand < 0.4) return EntityType.ZOMBIE;
			if (rand < 0.6) return EntityType.CREEPER;
			if (rand < 0.8) return EntityType.SKELETON;
			return EntityType.SPIDER;
		}

		// All mobs + Endermen
		float rand = random.nextFloat();
		if (rand < 0.15) return EntityType.SLIME;
		if (rand < 0.3) return EntityType.ZOMBIE;
		if (rand < 0.5) return EntityType.CREEPER;
		if (rand < 0.7) return EntityType.SKELETON;
		if (rand < 0.9) return EntityType.SPIDER;
		return EntityType.ENDERMAN;
	}

	public static DistanceConfig getConfig() {
		return config;
	}

	public static AdvancementManager getAdvancementManager() {
		return advancementManager;
	}

	public static WaveManager getWaveManager() {
		return waveManager;
	}

	public static SafeHavenManager getSafeHavenManager() {
		return safeHavenManager;
	}

	public static RetreatManager getRetreatManager() {
		return retreatManager;
	}

	public static DeathPenaltyHandler getDeathPenaltyHandler() {
		return deathPenaltyHandler;
	}

	public static ArtifactManager getArtifactManager() {
		return artifactManager;
	}

	public static MerchantManager getMerchantManager() {
		return merchantManager;
	}

	public static WardingTotemHandler getWardingTotemHandler() {
		return wardingTotemHandler;
	}

	public static OutpostManager getOutpostManager() {
		return outpostManager;
	}

	public static GauntletManager getGauntletManager() {
		return gauntletManager;
	}

	public static BenefactorManager getBenefactorManager() {
		return benefactorManager;
	}

	/**
	 * Marks undead mobs as void-touched, making them immune to sunlight.
	 * Void-touched mobs are corrupted by the distance and no longer bound by natural laws.
	 *
	 * @param mob The mob to mark
	 * @param world The world
	 * @param distanceFromSpawn Distance from spawn
	 */
	private static void preventSunlightBurning(MobEntity mob, ServerWorld world, double distanceFromSpawn) {
		// Only apply to undead mobs that burn in sunlight
		if (mob.getType() != EntityType.ZOMBIE &&
		    mob.getType() != EntityType.SKELETON &&
		    mob.getType() != EntityType.STRAY) {
			return;
		}

		// Mark mob as void-touched (enables sunlight immunity via mixin)
		net.joellithgow.distance.voidtouched.VoidTouchedManager.markAsVoidTouched(mob);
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

	/**
	 * Gives the player the Patchouli guidebook on first join.
	 * The book is only given once per player.
	 *
	 * @param player The player to give the book to
	 */
	private static void giveGuidebook(ServerPlayerEntity player) {
		// Check if Patchouli is loaded
		if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("patchouli")) {
			LOGGER.debug("Patchouli not loaded - skipping guidebook");
			return;
		}

		// Check if player already has the guidebook
		String bookId = "going_the_distance:distance_guide";
		boolean hasBook = false;

		for (ItemStack stack : player.getInventory().main) {
			if (stack.isEmpty()) continue;

			// Check if this is a Patchouli guide book for our mod using data components
			NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
			if (customData != null) {
				net.minecraft.nbt.NbtCompound nbt = customData.copyNbt();
				if (bookId.equals(nbt.getString("patchouli:book"))) {
					hasBook = true;
					break;
				}
			}
		}

		// Give book if player doesn't have it
		if (!hasBook) {
			try {
				// Create Patchouli guide book using Identifier
				net.minecraft.util.Identifier patchouliBookId = net.minecraft.util.Identifier.of("patchouli", "guide_book");
				net.minecraft.item.Item patchouliBook = net.minecraft.registry.Registries.ITEM.get(patchouliBookId);

				if (patchouliBook != null && patchouliBook != Items.AIR) {
					ItemStack bookStack = new ItemStack(patchouliBook);

					// Create NBT compound and set the book ID
					net.minecraft.nbt.NbtCompound nbt = new net.minecraft.nbt.NbtCompound();
					nbt.putString("patchouli:book", bookId);

					// Set custom data component
					bookStack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

					// Give book to player
					if (!player.giveItemStack(bookStack)) {
						// If inventory is full, drop at player's feet
						player.dropItem(bookStack, false);
					}

					player.sendMessage(Text.literal("§6[Guide] §fYou received the Distance Survival Guide! Press your use key while holding it to read."), false);
					LOGGER.info("Gave {} the Patchouli guidebook", player.getName().getString());
				}
			} catch (Exception e) {
				LOGGER.warn("Failed to give Patchouli guidebook to {}: {}", player.getName().getString(), e.getMessage());
			}
		}
	}
}
