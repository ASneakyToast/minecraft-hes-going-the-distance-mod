package net.joellithgow.distance.outposts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Manages all outposts in the world.
 *
 * Handles outpost creation, destruction, siege events, supply chest refills,
 * safe zone effects, and outpost chain connections.
 */
public class OutpostManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_OUTPOSTS_PER_PLAYER = 5;
    private static final int MIN_DISTANCE_FROM_SPAWN = 500;
    private static final float WAYSTONE_MAX_HEALTH = 200.0f;
    private static final int SAFE_ZONE_RADIUS = 60;
    private static final int REGENERATION_RADIUS = 20;
    private static final int SUPPLY_REFILL_INTERVAL_MS = 10 * 60 * 1000; // 10 minutes
    private static final int OUTPOST_CHAIN_DISTANCE = 1000;

    private final Path dataPath;
    private final Map<UUID, List<OutpostData>> playerOutposts; // player UUID -> outposts
    private final Map<BlockPos, OutpostData> outpostsByPosition; // position -> outpost
    private int tickCounter = 0;

    public OutpostManager(Path dataPath) {
        this.dataPath = dataPath;
        this.playerOutposts = new HashMap<>();
        this.outpostsByPosition = new HashMap<>();
        loadAllPlayerData();
    }

    /**
     * Called every tick to process outpost systems.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world) {
        tickCounter++;

        // Only process every 20 ticks (1 second)
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        UUID playerUuid = player.getUuid();
        List<OutpostData> outposts = playerOutposts.get(playerUuid);
        if (outposts == null || outposts.isEmpty()) {
            return;
        }

        for (OutpostData outpost : outposts) {
            if (!outpost.isActive()) {
                continue;
            }

            // Process siege events
            OutpostSiegeHandler.processSiege(world, outpost, this);

            // Check if player is within safe zone for regeneration buff
            BlockPos playerPos = player.getBlockPos();
            double distance = playerPos.getSquaredDistance(outpost.getPosition());

            if (distance <= REGENERATION_RADIUS * REGENERATION_RADIUS) {
                // Apply regeneration buff
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.REGENERATION, 40, 0, false, false));
            }

            // Refill supply chest if interval has passed
            if (outpost.getTimeSinceLastSupplyRefill() >= SUPPLY_REFILL_INTERVAL_MS) {
                refillSupplyChest(world, outpost);
            }

            // Spawn purple particle beam (every second)
            spawnWaystoneBeam(world, outpost.getPosition());
        }
    }

    /**
     * Creates a new outpost at the specified position.
     */
    public boolean createOutpost(ServerWorld world, BlockPos pos, ServerPlayerEntity player) {
        UUID playerUuid = player.getUuid();

        // Check if player has reached max outposts
        int currentCount = getOutpostCount(playerUuid);
        if (currentCount >= MAX_OUTPOSTS_PER_PLAYER) {
            player.sendMessage(Text.literal(
                "§c⚠ Maximum outposts reached! (Limit: " + MAX_OUTPOSTS_PER_PLAYER + ")"), false);
            return false;
        }

        // Check minimum distance from spawn
        BlockPos spawnPos = world.getSpawnPos();
        double distanceFromSpawn = Math.sqrt(
            Math.pow(pos.getX() - spawnPos.getX(), 2) +
            Math.pow(pos.getZ() - spawnPos.getZ(), 2)
        );

        if (distanceFromSpawn < MIN_DISTANCE_FROM_SPAWN) {
            player.sendMessage(Text.literal(
                "§c⚠ Too close to spawn! Minimum distance: " + MIN_DISTANCE_FROM_SPAWN + " blocks"), false);
            return false;
        }

        // Create outpost data
        OutpostData outpost = new OutpostData(pos, playerUuid, WAYSTONE_MAX_HEALTH);

        // Add to tracking maps
        playerOutposts.computeIfAbsent(playerUuid, k -> new ArrayList<>()).add(outpost);
        outpostsByPosition.put(pos, outpost);

        // Generate structure around waystone
        generateOutpostStructure(world, pos);

        // Update chain connections
        updateOutpostChains(playerUuid);

        // Set owner in block entity
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof WaystoneBlockEntity waystone) {
            waystone.setOwnerUuid(playerUuid);
        }

        // Notify player
        player.sendMessage(Text.literal("§6⚡ OUTPOST ESTABLISHED"), false);

        // Play creation sound and particles
        world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE,
            SoundCategory.BLOCKS, 1.0f, 1.0f);
        world.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING,
            pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
            50, 0.5, 0.5, 0.5, 0.1);

        // Save data
        savePlayerData(playerUuid);

        GoingTheDistance.LOGGER.info("Outpost created at {} by player {}",
            pos, player.getName().getString());

        return true;
    }

    /**
     * Generates the outpost structure around the waystone.
     */
    private void generateOutpostStructure(ServerWorld world, BlockPos center) {
        // 7x7 stone brick platform
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos platformPos = center.add(x, -1, z);
                world.setBlockState(platformPos, Blocks.STONE_BRICKS.getDefaultState());
            }
        }

        // 4 stone brick walls at corners (5 blocks tall)
        int[][] corners = {{-3, -3}, {-3, 3}, {3, -3}, {3, 3}};
        for (int[] corner : corners) {
            for (int y = 0; y < 5; y++) {
                BlockPos wallPos = center.add(corner[0], y, corner[1]);
                world.setBlockState(wallPos, Blocks.STONE_BRICKS.getDefaultState());
            }
            // Place torch on top
            BlockPos torchPos = center.add(corner[0], 5, corner[1]);
            world.setBlockState(torchPos, Blocks.TORCH.getDefaultState());
        }

        // Supply chest near waystone (2 blocks north)
        BlockPos chestPos = center.add(0, 0, -2);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());

        // Initialize chest with first supply drop
        BlockEntity blockEntity = world.getBlockEntity(chestPos);
        if (blockEntity instanceof ChestBlockEntity chest) {
            fillSupplyChest(chest, world.random);
        }
    }

    /**
     * Refills the supply chest at an outpost.
     */
    private void refillSupplyChest(ServerWorld world, OutpostData outpost) {
        BlockPos chestPos = outpost.getPosition().add(0, 0, -2);
        BlockEntity blockEntity = world.getBlockEntity(chestPos);

        if (blockEntity instanceof ChestBlockEntity chest) {
            fillSupplyChest(chest, world.random);
            outpost.setLastSupplyRefill(System.currentTimeMillis());

            // Notify owner if nearby
            notifyPlayer(outpost.getOwnerUuid(), world,
                Text.literal("§e⚡ Outpost supplies refilled!"));

            GoingTheDistance.LOGGER.debug("Refilled supply chest at {}", outpost.getPosition());
        }
    }

    private void fillSupplyChest(ChestBlockEntity chest, net.minecraft.util.math.random.Random random) {
        chest.clear();

        // Food: 8-16 bread/cooked meat
        int foodCount = 8 + random.nextInt(9);
        ItemStack food = random.nextBoolean() ?
            new ItemStack(Items.BREAD, foodCount) :
            new ItemStack(Items.COOKED_BEEF, foodCount);
        chest.setStack(0, food);

        // Blocks: 32-64 stone/wood
        int blockCount = 32 + random.nextInt(33);
        ItemStack blocks = random.nextBoolean() ?
            new ItemStack(Items.STONE, blockCount) :
            new ItemStack(Items.OAK_PLANKS, blockCount);
        chest.setStack(1, blocks);

        // Torches: 16-32
        int torchCount = 16 + random.nextInt(17);
        chest.setStack(2, new ItemStack(Items.TORCH, torchCount));

        // Arrows: 32-64
        int arrowCount = 32 + random.nextInt(33);
        chest.setStack(3, new ItemStack(Items.ARROW, arrowCount));
    }

    /**
     * Called when a waystone block is destroyed.
     */
    public void onWaystoneDestroyed(ServerWorld world, BlockPos pos) {
        OutpostData outpost = outpostsByPosition.get(pos);
        if (outpost == null) {
            return;
        }

        // Trigger siege defeat
        OutpostSiegeHandler.siegeDefeat(world, outpost, this);

        // Remove from tracking
        UUID ownerUuid = outpost.getOwnerUuid();
        List<OutpostData> playerOutpostList = playerOutposts.get(ownerUuid);
        if (playerOutpostList != null) {
            playerOutpostList.remove(outpost);
        }
        outpostsByPosition.remove(pos);

        // Update chains
        updateOutpostChains(ownerUuid);

        // Save data
        savePlayerData(ownerUuid);

        GoingTheDistance.LOGGER.info("Outpost destroyed at {}", pos);
    }

    /**
     * Updates outpost chain connections for a player.
     */
    private void updateOutpostChains(UUID playerUuid) {
        List<OutpostData> outposts = playerOutposts.get(playerUuid);
        if (outposts == null || outposts.size() < 2) {
            return;
        }

        // Clear existing connections
        for (OutpostData outpost : outposts) {
            outpost.getConnectedOutposts().clear();
        }

        // Find connections within chain distance
        for (int i = 0; i < outposts.size(); i++) {
            OutpostData outpost1 = outposts.get(i);
            for (int j = i + 1; j < outposts.size(); j++) {
                OutpostData outpost2 = outposts.get(j);

                double distance = Math.sqrt(
                    Math.pow(outpost1.getPosition().getX() - outpost2.getPosition().getX(), 2) +
                    Math.pow(outpost1.getPosition().getZ() - outpost2.getPosition().getZ(), 2)
                );

                if (distance <= OUTPOST_CHAIN_DISTANCE) {
                    outpost1.addConnectedOutpost(outpost2.getPosition());
                    outpost2.addConnectedOutpost(outpost1.getPosition());
                }
            }
        }

        GoingTheDistance.LOGGER.debug("Updated outpost chains for player {}", playerUuid);
    }

    /**
     * Spawns purple particle beam from waystone.
     */
    private void spawnWaystoneBeam(ServerWorld world, BlockPos pos) {
        // Spawn particles up to 20 blocks high
        for (int y = 0; y < 20; y++) {
            world.spawnParticles(ParticleTypes.END_ROD,
                pos.getX() + 0.5,
                pos.getY() + y + 0.5,
                pos.getZ() + 0.5,
                1, 0.1, 0.1, 0.1, 0);
        }
    }

    /**
     * Checks if a position is within an active outpost's safe zone.
     */
    public boolean isInSafeZone(BlockPos pos) {
        for (OutpostData outpost : outpostsByPosition.values()) {
            if (!outpost.isActive()) {
                continue;
            }

            double distance = Math.sqrt(
                Math.pow(pos.getX() - outpost.getPosition().getX(), 2) +
                Math.pow(pos.getZ() - outpost.getPosition().getZ(), 2)
            );

            if (distance <= SAFE_ZONE_RADIUS) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets spawn rate multiplier for a position (reduced in safe zones).
     */
    public double getSafeZoneSpawnMultiplier(BlockPos pos) {
        if (isInSafeZone(pos)) {
            return 0.1; // 90% reduction
        }
        return 1.0;
    }

    /**
     * Notifies a player if they're online.
     */
    public void notifyPlayer(UUID playerUuid, ServerWorld world, Text message) {
        ServerPlayerEntity player = world.getServer().getPlayerManager().getPlayer(playerUuid);
        if (player != null) {
            player.sendMessage(message, false);
        }
    }

    // Data persistence methods

    public void savePlayerData(UUID playerUuid) {
        try {
            Files.createDirectories(dataPath);
            Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");

            List<OutpostData> outposts = playerOutposts.getOrDefault(playerUuid, new ArrayList<>());
            String json = GSON.toJson(outposts);
            Files.writeString(playerFile, json);

            GoingTheDistance.LOGGER.debug("Saved outpost data for player {}", playerUuid);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to save outpost data for player " + playerUuid, e);
        }
    }

    public void loadPlayerData(UUID playerUuid) {
        try {
            Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
            if (Files.exists(playerFile)) {
                String json = Files.readString(playerFile);
                List<OutpostData> outposts = GSON.fromJson(json,
                    new TypeToken<List<OutpostData>>(){}.getType());

                playerOutposts.put(playerUuid, outposts);

                // Rebuild position index
                for (OutpostData outpost : outposts) {
                    outpostsByPosition.put(outpost.getPosition(), outpost);
                }

                GoingTheDistance.LOGGER.debug("Loaded outpost data for player {} ({} outposts)",
                    playerUuid, outposts.size());
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load outpost data for player " + playerUuid, e);
        }
    }

    public void loadAllPlayerData() {
        try {
            if (Files.exists(dataPath) && Files.isDirectory(dataPath)) {
                Files.list(dataPath)
                    .filter(path -> path.toString().endsWith(".json"))
                    .forEach(path -> {
                        String fileName = path.getFileName().toString();
                        String uuidStr = fileName.substring(0, fileName.length() - 5);
                        try {
                            UUID playerUuid = UUID.fromString(uuidStr);
                            loadPlayerData(playerUuid);
                        } catch (IllegalArgumentException e) {
                            GoingTheDistance.LOGGER.warn("Invalid UUID in filename: {}", fileName);
                        }
                    });
                GoingTheDistance.LOGGER.info("Loaded outpost data for {} players", playerOutposts.size());
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load outpost data", e);
        }
    }

    public void saveAllPlayerData() {
        for (UUID playerUuid : playerOutposts.keySet()) {
            savePlayerData(playerUuid);
        }
        GoingTheDistance.LOGGER.info("Saved outpost data for {} players", playerOutposts.size());
    }

    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
    }

    // Getters

    public int getOutpostCount(UUID playerUuid) {
        List<OutpostData> outposts = playerOutposts.get(playerUuid);
        return outposts != null ? outposts.size() : 0;
    }

    public OutpostData getOutpostAtPosition(BlockPos pos) {
        return outpostsByPosition.get(pos);
    }

    public List<OutpostData> getPlayerOutposts(UUID playerUuid) {
        return playerOutposts.getOrDefault(playerUuid, new ArrayList<>());
    }
}
