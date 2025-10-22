package net.joellithgow.distance.outposts;

import com.google.gson.annotations.SerializedName;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * Tracks state for an individual outpost owned by a player.
 *
 * Stores location, health, age, siege state, and supply chest refill timers.
 */
public class OutpostData {
    @SerializedName("position")
    private BlockPos position;

    @SerializedName("owner_uuid")
    private UUID ownerUuid;

    @SerializedName("health")
    private float health;

    @SerializedName("max_health")
    private float maxHealth;

    @SerializedName("creation_time")
    private long creationTime;

    @SerializedName("last_siege_time")
    private long lastSiegeTime;

    @SerializedName("siege_state")
    private SiegeState siegeState;

    @SerializedName("siege_warning_sent")
    private boolean siegeWarningSent;

    @SerializedName("siege_wave_number")
    private int siegeWaveNumber;

    @SerializedName("siege_mobs_spawned")
    private Set<UUID> siegeMobsSpawned;

    @SerializedName("last_supply_refill")
    private long lastSupplyRefill;

    @SerializedName("connected_outposts")
    private Set<BlockPos> connectedOutposts;

    @SerializedName("is_active")
    private boolean isActive;

    public OutpostData(BlockPos position, UUID ownerUuid, float maxHealth) {
        this.position = position;
        this.ownerUuid = ownerUuid;
        this.health = maxHealth;
        this.maxHealth = maxHealth;
        this.creationTime = System.currentTimeMillis();
        this.lastSiegeTime = System.currentTimeMillis();
        this.siegeState = SiegeState.IDLE;
        this.siegeWarningSent = false;
        this.siegeWaveNumber = 0;
        this.siegeMobsSpawned = new HashSet<>();
        this.lastSupplyRefill = System.currentTimeMillis();
        this.connectedOutposts = new HashSet<>();
        this.isActive = true;
    }

    // Getters

    public BlockPos getPosition() {
        return position;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public float getHealth() {
        return health;
    }

    public float getMaxHealth() {
        return maxHealth;
    }

    public long getCreationTime() {
        return creationTime;
    }

    public long getLastSiegeTime() {
        return lastSiegeTime;
    }

    public SiegeState getSiegeState() {
        return siegeState;
    }

    public boolean isSiegeWarningSent() {
        return siegeWarningSent;
    }

    public int getSiegeWaveNumber() {
        return siegeWaveNumber;
    }

    public Set<UUID> getSiegeMobsSpawned() {
        return siegeMobsSpawned;
    }

    public long getLastSupplyRefill() {
        return lastSupplyRefill;
    }

    public Set<BlockPos> getConnectedOutposts() {
        return connectedOutposts;
    }

    public boolean isActive() {
        return isActive;
    }

    // Setters

    public void setHealth(float health) {
        this.health = Math.max(0, Math.min(health, maxHealth));
    }

    public void setLastSiegeTime(long lastSiegeTime) {
        this.lastSiegeTime = lastSiegeTime;
    }

    public void setSiegeState(SiegeState siegeState) {
        this.siegeState = siegeState;
    }

    public void setSiegeWarningSent(boolean siegeWarningSent) {
        this.siegeWarningSent = siegeWarningSent;
    }

    public void setSiegeWaveNumber(int siegeWaveNumber) {
        this.siegeWaveNumber = siegeWaveNumber;
    }

    public void setLastSupplyRefill(long lastSupplyRefill) {
        this.lastSupplyRefill = lastSupplyRefill;
    }

    public void setActive(boolean active) {
        this.isActive = active;
    }

    public void addConnectedOutpost(BlockPos outpostPos) {
        this.connectedOutposts.add(outpostPos);
    }

    public void removeConnectedOutpost(BlockPos outpostPos) {
        this.connectedOutposts.remove(outpostPos);
    }

    public void addSiegeMob(UUID mobUuid) {
        this.siegeMobsSpawned.add(mobUuid);
    }

    public void removeSiegeMob(UUID mobUuid) {
        this.siegeMobsSpawned.remove(mobUuid);
    }

    /**
     * Repairs the outpost by a specified amount.
     * @param amount Amount to repair
     * @return Actual amount repaired (limited by max health)
     */
    public float repair(float amount) {
        float oldHealth = this.health;
        this.health = Math.min(this.health + amount, this.maxHealth);
        return this.health - oldHealth;
    }

    /**
     * Damages the outpost by a specified amount.
     * @param amount Amount of damage
     * @return True if outpost is destroyed (health <= 0)
     */
    public boolean damage(float amount) {
        this.health = Math.max(0, this.health - amount);
        return this.health <= 0;
    }

    /**
     * Gets the age of the outpost in milliseconds.
     */
    public long getAge() {
        return System.currentTimeMillis() - creationTime;
    }

    /**
     * Gets the time since last siege in milliseconds.
     */
    public long getTimeSinceLastSiege() {
        return System.currentTimeMillis() - lastSiegeTime;
    }

    /**
     * Gets the time since last supply refill in milliseconds.
     */
    public long getTimeSinceLastSupplyRefill() {
        return System.currentTimeMillis() - lastSupplyRefill;
    }

    /**
     * Checks if outpost is connected to another outpost (within chain distance).
     */
    public boolean isConnectedTo(BlockPos otherPos) {
        return connectedOutposts.contains(otherPos);
    }

    /**
     * Gets number of connected outposts in the chain.
     */
    public int getChainSize() {
        return connectedOutposts.size();
    }

    /**
     * Siege state machine for outpost defense.
     */
    public enum SiegeState {
        IDLE,           // No siege, normal operation
        WARNING,        // Siege warning issued (30s countdown)
        ACTIVE,         // Siege in progress (waves spawning)
        VICTORY,        // Siege defeated (brief celebration)
        DEFEAT,         // Outpost destroyed
        COOLDOWN        // Post-siege cooldown before next siege
    }
}
