# Rift Walk 3.6.4

## New

- The Spire has an overload reset you can work from a console.
  - The Spire's breaker console in a control room now has an ARM switch under a guard and a red RESET button. At the Spire itself, the breaker console has them too, unless Create Lights & Controls is installed (then the Spire's breaker is a gear switch and you use the override lever behind its panel).
  - During an overload, lift the guard, switch ARM on, then press RESET. The overload clears, strain drops to zero and the Spire seals, the same as pulling the override lever behind its panel.
  - Outside an overload, or with ARM off, RESET does nothing and says why on the action bar.
- `/riftwalk room update` brings the nearest control room (within 64 blocks) up to the newest design.
  - It asks first. Run `/riftwalk room update confirm` within 30 seconds to go ahead.
  - Walls, floor, ceiling, lights and the designed room blocks go back up, and every station's consoles are placed again from the current designs. The supervisor's panels come back, and the master key keeps its position.
  - Links and stations are kept, and blocks you placed inside the room are left where they are.
  - A tiered room from 3.4 or 3.5 becomes the designed room. The old 3.2 hall can't be updated: break its core and build a new room with the Builder Stick.
- `/riftwalk room relink` makes the nearest room's free stations look for their machines right away instead of waiting. Stations you unlinked on purpose stay unlinked.
