package net.joellithgow.distance.artifacts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.math.BlockPos;

import java.util.Optional;

/**
 * Tracks artifact-related data for a player.
 * Stores spawn timing, active buff state, and current artifact location.
 */
public class ArtifactData {
    public static final Codec<ArtifactData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.LONG.optionalFieldOf("lastSpawnTime", 0L).forGetter(ArtifactData::getLastSpawnTime),
            Codec.STRING.optionalFieldOf("activeArtifactType").forGetter(data ->
                data.getActiveArtifact().map(Enum::name)),
            Codec.LONG.optionalFieldOf("activeArtifactStartTime", 0L).forGetter(ArtifactData::getActiveArtifactStartTime),
            BlockPos.CODEC.optionalFieldOf("activeArtifactLocation").forGetter(ArtifactData::getActiveArtifactLocation),
            Codec.LONG.optionalFieldOf("lastLightningStrike", 0L).forGetter(ArtifactData::getLastLightningStrike),
            Codec.BOOL.optionalFieldOf("expirationWarningSent", false).forGetter(ArtifactData::isExpirationWarningSent),
            Codec.BOOL.optionalFieldOf("detectionMessageSent", false).forGetter(ArtifactData::isDetectionMessageSent)
        ).apply(instance, ArtifactData::new)
    );

    private long lastSpawnTime;
    private ArtifactType activeArtifact;
    private long activeArtifactStartTime;
    private BlockPos activeArtifactLocation;
    private long lastLightningStrike;
    private boolean expirationWarningSent;
    private boolean detectionMessageSent;

    public ArtifactData() {
        this(0L, Optional.empty(), 0L, Optional.empty(), 0L, false, false);
    }

    private ArtifactData(long lastSpawnTime, Optional<String> activeArtifactName,
                        long activeArtifactStartTime, Optional<BlockPos> activeArtifactLocation,
                        long lastLightningStrike, boolean expirationWarningSent,
                        boolean detectionMessageSent) {
        this.lastSpawnTime = lastSpawnTime;
        this.activeArtifact = activeArtifactName.map(ArtifactType::valueOf).orElse(null);
        this.activeArtifactStartTime = activeArtifactStartTime;
        this.activeArtifactLocation = activeArtifactLocation.orElse(null);
        this.lastLightningStrike = lastLightningStrike;
        this.expirationWarningSent = expirationWarningSent;
        this.detectionMessageSent = detectionMessageSent;
    }

    // Getters and setters

    public long getLastSpawnTime() {
        return lastSpawnTime;
    }

    public void setLastSpawnTime(long lastSpawnTime) {
        this.lastSpawnTime = lastSpawnTime;
    }

    public Optional<ArtifactType> getActiveArtifact() {
        return Optional.ofNullable(activeArtifact);
    }

    public void setActiveArtifact(ArtifactType artifact, long startTime) {
        this.activeArtifact = artifact;
        this.activeArtifactStartTime = startTime;
        this.expirationWarningSent = false; // Reset warning flag
    }

    public void clearActiveArtifact() {
        this.activeArtifact = null;
        this.activeArtifactStartTime = 0L;
        this.expirationWarningSent = false;
    }

    public long getActiveArtifactStartTime() {
        return activeArtifactStartTime;
    }

    public Optional<BlockPos> getActiveArtifactLocation() {
        return Optional.ofNullable(activeArtifactLocation);
    }

    public void setActiveArtifactLocation(BlockPos location) {
        this.activeArtifactLocation = location;
        this.detectionMessageSent = false; // Reset detection message when new artifact spawns
    }

    public void clearActiveArtifactLocation() {
        this.activeArtifactLocation = null;
        this.detectionMessageSent = false;
    }

    public long getLastLightningStrike() {
        return lastLightningStrike;
    }

    public void setLastLightningStrike(long time) {
        this.lastLightningStrike = time;
    }

    public boolean isExpirationWarningSent() {
        return expirationWarningSent;
    }

    public void setExpirationWarningSent(boolean sent) {
        this.expirationWarningSent = sent;
    }

    public boolean isDetectionMessageSent() {
        return detectionMessageSent;
    }

    public void setDetectionMessageSent(boolean sent) {
        this.detectionMessageSent = sent;
    }

    /**
     * Checks if the active artifact has expired
     */
    public boolean isActiveArtifactExpired(long currentTime) {
        if (activeArtifact == null) {
            return false;
        }
        long elapsedTicks = currentTime - activeArtifactStartTime;
        return elapsedTicks >= activeArtifact.getDurationTicks();
    }

    /**
     * Gets remaining time in ticks for the active artifact
     */
    public long getRemainingTicks(long currentTime) {
        if (activeArtifact == null) {
            return 0;
        }
        long elapsedTicks = currentTime - activeArtifactStartTime;
        return Math.max(0, activeArtifact.getDurationTicks() - elapsedTicks);
    }

    /**
     * Checks if expiration warning should be sent (10 seconds remaining)
     */
    public boolean shouldSendExpirationWarning(long currentTime) {
        if (activeArtifact == null || expirationWarningSent) {
            return false;
        }
        long remainingTicks = getRemainingTicks(currentTime);
        return remainingTicks <= 200 && remainingTicks > 0; // 10 seconds = 200 ticks
    }
}
