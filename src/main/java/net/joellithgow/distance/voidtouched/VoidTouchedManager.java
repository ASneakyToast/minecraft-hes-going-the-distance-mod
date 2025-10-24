package net.joellithgow.distance.voidtouched;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.joellithgow.distance.GoingTheDistance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.Identifier;

/**
 * Manages void-touched status for mobs spawned by the distance system.
 * Void-touched mobs are immune to sunlight burning.
 */
public class VoidTouchedManager {
    // Data attachment type for void-touched component
    public static final AttachmentType<VoidTouchedComponent> VOID_TOUCHED_DATA = AttachmentRegistry.<VoidTouchedComponent>builder()
        .persistent(VoidTouchedComponent.CODEC)
        .buildAndRegister(Identifier.of(GoingTheDistance.MOD_ID, "void_touched_data"));

    /**
     * Marks a mob as void-touched, making it immune to sunlight.
     *
     * @param mob The mob to mark
     */
    public static void markAsVoidTouched(MobEntity mob) {
        mob.setAttached(VOID_TOUCHED_DATA, new VoidTouchedComponent(true));
        GoingTheDistance.LOGGER.debug("Marked {} as void-touched (sun immune)",
            mob.getType().getName().getString());
    }

    /**
     * Checks if a mob is void-touched and immune to sunlight.
     *
     * @param mob The mob to check
     * @return true if mob is void-touched
     */
    public static boolean isVoidTouched(MobEntity mob) {
        VoidTouchedComponent component = mob.getAttached(VOID_TOUCHED_DATA);
        return component != null && component.isVoidTouched();
    }
}
