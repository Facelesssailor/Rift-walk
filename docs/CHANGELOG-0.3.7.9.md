# Rift Walk 0.3.7.9

Pre-release build. Collision, lights, and fixes from the owner's test videos of 17 December.

## Collision

- The whole of every machine can now be touched. Until now only floors, rails and a machine's core were solid; coil banks, pylon legs, lattice, columns, the Generator's chamber and decks, both gate frames, the Loom's tower and the Courier tube were drawn and nothing more. Each machine now reads its solid shape from its own model, to an eighth of a block.
- Covers the Rift Spire, Rift Generator, Rift Destabilizer, Rift Gate, Supersized Rift Gate, Chrono Loom and Courier Bay tube.
- Left open on purpose: the way through a gate, the room to walk over a machine's floors and decks, ladders, and anything at head height over a walkway (a cross-brace you would only bang your head on).
- Not solid: parts that move (rings, petals, booms, capacitor banks that rise, the gates' emitters), glowing and glass parts.
- Machines already built pick this up when their chunk loads. Nothing needs rebuilding.
- A block placed into a cell the machine's body passes through takes that cell, so a machine can be walled in or panelled close.

## Rift Generator

- The deck's support columns and the gangway's trestles stood on the lines between blocks, half in the next block. Each now stands wholly inside one block.

## Lights

- Floodlight cones stop at the first block they meet (a wall built round the machine, or its own gantry) and no longer pass through.
- Beacon sweeps stop at blocks the same way.
- Obstruction lights and floodlight lamps glow only as far as the nearest wall beside them.
- The Rift Destabilizer's beam stops under a roof built over the machine. It used to go straight through.
- New: /riftwalk plain, standing by a machine, switches its exterior lights off (floodlights, beacons, obstruction lights). The same command switches them back. Any player can use it; the setting is kept with the world and seen by everyone.

## Rift Gate

- SEAL, POWER off and turning the FIELD knob down are refused while a train or a person on foot is in the rift corridor between the gates. Before, only SEAL with a train was refused.
- AUTO no longer seals behind a train while someone is walking the lane.
- The emergency stop and a failing field still close the gates.

## Control desks (without Create Controlling)

- A desk's screen has a tab for every desk standing beside it. Click a tab to work that desk without closing the screen.

## Small fixes

- Messages too long for the action bar are shown in parts instead of running off both edges of the screen.
- The Rift Lance screen's power line reads "2,000k FE · shot 250k" in place of "2,000k / 250k FE".
- 0.3.7.8's fix is included: rain does not fall through machines.

## Not changed

- Inside a Destabilizer's sphere the outside view is colour-inverted by design (amber sky, black sun).
