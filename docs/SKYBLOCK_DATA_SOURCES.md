# SkyBlock Reference Data Sources

This project uses independently implemented gameplay systems and data definitions. It does not connect to Hypixel.

## Source policy

- **Item identifiers and official item metadata:** Hypixel Public API, `GET https://api.hypixel.net/v2/resources/skyblock/items`. The official API documents this as the SkyBlock item resource endpoint. It is the preferred source for item IDs, material/category, rarity, and available base stats.
- **Mob stats, areas, behavior and drops:** Hypixel SkyBlock Wiki pages (community-maintained). The official public API resource set documents items, collections and skills, but does not provide a complete mob catalogue. Each imported mob JSON therefore records its source URL, retrieval date and confidence notes.
- **External recreation projects:** HypixelRecreation is useful as an implementation/reference project, not as an uncredited data dump or code dependency. Its repository is AGPL-3.0; do not copy its implementation code into this Fabric mod without a deliberate license review.
- Do not import Hypixel textures, resource-pack assets, logos, or other proprietary assets as part of data-only imports.
- Do not silently convert unknown values to zero. Use confidence notes and explicit unknown-drop flags where the schema supports them.
- Prices and drop rates are volatile. Store retrieval dates and periodically re-check them rather than treating a snapshot as timeless truth.

## Current imported snapshot

Checked 2026-11-29.

### Items

- `aspect_of_the_end.json`: Aspect of the End, RARE, +100 Damage, +100 Strength; item ID `ASPECT_OF_THE_END`.
- `glacite_helmet.json`, `glacite_chestplate.json`, `glacite_leggings.json`, `glacite_boots.json`: four EPIC Glacite Armor pieces with per-piece stats from the armor page.
- `glacite_jewel.json`: RARE Glacite Jewel, used as the registered Glacite Walker drop.
- `ender_helmet.json`, `ender_chestplate.json`, `ender_leggings.json`, `ender_boots.json`: four EPIC Ender Armor pieces, with the current wiki's per-piece Health/Defense values and Hypixel item IDs.
- `ender_pearl.json` and `enchanted_ender_pearl.json`: COMMON Ender Pearl and the Enchanted Ender Pearl material definition.

Each imported item JSON carries `source_type`, `source_url`, `source_checked`, and (where available) `hypixel_item_id`. The current runtime parser intentionally ignores provenance fields while loading the gameplay fields.

### Mobs

- `glacite_walker.json`: Lv24, 888 HP, 1000 Defense, 300 Damage, 8 coins, 36 Combat XP; Glacite Jewel 0.5%.
- `glacite_caver.json`: Lv175, 800,000 HP, 1000 Defense, 2500 Damage, 58 coins, 262 Combat XP; Glacite Jewel 4%.
- `glacite_bowman.json`: Lv174, 750,000 HP, 1000 Defense, 2550 Damage, 58 coins, 261 Combat XP; Glacite Jewel 4%.
- `glacite_mage.json`: Lv177, 825,000 HP, 1000 Defense, 2550 Damage, 59 coins, 265 Combat XP; Glacite Jewel 4%.
- `glacite_mutt.json`: Lv173, 750,000 HP, 1000 Defense, 2500 Damage, 57 coins, 259 Combat XP; Glacite Jewel 4%.
- `enderman_45.json`: Lv45, 4,500 HP, 500 Damage, 15 coins, 67 Combat XP.
- `enderman_51.json`: Lv51, 6,000 HP, 600 Damage, 17 coins, 76 Combat XP.
- `enderman_59.json`: Lv59, 9,000 HP, 700 Damage, 19 coins, 88 Combat XP.

Enderman's documented common drops (1–3 Ender Pearls and 1% Enchanted Ender Pearl) are registered. The consulted mob page does not provide Defense, so the current JSON uses 0 as a provisional combat value, not a verified Hypixel Defense stat. The 1% Ender Armor Piece drop is not wired yet because the runtime needs a weighted/random equipment-piece drop model; it is not represented as four fabricated independent 0.25% drops.

Existing Graveyard, Crypts, End and Spider's Den mob definitions also contain source metadata; they should be audited against current pages before their values are considered fully current.

## Important runtime limitations

- The item data models static stats and text. Glacite Armor's four-piece Expert Miner bonus is now active: +2 Mining Speed per Mining level, derived only while all four exact pieces are equipped. Its level input uses the shared Hypixel-style Mining XP curve documented in `docs/SKILL_PROGRESSION.md`. Special abilities (for example Aspect of the End's Instant Transmission) and item-specific combat modifiers still require dedicated runtime implementations. Ender Armor's per-piece stats and reforge stats are doubled while the player is in The End; this is a dimension-context rule, not a requirement to wear all four pieces. Lore text is not a substitute for behavior.
- The current mob drop system grants only drops whose item IDs resolve in `ItemRegistry`. A wiki drop whose item definition has not yet been imported is intentionally skipped.
- The current generic mob entity mappings are visual approximations using vanilla entity types. They do not reproduce Hypixel models, AI, immunities, or spawn logic yet.
- Imported data is a static snapshot bundled with the mod. No live API request is made in-game, so single-player gameplay works offline and cannot unexpectedly change due to upstream API updates.
