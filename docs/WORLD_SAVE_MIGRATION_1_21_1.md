# Integrated World Save Migration to Minecraft 1.21.1

## Decision

The integrated map save is allowed to be migrated to the project's target version,
Minecraft Java 1.21.1. The checked-in source at `worlds/integrated/` is immutable
input. Never let Minecraft open or upgrade that source directory in place.

Migration must preserve the supplied Overworld coordinates for Hub and all ten
public destinations. Do not relocate, merge, slice, paste, or regenerate their
terrain as part of version migration.

## Required migration pipeline

1. **Freeze the source**
   - Keep the original repository copy unchanged.
   - Record the source commit SHA and a file manifest (relative path, size, SHA-256).
   - Exclude transient `session.lock`; do not copy a running world's lock file.
   - Keep the original playerdata/stats/advancements outside the clean distribution
     copy unless there is an explicit reason to preserve them.

2. **Create a migration working copy**
   - Copy `worlds/integrated/` to a separate local directory, for example
     `migration/skyblock-1.21.1/`.
   - Keep a second untouched backup of that copy before first launch.
   - Do not run the migration against the only copy.

3. **Run the official Minecraft DataFixer**
   - Launch the copied world once using an unmodded Minecraft Java 1.21.1 profile.
   - Allow the game to finish converting the world. Do not interrupt the first load
     or save.
   - If Minecraft reports missing/incompatible data packs, first preserve a copy
     of the warning and determine whether the pack is required. Do not blindly
     discard unknown data.
   - Do not use a third-party NBT editor to rewrite DataVersion values manually.
   - Close the world cleanly, then confirm the saved `level.dat` reports the 1.21.1
     DataVersion (3955) and that stored chunk DataVersions have been upgraded.

4. **Audit the migrated copy**
   - Run `tools/inspect_world_save.py` in normal and `--deep` modes on the
     migrated copy.
   - Compare source and migrated chunk occupancy by dimension and region.
     Existing terrain chunk coordinates must remain unchanged; a change in
     DataVersion is expected, a change in occupied chunk positions is not.
   - Check all 11 supplied destination clusters, including neighboring region
     files. Do not infer exact build bounds from the anchor coordinates alone.
   - Investigate all corrupt/missing chunk payloads, external chunk references,
     unknown block/entity IDs, and data-fixer warnings before using the map.
   - Confirm Nether/End content separately; the presence of dimension metadata
     does not prove those dimensions contain terrain.

5. **Validate in vanilla 1.21.1 before the mod**
   - Open the migrated copy without Fabric or SkyBlockRPG.
   - Visit Hub and each destination at its original coordinates.
   - Check terrain, structures, block entities, signs, containers, entities,
     maps, and lighting around the populated areas.
   - Verify world border and world spawn. Set the map's Hub spawn only after a
     real safe landing location has been inspected in-game.
   - Capture screenshots and game logs for any conversion warnings or damaged
     structures.

6. **Validate with Fabric 1.21.1 + SkyBlockRPG**
   - Only after vanilla validation, open another copy with Fabric and the mod.
   - Confirm the mod recognizes the integrated save using explicit metadata and
     structural checks, not only a biome check at `(0,64,0)`.
   - Enable Hub-first-join routing only after the Hub safe spawn is confirmed.
   - Verify each warp stays within this same Overworld and lands on a safe,
     measured position.
   - Verify private-island allocation cannot overlap any occupied public-map
     chunks or protected destination bounds.

## Coordinate invariants

The following user-supplied anchor coordinates are immutable during migration:

| Destination | X | Z |
|---|---:|---:|
| Hub | 0 | 0 |
| Gold Mine | 10000 | 10000 |
| Deep Caverns | 20000 | 10000 |
| Dwarven Mines | 30000 | 10000 |
| Crystal Hollows | 40000 | 10000 |
| The Park | 10000 | 20000 |
| Spider's Den | 20000 | 20000 |
| The End | 30000 | 20000 |
| Crimson Isle | 40000 | 20000 |
| Farming Islands | 10000 | 30000 |
| Dungeon Hub | 20000 | 30000 |

These are anchors, not verified destination boundaries or player spawn positions.
All travel between public destinations is teleportation within the same world.

## Acceptance criteria

Migration is not complete merely because the world opens once. It is accepted only
when:

- the migrated world reports Minecraft 1.21.1 / DataVersion 3955;
- all original occupied terrain chunk coordinates are preserved;
- all chunk payloads decode without unexplained errors;
- the 11 destinations load and their important structures/block entities remain
  intact in vanilla 1.21.1;
- the Nether and End are independently checked;
- a measured safe Hub spawn and destination landing points are recorded;
- a Fabric + mod test confirms world detection, warps, and non-overlapping private
  island allocation;
- the original source save remains unchanged and recoverable.

## Current status

This document records the approved migration approach. It does not claim that the
map has already been converted or tested. The repository scanner is read-only and
does not perform Minecraft DataFixer conversion; conversion must be performed by
Minecraft 1.21.1 itself on a working copy.
