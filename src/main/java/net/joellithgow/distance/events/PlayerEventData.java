package net.joellithgow.distance.events;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks event state for a single player.
 * Stores triggered events, cooldowns, and custom event data.
 */
public class PlayerEventData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;
    private double maxDistanceReached;
    private final Set<String> triggeredOneTimeEvents;
    private final Map<String, Long> eventCooldowns; // eventId -> last trigger tick
    private final Map<String, Object> customData; // For event-specific data storage

    public PlayerEventData(UUID playerUuid) {
        this.playerUuid = playerUuid;
        this.maxDistanceReached = 0.0;
        this.triggeredOneTimeEvents = new HashSet<>();
        this.eventCooldowns = new HashMap<>();
        this.customData = new HashMap<>();
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public double getMaxDistanceReached() {
        return maxDistanceReached;
    }

    public void updateMaxDistance(double distance) {
        if (distance > maxDistanceReached) {
            maxDistanceReached = distance;
        }
    }

    public boolean hasTriggered(String eventId) {
        return triggeredOneTimeEvents.contains(eventId);
    }

    public void markTriggered(String eventId) {
        triggeredOneTimeEvents.add(eventId);
    }

    public boolean isOnCooldown(String eventId, long currentTick, long cooldownTicks) {
        if (!eventCooldowns.containsKey(eventId)) {
            return false;
        }
        long lastTrigger = eventCooldowns.get(eventId);
        return (currentTick - lastTrigger) < cooldownTicks;
    }

    public void updateCooldown(String eventId, long currentTick) {
        eventCooldowns.put(eventId, currentTick);
    }

    public void setCustomData(String key, Object value) {
        customData.put(key, value);
    }

    public Object getCustomData(String key) {
        return customData.get(key);
    }

    public boolean hasCustomData(String key) {
        return customData.containsKey(key);
    }

    /**
     * Save player data to file.
     */
    public void save(Path dataDir) {
        try {
            Files.createDirectories(dataDir);
            Path filePath = dataDir.resolve(playerUuid.toString() + ".json");

            try (FileWriter writer = new FileWriter(filePath.toFile())) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            System.err.println("Failed to save player event data for " + playerUuid + ": " + e.getMessage());
        }
    }

    /**
     * Load player data from file, or create new if doesn't exist.
     */
    public static PlayerEventData load(UUID playerUuid, Path dataDir) {
        Path filePath = dataDir.resolve(playerUuid.toString() + ".json");

        if (!Files.exists(filePath)) {
            return new PlayerEventData(playerUuid);
        }

        try (FileReader reader = new FileReader(filePath.toFile())) {
            PlayerEventData data = GSON.fromJson(reader, PlayerEventData.class);
            return data != null ? data : new PlayerEventData(playerUuid);
        } catch (IOException e) {
            System.err.println("Failed to load player event data for " + playerUuid + ": " + e.getMessage());
            return new PlayerEventData(playerUuid);
        }
    }
}
