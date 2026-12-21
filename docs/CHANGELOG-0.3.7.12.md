# Rift Walk 0.3.7.12

Pre-release build. Two fixes to the collision remodel from the owner's first try of it.

- The Rift Spire's control room door could not be walked through. The sliding door was solid where it rests, which is shut across its own doorway. A door that opens for whoever walks up to it is no longer part of the machine's solid body.
- Desks, levers and panels could not be clicked where the machine's solid body stood in front of them. The body now stops a walker and nothing else: the crosshair goes through it to the part that is drawn there.
- The Rift Spire's ladders could not be climbed to the top: the ladder's own side rails, drawn a little past the last rung, stood in the climber's way. Nothing is solid in a ladder's own cells or in the two cells over the top of a run.
- Rift Spire: a small landing plate where the first ladder ends and the second begins.
