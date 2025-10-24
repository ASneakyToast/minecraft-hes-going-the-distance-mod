package net.joellithgow.distance.retreat;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages the Last Stand buff system that rewards tactical retreats.
 * Players below 30% health who move toward spawn receive powerful buffs.
 */
public class RetreatManager {
    private final Map<UUID, RetreatData> playerData;
    private final Path dataDirectory;

    // Last Stand thresholds
    private static final double LAST_STAND_HEALTH_THRESHOLD = 0.3; // 30% health (6 hearts)
    private static final double RETREAT_DOT_PRODUCT_THRESHOLD = 0.3; // Allows some lateral movement
    private static final int LAST_STAND_CHECK_INTERVAL = 10; // Check every 10 ticks

    // Achievement thresholds
    private static final double LIVED_TO_FIGHT_HEALTH_THRESHOLD = 0.2; // 20% health
    private static final double LIVED_TO_FIGHT_DISTANCE_THRESHOLD = 5000.0; // 5000+ blocks
    private static final int LIVED_TO_FIGHT_TICKS_REQUIRED = 600; // 30 seconds of retreating

    private int tickCounter = 0;

    public RetreatManager(Path dataDirectory) {
        this.playerData = new HashMap<>();
        this.dataDirectory = dataDirectory;
    }

    /**
     * Get or load player retreat data.
     */
    public RetreatData getPlayerData(UUID playerUuid) {
        if (!playerData.containsKey(playerUuid)) {
            RetreatData data = RetreatData.load(playerUuid, dataDirectory);
            playerData.put(playerUuid, data);
        }
        return playerData.get(playerUuid);
    }

    /**
     * Tick method called from main mod class.
     * Checks Last Stand conditions and applies buffs accordingly.
     */
    public void tick(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn) {
        tickCounter++;
        if (tickCounter < LAST_STAND_CHECK_INTERVAL) {
            return;
        }
        tickCounter = 0;

        RetreatData data = getPlayerData(player.getUuid());
        BlockPos worldSpawn = world.getSpawnPos();

        // Calculate player health percentage
        float currentHealth = player.getHealth();
        float maxHealth = player.getMaxHealth();
        double healthPercent = currentHealth / maxHealth;

        // Check if player meets Last Stand health requirement
        boolean lowHealth = healthPercent <= LAST_STAND_HEALTH_THRESHOLD;

        // Check if player is moving toward spawn
        boolean movingTowardSpawn = isMovingTowardSpawn(player, worldSpawn);

        // Determine if Last Stand should be active
        boolean shouldBeActive = lowHealth && movingTowardSpawn && distanceFromSpawn > 100;

        if (shouldBeActive) {
            // Activate or maintain Last Stand
            if (!data.isLastStandActive()) {
                data.activateLastStand(world.getTime());
                GoingTheDistance.LOGGER.debug("Player {} activated Last Stand at distance {}",
                    player.getName().getString(), (int) distanceFromSpawn);
            }

            // Apply Last Stand buffs
            applyLastStandBuffs(player, world);

            // Track consecutive retreat ticks for achievement
            data.incrementConsecutiveRetreatTicks();

            // Check for "Lived to Fight Another Day" achievement
            if (!data.hasLivedToFightAnotherDay() &&
                healthPercent <= LIVED_TO_FIGHT_HEALTH_THRESHOLD &&
                distanceFromSpawn >= LIVED_TO_FIGHT_DISTANCE_THRESHOLD &&
                data.getConsecutiveRetreatTicks() >= LIVED_TO_FIGHT_TICKS_REQUIRED) {

                data.markLivedToFightAnotherDay();
                data.recordSuccessfulRetreat(distanceFromSpawn);
                GoingTheDistance.getAdvancementManager().grantAdvancement(player, "lived_to_fight_another_day");

                // Grant Survivor's Token
                if (!data.hasSurvivorsToken()) {
                    data.grantSurvivorsToken();
                    player.sendMessage(Text.literal("§6§l⚡ SURVIVOR'S TOKEN EARNED! §r§7Right-click to heal when in dire need."), false);

                    // Give physical item
                    net.minecraft.item.ItemStack tokenStack = net.joellithgow.distance.merchants.MerchantItems.createSurvivorsToken();

                    // Try to add to inventory, drop at feet if full
                    if (!player.getInventory().insertStack(tokenStack)) {
                        // Inventory full, drop at player's feet
                        net.minecraft.entity.ItemEntity itemEntity = new net.minecraft.entity.ItemEntity(
                            world,
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            tokenStack
                        );
                        itemEntity.setPickupDelay(0); // Can be picked up immediately
                        world.spawnEntity(itemEntity);
                        player.sendMessage(Text.literal("§eInventory full! Survivor's Token dropped at your feet."), true);
                    }
                }

                GoingTheDistance.LOGGER.info("Player {} earned 'Lived to Fight Another Day' achievement!",
                    player.getName().getString());
            }

            // Show visual feedback every second
            if (world.getTime() % 20 == 0) {
                player.sendMessage(Text.literal("§e⚡ LAST STAND - RETREAT TO SURVIVE!"), true);
            }

        } else {
            // Deactivate Last Stand if it was active
            if (data.isLastStandActive()) {
                data.deactivateLastStand();
                GoingTheDistance.LOGGER.debug("Player {} deactivated Last Stand", player.getName().getString());
            }
        }
    }

