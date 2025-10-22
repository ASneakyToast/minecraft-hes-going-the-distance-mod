package net.joellithgow.distance.merchants;

import com.google.gson.annotations.SerializedName;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/**
 * Per-player merchant tracking data.
 * Stores active merchants, loyalty status, and spawn tracking.
 */
public class MerchantData {
    @SerializedName("activeMerchant")
    private UUID activeMerchantUuid;

    @SerializedName("activeMerchantType")
    private MerchantType activeMerchantType;

    @SerializedName("activeMerchantPosition")
    private BlockPos activeMerchantPosition;

    @SerializedName("lastSpawnTime")
    private long lastSpawnTime;

    @SerializedName("lastSpawnPosition")
    private BlockPos lastSpawnPosition;

    @SerializedName("metCartographer")
    private boolean hasMetCartographer;

    @SerializedName("loyalMerchants")
    private Set<UUID> loyalMerchants;

    @SerializedName("gratefulMerchants")
    private Set<UUID> gratefulMerchants;

    @SerializedName("tradeCounts")
    private Map<UUID, Integer> tradeCounts;

    @SerializedName("protectionStartTime")
    private Map<UUID, Long> protectionStartTime;

    @SerializedName("greetingSent")
    private Set<UUID> greetingSent;

    @SerializedName("lastAmbientDialogue")
    private Map<UUID, Long> lastAmbientDialogue;

    public MerchantData() {
        this.activeMerchantUuid = null;
        this.activeMerchantType = null;
        this.activeMerchantPosition = null;
        this.lastSpawnTime = 0;
        this.lastSpawnPosition = null;
        this.hasMetCartographer = false;
        this.loyalMerchants = new HashSet<>();
        this.gratefulMerchants = new HashSet<>();
        this.tradeCounts = new HashMap<>();
        this.protectionStartTime = new HashMap<>();
        this.greetingSent = new HashSet<>();
        this.lastAmbientDialogue = new HashMap<>();
    }

    // Active merchant tracking

    public UUID getActiveMerchantUuid() {
        return activeMerchantUuid;
    }

    public void setActiveMerchant(UUID merchantUuid, MerchantType type, BlockPos position) {
        this.activeMerchantUuid = merchantUuid;
        this.activeMerchantType = type;
        this.activeMerchantPosition = position;
    }

    public void clearActiveMerchant() {
        this.activeMerchantUuid = null;
        this.activeMerchantType = null;
        this.activeMerchantPosition = null;
    }

    public boolean hasActiveMerchant() {
        return activeMerchantUuid != null;
    }

    public MerchantType getActiveMerchantType() {
        return activeMerchantType;
    }

    public BlockPos getActiveMerchantPosition() {
        return activeMerchantPosition;
    }

    // Spawn tracking

    public long getLastSpawnTime() {
        return lastSpawnTime;
    }

    public void setLastSpawnTime(long time) {
        this.lastSpawnTime = time;
    }

    public BlockPos getLastSpawnPosition() {
        return lastSpawnPosition;
    }

    public void setLastSpawnPosition(BlockPos pos) {
        this.lastSpawnPosition = pos;
    }

    // Cartographer tracking (one-time spawn)

    public boolean hasMetCartographer() {
        return hasMetCartographer;
    }

    public void setMetCartographer(boolean met) {
        this.hasMetCartographer = met;
    }

    // Loyalty tracking

    public boolean isLoyal(UUID merchantUuid) {
        return loyalMerchants.contains(merchantUuid);
    }

    public void setLoyal(UUID merchantUuid) {
        loyalMerchants.add(merchantUuid);
    }

    public boolean isGrateful(UUID merchantUuid) {
        return gratefulMerchants.contains(merchantUuid);
    }

    public void setGrateful(UUID merchantUuid) {
        gratefulMerchants.add(merchantUuid);
    }

    // Trade tracking

    public int getTradeCount(UUID merchantUuid) {
        return tradeCounts.getOrDefault(merchantUuid, 0);
    }

    public void incrementTradeCount(UUID merchantUuid) {
        int current = getTradeCount(merchantUuid);
        tradeCounts.put(merchantUuid, current + 1);
    }

    // Protection tracking

    public void startProtection(UUID merchantUuid, long currentTime) {
        protectionStartTime.put(merchantUuid, currentTime);
    }

    public boolean isProtecting(UUID merchantUuid) {
        return protectionStartTime.containsKey(merchantUuid);
    }

    public long getProtectionStartTime(UUID merchantUuid) {
        return protectionStartTime.getOrDefault(merchantUuid, 0L);
    }

    public void clearProtection(UUID merchantUuid) {
        protectionStartTime.remove(merchantUuid);
    }

    // Dialogue tracking

    public boolean hasGreeted(UUID merchantUuid) {
        return greetingSent.contains(merchantUuid);
    }

    public void setGreeted(UUID merchantUuid) {
        greetingSent.add(merchantUuid);
    }

    public long getLastAmbientDialogue(UUID merchantUuid) {
        return lastAmbientDialogue.getOrDefault(merchantUuid, 0L);
    }

    public void setLastAmbientDialogue(UUID merchantUuid, long time) {
        lastAmbientDialogue.put(merchantUuid, time);
    }
}
