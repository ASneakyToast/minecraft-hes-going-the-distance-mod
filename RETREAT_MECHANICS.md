# Retreat Mechanics System Documentation

## Overview

The Retreat Mechanics System adds strategic depth to long-distance survival by rewarding tactical retreats and imposing meaningful penalties for reckless deaths at extreme distances. This system is inspired by Halo's strategic disengagement gameplay.

## Features

### 1. Last Stand Buff System

**Activation Conditions:**
- Player health below 30% (6 hearts)
- Player moving toward spawn (world origin 0,0)
- Distance from spawn > 100 blocks

**Direction Detection:**
- Uses dot product calculation between player velocity and direction to spawn
- Threshold: 0.3 (allows some lateral movement while retreating)
- Player must be actively moving (velocity > 0.01)

**Buff Effects (while active):**
- **Speed II**: 40% faster movement
- **Resistance II**: 40% damage reduction
- **Regeneration I**: Slow health recovery

**Visual Feedback:**
- End rod particle trail behind player
- Speed lines (gust particles) around player
- Actionbar message: "⚡ LAST STAND - RETREAT TO SURVIVE!"
- Heartbeat sound effect (pitch increases as health drops)

**Duration:**
- Continuous while conditions are met
- Automatically deactivates when health > 30% OR moving away from spawn OR standing still

### 2. Distance-Based Death Penalties

#### Zone 1 (0-1999 blocks): Normal Death
- Standard Minecraft death mechanics
- Items remain in place
- No additional penalties

#### Zone 2 (2000-4999 blocks): Moderate Penalty
- **Item Scattering**: 15-block radius (configurable)
- **XP Loss**: 25% of current levels (configurable)
- **Death Message**: "§cYou died far from home..."
- **Visual Effects**: Smoke particles, cave ambience sound
- **Spawn Compass**: Points to death location (3 minutes)

#### Zone 3 (5000-7999 blocks): Heavy Penalty
- **Item Scattering**: 25-block radius (configurable)
- **XP Loss**: 50% of current levels (configurable)
- **Mob Empowerment**: All hostile mobs within 80 blocks receive:
  - Strength I (5 minutes, configurable)
  - Speed I (5 minutes, configurable)
  - Red angry villager particle aura
- **Corruption Zone**:
  - 5-8 wither roses spawn near death location
  - Soul fire flame particles
- **Death Message**: "§4You perished in the deep wastes..."
- **Visual Effects**: Soul fire flames, wither sounds
- **Spawn Compass**: Points to death location (2 minutes)

#### Zone 4 (8000+ blocks): Extreme Penalty
- **Item Scattering**: 40-block radius (configurable)
- **Item Deletion**: 10% chance per item to vanish permanently (configurable)
  - Important items NEVER deleted: Totem of Undying, Elytra
- **XP Loss**: 75% of current levels (configurable)
- **Heavy Mob Empowerment**: All hostile mobs within 80 blocks receive:
  - Strength II (10 minutes, configurable)
  - Speed II (10 minutes, configurable)
  - Resistance I (10 minutes, configurable)
  - Red angry villager particle aura
- **Grave Marker Structure**:
  - 3x3 netherrack platform at death location
  - Soul fire in center
  - Sign with player name + death distance
  - Persists for 30 minutes then auto-removes
- **Respawn Debuff**: Weakness I for 60 seconds after respawning
- **Death Message**: "§4§l⚠ YOU DIED AT THE EDGE OF THE WORLD"
- **Visual Effects**: Soul fire flames + lava particles, wither spawn sound
- **Spawn Compass**: Points to death location (1 minute only)

### 3. Retreat Achievement

**"Lived to Fight Another Day"** (Challenge)
- **Requirements**:
  - Successfully retreat while below 20% health (4 hearts)
  - Starting distance: 5000+ blocks from spawn
  - Maintain retreat direction for 30 seconds (600 ticks)
- **Reward**:
  - 100 XP
  - Survivor's Token (special item - planned feature)
- **Icon**: Golden Apple
- **Parent**: "distance_5000" advancement

### 4. Survivor's Token (Planned Feature)
- Granted when earning "Lived to Fight Another Day" achievement
- One-time emergency heal item
- Right-click to use when in dire need
- *Note: Item implementation pending*

## Configuration

All retreat mechanics can be configured in `config/going_the_distance.json`:

```json
{
  "retreatMechanicsEnabled": true,
  "deathPenaltiesEnabled": true,
  "lastStandHealthThreshold": 0.3,
  "zone2ScatterRadiusMultiplier": 1.0,
  "zone3ScatterRadiusMultiplier": 1.0,
  "zone4ScatterRadiusMultiplier": 1.0,
  "zone2XpLossPercent": 0.25,
  "zone3XpLossPercent": 0.50,
  "zone4XpLossPercent": 0.75,
  "zone3MobEmpowermentDuration": 300,
  "zone4MobEmpowermentDuration": 600,
  "zone4ItemDeletionChance": 0.10
}
```

### Configuration Options

