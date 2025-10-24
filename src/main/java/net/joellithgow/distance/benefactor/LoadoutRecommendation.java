package net.joellithgow.distance.benefactor;

import net.joellithgow.distance.retreat.RetreatData;

import java.util.*;

/**
 * Analyzes player death data and loadout usage to recommend appropriate loadouts.
 * Uses death location, zone, and previous loadout performance to suggest gear.
 */
public class LoadoutRecommendation {

    public enum RecommendationReason {
        DIED_EXTREME_DISTANCE("You ventured far last time"),
        DIED_IN_WAVES("Many enemies overwhelmed you"),
        DIED_CLOSE_TO_SPAWN("Start with basics"),
        MOST_SUCCESSFUL("Your go-to choice"),
        NEWLY_UNLOCKED("Just unlocked!"),
        ARTIFACT_HUNTING("Perfect for treasure seeking"),
        HIGH_CHALLENGE("Feeling brave?");

        private final String description;

        RecommendationReason(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * Analyzes player data and recommends the best loadout.
     *
     * @param retreatData Player's death/retreat data
     * @param benefactorData Player's loadout history
     * @param unlockedLoadouts List of loadouts available to player
     * @return Recommended loadout with reason, or null if no good recommendation
     */
    public static LoadoutSuggestion recommendLoadout(RetreatData retreatData,
                                                     BenefactorData benefactorData,
                                                     List<StarterLoadout> unlockedLoadouts) {
        if (unlockedLoadouts.isEmpty()) {
            return null;
        }

        // Analyze death context if available
        if (retreatData != null && retreatData.getLastDeathDistance() > 0) {
            double deathDistance = retreatData.getLastDeathDistance();
            int deathZone = retreatData.getDeathZone();

            // Recommend based on where player died
            if (deathZone >= 3 && isLoadoutAvailable(StarterLoadout.WAVE_SURVIVOR, unlockedLoadouts)) {
                // Died in high-danger zone (3000-8000+ blocks)
                return new LoadoutSuggestion(
                    StarterLoadout.WAVE_SURVIVOR,
                    RecommendationReason.DIED_IN_WAVES
                );
            } else if (deathDistance >= 5000 && isLoadoutAvailable(StarterLoadout.DEEP_EXPLORER, unlockedLoadouts)) {
                // Died at extreme distance
                return new LoadoutSuggestion(
                    StarterLoadout.DEEP_EXPLORER,
                    RecommendationReason.DIED_EXTREME_DISTANCE
                );
            } else if (deathZone >= 3 && isLoadoutAvailable(StarterLoadout.CHAMPION_HUNTER, unlockedLoadouts)) {
                // Died in champion/high-tier mob zone
                return new LoadoutSuggestion(
                    StarterLoadout.CHAMPION_HUNTER,
                    RecommendationReason.DIED_IN_WAVES
                );
            }
        }

        // Check for newly unlocked loadouts (high priority)
        double lastMaxDistance = benefactorData.getLastRunMaxDistance();
        double currentMaxDistance = benefactorData.getMaxDistanceReached();

        List<StarterLoadout> newlyUnlocked = LoadoutUnlockManager.getNewlyUnlockedLoadouts(
            lastMaxDistance, currentMaxDistance);

        for (StarterLoadout loadout : newlyUnlocked) {
            if (unlockedLoadouts.contains(loadout)) {
                return new LoadoutSuggestion(loadout, RecommendationReason.NEWLY_UNLOCKED);
            }
        }

        // Recommend most successful loadout (most used)
        StarterLoadout mostUsed = getMostUsedLoadout(benefactorData, unlockedLoadouts);
        if (mostUsed != null && benefactorData.getLoadoutUsageCount(mostUsed) >= 3) {
            return new LoadoutSuggestion(mostUsed, RecommendationReason.MOST_SUCCESSFUL);
        }

        // Recommend based on available features
        if (isLoadoutAvailable(StarterLoadout.ARTIFACT_SEEKER, unlockedLoadouts)) {
            // Suggest artifact hunting occasionally
            Random random = new Random();
            if (random.nextDouble() < 0.3) { // 30% chance
                return new LoadoutSuggestion(
                    StarterLoadout.ARTIFACT_SEEKER,
                    RecommendationReason.ARTIFACT_HUNTING
                );
            }
        }

        // Suggest cursed loadout occasionally for experienced players
        if (benefactorData.getTotalDeaths() > 5 &&
            isLoadoutAvailable(StarterLoadout.CURSED_BERSERKER, unlockedLoadouts)) {
            Random random = new Random();
            if (random.nextDouble() < 0.2) { // 20% chance
                return new LoadoutSuggestion(
                    StarterLoadout.CURSED_BERSERKER,
                    RecommendationReason.HIGH_CHALLENGE
                );
            }
        }

        // Default: recommend balanced loadout
        if (isLoadoutAvailable(StarterLoadout.SURVIVOR, unlockedLoadouts)) {
            return new LoadoutSuggestion(StarterLoadout.SURVIVOR, RecommendationReason.DIED_CLOSE_TO_SPAWN);
        }

        // Fallback to first available
        return new LoadoutSuggestion(unlockedLoadouts.get(0), RecommendationReason.DIED_CLOSE_TO_SPAWN);
    }

    /**
     * Gets the most used loadout from player's history.
     */
    private static StarterLoadout getMostUsedLoadout(BenefactorData data, List<StarterLoadout> available) {
        StarterLoadout mostUsed = null;
        int maxCount = 0;

        for (StarterLoadout loadout : available) {
            int count = data.getLoadoutUsageCount(loadout);
            if (count > maxCount) {
                maxCount = count;
                mostUsed = loadout;
            }
        }

        return mostUsed;
    }

    /**
     * Gets the least used loadout (for variety).
     */
    public static StarterLoadout getLeastUsedLoadout(BenefactorData data, List<StarterLoadout> available) {
        if (available.isEmpty()) {
            return null;
        }

        StarterLoadout leastUsed = available.get(0);
        int minCount = data.getLoadoutUsageCount(leastUsed);

        for (StarterLoadout loadout : available) {
            int count = data.getLoadoutUsageCount(loadout);
            if (count < minCount) {
                minCount = count;
                leastUsed = loadout;
            }
        }

        return leastUsed;
    }

    /**
     * Checks if a loadout is in the available list.
     */
    private static boolean isLoadoutAvailable(StarterLoadout loadout, List<StarterLoadout> available) {
        return available.contains(loadout);
    }

    /**
     * Container for a loadout suggestion with reasoning.
     */
    public static class LoadoutSuggestion {
        private final StarterLoadout loadout;
        private final RecommendationReason reason;

        public LoadoutSuggestion(StarterLoadout loadout, RecommendationReason reason) {
            this.loadout = loadout;
            this.reason = reason;
        }

        public StarterLoadout getLoadout() {
            return loadout;
        }

        public RecommendationReason getReason() {
            return reason;
        }

        public String getReasonText() {
            return reason.getDescription();
        }
    }
}