    /**
     * Checks if player is moving toward spawn based on velocity and direction.
     */
    private boolean isMovingTowardSpawn(ServerPlayerEntity player, BlockPos worldSpawn) {
        Vec3d playerPos = player.getPos();
        Vec3d spawnPos = new Vec3d(worldSpawn.getX(), playerPos.y, worldSpawn.getZ());

        // Direction vector pointing from player to spawn
        Vec3d directionToSpawn = spawnPos.subtract(playerPos).normalize();

        // Player's velocity (movement direction)
        Vec3d velocity = player.getVelocity();

        // If player is not moving, not retreating
        double velocityMagnitude = velocity.horizontalLength();
        if (velocityMagnitude < 0.01) {
            return false;
        }

        // Calculate dot product (positive = moving toward, negative = moving away)
        double dotProduct = velocity.dotProduct(directionToSpawn);

        // Allow some lateral movement (threshold of 0.3)
        return dotProduct > RETREAT_DOT_PRODUCT_THRESHOLD;
    }

    /**
     * Applies Last Stand buffs and visual effects to the player.
     */
    private void applyLastStandBuffs(ServerPlayerEntity player, ServerWorld world) {
        // Apply status effects (short duration so they refresh constantly)
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 1, false, false)); // Speed II
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 40, 1, false, false)); // Resistance II
        player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 40, 0, false, false)); // Regeneration I

        // Spawn particle trail behind player
        if (world.getTime() % 5 == 0) {
            Vec3d playerPos = player.getPos();
            Vec3d velocity = player.getVelocity();

            // Particles behind the player
            for (int i = 0; i < 3; i++) {
                double offsetX = -velocity.x * i * 0.3 + (world.random.nextDouble() - 0.5) * 0.3;
                double offsetY = world.random.nextDouble() * 0.5;
                double offsetZ = -velocity.z * i * 0.3 + (world.random.nextDouble() - 0.5) * 0.3;

                world.spawnParticles(
                    ParticleTypes.END_ROD,
                    playerPos.x + offsetX,
                    playerPos.y + offsetY,
                    playerPos.z + offsetZ,
                    1, 0, 0, 0, 0.02
                );
            }

            // Speed lines (dust particles moving fast)
            for (int i = 0; i < 2; i++) {
                double sideOffset = (world.random.nextDouble() - 0.5) * 1.5;
                world.spawnParticles(
                    ParticleTypes.GUST,
                    playerPos.x + sideOffset,
                    playerPos.y + 1,
                    playerPos.z + sideOffset,
                    1, 0, 0, 0, 0.1
                );
            }
        }

        // Heartbeat sound effect (increasing tempo based on health)
        if (world.getTime() % 20 == 0) {
            float healthPercent = player.getHealth() / player.getMaxHealth();
            float pitch = 0.8f + (1.0f - healthPercent) * 0.8f; // Higher pitch as health drops
            player.playSoundToPlayer(SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.PLAYERS, 0.3f, pitch);
        }
    }

    /**
     * Save all player data to disk.
     */
    public void saveAllPlayerData() {
        for (RetreatData data : playerData.values()) {
            data.save(dataDirectory);
        }
    }

    /**
     * Save specific player data.
     */
    public void savePlayerData(UUID playerUuid) {
        RetreatData data = playerData.get(playerUuid);
        if (data != null) {
            data.save(dataDirectory);
        }
    }

    /**
     * Clean up player data when they disconnect.
     */
    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerData.remove(playerUuid);
    }
}
