package net.joellithgow.distance.benefactor;

import net.joellithgow.distance.achievements.PlayerAchievementData;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages loadout unlocking based on player progression.
 * Determines which loadouts are available based on max distance reached.
 */
public class LoadoutUnlockManager {

    /**
     * Gets the list of loadouts available to the player based on their progression.
     *
     * @param achievementData Player's achievement data containing max distance
     * @return List of unlocked loadouts
     */
    public static List<StarterLoadout> getUnlockedLoadouts(PlayerAchievementData achievementData) {
        List<StarterLoadout> unlocked = new ArrayList<>();

        // Calculate player's maximum distance across all directions
        double maxDistance = calculateMaxDistance(achievementData);

        // Check each loadout
        for (StarterLoadout loadout : StarterLoadout.values()) {
            if (isLoadoutUnlocked(loadout, maxDistance)) {
                unlocked.add(loadout);
            }
        }

        return unlocked;
    }

    /**
     * Checks if a specific loadout is unlocked for the player.
     *
     * @param loadout Loadout to check
     * @param maxDistance Player's maximum distance reached
     * @return True if unlocked, false otherwise
     */
    public static boolean isLoadoutUnlocked(StarterLoadout loadout, double maxDistance) {
        return maxDistance >= loadout.getUnlockDistance();
    }

    /**
     * Gets all locked loadouts with their unlock requirements.
     *
     * @param achievementData Player's achievement data
     * @return List of locked loadouts
     */
    public static List<StarterLoadout> getLockedLoadouts(PlayerAchievementData achievementData) {
        List<StarterLoadout> locked = new ArrayList<>();

        double maxDistance = calculateMaxDistance(achievementData);

        for (StarterLoadout loadout : StarterLoadout.values()) {
            if (!isLoadoutUnlocked(loadout, maxDistance)) {
                locked.add(loadout);
            }
        }

        return locked;
    }

    /**
     * Calculates the player's maximum distance from spawn across all directions.
     *
     * @param achievementData Player's achievement data
     * @return Maximum distance reached
     */
    private static double calculateMaxDistance(PlayerAchievementData achievementData) {
        if (achievementData == null) {
            return 0.0;
        }

        // Find the maximum distance across all four cardinal directions
        double maxNorth = achievementData.getMaxNorthDistance();
        double maxSouth = achievementData.getMaxSouthDistance();
        double maxEast = achievementData.getMaxEastDistance();
        double maxWest = achievementData.getMaxWestDistance();

        return Math.max(Math.max(maxNorth, maxSouth), Math.max(maxEast, maxWest));
    }

    /**
     * Gets the distance still needed to unlock a loadout.
     *
     * @param loadout Loadout to check
     * @param currentMaxDistance Player's current max distance
     * @return Distance remaining (0 if already unlocked)
     */
    public static double getDistanceToUnlock(StarterLoadout loadout, double currentMaxDistance) {
        double required = loadout.getUnlockDistance();
        double remaining = required - currentMaxDistance;
        return Math.max(0, remaining);
    }

    /**
     * Checks if any new loadouts were unlocked since last check.
     * Useful for showing "NEW!" indicators.
     *
     * @param previousMaxDistance Player's previous max distance
     * @param currentMaxDistance Player's current max distance
     * @return List of newly unlocked loadouts
     */
    public static List<StarterLoadout> getNewlyUnlockedLoadouts(double previousMaxDistance, double currentMaxDistance) {
        List<StarterLoadout> newlyUnlocked = new ArrayList<>();

        for (StarterLoadout loadout : StarterLoadout.values()) {
            double unlockDist = loadout.getUnlockDistance();
            // Check if it was locked before but is unlocked now
            if (previousMaxDistance < unlockDist && currentMaxDistance >= unlockDist) {
                newlyUnlocked.add(loadout);
            }
        }

        return newlyUnlocked;
    }
}
