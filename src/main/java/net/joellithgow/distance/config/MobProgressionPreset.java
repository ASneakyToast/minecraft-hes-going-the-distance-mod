package net.joellithgow.distance.config;

/**
 * Preset configurations for mob progression thresholds.
 * Defines when each mob type starts appearing based on distance.
 */
public enum MobProgressionPreset {
    /**
     * Gentle Introduction - Long tutorial, slow escalation
     * For new players who want time to learn
     */
    GENTLE_INTRODUCTION(
        "Gentle Introduction",
        "Long tutorial with slow escalation - perfect for new players",
        0, 200, 500, 1000, 1500, 2000
    ),

    /**
     * Balanced - Current default progression
     * Standard experience with steady escalation
     */
    BALANCED(
        "Balanced",
        "Steady escalation - standard experience",
        0, 50, 150, 300, 500, 800
    ),

    /**
     * Immediate Pressure - Fast-paced action
     * New threats every ~20-60 blocks
     */
    IMMEDIATE_PRESSURE(
        "Immediate Pressure",
        "Fast-paced with constant new threats",
        0, 25, 60, 120, 200, 300
    ),

    /**
     * Chaos Mode - All mobs from the start
     * No progression, maximum difficulty immediately
     */
    CHAOS_MODE(
        "Chaos Mode",
        "All mob types from spawn - pure chaos",
        0, 0, 0, 0, 0, 0
    ),

    /**
     * Custom - Use progressionSpeedMultiplier
     * Allows manual tuning via slider
     */
    CUSTOM(
        "Custom",
        "Use speed multiplier for custom progression",
        0, 50, 150, 300, 500, 800  // Base values for BALANCED
    );

    private final String displayName;
    private final String description;
    private final int slimeOnly;      // Distance where only slimes spawn
    private final int zombies;        // Distance where zombies start
    private final int creepers;       // Distance where creepers start
    private final int skeletons;      // Distance where skeletons start
    private final int spiders;        // Distance where spiders start
    private final int endermen;       // Distance where endermen start

    MobProgressionPreset(String displayName, String description,
                        int slimeOnly, int zombies, int creepers,
                        int skeletons, int spiders, int endermen) {
        this.displayName = displayName;
        this.description = description;
        this.slimeOnly = slimeOnly;
        this.zombies = zombies;
        this.creepers = creepers;
        this.skeletons = skeletons;
        this.spiders = spiders;
        this.endermen = endermen;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public int getSlimeOnly() {
        return slimeOnly;
    }

    public int getZombies() {
        return zombies;
    }

    public int getCreepers() {
        return creepers;
    }

    public int getSkeletons() {
        return skeletons;
    }

    public int getSpiders() {
        return spiders;
    }

    public int getEndermen() {
        return endermen;
    }

    /**
     * Apply speed multiplier to thresholds (for CUSTOM mode).
     */
    public MobThresholds applyMultiplier(double multiplier) {
        return new MobThresholds(
            (int)(slimeOnly * multiplier),
            (int)(zombies * multiplier),
            (int)(creepers * multiplier),
            (int)(skeletons * multiplier),
            (int)(spiders * multiplier),
            (int)(endermen * multiplier)
        );
    }

    /**
     * Get thresholds without multiplier.
     */
    public MobThresholds getThresholds() {
        return new MobThresholds(slimeOnly, zombies, creepers, skeletons, spiders, endermen);
    }

    /**
     * Container for mob spawn thresholds.
     */
    public record MobThresholds(
        int slimeOnly,
        int zombies,
        int creepers,
        int skeletons,
        int spiders,
        int endermen
    ) {}
}
