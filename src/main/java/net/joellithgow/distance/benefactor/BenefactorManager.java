package net.joellithgow.distance.benefactor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.achievements.PlayerAchievementData;
import net.joellithgow.distance.retreat.RetreatData;
import net.joellithgow.distance.waves.WaveData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import net.minecraft.village.VillagerProfession;
import net.minecraft.world.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages The Benefactor NPC - a loadout selection menu that appears
 * every time a player spawns or respawns, offering a choice of gear.
 *
 * This creates a roguelight-style loadout menu that helps players
 * survive the harsh distance-based difficulty scaling.
 */
public class BenefactorManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Spawn configuration
    private static final int MIN_SPAWN_DISTANCE = 5;    // Minimum distance from player
    private static final int MAX_SPAWN_DISTANCE = 10;   // Maximum distance from player
    private static final int SPAWN_DELAY_TICKS = 40;     // 2 seconds delay after spawn
    private static final int DESPAWN_TIMEOUT_TICKS = 2 * 60 * 20; // 2 minutes if no interaction
    private static final int SPAWN_COOLDOWN_TICKS = 5 * 20; // 5 seconds between benefactor spawns

    // Data persistence
    private final Path dataPath;
    private final Map<UUID, BenefactorData> playerData;

    // Pending spawns (player UUID -> scheduled spawn time)
    private final Map<UUID, Long> pendingSpawns;

    // Active benefactors (benefactor UUID -> player UUID)
    private final Map<UUID, UUID> activeBenefactors;

    public BenefactorManager(Path dataPath) {
        this.dataPath = dataPath;
        this.playerData = new ConcurrentHashMap<>();
        this.pendingSpawns = new ConcurrentHashMap<>();
        this.activeBenefactors = new ConcurrentHashMap<>();

        // Create data directory
        try {
            Files.createDirectories(dataPath);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to create benefactor data directory", e);
        }
    }

    /**
     * Called when a player joins the server or respawns.
     * Schedules benefactor spawn if cooldown has passed.
     */
    public void onPlayerSpawn(ServerPlayerEntity player) {
        UUID playerUuid = player.getUuid();
        BenefactorData data = getOrCreateData(playerUuid);
        ServerWorld world = (ServerWorld) player.getWorld();
        long currentTime = world.getTime();

        // Update progression data from achievement system
        syncProgressionData(player, data);

        // Check and grant new blessings
        checkAndGrantBlessings(player, data);

        // Apply active blessings
        BlessingSystem.applyBlessings(player, data);

        // Reset rerolls on spawn
        data.resetRerolls();

        // Check spawn cooldown (5 seconds between spawns)
        // Reset cooldown if time went backwards (world reload/restart)
        long timeSinceLastSpawn = currentTime - data.getLastBenefactorSpawnTime();
        if (timeSinceLastSpawn < 0) {
            // World time reset - clear old spawn time
            data.setLastBenefactorSpawnTime(0);
            timeSinceLastSpawn = currentTime;
            GoingTheDistance.LOGGER.debug("Reset benefactor spawn time for player {} (world reload)",
                player.getName().getString());
        }

        if (timeSinceLastSpawn < SPAWN_COOLDOWN_TICKS) {
            GoingTheDistance.LOGGER.debug("Benefactor spawn on cooldown for player {}",
                player.getName().getString());
            return;
        }

        // Despawn old benefactor if one exists
        if (data.hasBenefactorSpawned()) {
            despawnBenefactor(player, world, data, false);
        }

        // Schedule spawn with a short delay to ensure world is fully loaded
        long spawnTime = currentTime + SPAWN_DELAY_TICKS;
        pendingSpawns.put(playerUuid, spawnTime);
        data.setLastBenefactorSpawnTime(currentTime);

        GoingTheDistance.LOGGER.info("Scheduled Benefactor spawn for player {} at time {}",
            player.getName().getString(), spawnTime);
    }

    /**
     * Called when a player joins the server (first spawn).
     */
    public void onPlayerJoin(ServerPlayerEntity player) {
        onPlayerSpawn(player);
    }

    /**
     * Called when a player respawns after death.
     */
    public void onPlayerRespawn(ServerPlayerEntity player) {
        onPlayerSpawn(player);
    }

    /**
     * Main tick method - handles pending spawns and benefactor timeouts.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world) {
        UUID playerUuid = player.getUuid();
        BenefactorData data = getOrCreateData(playerUuid);
        long currentTime = world.getTime();

        // Auto-spawn for singleplayer (fallback if JOIN event didn't fire)
        // This handles the case where local singleplayer doesn't trigger JOIN event
        if (!pendingSpawns.containsKey(playerUuid) &&
            !data.hasBenefactorSpawned() &&
            data.getLastBenefactorSpawnTime() == 0) {

            // Schedule spawn for this player
            long spawnTime = currentTime + SPAWN_DELAY_TICKS;
            pendingSpawns.put(playerUuid, spawnTime);
            data.setLastBenefactorSpawnTime(currentTime);

            GoingTheDistance.LOGGER.info("Auto-scheduling Benefactor spawn for singleplayer {}",
                player.getName().getString());
        }

        // Check pending spawns
        if (pendingSpawns.containsKey(playerUuid)) {
            long spawnTime = pendingSpawns.get(playerUuid);

            if (currentTime >= spawnTime) {
                spawnBenefactor(player, world);
                pendingSpawns.remove(playerUuid);
            }
        }

        // Check benefactor timeout (despawn after 2 minutes no interaction)
        if (data.hasBenefactorSpawned()) {
            long spawnTime = data.getSpawnTime();

            if (currentTime - spawnTime >= DESPAWN_TIMEOUT_TICKS) {
                despawnBenefactor(player, world, data, true);
            }
        }
    }

    /**
     * Spawns The Benefactor NPC near the player.
     */
    private void spawnBenefactor(ServerPlayerEntity player, ServerWorld world) {
        BenefactorData data = getOrCreateData(player.getUuid());

        // Don't spawn if already spawned
        if (data.hasBenefactorSpawned()) {
            return;
        }

        // Find spawn position near player's current location
        BlockPos playerPos = player.getBlockPos();
        BlockPos spawnPos = findSpawnPosition(playerPos, world);

        if (spawnPos == null) {
            GoingTheDistance.LOGGER.warn("Failed to find valid spawn position for Benefactor near spawn");
            // Retry next tick
            pendingSpawns.put(player.getUuid(), world.getTime() + 20);
            return;
        }

        // Spawn villager entity
        VillagerEntity benefactor = EntityType.VILLAGER.spawn(world, spawnPos, SpawnReason.TRIGGERED);

        if (benefactor == null) {
            GoingTheDistance.LOGGER.error("Failed to spawn Benefactor entity");
            return;
        }

        // Configure benefactor
        benefactor.setVillagerData(benefactor.getVillagerData().withProfession(VillagerProfession.NONE));
        benefactor.setCustomName(Text.literal("[The Benefactor]").formatted(Formatting.DARK_PURPLE, Formatting.BOLD));
        benefactor.setCustomNameVisible(true);
        benefactor.setAiDisabled(true); // Immovable
        benefactor.setInvulnerable(true); // Invulnerable

        // Add glowing effect for visibility
        benefactor.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, Integer.MAX_VALUE, 0, false, false));

        // Create trade offers for loadouts
        TradeOfferList offers = createTradeOffers(player);
        benefactor.setOffers(offers);

        // Track this benefactor
        UUID benefactorUuid = benefactor.getUuid();
        data.setBenefactorUuid(benefactorUuid);
        data.setBenefactorSpawnPosition(spawnPos);
        data.setSpawnTime(world.getTime());
        activeBenefactors.put(benefactorUuid, player.getUuid());

        // Spawn visual effects
        spawnBenefactorEffects(world, spawnPos);

        // Send loadout menu message to player
        player.sendMessage(
            Text.literal("The Benefactor appears nearby...").formatted(Formatting.DARK_PURPLE, Formatting.ITALIC),
            false
        );

        player.sendMessage(
            Text.literal("\"Choose your gear wisely...\"").formatted(Formatting.GRAY, Formatting.ITALIC),
            false
        );

        GoingTheDistance.LOGGER.info("Spawned Benefactor at {} for player {}",
            spawnPos, player.getName().getString());
    }

    /**
     * Finds a valid spawn position near the target position.
     */
    private BlockPos findSpawnPosition(BlockPos center, ServerWorld world) {
        Random random = new Random();

        // Try 10 times to find valid position
        for (int attempt = 0; attempt < 10; attempt++) {
            // Random offset from center
            int distance = MIN_SPAWN_DISTANCE + random.nextInt(MAX_SPAWN_DISTANCE - MIN_SPAWN_DISTANCE);
            double angle = random.nextDouble() * Math.PI * 2;

            int offsetX = (int) (Math.cos(angle) * distance);
            int offsetZ = (int) (Math.sin(angle) * distance);

            int x = center.getX() + offsetX;
            int z = center.getZ() + offsetZ;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            // Verify safe spawn location
            if (world.getBlockState(spawnPos).isAir() &&
                world.getBlockState(spawnPos.down()).isSolid() &&
                !world.getBlockState(spawnPos.down()).isLiquid()) {
                return spawnPos;
            }
        }

        return null;
    }

    /**
     * Creates trade offers for loadouts based on player progression.
     * Shows unlocked loadouts first, then locked ones with requirements.
     */
    private TradeOfferList createTradeOffers(ServerPlayerEntity player) {
        TradeOfferList offers = new TradeOfferList();
        BenefactorData data = getOrCreateData(player.getUuid());

        // Get player progression
        PlayerAchievementData achievementData = GoingTheDistance.getAdvancementManager().getPlayerData(player.getUuid());
        RetreatData retreatData = GoingTheDistance.getRetreatManager().getPlayerData(player.getUuid());

        // Get unlocked loadouts
        List<StarterLoadout> unlocked = achievementData != null
            ? LoadoutUnlockManager.getUnlockedLoadouts(achievementData)
            : Arrays.asList(StarterLoadout.WARRIOR, StarterLoadout.RANGER, StarterLoadout.SURVIVOR);

        // Get recommendation
        LoadoutRecommendation.LoadoutSuggestion recommendation = null;
        if (!unlocked.isEmpty()) {
            recommendation = LoadoutRecommendation.recommendLoadout(retreatData, data, unlocked);
        }

        // Add trades for unlocked loadouts
        for (StarterLoadout loadout : unlocked) {
            ItemStack displayItem = loadout.createTradeDisplayItem();

            // Add visual indicators
            boolean isRecommended = recommendation != null && recommendation.getLoadout() == loadout;
            int usageCount = data.getLoadoutUsageCount(loadout);
            boolean isMostUsed = false;

            // Check if this is most used
            for (StarterLoadout other : unlocked) {
                if (data.getLoadoutUsageCount(other) > usageCount) {
                    isMostUsed = false;
                    break;
                }
                if (data.getLoadoutUsageCount(other) == usageCount && usageCount > 0) {
                    isMostUsed = true;
                }
            }

            // Build lore with indicators
            List<Text> lore = new ArrayList<>(loadout.getLore());
            if (isRecommended && recommendation != null) {
                lore.add(0, Text.literal("")); // Spacer
                lore.add(0, Text.literal("⭐ RECOMMENDED").formatted(Formatting.GOLD, Formatting.BOLD));
                lore.add(1, Text.literal("  " + recommendation.getReasonText()).formatted(Formatting.YELLOW, Formatting.ITALIC));
            }
            if (isMostUsed && usageCount >= 3) {
                lore.add(Text.literal("🔥 Most Used (" + usageCount + " times)").formatted(Formatting.AQUA));
            }

            // Trade: 1 dirt -> loadout display item
            TradeOffer offer = new TradeOffer(
                new TradedItem(Items.DIRT, 1),
                displayItem,
                1, // Max uses - 1 time only
                0, // No XP
                0.0f // No price multiplier
            );

            offers.add(offer);
        }

        // Show locked loadouts with unlock requirements (max 2)
        List<StarterLoadout> locked = achievementData != null
            ? LoadoutUnlockManager.getLockedLoadouts(achievementData)
            : new ArrayList<>();

        int lockedShown = 0;
        for (StarterLoadout loadout : locked) {
            if (lockedShown >= 2) break; // Limit to 2 locked loadouts shown

            ItemStack displayItem = new ItemStack(Items.GRAY_DYE); // Locked indicator
            displayItem.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME,
                Text.literal("🔒 " + loadout.getDisplayName()).formatted(Formatting.GRAY));

            List<Text> lore = new ArrayList<>();
            lore.add(Text.literal("LOCKED").formatted(Formatting.DARK_GRAY, Formatting.BOLD));
            lore.add(Text.literal(""));
            lore.add(Text.literal("Unlock by reaching:").formatted(Formatting.GRAY));
            lore.add(Text.literal("  " + (int)loadout.getUnlockDistance() + " blocks from spawn")
                .formatted(Formatting.YELLOW));

            double currentDist = data.getMaxDistanceReached();
            double needed = LoadoutUnlockManager.getDistanceToUnlock(loadout, currentDist);
            if (needed > 0) {
                lore.add(Text.literal("  (" + (int)needed + " blocks remaining)")
                    .formatted(Formatting.DARK_GRAY));
            }

            // This trade is disabled (costs 64 diamonds - impossible)
            TradeOffer offer = new TradeOffer(
                new TradedItem(Items.DIAMOND, 64),
                displayItem,
                0, // Disabled
                0,
                0.0f
            );
            offer.disable();

            offers.add(offer);
            lockedShown++;
        }

        return offers;
    }

    /**
     * Spawns visual and sound effects when benefactor appears.
     */
    private void spawnBenefactorEffects(ServerWorld world, BlockPos pos) {
        // Purple totem particles
        for (int i = 0; i < 30; i++) {
            double offsetX = (world.getRandom().nextDouble() - 0.5) * 2;
            double offsetY = world.getRandom().nextDouble() * 2;
            double offsetZ = (world.getRandom().nextDouble() - 0.5) * 2;

            world.spawnParticles(
                ParticleTypes.WITCH,
                pos.getX() + 0.5 + offsetX,
                pos.getY() + offsetY,
                pos.getZ() + 0.5 + offsetZ,
                1,
                0, 0, 0, 0.1
            );
        }

        // Portal sound
        world.playSound(
            null,
            pos,
            SoundEvents.BLOCK_PORTAL_TRAVEL,
            SoundCategory.NEUTRAL,
            0.5f,
            1.5f
        );
    }

    /**
     * Called when a player trades with the benefactor.
     * Grants the chosen loadout and despawns the benefactor.
     */
    public void onTrade(ServerPlayerEntity player, UUID benefactorUuid, StarterLoadout loadout) {
        UUID playerUuid = player.getUuid();
        BenefactorData data = getOrCreateData(playerUuid);

        // Verify this is the player's benefactor
        if (!benefactorUuid.equals(data.getBenefactorUuid())) {
            return;
        }

        // Grant loadout items
        grantLoadout(player, loadout);

        // Track loadout selection
        ServerWorld world = (ServerWorld) player.getWorld();
        data.setLastLoadoutTime(world.getTime());
        data.setChosenLoadout(loadout);
        savePlayerData(playerUuid);

        // Send confirmation message
        player.sendMessage(
            Text.literal("Loadout selected. The Benefactor vanishes...")
                .formatted(Formatting.GOLD, Formatting.ITALIC),
            false
        );

        // Play sound and effects
        player.playSoundToPlayer(
            SoundEvents.ENTITY_PLAYER_LEVELUP,
            SoundCategory.NEUTRAL,
            1.0f,
            1.0f
        );

        // Despawn benefactor
        despawnBenefactor(player, world, data, false);

        GoingTheDistance.LOGGER.info("Player {} chose {} loadout from Benefactor",
            player.getName().getString(), loadout.getDisplayName());
    }

    /**
     * Grants all items from a loadout to the player.
     * Applies appropriate enchantments based on loadout tier.
     */
    private void grantLoadout(ServerPlayerEntity player, StarterLoadout loadout) {
        List<ItemStack> items = loadout.getItems();
        ServerWorld world = (ServerWorld) player.getWorld();
        net.minecraft.registry.DynamicRegistryManager registryManager = world.getRegistryManager();

        // Grant items with appropriate enchantments
        for (ItemStack item : items) {
            ItemStack grantedItem = item.copy();

            // Apply enchantments based on loadout tier and item type
            if (shouldEnchantItem(grantedItem, loadout)) {
                int enchantLevel = getEnchantLevelForLoadout(loadout, grantedItem);
                enchantItem(grantedItem, enchantLevel, registryManager);
            }

            player.getInventory().insertStack(grantedItem);
        }

        // Apply special loadout effects
        applyLoadoutEffects(player, loadout);

        player.sendMessage(
            Text.literal("You received: ").formatted(Formatting.GREEN)
                .append(loadout.getFormattedName()),
            false
        );

        // Track usage
        BenefactorData data = getOrCreateData(player.getUuid());
        data.incrementLoadoutUsage(loadout);
    }

    /**
     * Determines if an item should receive enchantments.
     */
    private boolean shouldEnchantItem(ItemStack item, StarterLoadout loadout) {
        // Check if item is enchantable
        return item.getItem().equals(Items.IRON_SWORD) ||
               item.getItem().equals(Items.DIAMOND_SWORD) ||
               item.getItem().equals(Items.STONE_SWORD) ||
               item.getItem().equals(Items.IRON_AXE) ||
               item.getItem().equals(Items.DIAMOND_AXE) ||
               item.getItem().equals(Items.STONE_AXE) ||
               item.getItem().equals(Items.BOW) ||
               item.getItem().equals(Items.SHIELD) ||
               item.getItem().equals(Items.IRON_HELMET) ||
               item.getItem().equals(Items.IRON_CHESTPLATE) ||
               item.getItem().equals(Items.IRON_LEGGINGS) ||
               item.getItem().equals(Items.IRON_BOOTS) ||
               item.getItem().equals(Items.LEATHER_HELMET) ||
               item.getItem().equals(Items.LEATHER_CHESTPLATE) ||
               item.getItem().equals(Items.LEATHER_LEGGINGS) ||
               item.getItem().equals(Items.LEATHER_BOOTS) ||
               item.getItem().equals(Items.IRON_PICKAXE) ||
               item.getItem().equals(Items.STONE_PICKAXE) ||
               item.getItem().equals(Items.IRON_SHOVEL) ||
               item.getItem().equals(Items.ELYTRA);
    }

    /**
     * Gets the appropriate enchantment level for a loadout and item type.
     * Higher tier loadouts get stronger enchantments.
     */
    private int getEnchantLevelForLoadout(StarterLoadout loadout, ItemStack item) {
        // Base enchant level by loadout tier
        int baseLevel;
        switch (loadout) {
            case WARRIOR:
            case RANGER:
            case SURVIVOR:
                baseLevel = 15; // Starter loadouts - basic enchants
                break;

            case ARTIFACT_SEEKER:
            case SPEEDRUNNER:
                baseLevel = 10; // Utility loadouts - minimal enchants
                break;

            case OUTPOST_BUILDER:
                baseLevel = 20; // Building loadout - good tool enchants
                break;

            case WAVE_SURVIVOR:
                baseLevel = 25; // Combat loadout - strong enchants
                break;

            case CHAMPION_HUNTER:
                baseLevel = 30; // Elite loadout - powerful enchants
                break;

            case CURSED_BERSERKER:
                baseLevel = 35; // Cursed loadout - extremely strong enchants (with cost)
                break;

            case DEEP_EXPLORER:
                baseLevel = 25; // Exploration loadout - strong utility enchants
                break;

            default:
                baseLevel = 15;
                break;
        }

        // Boost level for weapons (swords, axes, bows)
        if (isWeapon(item)) {
            baseLevel += 5;
        }

        // Boost level for armor
        if (isArmor(item)) {
            baseLevel += 3;
        }

        return baseLevel;
    }

    /**
     * Applies enchantments to an item using vanilla enchanting.
     */
    private void enchantItem(ItemStack item, int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        // Use appropriate helper method based on item type
        if (item.getItem().equals(Items.BOW)) {
            LoadoutItemHelper.createEnchantedBow(enchantLevel, registryManager);
            // Copy enchantments to original item
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        } else if (item.getItem().equals(Items.ELYTRA)) {
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        } else if (item.getItem().equals(Items.SHIELD)) {
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        } else if (isWeapon(item)) {
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        } else if (isArmor(item)) {
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        } else if (isTool(item)) {
            net.minecraft.enchantment.EnchantmentHelper.enchant(
                net.minecraft.util.math.random.Random.create(),
                item,
                enchantLevel,
                registryManager,
                Optional.empty()
            );
        }
    }

    private boolean isWeapon(ItemStack item) {
        return item.getItem().equals(Items.IRON_SWORD) ||
               item.getItem().equals(Items.DIAMOND_SWORD) ||
               item.getItem().equals(Items.STONE_SWORD) ||
               item.getItem().equals(Items.IRON_AXE) ||
               item.getItem().equals(Items.DIAMOND_AXE) ||
               item.getItem().equals(Items.STONE_AXE) ||
               item.getItem().equals(Items.BOW);
    }

    private boolean isArmor(ItemStack item) {
        return item.getItem().equals(Items.IRON_HELMET) ||
               item.getItem().equals(Items.IRON_CHESTPLATE) ||
               item.getItem().equals(Items.IRON_LEGGINGS) ||
               item.getItem().equals(Items.IRON_BOOTS) ||
               item.getItem().equals(Items.LEATHER_HELMET) ||
               item.getItem().equals(Items.LEATHER_CHESTPLATE) ||
               item.getItem().equals(Items.LEATHER_LEGGINGS) ||
               item.getItem().equals(Items.LEATHER_BOOTS);
    }

    private boolean isTool(ItemStack item) {
        return item.getItem().equals(Items.IRON_PICKAXE) ||
               item.getItem().equals(Items.STONE_PICKAXE) ||
               item.getItem().equals(Items.IRON_SHOVEL);
    }

    /**
     * Applies special effects for specific loadouts.
     */
    private void applyLoadoutEffects(ServerPlayerEntity player, StarterLoadout loadout) {
        switch (loadout) {
            case CURSED_BERSERKER:
                // Apply curses: -20% max health and Hunger III for 10 minutes
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.HUNGER,
                    12000, // 10 minutes
                    2, // Hunger III
                    false, false, true
                ));

                // Health reduction via absorption with negative value
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.WEAKNESS, // Simulates reduced combat effectiveness
                    12000, // 10 minutes
                    0,
                    false, false, true
                ));

                player.sendMessage(
                    Text.literal("⚠ CURSED: You feel your vitality draining...")
                        .formatted(Formatting.DARK_RED, Formatting.BOLD),
                    false
                );
                break;

            case SPEEDRUNNER:
                // Apply permanent speed and jump boost for this life
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.SPEED,
                    Integer.MAX_VALUE,
                    1, // Speed II
                    false, false, true
                ));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.JUMP_BOOST,
                    Integer.MAX_VALUE,
                    0, // Jump Boost I
                    false, false, true
                ));

                player.sendMessage(
                    Text.literal("✦ You feel incredibly light and swift!")
                        .formatted(Formatting.AQUA, Formatting.ITALIC),
                    false
                );
                break;

            default:
                // No special effects
                break;
        }
    }

    /**
     * Despawns the benefactor entity.
     */
    private void despawnBenefactor(ServerPlayerEntity player, ServerWorld world, BenefactorData data, boolean timeout) {
        UUID benefactorUuid = data.getBenefactorUuid();
        if (benefactorUuid == null) {
            return;
        }

        // Find and remove the entity
        net.minecraft.entity.Entity entity = world.getEntity(benefactorUuid);
        if (entity != null) {
            // Spawn disappear particles
            BlockPos pos = entity.getBlockPos();
            for (int i = 0; i < 20; i++) {
                double offsetX = (world.getRandom().nextDouble() - 0.5) * 2;
                double offsetY = world.getRandom().nextDouble() * 2;
                double offsetZ = (world.getRandom().nextDouble() - 0.5) * 2;

                world.spawnParticles(
                    ParticleTypes.PORTAL,
                    pos.getX() + 0.5 + offsetX,
                    pos.getY() + offsetY,
                    pos.getZ() + 0.5 + offsetZ,
                    1,
                    0, 0, 0, 0.1
                );
            }

            entity.discard();
        }

        // Clear tracking
        activeBenefactors.remove(benefactorUuid);
        data.clearBenefactor();

        if (timeout) {
            player.sendMessage(
                Text.literal("The Benefactor disappears after waiting too long...")
                    .formatted(Formatting.GRAY, Formatting.ITALIC),
                false
            );
        }
    }

    /**
     * Gets the player UUID associated with a benefactor entity.
     */
    public UUID getPlayerForBenefactor(UUID benefactorUuid) {
        return activeBenefactors.get(benefactorUuid);
    }

    /**
     * Checks if an entity UUID is a benefactor.
     */
    public boolean isBenefactor(UUID entityUuid) {
        return activeBenefactors.containsKey(entityUuid);
    }

    /**
     * Syncs progression data from achievement system to benefactor data.
     */
    private void syncProgressionData(ServerPlayerEntity player, BenefactorData data) {
        // Get achievement data to determine max distance
        PlayerAchievementData achievementData = GoingTheDistance.getAdvancementManager().getPlayerData(player.getUuid());
        if (achievementData != null) {
            double maxDist = Math.max(
                Math.max(achievementData.getMaxNorthDistance(), achievementData.getMaxSouthDistance()),
                Math.max(achievementData.getMaxEastDistance(), achievementData.getMaxWestDistance())
            );
            data.setMaxDistanceReached(maxDist);
        }
    }

    /**
     * Checks achievements and grants new blessings if earned.
     */
    private void checkAndGrantBlessings(ServerPlayerEntity player, BenefactorData data) {
        PlayerAchievementData achievementData = GoingTheDistance.getAdvancementManager().getPlayerData(player.getUuid());
        WaveData waveData = GoingTheDistance.getWaveManager().getPlayerData(player.getUuid());

        if (achievementData != null) {
            BlessingSystem.checkAndGrantBlessings(player, achievementData, waveData, data);
        }
    }

    // Data management

    public BenefactorData getOrCreateData(UUID playerUuid) {
        return playerData.computeIfAbsent(playerUuid, uuid -> {
            BenefactorData data = loadPlayerData(uuid);
            return data != null ? data : new BenefactorData();
        });
    }

    private BenefactorData loadPlayerData(UUID playerUuid) {
        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        if (!Files.exists(playerFile)) {
            return null;
        }

        try {
            String json = Files.readString(playerFile);
            return GSON.fromJson(json, BenefactorData.class);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load benefactor data for player {}", playerUuid, e);
            return null;
        }
    }

    public void savePlayerData(UUID playerUuid) {
        BenefactorData data = playerData.get(playerUuid);
        if (data == null) {
            return;
        }

        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        try {
            String json = GSON.toJson(data);
            Files.writeString(playerFile, json);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to save benefactor data for player {}", playerUuid, e);
        }
    }

    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerData.remove(playerUuid);
        pendingSpawns.remove(playerUuid);
    }

    public void saveAllPlayerData() {
        for (UUID playerUuid : playerData.keySet()) {
            savePlayerData(playerUuid);
        }
    }
}
