# Rift Walk 0.3.7.16

Pre-release build. Fixes for the three issues reported on CurseForge against 0.3.7.14, and for what a review of the same kind of fault found.

## Reported

- Rift Generator and Rift Lance (issue 2): the Generator refused to open a rift with "No open air in front of the projector", and the Lance with "Something is in the way of the machine's rift point". Since 0.3.7.9 the Generator is solid where it is drawn, and it took the end of its own gangway rail for something standing in the rift's way. A machine's own body no longer counts.
- Chrono Loom (issue 3): the control desk has the shape that is drawn, on whichever side it stands. Before, the desk was left out of the Loom's shape altogether. The mast between the rings no longer has unseen full blocks in it: where nothing is drawn, nothing can be touched.
- Guide book (issue 4): turning to a page with a floor plan could crash the game. Not reproduced here; the cause is taken to be the machine's renderer being asked to draw a stand-in machine that is not in the world. Such a stand-in is no longer drawn, so the page shows the floor plan only.

## Found in review

- A new control room moved to its door every player within 48 blocks who was standing on any machine. Only a player its walls have closed in is moved now.
- A wrecked Generator's fallen deck became solid again half a minute after the meltdown.
- A link cable passing a machine's body counted as plugged into that machine.
- Items adrift inside a Destabilizer crept upward next to its body.
- A Grand Rift take-off or landing on a machine threw up no dust.
- The Lance's beam is never stopped by a machine's own body.
- Lights a machine stands for itself take their cell from a body block, so a machine is lit the same as before 0.3.7.9.

## Not in this build

- Issue 3's request that the Loom's area of effect be shown beyond draw distance and reach underground: for the owner to decide.
- Issue 2's request that the rift need no open air at all, so the Generator can be walled in: for the owner to decide. The rift itself needs the space it is drawn in.
