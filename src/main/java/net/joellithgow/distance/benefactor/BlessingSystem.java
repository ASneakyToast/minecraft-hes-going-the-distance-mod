package net.joellithgow.distance.benefactor;

import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.achievements.PlayerAchievementData;
import net.joellithgow.distance.waves.WaveData;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages persistent blessings that players earn through achievements.
 * Blessings are permanent buffs that persist across deaths.
 */
public class BlessingSystem {

    // Blessing identifiers
    public static final String BLESSING_IRONHEART = "ironheart"; // +2 max health
    public static final String BLESSING_SWIFTFOOT = "swiftfoot"; // +5% movement speed
    public static final String BLESSING_CHAMPION_SLAYER = "champion_slayer"; // +10% damage to champions
    public static final String BLESSING_WAVE_MASTER = "wave_master"; // Reduced wave spawn rate
    public static final String BLESSING_FAR_WALKER = "far_walker"; // +1 block reach distance
    public static final String BLESSING_LUCKY_STRIKE = "lucky_strike"; // +5% critical hit chance

    /**
     * Checks player achievements and grants any new blessings earned.
     *
     * @param player Player to check
     * @param achievementData Player's achievement data
     * @param waveData Player's wave progression data
     * @param benefactorData Player's benefactor data (stores blessings)
     */
    public static void checkAndGrantBlessings(ServerPlayerEntity player,
                                               PlayerAchievementData achievementData,
                                               WaveData waveData,
                                               BenefactorData benefactorData) {
        List<String> newBlessings = new ArrayList<>();

        // Check for Ironheart blessing (reach 5000 blocks)
        if (!benefactorData.hasBlessing(BLESSING_IRONHEART)) {
            double maxDistance = Math.max(
                Math.max(achievementData.getMaxNorthDistance(), achievementData.getMaxSouthDistance()),
                Math.max(achievementData.getMaxEastDistance(), achievementData.getMaxWestDistance())
            );

            if (maxDistance >= 5000) {
                benefactorData.addBlessing(BLESSING_IRONHEART, 1);
                newBlessings.add(BLESSING_IRONHEART);
            }
        }

        // Check for Swiftfoot blessing (reach 8000 blocks)
        if (!benefactorData.hasBlessing(BLESSING_SWIFTFOOT)) {
            if (achievementData.hasReached8000()) {
                benefactorData.addBlessing(BLESSING_SWIFTFOOT, 1);
                newBlessings.add(BLESSING_SWIFTFOOT);
            }
        }

        // Check for Wave Master blessing (survive 10+ waves)
        if (!benefactorData.hasBlessing(BLESSING_WAVE_MASTER)) {
            if (waveData != null && waveData.getCurrentWaveNumber() >= 10) {
                benefactorData.addBlessing(BLESSING_WAVE_MASTER, 1);
                newBlessings.add(BLESSING_WAVE_MASTER);
            }
        }

        // Check for Champion Slayer blessing (kill 50 champions)
        if (!benefactorData.hasBlessing(BLESSING_CHAMPION_SLAYER)) {
            if (achievementData.getTitanKills() >= 50) {
                benefactorData.addBlessing(BLESSING_CHAMPION_SLAYER, 1);
                newBlessings.add(BLESSING_CHAMPION_SLAYER);
            }
        }

        // Check for Far Walker blessing (travel 100,000+ blocks)
        if (!benefactorData.hasBlessing(BLESSING_FAR_WALKER)) {
            if (achievementData.getTotalDistanceTraveled() >= 100000) {
                benefactorData.addBlessing(BLESSING_FAR_WALKER, 1);
                newBlessings.add(BLESSING_FAR_WALKER);
            }
        }

        // Check for Lucky Strike blessing (reach all 4 directions at 3000+ blocks)
        if (!benefactorData.hasBlessing(BLESSING_LUCKY_STRIKE)) {
            if (achievementData.hasReached3000InAllDirections()) {
                benefactorData.addBlessing(BLESSING_LUCKY_STRIKE, 1);
                newBlessings.add(BLESSING_LUCKY_STRIKE);
            }
        }

        // Notify player of new blessings
        for (String blessing : newBlessings) {
            player.sendMessage(
                Text.literal("✦ ").formatted(Formatting.GOLD, Formatting.BOLD)
                    .append(Text.literal("BLESSING GRANTED: ").formatted(Formatting.YELLOW, Formatting.BOLD))
                    .append(getBlessingDisplayName(blessing)),
                false
            );
            player.sendMessage(
                Text.literal("  " + getBlessingDescription(blessing)).formatted(Formatting.GRAY, Formatting.ITALIC),
                false
            );
        }
    }

    /**
     * Applies all active blessings to a player.
     * Called on spawn/respawn.
     *
     * @param player Player to apply blessings to
     * @param benefactorData Player's benefactor data containing blessings
     */
    public static void applyBlessings(ServerPlayerEntity player, BenefactorData benefactorData) {
        for (String blessing : benefactorData.getActiveBlessings().keySet()) {
            int tier = benefactorData.getBlessingTier(blessing);
            applyBlessing(player, blessing, tier);
        }
    }

