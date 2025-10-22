package net.joellithgow.distance.gauntlets;

import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Handles structure generation for gauntlet arenas.
 * Creates terrain platforms, decorative elements, and loot chests.
 */
public class GauntletStructure {

    /**
     * Generates the complete structure for a gauntlet arena.
     */
    public static void generate(ServerWorld world, GauntletType type, BlockPos centerPos) {
        switch (type) {
            case THE_APPROACH -> generateApproach(world, centerPos);
            case THE_CRUCIBLE -> generateCrucible(world, centerPos);
            case THE_GAUNTLET -> generateGauntletCorridor(world, centerPos);
            case THE_COLOSSEUM -> generateColosseum(world, centerPos);
            case THE_ABYSS -> generateAbyss(world, centerPos);
        }

        GoingTheDistance.LOGGER.info("Generated {} structure at {}", type.getDisplayName(), centerPos);
    }

    /**
     * The Approach: 30x30 stone brick platform with 4 obsidian pillars
     */
    private static void generateApproach(ServerWorld world, BlockPos centerPos) {
        int size = 30;
        int halfSize = size / 2;

        // Clear area above platform
        clearArea(world, centerPos.add(-halfSize, 0, -halfSize), size, size, 20);

        // Create stone brick platform
        for (int x = -halfSize; x <= halfSize; x++) {
            for (int z = -halfSize; z <= halfSize; z++) {
                BlockPos pos = centerPos.add(x, -1, z);
                world.setBlockState(pos, Blocks.STONE_BRICKS.getDefaultState());
            }
        }

        // 4 obsidian pillars at corners (10 blocks tall)
        int pillarOffset = halfSize - 2;
        BlockPos[] cornerOffsets = {
            new BlockPos(-pillarOffset, 0, -pillarOffset),
            new BlockPos(pillarOffset, 0, -pillarOffset),
            new BlockPos(-pillarOffset, 0, pillarOffset),
            new BlockPos(pillarOffset, 0, pillarOffset)
        };

        for (BlockPos offset : cornerOffsets) {
            for (int y = 0; y < 10; y++) {
                world.setBlockState(centerPos.add(offset).add(0, y, 0), Blocks.OBSIDIAN.getDefaultState());
            }
        }

        // Central loot chest (locked)
        BlockPos chestPos = centerPos.add(0, 0, 0);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        // Chest is locked until encounter victory (loot added then)

        // Activation block (gold block) in front of chest
        world.setBlockState(centerPos.add(0, 0, 2), Blocks.GOLD_BLOCK.getDefaultState());
    }

