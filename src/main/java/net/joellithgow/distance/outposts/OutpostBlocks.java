package net.joellithgow.distance.outposts;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/**
 * Registers all outpost-related blocks and block entities.
 */
public class OutpostBlocks {

    // Waystone Block - use registryKey() method to set ID before constructor is called (required in 1.21.2+)
    public static final Block WAYSTONE = Registry.register(
        Registries.BLOCK,
        Identifier.of(GoingTheDistance.MOD_ID, "waystone"),
        new WaystoneBlock(AbstractBlock.Settings.create()
            .registryKey(net.minecraft.registry.RegistryKey.of(
                net.minecraft.registry.RegistryKeys.BLOCK,
                Identifier.of(GoingTheDistance.MOD_ID, "waystone")
            ))
            .strength(5.0f, 6.0f)
            .requiresTool()
            .luminance(state -> 15)
            .sounds(BlockSoundGroup.STONE))
    );

    // Waystone Block Item - use registryKey() method (required in 1.21.2+)
    public static final Item WAYSTONE_ITEM = Registry.register(
        Registries.ITEM,
        Identifier.of(GoingTheDistance.MOD_ID, "waystone"),
        new BlockItem(WAYSTONE, new Item.Settings()
            .registryKey(net.minecraft.registry.RegistryKey.of(
                net.minecraft.registry.RegistryKeys.ITEM,
                Identifier.of(GoingTheDistance.MOD_ID, "waystone")
            )))
    );

    // Waystone Block Entity
    public static final BlockEntityType<WaystoneBlockEntity> WAYSTONE_BLOCK_ENTITY =
        Registry.register(
            Registries.BLOCK_ENTITY_TYPE,
            Identifier.of(GoingTheDistance.MOD_ID, "waystone"),
            FabricBlockEntityTypeBuilder.create(WaystoneBlockEntity::new, WAYSTONE).build()
        );

    /**
     * Initializes all outpost blocks.
     * Call this from the main mod initializer.
     */
    public static void initialize() {
        GoingTheDistance.LOGGER.info("Registering outpost blocks...");

        // Add waystone to functional blocks item group
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(content -> {
            content.add(WAYSTONE);
        });

        GoingTheDistance.LOGGER.info("Outpost blocks registered!");
    }
}
