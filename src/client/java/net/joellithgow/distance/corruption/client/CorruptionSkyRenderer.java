package net.joellithgow.distance.corruption.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

/**
 * Calculates corruption-based sky and fog colors.
 *
 * Modifies sky color and fog based on distance from spawn to create
 * an oppressive, corrupted atmosphere at extreme distances.
 *
 * Color progression:
 * - Normal: Vanilla blue sky (0x78A7FF)
 * - Tier 1: Slight gray tint (barely noticeable)
 * - Tier 2: Noticeable gray/brown tint
 * - Tier 3: Deep red-gray oppressive atmosphere
 */
@Environment(EnvType.CLIENT)
public class CorruptionSkyRenderer {

    // Vanilla sky colors
    private static final int VANILLA_SKY_COLOR = 0x78A7FF;
    private static final int VANILLA_FOG_COLOR = 0xC0D8FF;

    // Corruption sky colors
    private static final int CORRUPTED_SKY_COLOR_T1 = 0x6B9AE6;  // Slight gray tint
    private static final int CORRUPTED_SKY_COLOR_T2 = 0x5A7AA0;  // Noticeable gray-brown
    private static final int CORRUPTED_SKY_COLOR_T3 = 0x4A2F2F;  // Deep red-gray

    // Corruption fog colors
    private static final int CORRUPTED_FOG_COLOR_T1 = 0xB0C5E6;  // Light gray fog
    private static final int CORRUPTED_FOG_COLOR_T2 = 0x8A9AAA;  // Darker gray fog
    private static final int CORRUPTED_FOG_COLOR_T3 = 0x3A1F1F;  // Red-brown oppressive fog

    /**
     * Gets the sky color based on corruption level.
     * Used for biome fog color overrides.
     *
     * @param corruptionLevel Corruption level (0.0-1.0)
     * @return RGB sky color as integer
     */
    public static int getCorruptedSkyColor(float corruptionLevel) {
        if (corruptionLevel < 0.33f) {
            // Tier 1: Blend vanilla → T1
            return interpolateColor(VANILLA_SKY_COLOR, CORRUPTED_SKY_COLOR_T1, corruptionLevel / 0.33f);
        } else if (corruptionLevel < 0.66f) {
            // Tier 2: Blend T1 → T2
            return interpolateColor(CORRUPTED_SKY_COLOR_T1, CORRUPTED_SKY_COLOR_T2, (corruptionLevel - 0.33f) / 0.33f);
        } else {
            // Tier 3: Blend T2 → T3
            return interpolateColor(CORRUPTED_SKY_COLOR_T2, CORRUPTED_SKY_COLOR_T3, (corruptionLevel - 0.66f) / 0.34f);
        }
    }

    /**
     * Gets the fog color based on corruption level.
     *
     * @param corruptionLevel Corruption level (0.0-1.0)
     * @return RGB fog color as integer
     */
    private static int getCorruptedFogColor(float corruptionLevel) {
        if (corruptionLevel < 0.33f) {
            // Tier 1: Blend vanilla → T1
            return interpolateColor(VANILLA_FOG_COLOR, CORRUPTED_FOG_COLOR_T1, corruptionLevel / 0.33f);
        } else if (corruptionLevel < 0.66f) {
            // Tier 2: Blend T1 → T2
            return interpolateColor(CORRUPTED_FOG_COLOR_T1, CORRUPTED_FOG_COLOR_T2, (corruptionLevel - 0.33f) / 0.33f);
        } else {
            // Tier 3: Blend T2 → T3
            return interpolateColor(CORRUPTED_FOG_COLOR_T2, CORRUPTED_FOG_COLOR_T3, (corruptionLevel - 0.66f) / 0.34f);
        }
    }

    /**
     * Interpolates between two RGB colors.
     *
     * @param color1 First color (RGB as int)
     * @param color2 Second color (RGB as int)
     * @param factor Interpolation factor (0.0-1.0)
     * @return Interpolated color (RGB as int)
     */
    private static int interpolateColor(int color1, int color2, float factor) {
        factor = Math.max(0.0f, Math.min(1.0f, factor)); // Clamp factor

        int r1 = (color1 >> 16) & 0xFF;
        int g1 = (color1 >> 8) & 0xFF;
        int b1 = color1 & 0xFF;

        int r2 = (color2 >> 16) & 0xFF;
        int g2 = (color2 >> 8) & 0xFF;
        int b2 = color2 & 0xFF;

        int r = (int) (r1 + (r2 - r1) * factor);
        int g = (int) (g1 + (g2 - g1) * factor);
        int b = (int) (b1 + (b2 - b1) * factor);

        return (r << 16) | (g << 8) | b;
    }

    /**
     * Extracts RGB values from an integer color.
     *
     * @param color RGB color as integer
     * @return Array of [r, g, b] values (0.0-1.0)
     */
    private static float[] extractRGB(int color) {
        float r = ((color >> 16) & 0xFF) / 255.0f;
        float g = ((color >> 8) & 0xFF) / 255.0f;
        float b = (color & 0xFF) / 255.0f;
        return new float[]{r, g, b};
    }
}