| Option | Default | Description |
|--------|---------|-------------|
| `retreatMechanicsEnabled` | `true` | Enable/disable Last Stand buff system |
| `deathPenaltiesEnabled` | `true` | Enable/disable distance-based death penalties |
| `lastStandHealthThreshold` | `0.3` | Health % to activate Last Stand (0.3 = 30%) |
| `zone2ScatterRadiusMultiplier` | `1.0` | Multiplier for Zone 2 item scatter radius |
| `zone3ScatterRadiusMultiplier` | `1.0` | Multiplier for Zone 3 item scatter radius |
| `zone4ScatterRadiusMultiplier` | `1.0` | Multiplier for Zone 4 item scatter radius |
| `zone2XpLossPercent` | `0.25` | XP loss % for Zone 2 deaths (25%) |
| `zone3XpLossPercent` | `0.50` | XP loss % for Zone 3 deaths (50%) |
| `zone4XpLossPercent` | `0.75` | XP loss % for Zone 4 deaths (75%) |
| `zone3MobEmpowermentDuration` | `300` | Mob empowerment duration in seconds (Zone 3) |
| `zone4MobEmpowermentDuration` | `600` | Mob empowerment duration in seconds (Zone 4) |
| `zone4ItemDeletionChance` | `0.10` | Item deletion chance at extreme distances (10%) |

## Implementation Details

### Package Structure
```
net.joellithgow.distance.retreat/
├── RetreatData.java           - Per-player retreat state tracking
├── RetreatManager.java         - Last Stand buff system logic
└── DeathPenaltyHandler.java   - Death penalty processing
```

### Mixins
```
net.joellithgow.distance.mixin/
├── PlayerDeathItemDropMixin.java    - Triggers death penalty processing
├── PlayerRespawnMixin.java          - Applies respawn debuffs
└── EmpoweredMobParticleMixin.java   - Renders empowered mob particles
```

### Data Persistence

Player data is saved to disk at:
- `config/going_the_distance/retreat_data/{player_uuid}_retreat.json`

Data includes:
- Last Stand activation state
- Death location and zone tracking
- Successful retreat count
- Longest retreat distance
- Achievement progress

### Event Flow

**Last Stand Activation:**
1. Every 10 ticks, check player conditions
2. Calculate distance from spawn
3. Check health percentage
4. Calculate dot product of velocity vs direction to spawn
5. If all conditions met, activate/maintain Last Stand
6. Apply status effects and spawn particles
7. Track consecutive retreat ticks for achievement

**Death Processing:**
1. Player death event triggered
2. Calculate distance from spawn
3. Determine death zone (1-4)
4. Collect player inventory items
5. Apply zone-specific penalties:
   - XP loss
   - Item scattering/deletion
   - Mob empowerment
   - Visual effects
   - Grave marker creation (Zone 4)
6. Save death data to player retreat data

**Respawn:**
1. Player respawns
2. Check death zone
3. Apply Weakness debuff if Zone 4
4. Display appropriate messages

## Integration with Existing Systems

### Achievement System
- Uses existing `AdvancementManager` for granting achievements
- Retreat data tracked separately from achievement data
- Compatible with all 16 existing distance-based advancements

### Config System
- Extends existing `DistanceConfig` class
- All retreat settings in same config file as other mod settings
- Hot-reload not supported (requires server restart)

### Save System
- Integrated with existing save/load architecture
- Data saved on disconnect and server shutdown
- Automatic cleanup on player disconnect

## Technical Notes

### Performance Considerations
- Last Stand checked every 10 ticks (0.5 seconds) per player
- Grave marker cleanup runs once per world tick
- Empowered mob particle spawning limited to every 10 ticks
- Item scattering uses efficient single-pass algorithm

### Edge Cases Handled
- Null player/world checks
- Empty inventory handling
- Important item protection (totems, elytra never deleted)
- Grave marker placement on solid ground
- Empowered mob expiration tracking

### Known Limitations
- Survivor's Token item not yet implemented (placeholder in code)
- Spawn compass feature mentioned but not implemented
- Item scattering doesn't use vanilla death drop system (custom implementation)
- Death messages sent to player only (not broadcast)

## Testing Checklist

- [ ] Last Stand activates when below 30% health and moving toward spawn
- [ ] Last Stand deactivates when moving away or health recovers
- [ ] Visual effects (particles, sounds) appear during Last Stand
- [ ] Zone 2 death: Items scatter 15 blocks, lose 25% XP
- [ ] Zone 3 death: Items scatter 25 blocks, lose 50% XP, mobs empowered
- [ ] Zone 4 death: Items scatter 40 blocks, lose 75% XP, grave marker created
- [ ] Zone 4 death: Some items deleted (10% chance)
- [ ] Zone 4 respawn: Weakness I debuff applied
- [ ] Empowered mobs show red particle aura
- [ ] Grave markers persist 30 minutes then auto-remove
- [ ] Achievement "Lived to Fight Another Day" granted after successful retreat
- [ ] Config changes apply after server restart
- [ ] Player data saves on disconnect
- [ ] All data saves on server shutdown

## Future Enhancements

1. **Survivor's Token Item**
   - Custom item with emergency heal functionality
   - One-time use
   - Given as achievement reward

2. **Spawn Compass Feature**
   - Compass pointing to death location
   - Duration varies by zone
   - Auto-updates as player moves

3. **Death Statistics**
   - Track deaths per zone
   - Calculate retreat success rate
   - Leaderboard integration

4. **Visual Enhancements**
   - Shader effects during Last Stand
   - Custom death screen messages
   - Zone-specific grave marker designs

5. **Difficulty Scaling**
   - Penalties increase with multiple deaths in same zone
   - Grace period after death to prevent spiral
   - Hardcore mode with permanent item loss

## Credits

- Inspired by Halo's tactical retreat mechanics
- Part of "He's Going the Distance" mod by joellithgow
- Built with Fabric API 1.21.4
