package net.joellithgow.distance.mixin.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.joellithgow.distance.GoingTheDistance;
import net.joellithgow.distance.corruption.client.CorruptionClientData;
import net.joellithgow.distance.corruption.client.CorruptionSkyRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mixin to modify fog color based on environmental corruption level.
 *
 * Injects into BackgroundRenderer.render() to blend vanilla fog color
 * with corruption-based colors for a seamless atmospheric transition.
 */
@Environment(EnvType.CLIENT)
@Mixin(BackgroundRenderer.class)
public class FogColorMixin {

    /**
     * Modifies the red component of fog color based on corruption level.
     */
    @ModifyVariable(
        method = "render",
        at = @At(value = "STORE", ordinal = 0),
        ordinal = 0,
        require = 0,
        remap = false
    )
    private static float modifyFogRed(float red, Camera camera, float tickDelta) {
        if (!GoingTheDistance.getConfig().isCorruptionEnabled() ||
            !GoingTheDistance.getConfig().isCorruptionSkyEffects()) {
            return red;
        }

        float corruptionLevel = CorruptionClientData.getCorruptionLevel();
        if (corruptionLevel <= 0.0f) {
            return red;
        }

        // Get corrupted sky color
        int corruptedColor = CorruptionSkyRenderer.getCorruptedSkyColor(corruptionLevel);
        float corruptedRed = ((corruptedColor >> 16) & 0xFF) / 255.0f;

        // Apply intensity multiplier
        float intensity = (float) GoingTheDistance.getConfig().getCorruptionIntensityMultiplier();
        float effectiveCorruption = Math.min(1.0f, corruptionLevel * intensity);

        // Blend original with corrupted color
        return red * (1.0f - effectiveCorruption) + corruptedRed * effectiveCorruption;
    }

    /**
     * Modifies the green component of fog color based on corruption level.
     */
    @ModifyVariable(
        method = "render",
        at = @At(value = "STORE", ordinal = 0),
        ordinal = 1,
        require = 0,
        remap = false
    )
    private static float modifyFogGreen(float green, Camera camera, float tickDelta) {
        if (!GoingTheDistance.getConfig().isCorruptionEnabled() ||
            !GoingTheDistance.getConfig().isCorruptionSkyEffects()) {
            return green;
        }

        float corruptionLevel = CorruptionClientData.getCorruptionLevel();
        if (corruptionLevel <= 0.0f) {
            return green;
        }

        // Get corrupted sky color
        int corruptedColor = CorruptionSkyRenderer.getCorruptedSkyColor(corruptionLevel);
        float corruptedGreen = ((corruptedColor >> 8) & 0xFF) / 255.0f;

        // Apply intensity multiplier
        float intensity = (float) GoingTheDistance.getConfig().getCorruptionIntensityMultiplier();
        float effectiveCorruption = Math.min(1.0f, corruptionLevel * intensity);

        // Blend original with corrupted color
        return green * (1.0f - effectiveCorruption) + corruptedGreen * effectiveCorruption;
    }

    /**
     * Modifies the blue component of fog color based on corruption level.
     */
    @ModifyVariable(
        method = "render",
        at = @At(value = "STORE", ordinal = 0),
        ordinal = 2,
        require = 0,
        remap = false
    )
    private static float modifyFogBlue(float blue, Camera camera, float tickDelta) {
        if (!GoingTheDistance.getConfig().isCorruptionEnabled() ||
            !GoingTheDistance.getConfig().isCorruptionSkyEffects()) {
            return blue;
        }

        float corruptionLevel = CorruptionClientData.getCorruptionLevel();
        if (corruptionLevel <= 0.0f) {
            return blue;
        }

        // Get corrupted sky color
        int corruptedColor = CorruptionSkyRenderer.getCorruptedSkyColor(corruptionLevel);
        float corruptedBlue = (corruptedColor & 0xFF) / 255.0f;

        // Apply intensity multiplier
        float intensity = (float) GoingTheDistance.getConfig().getCorruptionIntensityMultiplier();
        float effectiveCorruption = Math.min(1.0f, corruptionLevel * intensity);

        // Blend original with corrupted color
        return blue * (1.0f - effectiveCorruption) + corruptedBlue * effectiveCorruption;
    }
}
