# Rift Walk 3.5.2

## New

- Control rooms are wireless. A station links to a machine of its kind anywhere in its dimension (in loaded chunks), not just within 512 blocks. No cables are drawn any more: no hanging cables, no roof masts. A tuned Rift Shard still links a machine from another dimension, and laid Rift Cable still works if you want it.
- A master key on its own console beside the Control Room Core. Rooms you already have get it too.
  - ON (REMOTE, as it comes): the room's consoles run the machines, as before.
  - OFF (LOCAL): each machine runs only from its own console. The room's consoles still show every lamp and screen, but their switches and buttons do nothing, and any you move go back to match the machine.
- A STATIONS console beside the master key:
  - PICK steps through the room's stations; the screen shows the station and what it's linked to.
  - CYCLE links the picked station to the next machine of its kind in the dimension, or to the first one if it's free.
  - UNLINK takes the station's machine out, but only with the ARM guard lifted first. The station then stays free (it won't link again by itself) until you press CYCLE.

## Fixes

- Drawn cables no longer hang in the air after their port or room is broken. Rooms don't draw cables at all now.
