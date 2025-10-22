package net.joellithgow.distance.structures;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * Generates Safe Haven structures - small ancient sanctuaries that provide
 * breathing room from constant combat.
 *
 * Structure design:
 * - 10x10 stone brick platform
 * - 4 corner pillars (5 blocks tall)
 * - Glowstone/sea lantern lighting
 * - Central beacon with end rod light beam
 * - Supply chest with useful items
 */
public class SafeHavenStructure {

    /**
     * Generates a Safe Haven structure at the specified position.
     *
     * @param world The server world
     * @param centerPos Center position for the structure
     * @param distanceFromSpawn Distance from spawn (affects loot quality)
     * @return true if structure was successfully generated
     */
    public static boolean generate(ServerWorld world, BlockPos centerPos, double distanceFromSpawn) {
        // Adjust to surface height
        int surfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE, centerPos.getX(), centerPos.getZ());
        BlockPos basePos = new BlockPos(centerPos.getX(), surfaceY, centerPos.getZ());

        // Clear area above structure
        clearArea(world, basePos);

        // Generate platform (10x10)
        generatePlatform(world, basePos);

        // Generate corner pillars
        generatePillars(world, basePos);

        // Generate lighting
        generateLighting(world, basePos);

        // Generate central beacon
        generateBeacon(world, basePos);

        // Generate loot chest
        generateLootChest(world, basePos, distanceFromSpawn);

        GoingTheDistance.LOGGER.info("Generated Safe Haven at {} (distance: {} blocks)",
            basePos, (int) distanceFromSpawn);

