# Safe Haven System - Quick Start Guide

## Testing the Safe Haven System

### 1. Starting the Game

```bash
./gradlew runClient
```

### 2. Finding Your First Safe Haven

**Method 1: Normal Exploration**
1. Create a new world or load an existing one
2. Travel 2000+ blocks from spawn (0, 0)
3. Look for a tall blue light beam in the sky
4. When within 200 blocks, you'll see: "You sense sanctuary nearby..."
5. Follow the beam to the structure

**Method 2: Direct Teleport (Testing)**
```
/tp @s 2500 ~ 0
```
This will teleport you to approximately where a Safe Haven should generate.

### 3. Entering a Safe Haven

When you enter the 50-block radius around the structure:
- You'll hear a bell chime sound
- Message appears: "Safe Haven - You feel a sense of calm wash over you..."
- Action bar shows: "Safe Haven Discovered!" (first time only)
- You'll receive Regeneration I buff (heart particles)
- Hostile mobs will stop attacking you

### 4. What to Expect Inside

**Structure Features:**
- 10x10 stone brick platform
- 4 corner pillars (5 blocks tall)
- Glowstone and sea lantern lighting
- Central beacon with light beam
- Supply chest with loot

**Safe Zone Effects:**
- Continuous health regeneration
- No hostile mob spawns
- Existing mobs become passive
- Enchant table particles at perimeter (every 5 seconds)
- Vertical light beam (visible from distance)

**Loot in Chest:**
- Food (bread, cooked beef, or golden carrots depending on distance)
- 32-64 torches
- Building blocks (cobblestone, planks)
- Iron equipment (20% chance at 2000+ blocks)
- Diamond equipment (30% chance at 8000+ blocks)
- Enchanted books (10% chance at 3000+ blocks)
- Ender pearls (15% chance at 4000+ blocks)
- Golden apples (5% chance at 5000+ blocks)

### 5. Leaving a Safe Haven

When you exit the 50-block radius:
- Message appears: "Leaving Safe Haven - The dangers return..."
- Regeneration buff expires
- Normal mob spawning resumes
- Combat difficulty returns

## Testing Different Distances

### Close Haven (2000-2999 blocks)
```
/tp @s 2500 ~ 0
```
- Basic loot (bread, iron gear chance)
- Standard structure

### Mid Haven (5000-5999 blocks)
```
/tp @s 5000 ~ 0
```
- Better loot (golden carrots, ender pearls)
- Golden apple chance

### Far Haven (8000+ blocks)
```
/tp @s 8500 ~ 0
```
- Best loot (diamond equipment, enchanted golden apple chance)
- Maximum supplies

## Configuration Testing

Edit `config/going_the_distance.json`:

### Disable Safe Havens
```json
{
  "safeHavensEnabled": false
}
```

### Larger Safe Zones
```json
{
  "safeZoneRadius": 100
}
```

### More Frequent Havens
```json
{
  "safeHavenInterval": 1500
}
```

### Stronger Regeneration
```json
{
  "regenerationAmplifier": 1
}
```

After editing config, restart the game for changes to take effect.

## Checking Logs

Watch for these log messages:

**Initialization:**
```
[going_the_distance] Safe Haven system initialized!
[going_the_distance] Safe havens will spawn every 2500 blocks
[going_the_distance] Safe zone radius: 50 blocks
```

**Generation:**
```
[going_the_distance] Generated Safe Haven at [x, y, z] (distance: X blocks)
[going_the_distance] Registered Safe Haven at [x, y, z] in world minecraft:overworld
```

**Player Events:**
```
[going_the_distance] Player <name> discovered Safe Haven at [x, y, z]
[going_the_distance] Player <name> entered safe zone at [x, y, z]
[going_the_distance] Player <name> left safe zone
```

## Debug Mode

For more detailed logging, check:
```
run/logs/latest.log
```

Filter for "Safe Haven" or "safe zone" messages.

## Common Test Scenarios

