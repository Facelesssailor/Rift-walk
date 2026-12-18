# Rift Walk 0.3.7.7

The guardrail pass, after two users reported inconsistent hitboxes ("almost every rail on every machine").

Every guardrail's hitbox was measured against where the rail is drawn in the machine's model.

## Fixes

- **Rift Spire catwalks: the rails you bump into are now the rails you see.** The three catwalks are drawn as octagons, but their hitboxes were a stair-stepped approximation. On the lowest catwalk the hitbox sat half a block from the drawn rail, on the middle one about a third of a block, and nowhere did it follow the slanted sides. There were also 24 places with a hitbox and no rail drawn. The plates and rails now take their shape from the model itself, slanted sides included.
- **Rail outlines match the rail.** Pointing at a guardrail on any machine used to show a selection box a block and a half tall and one pixel thick, while the rail drawn is one block tall. The outline is now the height of the rail and two pixels thick. You still cannot jump a rail: what stops you goes a block and a half up, as with a vanilla fence.
- The first fix in 0.3.7.6 (a walkway plate's own rail stopping half a block up) stays, but it only ever mattered where a plate had no rail block above it, which the machines do not build.

## For existing worlds

- A Spire that is already built updates its catwalks by itself the first time it loads.

## Not checked in game yet

- This was measured on a test server by shoving a pig at the rail in eight directions on each catwalk. How the outlines look on screen, and whether the client lines up with the server when you walk the catwalks, still needs a look in the game.
