package net.joellithgow.distance.gauntlets;

import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;

/**
 * Defines the different types of gauntlet encounter arenas.
 * Each gauntlet appears at a specific distance milestone with unique terrain and challenges.
 */
public enum GauntletType {
    THE_APPROACH(
        3000,
        "The Approach",
        "Your first real test",
        new BlockPos(0, 0, 3000), // North
        30, // Arena size
        ParticleTypes.END_ROD,
        EncounterType.SQUADS_AND_CHAMPION
    ),
    THE_CRUCIBLE(
        5000,
        "The Crucible",
        "Trial by fire",
        new BlockPos(5000, 0, 0), // East
        40,
        ParticleTypes.SOUL_FIRE_FLAME,
        EncounterType.WAVE_BASED
    ),
    THE_GAUNTLET(
        6500,
        "The Gauntlet",
        "Corridor of death",
        new BlockPos(0, 0, -6500), // South
        50, // Length (corridor is 50x10)
        ParticleTypes.PORTAL,
        EncounterType.AMBUSH_CORRIDOR
    ),
    THE_COLOSSEUM(
        8000,
        "The Colosseum",
        "Ultimate test of combat skill",
        new BlockPos(-8000, 0, 0), // West
        60,
        ParticleTypes.FLAME,
        EncounterType.BOSS_RUSH
    ),
    THE_ABYSS(
        10000,
        "The Abyss",
        "The final confrontation",
        new BlockPos(7071, 0, 7071), // Northeast (sqrt(10000^2/2))
        40,
        ParticleTypes.DRAGON_BREATH,
        EncounterType.TITAN_BOSS
    );

    private final int distance;
    private final String displayName;
    private final String theme;
    private final BlockPos basePosition;
    private final int arenaSize;
    private final ParticleEffect markerParticle;
    private final EncounterType encounterType;

    GauntletType(int distance, String displayName, String theme, BlockPos basePosition,
                 int arenaSize, ParticleEffect markerParticle, EncounterType encounterType) {
        this.distance = distance;
        this.displayName = displayName;
        this.theme = theme;
        this.basePosition = basePosition;
        this.arenaSize = arenaSize;
        this.markerParticle = markerParticle;
        this.encounterType = encounterType;
    }

    public int getDistance() {
        return distance;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getTheme() {
        return theme;
    }

    public BlockPos getBasePosition() {
        return basePosition;
    }

    /**
     * Gets the actual spawn position with Y coordinate calculated from heightmap.
     */
    public BlockPos getActualPosition(int surfaceY) {
        return new BlockPos(basePosition.getX(), surfaceY, basePosition.getZ());
    }

    public int getArenaSize() {
        return arenaSize;
    }

    public ParticleEffect getMarkerParticle() {
        return markerParticle;
    }

    public EncounterType getEncounterType() {
        return encounterType;
    }

    /**
     * Gets gauntlet type by distance milestone.
     */
    public static GauntletType getByDistance(int distance) {
        for (GauntletType type : values()) {
            if (type.distance == distance) {
                return type;
            }
        }
        return null;
    }

    /**
     * Defines the encounter style for each gauntlet.
     */
    public enum EncounterType {
        SQUADS_AND_CHAMPION,  // 2 squads + 1 champion boss
        WAVE_BASED,           // 3 waves of increasing difficulty
        AMBUSH_CORRIDOR,      // 3 ambush points in corridor
        BOSS_RUSH,            // 3 champions sequential
        TITAN_BOSS            // 1 titan boss + periodic champions
    }
}
