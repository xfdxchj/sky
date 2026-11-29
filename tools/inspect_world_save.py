#!/usr/bin/env python3
"""Read-only audit of a vanilla Minecraft world save (level.dat + Anvil MCA files).

Usage:
  python tools/inspect_world_save.py worlds/integrated
  python tools/inspect_world_save.py worlds/integrated --deep --output reports/integrated_world_audit.json

The default scan reads level.dat and MCA allocation tables only. --deep additionally
decompresses every in-region chunk payload and records chunk metadata, section
heights, block/entity counts and palette block IDs. No world files are modified.
"""
from __future__ import annotations

import argparse
import gzip
import json
import re
import struct
import zlib
from collections import Counter
from pathlib import Path
from typing import Any

REGION_RE = re.compile(r"^r\.(-?\d+)\.(-?\d+)\.mca$")
SECTOR_BYTES = 4096
HEADER_BYTES = 8192


class NBTError(Exception):
    pass


class NBTReader:
    def __init__(self, data: bytes):
        self.data = data
        self.pos = 0

    def take(self, size: int) -> bytes:
        if size < 0 or self.pos + size > len(self.data):
            raise NBTError(f"Unexpected end at byte {self.pos}; need {size}")
        value = self.data[self.pos:self.pos + size]
        self.pos += size
        return value

    def unpack(self, fmt: str) -> Any:
        return struct.unpack(fmt, self.take(struct.calcsize(fmt)))[0]

    def string(self) -> str:
        length = self.unpack(">H")
        return self.take(length).decode("utf-8", errors="replace")

    def payload(self, tag: int, depth: int = 0) -> Any:
        if depth > 128:
            raise NBTError("NBT nesting exceeds 128")
        if tag == 1: return self.unpack(">b")
        if tag == 2: return self.unpack(">h")
        if tag == 3: return self.unpack(">i")
        if tag == 4: return self.unpack(">q")
        if tag == 5: return self.unpack(">f")
        if tag == 6: return self.unpack(">d")
        if tag == 7:
            length = self.unpack(">i")
            if length < 0 or length > 256_000_000: raise NBTError(f"Invalid byte array length {length}")
            self.take(length)
            return {"array_length": length}
        if tag == 8: return self.string()
        if tag == 9:
            child = self.unpack(">B")
            length = self.unpack(">i")
            if length < 0 or length > 2_000_000: raise NBTError(f"Invalid list length {length}")
            if child == 0 and length: raise NBTError("Non-empty list has TAG_End element type")
            return [self.payload(child, depth + 1) for _ in range(length)]
        if tag == 10:
            result = {}
            while True:
                child = self.unpack(">B")
                if child == 0: return result
                name = self.string()
                result[name] = self.payload(child, depth + 1)
        if tag == 11:
            length = self.unpack(">i")
            if length < 0 or length > 64_000_000: raise NBTError(f"Invalid int array length {length}")
            self.take(length * 4)
            return {"array_length": length}
        if tag == 12:
            length = self.unpack(">i")
            if length < 0 or length > 64_000_000: raise NBTError(f"Invalid long array length {length}")
            self.take(length * 8)
            return {"array_length": length}
        raise NBTError(f"Unknown NBT tag {tag}")


def decode_nbt(raw: bytes) -> tuple[str, dict]:
    if raw.startswith(b"\x1f\x8b"):
        data, compression = gzip.decompress(raw), "gzip"
    elif len(raw) >= 2 and raw[0] == 0x78:
        try:
            data, compression = zlib.decompress(raw), "zlib"
        except zlib.error:
            data, compression = raw, "none"
    else:
        data, compression = raw, "none"
    reader = NBTReader(data)
    if reader.unpack(">B") != 10:
        raise NBTError("Root tag is not TAG_Compound")
    root_name = reader.string()
    root = reader.payload(10)
    return compression, {"root_name": root_name, "root": root, "uncompressed_bytes": len(data)}


def find_key(value: Any, key: str) -> Any:
    if isinstance(value, dict):
        if key in value: return value[key]
        for child in value.values():
            found = find_key(child, key)
            if found is not None: return found
    elif isinstance(value, list):
        for child in value:
            found = find_key(child, key)
            if found is not None: return found
    return None


