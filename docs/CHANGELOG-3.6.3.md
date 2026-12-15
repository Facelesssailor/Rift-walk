# Rift Walk 3.6.3

## Fixes

- A control room station now finds its machine anywhere in the dimension, even when the machine isn't running near you.
  - Before, a station only saw machines that were ticking at that moment. A machine outside your simulation distance from the room was never found, which is why the Destabilizer's station stayed empty.
  - The world now keeps a list of every Rift Walk machine as its chunk loads or it runs, and stations, PICK, CYCLE and the gate selector look there.
  - Once linked, the room keeps the machine's chunk loaded as before.
  - Machines you haven't been near since updating are added the first time their chunk loads.
