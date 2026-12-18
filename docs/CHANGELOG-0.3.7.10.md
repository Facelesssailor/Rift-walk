# Rift Walk 0.3.7.10

Pre-release build. A second pass on collision after the owner's in-game try of 0.3.7.9, where he could still walk through parts of every machine.

## Collision

- Everything drawn is now solid. 0.3.7.9 left out every part that moves and everything standing within two blocks over a floor, deck or stair. That took out the gates' capacitor banks, the Spire's capacitor towers and rings, stair and deck railings, and anything else on a deck.
- Moving parts are solid where they rest. A powered gate uses a second shape with its capacitor banks raised.
- Glass is solid.
- The full unseen blocks a machine stands for itself now take the shape of what is drawn in them. One that has nothing drawn in it and is open to the air can be walked through (the "random invisible block").
- Desks, panels, lever posts and display boards take the drawn shape, with or without Create Controlling.
- Still open: the way through a gate, and, over the floors a machine keeps for walking, anything that only hangs at head height.
- A part that travels a long way while the machine runs (the Spire's rising masts, a gate's barrier booms) is solid where it rests, not where it has moved to.

## Lights

- The Rift Destabilizer's beam was not drawn at all: it counted the machine's own unseen blocks as a roof. None of Rift Walk's own blocks stop a beam or a glow now.
- A lamp blinking beside a gate no longer makes the whole gate go bright and dim with it.

## Other fixes

- The Create: Lights and Controls sign on a supersized gate is placed on the drawn face of the gate, not half inside it. A gate already built moves its sign when it next re-stands its parts.
- Rift Generator: the plate behind the three info screens sat 8 mm from the shelf above it and flickered from behind. It is set back.
- Without Create Controlling, the hitbox of each desk part is the drawn shape.
