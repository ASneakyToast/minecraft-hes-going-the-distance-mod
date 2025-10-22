package net.joellithgow.distance.artifacts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EntityType.EntityFactory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages artifact spawning, tracking, and power-up effects.
 * Handles the entire artifact lifecycle from spawn to expiration.
 */
public class ArtifactManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String DATA_FILE_NAME = "artifact_data.json";

    private final Path dataPath;
    private final Map<UUID, ArtifactData> playerData;

    // Tracked artifact entities in the world (UUID -> ArtifactType)
    private final Map<UUID, ArtifactType> trackedArtifacts;

    public ArtifactManager(Path dataPath) {
        this.dataPath = dataPath;
        this.playerData = new ConcurrentHashMap<>();
        this.trackedArtifacts = new ConcurrentHashMap<>();

        // Create data directory if it doesn't exist
        try {
            Files.createDirectories(dataPath);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to create artifact data directory", e);
        }
    }

    /**
     * Main tick method called every second for each player
     */
    public void tick(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn) {
        UUID playerUuid = player.getUuid();
        ArtifactData data = getOrCreateData(playerUuid);

        // Check if artifacts should spawn for this player
        trySpawnArtifact(player, world, distanceFromSpawn, data);

        // Check proximity to artifact location
        checkArtifactProximity(player, world, data);

        // Process active artifact effects
        processActiveArtifactEffects(player, world, data);

        // Spawn particle auras
        spawnArtifactParticles(player, world, data);
    }

    /**
     * Attempts to spawn an artifact near the player based on distance and timing
     */
    private void trySpawnArtifact(ServerPlayerEntity player, ServerWorld world,
                                  double distanceFromSpawn, ArtifactData data) {
        // Don't spawn artifacts below minimum distance
        if (distanceFromSpawn < GoingTheDistance.getConfig().getArtifactMinDistance()) {
            return;
        }

        // Fix (Compilation Attempt 1): WaveManager doesn't have isInWave method, only isInBreathingRoom
        // Don't spawn if player is in breathing room after wave
        if (GoingTheDistance.getWaveManager().isInBreathingRoom(player.getUuid())) {
            return;
        }

        // Fix (Compilation Attempt 1): SafeHavenManager.isInSafeZone requires (ServerWorld, BlockPos)
        // Don't spawn if player is in safe zone
        if (GoingTheDistance.getConfig().isSafeHavensEnabled() &&
            GoingTheDistance.getSafeHavenManager().isInSafeZone(world, player.getBlockPos())) {
            return;
        }

        // Don't spawn if artifact already exists for this player
        if (data.getActiveArtifactLocation().isPresent()) {
            return;
        }

        // Calculate spawn timing
        long currentTime = world.getTime();
        long timeSinceLastSpawn = currentTime - data.getLastSpawnTime();

        // Calculate spawn chance based on distance and time
        double spawnChance = calculateSpawnChance(distanceFromSpawn, timeSinceLastSpawn);

        if (world.random.nextDouble() < spawnChance) {
            spawnArtifact(player, world, data);
        }
    }

    /**
     * Calculates the spawn chance based on distance and time since last spawn
     */
    private double calculateSpawnChance(double distanceFromSpawn, long timeSinceLastSpawn) {
        // Base spawn interval: 2-5 minutes at 3000 blocks
        // Higher distance: 1-2 minutes at 8000+ blocks

        // Minimum time before spawn can occur (1 minute = 1200 ticks)
        long minSpawnInterval = 1200;
        if (timeSinceLastSpawn < minSpawnInterval) {
            return 0.0;
        }

        // Base spawn chance per second
        double baseChance;
        if (distanceFromSpawn >= 8000) {
            // High distance: 1-2 minute interval = ~1.4% chance per second
            baseChance = GoingTheDistance.getConfig().getArtifactSpawnChanceHigh();
        } else {
            // Normal distance: 2-5 minute interval = ~0.5% chance per second
            baseChance = GoingTheDistance.getConfig().getArtifactSpawnChanceNormal();
        }

        // Increase chance the longer it's been since last spawn
        double timeMultiplier = Math.min(2.0, timeSinceLastSpawn / 6000.0); // Cap at 2x after 5 minutes

        return baseChance * timeMultiplier;
    }

    /**
     * Spawns an artifact item entity in the world near the player
     */
    private void spawnArtifact(ServerPlayerEntity player, ServerWorld world, ArtifactData data) {
        // Fix (Compilation Attempt 1): Minecraft Random cannot be converted to java.util.Random
        // Use world.getRandom() which returns net.minecraft.util.math.random.Random
        // Select artifact type based on weighted probability
        ArtifactType type = ArtifactType.selectWeighted(new java.util.Random(world.getRandom().nextLong()));

        // Find spawn position
        BlockPos spawnPos = findSurfaceSpawnPos(player.getBlockPos(), world);
        if (spawnPos == null) {
            return; // Failed to find valid spawn position
        }

        // Create artifact item
        ItemStack artifactStack = createArtifactItem(type);

        // Spawn item entity
        ItemEntity itemEntity = new ItemEntity(
            world,
            spawnPos.getX() + 0.5,
            spawnPos.getY() + 1.0,
            spawnPos.getZ() + 0.5,
            artifactStack
        );

        // Make it not despawn for 5 minutes
        itemEntity.setCovetedItem();
        itemEntity.setNeverDespawn();

        // Add to world
        world.spawnEntity(itemEntity);

        // Track this artifact
        trackedArtifacts.put(itemEntity.getUuid(), type);

        // Update player data
        data.setActiveArtifactLocation(spawnPos);
        data.setLastSpawnTime(world.getTime());

        GoingTheDistance.LOGGER.info("Spawned {} artifact at {} for player {}",
            type.getDisplayName(), spawnPos, player.getName().getString());
    }

    /**
     * Finds a valid surface spawn position near the player
     */
    private BlockPos findSurfaceSpawnPos(BlockPos playerPos, ServerWorld world) {
        // Fix (Compilation Attempt 1): Use world.getRandom() instead of world.random
        net.minecraft.util.math.random.Random random = world.getRandom();

        // Try 10 times to find a valid spawn position
        for (int attempt = 0; attempt < 10; attempt++) {
            // Random offset 50-100 blocks from player
            int offsetX = (random.nextInt(51) + 50) * (random.nextBoolean() ? 1 : -1);
            int offsetZ = (random.nextInt(51) + 50) * (random.nextBoolean() ? 1 : -1);

            int x = playerPos.getX() + offsetX;
            int z = playerPos.getZ() + offsetZ;
            int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z);

            BlockPos spawnPos = new BlockPos(x, y, z);

            // Verify it's a safe spawn location (not in lava, not in water)
            if (world.getBlockState(spawnPos).isAir() &&
                world.getBlockState(spawnPos.down()).isSolid()) {
                return spawnPos;
            }
        }

        return null; // Failed to find valid position
    }

    /**
     * Creates an artifact item with enchantment glint and lore
     */
    private ItemStack createArtifactItem(ArtifactType type) {
        ItemStack stack = new ItemStack(type.getBaseItem());

        // Add enchantment glint
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);

        // Set custom name
        stack.set(DataComponentTypes.CUSTOM_NAME, type.getFormattedName());

        // Add lore
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal(type.getDescription()).formatted(Formatting.GRAY, Formatting.ITALIC));
        lore.add(Text.literal(""));
        lore.add(Text.literal("Duration: " + type.getDurationSeconds() + "s")
            .formatted(Formatting.BLUE));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));

        // Fix (Compilation Attempt 1): Use data component API instead of NBT
        // Add custom NBT for identification using CUSTOM_DATA component
        NbtCompound nbt = new NbtCompound();
        nbt.putString("ArtifactType", type.name());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        return stack;
    }

    /**
     * Checks if player is near an artifact and sends proximity messages
     */
    private void checkArtifactProximity(ServerPlayerEntity player, ServerWorld world, ArtifactData data) {
        Optional<BlockPos> locationOpt = data.getActiveArtifactLocation();
        if (locationOpt.isEmpty()) {
            return;
        }

        BlockPos artifactPos = locationOpt.get();
        double distance = player.getBlockPos().getSquaredDistance(artifactPos);

        // Detection message at 100 blocks
        if (distance <= 10000 && !data.isDetectionMessageSent()) { // 100^2 = 10000
            player.sendMessage(
                Text.literal("You sense ancient power nearby...")
                    .formatted(Formatting.LIGHT_PURPLE, Formatting.ITALIC),
                false
            );
            data.setDetectionMessageSent(true);
        }

        // Spawn particle beam marker when within 150 blocks
        if (distance <= 22500) { // 150^2 = 22500
            // Find the artifact type by checking tracked artifacts
            ArtifactType type = findArtifactTypeAtLocation(world, artifactPos);
            if (type != null) {
                spawnParticleBeam(world, artifactPos, type);
            }
        }
    }

    /**
     * Finds the artifact type at a given location by checking ItemEntities
     */
    private ArtifactType findArtifactTypeAtLocation(ServerWorld world, BlockPos pos) {
        // Fix (Compilation Attempt 1): Use getEntitiesByClass instead of getEntitiesByType
        // Check all item entities near the position
        List<ItemEntity> nearbyItems = world.getEntitiesByClass(
            ItemEntity.class,
            new net.minecraft.util.math.Box(pos).expand(2.0),
            entity -> entity.getBlockPos().isWithinDistance(pos, 2.0)
        );

        for (ItemEntity itemEntity : nearbyItems) {
            ItemStack stack = itemEntity.getStack();
            // Fix (Compilation Attempt 1): Use CUSTOM_DATA component instead of getNbt()
            NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
            if (customData != null) {
                NbtCompound nbt = customData.copyNbt();
                if (nbt.contains("ArtifactType")) {
                    String typeName = nbt.getString("ArtifactType");
                    try {
                        return ArtifactType.valueOf(typeName);
                    } catch (IllegalArgumentException e) {
                        // Invalid artifact type
                    }
                }
            }
        }

        return null;
    }

    /**
     * Spawns a vertical particle beam to mark artifact location
     */
    private void spawnParticleBeam(ServerWorld world, BlockPos pos, ArtifactType type) {
        // Spawn particles every tick forms a continuous beam
        for (int y = 0; y < 30; y++) {
            world.spawnParticles(
                type.getParticleEffect(),
                pos.getX() + 0.5,
                pos.getY() + y,
                pos.getZ() + 0.5,
                1,      // count
                0.1,    // deltaX
                0.1,    // deltaY
                0.1,    // deltaZ
                0.01    // speed
            );
        }
    }

    /**
     * Handles artifact pickup when player collects the item
     */
    public void onArtifactPickup(ServerPlayerEntity player, ItemStack stack, ServerWorld world) {
        // Fix (Compilation Attempt 1): Use CUSTOM_DATA component instead of getNbt()
        // Verify it's an artifact
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) {
            return;
        }

        NbtCompound nbt = customData.copyNbt();
        if (!nbt.contains("ArtifactType")) {
            return;
        }

        String typeName = nbt.getString("ArtifactType");
        ArtifactType type;
        try {
            type = ArtifactType.valueOf(typeName);
        } catch (IllegalArgumentException e) {
            return; // Invalid artifact type
        }

        UUID playerUuid = player.getUuid();
        ArtifactData data = getOrCreateData(playerUuid);

        // Check if player already has this artifact type active
        if (data.getActiveArtifact().isPresent() &&
            data.getActiveArtifact().get() == type) {
            // Extend duration by 50%
            long extensionTicks = type.getDurationTicks() / 2;
            long newStartTime = data.getActiveArtifactStartTime() - extensionTicks;
            data.setActiveArtifact(type, newStartTime);

            player.sendMessage(
                Text.literal("⚡ " + type.getDisplayName() + " Extended!")
                    .formatted(Formatting.GOLD, Formatting.BOLD),
                true // Action bar
            );
        } else {
            // Activate new artifact
            data.setActiveArtifact(type, world.getTime());

            player.sendMessage(
                Text.literal("⚡ " + type.getDisplayName().toUpperCase() + " ACTIVATED!")
                    .formatted(Formatting.GOLD, Formatting.BOLD),
                true // Action bar
            );
        }

        // Clear artifact location (picked up)
        data.clearActiveArtifactLocation();

        // Play pickup sound
        player.playSoundToPlayer(
            type.getPickupSound(),
            SoundCategory.PLAYERS,
            1.0f,
            1.0f
        );

        GoingTheDistance.LOGGER.info("Player {} activated artifact {}",
            player.getName().getString(), type.getDisplayName());
    }

    /**
     * Processes active artifact effects and special mechanics
     */
    private void processActiveArtifactEffects(ServerPlayerEntity player, ServerWorld world, ArtifactData data) {
        Optional<ArtifactType> activeArtifactOpt = data.getActiveArtifact();
        if (activeArtifactOpt.isEmpty()) {
            return;
        }

        ArtifactType type = activeArtifactOpt.get();
        long currentTime = world.getTime();

        // Check if artifact expired
        if (data.isActiveArtifactExpired(currentTime)) {
            player.sendMessage(
                Text.literal("Power exhausted.")
                    .formatted(Formatting.GRAY),
                true // Action bar
            );
            data.clearActiveArtifact();
            return;
        }

        // Send expiration warning at 10 seconds remaining
        if (data.shouldSendExpirationWarning(currentTime)) {
            player.sendMessage(
                Text.literal("⚠ Power fading...")
                    .formatted(Formatting.YELLOW),
                true // Action bar
            );
            data.setExpirationWarningSent(true);
        }

        // Apply status effects (refresh every tick to ensure they stay active)
        applyArtifactEffects(player, type);

        // Process special mechanics
        switch (type) {
            case PHANTOM_VEIL:
                clearMobAggro(player, world);
                break;

            case STORM_CALLER:
                // Lightning strikes every 3 seconds (60 ticks)
                long timeSinceLastStrike = currentTime - data.getLastLightningStrike();
                if (timeSinceLastStrike >= 60) {
                    strikeNearbyMobs(player, world);
                    data.setLastLightningStrike(currentTime);
                }
                break;

            case BERSERKER_TOTEM:
            case TITAN_ENDURANCE:
                // These only use status effects, no special mechanics
                break;
        }
    }

    /**
     * Applies status effects based on artifact type
     */
    private void applyArtifactEffects(ServerPlayerEntity player, ArtifactType type) {
        switch (type) {
            case BERSERKER_TOTEM:
                // Strength II, Resistance II, Speed I, Health Boost (4 hearts)
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.STRENGTH, 40, 1, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.RESISTANCE, 40, 1, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.SPEED, 40, 0, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.HEALTH_BOOST, 40, 1, false, false, true)); // +4 hearts
                break;

            case PHANTOM_VEIL:
                // Invisibility, Speed II
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.INVISIBILITY, 40, 0, false, false, false));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.SPEED, 40, 1, false, false, true));
                break;

            case STORM_CALLER:
                // No status effects, only lightning mechanics
                break;

            case TITAN_ENDURANCE:
                // Regeneration III, Absorption IV (8 hearts), Fire Resistance
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.REGENERATION, 40, 2, false, false, true));
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.ABSORPTION, 40, 3, false, false, true)); // +8 hearts
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.FIRE_RESISTANCE, 40, 0, false, false, true));
                break;
        }
    }

    /**
     * Clears aggro from nearby mobs (Phantom Veil effect)
     */
    private void clearMobAggro(ServerPlayerEntity player, ServerWorld world) {
        // Find all mobs within 32 blocks
        List<MobEntity> nearbyMobs = world.getEntitiesByClass(
            MobEntity.class,
            player.getBoundingBox().expand(32.0),
            mob -> mob.isAlive()
        );

        for (MobEntity mob : nearbyMobs) {
            // Clear target if it's the player
            if (mob.getTarget() == player) {
                mob.setTarget(null);
            }
        }
    }

    /**
     * Strikes nearby hostile mobs with lightning (Storm Caller effect)
     */
    private void strikeNearbyMobs(ServerPlayerEntity player, ServerWorld world) {
        // Find all hostile mobs within 15 blocks
        List<MobEntity> hostileMobs = world.getEntitiesByClass(
            MobEntity.class,
            player.getBoundingBox().expand(15.0),
            mob -> mob.isAlive() && mob.isAttacking()
        );

        if (hostileMobs.isEmpty()) {
            return;
        }

        // Strike up to 3 random mobs
        Collections.shuffle(hostileMobs);
        int strikesRemaining = Math.min(3, hostileMobs.size());

        for (int i = 0; i < strikesRemaining; i++) {
            MobEntity target = hostileMobs.get(i);

            // Spawn lightning bolt (cosmetic + damage)
            EntityType.LIGHTNING_BOLT.spawn(
                world,
                target.getBlockPos(),
                net.minecraft.entity.SpawnReason.TRIGGERED
            );
        }

        // Play thunder sound
        player.playSoundToPlayer(
            SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
            SoundCategory.WEATHER,
            0.8f,
            1.0f
        );
    }

    /**
     * Spawns particle auras around the player
     */
    private void spawnArtifactParticles(ServerPlayerEntity player, ServerWorld world, ArtifactData data) {
        Optional<ArtifactType> activeArtifactOpt = data.getActiveArtifact();
        if (activeArtifactOpt.isEmpty()) {
            return;
        }

        ArtifactType type = activeArtifactOpt.get();

        // Spawn particles around player in a circle
        Vec3d playerPos = player.getPos();
        // Fix (Compilation Attempt 1): Use world.getRandom() instead of world.random
        net.minecraft.util.math.random.Random random = world.getRandom();

        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * 2 * Math.PI;
            double radius = 0.8;
            double offsetX = Math.cos(angle) * radius;
            double offsetZ = Math.sin(angle) * radius;
            double offsetY = random.nextDouble() * 1.5;

            world.spawnParticles(
                type.getParticleEffect(),
                playerPos.x + offsetX,
                playerPos.y + offsetY,
                playerPos.z + offsetZ,
                1,      // count
                0.1,    // deltaX
                0.1,    // deltaY
                0.1,    // deltaZ
                0.01    // speed
            );
        }
    }

    // Data management methods

    private ArtifactData getOrCreateData(UUID playerUuid) {
        return playerData.computeIfAbsent(playerUuid, uuid -> {
            ArtifactData data = loadPlayerData(uuid);
            return data != null ? data : new ArtifactData();
        });
    }

    private ArtifactData loadPlayerData(UUID playerUuid) {
        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        if (!Files.exists(playerFile)) {
            return null;
        }

        try {
            String json = Files.readString(playerFile);
            return GSON.fromJson(json, ArtifactData.class);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load artifact data for player {}", playerUuid, e);
            return null;
        }
    }

    public void savePlayerData(UUID playerUuid) {
        ArtifactData data = playerData.get(playerUuid);
        if (data == null) {
            return;
        }

        Path playerFile = dataPath.resolve(playerUuid.toString() + ".json");
        try {
            String json = GSON.toJson(data);
            Files.writeString(playerFile, json);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to save artifact data for player {}", playerUuid, e);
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
