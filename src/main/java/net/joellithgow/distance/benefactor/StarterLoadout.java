package net.joellithgow.distance.benefactor;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;

/**
 * Defines the three starter weapon loadouts offered by The Benefactor.
 *
 * Each loadout represents a different playstyle to help players survive
 * the early game in the distance-based difficulty world.
 */
public enum StarterLoadout {
    WARRIOR(
        "Warrior's Path",
        Formatting.RED,
        "A stalwart defender's kit for those who face danger head-on.",
        new String[] {
            "§7• Stone Sword",
            "§7• Wooden Shield",
            "§7• 8 Bread",
            "§7• 16 Torches"
        },
        0.0 // Always available
    ),

    RANGER(
        "Ranger's Path",
        Formatting.GREEN,
        "A marksman's tools for those who strike from afar.",
        new String[] {
            "§7• Bow",
            "§7• 64 Arrows",
            "§7• 8 Cooked Beef",
            "§7• 16 Torches"
        },
        0.0 // Always available
    ),

    SURVIVOR(
        "Survivor's Path",
        Formatting.YELLOW,
        "A balanced kit for the resourceful traveler.",
        new String[] {
            "§7• Stone Axe",
            "§7• 32 Oak Planks",
            "§7• 16 Bread",
            "§7• 32 Torches"
        },
        0.0 // Always available
    ),

    CHAMPION_HUNTER(
        "Champion Hunter",
        Formatting.GOLD,
        "Elite gear for those who hunt the strongest foes.",
        new String[] {
            "§7• Diamond Sword (Sharpness II)",
            "§7• Full Iron Armor",
            "§7• 4 Golden Apples",
            "§7• 2 Weakness Potions"
        },
        3000.0 // Unlocks at 3000 blocks
    ),

    WAVE_SURVIVOR(
        "Wave Survivor",
        Formatting.AQUA,
        "Defensive arsenal for weathering the storm.",
        new String[] {
            "§7• Iron Sword",
            "§7• Shield",
            "§7• Full Iron Armor",
            "§7• 32 Cooked Beef",
            "§7• Bed"
        },
        3000.0 // Unlocks at 3000 blocks
    ),

    DEEP_EXPLORER(
        "Deep Explorer",
        Formatting.LIGHT_PURPLE,
        "Tools of the void-walker, for those who dare venture beyond.",
        new String[] {
            "§7• Elytra",
            "§7• 32 Firework Rockets",
            "§7• Iron Pickaxe",
            "§7• 64 Building Blocks",
            "§7• 4 Ender Pearls"
        },
        5000.0 // Unlocks at 5000 blocks
    ),

    ARTIFACT_SEEKER(
        "Artifact Seeker",
        Formatting.DARK_PURPLE,
        "Mystical tools for treasure hunters.",
        new String[] {
            "§7• Compass",
            "§7• 2 Speed Potions (3:00)",
            "§7• 2 Night Vision Potions (8:00)",
            "§7• 8 Ender Pearls",
            "§7• 16 Bread"
        },
        1000.0 // Unlocks at 1000 blocks
    ),

    CURSED_BERSERKER(
        "Cursed Berserker",
        Formatting.DARK_RED,
        "§c§lWARNING: §7Immense power, but at a terrible cost...",
        new String[] {
            "§7• Diamond Axe (Sharpness III)",
            "§7• Strength Potion II (1:30)",
            "§c• CURSE: -20% Max Health (10 min)",
            "§c• CURSE: Hunger III (10 min)"
        },
        0.0 // Always available (cursed)
    ),

    SPEEDRUNNER(
        "Speedrunner",
        Formatting.WHITE,
        "Minimal gear, maximum mobility. For the skilled.",
        new String[] {
            "§7• Stone Sword",
            "§7• Stone Pickaxe",
            "§7• 16 Bread",
            "§a• BONUS: Speed II (Permanent)",
            "§a• BONUS: Jump Boost (Permanent)"
        },
        0.0 // Always available
    ),

    OUTPOST_BUILDER(
        "Outpost Builder",
        Formatting.BLUE,
        "Everything needed to establish your foothold.",
        new String[] {
            "§7• Iron Pickaxe",
            "§7• Iron Axe",
            "§7• 64 Stone Bricks",
            "§7• 32 Oak Planks",
            "§7• Crafting Table",
            "§7• Furnace"
        },
        2000.0 // Unlocks at 2000 blocks
    );

    private final String displayName;
    private final Formatting color;
    private final String description;
    private final String[] itemList;
    private final double unlockDistance; // Distance required to unlock (0 = always available)

