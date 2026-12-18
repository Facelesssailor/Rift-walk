# Rift Walk 0.3.7.5

Spell balance, after the first outside feedback ("both spells are much stronger than average").

## Changes

- **Grand Rift is now an Eldritch spell.** Like the other Eldritch spells in Iron's Spells, it has to be learned before you can make or use it, and it no longer turns up as scroll loot. Its range grows with Eldritch spell power. Range, mana and cooldown are unchanged.
- **Rift Walk reaches half as far and costs more.** Range is 1,000 blocks at level 1 to 5,000 at level 5 (was 2,000 to 10,000). Base mana is 90 to 150 (was 60 to 100). It stays an Ender spell.

## Existing worlds

- The Rift Walk range is a server setting (`rangePerSpellPower`). A world that already has a `riftwalk-server.toml` keeps its old value of 500; change it to 250 by hand, or delete the line to take the new default.
- A Grand Rift scroll or spellbook slot you already have changes school with the update. To cast it you must have learned it.
