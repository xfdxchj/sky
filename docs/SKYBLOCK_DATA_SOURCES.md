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

Each imported item JSON carries `source_type`, `source_url`, `source_checked`, and (where available) `hypixel_item_id`. The current runtime parser intentionally ignores provenance fields while loading the gameplay fields.

### Mobs

- `glacite_walker.json`: Lv24, 888 HP, 1000 Defense, 300 Damage, 8 coins, 36 Combat XP; Glacite Jewel 0.5%.
- `glacite_caver.json`: Lv175, 800,000 HP, 1000 Defense, 2500 Damage, 58 coins, 262 Combat XP; Glacite Jewel 4%.
- `glacite_bowman.json`: Lv174, 750,000 HP, 1000 Defense, 2550 Damage, 58 coins, 261 Combat XP; Glacite Jewel 4%.
- `glacite_mage.json`: Lv177, 825,000 HP, 1000 Defense, 2550 Damage, 59 coins, 265 Combat XP; Glacite Jewel 4%.
- `glacite_mutt.json`: Lv173, 750,000 HP, 1000 Defense, 2500 Damage, 57 coins, 259 Combat XP; Glacite Jewel 4%.

Existing Graveyard, Crypts, End and Spider's Den mob definitions also contain source metadata; they should be audited against current pages before their values are considered fully current.

## Important runtime limitations

- The item data models static stats and text. Glacite Armor's four-piece Expert Miner bonus is now active: +2 Mining Speed per Mining level, derived only while all four exact pieces are equipped. Its level input currently uses Core's generic Mining skill XP curve; that curve is not yet a verified Hypixel XP table. Special abilities (for example Aspect of the End's Instant Transmission), conditional island multipliers (Ender Armor), and item-specific combat modifiers still require dedicated runtime implementations. Lore text is not a substitute for behavior.
- The current mob drop system grants only drops whose item IDs resolve in `ItemRegistry`. A wiki drop whose item definition has not yet been imported is intentionally skipped.
- The current generic mob entity mappings are visual approximations using vanilla entity types. They do not reproduce Hypixel models, AI, immunities, or spawn logic yet.
- Imported data is a static snapshot bundled with the mod. No live API request is made in-game, so single-player gameplay works offline and cannot unexpectedly change due to upstream API updates.