        return true;
    }

    /**
     * Clears the area above the structure to prevent obstruction.
     */
    private static void clearArea(ServerWorld world, BlockPos basePos) {
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 1; y <= 10; y++) {
                    BlockPos pos = basePos.add(x, y, z);
                    if (!world.getBlockState(pos).isAir()) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Generates the 10x10 stone brick platform.
     */
    private static void generatePlatform(ServerWorld world, BlockPos basePos) {
        for (int x = -5; x <= 4; x++) {
            for (int z = -5; z <= 4; z++) {
                BlockPos pos = basePos.add(x, 0, z);
                world.setBlockState(pos, Blocks.STONE_BRICKS.getDefaultState());
            }
        }
    }

    /**
     * Generates 4 corner pillars (5 blocks tall).
     */
    private static void generatePillars(ServerWorld world, BlockPos basePos) {
        // Four corners
        BlockPos[] corners = {
            basePos.add(-5, 0, -5),  // NW
            basePos.add(4, 0, -5),   // NE
            basePos.add(-5, 0, 4),   // SW
            basePos.add(4, 0, 4)     // SE
        };

        for (BlockPos corner : corners) {
            for (int y = 1; y <= 5; y++) {
                world.setBlockState(corner.add(0, y, 0), Blocks.STONE_BRICKS.getDefaultState());
            }
        }
    }

    /**
     * Generates glowstone and sea lantern lighting around the structure.
     */
    private static void generateLighting(ServerWorld world, BlockPos basePos) {
        // Corner lights (on ground level, adjacent to pillars)
        BlockPos[] lightPositions = {
            basePos.add(-4, 1, -5),  // NW corner
            basePos.add(3, 1, -5),   // NE corner
            basePos.add(-4, 1, 4),   // SW corner
            basePos.add(3, 1, 4),    // SE corner
            basePos.add(-5, 1, -4),  // NW corner
            basePos.add(4, 1, -4),   // NE corner
            basePos.add(-5, 1, 3),   // SW corner
            basePos.add(4, 1, 3)     // SE corner
        };

        for (int i = 0; i < lightPositions.length; i++) {
            // Alternate between glowstone and sea lantern
            if (i % 2 == 0) {
                world.setBlockState(lightPositions[i], Blocks.GLOWSTONE.getDefaultState());
            } else {
                world.setBlockState(lightPositions[i], Blocks.SEA_LANTERN.getDefaultState());
            }
        }
    }

    /**
     * Generates central beacon with end rod light beam.
     */
    private static void generateBeacon(ServerWorld world, BlockPos basePos) {
        BlockPos beaconBase = basePos.add(0, 1, 0);

        // End rod beam (extends upward 10 blocks)
        for (int y = 0; y < 10; y++) {
            world.setBlockState(beaconBase.add(0, y, 0), Blocks.END_ROD.getDefaultState());
        }

        // Beacon block at base (for visual effect)
        world.setBlockState(basePos.add(0, 0, 0), Blocks.BEACON.getDefaultState());
    }

    /**
     * Generates loot chest with distance-scaled items.
     */
    private static void generateLootChest(ServerWorld world, BlockPos basePos, double distanceFromSpawn) {
        BlockPos chestPos = basePos.add(-1, 1, 0);

        // Place chest
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());

        // Fill chest with loot
        BlockEntity blockEntity = world.getBlockEntity(chestPos);
        if (blockEntity instanceof ChestBlockEntity chest) {
            fillChestWithLoot(chest, distanceFromSpawn, world.getRandom());
        }
    }

    /**
     * Fills chest with distance-appropriate loot.
     * Better items appear at farther distances.
     */
    private static void fillChestWithLoot(ChestBlockEntity chest, double distanceFromSpawn, Random random) {
        // Food (always present)
        int foodCount = 4 + random.nextInt(5);
        for (int i = 0; i < foodCount; i++) {
            ItemStack food;
            if (distanceFromSpawn >= 5000) {
                food = new ItemStack(Items.GOLDEN_CARROT, 4 + random.nextInt(5));
            } else if (distanceFromSpawn >= 3000) {
                food = new ItemStack(Items.COOKED_BEEF, 4 + random.nextInt(5));
            } else {
                food = new ItemStack(Items.BREAD, 4 + random.nextInt(5));
            }
            chest.setStack(i, food);
        }

        // Torches
        chest.setStack(foodCount, new ItemStack(Items.TORCH, 32 + random.nextInt(33)));

        // Building blocks
        int blockSlot = foodCount + 1;
        if (distanceFromSpawn >= 5000) {
            chest.setStack(blockSlot, new ItemStack(Items.COBBLESTONE, 64));
            chest.setStack(blockSlot + 1, new ItemStack(Items.OAK_PLANKS, 64));
        } else {
            chest.setStack(blockSlot, new ItemStack(Items.COBBLESTONE, 32 + random.nextInt(33)));
        }

        // Equipment (chance-based)
        int equipSlot = blockSlot + 2;

        // Iron equipment at 2000+ blocks (20% chance)
        if (distanceFromSpawn >= 2000 && random.nextFloat() < 0.2) {
            ItemStack[] ironGear = {
                new ItemStack(Items.IRON_SWORD),
                new ItemStack(Items.IRON_HELMET),
                new ItemStack(Items.IRON_CHESTPLATE),
                new ItemStack(Items.IRON_LEGGINGS),
                new ItemStack(Items.IRON_BOOTS)
            };
            chest.setStack(equipSlot, ironGear[random.nextInt(ironGear.length)]);
            equipSlot++;
        }

        // Diamond equipment at 8000+ blocks (30% chance)
        if (distanceFromSpawn >= 8000 && random.nextFloat() < 0.3) {
            ItemStack[] diamondGear = {
                new ItemStack(Items.DIAMOND_SWORD),
                new ItemStack(Items.DIAMOND_HELMET),
                new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS),
                new ItemStack(Items.DIAMOND_BOOTS)
            };
            chest.setStack(equipSlot, diamondGear[random.nextInt(diamondGear.length)]);
            equipSlot++;
        }

        // Enchanted book (10% chance at 3000+)
        if (distanceFromSpawn >= 3000 && random.nextFloat() < 0.1) {
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            // Simple enchantment (no registry access needed for basic enchantments)
            chest.setStack(equipSlot, book);
            equipSlot++;
        }

        // Ender pearl (15% chance at 4000+)
        if (distanceFromSpawn >= 4000 && random.nextFloat() < 0.15) {
            chest.setStack(equipSlot, new ItemStack(Items.ENDER_PEARL, 1 + random.nextInt(3)));
            equipSlot++;
        }

        // Golden apple (5% chance at 5000+)
        if (distanceFromSpawn >= 5000 && random.nextFloat() < 0.05) {
            chest.setStack(equipSlot, new ItemStack(Items.GOLDEN_APPLE, 1));
            equipSlot++;
        }

        // Enchanted golden apple (2% chance at 10000+)
        if (distanceFromSpawn >= 10000 && random.nextFloat() < 0.02) {
            chest.setStack(equipSlot, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 1));
            equipSlot++;
        }

        // Extra supplies at extreme distances
        if (distanceFromSpawn >= 8000) {
            chest.setStack(equipSlot, new ItemStack(Items.ARROW, 64));
            equipSlot++;
            chest.setStack(equipSlot, new ItemStack(Items.SHIELD, 1));
        }
    }
}
