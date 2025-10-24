package net.joellithgow.distance.benefactor;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Handles visual and audio feedback for loadout passive effects.
 * Provides subtle indicators when bonuses activate without cluttering the screen.
 */
public class LoadoutVisualEffects {

    /**
     * Shows visual feedback when a damage bonus activates.
     */
    public static void showDamageBonusActivated(ServerPlayerEntity player, StarterLoadout loadout, float multiplier) {
        if (multiplier <= 1.0f) return; // Only show for damage increases

        ServerWorld world = (ServerWorld) player.getWorld();

        // Spawn attack particles around player
        switch (loadout) {
            case WARRIOR:
                // Red particles for melee bonus
                spawnParticleRing(world, player, ParticleTypes.DAMAGE_INDICATOR, 5);
                break;

            case RANGER:
                // Green particles for ranged bonus
                spawnParticleRing(world, player, ParticleTypes.HAPPY_VILLAGER, 5);
                break;

            case CHAMPION_HUNTER:
                // Gold particles for champion bonus
                spawnParticleRing(world, player, ParticleTypes.ENCHANTED_HIT, 8);
                world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_CRIT,
                    SoundCategory.PLAYERS, 0.5f, 1.2f);
                break;

            case WAVE_SURVIVOR:
                // Blue particles for wave bonus
                spawnParticleRing(world, player, ParticleTypes.SOUL, 6);
                break;

            case CURSED_BERSERKER:
                // Dark red particles + sound for berserker rage
                spawnParticleRing(world, player, ParticleTypes.SOUL_FIRE_FLAME, 10);
                world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_WITHER_AMBIENT,
                    SoundCategory.PLAYERS, 0.3f, 1.5f);
                break;

