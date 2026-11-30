# Map Runtime and Integrated World Save

## Production map delivery

The production map is the ordinary Minecraft world save in `worlds/integrated/`.
It contains Hub and the public destinations at separated coordinates in one
Overworld. Players install/copy this save into their Minecraft saves directory
and can open it without the mod.

The mod provides SkyBlock systems and recognizes/validates the selected map save.
It must not require the integrated map to be bundled into the mod JAR.

See [Integrated World Save Audit](INTEGRATED_WORLD_SAVE_AUDIT.md) and
[SkyBlock World and Teleport Architecture](SKYBLOCK_WORLD_AND_TELEPORT_ARCHITECTURE.md).

## Integrated save rules

- Preserve all supplied world coordinates; they are internal to one world.
- Use WarpManager to teleport between regions. Do not require walking the large
  coordinate gaps.
- Do not slice/paste the integrated world into a new void world.
- Do not regenerate or overwrite existing map chunks.
- No separate conversion step is part of the workflow; the owner confirms direct opening in Minecraft 1.21.1. Test on a working copy.
- First-join Hub routing is enabled only after an operator explicitly marks the Overworld with `/skyblock hub enable-world` and records a safe landing with `/skyblock hub setspawn`.
- The eleven scanned public-map cluster envelopes are reserved across the full build height by `IntegratedWorldMapBounds`; private-island allocation rejects overlap with these reservations.

## Separate structure assets

The existing `StructureRegistry`, `MapRegistry` and
`MapAssemblyManager` remain available for independent NBT structures and
optional modular assets. Their generated in-JAR resources are not the delivery
path for `worlds/integrated/`.

Community structure assets remain opt-in for local/private builds until
redistribution permission is confirmed:

~~~powershell
.\gradlew.bat build -PincludeCommunityMaps=true
~~~

Do not use that build flag as a way to rebuild the integrated world.

## Completed runtime integration

- Added persistent explicit world opt-in: `/skyblock hub enable-world` and `/skyblock hub disable-world`.
- Updated `SkyBlockWorldResolver` to accept that marker while preserving the original void-preset fallback.
- Removed Hub spawn routing's dependency on `MapRegistry` and `MapWorldData` assembly; Hub spawn is now saved directly in the integrated Overworld.
- Hub POI anchor and NPC placement now use real positions in the marked world instead of the old assembled-map rectangle.
- Added `IntegratedWorldMapBounds` from the eleven chunk-derived map-cluster envelopes. Private island creation now rejects overlap with these public map reservations.
- `WarpManager` automatically benefits from the updated resolver; no production warp is enabled by this change because safe destination landing points have not yet been measured.

## Audit evidence

The GitHub Actions audit run [46278690923](https://github.com/xfdxchj/sky/actions/runs/46278690923) completed successfully and uploaded both shallow and deep reports. It scanned 135/135 Overworld region files and 60,188 occupied chunk locations; 60,183 chunk payloads parsed, while five entries need targeted inspection. The eleven separated map-cluster envelopes are recorded in [Integrated World Save Audit](INTEGRATED_WORLD_SAVE_AUDIT.md).

The repository copy's `level.dat` reports DataVersion 2584 / 1.16.4. The owner confirms the save opens directly in Minecraft 1.21.1; this project does not require a separate map conversion pipeline. The scanner's five flagged chunks and the actual in-game safe landing positions remain to be checked.

## Remaining runtime work

1. In the integrated save, run `/skyblock hub enable-world` as an operator.
2. Stand at the real Hub entrance and run `/skyblock hub setspawn`.
3. Visit each actual destination in-game and run `/skyblock warp set <id> <display name>` from a safe standing position. Use stable IDs such as `gold_mine`, `deep_caverns`, `dwarven_mines`, `crystal_hollows`, `the_park`, `spiders_den`, `the_end`, `crimson_isle`, `farming_islands` and `dungeon_hub`. Only these measured points appear in Fast Travel.
4. Record Hub POI anchors in-world before placing service NPCs.
5. Test first join, rejoin-to-Hub, Hub return, warps, explicit island creation and island return in Minecraft 1.21.1.
6. Inspect the five flagged chunk entries without modifying the original save.

The older Hub NBT slicing pipeline remains useful for isolated structure assets,
but its tests do not validate the integrated world save.
