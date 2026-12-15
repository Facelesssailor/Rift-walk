# Rift Walk 3.1.0

## New

- Name your gates: use a renamed name tag on any part of a Rift Gate. If another gate already has that name, a number is added.
- Code locks: with Create: Control Extras installed, the gate, the Generator's core console, the Destabilizer's overload console and the Lance console carry a keypad. Type a code and press # to set it the first time; after that the dangerous actions on that machine (taking the gate's safety off, detonating, pulling the Destabilizer's safeties, arming the Lance) need the keypad opened first. A machine that is broken and rebuilt asks for a new code.
- More of Create Controlling's parts on the consoles: start/stop buttons for POWER, MAINS and SPIN, pull handles for the Generator's PUMPS and CHARGE, T-levers, and segment readouts.
- Gates on AUTO follow train schedules: when a train's next stop is a station its track can't reach, an AUTO gate on its line links to the gate nearest that station, opens when the train arrives, and lets the link go once the train is through.

## Fixes

- LINK no longer says a gate is busy when it was only holding an old link from while it was out of loading range. It lets go of the old link and tells you to try again in a few seconds.
- Each pair of gates now has its own lane in the rift corridor, and keeps it every time those two gates link.
- The supersized gate on AUTO no longer opens for trains passing beside it or behind it.
- A gate with a train inside its corridor lane stays open until the train is out. AUTO won't close it and SEAL is refused (STOP and the emergency stop still work).
