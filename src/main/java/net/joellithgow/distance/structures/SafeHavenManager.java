package net.joellithgow.distance.structures;

import com.google.gson.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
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
 * Manages Safe Haven structures throughout the world.
 *
 * Responsibilities:
 * - Track generated haven locations
 * - Determine when/where to generate new havens
 * - Apply safe zone effects to players
 * - Prevent mob spawning in safe zones
 * - Manage guardian mob clusters around havens
 */
public class SafeHavenManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Configuration
    private static final int SAFE_ZONE_RADIUS = 50;
    private static final int DETECTION_RADIUS = 200;
    private static final int GUARDIAN_SPAWN_RADIUS_MIN = 60;
    private static final int GUARDIAN_SPAWN_RADIUS_MAX = 80;
    private static final int GENERATION_INTERVAL = 2500; // Blocks between havens

    // Per-world safe haven data
    private final Map<String, List<SafeHavenData>> worldHavens = new HashMap<>();

    // Player tracking
    private final Map<UUID, BlockPos> lastKnownPositions = new HashMap<>();
    private final Map<UUID, SafeHavenPlayerData> playerDiscoveryData = new HashMap<>();
    private final Map<UUID, Boolean> inSafeZone = new HashMap<>();
    private final Map<UUID, Long> lastSafeZoneMessage = new HashMap<>();

    // Tick counter for periodic updates
    private int tickCounter = 0;

    // Data persistence
    private final Path dataPath;

    public SafeHavenManager(Path dataPath) {
        this.dataPath = dataPath;
        loadData();
    }

    /**
     * Loads discovery data for a player when they join.
     * Called from onPlayerJoin or on first access.
     */
    private SafeHavenPlayerData loadPlayerData(UUID playerUuid) {
        SafeHavenPlayerData data = SafeHavenPlayerData.load(playerUuid, dataPath);
        playerDiscoveryData.put(playerUuid, data);
        return data;
    }

    /**
     * Gets or loads player discovery data.
     */
    private SafeHavenPlayerData getPlayerData(UUID playerUuid) {
        return playerDiscoveryData.computeIfAbsent(playerUuid, this::loadPlayerData);
    }

    /**
     * Checks if a Safe Haven should be generated near the player's current position.
     * Generates structure at deterministic locations based on world seed and distance intervals.
     *
     * @param player The player exploring
     * @param world The server world
     */
    public void checkAndGenerateHaven(ServerPlayerEntity player, ServerWorld world) {
        BlockPos playerPos = player.getBlockPos();
        BlockPos spawnPos = world.getSpawnPos();

        double distanceFromSpawn = Math.sqrt(
            Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
            Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
        );

        // Only generate havens at 2000+ blocks from spawn
        if (distanceFromSpawn < 2000) {
            return;
        }

        // Calculate deterministic haven position based on distance tier
        int distanceTier = (int) (distanceFromSpawn / GENERATION_INTERVAL);
        long worldSeed = world.getSeed();

        // Generate deterministic position for this tier
        BlockPos havenPos = calculateHavenPosition(spawnPos, distanceTier, worldSeed);

        // Check if player is near this potential haven location
        double distanceToHaven = Math.sqrt(
            Math.pow(playerPos.getX() - havenPos.getX(), 2) +
            Math.pow(playerPos.getZ() - havenPos.getZ(), 2)
        );

        // Generate if player is within 100 blocks and haven doesn't exist yet
        if (distanceToHaven < 100) {
            String worldKey = getWorldKey(world);
            if (!isHavenGenerated(worldKey, havenPos)) {
                generateHaven(world, havenPos, distanceFromSpawn);
            }
        }
    }

    /**
     * Calculates deterministic haven position based on distance tier and world seed.
     */
    private BlockPos calculateHavenPosition(BlockPos spawnPos, int tier, long worldSeed) {
        // Use world seed and tier for deterministic positioning
        Random random = new Random(worldSeed + tier);

        // Spread havens in a circular pattern around spawn
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = (tier + 1) * GENERATION_INTERVAL;

        int x = spawnPos.getX() + (int) (Math.cos(angle) * distance);
        int z = spawnPos.getZ() + (int) (Math.sin(angle) * distance);

        return new BlockPos(x, 64, z); // Y will be adjusted to surface
    }

    /**
     * Checks if a haven is already generated at this position.
     */
    private boolean isHavenGenerated(String worldKey, BlockPos pos) {
        List<SafeHavenData> havens = worldHavens.get(worldKey);
        if (havens == null) {
            return false;
        }

        // Check if any haven is within 50 blocks of this position
        for (SafeHavenData haven : havens) {
            double distance = Math.sqrt(
                Math.pow(pos.getX() - haven.getCenterPos().getX(), 2) +
                Math.pow(pos.getZ() - haven.getCenterPos().getZ(), 2)
            );
            if (distance < 50) {
                return true;
            }
        }

        return false;
    }

    /**
     * Generates a Safe Haven structure and registers it.
     */
    private void generateHaven(ServerWorld world, BlockPos pos, double distanceFromSpawn) {
        boolean success = SafeHavenStructure.generate(world, pos, distanceFromSpawn);

        if (success) {
            String worldKey = getWorldKey(world);
            List<SafeHavenData> havens = worldHavens.computeIfAbsent(worldKey, k -> new ArrayList<>());

            SafeHavenData havenData = new SafeHavenData(pos, distanceFromSpawn, world.getTime());
            havens.add(havenData);

            saveData();

            GoingTheDistance.LOGGER.info("Registered Safe Haven at {} in world {}",
                pos, worldKey);
        }
    }

    /**
     * Processes safe zone effects for all players.
     * Called every second from the tick handler.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world) {
        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        // Check for nearby havens to generate
        checkAndGenerateHaven(player, world);

        // Process safe zone effects
        processSafeZoneEffects(player, world);

        // Check for sanctuary detection
        checkSanctuaryDetection(player, world);

        // Spawn beacon light beam particles
        spawnBeaconBeamParticles(player, world);

        // Track player position for achievement/discovery tracking
        lastKnownPositions.put(player.getUuid(), player.getBlockPos());
    }

    /**
     * Processes safe zone effects for a player.
     */
    private void processSafeZoneEffects(ServerPlayerEntity player, ServerWorld world) {
        BlockPos playerPos = player.getBlockPos();
        String worldKey = getWorldKey(world);
        List<SafeHavenData> havens = worldHavens.get(worldKey);

        if (havens == null) {
            return;
        }

        boolean playerInSafeZone = false;
        SafeHavenData nearestHaven = null;

        // Check if player is in any safe zone
        for (SafeHavenData haven : havens) {
            if (haven.isInSafeZone(playerPos, SAFE_ZONE_RADIUS)) {
                playerInSafeZone = true;
                nearestHaven = haven;
                break;
            }
        }

        UUID playerId = player.getUuid();
        boolean wasInSafeZone = inSafeZone.getOrDefault(playerId, false);

        if (playerInSafeZone) {
            // Player entered safe zone
            if (!wasInSafeZone) {
                onEnterSafeZone(player, nearestHaven);
            }

            // Apply regeneration buff
            player.addStatusEffect(new StatusEffectInstance(
                StatusEffects.REGENERATION,
                30 * 20, // 30 seconds
                0, // Regeneration I
                false,
                false
            ));

            // Clear mob aggro
            clearMobAggro(player, world);

            // Spawn perimeter particles (every 5 seconds)
            if (world.getTime() % 100 == 0) {
                spawnPerimeterParticles(world, nearestHaven);
            }

            inSafeZone.put(playerId, true);
        } else {
            // Player left safe zone
            if (wasInSafeZone) {
                onLeaveSafeZone(player);
            }

            inSafeZone.put(playerId, false);
        }
    }

    /**
     * Called when player enters a safe zone.
     */
    private void onEnterSafeZone(ServerPlayerEntity player, SafeHavenData haven) {
        // Play peaceful sound
        player.playSoundToPlayer(
            SoundEvents.BLOCK_BELL_USE,
            SoundCategory.AMBIENT,
            1.0f,
            1.2f
        );

        // Send message
        player.sendMessage(
            Text.literal("§b§lSafe Haven")
                .append(Text.literal("\n§7You feel a sense of calm wash over you...")),
            false
        );

        // Mark as discovered using persistent data
        UUID playerId = player.getUuid();
        SafeHavenPlayerData playerData = getPlayerData(playerId);

        if (playerData.discoverHaven(haven.getCenterPos())) {
            // First time discovering this haven
            player.sendMessage(
                Text.literal("§6Safe Haven Discovered!"),
                true
            );

            GoingTheDistance.LOGGER.info("Player {} discovered Safe Haven at {}",
                player.getName().getString(), haven.getCenterPos());

            // Save immediately after discovery
            playerData.save(dataPath);
        }

        GoingTheDistance.LOGGER.debug("Player {} entered safe zone at {}",
            player.getName().getString(), haven.getCenterPos());
    }

    /**
     * Called when player leaves a safe zone.
     */
    private void onLeaveSafeZone(ServerPlayerEntity player) {
        player.sendMessage(
            Text.literal("§c§lLeaving Safe Haven")
                .append(Text.literal("\n§7The dangers return...")),
            false
        );

        GoingTheDistance.LOGGER.debug("Player {} left safe zone",
            player.getName().getString());
    }

    /**
     * Clears aggro from hostile mobs targeting players in safe zones.
     */
    private void clearMobAggro(ServerPlayerEntity player, ServerWorld world) {
        Box searchBox = new Box(player.getBlockPos()).expand(SAFE_ZONE_RADIUS);

        for (HostileEntity mob : world.getEntitiesByClass(
            HostileEntity.class,
            searchBox,
            entity -> entity.getTarget() == player
        )) {
            // Clear target
            mob.setTarget(null);

            // Make mob wander away
            mob.getNavigation().stop();
        }
    }

    /**
     * Spawns visual particle effects at the safe zone perimeter.
     */
    private void spawnPerimeterParticles(ServerWorld world, SafeHavenData haven) {
        BlockPos center = haven.getCenterPos();

        // Spawn particles in a circle around the perimeter
        for (int angle = 0; angle < 360; angle += 30) {
            double radians = Math.toRadians(angle);
            double x = center.getX() + Math.cos(radians) * SAFE_ZONE_RADIUS;
            double z = center.getZ() + Math.sin(radians) * SAFE_ZONE_RADIUS;
            double y = world.getTopY(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, (int) x, (int) z);

            world.spawnParticles(
                ParticleTypes.ENCHANT,
                x,
                y + 1,
                z,
                3,
                0.2, 0.5, 0.2,
                0.02
            );
        }
    }

    /**
     * Spawns beacon light beam particles for nearby havens.
     * Makes the havens visible from a distance.
     */
    private void spawnBeaconBeamParticles(ServerPlayerEntity player, ServerWorld world) {
        BlockPos playerPos = player.getBlockPos();
        String worldKey = getWorldKey(world);
        List<SafeHavenData> havens = worldHavens.get(worldKey);

        if (havens == null) {
            return;
        }

        // Only render beams for havens within 300 blocks
        for (SafeHavenData haven : havens) {
            double distance = Math.sqrt(
                Math.pow(playerPos.getX() - haven.getCenterPos().getX(), 2) +
                Math.pow(playerPos.getZ() - haven.getCenterPos().getZ(), 2)
            );

            if (distance <= 300) {
                BlockPos center = haven.getCenterPos();

                // Spawn vertical light beam particles (every 2 blocks up to 50 blocks high)
                for (int y = 0; y < 50; y += 2) {
                    // Light blue particles ascending
                    world.spawnParticles(
                        ParticleTypes.END_ROD,
                        center.getX() + 0.5,
                        center.getY() + y,
                        center.getZ() + 0.5,
                        2,
                        0.1, 0.5, 0.1,
                        0.01
                    );

                    // Additional glow particles
                    world.spawnParticles(
                        ParticleTypes.GLOW,
                        center.getX() + 0.5,
                        center.getY() + y,
                        center.getZ() + 0.5,
                        1,
                        0.05, 0.3, 0.05,
                        0.005
                    );
                }
            }
        }
    }

    /**
     * Checks if player is near an undiscovered haven and sends detection message.
     */
    private void checkSanctuaryDetection(ServerPlayerEntity player, ServerWorld world) {
        BlockPos playerPos = player.getBlockPos();
        String worldKey = getWorldKey(world);
        List<SafeHavenData> havens = worldHavens.get(worldKey);

        if (havens == null) {
            return;
        }

        UUID playerId = player.getUuid();
        SafeHavenPlayerData playerData = getPlayerData(playerId);

        for (SafeHavenData haven : havens) {
            // Skip if already discovered
            if (playerData.hasDiscovered(haven.getCenterPos())) {
                continue;
            }

            // Check if nearby
            if (haven.isNearby(playerPos, DETECTION_RADIUS)) {
                long currentTime = world.getTime();
                long lastMessage = lastSafeZoneMessage.getOrDefault(playerId, 0L);

                // Only send message once per minute
                if (currentTime - lastMessage > 20 * 60) {
                    player.sendMessage(
                        Text.literal("§d§oYou sense sanctuary nearby..."),
                        true
                    );

                    lastSafeZoneMessage.put(playerId, currentTime);
                }
            }
        }
    }

    /**
     * Checks if a position is within a safe zone (for mob spawn prevention).
     */
    public boolean isInSafeZone(ServerWorld world, BlockPos pos) {
        String worldKey = getWorldKey(world);
        List<SafeHavenData> havens = worldHavens.get(worldKey);

        if (havens == null) {
            return false;
        }

        for (SafeHavenData haven : havens) {
            if (haven.isInSafeZone(pos, SAFE_ZONE_RADIUS)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Checks if a player is currently in a safe zone.
     */
    public boolean isPlayerInSafeZone(UUID playerId) {
        return inSafeZone.getOrDefault(playerId, false);
    }

    /**
     * Gets the number of discovered havens for a player.
     */
    public int getDiscoveredCount(UUID playerId) {
        SafeHavenPlayerData playerData = getPlayerData(playerId);
        return playerData.getDiscoveredCount();
    }

    /**
     * Called when player disconnects.
     */
    public void onPlayerDisconnect(UUID playerId) {
        lastKnownPositions.remove(playerId);
        inSafeZone.remove(playerId);
        lastSafeZoneMessage.remove(playerId);

        // Save player discovery data on disconnect
        SafeHavenPlayerData playerData = playerDiscoveryData.get(playerId);
        if (playerData != null) {
            playerData.save(dataPath);
        }

        // Remove from memory (will reload on next join)
        playerDiscoveryData.remove(playerId);
    }

    // Data persistence

    private String getWorldKey(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    private void loadData() {
        // Load player discovery data on server start
        // Haven locations are NOT loaded - they regenerate deterministically
        GoingTheDistance.LOGGER.info("Safe Haven Manager initialized (player discoveries will load on join)");
    }

    private void saveData() {
        // Save all active player discovery data
        for (SafeHavenPlayerData playerData : playerDiscoveryData.values()) {
            playerData.save(dataPath);
        }
    }

    public void saveAllPlayerData() {
        saveData();
        GoingTheDistance.LOGGER.info("Saved Safe Haven discovery data for {} players",
            playerDiscoveryData.size());
    }
}