    /**
     * The Crucible: 40-block diameter circular netherrack platform with soul fire
     */
    private static void generateCrucible(ServerWorld world, BlockPos centerPos) {
        int radius = 20;

        // Clear area above platform
        clearArea(world, centerPos.add(-radius, 0, -radius), radius * 2, radius * 2, 20);

        // Create circular netherrack platform
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                double distance = Math.sqrt(x * x + z * z);
                if (distance <= radius) {
                    BlockPos pos = centerPos.add(x, -1, z);
                    world.setBlockState(pos, Blocks.NETHERRACK.getDefaultState());
                }
            }
        }

        // Ring of soul fire torches around perimeter
        for (int angle = 0; angle < 360; angle += 20) {
            double radian = Math.toRadians(angle);
            int x = (int) (Math.cos(radian) * (radius - 2));
            int z = (int) (Math.sin(radian) * (radius - 2));
            BlockPos torchPos = centerPos.add(x, 0, z);
            world.setBlockState(torchPos, Blocks.SOUL_TORCH.getDefaultState());
        }

        // Central loot chest
        BlockPos chestPos = centerPos.add(0, 0, 0);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        // Chest is locked until encounter victory (loot added then)

        // Activation block (netherite block)
        world.setBlockState(centerPos.add(0, 0, 3), Blocks.NETHERITE_BLOCK.getDefaultState());
    }

    /**
     * The Gauntlet: 50x10 corridor with obsidian walls and alcoves
     */
    private static void generateGauntletCorridor(ServerWorld world, BlockPos startPos) {
        int length = 50;
        int width = 10;

        // Clear corridor area
        clearArea(world, startPos.add(-width / 2, 0, 0), width, length, 15);

        // Create stone brick floor
        for (int z = 0; z < length; z++) {
            for (int x = -width / 2; x <= width / 2; x++) {
                world.setBlockState(startPos.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState());
            }
        }

        // Obsidian walls on sides
        for (int z = 0; z < length; z++) {
            for (int y = 0; y < 8; y++) {
                // Left wall
                world.setBlockState(startPos.add(-width / 2, y, z), Blocks.OBSIDIAN.getDefaultState());
                // Right wall
                world.setBlockState(startPos.add(width / 2, y, z), Blocks.OBSIDIAN.getDefaultState());
            }
        }

        // Create 3 alcoves for ambush spawning (at 1/4, 1/2, 3/4 length)
        int[] alcovePositions = {length / 4, length / 2, (length * 3) / 4};
        for (int alcoveZ : alcovePositions) {
            // Left alcove
            for (int x = -width / 2 - 3; x < -width / 2; x++) {
                for (int z = alcoveZ - 2; z <= alcoveZ + 2; z++) {
                    world.setBlockState(startPos.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState());
                    world.setBlockState(startPos.add(x, 0, z), Blocks.AIR.getDefaultState());
                    world.setBlockState(startPos.add(x, 1, z), Blocks.AIR.getDefaultState());
                }
            }
            // Right alcove
            for (int x = width / 2 + 1; x <= width / 2 + 3; x++) {
                for (int z = alcoveZ - 2; z <= alcoveZ + 2; z++) {
                    world.setBlockState(startPos.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState());
                    world.setBlockState(startPos.add(x, 0, z), Blocks.AIR.getDefaultState());
                    world.setBlockState(startPos.add(x, 1, z), Blocks.AIR.getDefaultState());
                }
            }
        }

        // End chest
        BlockPos chestPos = startPos.add(0, 0, length - 1);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        // Chest is locked until encounter victory (loot added then)

        // Activation block at start
        world.setBlockState(startPos.add(0, 0, 2), Blocks.DIAMOND_BLOCK.getDefaultState());
    }

    /**
     * The Colosseum: 60-block diameter circular arena with tiered pillars
     */
    private static void generateColosseum(ServerWorld world, BlockPos centerPos) {
        int radius = 30;

        // Clear area
        clearArea(world, centerPos.add(-radius, 0, -radius), radius * 2, radius * 2, 25);

        // Create circular stone brick platform
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                double distance = Math.sqrt(x * x + z * z);
                if (distance <= radius) {
                    BlockPos pos = centerPos.add(x, -1, z);
                    world.setBlockState(pos, Blocks.STONE_BRICKS.getDefaultState());
                }
            }
        }

        // Create spectator stands (decorative walls) around perimeter
        for (int angle = 0; angle < 360; angle += 10) {
            double radian = Math.toRadians(angle);
            int x = (int) (Math.cos(radian) * (radius - 3));
            int z = (int) (Math.sin(radian) * (radius - 3));
            // Build wall sections
            for (int y = 0; y < 6; y++) {
                world.setBlockState(centerPos.add(x, y, z), Blocks.STONE_BRICKS.getDefaultState());
            }
        }

        // Obsidian pillars at 3 different radii (tiered effect)
        int[] pillarRadii = {10, 18, 26};
        for (int pillarRadius : pillarRadii) {
            for (int angle = 0; angle < 360; angle += 60) {
                double radian = Math.toRadians(angle);
                int x = (int) (Math.cos(radian) * pillarRadius);
                int z = (int) (Math.sin(radian) * pillarRadius);
                // Build pillars
                for (int y = 0; y < 12; y++) {
                    world.setBlockState(centerPos.add(x, y, z), Blocks.OBSIDIAN.getDefaultState());
                }
            }
        }

        // Central beacon with glass dome
        BlockPos beaconPos = centerPos.add(0, -2, 0);
        world.setBlockState(beaconPos, Blocks.IRON_BLOCK.getDefaultState());
        world.setBlockState(beaconPos.up(), Blocks.BEACON.getDefaultState());

        // Small glass dome over beacon (5 block radius, hemispherical)
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                for (int y = 0; y <= 5; y++) {
                    double distance = Math.sqrt(x * x + z * z + y * y);
                    if (distance <= 5 && distance >= 4.5) {
                        world.setBlockState(centerPos.add(x, y, z), Blocks.GLASS.getDefaultState());
                    }
                }
            }
        }

        // Loot chest offset from center
        BlockPos chestPos = centerPos.add(8, 0, 0);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        // Chest is locked until encounter victory (loot added then)

        // Activation block
        world.setBlockState(centerPos.add(0, 0, 5), Blocks.EMERALD_BLOCK.getDefaultState());
    }

    /**
     * The Abyss: 40x40 platform with end stone and soul fire braziers
     */
    private static void generateAbyss(ServerWorld world, BlockPos centerPos) {
        int size = 40;
        int halfSize = size / 2;

        // Clear area
        clearArea(world, centerPos.add(-halfSize, 0, -halfSize), size, size, 30);

        // Create end stone platform
        for (int x = -halfSize; x <= halfSize; x++) {
            for (int z = -halfSize; z <= halfSize; z++) {
                world.setBlockState(centerPos.add(x, -1, z), Blocks.END_STONE.getDefaultState());
                // Purpur accent blocks
                if (Math.abs(x) == halfSize || Math.abs(z) == halfSize) {
                    world.setBlockState(centerPos.add(x, -1, z), Blocks.PURPUR_BLOCK.getDefaultState());
                }
            }
        }

        // Soul fire braziers at corners
        int brazierOffset = halfSize - 3;
        BlockPos[] cornerOffsets = {
            new BlockPos(-brazierOffset, 0, -brazierOffset),
            new BlockPos(brazierOffset, 0, -brazierOffset),
            new BlockPos(-brazierOffset, 0, brazierOffset),
            new BlockPos(brazierOffset, 0, brazierOffset)
        };

        for (BlockPos offset : cornerOffsets) {
            // Build brazier (purpur pillar + soul fire)
            for (int y = 0; y < 3; y++) {
                world.setBlockState(centerPos.add(offset).add(0, y, 0), Blocks.PURPUR_PILLAR.getDefaultState());
            }
            world.setBlockState(centerPos.add(offset).add(0, 3, 0), Blocks.NETHERRACK.getDefaultState());
            world.setBlockState(centerPos.add(offset).add(0, 4, 0), Blocks.SOUL_FIRE.getDefaultState());
        }

        // Create void-like appearance around edges (barriers to prevent falling)
        for (int x = -halfSize - 1; x <= halfSize + 1; x++) {
            for (int z = -halfSize - 1; z <= halfSize + 1; z++) {
                // Only on the very edge
                if (Math.abs(x) == halfSize + 1 || Math.abs(z) == halfSize + 1) {
                    for (int y = -1; y < 10; y++) {
                        world.setBlockState(centerPos.add(x, y, z), Blocks.BARRIER.getDefaultState());
                    }
                }
            }
        }

        // Central loot chest
        BlockPos chestPos = centerPos.add(0, 0, 0);
        world.setBlockState(chestPos, Blocks.CHEST.getDefaultState());
        // Chest is locked until encounter victory (loot added then)

        // Activation block (dragon egg for dramatic effect)
        world.setBlockState(centerPos.add(0, 0, 5), Blocks.BEDROCK.getDefaultState());
    }

    /**
     * Clears an area by replacing blocks with air.
     */
    private static void clearArea(ServerWorld world, BlockPos startPos, int sizeX, int sizeZ, int height) {
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int y = 0; y < height; y++) {
                    BlockPos pos = startPos.add(x, y, z);
                    // Don't clear bedrock or other important blocks
                    if (!world.getBlockState(pos).isOf(Blocks.BEDROCK)) {
                        world.setBlockState(pos, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Gets spawn positions for mob encounters within the arena.
     */
    public static BlockPos[] getSpawnPositions(GauntletType type, BlockPos centerPos) {
        return switch (type) {
            case THE_APPROACH -> new BlockPos[]{
                centerPos.add(-10, 0, -10), // Northwest squad
                centerPos.add(10, 0, -10),  // Northeast squad
                centerPos.add(0, 0, 10)     // South champion
            };
            case THE_CRUCIBLE -> new BlockPos[]{
                centerPos.add(-12, 0, 0),   // West
                centerPos.add(12, 0, 0),    // East
                centerPos.add(0, 0, -12),   // North
                centerPos.add(0, 0, 12)     // South
            };
            case THE_GAUNTLET -> new BlockPos[]{
                centerPos.add(0, 0, 12),    // Ambush 1
                centerPos.add(0, 0, 25),    // Ambush 2
                centerPos.add(0, 0, 37),    // Ambush 3
                centerPos.add(0, 0, 48)     // Boss at end
            };
            case THE_COLOSSEUM -> new BlockPos[]{
                centerPos.add(-15, 0, 0),   // Champion 1 spawn
                centerPos.add(15, 0, 0),    // Champion 2 spawn
                centerPos.add(0, 0, 15)     // Champion 3 spawn
            };
            case THE_ABYSS -> new BlockPos[]{
                centerPos.add(0, 0, 0),     // Titan center
                centerPos.add(-12, 0, -12), // Support spawn 1
                centerPos.add(12, 0, 12)    // Support spawn 2
            };
        };
    }
}
