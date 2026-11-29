# Integrated World Save: Minecraft 1.21.1 Compatibility and Runtime Integration

## Confirmed project decision

The project owner confirms that the uploaded integrated world save can be opened directly
in Minecraft 1.21.1. **Do not perform a version conversion or DataFixer migration as a
routine project step.** The earlier migration procedure is superseded by this document.

Keep `worlds/integrated/` as the source map. Before any testing, make a separate working
copy so that game saves and test runs cannot alter the repository source.

## Map invariants

The map is one ordinary vanilla world save. It contains Hub and ten public destinations
at separated coordinates in the same Overworld. Travel between them is by teleportation.
The map must remain independently openable without SkyBlockRPG.

Preserve these supplied destination anchors exactly:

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

These are destination anchors, not measured build boundaries or safe player spawn points.
Do not slice, paste, relocate, regenerate, or rebuild these regions.

## Required checks (without conversion)

1. Copy the world save to a disposable test directory. Keep the repository copy unchanged.
2. Open that copy directly in vanilla Minecraft 1.21.1, without Fabric or SkyBlockRPG.
3. Confirm the world loads and visit each supplied destination at its original coordinates.
4. Check important terrain, structures, containers, signs, block entities, entities, maps,
   and lighting. Record any warnings or missing-content messages from the game log.
5. Run the repository's read-only scanner on the source or test copy:
   ```powershell
   python tools/inspect_world_save.py worlds/integrated --output reports/integrated_world_audit.json
   python tools/inspect_world_save.py worlds/integrated --deep --output reports/integrated_world_audit_deep.json
   ```
   The scanner is for inventorying chunk coordinates, chunk payload health, DataVersion,
   section heights and block/entity metadata. Its DataVersion output is diagnostic only;
   it is not a reason to convert a save that the owner has confirmed opens in 1.21.1.
6. Measure the actual Hub safe spawn, each destination's usable bounds, portal positions,
   and safe warp landing points in-game. Do not infer Y coordinates or bounds from the
   supplied X/Z anchors.
7. Open another copy with Fabric 1.21.1 + SkyBlockRPG. Verify world recognition and
   teleportation before enabling first-join Hub routing.
8. Check the private-island allocation volume against the actual occupied map chunks and
   protected destination bounds.

## Runtime integration rules

- Recognize the selected SkyBlock save using explicit metadata/marker plus structural
  validation; do not rely only on the biome at `(0,64,0)`.
- Use the existing WarpManager for same-world teleportation between destinations.
- First join goes to Hub only after the Hub safe landing position has been measured.
- Private Island creation remains an explicit player action. Never auto-create an island.
- Rejoining returns the player to Hub; the existing private island remains persistent.
- Keep map files independent from the mod JAR. The user installs the save as a normal
  Minecraft world.
- Do not enable placeholder/test warp locations as production destinations.

## Current status

The repository has a read-only world scanner and this integration checklist. The map has
not yet been independently visited in-game by this assistant, and exact bounds, Hub spawn,
portal coordinates and safe landing positions are still unverified in the repository
audit. No conversion is planned unless a later reproducible 1.21.1 loading failure proves
one is necessary.
