package net.joellithgow.distance.merchants;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/**
 * Creates custom merchant items: Warding Totem and Survivor's Compass.
 * These items have special effects and use data components for storage.
 */
public class MerchantItems {

    /**
     * Creates a Warding Totem item.
     * Right-click to create a 40-block radius zone that reduces mob spawns by 80% for 5 minutes.
     */
    public static ItemStack createWardingTotem() {
        ItemStack stack = new ItemStack(Items.TOTEM_OF_UNDYING);

        // Set custom name
        stack.set(DataComponentTypes.CUSTOM_NAME,
            Text.literal("Warding Totem").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD));

        // Add enchantment glint
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);

        // Add lore
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal("Right-click to activate").formatted(Formatting.GRAY, Formatting.ITALIC));
        lore.add(Text.literal(""));
        lore.add(Text.literal("Creates a protective zone").formatted(Formatting.BLUE));
        lore.add(Text.literal("Radius: 40 blocks").formatted(Formatting.BLUE));
        lore.add(Text.literal("Duration: 5 minutes").formatted(Formatting.BLUE));
        lore.add(Text.literal("Effect: -80% mob spawns").formatted(Formatting.BLUE));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));

        // Add custom NBT for identification
        NbtCompound nbt = new NbtCompound();
        nbt.putString("MerchantItem", "WardingTotem");
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        return stack;
    }

    /**
     * Creates a Survivor's Compass item.
     * Always points to the nearest Safe Haven structure.
     */
    public static ItemStack createSurvivorsCompass() {
        ItemStack stack = new ItemStack(Items.RECOVERY_COMPASS);

        // Set custom name
        stack.set(DataComponentTypes.CUSTOM_NAME,
            Text.literal("Survivor's Compass").formatted(Formatting.AQUA, Formatting.BOLD));

        // Add enchantment glint
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);

        // Add lore
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal("Points to nearest Safe Haven").formatted(Formatting.GRAY, Formatting.ITALIC));
        lore.add(Text.literal(""));
        lore.add(Text.literal("Works in all dimensions").formatted(Formatting.BLUE));
        lore.add(Text.literal("Updates in real-time").formatted(Formatting.BLUE));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));

        // Add custom NBT for identification
        NbtCompound nbt = new NbtCompound();
        nbt.putString("MerchantItem", "SurvivorsCompass");
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        return stack;
    }

    /**
     * Creates a Distance Lore Book item (sold by Cartographer).
     * Written book describing the corruption's origin.
     */
    public static ItemStack createDistanceLoreBook() {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);

        // Set custom name
        stack.set(DataComponentTypes.CUSTOM_NAME,
            Text.literal("The Corruption Chronicles").formatted(Formatting.DARK_PURPLE, Formatting.BOLD));

        // Add enchantment glint
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);

        // Add lore
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal("An ancient tome of forgotten knowledge").formatted(Formatting.GRAY, Formatting.ITALIC));
        lore.add(Text.literal(""));
        lore.add(Text.literal("\"The farther from the center,").formatted(Formatting.DARK_GRAY));
        lore.add(Text.literal("the deeper the corruption grows...\"").formatted(Formatting.DARK_GRAY));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));

        // Add custom NBT for identification
        NbtCompound nbt = new NbtCompound();
        nbt.putString("MerchantItem", "DistanceLoreBook");
        nbt.putString("BookContent", createLoreBookContent());
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        return stack;
    }

    /**
     * Generates the lore book content.
     */
    private static String createLoreBookContent() {
        return "The Origin of the Corruption\n\n" +
               "Long ago, this world was whole. But something changed at its very center.\n\n" +
               "The Heart—they called it—pulsed with unnatural energy. A beacon of safety. " +
               "A sanctuary from the darkness that consumed everything beyond.\n\n" +
               "The farther from the Heart, the stronger the corruption grows. " +
               "Monsters become twisted, reality itself warps and bends.\n\n" +
               "Few have traveled beyond 8000 blocks and returned. " +
               "They speak of Titans—ancient guardians corrupted by the void.\n\n" +
               "Safe Havens exist as pockets of resistance, but they are fleeting. " +
               "Temporary respites in an endless storm.\n\n" +
               "You, traveler, are going the distance. " +
               "But remember: the farther you go, the less human you may return.";
    }

    /**
     * Checks if an item stack is a Warding Totem.
     */
    public static boolean isWardingTotem(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        NbtCompound nbt = customData.copyNbt();
        return "WardingTotem".equals(nbt.getString("MerchantItem"));
    }

    /**
     * Checks if an item stack is a Survivor's Compass.
     */
    public static boolean isSurvivorsCompass(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        NbtCompound nbt = customData.copyNbt();
        return "SurvivorsCompass".equals(nbt.getString("MerchantItem"));
    }

    /**
     * Checks if an item stack is a Distance Lore Book.
     */
    public static boolean isDistanceLoreBook(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        NbtCompound nbt = customData.copyNbt();
        return "DistanceLoreBook".equals(nbt.getString("MerchantItem"));
    }

    /**
     * Creates a Survivor's Token item.
     * One-time emergency healing item awarded for successful retreat achievement.
     * Right-click when below 50% health to fully heal + gain temporary buffs.
     */
    public static ItemStack createSurvivorsToken() {
        ItemStack stack = new ItemStack(Items.GOLDEN_APPLE);

        // Set custom name
        stack.set(DataComponentTypes.CUSTOM_NAME,
            Text.literal("Survivor's Token").formatted(Formatting.GOLD, Formatting.BOLD));

        // Add enchantment glint
        stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);

        // Add lore
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal("Right-click when below 50% health").formatted(Formatting.GRAY, Formatting.ITALIC));
        lore.add(Text.literal(""));
        lore.add(Text.literal("Emergency Healing:").formatted(Formatting.YELLOW));
        lore.add(Text.literal("• Full health restoration").formatted(Formatting.GREEN));
        lore.add(Text.literal("• Regeneration II (10s)").formatted(Formatting.GREEN));
        lore.add(Text.literal("• Absorption II (20s)").formatted(Formatting.GREEN));
        lore.add(Text.literal(""));
        lore.add(Text.literal("⚠ ONE TIME USE ONLY").formatted(Formatting.RED, Formatting.BOLD));
        lore.add(Text.literal(""));
        lore.add(Text.literal("Earned by surviving a desperate").formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
        lore.add(Text.literal("retreat from the deep wastes.").formatted(Formatting.DARK_GRAY, Formatting.ITALIC));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));

        // Add custom NBT for identification
        NbtCompound nbt = new NbtCompound();
        nbt.putString("MerchantItem", "SurvivorsToken");
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        return stack;
    }

    /**
     * Checks if an item stack is a Survivor's Token.
     */
    public static boolean isSurvivorsToken(ItemStack stack) {
        NbtComponent customData = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        NbtCompound nbt = customData.copyNbt();
        return "SurvivorsToken".equals(nbt.getString("MerchantItem"));
    }
}
