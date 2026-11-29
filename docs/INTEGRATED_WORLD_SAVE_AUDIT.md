# Integrated SkyBlock World Save Audit

## Scope and result

A read-only audit was run by GitHub Actions workflow **Integrated World Save Audit**:

- Workflow run: [46278690923](https://github.com/xfdxchj/sky/actions/runs/46278690923)
- Audited commit: `5c552f43c3e017033ab0798a6cc55b8a829f8ba6`
- Result: workflow completed successfully; both the default and deep scan steps completed and the report artifact was uploaded.
- Artifact: `integrated-world-save-audit` (contains `integrated_world_audit.json` and `integrated_world_audit_deep.json`).

The workflow success means the scanner ran and produced reports. It does **not** mean Minecraft runtime compatibility or every chunk payload was clean.

The project owner has confirmed that this integrated save can be opened directly in Minecraft 1.21.1. Treat that as the current operational premise: **do not run a separate world-conversion pipeline or rebuild the map**. The scan below describes the repository copy at the audited commit, not any local copy that Minecraft may subsequently have saved.

## Scan findings

### World metadata

| Field | Observed value |
|---|---|
| `level.dat` DataVersion | 2584 |
| Version name / id | 1.16.4 / 2584 |
| Level name | `hypixel.net` |
| World spawn metadata | `(0, 96, 0)` |
| Dimension keys in world-gen settings | Overworld, Nether, End |
| Enabled data packs | `vanilla`, `mod:forge`, `mod:wdl` |

The metadata above is what the repository's original `level.dat` reports. It is not a reason to reject the owner's direct-open confirmation. The world spawn metadata at `(0,96,0)` is also **not** yet a verified safe player landing point; floor, headroom, orientation and actual Hub entry point still need in-game confirmation.

### Region and chunk scan

- 135 Overworld terrain MCA files found.
- 135 / 135 region files passed the scanner's region-header/location-table checks.
- 60,188 occupied chunk locations were recorded.
- 60,183 chunk payloads were successfully decompressed and had their NBT inspected.
- Five chunk payload entries were flagged by the deep scanner for an invalid length relative to their allocated sector count:

| Chunk X | Chunk Z | Region file |
|---:|---:|---|
| 1232 | 1236 | `region/r.38.38.mca` |
| 1883 | 624 | `region/r.58.19.mca` |
| 1868 | 630 | `region/r.58.19.mca` |
| 1891 | 625 | `region/r.59.19.mca` |
| 2517 | 663 | `region/r.78.20.mca` |

These five entries need targeted inspection. The report does not establish whether they are genuinely damaged chunks, unusual allocation metadata, or a scanner edge case. Do not delete or rewrite them automatically. The remaining 60,183 chunks all reported DataVersion 2584 in this scan.

The occupied Overworld chunk envelope is approximately X = -672 to 41,504 and Z = -688 to 30,336 (maximum values exclusive). This is a global envelope only; it includes separated map clusters and is not a playable-region boundary.

Clustering adjacent region files produces eleven separate occupied map clusters. Their conservative chunk-derived X/Z envelopes (maximum values exclusive) are:

| Destination | Min X | Max X (exclusive) | Min Z | Max Z (exclusive) |
|---|---:|---:|---:|---:|
| Hub | -672 | 576 | -688 | 560 |
| Gold Mine | 9488 | 10464 | 9152 | 10432 |
| Deep Caverns | 19632 | 20448 | 9568 | 10480 |
| Dwarven Mines | 29424 | 30672 | 9472 | 10528 |
| Crystal Hollows | 39568 | 41504 | 9648 | 11504 |
| The Park | 9120 | 10432 | 19456 | 20496 |
| Spider's Den | 18896 | 20576 | 18928 | 20608 |
| The End | 28832 | 30432 | 19184 | 20432 |
| Crimson Isle | 39600 | 40432 | 19600 | 20432 |
| Farming Islands | 9632 | 10784 | 28992 | 30336 |
| Dungeon Hub | 19504 | 20416 | 29584 | 30480 |

These are conservative envelopes of occupied chunk coordinates, not exact walkable/buildable boundaries. The runtime now uses them as full-height no-build reservations for private-island allocation.

### Repository hygiene

The audited save contains:
- `session.lock`;
- one playerdata file;
- one stats JSON;
- one advancements JSON;
- `serverconfig/forge-server.toml`.

These are repository-cleanliness and provenance concerns, not blockers for the runtime architecture. Before redistributing the save, review whether player-specific files and the lock file should be excluded, whether the Forge config is needed, and whether the map's redistribution permission is established.

## Confirmed destination reference coordinates

The owner supplied these reference points in block coordinates:

| Destination | X | Z | Expected MCA region |
|---|---:|---:|---|
| Hub | 0 | 0 | r.0.0 |
| Gold Mine | 10000 | 10000 | r.19.19 |
| Deep Caverns | 20000 | 10000 | r.39.19 |
| Dwarven Mines | 30000 | 10000 | r.58.19 |
| Crystal Hollows | 40000 | 10000 | r.78.19 |
| The Park | 10000 | 20000 | r.19.39 |
| Spider's Den | 20000 | 20000 | r.39.39 |
| The End | 30000 | 20000 | r.58.39 |
| Crimson Isle | 40000 | 20000 | r.78.39 |
| Farming Islands | 10000 | 30000 | r.19.58 |
| Dungeon Hub | 20000 | 30000 | r.39.58 |

MCA region coordinates are `floor(blockX / 512)` and `floor(blockZ / 512)`. The scan confirms occupied region clusters around the supplied references. These coordinates are **not** measured boundaries, safe landing positions or spawn coordinates.

All destinations remain in one integrated Overworld. Preserve their coordinates and use teleportation between them. Do not split them into separate worlds, slice/paste them into a new void world, or shift their positions.

## Runtime decisions

- `worlds/integrated/` is the production map source; the map remains an ordinary world save that does not depend on the mod to open.
- Do not perform a routine conversion or DataFixer migration as a project step. Use a working copy for in-game tests so the repository source remains untouched.
- `SkyBlockWorldResolver` now accepts an explicit persistent world marker and retains the legacy void-world preset for backward compatibility. An operator enables the marker with `/skyblock hub enable-world`; ordinary worlds are not claimed automatically.
- `HubManager` now stores and validates a safe spawn directly in the integrated Overworld; it no longer requires a completed `MapRegistry` assembly record.
- Hub POI anchors and NPC placement no longer require the old Hub structure-assembly bounds. Operators must stand at real in-world positions and record them; wiki/reference coordinates are not treated as runtime anchors.
- `WarpManager` uses the updated resolver, so it can operate in the explicitly marked integrated Overworld once real destination warps are registered and enabled.
- `IntegratedWorldMapBounds` now reserves all eleven scanned map-cluster envelopes across the full build height. `PrivateIslandManager` rejects candidate island footprints that overlap these reservations. The existing first slot at `(8192,8192)` is outside the scanned public-map envelopes, but in-game generation and safety still require testing.
- Keep the old NBT structure slicing / `MapRegistry` / `MapAssemblyManager` path for independent structures only.

## Required next work

1. Inspect the five flagged chunk entries without modifying the source save.
2. In the integrated save, an operator runs `/skyblock hub enable-world`, stands at the actual safe Hub entrance, then runs `/skyblock hub setspawn`.
3. Measure destination landing positions and register only warps whose safe floor/headroom and unlock requirements are verified.
4. Measure/record Hub POI anchors before placing NPCs; do not bulk-place NPCs at unverified reference coordinates.
5. Test first join at Hub, Hub return, each enabled warp, private-island creation as an explicit action, rejoin-to-Hub, and return-home in Minecraft 1.21.1.
6. Inspect the five flagged chunk payload entries separately. Do not automatically delete or rewrite them.

Build or scanner success alone does not establish those in-game behaviors.
