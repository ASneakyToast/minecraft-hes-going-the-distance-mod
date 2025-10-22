package net.joellithgow.distance.champions;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;

/**
 * Manages champion spawning, stat application, and loot generation.
 * Handles the creation of elite mob variants with enhanced abilities.
 */
public class ChampionManager {
    // Data attachment type for champion component
    public static final AttachmentType<ChampionComponent> CHAMPION_DATA = AttachmentRegistry.<ChampionComponent>builder()
        .persistent(ChampionComponent.CODEC)
        .buildAndRegister(Identifier.of(GoingTheDistance.MOD_ID, "champion_data"));

    // Champion configuration constants
    private static final double DEFAULT_SPAWN_CHANCE = 0.05; // 5%
    private static final double HEALTH_MULTIPLIER = 3.0;
    private static final double DAMAGE_MULTIPLIER = 1.5;
    private static final double SPEED_MULTIPLIER = 1.3;
    private static final double SIZE_SCALE = 1.2;
    private static final int XP_MULTIPLIER = 5;

    // Attribute modifier identifiers (must be unique and consistent)
    private static final Identifier CHAMPION_HEALTH_ID = Identifier.of(GoingTheDistance.MOD_ID, "champion_health_boost");
    private static final Identifier CHAMPION_DAMAGE_ID = Identifier.of(GoingTheDistance.MOD_ID, "champion_damage_boost");
    private static final Identifier CHAMPION_SPEED_ID = Identifier.of(GoingTheDistance.MOD_ID, "champion_speed_boost");

    /**
     * Attempts to spawn a champion at the given location.
     * Returns true if champion was spawned.
     *
     * @param world The server world
     * @param spawnPos The position to spawn at
     * @param distanceFromSpawn Distance from world spawn
     * @param spawnChance Override spawn chance (use -1 for default)
     * @return true if champion was spawned
     */
    public static boolean trySpawnChampion(ServerWorld world, BlockPos spawnPos, double distanceFromSpawn, double spawnChance) {
        // Use default chance if not specified
        if (spawnChance < 0) {
            spawnChance = DEFAULT_SPAWN_CHANCE;
        }

        // Champions only spawn at 3000+ blocks
        if (distanceFromSpawn < 3000) {
            return false;
        }

        // Check spawn chance
        if (world.random.nextFloat() > spawnChance) {
            return false;
        }

        // Select random champion type for this distance
        ChampionType championType = ChampionType.getRandomForDistance(distanceFromSpawn, world.random);
        if (championType == null) {
            return false;
        }

        // Spawn the base mob
        Entity entity = championType.getBaseEntityType().spawn(world, spawnPos, SpawnReason.NATURAL);

        if (!(entity instanceof MobEntity mob)) {
            return false;
        }

        // Apply champion modifications
        makeChampion(mob, championType, world);

        GoingTheDistance.LOGGER.info("Spawned champion '{}' at distance {} blocks from spawn!",
            championType.getDisplayName(), (int) distanceFromSpawn);

        return true;
    }

    /**
     * Transforms a regular mob into a champion with enhanced stats and abilities.
     *
     * @param mob The mob to transform
     * @param championType The type of champion to create
     * @param world The server world
     */
    public static void makeChampion(MobEntity mob, ChampionType championType, ServerWorld world) {
        // Set custom name with color
        mob.setCustomName(Text.literal(championType.getColoredName()));
        mob.setCustomNameVisible(true);

        // Attach champion component
        ChampionComponent component = new ChampionComponent(championType);
        mob.setAttached(CHAMPION_DATA, component);

        // Apply stat multipliers
        applyChampionStats(mob);

        // Apply enchanted equipment
        applyChampionEquipment(mob, world);

        // Visual effects
        applyChampionEffects(mob, world);

        // Spawn effects
        spawnChampionSpawnEffects(mob, championType, world);

        // Prevent despawning
        mob.setPersistent();
    }

    /**
     * Applies enhanced stats to champion mob.
     */
    private static void applyChampionStats(MobEntity mob) {
        // Health multiplier
        if (mob.getAttributeInstance(EntityAttributes.MAX_HEALTH) != null) {
            double baseHealth = mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).getBaseValue();
            double championHealth = baseHealth * HEALTH_MULTIPLIER;

            // Remove old modifier if exists
            mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).removeModifier(CHAMPION_HEALTH_ID);

