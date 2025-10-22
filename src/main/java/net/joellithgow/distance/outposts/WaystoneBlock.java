package net.joellithgow.distance.outposts;

import com.mojang.serialization.MapCodec;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Waystone block that serves as the core of an outpost.
 *
 * Players can place this block to establish an outpost at any location
 * (minimum 500 blocks from spawn). The waystone emits a purple beacon beam
 * and can be repaired with stone bricks.
 */
public class WaystoneBlock extends BlockWithEntity {
    public static final MapCodec<WaystoneBlock> CODEC = createCodec(WaystoneBlock::new);

    public WaystoneBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends BlockWithEntity> getCodec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new WaystoneBlockEntity(pos, state);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }

        ServerWorld serverWorld = (ServerWorld) world;
        ServerPlayerEntity serverPlayer = (ServerPlayerEntity) player;

        // Check if player is holding stone bricks for repair
        Hand hand = player.getActiveHand();
        ItemStack heldItem = player.getStackInHand(hand != null ? hand : Hand.MAIN_HAND);
        if (heldItem.getItem() == Items.STONE_BRICKS) {
            BlockEntity blockEntity = world.getBlockEntity(pos);
            if (blockEntity instanceof WaystoneBlockEntity waystone) {
                OutpostManager manager = GoingTheDistance.getOutpostManager();
                OutpostData outpost = manager.getOutpostAtPosition(pos);

                if (outpost != null && outpost.isActive()) {
                    // Repair waystone (+20 HP per stone brick)
                    float repairAmount = 20.0f;
                    float actualRepair = outpost.repair(repairAmount);

                    if (actualRepair > 0) {
                        // Consume 1 stone brick
                        if (!player.getAbilities().creativeMode) {
                            heldItem.decrement(1);
                        }

                        // Visual and audio feedback
                        serverWorld.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE,
                            SoundCategory.BLOCKS, 0.5f, 1.5f);
                        serverWorld.spawnParticles(ParticleTypes.HAPPY_VILLAGER,
                            pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5,
                            10, 0.5, 0.5, 0.5, 0.1);

                        player.sendMessage(Text.literal(String.format(
                            "§a⚡ Waystone repaired! Health: %.0f/%.0f",
                            outpost.getHealth(), outpost.getMaxHealth())), true);

                        return ActionResult.SUCCESS;
                    } else {
                        player.sendMessage(Text.literal(
                            "§eWaystone is already at full health!"), true);
                        return ActionResult.FAIL;
                    }
                }
            }
        }

        // Display outpost info
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof WaystoneBlockEntity) {
            OutpostManager manager = GoingTheDistance.getOutpostManager();
            OutpostData outpost = manager.getOutpostAtPosition(pos);

            if (outpost != null) {
                player.sendMessage(Text.literal(String.format(
                    "§6⚡ OUTPOST STATUS §r\n" +
                    "§7Health: §f%.0f/%.0f\n" +
                    "§7State: §f%s\n" +
                    "§7Connected: §f%d outposts",
                    outpost.getHealth(), outpost.getMaxHealth(),
                    outpost.getSiegeState().toString(),
                    outpost.getChainSize())), false);
            }
        }

        return ActionResult.SUCCESS;
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld serverWorld) {
            // Waystone was destroyed - trigger outpost loss
            OutpostManager manager = GoingTheDistance.getOutpostManager();
            manager.onWaystoneDestroyed(serverWorld, pos);
        }

        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
