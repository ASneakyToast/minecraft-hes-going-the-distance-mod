package net.joellithgow.distance.gauntlets;

/**
 * Represents the state of a gauntlet encounter for a player.
 */
public enum GauntletState {
    UNDISCOVERED,   // Player hasn't found it yet
    DISCOVERED,     // Found but not activated
    INACTIVE,       // Discovered but not currently active (can retry after defeat)
    ACTIVE,         // Encounter is currently running
    COMPLETED       // Successfully completed (permanent)
}