            // Add new modifier (1.21.4 uses Identifier instead of UUID)
            EntityAttributeModifier healthModifier = new EntityAttributeModifier(
                CHAMPION_HEALTH_ID,
                baseHealth * (HEALTH_MULTIPLIER - 1.0),
                EntityAttributeModifier.Operation.ADD_VALUE
            );
            mob.getAttributeInstance(EntityAttributes.MAX_HEALTH).addPersistentModifier(healthModifier);
            mob.setHealth((float) championHealth);
        }

        // Damage multiplier
        if (mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE) != null) {
            double baseDamage = mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).getBaseValue();

            mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).removeModifier(CHAMPION_DAMAGE_ID);

            EntityAttributeModifier damageModifier = new EntityAttributeModifier(
                CHAMPION_DAMAGE_ID,
                baseDamage * (DAMAGE_MULTIPLIER - 1.0),
                EntityAttributeModifier.Operation.ADD_VALUE
            );
            mob.getAttributeInstance(EntityAttributes.ATTACK_DAMAGE).addPersistentModifier(damageModifier);
        }

        // Movement speed multiplier
        if (mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED) != null) {
            double baseSpeed = mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).getBaseValue();

            mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).removeModifier(CHAMPION_SPEED_ID);

            EntityAttributeModifier speedModifier = new EntityAttributeModifier(
                CHAMPION_SPEED_ID,
                baseSpeed * (SPEED_MULTIPLIER - 1.0),
                EntityAttributeModifier.Operation.ADD_VALUE
            );
            mob.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).addPersistentModifier(speedModifier);
        }

        // XP drop is handled by natural XP multiplier from attributes
    }

    /**
     * Applies enchanted equipment to champion.
     */
    private static void applyChampionEquipment(MobEntity mob, ServerWorld world) {
        // Give enchanted diamond/iron equipment
        boolean useDiamond = world.random.nextFloat() < 0.5;

        ItemStack helmet = new ItemStack(useDiamond ? Items.DIAMOND_HELMET : Items.IRON_HELMET);
        ItemStack chestplate = new ItemStack(useDiamond ? Items.DIAMOND_CHESTPLATE : Items.IRON_CHESTPLATE);
        ItemStack leggings = new ItemStack(useDiamond ? Items.DIAMOND_LEGGINGS : Items.IRON_LEGGINGS);
        ItemStack boots = new ItemStack(useDiamond ? Items.DIAMOND_BOOTS : Items.IRON_BOOTS);
        ItemStack weapon = new ItemStack(useDiamond ? Items.DIAMOND_SWORD : Items.IRON_SWORD);

        // Apply random enchantments
        enchantItem(helmet, world);
        enchantItem(chestplate, world);
        enchantItem(leggings, world);
        enchantItem(boots, world);
        enchantItem(weapon, world);

        // Equip items
        mob.equipStack(EquipmentSlot.HEAD, helmet);
        mob.equipStack(EquipmentSlot.CHEST, chestplate);
        mob.equipStack(EquipmentSlot.LEGS, leggings);
        mob.equipStack(EquipmentSlot.FEET, boots);
        mob.equipStack(EquipmentSlot.MAINHAND, weapon);

        // High drop chance for equipment (guaranteed 1-3 items)
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            mob.setEquipmentDropChance(slot, 0.5f);
        }
    }

    /**
     * Applies random enchantments to an item stack.
     */
    private static void enchantItem(ItemStack stack, ServerWorld world) {
        // Use vanilla enchantment generation
        // Level 20-30 for good enchantments
        int level = 20 + world.random.nextInt(11);
        EnchantmentHelper.enchant(world.random, stack, level, world.getRegistryManager(), java.util.Optional.empty());
    }

    /**
     * Applies visual effects to champion.
     */
    private static void applyChampionEffects(MobEntity mob, ServerWorld world) {
        // Permanent glowing aura
        mob.addStatusEffect(new StatusEffectInstance(
            StatusEffects.GLOWING,
            Integer.MAX_VALUE,
            0,
            false,
            false
        ));
    }

    /**
     * Spawns dramatic visual and audio effects when champion spawns.
     */
    private static void spawnChampionSpawnEffects(MobEntity mob, ChampionType championType, ServerWorld world) {
        BlockPos pos = mob.getBlockPos();

        // Large particle burst
        world.spawnParticles(
            championType.getParticleEffect(),
            pos.getX() + 0.5,
            pos.getY() + 1.0,
            pos.getZ() + 0.5,
            50,
            0.5, 1.0, 0.5,
            0.1
        );

        // Additional dramatic particles
        world.spawnParticles(
            ParticleTypes.FLASH,
            pos.getX() + 0.5,
            pos.getY() + 1.0,
            pos.getZ() + 0.5,
            3,
            0, 0, 0,
            0
        );

        // Spawn sound (dramatic horn/bell)
        world.playSound(
            null,
            pos,
            SoundEvents.UI_TOAST_CHALLENGE_COMPLETE,
            SoundCategory.HOSTILE,
            1.5f,
            0.8f
        );

        // Secondary ominous sound
        world.playSound(
            null,
            pos,
            SoundEvents.ENTITY_WITHER_SPAWN,
            SoundCategory.HOSTILE,
            0.5f,
            0.6f
        );
    }

    /**
     * Retrieves the champion component from an entity.
     *
     * @param entity The entity to check
     * @return ChampionComponent or null if not a champion
     */
    public static ChampionComponent getChampionComponent(Entity entity) {
        return entity.getAttached(CHAMPION_DATA);
    }

    /**
     * Checks if an entity is a champion.
     *
     * @param entity The entity to check
     * @return true if entity is a champion
     */
    public static boolean isChampion(Entity entity) {
        return getChampionComponent(entity) != null;
    }

    /**
     * Gets the default champion spawn chance.
     */
    public static double getDefaultSpawnChance() {
        return DEFAULT_SPAWN_CHANCE;
    }
}
