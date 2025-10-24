package net.joellithgow.distance;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import dev.isxander.yacl3.api.*;
import dev.isxander.yacl3.api.controller.*;
import net.joellithgow.distance.config.DistanceConfig;
import net.minecraft.text.Text;

/**
 * Mod Menu integration for "He's Going the Distance"
 * Provides a YACL-based configuration screen accessible from the Mod Menu.
 */
public class ModMenuIntegration implements ModMenuApi {

	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> {
			DistanceConfig config = GoingTheDistance.getConfig();

			return YetAnotherConfigLib.createBuilder()
					.title(Text.literal("He's Going the Distance - Config"))
					.category(createCoreDifficultyCategory(config))
					.category(createCombatSystemsCategory(config))
					.category(createSafeZonesCategory(config))
					.category(createSurvivalCategory(config))
					.category(createWorldFeaturesCategory(config))
					.category(createCorruptionCategory(config))
					.category(createOutpostsGauntletsCategory(config))
					.build()
					.generateScreen(parent);
		};
	}

	/**
	 * Core Difficulty Settings Category
	 */
	private ConfigCategory createCoreDifficultyCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Core Difficulty"))
				.tooltip(Text.literal("Basic distance-based scaling and mob stat multipliers"))
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Base Distance (blocks per tier)"))
						.description(OptionDescription.of(Text.literal("Distance in blocks for each difficulty tier increase\nLower = faster difficulty scaling")))
						.binding(
								150.0,
								config::getBaseDistance,
								config::setBaseDistance
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(50.0, 1000.0)
								.step(50.0)
								.formatValue(v -> Text.literal(String.format("%.0f blocks", v))))
						.build())
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Health Per Tier"))
						.description(OptionDescription.of(Text.literal("Health multiplier increase per tier\n0.15 = +15% health per tier")))
						.binding(
								0.15,
								config::getHealthMultiplierPerTier,
								config::setHealthMultiplierPerTier
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(0.0, 2.0)
								.step(0.05)
								.formatValue(v -> Text.literal(String.format("+%.0f%%", v * 100))))
						.build())
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Damage Per Tier"))
						.description(OptionDescription.of(Text.literal("Damage multiplier increase per tier\n0.10 = +10% damage per tier")))
						.binding(
								0.10,
								config::getDamageMultiplierPerTier,
								config::setDamageMultiplierPerTier
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(0.0, 2.0)
								.step(0.05)
								.formatValue(v -> Text.literal(String.format("+%.0f%%", v * 100))))
						.build())
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Spawn Rate Per Tier"))
						.description(OptionDescription.of(Text.literal("Spawn rate multiplier increase per tier\n0.25 = +25% spawn rate per tier")))
						.binding(
								0.25,
								config::getSpawnRateMultiplierPerTier,
								config::setSpawnRateMultiplierPerTier
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(0.0, 2.0)
								.step(0.05)
								.formatValue(v -> Text.literal(String.format("+%.0f%%", v * 100))))
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Mob Progression"))
						.description(OptionDescription.of(Text.literal("When different mob types start appearing")))
						.option(Option.<String>createBuilder()
								.name(Text.literal("Progression Preset"))
								.description(OptionDescription.of(Text.literal(
									"Controls when new mob types appear:\n" +
									"Gentle = slow tutorial\n" +
									"Balanced = standard\n" +
									"Immediate = fast action\n" +
									"Chaos = all mobs from start\n" +
									"Custom = use speed slider"
								)))
								.binding(
										"BALANCED",
										config::getMobProgressionPreset,
										config::setMobProgressionPreset
								)
								.controller(opt -> CyclingListControllerBuilder.create(opt)
										.values(java.util.Arrays.asList(
											"GENTLE_INTRODUCTION",
											"BALANCED",
											"IMMEDIATE_PRESSURE",
											"CHAOS_MODE",
											"CUSTOM"
										))
										.formatValue(v -> {
											try {
												return Text.literal(net.joellithgow.distance.config.MobProgressionPreset.valueOf(v).getDisplayName());
											} catch (IllegalArgumentException e) {
												return Text.literal(v);
											}
										}))
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Progression Speed (Custom)"))
								.description(OptionDescription.of(Text.literal("Speed multiplier for custom progression\n0.5x = slower, 2x = faster\nOnly used when preset is Custom")))
								.binding(
										1.0,
										config::getProgressionSpeedMultiplier,
										config::setProgressionSpeedMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.1, 5.0)
										.step(0.1)
										.formatValue(v -> Text.literal(String.format("%.1fx", v))))
								.available("CUSTOM".equals(config.getMobProgressionPreset()))
								.build())
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Maximum Multipliers"))
						.description(OptionDescription.of(Text.literal("Caps to prevent insane values at extreme distances")))
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Max Health Multiplier"))
								.description(OptionDescription.of(Text.literal("Maximum total health multiplier")))
								.binding(
										20.0,
										config::getMaxHealthMultiplier,
										config::setMaxHealthMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(1.0, 50.0)
										.step(1.0)
										.formatValue(v -> Text.literal(String.format("%.0fx", v))))
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Max Damage Multiplier"))
								.description(OptionDescription.of(Text.literal("Maximum total damage multiplier")))
								.binding(
										10.0,
										config::getMaxDamageMultiplier,
										config::setMaxDamageMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(1.0, 50.0)
										.step(1.0)
										.formatValue(v -> Text.literal(String.format("%.0fx", v))))
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Max Spawn Rate Multiplier"))
								.description(OptionDescription.of(Text.literal("Maximum total spawn rate multiplier")))
								.binding(
										50.0,
										config::getMaxSpawnRateMultiplier,
										config::setMaxSpawnRateMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(1.0, 100.0)
										.step(1.0)
										.formatValue(v -> Text.literal(String.format("%.0fx", v))))
								.build())
						.build())
				.build();
	}

	/**
	 * Combat Systems Category (Waves, Squads, Champions)
	 */
	private ConfigCategory createCombatSystemsCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Combat Systems"))
				.tooltip(Text.literal("Wave assaults, squad formations, and champion encounters"))
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Wave System"))
						.description(OptionDescription.of(Text.literal("Coordinated assault waves at high distances")))
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Min Distance for Waves"))
								.description(OptionDescription.of(Text.literal("Distance where wave system activates")))
								.binding(
										1500.0,
										config::getMinDistanceForWaves,
										config::setMinDistanceForWaves
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.0, 5000.0)
										.step(100.0)
										.formatValue(v -> Text.literal(String.format("%.0f blocks", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Wave Interval (seconds)"))
								.description(OptionDescription.of(Text.literal("Time between wave assaults")))
								.binding(
										120,
										config::getWaveIntervalSeconds,
										config::setWaveIntervalSeconds
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(30, 600)
										.step(10)
										.formatValue(v -> Text.literal(String.format("%d sec", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Breathing Room (seconds)"))
								.description(OptionDescription.of(Text.literal("Reduced spawning after wave")))
								.binding(
										30,
										config::getBreathingRoomSeconds,
										config::setBreathingRoomSeconds
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(0, 120)
										.step(5)
										.formatValue(v -> Text.literal(String.format("%d sec", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Min Wave Size"))
								.description(OptionDescription.of(Text.literal("Minimum mobs per wave")))
								.binding(
										5,
										config::getMinWaveSize,
										config::setMinWaveSize
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 50)
										.step(1))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Max Wave Size"))
								.description(OptionDescription.of(Text.literal("Maximum mobs per wave")))
								.binding(
										15,
										config::getMaxWaveSize,
										config::setMaxWaveSize
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 100)
										.step(1))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Boss Wave Interval"))
								.description(OptionDescription.of(Text.literal("Boss wave every N waves")))
								.binding(
										10,
										config::getBossWaveInterval,
										config::setBossWaveInterval
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 50)
										.step(1)
										.formatValue(v -> Text.literal(String.format("Every %d waves", v))))
								.build())
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Squad System"))
						.description(OptionDescription.of(Text.literal("Tactical squad formations with bonuses")))
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Squad Spawn Chance"))
								.description(OptionDescription.of(Text.literal("Chance to spawn squad instead of individual")))
								.binding(
										0.4,
										config::getSquadSpawnChance,
										config::setSquadSpawnChance
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.0, 1.0)
										.step(0.05)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Squad Bonus Strength"))
								.description(OptionDescription.of(Text.literal("Strength level for formation bonuses\n0 = Strength I, 1 = Strength II, etc.")))
								.binding(
										0,
										config::getSquadBonusStrength,
										config::setSquadBonusStrength
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(0, 4)
										.step(1)
										.formatValue(v -> Text.literal(String.format("Level %d", v + 1))))
								.build())
						.build())
				.build();
	}

	/**
	 * Safe Zones Category (Safe Havens and Outpost info)
	 */
	private ConfigCategory createSafeZonesCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Safe Zones"))
				.tooltip(Text.literal("Safe Haven platforms and protection zones"))
				.option(Option.<Boolean>createBuilder()
						.name(Text.literal("Enable Safe Havens"))
						.description(OptionDescription.of(Text.literal("Generate safe platforms at intervals")))
						.binding(
								true,
								config::isSafeHavensEnabled,
								config::setSafeHavensEnabled
						)
						.controller(TickBoxControllerBuilder::create)
						.build())
				.option(Option.<Integer>createBuilder()
						.name(Text.literal("Safe Haven Interval"))
						.description(OptionDescription.of(Text.literal("Blocks between safe havens")))
						.binding(
								2500,
								config::getSafeHavenInterval,
								config::setSafeHavenInterval
						)
						.controller(opt -> IntegerSliderControllerBuilder.create(opt)
								.range(500, 10000)
								.step(100)
								.formatValue(v -> Text.literal(String.format("%d blocks", v))))
						.build())
				.option(Option.<Integer>createBuilder()
						.name(Text.literal("Safe Zone Radius"))
						.description(OptionDescription.of(Text.literal("Protection radius around safe havens")))
						.binding(
								50,
								config::getSafeZoneRadius,
								config::setSafeZoneRadius
						)
						.controller(opt -> IntegerSliderControllerBuilder.create(opt)
								.range(10, 200)
								.step(5)
								.formatValue(v -> Text.literal(String.format("%d blocks", v))))
						.build())
				.option(Option.<Integer>createBuilder()
						.name(Text.literal("Min Distance for First Haven"))
						.description(OptionDescription.of(Text.literal("Minimum distance from spawn for first safe haven")))
						.binding(
								1000,
								config::getSafeHavenMinDistance,
								config::setSafeHavenMinDistance
						)
						.controller(opt -> IntegerSliderControllerBuilder.create(opt)
								.range(0, 5000)
								.step(100)
								.formatValue(v -> Text.literal(String.format("%d blocks", v))))
						.build())
				.option(Option.<Integer>createBuilder()
						.name(Text.literal("Regeneration Level"))
						.description(OptionDescription.of(Text.literal("Regeneration buff level in safe zones\n0 = Regen I, 1 = Regen II, etc.")))
						.binding(
								0,
								config::getRegenerationAmplifier,
								config::setRegenerationAmplifier
						)
						.controller(opt -> IntegerSliderControllerBuilder.create(opt)
								.range(0, 3)
								.step(1)
								.formatValue(v -> Text.literal(String.format("Regen %s", v == 0 ? "I" : v == 1 ? "II" : v == 2 ? "III" : "IV"))))
						.build())
				.build();
	}

	/**
	 * Survival & Death Category (Retreat mechanics, death penalties)
	 */
	private ConfigCategory createSurvivalCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Survival & Death"))
				.tooltip(Text.literal("Retreat mechanics and distance-based death penalties"))
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Retreat Mechanics"))
						.description(OptionDescription.of(Text.literal("Last Stand buff when retreating toward spawn")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Retreat Mechanics"))
								.description(OptionDescription.of(Text.literal("Last Stand buff when low HP and retreating")))
								.binding(
										true,
										config::isRetreatMechanicsEnabled,
										config::setRetreatMechanicsEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Last Stand Health Threshold"))
								.description(OptionDescription.of(Text.literal("Health percentage to activate Last Stand")))
								.binding(
										0.3,
										config::getLastStandHealthThreshold,
										config::setLastStandHealthThreshold
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.1, 0.9)
										.step(0.05)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Death Penalties"))
						.description(OptionDescription.of(Text.literal("Zone-based penalties for dying at distance")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Death Penalties"))
								.description(OptionDescription.of(Text.literal("Enable distance-based death consequences")))
								.binding(
										true,
										config::isDeathPenaltiesEnabled,
										config::setDeathPenaltiesEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Float>createBuilder()
								.name(Text.literal("Zone 2 XP Loss (3000-5000 blocks)"))
								.description(OptionDescription.of(Text.literal("Percentage of XP lost on death")))
								.binding(
										0.25f,
										config::getZone2XpLossPercent,
										config::setZone2XpLossPercent
								)
								.controller(opt -> FloatSliderControllerBuilder.create(opt)
										.range(0.0f, 1.0f)
										.step(0.05f)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.option(Option.<Float>createBuilder()
								.name(Text.literal("Zone 3 XP Loss (5000-8000 blocks)"))
								.description(OptionDescription.of(Text.literal("Percentage of XP lost on death")))
								.binding(
										0.50f,
										config::getZone3XpLossPercent,
										config::setZone3XpLossPercent
								)
								.controller(opt -> FloatSliderControllerBuilder.create(opt)
										.range(0.0f, 1.0f)
										.step(0.05f)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.option(Option.<Float>createBuilder()
								.name(Text.literal("Zone 4 XP Loss (8000+ blocks)"))
								.description(OptionDescription.of(Text.literal("Percentage of XP lost on death")))
								.binding(
										0.75f,
										config::getZone4XpLossPercent,
										config::setZone4XpLossPercent
								)
								.controller(opt -> FloatSliderControllerBuilder.create(opt)
										.range(0.0f, 1.0f)
										.step(0.05f)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.option(Option.<Float>createBuilder()
								.name(Text.literal("Zone 4 Item Deletion Chance"))
								.description(OptionDescription.of(Text.literal("Chance for items to be deleted on death")))
								.binding(
										0.10f,
										config::getZone4ItemDeletionChance,
										config::setZone4ItemDeletionChance
								)
								.controller(opt -> FloatSliderControllerBuilder.create(opt)
										.range(0.0f, 1.0f)
										.step(0.05f)
										.formatValue(v -> Text.literal(String.format("%.0f%%", v * 100))))
								.build())
						.build())
				.build();
	}

	/**
	 * World Features Category (Artifacts, Merchants)
	 */
	private ConfigCategory createWorldFeaturesCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("World Features"))
				.tooltip(Text.literal("Artifacts, merchants, and special encounters"))
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Artifact System"))
						.description(OptionDescription.of(Text.literal("Power-up artifacts at high distances")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Artifacts"))
								.description(OptionDescription.of(Text.literal("Spawn artifact power-ups")))
								.binding(
										true,
										config::isArtifactsEnabled,
										config::setArtifactsEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Min Distance for Artifacts"))
								.description(OptionDescription.of(Text.literal("Distance where artifacts start spawning")))
								.binding(
										1500.0,
										config::getArtifactMinDistance,
										config::setArtifactMinDistance
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.0, 5000.0)
										.step(100.0)
										.formatValue(v -> Text.literal(String.format("%.0f blocks", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Despawn Timer (minutes)"))
								.description(OptionDescription.of(Text.literal("Minutes before uncollected artifacts despawn")))
								.binding(
										5,
										config::getArtifactDespawnMinutes,
										config::setArtifactDespawnMinutes
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 30)
										.step(1)
										.formatValue(v -> Text.literal(String.format("%d min", v))))
								.build())
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Merchant Travelers"))
						.description(OptionDescription.of(Text.literal("Wandering merchant NPCs with trades")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Merchants"))
								.description(OptionDescription.of(Text.literal("Spawn merchant NPCs")))
								.binding(
										true,
										config::isMerchantsEnabled,
										config::setMerchantsEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Spawn Interval (minutes)"))
								.description(OptionDescription.of(Text.literal("Time between merchant spawns")))
								.binding(
										10,
										config::getMerchantSpawnIntervalMinutes,
										config::setMerchantSpawnIntervalMinutes
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 60)
										.step(1)
										.formatValue(v -> Text.literal(String.format("%d min", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Despawn Timer (minutes)"))
								.description(OptionDescription.of(Text.literal("Minutes before merchant despawns")))
								.binding(
										10,
										config::getMerchantDespawnMinutes,
										config::setMerchantDespawnMinutes
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 60)
										.step(1)
										.formatValue(v -> Text.literal(String.format("%d min", v))))
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Trade Price Multiplier"))
								.description(OptionDescription.of(Text.literal("Adjust all merchant trade prices")))
								.binding(
										1.0,
										config::getMerchantTradePriceMultiplier,
										config::setMerchantTradePriceMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.1, 5.0)
										.step(0.1)
										.formatValue(v -> Text.literal(String.format("%.1fx", v))))
								.build())
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Merchant Vulnerability"))
								.description(OptionDescription.of(Text.literal("Allow mobs to attack merchants")))
								.binding(
										true,
										config::isMerchantVulnerability,
										config::setMerchantVulnerability
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.build())
				.build();
	}

	/**
	 * Environmental Corruption Category
	 */
	private ConfigCategory createCorruptionCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Corruption"))
				.tooltip(Text.literal("Environmental corruption effects at extreme distances"))
				.option(Option.<Boolean>createBuilder()
						.name(Text.literal("Enable Corruption"))
						.description(OptionDescription.of(Text.literal("Enable environmental corruption system")))
						.binding(
								true,
								config::isCorruptionEnabled,
								config::setCorruptionEnabled
						)
						.controller(TickBoxControllerBuilder::create)
						.build())
				.option(Option.<Boolean>createBuilder()
						.name(Text.literal("Sky Effects"))
						.description(OptionDescription.of(Text.literal("Change sky color at high distances")))
						.binding(
								true,
								config::isCorruptionSkyEffects,
								config::setCorruptionSkyEffects
						)
						.controller(TickBoxControllerBuilder::create)
						.build())
				.option(Option.<Boolean>createBuilder()
						.name(Text.literal("Particle Effects"))
						.description(OptionDescription.of(Text.literal("Spawn ambient corruption particles")))
						.binding(
								true,
								config::isCorruptionParticles,
								config::setCorruptionParticles
						)
						.controller(TickBoxControllerBuilder::create)
						.build())
				.option(Option.<Boolean>createBuilder()
						.name(Text.literal("Sound Effects"))
						.description(OptionDescription.of(Text.literal("Play ambient corruption sounds")))
						.binding(
								true,
								config::isCorruptionSounds,
								config::setCorruptionSounds
						)
						.controller(TickBoxControllerBuilder::create)
						.build())
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Corruption Intensity"))
						.description(OptionDescription.of(Text.literal("Multiplier for corruption effect intensity")))
						.binding(
								1.0,
								config::getCorruptionIntensityMultiplier,
								config::setCorruptionIntensityMultiplier
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(0.0, 3.0)
								.step(0.1)
								.formatValue(v -> Text.literal(String.format("%.1fx", v))))
						.build())
				.option(Option.<Double>createBuilder()
						.name(Text.literal("Particle Density"))
						.description(OptionDescription.of(Text.literal("Multiplier for particle spawn rate")))
						.binding(
								1.0,
								config::getCorruptionParticleDensity,
								config::setCorruptionParticleDensity
						)
						.controller(opt -> DoubleSliderControllerBuilder.create(opt)
								.range(0.0, 3.0)
								.step(0.1)
								.formatValue(v -> Text.literal(String.format("%.1fx", v))))
						.build())
				.build();
	}

	/**
	 * Outposts & Gauntlets Category
	 */
	private ConfigCategory createOutpostsGauntletsCategory(DistanceConfig config) {
		return ConfigCategory.createBuilder()
				.name(Text.literal("Outposts & Gauntlets"))
				.tooltip(Text.literal("Supply line outposts and gauntlet encounter arenas"))
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Supply Line Outposts"))
						.description(OptionDescription.of(Text.literal("Buildable outposts with supply chests and safe zones")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Outposts"))
								.description(OptionDescription.of(Text.literal("Enable supply line outpost system")))
								.binding(
										true,
										config::isOutpostsEnabled,
										config::setOutpostsEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Siege Interval (minutes)"))
								.description(OptionDescription.of(Text.literal("Time between siege events")))
								.binding(
										5,
										config::getSiegeIntervalMinutes,
										config::setSiegeIntervalMinutes
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 60)
										.step(1)
										.formatValue(v -> Text.literal(String.format("%d min", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Max Outposts Per Player"))
								.description(OptionDescription.of(Text.literal("Maximum number of outposts per player")))
								.binding(
										5,
										config::getMaxOutpostsPerPlayer,
										config::setMaxOutpostsPerPlayer
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(1, 20)
										.step(1))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Outpost Safe Zone Radius"))
								.description(OptionDescription.of(Text.literal("Protection radius around outposts")))
								.binding(
										60,
										config::getOutpostSafeZoneRadius,
										config::setOutpostSafeZoneRadius
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(10, 200)
										.step(5)
										.formatValue(v -> Text.literal(String.format("%d blocks", v))))
								.build())
						.build())
				.group(OptionGroup.createBuilder()
						.name(Text.literal("Gauntlet Encounter Arenas"))
						.description(OptionDescription.of(Text.literal("Challenge arenas at specific distances")))
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Enable Gauntlets"))
								.description(OptionDescription.of(Text.literal("Enable gauntlet encounter arenas")))
								.binding(
										true,
										config::isGauntletsEnabled,
										config::setGauntletsEnabled
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Difficulty Multiplier"))
								.description(OptionDescription.of(Text.literal("Adjust gauntlet encounter difficulty")))
								.binding(
										1.0,
										config::getGauntletDifficultyMultiplier,
										config::setGauntletDifficultyMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.1, 5.0)
										.step(0.1)
										.formatValue(v -> Text.literal(String.format("%.1fx", v))))
								.build())
						.option(Option.<Integer>createBuilder()
								.name(Text.literal("Retry Cooldown (minutes)"))
								.description(OptionDescription.of(Text.literal("Time before can retry failed gauntlet")))
								.binding(
										10,
										config::getGauntletRetryCooldownMinutes,
										config::setGauntletRetryCooldownMinutes
								)
								.controller(opt -> IntegerSliderControllerBuilder.create(opt)
										.range(0, 60)
										.step(1)
										.formatValue(v -> Text.literal(String.format("%d min", v))))
								.build())
						.option(Option.<Boolean>createBuilder()
								.name(Text.literal("Arena Barriers"))
								.description(OptionDescription.of(Text.literal("Prevent escaping arena during encounter")))
								.binding(
										true,
										config::isGauntletBarriers,
										config::setGauntletBarriers
								)
								.controller(TickBoxControllerBuilder::create)
								.build())
						.option(Option.<Double>createBuilder()
								.name(Text.literal("Loot Multiplier"))
								.description(OptionDescription.of(Text.literal("Adjust gauntlet loot quantity")))
								.binding(
										1.0,
										config::getGauntletLootMultiplier,
										config::setGauntletLootMultiplier
								)
								.controller(opt -> DoubleSliderControllerBuilder.create(opt)
										.range(0.1, 5.0)
										.step(0.1)
										.formatValue(v -> Text.literal(String.format("%.1fx", v))))
								.build())
						.build())
				.build();
	}
}
