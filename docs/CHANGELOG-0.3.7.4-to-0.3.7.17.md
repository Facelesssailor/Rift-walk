# Rift Walk 0.3.7.17 (beta): changes since 0.3.7.4

## Spells

- Grand Rift is now an Eldritch spell. It is learned the way Iron's other Eldritch spells are and is no longer found as loot.
- Rift Walk stays an Ender spell, with half the range and a higher cost: 1,000 blocks and 90 mana at level 1, up to 5,000 blocks and 150 mana at level 5. Servers can change the range in the config.

## Machines you can touch

- Every machine is now solid where it is drawn, to an eighth of a block: legs, columns, frames, decks, railings, coil banks, capacitor banks, both gate frames, the Loom's tower and the Courier tube. Before, only floors, some rails and the core were solid.
- Desks, panels and boards have the shape that is drawn in place of plain boxes, and can be clicked through the solid parts around them.
- Guardrails stand where they are drawn, and the Spire's catwalk rails follow its octagons.
- The way through a gate, ladder shafts and the Spire's sliding door stay open. The Spire has a small landing between its first and second ladders. Parts that move are solid where they rest.
- Ward Pylons are solid where they are drawn too, and their ground cables keep to the ground.
- The Rift Spire's screen opens at its outside console and the screens in its control room, not from anywhere on its body.
- Machines already built pick this up when the world loads. Nothing needs rebuilding.

## Hiding a machine in a build

- A block placed in a cell the machine only partly fills takes that cell, so walls and panels can go right up against it.
- Floodlight cones, beacon sweeps and the Destabilizer's beam stop at the first block they meet. Lamp glows stop at the nearest wall.
- New: /riftwalk plain, run beside a machine, switches its outside lights off. Run it again to switch them back.
- The Rift Generator's deck columns and gangway supports stand inside one block each. They used to sit on the lines between blocks.

## Gates

- A gate refuses SEAL, POWER off and FIELD down while a train or a person is in the rift corridor. The emergency stop still closes it.

## Control desks

- Without Create Controlling, a desk's screen has a tab for each desk standing beside it.
- On that screen, levers and sliders can be dragged or set with one press, and it is easier to see what is on and what is off.
- The breaker's CLOSED and OPEN lamps now show the right one.

## Control rooms

- The overview wall shows a linked, idle machine as blue STANDBY and a working one as green RUNNING, with a block running along its bar.
- /riftwalk room refresh puts a control room up again to the newest design and keeps its links.

## Fixes

- The Rift Generator opens its rift and the Rift Lance fires again (0.3.7.14 refused both, taking the machine's own gangway for something in the way).
- The Chrono Loom's control desk has the shape that is drawn, and its mast has no unseen blocks.
- Opening a machine's entry in the Field Manual no longer crashes the game.
- Every Ponder scene fits its screen, and a new Rift Machines category links each machine's scene to all the others.
- A new control room no longer moves players standing on nearby machines to its door.
- Rain no longer falls through machines.
- The Ponder scenes for the Rift Gate and the Rift Spire show the machine.
- Long messages are shown in parts and no longer run off the screen.
- The author is shown as FacelessSailor.

This is a beta. Please report anything that blocks a path you could walk before, with a screenshot, on GitHub.
