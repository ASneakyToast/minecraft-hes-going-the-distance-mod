package net.joellithgow.distance.merchants;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WanderingTraderEntity;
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
import net.minecraft.util.math.Vec3d;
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
 * Manages merchant NPC spawning, trading, and behavior.
 *
 * Responsibilities:
 * - Spawn merchants at correct distances and timing
 * - Create trade offers for each merchant type
 * - Track merchant loyalty and protection status
 * - Handle ambient dialogue and detection messages
 * - Manage merchant despawning
 */
public class MerchantManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Spawn configuration (configurable)
    private static final int MIN_SPAWN_INTERVAL_TICKS = 10 * 60 * 20; // 10 minutes
    private static final int MAX_SPAWN_INTERVAL_TICKS = 15 * 60 * 20; // 15 minutes
    private static final int MIN_SPAWN_DISTANCE = 80;
    private static final int MAX_SPAWN_DISTANCE = 120;
    private static final int DESPAWN_TIME_TICKS = 10 * 60 * 20; // 10 minutes no interaction
    private static final int DETECTION_DISTANCE = 150;
    private static final int PARTICLE_DISTANCE = 100;
    private static final int NAME_VISIBLE_DISTANCE = 30;

    // Protection mechanics
    private static final int PROTECTION_RADIUS = 30;
    private static final int PROTECTION_DURATION_TICKS = 2 * 60 * 20; // 2 minutes

    // Data persistence
    private final Path dataPath;
    private final Map<UUID, MerchantData> playerData;

    // Active merchants in the world (UUID -> MerchantType)
    private final Map<UUID, MerchantType> activeMerchants;
    private final Map<UUID, Long> merchantSpawnTime;
    private final Map<UUID, Long> lastInteractionTime;

    public MerchantManager(Path dataPath) {
        this.dataPath = dataPath;
        this.playerData = new ConcurrentHashMap<>();
        this.activeMerchants = new ConcurrentHashMap<>();
        this.merchantSpawnTime = new ConcurrentHashMap<>();
        this.lastInteractionTime = new ConcurrentHashMap<>();

        // Create data directory
        try {
            Files.createDirectories(dataPath);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to create merchant data directory", e);
        }
    }

    /**
     * Main tick method called every second for each player.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn) {
        UUID playerUuid = player.getUuid();
        MerchantData data = getOrCreateData(playerUuid);

        // Try to spawn merchant for this player
        trySpawnMerchant(player, world, distanceFromSpawn, data);

        // Check merchant proximity and send messages
        checkMerchantProximity(player, world, data);

        // Process ambient dialogue
        processAmbientDialogue(player, world, data);

        // Process protection mechanics
        processProtectionMechanics(player, world, data);

        // Check for merchant despawning
        checkMerchantDespawn(player, world, data);
    }

    /**
     * Attempts to spawn a merchant near the player.
     */
    private void trySpawnMerchant(ServerPlayerEntity player, ServerWorld world,
                                  double distanceFromSpawn, MerchantData data) {
        // Check if player meets minimum distance requirement
        if (distanceFromSpawn < 2000) {
            return;
        }

        // Don't spawn if player already has active merchant
        if (data.hasActiveMerchant()) {
            return;
        }

        // Don't spawn during wave events
        if (GoingTheDistance.getWaveManager().isInBreathingRoom(player.getUuid())) {
            return;
        }

        // Don't spawn in safe zones
        if (GoingTheDistance.getConfig().isSafeHavensEnabled() &&
            GoingTheDistance.getSafeHavenManager().isInSafeZone(world, player.getBlockPos())) {
            return;
        }

        // Check spawn timing
        long currentTime = world.getTime();
        long timeSinceLastSpawn = currentTime - data.getLastSpawnTime();

        // Randomized interval between 10-15 minutes
        Random random = new Random(player.getUuid().getMostSignificantBits() + currentTime / 1000);
        int spawnInterval = MIN_SPAWN_INTERVAL_TICKS +
            random.nextInt(MAX_SPAWN_INTERVAL_TICKS - MIN_SPAWN_INTERVAL_TICKS);

        if (timeSinceLastSpawn < spawnInterval) {
            return;
        }

        // Select merchant type
        MerchantType type = selectMerchantType(distanceFromSpawn, data, random);
        if (type == null) {
            return; // No valid merchant for this distance
        }

        // Spawn the merchant
        spawnMerchant(player, world, type, data);
    }

    /**
     * Selects a merchant type based on distance and constraints.
     */
    private MerchantType selectMerchantType(double distanceFromSpawn,
                                           MerchantData data, Random random) {
        // Check if Cartographer has been met (one-time spawn)
        if (data.hasMetCartographer()) {
            // Exclude Cartographer from selection
            if (distanceFromSpawn < MerchantType.DISTANCE_SCOUT.getMinDistance()) {
                return MerchantType.WANDERING_SURVIVOR;
            } else {
                // Weighted selection between Survivor and Scout
                int totalWeight = MerchantType.WANDERING_SURVIVOR.getSpawnWeight() +
                                MerchantType.DISTANCE_SCOUT.getSpawnWeight();
                int randomWeight = random.nextInt(totalWeight);

                if (randomWeight < MerchantType.WANDERING_SURVIVOR.getSpawnWeight()) {
                    return MerchantType.WANDERING_SURVIVOR;
                } else {
                    return MerchantType.DISTANCE_SCOUT;
                }
            }
        }

        // Normal weighted selection (includes Cartographer)
        return MerchantType.selectWeighted(distanceFromSpawn, random);
    }

    /**
     * Spawns a merchant entity near the player.
     */
    private void spawnMerchant(ServerPlayerEntity player, ServerWorld world,
                              MerchantType type, MerchantData data) {
        // Find spawn position
        BlockPos spawnPos = findSpawnPosition(player.getBlockPos(), world);
        if (spawnPos == null) {
            GoingTheDistance.LOGGER.warn("Failed to find valid spawn position for merchant");
            return;
        }

        // Create merchant entity (use WanderingTrader for Cartographer, Villager for others)
        MerchantEntity merchant;
        if (type == MerchantType.THE_CARTOGRAPHER) {
            merchant = EntityType.WANDERING_TRADER.spawn(world, spawnPos, SpawnReason.TRIGGERED);
        } else {
            VillagerEntity villager = EntityType.VILLAGER.spawn(world, spawnPos, SpawnReason.TRIGGERED);
            if (villager != null) {
                villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.NONE));
            }
            merchant = villager;
        }

        if (merchant == null) {
            GoingTheDistance.LOGGER.warn("Failed to spawn merchant entity");
            return;
        }

        // Set custom name
        merchant.setCustomName(type.getFormattedName());
        merchant.setCustomNameVisible(true);

        // Make immovable and invulnerable to player damage
        merchant.setAiDisabled(true); // Prevents wandering
        merchant.setInvulnerable(false); // Can be killed by mobs (for protection mechanic)

        // Create trade offers
        TradeOfferList offers = createTradeOffers(type, data, merchant.getUuid());
        merchant.getOffers().clear();
        merchant.getOffers().addAll(offers);

        // Track this merchant
        UUID merchantUuid = merchant.getUuid();
        activeMerchants.put(merchantUuid, type);
        merchantSpawnTime.put(merchantUuid, world.getTime());
        lastInteractionTime.put(merchantUuid, world.getTime());

        // Update player data
        data.setActiveMerchant(merchantUuid, type, spawnPos);
        data.setLastSpawnTime(world.getTime());
        data.setLastSpawnPosition(spawnPos);

        // Mark Cartographer as met
        if (type == MerchantType.THE_CARTOGRAPHER) {
            data.setMetCartographer(true);
        }

        // Spawn particles and sound
        spawnMerchantSpawnEffects(world, spawnPos);

        GoingTheDistance.LOGGER.info("Spawned {} merchant at {} for player {}",
            type.getDisplayName(), spawnPos, player.getName().getString());
    }

    /**
     * Finds a valid surface spawn position near the player.
     */
    private BlockPos findSpawnPosition(BlockPos playerPos, ServerWorld world) {
        Random random = new Random();

        // Try 10 times to find a valid spawn position
        for (int attempt = 0; attempt < 10; attempt++) {
            // Random offset 80-120 blocks from player
            int distance = MIN_SPAWN_DISTANCE +
                random.nextInt(MAX_SPAWN_DISTANCE - MIN_SPAWN_DISTANCE);
            double angle = random.nextDouble() * Math.PI * 2;

            int offsetX = (int) (Math.cos(angle) * distance);
            int offsetZ = (int) (Math.sin(angle) * distance);

            int x = playerPos.getX() + offsetX;
            int z = playerPos.getZ() + offsetZ;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            // Verify it's a safe spawn location
            if (world.getBlockState(spawnPos).isAir() &&
                world.getBlockState(spawnPos.down()).isSolid() &&
                !world.getBlockState(spawnPos.down()).isLiquid()) {
                return spawnPos;
            }
        }

        return null;
    }

    /**
     * Creates trade offers for a merchant based on type.
     */
    private TradeOfferList createTradeOffers(MerchantType type, MerchantData data,
                                            UUID merchantUuid) {
        TradeOfferList offers = new TradeOfferList();
        boolean isLoyal = data.isLoyal(merchantUuid);
        boolean isGrateful = data.isGrateful(merchantUuid);

        switch (type) {
            case WANDERING_SURVIVOR:
                // Enhanced food: Golden Carrot (3 emeralds, -10% if loyal)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 2 : 3,
                    Items.GOLDEN_CARROT, 1,
                    12, 5
                ));

                // Suspicious Stew (2 emeralds, -10% if loyal)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 1 : 2,
                    Items.SUSPICIOUS_STEW, 1,
                    12, 5
                ));

                // Warding Totem (8 emeralds, -10% if loyal)
                ItemStack wardingTotem = MerchantItems.createWardingTotem();
                offers.add(new TradeOffer(
                    new TradedItem(Items.EMERALD, isLoyal ? 7 : 8),
                    wardingTotem,
                    3, 10, 0.05f
                ));

                // Building supplies: Stone (1 emerald per 32 blocks)
                offers.add(createOffer(
                    Items.EMERALD, 1,
                    Items.STONE, 32,
                    16, 3
                ));

                // Building supplies: Oak Planks (1 emerald per 32 blocks)
                offers.add(createOffer(
                    Items.EMERALD, 1,
                    Items.OAK_PLANKS, 32,
                    16, 3
                ));

                // Basic gear: Iron Sword (5 emeralds)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 4 : 5,
                    Items.IRON_SWORD, 1,
                    8, 5
                ));

                // Basic gear: Iron Chestplate (10 emeralds)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 9 : 10,
                    Items.IRON_CHESTPLATE, 1,
                    5, 8
                ));

                // Grateful bonus: Enchanted Golden Apple (15 emeralds)
                if (isGrateful) {
                    offers.add(createOffer(
                        Items.EMERALD, 15,
                        Items.ENCHANTED_GOLDEN_APPLE, 1,
                        1, 20
                    ));
                }
                break;

            case DISTANCE_SCOUT:
                // Ender Pearls (5 emeralds for 3)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 4 : 5,
                    Items.ENDER_PEARL, 3,
                    12, 8
                ));

                // Enchanted Books (random enchantment, 10-15 emeralds)
                // Sharpness II
                ItemStack sharpnessBook = new ItemStack(Items.ENCHANTED_BOOK);
                offers.add(new TradeOffer(
                    new TradedItem(Items.EMERALD, isLoyal ? 9 : 10),
                    sharpnessBook,
                    5, 10, 0.05f
                ));

                // Protection II
                ItemStack protectionBook = new ItemStack(Items.ENCHANTED_BOOK);
                offers.add(new TradeOffer(
                    new TradedItem(Items.EMERALD, isLoyal ? 11 : 12),
                    protectionBook,
                    5, 10, 0.05f
                ));

                // Arrows (1 emerald for 16)
                offers.add(createOffer(
                    Items.EMERALD, 1,
                    Items.ARROW, 16,
                    16, 3
                ));

                // Food: Cooked Beef (1 emerald for 8)
                offers.add(createOffer(
                    Items.EMERALD, 1,
                    Items.COOKED_BEEF, 8,
                    12, 3
                ));

                // Grateful bonus: Totem of Undying (25 emeralds)
                if (isGrateful) {
                    offers.add(createOffer(
                        Items.EMERALD, 25,
                        Items.TOTEM_OF_UNDYING, 1,
                        1, 30
                    ));
                }
                break;

            case THE_CARTOGRAPHER:
                // Survivor's Compass (20 emeralds)
                ItemStack survivorsCompass = MerchantItems.createSurvivorsCompass();
                offers.add(new TradeOffer(
                    new TradedItem(Items.EMERALD, isLoyal ? 18 : 20),
                    survivorsCompass,
                    1, 20, 0.05f
                ));

                // Distance Lore Book (15 emeralds)
                ItemStack loreBook = MerchantItems.createDistanceLoreBook();
                offers.add(new TradeOffer(
                    new TradedItem(Items.EMERALD, isLoyal ? 13 : 15),
                    loreBook,
                    3, 15, 0.05f
                ));

                // Totem of Undying (30 emeralds)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 27 : 30,
                    Items.TOTEM_OF_UNDYING, 1,
                    2, 25
                ));

                // Enchanted Golden Apple (25 emeralds)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 22 : 25,
                    Items.ENCHANTED_GOLDEN_APPLE, 1,
                    3, 20
                ));

                // Ender Chest (10 emeralds)
                offers.add(createOffer(
                    Items.EMERALD, isLoyal ? 9 : 10,
                    Items.ENDER_CHEST, 1,
                    5, 10
                ));

                // Grateful bonus: Elytra (100 emeralds - extremely rare)
                if (isGrateful) {
                    offers.add(createOffer(
                        Items.EMERALD, 100,
                        Items.ELYTRA, 1,
                        1, 50
                    ));
                }
                break;
        }

        return offers;
    }

    /**
     * Helper method to create a trade offer.
     */
    private TradeOffer createOffer(net.minecraft.item.Item buyItem, int buyCount,
                                  net.minecraft.item.Item sellItem, int sellCount,
                                  int maxUses, int xp) {
        return new TradeOffer(
            new TradedItem(buyItem, buyCount),
            new ItemStack(sellItem, sellCount),
            maxUses,
            xp,
            0.05f
        );
    }

    /**
     * Spawns visual effects when merchant spawns.
     */
    private void spawnMerchantSpawnEffects(ServerWorld world, BlockPos pos) {
        // Totem particles
        for (int i = 0; i < 20; i++) {
            double offsetX = (world.getRandom().nextDouble() - 0.5) * 2;
            double offsetY = world.getRandom().nextDouble() * 2;
            double offsetZ = (world.getRandom().nextDouble() - 0.5) * 2;

            world.spawnParticles(
                ParticleTypes.TOTEM_OF_UNDYING,
                pos.getX() + 0.5 + offsetX,
                pos.getY() + offsetY,
                pos.getZ() + 0.5 + offsetZ,
                1,
                0, 0, 0, 0.1
            );
        }

        // Bell sound
        world.playSound(
            null,
            pos,
            SoundEvents.BLOCK_BELL_USE,
            SoundCategory.NEUTRAL,
            1.0f,
            1.2f
        );
    }

    /**
     * Checks merchant proximity and sends detection messages.
     */
    private void checkMerchantProximity(ServerPlayerEntity player, ServerWorld world,
                                       MerchantData data) {
        if (!data.hasActiveMerchant()) {
            return;
        }

        BlockPos merchantPos = data.getActiveMerchantPosition();
        if (merchantPos == null) {
            return;
        }

        double distance = Math.sqrt(player.getBlockPos().getSquaredDistance(merchantPos));

        // Detection message at 150 blocks
        if (distance <= DETECTION_DISTANCE) {
            UUID merchantUuid = data.getActiveMerchantUuid();
            if (!data.hasGreeted(merchantUuid)) {
                player.sendMessage(
                    Text.literal("You hear someone calling for help...")
                        .formatted(Formatting.GREEN),
                    false
                );
                data.setGreeted(merchantUuid);
            }
        }

        // Particle marker at 100 blocks
        if (distance <= PARTICLE_DISTANCE) {
            spawnMerchantParticles(world, merchantPos);
        }
    }

    /**
     * Spawns particle markers at merchant location.
     */
    private void spawnMerchantParticles(ServerWorld world, BlockPos pos) {
        // Green villager happy particles ascending
        for (int i = 0; i < 3; i++) {
            world.spawnParticles(
                ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5,
                pos.getY() + 1 + (i * 0.5),
                pos.getZ() + 0.5,
                1,
                0.2, 0, 0.2,
                0.05
            );
        }
    }

    /**
     * Processes ambient dialogue from merchants.
     */
    private void processAmbientDialogue(ServerPlayerEntity player, ServerWorld world,
                                       MerchantData data) {
        if (!data.hasActiveMerchant()) {
            return;
        }

        UUID merchantUuid = data.getActiveMerchantUuid();
        BlockPos merchantPos = data.getActiveMerchantPosition();

        if (merchantPos == null) {
            return;
        }

        // Check if player is nearby (30 blocks)
        double distance = Math.sqrt(player.getBlockPos().getSquaredDistance(merchantPos));
        if (distance > NAME_VISIBLE_DISTANCE) {
            return;
        }

        // Send greeting on first approach
        if (!data.hasGreeted(merchantUuid)) {
            MerchantType type = data.getActiveMerchantType();
            player.sendMessage(
                Text.literal(type.getDialogue()).formatted(Formatting.YELLOW, Formatting.ITALIC),
                false
            );
            data.setGreeted(merchantUuid);

            // Play sound
            player.playSoundToPlayer(
                SoundEvents.ENTITY_VILLAGER_AMBIENT,
                SoundCategory.NEUTRAL,
                1.0f,
                1.0f
            );
        }

        // Random ambient dialogue every 60 seconds
        long currentTime = world.getTime();
        long lastDialogue = data.getLastAmbientDialogue(merchantUuid);

        if (currentTime - lastDialogue >= 60 * 20) { // 60 seconds
            Random random = new Random();
            if (random.nextFloat() < 0.3) { // 30% chance per minute
                MerchantType type = data.getActiveMerchantType();
                String dialogue = type.getAmbientDialogue(random);

                player.sendMessage(
                    Text.literal(dialogue).formatted(Formatting.GRAY, Formatting.ITALIC),
                    false
                );

                data.setLastAmbientDialogue(merchantUuid, currentTime);
            }
        }
    }

    /**
     * Processes protection mechanics (merchant under attack).
     */
    private void processProtectionMechanics(ServerPlayerEntity player, ServerWorld world,
                                           MerchantData data) {
        if (!data.hasActiveMerchant()) {
            return;
        }

        UUID merchantUuid = data.getActiveMerchantUuid();
        BlockPos merchantPos = data.getActiveMerchantPosition();

        if (merchantPos == null) {
            return;
        }

        // Check if player is nearby for protection
        double distance = Math.sqrt(player.getBlockPos().getSquaredDistance(merchantPos));
        if (distance > PROTECTION_RADIUS) {
            return;
        }

        // Find the merchant entity
        Entity merchant = world.getEntity(merchantUuid);
        if (merchant == null || !merchant.isAlive()) {
            // Merchant died or despawned
            handleMerchantDeath(player, data, merchant != null && !merchant.isAlive());
            return;
        }

        // Check if merchant is taking damage (cast to LivingEntity for hurtTime)
        if (merchant instanceof net.minecraft.entity.LivingEntity living &&
            living.hurtTime > 0 && !data.isProtecting(merchantUuid)) {
            // Start protection timer
            data.startProtection(merchantUuid, world.getTime());

            player.sendMessage(
                Text.literal("⚠ Protect the merchant!")
                    .formatted(Formatting.YELLOW, Formatting.BOLD),
                true
            );
        }

        // Check if protection duration reached (2 minutes)
        if (data.isProtecting(merchantUuid)) {
            long protectionTime = world.getTime() - data.getProtectionStartTime(merchantUuid);

            if (protectionTime >= PROTECTION_DURATION_TICKS && merchant.isAlive()) {
                // Merchant survived - grant grateful status
                data.setGrateful(merchantUuid);
                data.clearProtection(merchantUuid);

                player.sendMessage(
                    Text.literal("Thank you! I owe you my life. Here, take this...")
                        .formatted(Formatting.GREEN, Formatting.BOLD),
                    false
                );

                // Refresh trades with bonus item
                if (merchant instanceof MerchantEntity merchantEntity) {
                    TradeOfferList newOffers = createTradeOffers(
                        data.getActiveMerchantType(), data, merchantUuid);
                    merchantEntity.getOffers().clear();
                    merchantEntity.getOffers().addAll(newOffers);
                }

                // Play sound
                player.playSoundToPlayer(
                    SoundEvents.ENTITY_PLAYER_LEVELUP,
                    SoundCategory.NEUTRAL,
                    1.0f,
                    1.0f
                );
            }
        }
    }

    /**
     * Handles merchant death.
     */
    private void handleMerchantDeath(ServerPlayerEntity player, MerchantData data, boolean killed) {
        if (killed) {
            player.sendMessage(
                Text.literal("The merchant has fallen...")
                    .formatted(Formatting.RED),
                false
            );

            // Drop emeralds (3-10)
            Random random = new Random();
            int emeraldCount = 3 + random.nextInt(8);

            BlockPos merchantPos = data.getActiveMerchantPosition();
            if (merchantPos != null) {
                // Emeralds already drop from merchant naturally
                GoingTheDistance.LOGGER.info("Merchant died at {}, should drop {} emeralds",
                    merchantPos, emeraldCount);
            }
        }

        // Clear active merchant
        UUID merchantUuid = data.getActiveMerchantUuid();
        activeMerchants.remove(merchantUuid);
        merchantSpawnTime.remove(merchantUuid);
        lastInteractionTime.remove(merchantUuid);
        data.clearActiveMerchant();
    }

    /**
     * Checks if merchant should despawn due to inactivity.
     */
    private void checkMerchantDespawn(ServerPlayerEntity player, ServerWorld world,
                                     MerchantData data) {
        if (!data.hasActiveMerchant()) {
            return;
        }

        UUID merchantUuid = data.getActiveMerchantUuid();
        long currentTime = world.getTime();
        long lastInteraction = lastInteractionTime.getOrDefault(merchantUuid, currentTime);

        // Despawn after 10 minutes no interaction
        if (currentTime - lastInteraction >= DESPAWN_TIME_TICKS) {
            Entity merchant = world.getEntity(merchantUuid);
            if (merchant != null) {
                merchant.discard();

                player.sendMessage(
                    Text.literal("The merchant has left...")
                        .formatted(Formatting.GRAY),
                    true
                );
            }

            // Clear tracking
            activeMerchants.remove(merchantUuid);
            merchantSpawnTime.remove(merchantUuid);
            lastInteractionTime.remove(merchantUuid);
            data.clearActiveMerchant();
        }
    }

    /**
     * Called when player trades with a merchant.
     */
    public void onTrade(ServerPlayerEntity player, UUID merchantUuid) {
        MerchantData data = getOrCreateData(player.getUuid());

        // Update last interaction time
        lastInteractionTime.put(merchantUuid, player.getWorld().getTime());

        // Increment trade count
        data.incrementTradeCount(merchantUuid);

        // Check for loyalty (5+ trades)
        if (data.getTradeCount(merchantUuid) >= 5 && !data.isLoyal(merchantUuid)) {
            data.setLoyal(merchantUuid);

            player.sendMessage(
                Text.literal("The merchant trusts you now.")
                    .formatted(Formatting.AQUA, Formatting.BOLD),
                true
            );

            // Refresh trades with discount
            ServerWorld world = (ServerWorld) player.getWorld();
            for (net.minecraft.entity.Entity entity : world.iterateEntities()) {
                if (entity.getUuid().equals(merchantUuid) && entity instanceof MerchantEntity merchantEntity) {
                    MerchantType type = activeMerchants.get(merchantUuid);
                    if (type != null) {
                        TradeOfferList newOffers = createTradeOffers(type, data, merchantUuid);
                        merchantEntity.getOffers().clear();
                        merchantEntity.getOffers().addAll(newOffers);
                    }
                    break;
                }
            }

            // Play sound
            player.playSoundToPlayer(
                SoundEvents.ENTITY_VILLAGER_CELEBRATE,
                SoundCategory.NEUTRAL,
                1.0f,
                1.0f
            );
        }
    }

    // Data management

    private MerchantData getOrCreateData(UUID playerUuid) {
        return playerData.computeIfAbsent(playerUuid, uuid -> {
            MerchantData data = loadPlayerData(uuid);
            return data != null ? data : new MerchantData();
        });
    }

    private MerchantData loadPlayerData(UUID playerUuid) {
        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        if (!Files.exists(playerFile)) {
            return null;
        }

        try {
            String json = Files.readString(playerFile);
            return GSON.fromJson(json, MerchantData.class);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load merchant data for player {}", playerUuid, e);
            return null;
        }
    }

    public void savePlayerData(UUID playerUuid) {
        MerchantData data = playerData.get(playerUuid);
        if (data == null) {
            return;
        }

        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        try {
            String json = GSON.toJson(data);
            Files.writeString(playerFile, json);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to save merchant data for player {}", playerUuid, e);
        }
    }

    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerData.remove(playerUuid);
    }

    public void saveAllPlayerData() {
        for (UUID playerUuid : playerData.keySet()) {
            savePlayerData(playerUuid);
        }
    }
}
