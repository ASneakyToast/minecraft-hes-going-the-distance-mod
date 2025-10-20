package net.joellithgow.distance.events;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Central coordinator for all distance-based events.
 * Manages event registration, player data, and event triggering.
 */
public class DistanceEventManager {
    private final List<DistanceEvent> events;
    private final Map<UUID, PlayerEventData> playerData;
    private final Path dataDirectory;
    private long currentTick;

    public DistanceEventManager(Path dataDirectory) {
        this.events = new ArrayList<>();
        this.playerData = new HashMap<>();
        this.dataDirectory = dataDirectory;
        this.currentTick = 0;
    }

    /**
     * Register a new event.
     */
    public void registerEvent(DistanceEvent event) {
        events.add(event);
    }

    /**
     * Get or load player event data.
     */
    public PlayerEventData getPlayerData(UUID playerUuid) {
        if (!playerData.containsKey(playerUuid)) {
            PlayerEventData data = PlayerEventData.load(playerUuid, dataDirectory);
            playerData.put(playerUuid, data);
        }
        return playerData.get(playerUuid);
    }

    /**
     * Check and trigger events for a player based on their distance from spawn.
     * Should be called every tick for each player.
     */
    public void checkEvents(ServerPlayerEntity player, ServerWorld world) {
        currentTick++;

        // Calculate distance from spawn
        BlockPos spawnPos = world.getSpawnPos();
        BlockPos playerPos = player.getBlockPos();

        double distanceFromSpawn = Math.sqrt(
            Math.pow(playerPos.getX() - spawnPos.getX(), 2) +
            Math.pow(playerPos.getZ() - spawnPos.getZ(), 2)
        );

        // Get player data
        PlayerEventData data = getPlayerData(player.getUuid());
        data.updateMaxDistance(distanceFromSpawn);

        // Check each registered event
        for (DistanceEvent event : events) {
            // Skip if one-time event already triggered
            if (event.isOneTime() && data.hasTriggered(event.getEventId())) {
                continue;
            }

            // Skip if on cooldown
            if (event.getCooldownTicks() > 0 && data.isOnCooldown(event.getEventId(), currentTick, event.getCooldownTicks())) {
                continue;
            }

            // Check if event should trigger
            if (event.shouldTrigger(player, distanceFromSpawn, data)) {
                // Execute event
                event.execute(player, world, distanceFromSpawn, data);

                // Mark as triggered if one-time
                if (event.isOneTime()) {
                    data.markTriggered(event.getEventId());
                }

                // Update cooldown
                if (event.getCooldownTicks() > 0) {
                    data.updateCooldown(event.getEventId(), currentTick);
                }
            }
        }
    }

    /**
     * Save all player data to disk.
     */
    public void saveAllPlayerData() {
        for (PlayerEventData data : playerData.values()) {
            data.save(dataDirectory);
        }
    }

    /**
     * Save specific player data.
     */
    public void savePlayerData(UUID playerUuid) {
        PlayerEventData data = playerData.get(playerUuid);
        if (data != null) {
            data.save(dataDirectory);
        }
    }

    /**
     * Clean up player data when they disconnect.
     */
    public void onPlayerDisconnect(UUID playerUuid) {
        savePlayerData(playerUuid);
        playerData.remove(playerUuid);
    }
}
