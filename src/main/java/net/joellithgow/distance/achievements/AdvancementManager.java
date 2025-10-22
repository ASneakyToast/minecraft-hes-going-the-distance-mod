package net.joellithgow.distance.achievements;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementProgress;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages player achievements and advancement granting.
 */
public class AdvancementManager {
    private final Map<UUID, PlayerAchievementData> playerData;
    private final Path dataDirectory;

    public AdvancementManager(Path dataDirectory) {
        this.playerData = new HashMap<>();
        this.dataDirectory = dataDirectory;
    }

    /**
     * Get or load player achievement data.
     */
    public PlayerAchievementData getPlayerData(UUID playerUuid) {
        if (!playerData.containsKey(playerUuid)) {
            PlayerAchievementData data = PlayerAchievementData.load(playerUuid, dataDirectory);
            playerData.put(playerUuid, data);
        }
        return playerData.get(playerUuid);
    }

    /**
     * Grant an advancement to a player.
     */
    public void grantAdvancement(ServerPlayerEntity player, String advancementPath) {
        // Null safety checks
        if (player == null || player.getServer() == null) {
            GoingTheDistance.LOGGER.warn("Cannot grant advancement {} - player or server is null", advancementPath);
            return;
        }

        try {
            Identifier advancementId = Identifier.of(GoingTheDistance.MOD_ID, advancementPath);
            AdvancementEntry advancement = player.getServer()
                    .getAdvancementLoader()
                    .get(advancementId);

            if (advancement != null) {
                AdvancementProgress progress = player.getAdvancementTracker().getProgress(advancement);
                if (!progress.isDone()) {
                    // Grant all criteria to complete the advancement
                    for (String criterion : progress.getUnobtainedCriteria()) {
                        player.getAdvancementTracker().grantCriterion(advancement, criterion);
                    }
                    GoingTheDistance.LOGGER.debug("Granted advancement {} to player {}", advancementPath, player.getName().getString());
                }
            } else {
                GoingTheDistance.LOGGER.warn("Advancement {} not found!", advancementPath);
            }
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Error granting advancement {} to player {}", advancementPath, player.getName().getString(), e);
        }
    }

    /**
     * Check and grant distance milestone advancements.
     */
    public void checkDistanceMilestones(ServerPlayerEntity player, double distanceFromSpawn) {
        if (distanceFromSpawn >= 1000) {
            grantAdvancement(player, "distance_1000");
        }
        if (distanceFromSpawn >= 2000) {
            grantAdvancement(player, "distance_2000");
        }
        if (distanceFromSpawn >= 3000) {
            grantAdvancement(player, "distance_3000");
        }
        if (distanceFromSpawn >= 5000) {
            grantAdvancement(player, "distance_5000");
        }
        if (distanceFromSpawn >= 8000) {
            grantAdvancement(player, "distance_8000");
            getPlayerData(player.getUuid()).markReached8000();
        }
    }

    /**
     * Check and grant combat advancements.
     */
    public void checkCombatAchievements(ServerPlayerEntity player, double distanceFromSpawn) {
        PlayerAchievementData data = getPlayerData(player.getUuid());

        // Track scaled mob kill
        if (distanceFromSpawn >= 1000) {
            data.incrementScaledMobKills();

            // First kill
            if (data.getScaledMobKills() == 1) {
                grantAdvancement(player, "first_scaled_kill");
            }

            // 100 kills
            if (data.getScaledMobKills() >= 100) {
                grantAdvancement(player, "hundred_kills");
            }
        }
    }

    /**
     * Check and grant titan slayer advancement.
     */
    public void onTitanKilled(ServerPlayerEntity player) {
        PlayerAchievementData data = getPlayerData(player.getUuid());
        data.incrementTitanKills();
        grantAdvancement(player, "titan_slayer");
        GoingTheDistance.LOGGER.info("Player {} defeated a Titan boss!", player.getName().getString());
    }

    /**
     * Check and grant survival achievements.
     */
    public void checkSurvivalAchievements(ServerPlayerEntity player, double distanceFromSpawn) {
        PlayerAchievementData data = getPlayerData(player.getUuid());

        // Track time at 3000+ for wave survival
        if (distanceFromSpawn >= 3000 && !data.hasSurvivedMilestoneWave()) {
            data.incrementTicksAt3000Plus();

            // Survive 2 minutes = 2400 ticks after reaching 3000 (where skeleton horde spawns)
            if (data.getTicksAt3000Plus() >= 2400) {
                data.markMilestoneWaveSurvived();
                grantAdvancement(player, "wave_survivor");
            }
        }

        // Track time at extreme distances
        if (distanceFromSpawn >= 5000) {
            data.incrementTicksAt5000Plus();

            // 10 minutes = 12000 ticks
            if (data.getTicksAt5000Plus() >= 12000) {
                grantAdvancement(player, "survive_5000");
            }
        }

        if (distanceFromSpawn >= 8000) {
            data.incrementTicksAt8000Plus();

            // 1 hour = 72000 ticks
            if (data.getTicksAt8000Plus() >= 72000) {
                grantAdvancement(player, "survive_8000");
            }
        }

        // Check for return to spawn after reaching 8000
        if (data.hasReached8000() && distanceFromSpawn < 500 && !data.hasReturned8000()) {
            data.markReturned8000();
            grantAdvancement(player, "safe_return");
        }
    }

    /**
     * Check and grant exploration achievements.
     */
    public void checkExplorationAchievements(ServerPlayerEntity player, double distanceFromSpawn, double x, double z) {
        PlayerAchievementData data = getPlayerData(player.getUuid());

        // Update position and track distance
        data.updatePosition(x, z, distanceFromSpawn);

        // Total distance traveled
        if (data.getTotalDistanceTraveled() >= 10000) {
            grantAdvancement(player, "total_distance");
        }

        // All four directions
        if (data.hasReached3000InAllDirections()) {
            grantAdvancement(player, "all_directions");
        }
    }

    /**
     * Called when player sets their spawn point (bed/respawn anchor).
     */
    public void onSpawnPointSet(ServerPlayerEntity player, double distanceFromSpawn) {
        if (distanceFromSpawn >= 5000) {
            PlayerAchievementData data = getPlayerData(player.getUuid());
            if (!data.hasSetSpawnAt5000Plus()) {
                data.markSpawnSetAt5000Plus();
                grantAdvancement(player, "distant_home");
            }
        }
    }

    /**
     * Called when player survives a milestone mob wave.
     */
    public void onMilestoneWaveSurvived(ServerPlayerEntity player) {
        PlayerAchievementData data = getPlayerData(player.getUuid());
        if (!data.hasSurvivedMilestoneWave()) {
            data.markMilestoneWaveSurvived();
            grantAdvancement(player, "wave_survivor");
        }
    }

    /**
     * Save all player data to disk.
     */
    public void saveAllPlayerData() {
        for (PlayerAchievementData data : playerData.values()) {
            data.save(dataDirectory);
        }
    }

    /**
     * Save specific player data.
     */
    public void savePlayerData(UUID playerUuid) {
        PlayerAchievementData data = playerData.get(playerUuid);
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
