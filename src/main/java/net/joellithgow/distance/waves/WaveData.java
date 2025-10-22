package net.joellithgow.distance.waves;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Tracks wave state for a single player.
 * Stores wave progression, timing, and active wave data.
 */
public class WaveData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final UUID playerUuid;
    private long lastWaveTime; // Server tick when last wave started
    private long lastWarningTime; // Server tick when last warning was shown
    private int currentWaveNumber;
    private boolean inBreathingRoom;
    private long breathingRoomStartTime;
    private int mobsRemaining;
    private final Set<UUID> waveEntityUuids; // Track entities spawned in current wave

    public WaveData(UUID playerUuid) {
        this.playerUuid = playerUuid;
        this.lastWaveTime = 0;
        this.lastWarningTime = 0;
        this.currentWaveNumber = 0;
        this.inBreathingRoom = false;
        this.breathingRoomStartTime = 0;
        this.mobsRemaining = 0;
        this.waveEntityUuids = new HashSet<>();
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public long getLastWaveTime() {
        return lastWaveTime;
    }

    public void setLastWaveTime(long lastWaveTime) {
        this.lastWaveTime = lastWaveTime;
    }

    public long getLastWarningTime() {
        return lastWarningTime;
    }

    public void setLastWarningTime(long lastWarningTime) {
        this.lastWarningTime = lastWarningTime;
    }

    public int getCurrentWaveNumber() {
        return currentWaveNumber;
    }

    public void incrementWaveNumber() {
        this.currentWaveNumber++;
    }

    public boolean isInBreathingRoom() {
        return inBreathingRoom;
    }

    public void setInBreathingRoom(boolean inBreathingRoom) {
        this.inBreathingRoom = inBreathingRoom;
    }

    public long getBreathingRoomStartTime() {
        return breathingRoomStartTime;
    }

    public void setBreathingRoomStartTime(long breathingRoomStartTime) {
        this.breathingRoomStartTime = breathingRoomStartTime;
    }

    public int getMobsRemaining() {
        return mobsRemaining;
    }

    public void setMobsRemaining(int mobsRemaining) {
        this.mobsRemaining = mobsRemaining;
    }

    public void decrementMobsRemaining() {
        if (mobsRemaining > 0) {
            mobsRemaining--;
        }
    }

    public Set<UUID> getWaveEntityUuids() {
        return waveEntityUuids;
    }

    public void addWaveEntity(UUID entityUuid) {
        waveEntityUuids.add(entityUuid);
    }

    public void clearWaveEntities() {
        waveEntityUuids.clear();
    }

    public boolean isWaveEntity(UUID entityUuid) {
        return waveEntityUuids.contains(entityUuid);
    }

    /**
     * Reset wave data when player moves back close to spawn.
     */
    public void reset() {
        this.lastWaveTime = 0;
        this.lastWarningTime = 0;
        this.currentWaveNumber = 0;
        this.inBreathingRoom = false;
        this.breathingRoomStartTime = 0;
        this.mobsRemaining = 0;
        this.waveEntityUuids.clear();
    }

    /**
     * Save wave data to file.
     */
    public void save(Path dataDir) {
        try {
            Files.createDirectories(dataDir);
            Path filePath = dataDir.resolve(playerUuid.toString() + "_waves.json");

            try (FileWriter writer = new FileWriter(filePath.toFile())) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            System.err.println("Failed to save wave data for " + playerUuid + ": " + e.getMessage());
        }
    }

    /**
     * Load wave data from file, or create new if doesn't exist.
     */
    public static WaveData load(UUID playerUuid, Path dataDir) {
        Path filePath = dataDir.resolve(playerUuid.toString() + "_waves.json");

        if (!Files.exists(filePath)) {
            return new WaveData(playerUuid);
        }

        try (FileReader reader = new FileReader(filePath.toFile())) {
            WaveData data = GSON.fromJson(reader, WaveData.class);
            return data != null ? data : new WaveData(playerUuid);
        } catch (IOException e) {
            System.err.println("Failed to load wave data for " + playerUuid + ": " + e.getMessage());
            return new WaveData(playerUuid);
        }
    }
}