    /**
     * Applies a single blessing to a player.
     */
    private static void applyBlessing(ServerPlayerEntity player, String blessing, int tier) {
        switch (blessing) {
            case BLESSING_IRONHEART:
                // +2 max health per tier
                EntityAttributeInstance maxHealth = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
                if (maxHealth != null) {
                    Identifier modifierId = Identifier.of(GoingTheDistance.MOD_ID, "blessing_ironheart");
                    maxHealth.removeModifier(modifierId);
                    maxHealth.addPersistentModifier(
                        new EntityAttributeModifier(
                            modifierId,
                            2.0 * tier,
                            EntityAttributeModifier.Operation.ADD_VALUE
                        )
                    );
                }
                break;

            case BLESSING_SWIFTFOOT:
                // +5% movement speed per tier (permanent status effect)
                player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.SPEED,
                    Integer.MAX_VALUE,
                    0, // Speed I
                    false,
                    false,
                    true // Show icon
                ));
                break;

            case BLESSING_CHAMPION_SLAYER:
                // +10% damage (handled in combat systems via BenefactorData check)
                // Applied via attribute modifier
                EntityAttributeInstance attackDamage = player.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE);
                if (attackDamage != null) {
                    Identifier modifierId = Identifier.of(GoingTheDistance.MOD_ID, "blessing_champion_slayer");
                    attackDamage.removeModifier(modifierId);
                    attackDamage.addPersistentModifier(
                        new EntityAttributeModifier(
                            modifierId,
                            0.10 * tier, // +10% per tier
                            EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE
                        )
                    );
                }
                break;

            case BLESSING_WAVE_MASTER:
                // Passive effect - checked in wave manager
                // No direct effect applied here
                break;

            case BLESSING_FAR_WALKER:
                // +1 block reach distance
                EntityAttributeInstance blockReach = player.getAttributeInstance(EntityAttributes.BLOCK_INTERACTION_RANGE);
                if (blockReach != null) {
                    Identifier modifierId = Identifier.of(GoingTheDistance.MOD_ID, "blessing_far_walker");
                    blockReach.removeModifier(modifierId);
                    blockReach.addPersistentModifier(
                        new EntityAttributeModifier(
                            modifierId,
                            1.0 * tier,
                            EntityAttributeModifier.Operation.ADD_VALUE
                        )
                    );
                }
                break;

            case BLESSING_LUCKY_STRIKE:
                // Passive effect - handled in combat systems
                // No direct effect applied here
                break;
        }
    }

    /**
     * Gets the display name of a blessing.
     */
    public static Text getBlessingDisplayName(String blessing) {
        return switch (blessing) {
            case BLESSING_IRONHEART -> Text.literal("Ironheart").formatted(Formatting.RED, Formatting.BOLD);
            case BLESSING_SWIFTFOOT -> Text.literal("Swiftfoot").formatted(Formatting.AQUA, Formatting.BOLD);
            case BLESSING_CHAMPION_SLAYER ->
                    Text.literal("Champion Slayer").formatted(Formatting.GOLD, Formatting.BOLD);
            case BLESSING_WAVE_MASTER -> Text.literal("Wave Master").formatted(Formatting.DARK_PURPLE, Formatting.BOLD);
            case BLESSING_FAR_WALKER -> Text.literal("Far Walker").formatted(Formatting.GREEN, Formatting.BOLD);
            case BLESSING_LUCKY_STRIKE -> Text.literal("Lucky Strike").formatted(Formatting.YELLOW, Formatting.BOLD);
            default -> Text.literal("Unknown Blessing").formatted(Formatting.GRAY);
        };
    }

    /**
     * Gets the description of a blessing's effect.
     */
    public static String getBlessingDescription(String blessing) {
        return switch (blessing) {
            case BLESSING_IRONHEART -> "Your maximum health is permanently increased by 2 hearts.";
            case BLESSING_SWIFTFOOT -> "You move 5% faster at all times.";
            case BLESSING_CHAMPION_SLAYER -> "You deal 10% more damage to all enemies.";
            case BLESSING_WAVE_MASTER -> "Enemy waves spawn 10% less frequently.";
            case BLESSING_FAR_WALKER -> "Your block reach distance is increased by 1 block.";
            case BLESSING_LUCKY_STRIKE -> "You have a 5% higher critical hit chance.";
            default -> "Unknown effect.";
        };
    }

    /**
     * Gets a formatted list of all active blessings for display.
     */
    public static List<Text> getActiveBlessingsDisplay(BenefactorData benefactorData) {
        List<Text> display = new ArrayList<>();

        if (benefactorData.getActiveBlessings().isEmpty()) {
            display.add(Text.literal("No active blessings").formatted(Formatting.GRAY));
            return display;
        }

        display.add(Text.literal("Active Blessings:").formatted(Formatting.GOLD, Formatting.BOLD));
        for (String blessing : benefactorData.getActiveBlessings().keySet()) {
            int tier = benefactorData.getBlessingTier(blessing);
            Text blessingLine = Text.literal("  ✦ ")
                .formatted(Formatting.YELLOW)
                .append(getBlessingDisplayName(blessing))
                .append(Text.literal(" (Tier " + tier + ")").formatted(Formatting.GRAY));
            display.add(blessingLine);
        }

        return display;
    }
}
