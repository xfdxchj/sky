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
- The current `SkyBlockWorldResolver` still identifies the SkyBlock world by checking whether the biome at `(0,64,0)` is `THE_VOID`. That is a legacy assumption and is unsuitable as the sole check for the integrated Hub map.
- The current `HubManager` still requires a Hub entry in `MapRegistry` and a completed `MapWorldData` assembly record. That is the old structure-assembly path and does not yet recognize the integrated save.
- The current `WarpManager` also depends on the void-world resolver, so it will reject the integrated world unless world recognition is updated.
- The private-island allocator currently starts at `(8192,8192)`, uses a 512-block grid and builds at Y=270. That position has not been proven clear of the integrated save. Do not enable allocation there until occupied-chunk collision checks are implemented and tested.
- Keep the old NBT structure slicing / `MapRegistry` / `MapAssemblyManager` path for independent structures only.

## Required next work

1. Inspect the five flagged chunk entries without modifying the source save.
2. Implement explicit integrated-world identification/opt-in; ordinary Minecraft worlds must not be redirected.
3. Remove Hub runtime's dependency on completed structure assembly and use a measured spawn stored for the integrated save.
4. Register only destinations whose actual bounds and safe landing points have been measured in-game.
5. Make private-island allocation reject every candidate overlapping occupied map chunks, not merely old structure-assembly reservations.
6. Test first join at Hub, Hub return, all enabled warps, private-island creation as an explicit action, rejoin-to-Hub, and return-home in Minecraft 1.21.1.

Build or scanner success alone does not establish those in-game behaviors.