def read_level_dat(world: Path) -> dict:
    path = world / "level.dat"
    if not path.is_file():
        return {"ok": False, "error": "level.dat is missing"}
    try:
        raw = path.read_bytes()
        compression, decoded = decode_nbt(raw)
        root = decoded["root"]
        data = root.get("Data", root) if isinstance(root, dict) else {}
        version = data.get("Version", {}) if isinstance(data, dict) else {}
        dimensions = find_key(data, "dimensions")
        if isinstance(dimensions, dict):
            dimension_keys = sorted(dimensions.keys())
        else:
            dimension_keys = []
        return {
            "ok": True, "file_bytes": len(raw), "compression": compression,
            "data_version": data.get("DataVersion") if isinstance(data, dict) else None,
            "level_name": data.get("LevelName") if isinstance(data, dict) else None,
            "version": {
                "name": version.get("Name") if isinstance(version, dict) else None,
                "id": version.get("Id") if isinstance(version, dict) else None,
                "snapshot": version.get("Snapshot") if isinstance(version, dict) else None,
            },
            "spawn": {
                "x": data.get("SpawnX") if isinstance(data, dict) else None,
                "y": data.get("SpawnY") if isinstance(data, dict) else None,
                "z": data.get("SpawnZ") if isinstance(data, dict) else None,
            },
            "game_type": data.get("GameType") if isinstance(data, dict) else None,
            "hardcore": data.get("hardcore") if isinstance(data, dict) else None,
            "world_gen_settings_dimensions": dimension_keys,
            "data_packs": data.get("DataPacks") if isinstance(data, dict) else None,
            "uncompressed_bytes": decoded["uncompressed_bytes"],
        }
    except Exception as exc:
        return {"ok": False, "error": f"{type(exc).__name__}: {exc}"}


def dimension_name(world: Path, region_file: Path) -> str:
    relative = region_file.relative_to(world)
    if relative.parts[0] == "region": return "minecraft:overworld"
    if relative.parts[0] == "DIM-1": return "minecraft:the_nether"
    if relative.parts[0] == "DIM1": return "minecraft:the_end"
    return "/".join(relative.parts[:-1])