### Scenario 1: Structure Generation
1. Teleport to 2500, 0: `/tp @s 2500 ~ 0`
2. Wait a few seconds (structures generate when you're within 100 blocks)
3. Look for the stone brick platform and light beam
4. Verify chest has loot appropriate for distance

### Scenario 2: Safe Zone Protection
1. Find or teleport to a Safe Haven
2. Enter the safe zone (within 50 blocks)
3. Verify Regeneration I buff appears
4. Spawn hostile mobs nearby: `/summon zombie ~ ~ ~10`
5. Verify mobs don't attack you while in safe zone
6. Exit safe zone and verify mobs become hostile again

### Scenario 3: Detection System
1. Teleport near a Safe Haven (but not too close): `/tp @s 2400 ~ 0`
2. Wait for "sanctuary nearby" message (appears within 200 blocks)
3. Move toward the light beam
4. Enter the structure
5. Verify "Safe Haven Discovered!" message on first entry

### Scenario 4: Multiple Havens
1. Discover first haven at ~2500 blocks
2. Travel to ~5000 blocks: `/tp @s 5000 ~ 0`
3. Find second haven (should have better loot)
4. Travel to ~7500 blocks: `/tp @s 7500 ~ 0`
5. Find third haven (should have even better loot)
6. Verify each haven is tracked separately

### Scenario 5: Mob Spawn Prevention
1. Enter a Safe Haven safe zone
2. Wait for night time: `/time set night`
3. Verify no hostile mobs spawn inside 50-block radius
4. Exit safe zone
5. Verify normal mob spawning resumes outside

## Visual Checks

### Light Beam
- Should extend 50+ blocks skyward
- Blue END_ROD particles ascending
- GLOW particles for shimmer effect
- Visible from 300 blocks away

### Perimeter Particles
- Enchant table particles appear every 5 seconds
- Form a circle around the 50-block perimeter
- Purple/blue magical effect

### Structure Appearance
- Clean stone brick platform
- 4 prominent corner pillars
- Well-lit with glowstone and sea lanterns
- Central beacon clearly visible

## Performance Checks

### Frame Rate
- No significant FPS drops when near havens
- Light beam particles should be smooth
- No lag when entering/exiting safe zones

### Console Warnings
- No error messages related to safe havens
- No warnings about missing blocks or items
- Mixin applies cleanly (check startup logs)

## Compatibility Checks

### Wave System
1. Travel to 3000+ blocks (wave system active)
2. Find a Safe Haven
3. Wait for wave to start
4. Verify you can enter safe zone during wave
5. Verify reduced spawning during breathing room period

### Squad System
1. Outside a safe zone, verify squads spawn normally
2. Inside a safe zone, verify no squads spawn
3. Exit safe zone, verify squad spawning resumes

### Champion System
1. Outside a safe zone, verify champions can spawn
2. Inside a safe zone, verify no champions spawn
3. Exit safe zone, verify champion spawning resumes

## Known Working Commands

```bash
# Teleport to distances where havens should generate
/tp @s 2500 ~ 0   # First tier haven
/tp @s 5000 ~ 0   # Mid tier haven
/tp @s 7500 ~ 0   # High tier haven
/tp @s 10000 ~ 0  # Max tier haven

# Set time for visibility testing
/time set day     # Test structure visibility
/time set night   # Test light beam visibility

# Test mob behavior
/summon zombie ~ ~ ~10
/summon skeleton ~ ~ ~10
/summon creeper ~ ~ ~10

# Clear effects to test regeneration
/effect clear @s

# Check coordinates
/tp ~ ~ ~
```

## Troubleshooting

### Haven Not Generating
- Ensure you're 2000+ blocks from spawn
- Wait a few seconds (checks every 20 ticks)
- Check config: `safeHavensEnabled` must be `true`
- Try teleporting directly to expected position

### Safe Zone Not Working
- Verify you're within 50 blocks of center
- Check for Regeneration I effect in inventory screen
- Ensure config: `safeZoneRadius` is set correctly
- Check logs for any errors

### Light Beam Not Visible
- Must be within 300 blocks of haven
- Particles update every second
- Try different graphics settings
- Verify particles are enabled in video settings

### Loot Chest Empty
- Chest generates during structure creation
- Check if you're at correct distance (2000+ blocks)
- Verify chest block is present (look for wooden chest texture)
- Try breaking and replacing chest

### Mob Spawn Prevention Not Working
- Mixin must be properly registered (check startup logs)
- Only affects NATURAL spawn reasons
- Spawner mobs and command-spawned mobs still spawn
- Check you're actually inside 50-block radius

## Success Criteria

A successful implementation should show:
1. Structure generates at expected locations
2. Light beam is clearly visible from distance
3. Safe zone provides regeneration buff
4. Hostile mobs don't naturally spawn inside
5. Existing mobs lose aggro when player enters
6. Chest contains appropriate loot for distance
7. Detection messages appear at correct ranges
8. Discovery tracking works across sessions
9. No performance issues or errors
10. Compatible with existing mod systems

## Next Steps After Testing

Once basic functionality is confirmed:
1. Test at extreme distances (15,000+ blocks)
2. Test with multiple players (server environment)
3. Test persistence across server restarts
4. Test with other mods (compatibility)
5. Gather feedback on balance (loot quality, spawn frequency)
6. Consider adding guardian mob clusters
7. Consider achievement integration
8. Consider structure variants for different biomes

## Quick Commands Reference

```bash
# Build and run
./gradlew runClient

# Build only
./gradlew build

# Clean build
./gradlew clean build

# View logs
tail -f run/logs/latest.log | grep -i "safe haven"
```

## Support

For issues or questions:
1. Check `SAFE_HAVEN_IMPLEMENTATION.md` for detailed documentation
2. Review console logs in `run/logs/latest.log`
3. Verify configuration in `config/going_the_distance.json`
4. Check mixin is registered in `going_the_distance.mixins.json`
