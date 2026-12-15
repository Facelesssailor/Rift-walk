# Rift Walk 3.6.2

## Changes

- STATIONS console: CYCLE and PICK swapped to what they say.
  - CYCLE steps through the stations.
  - PICK links the station shown to a machine of its kind. That's how you re-add a machine after UNLINK, and if the station is already linked, PICK moves it to the next machine of its kind.
  - UNLINK (with ARM lifted) takes the machine out.
- Every press now says what happened, for example "STATIONS 4/7: COURIER, linked to Courier (120 m)" or "NOT linked (2 found). Press PICK to link it". The screen shows "LINKED 120m" or "NOT LINKED: PICK".
- Consoles already in a room are updated to the new layout the next time the world loads.

## New

- A gate selector at the end of every gate station in a control room:
  - turn the GATE knob to look through every gate in the dimension on its screen: the gate's name, whether it's on this station, on another station or free, and what it's doing;
  - press SET to switch the station to that gate.
