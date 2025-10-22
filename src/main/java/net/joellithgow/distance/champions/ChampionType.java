package net.joellithgow.distance.champions;

import net.minecraft.entity.EntityType;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;

/**
 * Enum defining all champion variant types with their unique properties.
 * Each champion has a mob type, display name, color code, and particle effect.
 */
public enum ChampionType {
    BLIGHTED_ZOMBIE(
        EntityType.ZOMBIE,
        "Blighted Brute",
        "§6§l", // Gold, bold
        ParticleTypes.LARGE_SMOKE,
        "Leap attacks and inflicts Wither"
    ),

    CURSED_SKELETON(
        EntityType.SKELETON,
        "Cursed Archer",
        "§c§l", // Red, bold
        ParticleTypes.SOUL_FIRE_FLAME,
        "Fires explosive arrows with Slowness"
    ),

    VOLATILE_CREEPER(
        EntityType.CREEPER,
        "Volatile Bomber",
        "§e§l", // Yellow, bold
        ParticleTypes.LAVA,
        "Faster movement and devastating explosions"
    ),

    BROODMOTHER_SPIDER(
        EntityType.SPIDER,
        "Broodmother",
        "§5§l", // Purple, bold
        ParticleTypes.SQUID_INK,
        "Spawns cave spiders and shoots webs"
    ),

    VOID_REAVER_ENDERMAN(
        EntityType.ENDERMAN,
        "Void Reaver",
        "§d§l", // Light purple, bold
        ParticleTypes.END_ROD,
        "Teleports players and inflicts Levitation"
    );

    private final EntityType<?> baseEntityType;
    private final String displayName;
    private final String colorCode;
    private final ParticleEffect particleEffect;
    private final String description;

    ChampionType(EntityType<?> baseEntityType, String displayName, String colorCode,
                 ParticleEffect particleEffect, String description) {
        this.baseEntityType = baseEntityType;
        this.displayName = displayName;
        this.colorCode = colorCode;
        this.particleEffect = particleEffect;
        this.description = description;
    }

    public EntityType<?> getBaseEntityType() {
        return baseEntityType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getColorCode() {
        return colorCode;
    }

    public String getColoredName() {
        return colorCode + displayName;
    }

    public ParticleEffect getParticleEffect() {
        return particleEffect;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Gets a random champion type appropriate for the given distance.
     * Different champions unlock at different distances.
     *
     * @param distanceFromSpawn Distance from world spawn
     * @param random Random instance for selection
     * @return Selected champion type or null if distance too low
     */
    public static ChampionType getRandomForDistance(double distanceFromSpawn, net.minecraft.util.math.random.Random random) {
        // Champions only spawn at 3000+ blocks
        if (distanceFromSpawn < 3000) {
            return null;
        }

        // Build list of available champions
        java.util.List<ChampionType> available = new java.util.ArrayList<>();

        // Tier 1 champions (3000+ blocks) - Zombie, Creeper, Skeleton
        if (distanceFromSpawn >= 3000) {
            available.add(BLIGHTED_ZOMBIE);
            available.add(VOLATILE_CREEPER);
            available.add(CURSED_SKELETON);
        }

        // Tier 2 champions (5000+ blocks) - Spider
        if (distanceFromSpawn >= 5000) {
            available.add(BROODMOTHER_SPIDER);
        }

        // Tier 3 champions (8000+ blocks) - Enderman
        if (distanceFromSpawn >= 8000) {
            available.add(VOID_REAVER_ENDERMAN);
        }

        if (available.isEmpty()) {
            return null;
        }

        return available.get(random.nextInt(available.size()));
    }

    /**
     * Gets champion type from base entity type, if applicable.
     *
     * @param entityType The base entity type
     * @return Champion type or null if no match
     */
    public static ChampionType fromEntityType(EntityType<?> entityType) {
        for (ChampionType type : values()) {
            if (type.baseEntityType == entityType) {
                return type;
            }
        }
        return null;
    }
}
