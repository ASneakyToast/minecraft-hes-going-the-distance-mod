package net.joellithgow.distance.structures;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Tracks which Safe Havens a player has discovered.
 * Persisted to disk per-player to prevent duplicate discovery messages.
 */
public class SafeHavenPlayerData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;
    private Set<BlockPos> discoveredHavens = new HashSet<>();

    // Optional: Track when each haven was discovered for future features
    private Map<String, Long> discoveryTimestamps = new HashMap<>();

    public SafeHavenPlayerData(UUID playerUuid) {
        this.playerUuid = playerUuid;
    }

    /**
     * Load player Safe Haven discovery data from disk.
     */
    public static SafeHavenPlayerData load(UUID playerUuid, Path dataDirectory) {
        if (playerUuid == null || dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot load Safe Haven data - UUID or directory is null");
            return new SafeHavenPlayerData(playerUuid != null ? playerUuid : new UUID(0, 0));
        }

        Path filePath = dataDirectory.resolve(playerUuid.toString() + "_safe_havens.json");

        try {
            if (Files.exists(filePath)) {
                String json = Files.readString(filePath);
                if (json == null || json.trim().isEmpty()) {
                    GoingTheDistance.LOGGER.warn("Empty Safe Haven data file for player {}, creating new data", playerUuid);
                    return new SafeHavenPlayerData(playerUuid);
                }

                SafeHavenPlayerData data = GSON.fromJson(json, SafeHavenPlayerData.class);
                if (data == null) {
                    GoingTheDistance.LOGGER.warn("Failed to parse Safe Haven data for player {}, creating new data", playerUuid);
                    return new SafeHavenPlayerData(playerUuid);
                }

                // Ensure collections are initialized (GSON might deserialize as null)
                if (data.discoveredHavens == null) {
                    data.discoveredHavens = new HashSet<>();
                }
                if (data.discoveryTimestamps == null) {
                    data.discoveryTimestamps = new HashMap<>();
                }

                GoingTheDistance.LOGGER.debug("Loaded Safe Haven data for player {} ({} discoveries)",
                    playerUuid, data.discoveredHavens.size());
                return data;
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error loading Safe Haven data for player {}, creating new data", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error loading Safe Haven data for player {}, creating new data", playerUuid, e);
        }

        return new SafeHavenPlayerData(playerUuid);
    }

    /**
     * Save player Safe Haven discovery data to disk.
     */
    public void save(Path dataDirectory) {
        if (playerUuid == null) {
            GoingTheDistance.LOGGER.warn("Cannot save Safe Haven data - player UUID is null");
            return;
        }

        if (dataDirectory == null) {
            GoingTheDistance.LOGGER.warn("Cannot save Safe Haven data for player {} - directory is null", playerUuid);
            return;
        }

        try {
            Files.createDirectories(dataDirectory);
            Path filePath = dataDirectory.resolve(playerUuid.toString() + "_safe_havens.json");
            String json = GSON.toJson(this);

            if (json == null || json.trim().isEmpty()) {
                GoingTheDistance.LOGGER.error("Generated empty JSON for player {} Safe Haven data, skipping save", playerUuid);
                return;
            }

            Files.writeString(filePath, json);
            GoingTheDistance.LOGGER.debug("Saved Safe Haven data for player {} ({} discoveries)",
                playerUuid, discoveredHavens.size());
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("I/O error saving Safe Haven data for player {}", playerUuid, e);
        } catch (Exception e) {
            GoingTheDistance.LOGGER.error("Unexpected error saving Safe Haven data for player {}", playerUuid, e);
        }
    }

    /**
     * Marks a haven as discovered.
     * @return true if this was a new discovery (first time), false if already discovered
     */
    public boolean discoverHaven(BlockPos havenPos) {
        boolean isNewDiscovery = discoveredHavens.add(havenPos);
        if (isNewDiscovery) {
            // Store discovery timestamp using string key (BlockPos as map key can be unreliable)
            String posKey = posToString(havenPos);
            discoveryTimestamps.put(posKey, System.currentTimeMillis());
        }
        return isNewDiscovery;
    }

    /**
     * Checks if a haven has been discovered.
     */
    public boolean hasDiscovered(BlockPos havenPos) {
        return discoveredHavens.contains(havenPos);
    }

    /**
     * Gets the number of discovered havens.
     */
    public int getDiscoveredCount() {
        return discoveredHavens.size();
    }

    /**
     * Gets all discovered haven positions.
     */
    public Set<BlockPos> getDiscoveredHavens() {
        return new HashSet<>(discoveredHavens); // Return defensive copy
    }

    /**
     * Gets when a haven was discovered (if tracked).
     */
    public Optional<Long> getDiscoveryTime(BlockPos havenPos) {
        String posKey = posToString(havenPos);
        return Optional.ofNullable(discoveryTimestamps.get(posKey));
    }

    private String posToString(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }
}
