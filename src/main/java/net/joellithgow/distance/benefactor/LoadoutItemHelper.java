package net.joellithgow.distance.benefactor;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.util.math.random.Random;

import java.util.List;
import java.util.Optional;

/**
 * Utility class for creating enchanted items and potions for starter loadouts.
 * Handles the complexity of Minecraft 1.21.4's component system.
 */
public class LoadoutItemHelper {

    /**
     * Creates an enchanted sword with specified enchantment level.
     * Uses vanilla enchanting to add appropriate enchantments.
     *
     * @param material Sword material (STONE, IRON, DIAMOND, etc.)
     * @param enchantLevel Enchantment level (15-30 recommended)
     * @param registryManager World's registry manager
     * @return Enchanted sword
     */
    public static ItemStack createEnchantedSword(ItemStack sword, int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        Random random = Random.create();
        EnchantmentHelper.enchant(random, sword, enchantLevel, registryManager, Optional.empty());
        return sword;
    }

    /**
     * Creates an enchanted bow with specified power level.
     */
    public static ItemStack createEnchantedBow(int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        ItemStack bow = new ItemStack(Items.BOW);
        Random random = Random.create();
        EnchantmentHelper.enchant(random, bow, enchantLevel, registryManager, Optional.empty());
        return bow;
    }

    /**
     * Creates enchanted armor piece.
     */
    public static ItemStack createEnchantedArmor(ItemStack armor, int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        Random random = Random.create();
        EnchantmentHelper.enchant(random, armor, enchantLevel, registryManager, Optional.empty());
        return armor;
    }

    /**
     * Creates an enchanted tool (pickaxe, axe, shovel).
     */
    public static ItemStack createEnchantedTool(ItemStack tool, int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        Random random = Random.create();
        EnchantmentHelper.enchant(random, tool, enchantLevel, registryManager, Optional.empty());
        return tool;
    }

    /**
     * Creates an enchanted elytra.
     */
    public static ItemStack createEnchantedElytra(int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        Random random = Random.create();
        EnchantmentHelper.enchant(random, elytra, enchantLevel, registryManager, Optional.empty());
        return elytra;
    }

    /**
     * Creates an enchanted shield.
     */
    public static ItemStack createEnchantedShield(int enchantLevel, net.minecraft.registry.DynamicRegistryManager registryManager) {
        ItemStack shield = new ItemStack(Items.SHIELD);
        Random random = Random.create();
        EnchantmentHelper.enchant(random, shield, enchantLevel, registryManager, Optional.empty());
        return shield;
    }

    // ============== POTION CREATION ==============

    /**
     * Creates a Speed potion with custom duration and amplifier.
     *
     * @param durationSeconds Duration in seconds
     * @param amplifier Potion amplifier (0 = Speed I, 1 = Speed II, etc.)
     * @return Potion ItemStack
     */
    public static ItemStack createSpeedPotion(int durationSeconds, int amplifier) {
        return createPotion(StatusEffects.SPEED, durationSeconds, amplifier);
    }

    /**
     * Creates a Night Vision potion.
     */
    public static ItemStack createNightVisionPotion(int durationSeconds) {
        return createPotion(StatusEffects.NIGHT_VISION, durationSeconds, 0);
    }

    /**
     * Creates a Strength potion.
     */
    public static ItemStack createStrengthPotion(int durationSeconds, int amplifier) {
        return createPotion(StatusEffects.STRENGTH, durationSeconds, amplifier);
    }

    /**
     * Creates a Weakness potion (splash potion).
     */
    public static ItemStack createWeaknessPotion(int durationSeconds, int amplifier) {
        ItemStack potion = new ItemStack(Items.SPLASH_POTION);
        List<StatusEffectInstance> effects = List.of(
            new StatusEffectInstance(StatusEffects.WEAKNESS, durationSeconds * 20, amplifier, false, true, true)
        );
        potion.set(DataComponentTypes.POTION_CONTENTS,
            new PotionContentsComponent(Optional.empty(), Optional.empty(), effects, Optional.empty()));
        return potion;
    }

    /**
     * Creates a Resistance potion.
     */
    public static ItemStack createResistancePotion(int durationSeconds, int amplifier) {
        return createPotion(StatusEffects.RESISTANCE, durationSeconds, amplifier);
    }

    /**
     * Creates a Slowness potion (splash potion).
     */
    public static ItemStack createSlownessPotion(int durationSeconds, int amplifier) {
        ItemStack potion = new ItemStack(Items.SPLASH_POTION);
        List<StatusEffectInstance> effects = List.of(
            new StatusEffectInstance(StatusEffects.SLOWNESS, durationSeconds * 20, amplifier, false, true, true)
        );
        potion.set(DataComponentTypes.POTION_CONTENTS,
            new PotionContentsComponent(Optional.empty(), Optional.empty(), effects, Optional.empty()));
        return potion;
    }

    /**
     * Creates an Invisibility potion.
     */
    public static ItemStack createInvisibilityPotion(int durationSeconds) {
        return createPotion(StatusEffects.INVISIBILITY, durationSeconds, 0);
    }

    /**
     * Creates an Absorption potion.
     */
    public static ItemStack createAbsorptionPotion(int durationSeconds, int amplifier) {
        return createPotion(StatusEffects.ABSORPTION, durationSeconds, amplifier);
    }

    /**
     * Helper method to create a standard drinkable potion with one effect.
     */
    private static ItemStack createPotion(net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.effect.StatusEffect> effect,
                                          int durationSeconds, int amplifier) {
        ItemStack potion = new ItemStack(Items.POTION);
        List<StatusEffectInstance> effects = List.of(
            new StatusEffectInstance(effect, durationSeconds * 20, amplifier, false, true, true)
        );
        potion.set(DataComponentTypes.POTION_CONTENTS,
            new PotionContentsComponent(Optional.empty(), Optional.empty(), effects, Optional.empty()));
        return potion;
    }

    /**
     * Creates firework rockets with specified flight duration.
     *
     * @param count Number of rockets
     * @param flightDuration Flight duration (1-3)
     * @return Stack of firework rockets
     */
    public static ItemStack createFireworkRockets(int count, int flightDuration) {
        // For now, return basic firework rockets
        // TODO: Add proper firework data component if needed
        return new ItemStack(Items.FIREWORK_ROCKET, count);
    }

    /**
     * Creates spectral arrows (glowing effect on hit).
     */
    public static ItemStack createSpectralArrows(int count) {
        return new ItemStack(Items.SPECTRAL_ARROW, count);
    }
}
