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
- Keep a backup before any DataFixer/world upgrade.
- First-join Hub routing is enabled only after world identification, version
  compatibility and a measured safe Hub spawn are verified.
- Private-island allocation must be checked against actual occupied chunks.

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

## Required runtime work

1. Read-only audit `level.dat`, MCA headers and chunk NBT.
2. Add explicit integrated-world identification/validation; do not rely only on
   the biome at `(0,64,0)`.
3. Measure Hub safe spawn, bounds, POIs, portals and NPC locations.
4. Register exact destination bounds and safe landings in the existing registries.
5. Route every portal/NPC/menu/quest travel action through WarpManager.
6. Reconcile private-island allocation bounds with the occupied integrated map.
7. Verify in Minecraft 1.21.1, preserving a backup of the original map.

## Current verification status

The repository confirms that `worlds/integrated/` contains `level.dat`,
`level.dat_old`, region/POI files and the supplied destination region clusters.
The exact DataVersion, actual chunk bounds, safe spawn, block/entity contents and
1.21.1 in-game compatibility have not yet been independently verified. Do not
claim map compatibility or enable production warps until those checks pass.

The older Hub NBT slicing pipeline remains useful for isolated structure assets,
but its tests do not validate the integrated world save.
