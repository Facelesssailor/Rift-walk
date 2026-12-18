# Rift Walk 0.3.7.6

First part of the hitbox pass, after a user report: "Guardrails have inconsistent hitboxes."

## Fixes

- **Guardrails now block the same way everywhere.** The rail along a walkway or gangway plate only stood half a block above the plate, so you walked straight over it and off the edge, while the rail on a deck stood a full block and a floor rail a block and a half. Every guardrail now reaches at least a full block above the surface you stand on. This covers the Spire's catwalks, the Generator's gangway and upper deck, and every other machine that uses the same walkway parts.

## Not changed yet

- The outline you see when you point at a rail, and the other part blocks (desks, panels, steps, posts). Those are the rest of the hitbox pass.
