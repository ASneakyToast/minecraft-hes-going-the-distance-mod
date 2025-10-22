package net.joellithgow.distance.merchants;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.Random;

/**
 * Defines the three types of merchant NPCs with their spawn weights and characteristics.
 *
 * Each merchant type has:
 * - Display name and color formatting
 * - Spawn weight (for weighted random selection)
 * - Minimum distance requirement
 * - Story dialogue
 */
public enum MerchantType {
    WANDERING_SURVIVOR(
        "Wandering Survivor",
        Formatting.GREEN,
        60, // 60% spawn weight
        2000.0, // Spawn at 2000+ blocks
        "The corruption grows stronger the farther you go..."
    ),

    DISTANCE_SCOUT(
        "Distance Scout",
        Formatting.YELLOW,
        30, // 30% spawn weight
        4000.0, // Spawn at 4000+ blocks
        "I've mapped the sanctuaries... for a price."
    ),

    THE_CARTOGRAPHER(
        "The Cartographer",
        Formatting.GOLD,
        10, // 10% spawn weight
        6000.0, // Spawn at 6000+ blocks
        "I've seen things out there you wouldn't believe..."
    );

    private final String displayName;
    private final Formatting color;
    private final int spawnWeight;
    private final double minDistance;
    private final String dialogue;

    MerchantType(String displayName, Formatting color, int spawnWeight,
                 double minDistance, String dialogue) {
        this.displayName = displayName;
        this.color = color;
        this.spawnWeight = spawnWeight;
        this.minDistance = minDistance;
        this.dialogue = dialogue;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Formatting getColor() {
        return color;
    }

    public int getSpawnWeight() {
        return spawnWeight;
    }

    public double getMinDistance() {
        return minDistance;
    }

    public String getDialogue() {
        return dialogue;
    }

    /**
     * Gets the formatted display name with color and brackets.
     */
    public Text getFormattedName() {
        return Text.literal("[" + displayName + "]").formatted(color);
    }

    /**
     * Selects a random merchant type using weighted probability.
     * Returns null if no valid type exists for the given distance.
     *
     * @param distanceFromSpawn Current distance from spawn
     * @param random Random instance for selection
     * @return Selected merchant type or null
     */
    public static MerchantType selectWeighted(double distanceFromSpawn, Random random) {
        // Filter valid types for this distance
        int totalWeight = 0;
        for (MerchantType type : values()) {
            if (distanceFromSpawn >= type.minDistance) {
                totalWeight += type.spawnWeight;
            }
        }

        if (totalWeight == 0) {
            return null; // No valid merchants for this distance
        }

        // Weighted random selection
        int randomWeight = random.nextInt(totalWeight);
        int currentWeight = 0;

        for (MerchantType type : values()) {
            if (distanceFromSpawn >= type.minDistance) {
                currentWeight += type.spawnWeight;
                if (randomWeight < currentWeight) {
                    return type;
                }
            }
        }

        // Fallback (should never reach here)
        return WANDERING_SURVIVOR;
    }

    /**
     * Gets random ambient dialogue for this merchant type.
     */
    public String getAmbientDialogue(Random random) {
        switch (this) {
            case WANDERING_SURVIVOR:
                String[] survivorDialogue = {
                    "Stay vigilant, traveler...",
                    "The wastes claim many...",
                    "I barely escaped with my life.",
                    "Food and shelter are worth more than gold out here."
                };
                return survivorDialogue[random.nextInt(survivorDialogue.length)];

            case DISTANCE_SCOUT:
                String[] scoutDialogue = {
                    "I know these lands well.",
                    "Safe havens are few and far between.",
                    "My maps have saved countless lives.",
                    "The farther you go, the worse it gets."
                };
                return scoutDialogue[random.nextInt(scoutDialogue.length)];

            case THE_CARTOGRAPHER:
                String[] cartographerDialogue = {
                    "Few return from beyond 8000 blocks...",
                    "I've charted the void itself.",
                    "The Titans await those who dare venture far.",
                    "My knowledge comes at a price.",
                    "Ancient artifacts lie beyond the corruption."
                };
                return cartographerDialogue[random.nextInt(cartographerDialogue.length)];

            default:
                return dialogue;
        }
    }
}
