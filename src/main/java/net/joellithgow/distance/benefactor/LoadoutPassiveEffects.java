package net.joellithgow.distance.benefactor;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/**
 * Manages passive bonuses granted by starter loadouts.
 * Each loadout provides unique gameplay modifiers that last for the entire life.
 *
 * Design inspired by roguelike item synergies - subtle but meaningful bonuses
 * that change how you approach the game.
 */
public class LoadoutPassiveEffects {

    /**
     * Gets the damage multiplier for a player's outgoing damage.
     * Called from attack mixins.
     *
     * @param attacker The attacking player
     * @param target The target entity
     * @param baseDamage The base damage amount
     * @return Modified damage multiplier (1.0 = no change, 1.1 = +10%, etc.)
     */
    public static float getOutgoingDamageMultiplier(ServerPlayerEntity attacker, LivingEntity target, float baseDamage) {
        StarterLoadout loadout = getActiveLoadout(attacker);
        if (loadout == null) return 1.0f;

        float multiplier = 1.0f;

        switch (loadout) {
            case WARRIOR:
                // +10% melee damage
                if (isUsingMeleeWeapon(attacker)) {
                    multiplier = 1.10f;
                }
                break;

            case RANGER:
                // +15% bow damage (handled in projectile damage modifier)
                break;

            case CHAMPION_HUNTER:
                // +25% damage to champions
                if (isChampion(target)) {
                    multiplier = 1.25f;
                }
                break;

            case WAVE_SURVIVOR:
                // +15% damage during waves
                if (isPlayerInWave(attacker)) {
                    multiplier = 1.15f;
                }
                break;

            case CURSED_BERSERKER:
                // +50% damage when below 50% health
                if (attacker.getHealth() / attacker.getMaxHealth() < 0.5f) {
                    multiplier = 1.50f;
                }
                break;

            case SPEEDRUNNER:
                // No damage bonus (already has mobility)
                break;

            default:
                break;
        }

        return multiplier;
    }

    /**
     * Gets the damage multiplier for incoming damage to a player.
     * Called from damage mixins.
     *
     * @param defender The defending player
     * @param source The damage source
     * @param amount The incoming damage amount
     * @return Modified damage multiplier (1.0 = no change, 0.9 = -10%, etc.)
     */
    public static float getIncomingDamageMultiplier(ServerPlayerEntity defender, DamageSource source, float amount) {
        StarterLoadout loadout = getActiveLoadout(defender);
        if (loadout == null) return 1.0f;

        float multiplier = 1.0f;

        switch (loadout) {
            case WARRIOR:
                // -10% damage taken from melee attacks
                if (source.getAttacker() instanceof LivingEntity) {
                    // Direct damage (not projectile, not indirect)
                    if (source.getSource() != null && source.getSource().equals(source.getAttacker())) {
                        multiplier = 0.90f;
                    }
                }
                break;

            case WAVE_SURVIVOR:
                // +20% resistance during waves (-20% damage taken)
                if (isPlayerInWave(defender)) {
                    multiplier = 0.80f;
                }
                break;

            case SPEEDRUNNER:
                // +30% damage taken (downside)
                multiplier = 1.30f;
                break;

            default:
                break;
        }

        return multiplier;
    }

    /**
     * Gets the mining speed multiplier for a player.
     * Called from block breaking mixins.
     *
     * @param player The mining player
     * @param stack The tool being used
     * @return Modified mining speed multiplier (1.0 = no change, 1.2 = +20%, etc.)
     */
    public static float getMiningSpeedMultiplier(ServerPlayerEntity player, ItemStack stack) {
        StarterLoadout loadout = getActiveLoadout(player);
        if (loadout == null) return 1.0f;

        float multiplier = 1.0f;

        switch (loadout) {
            case SURVIVOR:
                // +20% mining speed
                multiplier = 1.20f;
                break;

            case OUTPOST_BUILDER:
                // +30% building/mining speed
                multiplier = 1.30f;
                break;

            default:
                break;
        }

        return multiplier;
    }

    /**
     * Gets additional reach distance for a player.
     * Called from reach check mixins.
     *
     * @param player The player
     * @return Additional reach in blocks (0.0 = no change, 1.0 = +1 block, etc.)
     */
    public static double getAdditionalReach(ServerPlayerEntity player) {
        StarterLoadout loadout = getActiveLoadout(player);
        if (loadout == null) return 0.0;

        switch (loadout) {
            case DEEP_EXPLORER:
                // +1 block reach distance
                return 1.0;

            case OUTPOST_BUILDER:
                // +20% block placement range (roughly +1 block)
                return 1.0;

            default:
                return 0.0;
        }
    }

