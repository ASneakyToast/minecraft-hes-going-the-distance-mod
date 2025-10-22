package net.joellithgow.distance.gauntlets;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.joellithgow.distance.GoingTheDistance;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Stores per-player gauntlet progress and state.
 * Tracks which gauntlets have been discovered, completed, and current encounter state.
 */
public class GauntletData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Gauntlet state tracking (gauntlet type name -> state)
    private Map<String, GauntletState> gauntletStates;

    // Active encounter tracking
    private String activeGauntlet; // Currently active gauntlet type name (null if none)
    private int currentWave; // Current wave number (for wave-based encounters)
    private int currentPhase; // Current phase (for boss rush/ambush)
    private Set<UUID> activeEncounterMobs; // UUIDs of mobs spawned for current encounter
    private long lastAttemptTime; // Timestamp of last attempt (for cooldown)
    private long encounterStartTime; // When current encounter started

    // Structure generation tracking
    private Set<String> generatedGauntlets; // Which gauntlets have had structures generated

    public GauntletData() {
        this.gauntletStates = new HashMap<>();
        this.generatedGauntlets = new HashSet<>();
        this.activeEncounterMobs = new HashSet<>();
        this.activeGauntlet = null;
        this.currentWave = 0;
        this.currentPhase = 0;
        this.lastAttemptTime = 0;
        this.encounterStartTime = 0;

        // Initialize all gauntlets as undiscovered
        for (GauntletType type : GauntletType.values()) {
            gauntletStates.put(type.name(), GauntletState.UNDISCOVERED);
        }
    }

    // State management

    public GauntletState getState(GauntletType type) {
        return gauntletStates.getOrDefault(type.name(), GauntletState.UNDISCOVERED);
    }

    public void setState(GauntletType type, GauntletState state) {
        gauntletStates.put(type.name(), state);
    }

    public boolean isDiscovered(GauntletType type) {
        GauntletState state = getState(type);
        return state != GauntletState.UNDISCOVERED;
    }

    public boolean isCompleted(GauntletType type) {
        return getState(type) == GauntletState.COMPLETED;
    }

    public boolean isActive(GauntletType type) {
        return getState(type) == GauntletState.ACTIVE;
    }

    // Active encounter management

    public String getActiveGauntlet() {
        return activeGauntlet;
    }

    public void setActiveGauntlet(GauntletType type) {
        this.activeGauntlet = type != null ? type.name() : null;
    }

    public boolean hasActiveEncounter() {
        return activeGauntlet != null;
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public void setCurrentWave(int wave) {
        this.currentWave = wave;
    }

    public void incrementWave() {
        this.currentWave++;
    }

    public int getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(int phase) {
        this.currentPhase = phase;
    }

    public void incrementPhase() {
        this.currentPhase++;
    }

    // Mob tracking

    public Set<UUID> getActiveEncounterMobs() {
        return activeEncounterMobs;
    }

    public void addEncounterMob(UUID mobUuid) {
        activeEncounterMobs.add(mobUuid);
    }

    public void removeEncounterMob(UUID mobUuid) {
        activeEncounterMobs.remove(mobUuid);
    }

    public void clearEncounterMobs() {
        activeEncounterMobs.clear();
    }

    public boolean areAllMobsDefeated() {
        return activeEncounterMobs.isEmpty();
    }

    // Timing

    public long getLastAttemptTime() {
        return lastAttemptTime;
    }

    public void setLastAttemptTime(long time) {
        this.lastAttemptTime = time;
    }

    public long getEncounterStartTime() {
        return encounterStartTime;
    }

    public void setEncounterStartTime(long time) {
        this.encounterStartTime = time;
    }

    public boolean isOnCooldown(long currentTime, long cooldownTicks) {
        return (currentTime - lastAttemptTime) < cooldownTicks;
    }

    // Structure generation

    public boolean isGenerated(GauntletType type) {
        return generatedGauntlets.contains(type.name());
    }

    public void markGenerated(GauntletType type) {
        generatedGauntlets.add(type.name());
    }

    // Reset methods

    public void resetEncounter() {
        this.activeGauntlet = null;
        this.currentWave = 0;
        this.currentPhase = 0;
        this.encounterStartTime = 0;
        this.activeEncounterMobs.clear();
    }

    // Persistence

    public static GauntletData load(UUID playerUuid, Path dataDirectory) {
        try {
            Path playerFile = dataDirectory.resolve(playerUuid + ".json");
            if (Files.exists(playerFile)) {
                String json = Files.readString(playerFile);
                GauntletData data = GSON.fromJson(json, GauntletData.class);

                // Ensure all fields are initialized (in case of version changes)
                if (data.gauntletStates == null) data.gauntletStates = new HashMap<>();
                if (data.generatedGauntlets == null) data.generatedGauntlets = new HashSet<>();
                if (data.activeEncounterMobs == null) data.activeEncounterMobs = new HashSet<>();

                return data;
            }
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to load gauntlet data for player {}", playerUuid, e);
        }
        return new GauntletData();
    }

    public void save(UUID playerUuid, Path dataDirectory) {
        try {
            Files.createDirectories(dataDirectory);
            Path playerFile = dataDirectory.resolve(playerUuid + ".json");
            String json = GSON.toJson(this);
            Files.writeString(playerFile, json);
        } catch (IOException e) {
            GoingTheDistance.LOGGER.error("Failed to save gauntlet data for player {}", playerUuid, e);
        }
    }
}
