package net.joellithgow.distance.artifacts;

import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Defines the different types of artifacts that can spawn in the world.
 * Each artifact provides unique temporary power-ups to aid players in combat.
 */
public enum ArtifactType {
    BERSERKER_TOTEM(
        "Berserker Totem",
        "Channel raw fury for overwhelming offense",
        Items.BLAZE_ROD,
        ParticleTypes.FLAME,
        Formatting.RED,
        60, // 60 seconds
        25  // 25% spawn weight (common)
    ),

    PHANTOM_VEIL(
        "Phantom Veil",
        "Slip past foes unseen",
        Items.PHANTOM_MEMBRANE,
        ParticleTypes.END_ROD,
        Formatting.LIGHT_PURPLE,
        30, // 30 seconds
        35  // 35% spawn weight (common)
    ),

    STORM_CALLER(
        "Storm Caller",
        "Become the eye of the storm",
        Items.HEART_OF_THE_SEA,
        ParticleTypes.ELECTRIC_SPARK,
        Formatting.AQUA,
        45, // 45 seconds
        30  // 30% spawn weight (common)
    ),

    TITAN_ENDURANCE(
        "Titan's Endurance",
        "Survive the impossible",
        Items.NETHER_STAR,
        ParticleTypes.TOTEM_OF_UNDYING,
        Formatting.GOLD,
        45, // 45 seconds
        10  // 10% spawn weight (rare)
    );

    private final String displayName;
    private final String description;
    private final Item baseItem;
    private final ParticleEffect particleEffect;
    private final Formatting color;
    private final int durationSeconds;
    private final int spawnWeight;

    ArtifactType(String displayName, String description, Item baseItem,
                 ParticleEffect particleEffect, Formatting color,
                 int durationSeconds, int spawnWeight) {
        this.displayName = displayName;
        this.description = description;
        this.baseItem = baseItem;
        this.particleEffect = particleEffect;
        this.color = color;
        this.durationSeconds = durationSeconds;
        this.spawnWeight = spawnWeight;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Text getFormattedName() {
        return Text.literal(displayName).formatted(color, Formatting.BOLD);
    }

    public String getDescription() {
        return description;
    }

    public Item getBaseItem() {
        return baseItem;
    }

    public ParticleEffect getParticleEffect() {
        return particleEffect;
    }

    public Formatting getColor() {
        return color;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public int getDurationTicks() {
        return durationSeconds * 20; // Convert to ticks
    }

    public int getSpawnWeight() {
        return spawnWeight;
    }

    public SoundEvent getPickupSound() {
        return SoundEvents.ITEM_TOTEM_USE;
    }

    /**
     * Gets the detection range for proximity messages
     */
    public int getDetectionRange() {
        return 100;
    }

    /**
     * Gets the particle beam range for visual markers
     */
    public int getBeamRange() {
        return 150;
    }

    /**
     * Calculates total spawn weight of all artifacts
     */
    public static int getTotalWeight() {
        int total = 0;
        for (ArtifactType type : values()) {
            total += type.getSpawnWeight();
        }
        return total;
    }

    /**
     * Selects a random artifact based on weighted probabilities
     */
    public static ArtifactType selectWeighted(java.util.Random random) {
        int totalWeight = getTotalWeight();
        int randomValue = random.nextInt(totalWeight);

        int currentWeight = 0;
        for (ArtifactType type : values()) {
            currentWeight += type.getSpawnWeight();
            if (randomValue < currentWeight) {
                return type;
            }
        }

        // Fallback (should never reach here)
        return BERSERKER_TOTEM;
    }
}
