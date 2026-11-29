# Fast Travel and SkyBlock Menu

## Player interaction

- A registered `skyblockrpg:skyblock_menu` Nether Star is distributed when a player joins the dedicated void-based SkyBlock world.
- The item is placed in hotbar slot 9 when that slot is empty; otherwise it is inserted into available inventory space.
- Right-clicking the item opens the SkyBlock Menu.
- The Fast Travel entry is represented by a compass inside that menu.
- Fast Travel selections are handled server-side by `WarpManager`; the client cannot supply arbitrary destination coordinates.

## Destination availability

Warp JSON supports an optional `enabled` boolean. It defaults to `true` for backward compatibility.

- `enabled: true`: listed in Fast Travel and eligible for server-side teleport validation.
- `enabled: false`: retained as project data but hidden from players; direct attempts to use it are rejected.

The currently bundled warp coordinates are project fixtures or placeholders, not verified Hypixel coordinates. They are all explicitly disabled until their real locations and safe landing positions can be confirmed. As a result, Fast Travel currently displays an empty-state message rather than offering misleading destinations.

To add a destination after its location has been validated, set `enabled` to `true` in its warp JSON and supply the correct region requirement. A destination must still pass dimension, build-height, world-border, solid-floor, and two-block-clearance checks at runtime.

## Current limitation

The menu item and menu navigation are implemented, but the actual list of verified Hypixel travel destinations is not complete. Hub and Private Island remain separate main-menu actions. This work does not create or import map geometry.
