package net.joellithgow.distance.voidtouched;

import com.mojang.serialization.Codec;

/**
 * Simple marker component attached to mobs spawned by the distance system.
 * Void-touched mobs are immune to sunlight burning, representing corruption by the distance.
 *
 * Lore: "The void corruption that intensifies with distance has twisted these creatures.
 * They are no longer bound by natural laws - sunlight cannot cleanse what the distance has already claimed."
 */
public record VoidTouchedComponent(boolean isVoidTouched) {
    public static final Codec<VoidTouchedComponent> CODEC = Codec.BOOL
        .xmap(VoidTouchedComponent::new, VoidTouchedComponent::isVoidTouched);

    /**
     * Creates a void-touched marker (always true).
     */
    public VoidTouchedComponent() {
        this(true);
    }
}
