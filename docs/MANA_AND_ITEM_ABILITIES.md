# Mana and Item Abilities

## Mana pool

Core Mana is stored on the persistent player profile (profile schema 11).

- Maximum Mana = max(0, 100 + final Intelligence).
- Base regeneration = 2% of Maximum Mana each second.
- Intelligence adds 1 Mana/second per 50 Intelligence.
- Mana regenerates once per 20 server game ticks and is clamped when Maximum Mana decreases.
- Respawn restores 50% of Maximum Mana; join preserves saved current Mana.
- The pool is server-authoritative and exposed to extensions through `ManaAPI`.

## Aspect of the End

The imported `aspect_of_the_end` weapon has a server-side Instant Transmission implementation:

- Requires the weapon to be equipped in the Core Weapon slot.
- Costs 50 Mana and has no cooldown.
- Attempts to move up to 8 blocks in the player's look direction.
- A collider raycast stops the path at walls; the landing search checks the player's full bounding box and world border.
- Cancels velocity and grants +50 Speed for 60 ticks. Repeated uses create separate timed modifiers, so overlapping bonuses stack.

### Current interaction limitation

Core's current SkyBlock inventory is a logical profile inventory, separate from Minecraft's vanilla hotbar. Items such as Aspect of the End are currently granted/equipped through Core commands and are not yet represented as physical vanilla ItemStacks. Therefore the ability is currently invokable through:

`/skyblock ability use aspect_of_the_end`

It is not yet bound to a physical right-click item callback. That requires the separate hotbar/item-stack bridge; this implementation does not pretend that a vanilla diamond sword is an AOTE.

## Test commands

- `/skyblock mana`
- OP: `/skyblock mana add <amount>`
- OP: `/skyblock item give aspect_of_the_end`
- `/skyblock equip aspect_of_the_end`
- `/skyblock ability use aspect_of_the_end`

Test the ability in an open area and near a wall, then verify Mana decreases by 50 and regenerates over time.