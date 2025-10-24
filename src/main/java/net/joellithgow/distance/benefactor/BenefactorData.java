package net.joellithgow.distance.benefactor;

import com.google.gson.annotations.SerializedName;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player data for The Benefactor loadout menu system.
 *
 * Tracks benefactor spawn state, cooldowns, progression, and loadout statistics.
 * The benefactor now appears on every spawn/respawn as a loadout selection menu.
 */
public class BenefactorData {
    @SerializedName("lastLoadoutTime")
    private long lastLoadoutTime; // World time when last loadout was selected

    @SerializedName("lastSpawnTime")
    private long lastBenefactorSpawnTime; // World time when benefactor was last spawned (for cooldown)

    @SerializedName("chosenLoadout")
    private String chosenLoadout; // Last chosen loadout name (for tracking)

    @SerializedName("benefactorUuid")
    private UUID benefactorUuid; // UUID of the spawned benefactor NPC

    @SerializedName("benefactorSpawnPosition")
    private BlockPos benefactorSpawnPosition;

    @SerializedName("spawnTime")
    private long spawnTime; // World time when benefactor was spawned

    // Progression tracking
    @SerializedName("maxDistanceReached")
    private double maxDistanceReached = 0.0; // Maximum distance player has ever reached

    @SerializedName("lastRunMaxDistance")
    private double lastRunMaxDistance = 0.0; // Max distance in previous life (before last death)

    @SerializedName("loadoutUsageCount")
    private Map<String, Integer> loadoutUsageCount = new HashMap<>(); // Track how many times each loadout was chosen

    @SerializedName("totalDeaths")
    private int totalDeaths = 0; // Total number of deaths

    @SerializedName("rerollsRemaining")
    private int rerollsRemaining = 2; // Number of rerolls available this spawn

    // Blessing tracking
    @SerializedName("activeBlessings")
    private Map<String, Integer> activeBlessings = new HashMap<>(); // Blessing name -> tier/level

    public BenefactorData() {
        this.lastLoadoutTime = 0;
        this.lastBenefactorSpawnTime = 0;
        this.chosenLoadout = null;
        this.benefactorUuid = null;
        this.benefactorSpawnPosition = null;
        this.spawnTime = 0;
        this.maxDistanceReached = 0.0;
        this.lastRunMaxDistance = 0.0;
        this.loadoutUsageCount = new HashMap<>();
        this.totalDeaths = 0;
        this.rerollsRemaining = 2;
        this.activeBlessings = new HashMap<>();
    }

    // Getter/Setter methods

    public long getLastLoadoutTime() {
        return lastLoadoutTime;
    }

    public void setLastLoadoutTime(long time) {
        this.lastLoadoutTime = time;
    }

    public long getLastBenefactorSpawnTime() {
        return lastBenefactorSpawnTime;
    }

    public void setLastBenefactorSpawnTime(long time) {
        this.lastBenefactorSpawnTime = time;
    }

    public String getChosenLoadout() {
        return chosenLoadout;
    }

    public void setChosenLoadout(StarterLoadout loadout) {
        this.chosenLoadout = loadout.name();
    }

    public UUID getBenefactorUuid() {
        return benefactorUuid;
    }

    public void setBenefactorUuid(UUID uuid) {
        this.benefactorUuid = uuid;
    }

    public BlockPos getBenefactorSpawnPosition() {
        return benefactorSpawnPosition;
    }

    public void setBenefactorSpawnPosition(BlockPos pos) {
        this.benefactorSpawnPosition = pos;
    }

    public long getSpawnTime() {
        return spawnTime;
    }

    public void setSpawnTime(long time) {
        this.spawnTime = time;
    }

    public boolean hasBenefactorSpawned() {
        return benefactorUuid != null;
    }

    public void clearBenefactor() {
        this.benefactorUuid = null;
        this.benefactorSpawnPosition = null;
    }

    // Progression tracking methods

    public double getMaxDistanceReached() {
        return maxDistanceReached;
    }

    public void setMaxDistanceReached(double distance) {
        this.maxDistanceReached = Math.max(this.maxDistanceReached, distance);
    }

    public double getLastRunMaxDistance() {
        return lastRunMaxDistance;
    }

    public void setLastRunMaxDistance(double distance) {
        this.lastRunMaxDistance = distance;
    }

    public int getLoadoutUsageCount(StarterLoadout loadout) {
        return loadoutUsageCount.getOrDefault(loadout.name(), 0);
    }

    public void incrementLoadoutUsage(StarterLoadout loadout) {
        int currentCount = loadoutUsageCount.getOrDefault(loadout.name(), 0);
        loadoutUsageCount.put(loadout.name(), currentCount + 1);
    }

    public Map<String, Integer> getAllLoadoutUsage() {
        return new HashMap<>(loadoutUsageCount);
    }

    public int getTotalDeaths() {
        return totalDeaths;
    }

    public void incrementDeaths() {
        this.totalDeaths++;
    }

    public int getRerollsRemaining() {
        return rerollsRemaining;
    }

    public void decrementRerolls() {
        if (rerollsRemaining > 0) {
            rerollsRemaining--;
        }
    }

    public void resetRerolls() {
        this.rerollsRemaining = 2;
    }

    // Blessing methods

    public Map<String, Integer> getActiveBlessings() {
        return new HashMap<>(activeBlessings);
    }

    public void addBlessing(String blessingName, int tier) {
        activeBlessings.put(blessingName, tier);
    }

    public boolean hasBlessing(String blessingName) {
        return activeBlessings.containsKey(blessingName);
    }

    public int getBlessingTier(String blessingName) {
        return activeBlessings.getOrDefault(blessingName, 0);
    }
}
