package net.joellithgow.distance.retreat;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Tracks retreat-related data for a player.
 * Handles Last Stand buff state and successful retreat tracking.
 */
public class RetreatData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;

    // Last Stand state
    private boolean lastStandActive = false;
    private long lastStandActivatedTick = 0;
    private int consecutiveRetreatTicks = 0;

    // Death location tracking
    private BlockPos lastDeathLocation = null;
    private double lastDeathDistance = 0.0;
    private long lastDeathTime = 0;
    private int deathZone = 0; // 1-4 for penalty zones

    // Retreat achievement tracking
    private int successfulRetreats = 0;
    private double longestRetreatDistance = 0.0;
    private boolean hasLivedToFightAnotherDay = false;

    // Survivor's Token tracking
    private boolean hasSurvivorsToken = false;

    public RetreatData(UUID playerUuid) {
        this.playerUuid = playerUuid;
    }

    /**
     * Load player retreat data from disk.
     */
    public static RetreatData load(UUID playerUuid, Path dataDirectory) {
        if (playerUuid == null || dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot load retreat data - UUID or directory is null");
            return new RetreatData(playerUuid != null ? playerUuid : new UUID(0, 0));
        }

        Path filePath = dataDirectory.resolve(playerUuid.toString() + "_retreat.json");

        try {
            if (Files.exists(filePath)) {
                String json = Files.readString(filePath);
                if (json == null || json.trim().isEmpty()) {
                    GoingTheDistance.LOGGER.warn("Empty retreat data file for player {}, creating new data", playerUuid);
                    return new RetreatData(playerUuid);
                }

                RetreatData data = GSON.fromJson(json, RetreatData.class);
                if (data == null) {
                    GoingTheDistance.LOGGER.warn("Failed to parse retreat data for player {}, creating new data", playerUuid);
                    return new RetreatData(playerUuid);
                }

                GoingTheDistance.LOGGER.debug("Loaded retreat data for player {}", playerUuid);
                return data;
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error loading retreat data for player {}, creating new data", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error loading retreat data for player {}, creating new data", playerUuid, e);
        }

        return new RetreatData(playerUuid);
    }

    /**
     * Save player retreat data to disk.
     */
    public void save(Path dataDirectory) {
        if (playerUuid == null) {
            GoingTheDistance.LOGGER.warn("Cannot save retreat data - player UUID is null");
            return;
        }

        if (dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot save retreat data for player {} - directory is null", playerUuid);
            return;
        }

        try {
            Files.createDirectories(dataDirectory);
            Path filePath = dataDirectory.resolve(playerUuid.toString() + "_retreat.json");
            String json = GSON.toJson(this);

            if (json == null || json.trim().isEmpty()) {
                GoingTheDistance.LOGGER.error("Generated empty JSON for player {} retreat data, skipping save", playerUuid);
                return;
            }

            Files.writeString(filePath, json);
            GoingTheDistance.LOGGER.debug("Saved retreat data for player {}", playerUuid);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error saving retreat data for player {}", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error saving retreat data for player {}", playerUuid, e);
        }
    }

    // Last Stand methods
    public boolean isLastStandActive() {
        return lastStandActive;
    }

    public void activateLastStand(long worldTime) {
        if (!lastStandActive) {
            lastStandActive = true;
            lastStandActivatedTick = worldTime;
            consecutiveRetreatTicks = 0;
        }
    }

    public void deactivateLastStand() {
        lastStandActive = false;
        consecutiveRetreatTicks = 0;
    }

    public void incrementConsecutiveRetreatTicks() {
        consecutiveRetreatTicks++;
    }

    public int getConsecutiveRetreatTicks() {
        return consecutiveRetreatTicks;
    }

    // Death tracking methods
    public void recordDeath(BlockPos deathLocation, double distanceFromSpawn, long worldTime) {
        this.lastDeathLocation = deathLocation;
        this.lastDeathDistance = distanceFromSpawn;
        this.lastDeathTime = worldTime;

        // Determine death zone
        if (distanceFromSpawn < 2000) {
            this.deathZone = 1;
        } else if (distanceFromSpawn < 5000) {
            this.deathZone = 2;
        } else if (distanceFromSpawn < 8000) {
            this.deathZone = 3;
        } else {
            this.deathZone = 4;
        }
    }

    public BlockPos getLastDeathLocation() {
        return lastDeathLocation;
    }

    public double getLastDeathDistance() {
        return lastDeathDistance;
    }

    public int getDeathZone() {
        return deathZone;
    }

    public long getLastDeathTime() {
        return lastDeathTime;
    }

    // Retreat achievement tracking
    public void recordSuccessfulRetreat(double retreatDistance) {
        successfulRetreats++;
        if (retreatDistance > longestRetreatDistance) {
            longestRetreatDistance = retreatDistance;
        }
    }

    public int getSuccessfulRetreats() {
        return successfulRetreats;
    }

    public double getLongestRetreatDistance() {
        return longestRetreatDistance;
    }

    public void markLivedToFightAnotherDay() {
        hasLivedToFightAnotherDay = true;
    }

    public boolean hasLivedToFightAnotherDay() {
        return hasLivedToFightAnotherDay;
    }

    // Survivor's Token methods
    public void grantSurvivorsToken() {
        hasSurvivorsToken = true;
    }

    public boolean hasSurvivorsToken() {
        return hasSurvivorsToken;
    }

    public void consumeSurvivorsToken() {
        hasSurvivorsToken = false;
    }
}