    /**
     * Gets the durability multiplier for tool/armor damage.
     * Called from item damage mixins.
     *
     * @param player The player
     * @param stack The item being damaged
     * @return Modified durability multiplier (1.0 = normal, 0.5 = half damage, etc.)
     */
    public static float getDurabilityMultiplier(ServerPlayerEntity player, ItemStack stack) {
        StarterLoadout loadout = getActiveLoadout(player);
        if (loadout == null) return 1.0f;

        switch (loadout) {
            case SURVIVOR:
                // +10% durability on tools (10% less damage)
                if (stack.isDamageable()) {
                    return 0.90f;
                }
                break;

            case DEEP_EXPLORER:
                // +30% elytra durability
                if (stack.getItem().toString().contains("elytra")) {
                    return 0.70f;
                }
                break;

            case OUTPOST_BUILDER:
                // -50% durability loss on tools
                if (stack.isDamageable()) {
                    return 0.50f;
                }
                break;

            default:
                break;
        }

        return 1.0f;
    }

    /**
     * Gets the projectile damage multiplier for arrows fired by a player.
     * Called from projectile creation mixins.
     *
     * @param shooter The player shooting
     * @return Modified projectile damage multiplier (1.0 = no change, 1.15 = +15%, etc.)
     */
    public static float getProjectileDamageMultiplier(ServerPlayerEntity shooter) {
        StarterLoadout loadout = getActiveLoadout(shooter);
        if (loadout == null) return 1.0f;

        switch (loadout) {
            case RANGER:
                // +15% bow damage
                return 1.15f;

            default:
                return 1.0f;
        }
    }

    /**
     * Checks if the player should have life steal effect.
     * Called from damage dealt mixins.
     *
     * @param attacker The attacking player
     * @param damageDealt The damage that was dealt
     * @return Amount of health to restore (0.0 = no life steal)
     */
    public static float getLifeStealAmount(ServerPlayerEntity attacker, float damageDealt) {
        StarterLoadout loadout = getActiveLoadout(attacker);
        if (loadout == null) return 0.0f;

        switch (loadout) {
            case CURSED_BERSERKER:
                // 5% life steal
                return damageDealt * 0.05f;

            default:
                return 0.0f;
        }
    }

    /**
     * Gets the hunger consumption multiplier.
     * Called from food exhaustion mixins.
     *
     * @param player The player
     * @return Modified hunger multiplier (1.0 = normal, 0.9 = -10% hunger, etc.)
     */
    public static float getHungerMultiplier(ServerPlayerEntity player) {
        StarterLoadout loadout = getActiveLoadout(player);
        if (loadout == null) return 1.0f;

        switch (loadout) {
            case SURVIVOR:
                // -10% hunger consumption
                return 0.90f;

            default:
                return 1.0f;
        }
    }

    /**
     * Gets the fall damage multiplier.
     * Called from fall damage mixins.
     *
     * @param player The player
     * @return Modified fall damage multiplier (1.0 = normal, 0.8 = -20%, etc.)
     */
    public static float getFallDamageMultiplier(ServerPlayerEntity player) {
        StarterLoadout loadout = getActiveLoadout(player);
        if (loadout == null) return 1.0f;

        switch (loadout) {
            case SPEEDRUNNER:
                // -20% fall damage
                return 0.80f;

            default:
                return 1.0f;
        }
    }

    // ============== HELPER METHODS ==============

    /**
     * Gets the active loadout for a player.
     */
    private static StarterLoadout getActiveLoadout(ServerPlayerEntity player) {
        BenefactorData data = GoingTheDistance.getBenefactorManager()
            .getOrCreateData(player.getUuid());
        String loadoutName = data.getChosenLoadout();

        if (loadoutName == null || loadoutName.isEmpty()) {
            return null;
        }

        try {
            return StarterLoadout.valueOf(loadoutName);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * Checks if a player is using a melee weapon (sword, axe).
     */
    private static boolean isUsingMeleeWeapon(PlayerEntity player) {
        ItemStack mainHand = player.getMainHandStack();
        if (mainHand.isEmpty()) return false;

        String itemName = mainHand.getItem().toString();
        return itemName.contains("sword") || itemName.contains("axe");
    }

    /**
     * Checks if an entity is a champion.
     */
    private static boolean isChampion(LivingEntity entity) {
        // Check for champion marker (set by ChampionManager)
        return entity.getCustomName() != null &&
               entity.getCustomName().getString().contains("Champion");
    }

    /**
     * Checks if a player is currently in an active wave.
     */
    private static boolean isPlayerInWave(ServerPlayerEntity player) {
        // Check with WaveManager if player has active wave
        if (GoingTheDistance.getWaveManager() == null) {
            return false;
        }

        var waveData = GoingTheDistance.getWaveManager().getPlayerData(player.getUuid());
        if (waveData == null) {
            return false;
        }

        // Player is in wave if there are mobs remaining
        return waveData.getMobsRemaining() > 0;
    }
}
