# Skill Progression Data

Checked against the current Hypixel SkyBlock Wiki on 2026-11-29.

## Standard skill curve

Core now uses the current shared XP-to-next-level table for Combat, Farming, Mining, Foraging, Fishing, Enchanting, Alchemy, Carpentry, Taming and Hunting. Individual caps remain skill-specific:

- Combat, Farming, Mining, Enchanting and Taming: 60
- Foraging: 57
- Fishing, Alchemy, Carpentry and Hunting: 50

The standard curve reaches 111,672,425 total XP at level 60. Mining therefore no longer uses the former placeholder linear curve (100 XP multiplied by level).

## Cosmetic skill curves

Runecrafting and Social use their separate 25-level XP curves rather than the standard curve. Runecrafting's in-game rank multipliers and access restrictions are not modeled yet; the registered curve represents the default 1.0x XP progression.

## Scope and limitations

- This commit updates level calculation only. It does not yet implement the full original level-up reward schedule, skill XP sources, wisdom modifiers, skill average, or skill-specific unlocks.
- Existing player XP is retained. Since the progression curve changes, the same saved XP now maps to the corresponding Hypixel-style level; no XP is deleted or rewritten.
- Optional extension skills registered by other mods are unaffected.
- The source is the community-maintained Hypixel SkyBlock Wiki Skills page. This is a data snapshot, not a live runtime dependency.

Source: https://hypixelskyblock.minecraft.wiki/w/Skill
