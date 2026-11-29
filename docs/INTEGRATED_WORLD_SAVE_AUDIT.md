# Integrated SkyBlock World Save Audit

## Scope and evidence

This is a repository-level structural audit of `worlds/integrated/` at commit
`14c83d3936b391c8b07cc54b0a02fb51eac380ba` (the later `6f4f7a7` commit is the
current main head at the time of this audit).

The world was committed as 205 files. The commit includes:

- `level.dat` and `level.dat_old`;
- 135 MCA region files under `region/`;
- four POI region files (not terrain-region files);
- Overworld `data/` files, map data `map_0.dat` through `map_48.dat`;
- `DIM-1/data/` and `DIM1/data/`;
- one `playerdata/<uuid>.dat`, one stats JSON and one advancements JSON;
- `session.lock`;
- `serverconfig/forge-server.toml`;
- `WorldDownloader.txt`.

The binary `level.dat` and MCA chunk payloads have not yet been decoded in this
repository-level review. The committed player statistics and advancements JSON
both contain `DataVersion: 2584`, which maps to Java Edition 1.16.4; the 1.21.1
target is DataVersion 3955. This is auxiliary player-data metadata, not a
verified `level.dat` or chunk DataVersion. It is a strong warning that the save
may originate from an older 1.16.4-era world, but must not be presented as a
confirmed world version until `level.dat` and chunks are scanned. [Data version
reference](https://minecraft.wiki/w/Data_version). `WorldDownloader.txt` records a last-save
timestamp of 2022-10-14. These are clues that the source world may be substantially
older than the 1.21.1 target, but the exact world version must be read from
`level.dat` and the chunks. Therefore the exact Minecraft DataVersion, game version,
world spawn, generator settings, block palette compatibility and per-chunk height
ranges remain **unverified**. Do not treat the presence of `level.dat` as proof of
1.21.1 compatibility.

## Confirmed coordinate layout

The owner supplied these region origins in block coordinates:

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

MCA region coordinates are `floor(blockX / 512)` and `floor(blockZ / 512)`.
The committed filenames include occupied region clusters around each of these
expected anchors (including neighboring regions). This supports the supplied
layout, but filenames alone do not prove exact build boundaries or that every
chunk is populated.

**Important:** these are coordinates inside one integrated world save. They are
not independent world origins and must not be translated to new arbitrary
origins. Players should be teleported between these destination areas inside the
same Overworld. Do not slice and paste these areas into another void world.

## Public-repository hygiene

The current commit includes a creator player UUID's playerdata, statistics and
advancements, plus a transient `session.lock`. Before treating this as a
redistributable public map package:

1. Remove `session.lock` from version control.
2. Remove or anonymize `playerdata/`, `stats/` and `advancements/` unless
   intentionally part of the map and cleared of personal data.
3. Inspect `WorldDownloader.txt` for source and license/permission statements.
4. Review whether `serverconfig/forge-server.toml` is needed; it is a Forge
   residue and should not be assumed useful to the Fabric target.
5. Verify map redistribution permission. Public visibility of the repository is
   not proof of a license to redistribute the map.

## Runtime decision

The integrated save is the map. The mod supplies the gameplay systems:

- install/copy the save as an ordinary Minecraft world; it must remain openable
  without the mod;
- detect the SkyBlock save using explicit world metadata/marker and validated
  save characteristics, not a guessed biome at `(0,64,0)`;
- preserve the supplied coordinates and register destination bounds/spawns
  against measured chunk/build data;
- use the existing WarpManager to teleport between the destinations in the
  same dimension;
- keep Hub as first-join destination; do not automatically create a private
  island. Private Island creation remains an explicit player action and its
  allocated space must be checked against the integrated map's occupied bounds.

The existing NBT structure-slicing / in-JAR community-map packaging workflow is
not the correct delivery path for this integrated save. Keep it for standalone
structure assets only; do not run it to rebuild or relocate this world.

## Read-only scanner added

The repository now includes `tools/inspect_world_save.py`. Run it from the repository
root in PowerShell:

```powershell
python tools/inspect_world_save.py worlds/integrated --output reports/integrated_world_audit.json
python tools/inspect_world_save.py worlds/integrated --deep --output reports/integrated_world_audit_deep.json
```

The default pass reads `level.dat` and MCA location tables. The optional `--deep`
pass decompresses every stored chunk and inspects chunk DataVersion/status, section
heights, block-entity/entity counts and block palettes. It is read-only. The script
has been committed but has not yet been run against the 248 MB save in this session.

## Required next audit

Run the scanner against the checked-out `worlds/integrated/` directory and record:

- `level.dat` DataVersion, version name/id, world spawn and dimension/generator
  metadata;
- exact MCA occupied chunk ranges per region file and per destination cluster;
- chunk DataVersion / status distribution and missing/corrupt chunk headers;
- whether Nether/End contain actual region payloads or only metadata;
- block entities and entities at destination anchors, especially Hub NPC/service
  areas and safe landing points;
- exact destination bounds, safe spawn XYZ/yaw/pitch and portal/warp positions.

Only after that report should production Hub routing be enabled. Build success
alone cannot establish map compatibility or safe in-game spawn behavior.
