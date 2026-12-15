# Rift Walk 3.0.0

The first release with the whole set of rift machines. Needs Minecraft 1.21.1, NeoForge 21.1 and Iron's Spells 'n Spellbooks 3.x. Create 6, Create Controlling 0.3.0 or newer, Create: Control Extras and Create: Lights and Controls are all optional.

## New since the last public release

- Rift Gates, small and supersized: link two gates at any distance or in any dimension and walk, ride or run a Create train through. You go in one gate's console side and come out of the other's. Trains wait at a closed gate, AUTO opens it for them, and LANE takes you into the rift corridor or a walkway between the two gates.
- The Chrono Loom: a time field that stops, slows or races everything inside it, with an allow list, a sky that stops or wheels, and a death rewind.
- The Courier Bay: a launch tube that fires parcels through a Rift Spire's tear to another bay.
- The Ward: a ring of three to sixteen pylons with a veil overhead that keeps rifts, time fields, destabilizer fields and hostile mobs out.
- Control rooms: a Rift Relay carries any machine's controls across any distance or dimension, and consoles beside it become copies of that machine's consoles or a status screen.
- Every machine has Create Controlling consoles, Display Link sources and an Engineer's Goggles readout. Create: Control Extras adds named selectors, a telegraph, graphs, tank gauges and alarm speakers; Create: Lights and Controls adds lit boards, caged lights, a Smart Speaker alarm and card readers.

## Fixes and polish in this release

- Rift Shards tuned to a gate, loom, courier bay or ward now show proper text in their tooltip, and every channel of every machine is described.
- Walking through a gate no longer drops you near 0,0.
- Selectors always land on a real setting, and the breaker handle reads ON for powered.
- Console activity no longer fills the log. Turn on `logConsoleActivity` in the `debug` section of `riftwalk-server.toml` when troubleshooting.
- The supersized gate draws less fine detail (bolts, teeth, rungs) when you're far from it, so it costs less to draw from across a base.