    StarterLoadout(String displayName, Formatting color, String description, String[] itemList, double unlockDistance) {
        this.displayName = displayName;
        this.color = color;
        this.description = description;
        this.itemList = itemList;
        this.unlockDistance = unlockDistance;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Formatting getColor() {
        return color;
    }

    public String getDescription() {
        return description;
    }

    public double getUnlockDistance() {
        return unlockDistance;
    }

    public boolean isAlwaysAvailable() {
        return unlockDistance <= 0;
    }

    /**
     * Gets the formatted display name with color.
     */
    public Text getFormattedName() {
        return Text.literal(displayName).formatted(color, Formatting.BOLD);
    }

    /**
     * Creates the lore text for the trade offer.
     */
    public List<Text> getLore() {
        List<Text> lore = new ArrayList<>();
        lore.add(Text.literal(description).formatted(Formatting.ITALIC, Formatting.GRAY));
        lore.add(Text.literal("")); // Empty line
        lore.add(Text.literal("Contains:").formatted(Formatting.GOLD));
        for (String item : itemList) {
            lore.add(Text.literal(item));
        }
        return lore;
    }

    /**
     * Gets all items in this loadout as ItemStacks.
     * Note: Enchantments will be added when granted to player (requires RegistryManager).
     */
    public List<ItemStack> getItems() {
        List<ItemStack> items = new ArrayList<>();

        switch (this) {
            case WARRIOR:
                // Iron Sword (will be enchanted on grant)
                items.add(new ItemStack(Items.IRON_SWORD));
                // Shield (will be enchanted on grant)
                items.add(new ItemStack(Items.SHIELD));
                // Resistance Potion
                items.add(LoadoutItemHelper.createResistancePotion(180, 0)); // 3 minutes, Resistance I
                // Basic armor
                items.add(new ItemStack(Items.LEATHER_HELMET));
                items.add(new ItemStack(Items.LEATHER_CHESTPLATE));
                // Food
                items.add(new ItemStack(Items.BREAD, 16));
                items.add(new ItemStack(Items.COOKED_PORKCHOP, 8));
                items.add(new ItemStack(Items.TORCH, 16));
                break;

            case RANGER:
                // Bow (will be enchanted on grant)
                items.add(new ItemStack(Items.BOW));
                // Arrows
                items.add(new ItemStack(Items.ARROW, 96));
                items.add(LoadoutItemHelper.createSpectralArrows(8));
                // Leather armor for mobility
                items.add(new ItemStack(Items.LEATHER_HELMET));
                items.add(new ItemStack(Items.LEATHER_CHESTPLATE));
                items.add(new ItemStack(Items.LEATHER_LEGGINGS));
                items.add(new ItemStack(Items.LEATHER_BOOTS));
                // Slowness potions for crowd control
                items.add(LoadoutItemHelper.createSlownessPotion(45, 1)); // 45 seconds, Slowness II
                items.add(LoadoutItemHelper.createSlownessPotion(45, 1));
                // Food
                items.add(new ItemStack(Items.COOKED_BEEF, 12));
                items.add(new ItemStack(Items.TORCH, 16));
                break;

            case SURVIVOR:
                // Tools (will be enchanted on grant)
                items.add(new ItemStack(Items.IRON_AXE));
                items.add(new ItemStack(Items.STONE_PICKAXE));
                // Building materials
                items.add(new ItemStack(Items.OAK_PLANKS, 64));
                items.add(new ItemStack(Items.COBBLESTONE, 32));
                // Utility
                items.add(new ItemStack(Items.WATER_BUCKET));
                items.add(new ItemStack(Items.TORCH, 48));
                // Food
                items.add(new ItemStack(Items.BREAD, 24));
                break;

            case CHAMPION_HUNTER:
                // Diamond sword (will be enchanted with Sharpness III + Smite II on grant)
                items.add(new ItemStack(Items.DIAMOND_SWORD));
                // Shield (will be enchanted on grant)
                items.add(new ItemStack(Items.SHIELD));
                // Iron armor (will be enchanted with Protection II + Unbreaking I on grant)
                items.add(new ItemStack(Items.IRON_HELMET));
                items.add(new ItemStack(Items.IRON_CHESTPLATE));
                items.add(new ItemStack(Items.IRON_LEGGINGS));
                items.add(new ItemStack(Items.IRON_BOOTS));
                // Golden apples
                items.add(new ItemStack(Items.GOLDEN_APPLE, 4));
                items.add(new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
                // Potions
                items.add(LoadoutItemHelper.createWeaknessPotion(90, 1)); // 1:30, Weakness II
                items.add(LoadoutItemHelper.createWeaknessPotion(90, 1));
                items.add(LoadoutItemHelper.createWeaknessPotion(90, 1));
                items.add(LoadoutItemHelper.createStrengthPotion(180, 0)); // 3:00, Strength I
                items.add(LoadoutItemHelper.createStrengthPotion(180, 0));
                break;

            case WAVE_SURVIVOR:
                // Iron Sword (will be enchanted with Sharpness I + Knockback I on grant)
                items.add(new ItemStack(Items.IRON_SWORD));
                // Shield (will be enchanted with Unbreaking III on grant)
                items.add(new ItemStack(Items.SHIELD));
                // Iron armor (will be enchanted with Protection II + Unbreaking II on grant)
                items.add(new ItemStack(Items.IRON_HELMET));
                items.add(new ItemStack(Items.IRON_CHESTPLATE));
                items.add(new ItemStack(Items.IRON_LEGGINGS));
                items.add(new ItemStack(Items.IRON_BOOTS));
                // Potions
                items.add(LoadoutItemHelper.createResistancePotion(180, 0)); // 3:00, Resistance I
                items.add(LoadoutItemHelper.createResistancePotion(180, 0));
                // Food
                items.add(new ItemStack(Items.COOKED_BEEF, 48));
                // Respawn point
                items.add(new ItemStack(Items.RED_BED));
                items.add(new ItemStack(Items.WHITE_WOOL, 16));
                break;

            case DEEP_EXPLORER:
                // Elytra (will be enchanted with Unbreaking II + Mending on grant)
                items.add(new ItemStack(Items.ELYTRA));
                // Firework rockets
                items.add(LoadoutItemHelper.createFireworkRockets(64, 2));
                // Iron pickaxe (will be enchanted on grant)
                items.add(new ItemStack(Items.IRON_PICKAXE));
                // Boots (will be enchanted with Feather Falling IV on grant)
                items.add(new ItemStack(Items.IRON_BOOTS));
                // Building blocks
                items.add(new ItemStack(Items.COBBLESTONE, 64));
                items.add(new ItemStack(Items.STONE, 64));
                // Ender pearls
                items.add(new ItemStack(Items.ENDER_PEARL, 12));
                // Utility
                items.add(new ItemStack(Items.WATER_BUCKET));
                items.add(new ItemStack(Items.LAVA_BUCKET));
                break;

            case ARTIFACT_SEEKER:
                // Compass (custom artifact tracking added via passive bonus)
                items.add(new ItemStack(Items.COMPASS));
                // Speed potions
                items.add(LoadoutItemHelper.createSpeedPotion(180, 1)); // 3:00, Speed II
                items.add(LoadoutItemHelper.createSpeedPotion(180, 1));
                items.add(LoadoutItemHelper.createSpeedPotion(180, 1));
                // Night Vision potions
                items.add(LoadoutItemHelper.createNightVisionPotion(480)); // 8:00
                items.add(LoadoutItemHelper.createNightVisionPotion(480));
                items.add(LoadoutItemHelper.createNightVisionPotion(480));
                // Invisibility potions
                items.add(LoadoutItemHelper.createInvisibilityPotion(180)); // 3:00
                items.add(LoadoutItemHelper.createInvisibilityPotion(180));
                // Ender pearls
                items.add(new ItemStack(Items.ENDER_PEARL, 16));
                // Gold for trading
                items.add(new ItemStack(Items.GOLD_INGOT, 32));
                // Food
                items.add(new ItemStack(Items.BREAD, 24));
                break;

            case CURSED_BERSERKER:
                // Diamond axe (will be enchanted with Sharpness IV + Sweeping Edge II on grant)
                items.add(new ItemStack(Items.DIAMOND_AXE));
                // Strength potions
                items.add(LoadoutItemHelper.createStrengthPotion(90, 2)); // 1:30, Strength III
                items.add(LoadoutItemHelper.createStrengthPotion(90, 2));
                // Absorption potion for burst survival
                items.add(LoadoutItemHelper.createAbsorptionPotion(120, 2)); // 2:00, Absorption III
                // NO ARMOR (enforced via restriction)
                // Golden apples to compensate for curse
                items.add(new ItemStack(Items.GOLDEN_APPLE, 16));
                // Note: -40% Max Health + Hunger IV curses applied when loadout is granted
                break;

            case SPEEDRUNNER:
                // Basic tools (will be enchanted on grant)
                items.add(new ItemStack(Items.STONE_SWORD));
                items.add(new ItemStack(Items.STONE_PICKAXE));
                items.add(new ItemStack(Items.STONE_AXE));
                // Food
                items.add(new ItemStack(Items.BREAD, 24));
                // NO ARMOR ALLOWED (enforced via restriction)
                // Note: Permanent Speed III + Jump Boost II + Feather Falling effect applied on grant
                // Note: 30% increased damage taken debuff applied
                break;

            case OUTPOST_BUILDER:
                // Tools (will be enchanted with Efficiency II + Unbreaking II on grant)
                items.add(new ItemStack(Items.IRON_PICKAXE));
                items.add(new ItemStack(Items.IRON_AXE));
                items.add(new ItemStack(Items.IRON_SHOVEL));
                // Building materials
                items.add(new ItemStack(Items.STONE_BRICKS, 128));
                items.add(new ItemStack(Items.OAK_PLANKS, 64));
                // Utility blocks
                items.add(new ItemStack(Items.CRAFTING_TABLE));
                items.add(new ItemStack(Items.FURNACE));
                items.add(new ItemStack(Items.TORCH, 64));
                // Resources
                items.add(new ItemStack(Items.IRON_INGOT, 32));
                // Food
                items.add(new ItemStack(Items.BREAD, 32));
                break;
        }

        return items;
    }

    /**
     * Creates a bundle item representing this loadout for the trade offer.
     * Returns a paper item with the loadout description.
     */
    public ItemStack createTradeDisplayItem() {
        // Use paper item with custom name (Minecraft 1.21.4 component system)
        ItemStack paper = new ItemStack(Items.PAPER);
        paper.set(DataComponentTypes.CUSTOM_NAME, getFormattedName());

        return paper;
    }
}