def inspect_region(path: Path, world: Path, deep: bool) -> dict:
    raw = path.read_bytes()
    if len(raw) < HEADER_BYTES:
        raise ValueError(f"Region file shorter than 8192-byte header: {len(raw)}")
    match = REGION_RE.match(path.name)
    if not match: raise ValueError("Invalid MCA filename")
    rx, rz = int(match.group(1)), int(match.group(2))
    dimension = dimension_name(world, path)
    occupied = []
    invalid = []
    deep_errors = []
    data_versions = Counter()
    statuses = Counter()
    section_y = Counter()
    block_entities = 0
    entities = 0
    palette_blocks = Counter()
    compression_types = Counter()
    external_chunks = 0
    for index in range(1024):
        entry = raw[index * 4:index * 4 + 4]
        offset = int.from_bytes(entry[:3], "big")
        sectors = entry[3]
        if offset == 0 and sectors == 0: continue
        lx, lz = index % 32, index // 32
        cx, cz = rx * 32 + lx, rz * 32 + lz
        if offset < 2 or sectors == 0 or (offset + sectors) * SECTOR_BYTES > len(raw):
            invalid.append({"chunk_x": cx, "chunk_z": cz, "offset": offset, "sectors": sectors})
            continue
        occupied.append((cx, cz))
        if not deep: continue
        try:
            start = offset * SECTOR_BYTES
            length = int.from_bytes(raw[start:start + 4], "big")
            if length < 1 or length > sectors * SECTOR_BYTES - 4:
                raise ValueError(f"Invalid chunk payload length {length}")
            compression_byte = raw[start + 4]
            if compression_byte & 0x80:
                external_chunks += 1
                compression_types["external"] += 1
                continue
            compression = compression_byte & 0x7f
            compression_types[str(compression)] += 1
            payload = raw[start + 5:start + 4 + length]
            if compression == 1: nbt_raw = gzip.decompress(payload)
            elif compression == 2: nbt_raw = zlib.decompress(payload)
            elif compression == 3: nbt_raw = payload
            else: raise ValueError(f"Unknown compression type {compression}")
            _, decoded = decode_nbt(nbt_raw)
            root = decoded["root"]
            dv = find_key(root, "DataVersion")
            status = find_key(root, "Status")
            if isinstance(dv, int): data_versions[str(dv)] += 1
            if isinstance(status, str): statuses[status] += 1
            sections = find_key(root, "sections")
            if isinstance(sections, list):
                for section in sections:
                    if not isinstance(section, dict): continue
                    sy = section.get("Y")
                    if isinstance(sy, int): section_y[str(sy)] += 1
                    palette = find_key(section.get("block_states", {}), "palette")
                    if isinstance(palette, list):
                        for entry_state in palette:
                            if isinstance(entry_state, dict) and isinstance(entry_state.get("Name"), str):
                                palette_blocks[entry_state["Name"]] += 1
            be = find_key(root, "block_entities")
            if isinstance(be, list): block_entities += len(be)
            else:
                be = find_key(root, "TileEntities")
                if isinstance(be, list): block_entities += len(be)
            ent = find_key(root, "entities")
            if isinstance(ent, list): entities += len(ent)
        except Exception as exc:
            deep_errors.append({"chunk_x": cx, "chunk_z": cz, "error": f"{type(exc).__name__}: {exc}"})
    xs = [p[0] for p in occupied]
    zs = [p[1] for p in occupied]
    return {
        "file": str(path.relative_to(world)), "dimension": dimension,
        "region_x": rx, "region_z": rz, "file_bytes": len(raw),
        "occupied_chunks": len(occupied),
        "chunk_bounds": {
            "min_chunk_x": min(xs) if xs else None, "max_chunk_x": max(xs) if xs else None,
            "min_chunk_z": min(zs) if zs else None, "max_chunk_z": max(zs) if zs else None,
            "min_block_x": min(xs) * 16 if xs else None, "max_block_x_exclusive": (max(xs) + 1) * 16 if xs else None,
            "min_block_z": min(zs) * 16 if zs else None, "max_block_z_exclusive": (max(zs) + 1) * 16 if zs else None,
        },
        "invalid_location_entries": invalid,
        "deep": deep,
        "deep_chunk_data_versions": dict(data_versions),
        "deep_chunk_statuses": dict(statuses),
        "deep_section_y_counts": dict(section_y),
        "deep_block_entity_count": block_entities,
        "deep_entity_count": entities,
        "deep_palette_block_entries": dict(palette_blocks.most_common(100)),
        "deep_compression_types": dict(compression_types),
        "deep_external_chunk_count": external_chunks,
        "deep_errors": deep_errors,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--deep", action="store_true", help="Decompress and inspect every stored chunk")
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    world = args.world.resolve()
    if not world.is_dir(): parser.error(f"Not a world directory: {world}")
    level = read_level_dat(world)
    regions = []
    for path in sorted(world.rglob("r.*.*.mca")):
        if path.parent.name != "region" or not REGION_RE.match(path.name): continue
        try: regions.append({"ok": True, **inspect_region(path, world, args.deep)})
        except Exception as exc:
            regions.append({"ok": False, "file": str(path.relative_to(world)), "error": f"{type(exc).__name__}: {exc}"})
    grouped = {}
    for region in regions:
        if not region.get("ok"): continue
        key = region["dimension"]
        grouped.setdefault(key, {"region_files": 0, "occupied_chunks": 0, "min_chunk_x": None,
                                 "max_chunk_x": None, "min_chunk_z": None, "max_chunk_z": None})
        group = grouped[key]
        group["region_files"] += 1
        group["occupied_chunks"] += region["occupied_chunks"]
        bounds = region["chunk_bounds"]
        for axis in ("min_chunk_x", "min_chunk_z"):
            value = bounds[axis]
            if value is not None: group[axis] = value if group[axis] is None else min(group[axis], value)
        for axis in ("max_chunk_x", "max_chunk_z"):
            value = bounds[axis]
            if value is not None: group[axis] = value if group[axis] is None else max(group[axis], value)
    report = {
        "tool": "inspect_world_save.py", "world": str(world), "deep": args.deep,
        "level_dat": level, "region_file_count": len(regions),
        "region_files_ok": sum(1 for r in regions if r.get("ok")),
        "region_files_failed": sum(1 for r in regions if not r.get("ok")),
        "dimensions": grouped, "regions": regions,
        "repository_hygiene": {
            "session_lock_present": (world / "session.lock").exists(),
            "playerdata_files": len(list((world / "playerdata").glob("*.dat"))) if (world / "playerdata").exists() else 0,
            "stats_files": len(list((world / "stats").glob("*.json"))) if (world / "stats").exists() else 0,
            "advancement_files": len(list((world / "advancements").glob("*.json"))) if (world / "advancements").exists() else 0,
            "forge_server_config_present": (world / "serverconfig" / "forge-server.toml").exists(),
        },
    }
    rendered = json.dumps(report, ensure_ascii=False, indent=2)
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(rendered + "\n", encoding="utf-8")
        print(f"Wrote {args.output}; {report['region_files_ok']}/{report['region_file_count']} region files parsed")
    else:
        print(rendered)
    return 0 if level.get("ok") and report["region_files_failed"] == 0 else 2


if __name__ == "__main__":
    raise SystemExit(main())
