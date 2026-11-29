# SkyBlock World and Teleport Architecture

## Current world model: one integrated vanilla save

The project now has a user-provided integrated world save at `worlds/integrated/`.
It contains Hub and the public destinations at separated coordinates in one
Minecraft Overworld. This replaces the earlier plan to reconstruct the world by
placing each public island at a new project-selected origin in a generated void
world.

The map is an ordinary Minecraft save and must remain independently openable
without the mod. The mod is installed alongside it and supplies SkyBlock gameplay,
not the terrain itself.

See [Integrated World Save Audit](INTEGRATED_WORLD_SAVE_AUDIT.md) for what has
been confirmed and what still requires binary/in-game inspection.

## Coordinate layout

The supplied coordinates are the destination reference points inside the same
world. They must be preserved; they are not origins for separate dimensions or
separate save files.

| Destination | X | Z | Entry / progression |
|---|---:|---:|---|
| Hub | 0 | 0 | First join |
| Gold Mine | 10000 | 10000 | Hub warp / portal |
| Deep Caverns | 20000 | 10000 | Gold Mine / warp |
| Dwarven Mines | 30000 | 10000 | Unlock + warp |
| Crystal Hollows | 40000 | 10000 | Unlock + warp |
| The Park | 10000 | 20000 | Hub warp / portal |
| Spider's Den | 20000 | 20000 | Hub warp / portal |
| The End | 30000 | 20000 | Hub warp / portal |
| Crimson Isle | 40000 | 20000 | Unlock + warp |
| Farming Islands | 10000 | 30000 | Hub warp / portal |
| Dungeon Hub | 20000 | 30000 | Hub warp / portal |

These coordinates are references supplied for the integrated save. They are not
verified safe landing points or full region bounds. Exact bounds, ground height,
safe spawn position and facing direction must be measured from actual chunks
before enabling player-facing warps.

MCA region coordinates are `floor(X / 512)` and `floor(Z / 512)`; the
repository's committed region filenames show occupied clusters around the
supplied anchors. That is a useful consistency check, not a substitute for
decoding chunk NBT.

## Runtime model

- One active integrated Overworld contains all public map destinations.
- Players move between destinations by teleportation through the existing
  `WarpManager`; the large coordinate gaps are intentional and are not meant
  to be walked.
- Keep the existing RegionRegistry, WarpRegistry/WarpManager, ConnectionRegistry,
  NPC/quest systems and destination metadata. Do not create parallel managers.
- Destination records must include id, dimension, actual bounds, safe landing
  XYZ, yaw/pitch, unlock state and map provenance.
- A warp is enabled only after its destination's bounds and safe landing point
  have been measured and validated.
- Never teleport to an arbitrary destination origin or guessed Y coordinate.
- Do not create one dimension or one save per region. Do not slice/paste these
  regions into a new void world.
- Nether/End dimensions should only be used if the save audit confirms they
  contain intended content and the gameplay design explicitly uses them.

## Player flow

1. A new player enters the integrated world at the measured Hub spawn.
2. The player remains in Hub until choosing another destination.
3. Portals, NPCs, menu entries and quests all route through the same WarpManager.
4. Unbuilt or unavailable destinations remain locked/hidden; never teleport to
   an empty guessed coordinate.
5. Private Island is separate from the public destination layout:
   - if no island exists, show an explicit Create Private Island action;
   - only that action allocates/creates the island;
   - if one exists, teleport to its saved spawn;
   - rejoining returns to Hub, not automatically to the private island;
   - a Hub menu/NPC/portal allows return to the existing island.
6. The private-island allocator must reserve a verified empty area that does not
   overlap any occupied chunks or protected map bounds in the integrated save.
   Its current old grid coordinates must not be assumed safe without checking.

## World identification

The old resolver's assumption that the SkyBlock world can be recognized only
because `(0,64,0)` has the `minecraft:the_void` biome is no longer sufficient.
The integrated save may have a non-void Hub surface at that location.

Use an explicit and stable identification mechanism, for example a world-level
marker stored in the save's PersistentState after an operator confirms the
integrated map, together with structural checks that the expected destination
areas exist. Do not identify a world solely by its display name, seed, or a
single biome sample. Ordinary vanilla worlds must remain unaffected.

The save should be installed as an ordinary world. The map must not be embedded
in the mod JAR or require the mod to open. A first-run setup/validation command
may mark the save as a SkyBlock world after checking the expected areas.

## Map assets and tooling

- `worlds/integrated/` is the full world save and is the production map source.
- `worlds/structures/` remains useful for independent structures and modular
  assets, but it is not the delivery format for the integrated map.
- The existing NBT slicing and in-JAR map assembly pipeline must not be used to
  relocate or regenerate the integrated save.
- Keep community map assets opt-in / local-private until redistribution rights
  are verified. A public repository does not establish redistribution permission.
- Do not strip or overwrite map data when starting the game. Always preserve a
  backup before any world migration or DataFixer upgrade.

## Implementation sequence

### WT-0 — Read-only save audit
- Decode `level.dat` and record DataVersion, version metadata, spawn and generator.
- Inspect MCA headers and chunk NBT across all region files.
- Establish actual occupied bounds and per-destination chunk ranges.
- Check dimension payloads, entities, block entities, and compatibility warnings.
- Inspect personal playerdata, stats, advancements, session.lock and Forge residue
  before treating the public repository copy as a clean distributable asset.

### WT-1 — Integrated world recognition and Hub
- Add explicit opt-in world marking/validation; ordinary worlds must not be
  modified or redirected.
- Measure Hub's actual safe spawn and facing from the integrated chunks.
- Register Hub bounds and POIs using measured coordinates.
- Route first join to Hub only after world compatibility and spawn validation.
- Recreate missing NPCs / services through Core; do not assume map chunks contain
  entity or block-entity payloads until verified.

### WT-2 — Warp destinations
- Measure exact bounds and safe landing points for each supplied destination.
- Add destinations to the existing WarpRegistry with correct unlock conditions.
- Connect portals, NPCs and menu actions to WarpManager.
- Test round trips, unsafe landing rejection, unavailable destination behavior,
  save/reload and dimension consistency.

### WT-3 — Private Island
- Re-audit allocator bounds against occupied integrated-world chunks.
- Keep explicit island creation and persistent per-player ownership.
- Verify island spawn, protection, rejoin-to-Hub and return-home behavior.
- Never overwrite an occupied public map area.

### WT-4 — Playable navigation
- Enable only audited destinations.
- Add region discovery, NPCs, mobs, quests and resources against measured map data.
- Validate all routes and save/reload behavior in Minecraft 1.21.1.

## Explicit non-goals

- Rebuilding the supplied integrated map from structure slices.
- Relocating public regions to arbitrary new coordinates.
- Requiring players to walk between destinations.
- Creating one dimension/save per destination.
- Automatically creating a private island on first join.
- Applying SkyBlock routing or world mutations to ordinary Minecraft worlds.
