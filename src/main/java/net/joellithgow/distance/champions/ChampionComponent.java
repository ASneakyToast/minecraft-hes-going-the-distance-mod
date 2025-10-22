package net.joellithgow.distance.champions;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Data component attached to champion entities to track their type and state.
 * Persists across saves and allows ability handlers to identify champions.
 */
public record ChampionComponent(
    ChampionType championType,
    long lastLeapAttack,      // Blighted Zombie
    long lastExplosiveShot,   // Cursed Skeleton
    long lastWebShot,         // Broodmother Spider
    long lastTeleportAttack   // Void Reaver Enderman
) {
    public static final Codec<ChampionComponent> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.xmap(ChampionType::valueOf, ChampionType::name)
                .fieldOf("championType").forGetter(ChampionComponent::championType),
            Codec.LONG.fieldOf("lastLeapAttack").forGetter(ChampionComponent::lastLeapAttack),
            Codec.LONG.fieldOf("lastExplosiveShot").forGetter(ChampionComponent::lastExplosiveShot),
            Codec.LONG.fieldOf("lastWebShot").forGetter(ChampionComponent::lastWebShot),
            Codec.LONG.fieldOf("lastTeleportAttack").forGetter(ChampionComponent::lastTeleportAttack)
        ).apply(instance, ChampionComponent::new)
    );

    /**
     * Creates a new champion component with initial values.
     */
    public ChampionComponent(ChampionType championType) {
        this(championType, 0, 0, 0, 0);
    }

    /**
     * Updates the last leap attack timestamp.
     */
    public ChampionComponent withLastLeapAttack(long time) {
        return new ChampionComponent(championType, time, lastExplosiveShot, lastWebShot, lastTeleportAttack);
    }

    /**
     * Updates the last explosive shot timestamp.
     */
    public ChampionComponent withLastExplosiveShot(long time) {
        return new ChampionComponent(championType, lastLeapAttack, time, lastWebShot, lastTeleportAttack);
    }

    /**
     * Updates the last web shot timestamp.
     */
    public ChampionComponent withLastWebShot(long time) {
        return new ChampionComponent(championType, lastLeapAttack, lastExplosiveShot, time, lastTeleportAttack);
    }

    /**
     * Updates the last teleport attack timestamp.
     */
    public ChampionComponent withLastTeleportAttack(long time) {
        return new ChampionComponent(championType, lastLeapAttack, lastExplosiveShot, lastWebShot, time);
    }

    /**
     * Checks if enough time has passed since last leap attack (5 seconds).
     */
    public boolean canLeapAttack(long currentTime) {
        return (currentTime - lastLeapAttack) >= 100; // 5 seconds = 100 ticks
    }

    /**
     * Checks if enough time has passed since last web shot (8 seconds).
     */
    public boolean canWebShot(long currentTime) {
        return (currentTime - lastWebShot) >= 160; // 8 seconds = 160 ticks
    }

    /**
     * Checks if enough time has passed since last teleport attack (10 seconds).
     */
    public boolean canTeleportAttack(long currentTime) {
        return (currentTime - lastTeleportAttack) >= 200; // 10 seconds = 200 ticks
    }
}
