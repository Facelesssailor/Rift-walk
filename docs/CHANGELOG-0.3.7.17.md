# Rift Walk 0.3.7.17

Pre-release build. The first build checked in a real game client before it left.

## Guide book

- Opening a machine's entry in the Field Manual crashed the game (CurseForge issue 4; in every version since the book had floor plans). Reproduced and fixed. The floor plans drew their floor from a list of every block a machine floor may hold, and the book cannot draw a list that mixes several kinds of working block (gates and ports): it failed on "Invalid block entity". The floor plans now show Rift Frames, and the text beside them says a port can stand in for any frame.
- 0.3.7.16's change for this (not drawing a stand-in machine) was a guess and was not the cause. It stays, as a safeguard.

## Ponder

- Every scene fits its screen. The Generator, both gates, the Destabilizer, the Loom, the Courier Bay and the ward ran off the top and under the title; the Spire showed only its foot.
- New: a Rift Machines category. Ponder any Rift Walk machine and its button is beside the scene; it lists every other machine, each one click from its own scene. It is in Ponder's index too.

## Ward

- INTRUDERS: a mob pushed straight at a corner pylon was held against it, now that a pylon is solid where it is drawn. A mob that has stopped moving is sent round whatever it is against.

## Testing

- A real client now runs on a virtual screen in the test environment (tools/clientlab). Before a build leaves, it opens every entry and page of the guide book and every Ponder scene, and the screenshots are looked at.
