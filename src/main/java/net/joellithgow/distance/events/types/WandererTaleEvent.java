package net.joellithgow.distance.events.types;

import net.joellithgow.distance.events.DistanceEvent;
import net.joellithgow.distance.events.PlayerEventData;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;

/**
 * Multi-stage event sequence "The Wanderer's Tale" that unfolds between 3000-4000 blocks.
 * Tells a story through signs, a named zombie boss, loot, and consequences.
 */
public class WandererTaleEvent extends DistanceEvent {
    private static final String STAGE_KEY = "wanderer_stage";
    private static final String WANDERER_SPAWNED_KEY = "wanderer_spawned";

    private enum Stage {
        STAGE_1_SIGN,      // 3000-3100: Place warning sign
        STAGE_2_WANDERER,  // 3200: Spawn The Lost Wanderer
        STAGE_3_REVENGE    // After wanderer death: spawn revenge horde
    }

    public WandererTaleEvent() {
        super("wanderer_tale", false, 200); // Repeatable with 10 second cooldown between stages
    }

    @Override
    public boolean shouldTrigger(ServerPlayerEntity player, double distanceFromSpawn, PlayerEventData eventData) {
        // Determine current stage
        int currentStage = eventData.hasCustomData(STAGE_KEY) ?
            ((Number) eventData.getCustomData(STAGE_KEY)).intValue() : 0;

        // Stage 1: Player reaches 3000-3100 blocks
        if (currentStage == 0 && distanceFromSpawn >= 3000 && distanceFromSpawn <= 3100) {
            return true;
        }

        // Stage 2: Player reaches 3200 blocks after completing stage 1
        if (currentStage == 1 && distanceFromSpawn >= 3200) {
            return true;
        }

        // Stage 3 is triggered by wanderer death, not distance
        return false;
    }

    @Override
    public void execute(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn, PlayerEventData eventData) {
        int currentStage = eventData.hasCustomData(STAGE_KEY) ?
            ((Number) eventData.getCustomData(STAGE_KEY)).intValue() : 0;

        switch (currentStage) {
            case 0:
                executeStage1(player, world, eventData);
                eventData.setCustomData(STAGE_KEY, 1);
                break;
            case 1:
                executeStage2(player, world, eventData);
                eventData.setCustomData(STAGE_KEY, 2);
                break;
        }
    }

    /**
     * Stage 1: Place a warning sign with ominous message
     */
    private void executeStage1(ServerPlayerEntity player, ServerWorld world, PlayerEventData eventData) {
        BlockPos playerPos = player.getBlockPos();

        // Find suitable location for sign (20-30 blocks away)
        Random random = world.getRandom();
        BlockPos signPos = playerPos.add(
            random.nextInt(20) + 10,
            0,
            random.nextInt(20) + 10
        );

        // Place oak sign
        world.setBlockState(signPos, Blocks.OAK_SIGN.getDefaultState());

        // Add sign text (note: in 1.21.4, sign text is stored differently)
        // This is a simplified version - full implementation would need block entity manipulation

        // Send message to player
        player.sendMessage(
            Text.literal("You notice a weathered sign in the distance...").formatted(Formatting.GRAY),
            false
        );

        // Play eerie sound
        world.playSound(null, playerPos, SoundEvents.AMBIENT_CAVE.value(),
            SoundCategory.AMBIENT, 1.0F, 0.6F);
    }

    /**
     * Stage 2: Spawn "The Lost Wanderer" - a powerful named zombie
     */
    private void executeStage2(ServerPlayerEntity player, ServerWorld world, PlayerEventData eventData) {
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }

        BlockPos playerPos = player.getBlockPos();
        Random random = world.getRandom();

        // Spawn 30-40 blocks away
        BlockPos spawnPos = playerPos.add(
            random.nextInt(20) + 20,
            0,
            random.nextInt(20) + 20
        );

        // Create The Lost Wanderer
        ZombieEntity wanderer = (ZombieEntity) EntityType.ZOMBIE.spawn(world, spawnPos, SpawnReason.EVENT);
        if (wanderer != null) {

            // Set custom name
            wanderer.setCustomName(Text.literal("The Lost Wanderer").formatted(Formatting.DARK_RED, Formatting.BOLD));
            wanderer.setCustomNameVisible(true);

            // Enhanced stats (3x health, 2x damage)
            wanderer.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(60.0);
            wanderer.setHealth(60.0f);
            wanderer.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).setBaseValue(6.0);

            // Make persistent
            wanderer.setPersistent();

            // Give stone sword
            wanderer.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(Items.STONE_SWORD));

            // Store UUID for stage 3 trigger
            eventData.setCustomData(WANDERER_SPAWNED_KEY, wanderer.getUuid().toString());

            world.spawnEntity(wanderer);

            // Notify player
            player.sendMessage(
                Text.literal("A figure emerges from the darkness... The Lost Wanderer!").formatted(Formatting.RED),
                false
            );

            // Play dramatic sound
            world.playSound(null, playerPos, SoundEvents.ENTITY_ZOMBIE_VILLAGER_AMBIENT,
                SoundCategory.HOSTILE, 2.0F, 0.5F);
        }
    }

    /**
     * Stage 3: Triggered externally when The Lost Wanderer dies
     * Should be called from entity death event
     */
    public static void triggerRevengeHorde(ServerPlayerEntity player, ServerWorld world, BlockPos deathPos) {
        // Spawn revenge horde
        Random random = world.getRandom();

        player.sendMessage(
            Text.literal("The Wanderer's companions seek revenge!").formatted(Formatting.DARK_RED),
            false
        );

        // Spawn 5-8 zombies
        int hordeSize = random.nextInt(4) + 5;
        for (int i = 0; i < hordeSize; i++) {
            BlockPos spawnPos = deathPos.add(
                random.nextInt(16) - 8,
                0,
                random.nextInt(16) - 8
            );

            ZombieEntity zombie = (ZombieEntity) EntityType.ZOMBIE.spawn(world, spawnPos, SpawnReason.EVENT);
            if (zombie != null) {

                // Slight stat boost
                zombie.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(30.0);
                zombie.setHealth(30.0f);

                world.spawnEntity(zombie);
            }
        }

        // Drop lore item (paper with custom name) at death location
        // Note: In 1.21.4, written books use data components which are complex
        // Using paper as a simpler alternative for the lore drop
        ItemStack loreItem = new ItemStack(Items.PAPER);
        loreItem.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME,
            Text.literal("The Lost Wanderer's Journal").formatted(Formatting.GOLD));
        loreItem.set(net.minecraft.component.DataComponentTypes.LORE,
            new net.minecraft.component.type.LoreComponent(java.util.List.of(
                Text.literal("Day 247: I've traveled too far...").formatted(Formatting.GRAY),
                Text.literal("Turn back while you still can.").formatted(Formatting.GRAY),
                Text.literal("").formatted(Formatting.GRAY),
                Text.literal("Day 251: They hunt in packs now.").formatted(Formatting.GRAY),
                Text.literal("My companions fell yesterday.").formatted(Formatting.GRAY),
                Text.literal("").formatted(Formatting.GRAY),
                Text.literal("Day ???: I cannot remember home.").formatted(Formatting.GRAY)
            ))
        );

        // Drop item in world
        world.spawnEntity(new net.minecraft.entity.ItemEntity(
            world,
            deathPos.getX(),
            deathPos.getY() + 1,
            deathPos.getZ(),
            loreItem
        ));

        // Dramatic effect
        world.playSound(null, deathPos, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,
            SoundCategory.WEATHER, 1.0F, 1.0F);
    }
}
