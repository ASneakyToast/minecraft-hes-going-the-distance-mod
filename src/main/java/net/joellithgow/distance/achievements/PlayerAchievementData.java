package net.joellithgow.distance.achievements;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Tracks achievement-related statistics for a player.
 * Persisted to disk per-player.
 */
public class PlayerAchievementData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;

    // Combat stats
    private int scaledMobKills = 0;
    private int titanKills = 0;
    private boolean survivedMilestoneWave = false;

    // Survival stats
    private long ticksAt5000Plus = 0; // 12000 ticks = 10 minutes
    private long ticksAt8000Plus = 0; // 72000 ticks = 1 hour
    private long ticksAt3000Plus = 0; // For wave survival tracking
    private boolean reached8000AndReturned = false;
    private boolean hasReached8000 = false;

    // Exploration stats
    private double totalDistanceTraveled = 0.0;
    private double maxNorthDistance = 0.0; // -Z direction
    private double maxSouthDistance = 0.0; // +Z direction
    private double maxEastDistance = 0.0;  // +X direction
    private double maxWestDistance = 0.0;  // -X direction
    private boolean hasSetSpawnAt5000Plus = false;

    // Last known position for distance tracking
    private double lastX = 0.0;
    private double lastZ = 0.0;
    private boolean hasLastPosition = false;

    public PlayerAchievementData(UUID playerUuid) {
        this.playerUuid = playerUuid;
    }

    /**
     * Load player achievement data from disk.
     */
    public static PlayerAchievementData load(UUID playerUuid, Path dataDirectory) {
        if (playerUuid == null || dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot load achievement data - UUID or directory is null");
            return new PlayerAchievementData(playerUuid != null ? playerUuid : new UUID(0, 0));
        }

        Path filePath = dataDirectory.resolve(playerUuid.toString() + "_achievements.json");

        try {
            if (Files.exists(filePath)) {
                String json = Files.readString(filePath);
                if (json == null || json.trim().isEmpty()) {
                    GoingTheDistance.LOGGER.warn("Empty achievement data file for player {}, creating new data", playerUuid);
                    return new PlayerAchievementData(playerUuid);
                }

                PlayerAchievementData data = GSON.fromJson(json, PlayerAchievementData.class);
                if (data == null) {
                    GoingTheDistance.LOGGER.warn("Failed to parse achievement data for player {}, creating new data", playerUuid);
                    return new PlayerAchievementData(playerUuid);
                }

                GoingTheDistance.LOGGER.debug("Loaded achievement data for player {}", playerUuid);
                return data;
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error loading achievement data for player {}, creating new data", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error loading achievement data for player {}, creating new data", playerUuid, e);
        }

        return new PlayerAchievementData(playerUuid);
    }

    /**
     * Save player achievement data to disk.
     */
    public void save(Path dataDirectory) {
        if (playerUuid == null) {
            GoingTheDistance.LOGGER.warn("Cannot save achievement data - player UUID is null");
            return;
        }

        if (dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot save achievement data for player {} - directory is null", playerUuid);
            return;
        }

        try {
            Files.createDirectories(dataDirectory);
            Path filePath = dataDirectory.resolve(playerUuid.toString() + "_achievements.json");
            String json = GSON.toJson(this);

            if (json == null || json.trim().isEmpty()) {
                GoingTheDistance.LOGGER.error("Generated empty JSON for player {} achievement data, skipping save", playerUuid);
                return;
            }

            Files.writeString(filePath, json);
            GoingTheDistance.LOGGER.debug("Saved achievement data for player {}", playerUuid);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error saving achievement data for player {}", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error saving achievement data for player {}", playerUuid, e);
        }
    }

    // Combat methods
    public void incrementScaledMobKills() {
        scaledMobKills++;
    }

    public int getScaledMobKills() {
        return scaledMobKills;
    }

    public void incrementTitanKills() {
        titanKills++;
    }

    public int getTitanKills() {
        return titanKills;
    }

    public void markMilestoneWaveSurvived() {
        survivedMilestoneWave = true;
    }

    public boolean hasSurvivedMilestoneWave() {
        return survivedMilestoneWave;
    }

    // Survival methods
    public void incrementTicksAt3000Plus() {
        ticksAt3000Plus++;
    }

    public long getTicksAt3000Plus() {
        return ticksAt3000Plus;
    }

    public void incrementTicksAt5000Plus() {
        ticksAt5000Plus++;
    }

    public long getTicksAt5000Plus() {
        return ticksAt5000Plus;
    }

    public void incrementTicksAt8000Plus() {
        ticksAt8000Plus++;
    }

    public long getTicksAt8000Plus() {
        return ticksAt8000Plus;
    }

    public void markReached8000() {
        hasReached8000 = true;
    }

    public boolean hasReached8000() {
        return hasReached8000;
    }

    public void markReturned8000() {
        reached8000AndReturned = true;
    }

    public boolean hasReturned8000() {
        return reached8000AndReturned;
    }

    // Exploration methods
    public void updatePosition(double x, double z, double distanceFromSpawn) {
        // Track total distance traveled
        if (hasLastPosition) {
            double deltaX = x - lastX;
            double deltaZ = z - lastZ;
            double distanceMoved = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
            totalDistanceTraveled += distanceMoved;
        }

        lastX = x;
        lastZ = z;
        hasLastPosition = true;

        // Track directional distances (relative to 0,0)
        if (x > 0) {
            maxEastDistance = Math.max(maxEastDistance, x);
        } else {
            maxWestDistance = Math.max(maxWestDistance, Math.abs(x));
        }

        if (z > 0) {
            maxSouthDistance = Math.max(maxSouthDistance, z);
        } else {
            maxNorthDistance = Math.max(maxNorthDistance, Math.abs(z));
        }
    }

    public double getTotalDistanceTraveled() {
        return totalDistanceTraveled;
    }

    public double getMaxNorthDistance() {
        return maxNorthDistance;
    }

    public double getMaxSouthDistance() {
        return maxSouthDistance;
    }

    public double getMaxEastDistance() {
        return maxEastDistance;
    }

    public double getMaxWestDistance() {
        return maxWestDistance;
    }

    public boolean hasReached3000InAllDirections() {
        return maxNorthDistance >= 3000 && maxSouthDistance >= 3000 &&
               maxEastDistance >= 3000 && maxWestDistance >= 3000;
    }

    public void markSpawnSetAt5000Plus() {
        hasSetSpawnAt5000Plus = true;
    }

    public boolean hasSetSpawnAt5000Plus() {
        return hasSetSpawnAt5000Plus;
    }
}