            default:
                break;
        }
    }

    /**
     * Shows visual feedback when a defense bonus activates.
     */
    public static void showDefenseBonusActivated(ServerPlayerEntity player, StarterLoadout loadout, float multiplier) {
        if (multiplier >= 1.0f) return; // Only show for damage reduction

        ServerWorld world = (ServerWorld) player.getWorld();

        switch (loadout) {
            case WARRIOR:
                // Shield particles
                spawnParticleRing(world, player, ParticleTypes.ENCHANT, 6);
                break;

            case WAVE_SURVIVOR:
                // Strong shield particles during waves
                spawnParticleRing(world, player, ParticleTypes.ENCHANT, 10);
                world.playSound(null, player.getBlockPos(), SoundEvents.ITEM_SHIELD_BLOCK,
                    SoundCategory.PLAYERS, 0.4f, 1.0f);
                break;

            default:
                break;
        }
    }

    /**
     * Shows visual feedback when mining speed bonus is active.
     */
    public static void showMiningSpeedBonus(ServerPlayerEntity player, StarterLoadout loadout) {
        if (player.age % 20 != 0) return; // Only show every second

        ServerWorld world = (ServerWorld) player.getWorld();

        switch (loadout) {
            case SURVIVOR:
                // Subtle green particles
                if (player.getRandom().nextFloat() < 0.3f) {
                    spawnSingleParticle(world, player, ParticleTypes.COMPOSTER);
                }
                break;

            case OUTPOST_BUILDER:
                // More noticeable building particles
                if (player.getRandom().nextFloat() < 0.5f) {
                    spawnSingleParticle(world, player, ParticleTypes.HAPPY_VILLAGER);
                }
                break;

            default:
                break;
        }
    }

    /**
     * Shows life steal effect (healing particles).
     */
    public static void showLifeStealEffect(ServerPlayerEntity player, float healAmount) {
        if (healAmount <= 0) return;

        ServerWorld world = (ServerWorld) player.getWorld();

        // Red heart particles
        for (int i = 0; i < 3; i++) {
            world.spawnParticles(
                ParticleTypes.HEART,
                player.getX() + (player.getRandom().nextDouble() - 0.5) * 0.5,
                player.getY() + player.getRandom().nextDouble() * 1.5,
                player.getZ() + (player.getRandom().nextDouble() - 0.5) * 0.5,
                1,
                0, 0.1, 0,
                0.1
            );
        }

        // Subtle healing sound
        world.playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_BURP,
            SoundCategory.PLAYERS, 0.2f, 1.5f);
    }

    /**
     * Shows notification when loadout passive bonus first activates.
     * Only shown once per life to avoid spam.
     */
    public static void showLoadoutActivationMessage(ServerPlayerEntity player, StarterLoadout loadout) {
        Text message = getLoadoutBonusDescription(loadout);
        if (message != null) {
            player.sendMessage(
                Text.literal("✦ Loadout Bonus: ").formatted(Formatting.GOLD)
                    .append(message),
                true // Action bar
            );
        }
    }

    /**
     * Shows reach extension visual effect.
     */
    public static void showReachExtensionEffect(ServerPlayerEntity player) {
        if (player.age % 40 != 0) return; // Only show every 2 seconds

        ServerWorld world = (ServerWorld) player.getWorld();

        // Subtle portal particles at hand position
        if (player.getRandom().nextFloat() < 0.3f) {
            spawnSingleParticle(world, player, ParticleTypes.PORTAL);
        }
    }

    /**
     * Shows durability save effect (tool doesn't take damage).
     */
    public static void showDurabilitySaveEffect(ServerPlayerEntity player) {
        ServerWorld world = (ServerWorld) player.getWorld();

        // Quick enchantment glint
        spawnSingleParticle(world, player, ParticleTypes.ENCHANT);
    }

    /**
     * Shows speedrunner mobility effect (periodic visual for Speed/Jump).
     */
    public static void showSpeedrunnerEffect(ServerPlayerEntity player) {
        if (player.age % 10 != 0) return; // Every 0.5 seconds

        ServerWorld world = (ServerWorld) player.getWorld();

        if (player.getVelocity().lengthSquared() > 0.1) { // Only when moving
            // White particles trail
            world.spawnParticles(
                ParticleTypes.CLOUD,
                player.getX(),
                player.getY(),
                player.getZ(),
                1,
                0.2, 0, 0.2,
                0.01
            );
        }
    }

    // ============== HELPER METHODS ==============

    /**
     * Spawns a ring of particles around the player.
     */
    private static void spawnParticleRing(ServerWorld world, PlayerEntity player,
                                         net.minecraft.particle.ParticleEffect particle, int count) {
        double radius = 0.5;
        for (int i = 0; i < count; i++) {
            double angle = (2 * Math.PI * i) / count;
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            double y = player.getY() + 1.0;

            world.spawnParticles(
                particle,
                x, y, z,
                1,
                0, 0, 0,
                0.1
            );
        }
    }

    /**
     * Spawns a single particle near the player.
     */
    private static void spawnSingleParticle(ServerWorld world, PlayerEntity player,
                                           net.minecraft.particle.ParticleEffect particle) {
        world.spawnParticles(
            particle,
            player.getX() + (player.getRandom().nextDouble() - 0.5) * 0.5,
            player.getY() + player.getRandom().nextDouble() * 1.5,
            player.getZ() + (player.getRandom().nextDouble() - 0.5) * 0.5,
            1,
            0, 0.1, 0,
            0.1
        );
    }

    /**
     * Gets a description of the loadout's passive bonus.
     */
    private static Text getLoadoutBonusDescription(StarterLoadout loadout) {
        switch (loadout) {
            case WARRIOR:
                return Text.literal("+10% melee damage, -10% melee damage taken")
                    .formatted(Formatting.GREEN);

            case RANGER:
                return Text.literal("+15% bow damage")
                    .formatted(Formatting.GREEN);

            case SURVIVOR:
                return Text.literal("+20% mining speed, +10% tool durability, -10% hunger")
                    .formatted(Formatting.GREEN);

            case CHAMPION_HUNTER:
                return Text.literal("+25% damage to champions")
                    .formatted(Formatting.GOLD);

            case WAVE_SURVIVOR:
                return Text.literal("+15% damage & -20% damage taken during waves")
                    .formatted(Formatting.AQUA);

            case DEEP_EXPLORER:
                return Text.literal("+1 block reach, +30% elytra durability")
                    .formatted(Formatting.LIGHT_PURPLE);

            case ARTIFACT_SEEKER:
                return Text.literal("Enhanced artifact detection")
                    .formatted(Formatting.DARK_PURPLE);

            case CURSED_BERSERKER:
                return Text.literal("+50% damage below 50% HP, 5% life steal")
                    .formatted(Formatting.DARK_RED)
                    .append(Text.literal(" (CURSED)").formatted(Formatting.RED, Formatting.BOLD));

            case SPEEDRUNNER:
                return Text.literal("Permanent Speed III + Jump Boost II, -20% fall damage")
                    .formatted(Formatting.WHITE)
                    .append(Text.literal(" (+30% damage taken)").formatted(Formatting.RED));

            case OUTPOST_BUILDER:
                return Text.literal("+30% mining speed, +1 block reach, -50% tool wear")
                    .formatted(Formatting.BLUE);

            default:
                return null;
        }
    }

    /**
     * Shows a combat bonus reminder on the action bar.
     */
    public static void showCombatBonusReminder(ServerPlayerEntity player, String bonusText) {
        player.sendMessage(
            Text.literal("⚔ ").formatted(Formatting.GOLD)
                .append(Text.literal(bonusText).formatted(Formatting.YELLOW)),
            true // Action bar
        );
    }
}
