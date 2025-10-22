package net.joellithgow.distance;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.joellithgow.distance.corruption.client.CorruptionClientData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-side initialization for "He's Going the Distance" mod.
 *
 * Handles client-only features like fog effects and corruption rendering.
 */
@Environment(EnvType.CLIENT)
public class GoingTheDistanceClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("going_the_distance_client");

    @Override
    public void onInitializeClient() {
        LOGGER.info("Initializing He's Going the Distance client-side features...");

        // Initialize corruption client data storage
        CorruptionClientData.initialize();

        LOGGER.info("Client-side corruption effects initialized!");
        LOGGER.info("Fog color modifications will apply via mixin");
    }
}
