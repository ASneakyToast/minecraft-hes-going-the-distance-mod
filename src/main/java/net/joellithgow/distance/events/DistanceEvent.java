package net.joellithgow.distance.events;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/**
 * Abstract base class for all distance-based events.
 * Events can be one-time or repeatable, with cooldown support.
 */
public abstract class DistanceEvent {
    private final String eventId;
    private final boolean oneTime;
    private final long cooldownTicks;

    /**
     * Create a new distance event.
     *
     * @param eventId Unique identifier for this event
     * @param oneTime If true, event only triggers once per player
     * @param cooldownTicks Minimum ticks between event triggers (0 for no cooldown)
     */
    public DistanceEvent(String eventId, boolean oneTime, long cooldownTicks) {
        this.eventId = eventId;
        this.oneTime = oneTime;
        this.cooldownTicks = cooldownTicks;
    }

    /**
     * Check if this event should trigger for the given player and distance.
     *
     * @param player The player to check
     * @param distanceFromSpawn Current distance from spawn
     * @param eventData Player's event data
     * @return true if event should trigger
     */
    public abstract boolean shouldTrigger(ServerPlayerEntity player, double distanceFromSpawn, PlayerEventData eventData);

    /**
     * Execute the event logic.
     *
     * @param player The player triggering the event
     * @param world The world the player is in
     * @param distanceFromSpawn Current distance from spawn
     * @param eventData Player's event data
     */
    public abstract void execute(ServerPlayerEntity player, ServerWorld world, double distanceFromSpawn, PlayerEventData eventData);

    public String getEventId() {
        return eventId;
    }

    public boolean isOneTime() {
        return oneTime;
    }

    public long getCooldownTicks() {
        return cooldownTicks;
    }
}
