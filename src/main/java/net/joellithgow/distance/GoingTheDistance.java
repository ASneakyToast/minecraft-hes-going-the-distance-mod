package net.joellithgow.distance;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.joellithgow.distance.achievements.AdvancementManager;
import net.joellithgow.distance.config.DistanceConfig;
import net.joellithgow.distance.events.DistanceEventManager;
import net.joellithgow.distance.events.types.MilestoneWarningEvent;
import net.joellithgow.distance.events.types.WandererTaleEvent;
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

		// Register milestone warning events
		for (MilestoneWarningEvent event : MilestoneWarningEvent.createAll()) {
			eventManager.registerEvent(event);
		}

		// Register wanderer tale event
		eventManager.registerEvent(new WandererTaleEvent());

		LOGGER.info("Registered {} distance events", 6); // 5 milestones + 1 wanderer tale

		// Register entity death event for combat achievements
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

					// Check if it's a Titan boss (has custom name starting with color code)
					String customName = entity.getCustomName() != null ? entity.getCustomName().getString() : "";
					boolean isTitan = customName.contains("§4§l");

					if (isTitan) {
						advancementManager.onTitanKilled(player);
					} else {
						advancementManager.checkCombatAchievements(player, distanceFromSpawn);
					}
				}
			}
		});

		// Register player disconnect event to save achievement data
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			// Save data periodically on respawn
			advancementManager.savePlayerData(newPlayer.getUuid());
		});

		// Register player disconnect to save and cleanup achievement data
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			advancementManager.onPlayerDisconnect(handler.getPlayer().getUuid());
			LOGGER.debug("Saved achievement data for disconnecting player: {}", handler.getPlayer().getName().getString());
		});

		// Register server shutdown to save all achievement data
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			LOGGER.info("Server stopping - saving all achievement data...");
			advancementManager.saveAllPlayerData();
			LOGGER.info("Achievement data saved successfully");
		});

		// Register tick event for extra spawns and event checking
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
					// Select mob type based on distance
					EntityType<?> mobType = getMobTypeForDistance(distanceFromSpawn, world.random);
					mobType.spawn(world, spawnAtPos, SpawnReason.NATURAL);
				}
			}

			// Boss mob spawning at extreme distances (8000+ blocks)
			if (distanceFromSpawn >= 8000) {
				// 1% chance per second to spawn a boss
				if (world.random.nextFloat() < 0.01) {
					spawnTitanBoss(world, playerPos, distanceFromSpawn);
				}
			}

			// Atmospheric effects based on distance
			spawnAtmosphericEffects(world, player, playerPos, distanceFromSpawn);
		}
	}

	/**
	 * Spawns atmospheric particles and sounds based on distance from spawn.
	 * Creates an increasingly ominous atmosphere as players venture farther.
	 *
	 * @param world The server world
	 * @param player The player
	 * @param playerPos Player position
	 * @param distanceFromSpawn Distance from spawn
	 */
	private static void spawnAtmosphericEffects(ServerWorld world, ServerPlayerEntity player, BlockPos playerPos, double distanceFromSpawn) {
		// Light effects at 3000+ blocks
		if (distanceFromSpawn >= 3000) {
			// Spawn floating particles around player
			if (world.random.nextFloat() < 0.3) {
				double offsetX = (world.random.nextDouble() - 0.5) * 10;
				double offsetY = world.random.nextDouble() * 3;
				double offsetZ = (world.random.nextDouble() - 0.5) * 10;

				world.spawnParticles(
						ParticleTypes.SMOKE,
						playerPos.getX() + offsetX,
						playerPos.getY() + offsetY,
						playerPos.getZ() + offsetZ,
						1, 0, 0, 0, 0.01
				);
			}

			// Occasional ambient sound
			if (world.random.nextFloat() < 0.05) {
				player.playSoundToPlayer(SoundEvents.AMBIENT_CAVE.value(), SoundCategory.AMBIENT, 0.5f, 0.8f);
			}
		}

		// Moderate effects at 5000+ blocks
		if (distanceFromSpawn >= 5000) {
			// More ominous particles
			if (world.random.nextFloat() < 0.4) {
				double offsetX = (world.random.nextDouble() - 0.5) * 12;
				double offsetY = world.random.nextDouble() * 4;
				double offsetZ = (world.random.nextDouble() - 0.5) * 12;

				// Dark smoke and occasional soul fire particles
				if (world.random.nextBoolean()) {
					world.spawnParticles(
							ParticleTypes.LARGE_SMOKE,
							playerPos.getX() + offsetX,
							playerPos.getY() + offsetY,
							playerPos.getZ() + offsetZ,
							2, 0, 0, 0, 0.02
					);
				} else {
					world.spawnParticles(
							ParticleTypes.SOUL_FIRE_FLAME,
							playerPos.getX() + offsetX,
							playerPos.getY() + offsetY,
							playerPos.getZ() + offsetZ,
							1, 0, 0.1, 0, 0.01
					);
				}
			}

			// Creepy sounds
			if (world.random.nextFloat() < 0.08) {
				player.playSoundToPlayer(SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 0.3f, 0.6f);
			}
		}

		// Heavy effects at 8000+ blocks
		if (distanceFromSpawn >= 8000) {
			// Thick atmospheric particles
			if (world.random.nextFloat() < 0.6) {
				for (int i = 0; i < 3; i++) {
					double offsetX = (world.random.nextDouble() - 0.5) * 15;
					double offsetY = world.random.nextDouble() * 5;
					double offsetZ = (world.random.nextDouble() - 0.5) * 15;

					// Mix of ominous particles
					ParticleEffect[] ominousParticles = {
							ParticleTypes.SOUL_FIRE_FLAME,
							ParticleTypes.LARGE_SMOKE,
							ParticleTypes.SQUID_INK,
							ParticleTypes.ASH
					};

					ParticleEffect particle = ominousParticles[world.random.nextInt(ominousParticles.length)];

					world.spawnParticles(
							particle,
							playerPos.getX() + offsetX,
							playerPos.getY() + offsetY,
							playerPos.getZ() + offsetZ,
							2, 0.1, 0.1, 0.1, 0.02
					);
				}
			}

			// Frequent ominous sounds
			if (world.random.nextFloat() < 0.12) {
				float rand = world.random.nextFloat();
				if (rand < 0.3) {
					player.playSoundToPlayer(SoundEvents.ENTITY_WITHER_AMBIENT, SoundCategory.HOSTILE, 0.4f, 0.5f);
				} else if (rand < 0.6) {
					player.playSoundToPlayer(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 0.3f, 0.7f);
				} else {
					player.playSoundToPlayer(SoundEvents.AMBIENT_SOUL_SAND_VALLEY_MOOD.value(), SoundCategory.AMBIENT, 0.5f, 0.8f);
				}
			}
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
	 * Different mob varieties appear at different distance tiers:
	 * - 1000-1999: Zombies only
	 * - 2000-2999: Zombies + Creepers
	 * - 3000-4999: Zombies + Creepers + Skeletons
	 * - 5000+: All hostile mobs including Spiders and Endermen
	 *
	 * @param distanceFromSpawn Distance from world spawn
	 * @param random Random instance for mob selection
	 * @return EntityType to spawn
	 */
	private static EntityType<?> getMobTypeForDistance(double distanceFromSpawn, net.minecraft.util.math.random.Random random) {
		// Tier 2-3 (1000-1999 blocks): Zombies only
		if (distanceFromSpawn < 2000) {
			return EntityType.ZOMBIE;
		}

		// Tier 4-5 (2000-2999 blocks): Zombies + Creepers
		if (distanceFromSpawn < 3000) {
			return random.nextFloat() < 0.5 ? EntityType.ZOMBIE : EntityType.CREEPER;
		}

		// Tier 6-9 (3000-4999 blocks): Zombies + Creepers + Skeletons
		if (distanceFromSpawn < 5000) {
			float rand = random.nextFloat();
			if (rand < 0.4) return EntityType.ZOMBIE;
			if (rand < 0.7) return EntityType.CREEPER;
			return EntityType.SKELETON;
		}

		// Tier 10+ (5000+ blocks): All hostile mobs
		float rand = random.nextFloat();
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
