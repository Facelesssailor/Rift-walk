# New machines: plan and checklist

Agreed with the user on 2026-12-10. Build one at a time; the user checks each in game before the next starts.
Update this file whenever a box is ticked or a decision changes. `[x]` done, `[~]` built but not confirmed in game, `[ ]` not started.

Rules that apply to every machine here (from the user, standing):
- Look up references first (science-fiction machines and real machinery working in sequence) and stay close to the owner's idea and the reference. The owner will say if something is too close to its source. (The old "original designs only" rule was withdrawn by the owner on 2026-12-10: it made designs stray too far from the idea.)
- Controls go on Create Controlling consoles. No chat messages; action-bar messages only.
- After a Temporal Core detonation, nothing is written above the hotbar at all (sounds and visuals only).
- Self-relieving safeties: a machine should only act up when its safety is off.
- Nothing floating in a model. Moving parts attached to something.
- Keep QC renders private until a model is finished.
- Old jars renamed `.disabled`, never deleted. Version bump and ROADMAP entry per build.
- Each machine gets its own energy colour: blue (Generator), gold (Spire), violet (rifts), green / white / copper still free.

Per-machine build checklist (copy under each machine when it starts):
1. Function sheet agreed with the user (controls, start-up, failure).
2. Server logic and saved state.
3. Console(s) and link channels (unique items per machine list; run the layout checker).
4. Model blocked out in grey and checked for silhouette; then detail passes; contact check (nothing floating).
5. Animation clips (start and end at rest; loops close).
6. Effects (follow `machineEffects`), sounds.
7. Recipe, lang, creative tab, loot table, tool tags.
8. Automated test section in `tools/startup_test.py`.
9. Installed; user confirms in game.

---

## 1. Courier (Rift Spire add-on)  [~] launch tube built in 2.150.0; waiting on the owner's in-game check

Function: a bay in the middle of a 7 x 7 Rift Frame platform forms into a launch tube 14 blocks tall. A parcel (the
outbox, up to nine stacks) is slid into the breech as a canister, the coils are charged, the muzzle opens, and it is
fired into an open Rift Spire tear; it comes down the destination bay's tube. Any loaded Spire in the same dimension
with its tear open carries it. Reference and sequence: docs/references/courier.md.

- [~] Multiblock: `machine/CourierTube.java`. 7 x 7 `machine_floor` platform, the bay in the centre, 14 clear blocks above. Body cells are invisible `rift_structure`; the desk stands on the side the placer stood on (Rift Builder: the builder's side, Power Port in the far edge). Breaking the bay or the platform takes the body and consoles away and hands back whatever was inside.
- [~] Own power: 1,000,000 FE store, fed by a Rift Power Port or Kinetic Port in the platform (or into the bay). 10 FE a tick while POWER is on; 50,000 FE per charge (one parcel). Comparator on the port reads the store.
- [~] Sequence, each step needing the one before and power: POWER -> destination (PREV / NEXT, or the screen) -> LOAD (5 s) -> CHARGE (6 s, five collars) -> ARM (3 s: horn, petals open) -> SEND (half a second's hold, then the shot) -> it makes itself safe (6 s). A switch thrown out of turn goes back off and says why.
- [~] Catch: with CATCH on and the tube idle, an arrival is caught by itself (bell, petals wide, collars brake it top to bottom, drawn out to the IN cradle, chime). Busy, unpowered, unformed, or no room in the inbox: the parcel waits in the rift; nothing is lost.
- [~] AUTO / the screen's SEND / a redstone pulse / REQUEST from another bay: the whole sequence by itself, the console switches moving as each step happens. AUTO (2.156) loads the canister by itself as soon as the outbox holds something, whether or not it can fire yet; while it cannot (no Spire, no destination, tear not open, Spire strained or overloading, not enough power for a charge) it waits loaded, spends no charge, and says once what it is waiting for. It goes on by itself when that clears. If a parcel is coming in while it waits, it puts its load back, catches, and loads again.
- [~] Self-relieving: a charge unused for 30 s bleeds off; ARM drops if the tear closes or the Spire strains; a SEND that cannot go is a hangfire (buzzer, nothing leaves, 10 s wait, canister back to the outbox); a loaded tube left alone for a minute unloads. STOP is the ordinary shut-down from any point, including the half second before the shot.
- [~] Failure only with the guarded OVERRIDE on: a send into a strained, closing or overloading tear misfires (rattle, break, the parcel scatters round the far tower or, one time in four, over this bay), the tube is wrecked (barrel low, one petal splayed, fourth collar dark with its cover open), cools for 30 s and needs RESET.
- [~] Two consoles on the desk, a block off the floor, the operator looking at the tube between them: DISPATCH (POWER, LOAD, CHARGE, ARM, SEND, STOP; lamps LOADED, ARMED, FAULT) and TRAFFIC (PREV, NEXT, AUTO, CATCH, OVERRIDE, RESET; lamps ROUTE, INBOUND, INBOX). Rift Control Desks without the add-ons.
- [~] Readable on the model: canister on the OUT cradle (something to send) / on the IN cradle (arrived); canister through the lit slit window and the gold flag up (loaded); lock stripes in line (locked); 0 to 5 collars and the accumulator bands lit (charge); petals shut / part open with red rim lamps / wide with a flashing beacon; red shutter plates and half-lit rim lamps (OVERRIDE); the wreck.
- [~] Screen: bay name, outbox and inbox rows, destination list, SEND (one whole cycle), REQUEST, AUTO, a status line in the tube's own words, the store's charge.
- [~] Items in and out through any block of the tube's body (the bay block is shut inside the breech): Create funnels and chutes on any side, a hopper above feeding in, and a hopper in place of a platform frame taking the inbox out. The outbox takes nothing while a canister is in the breech. Link channels for every control and lamp.
- [~] Sounds (13, tools/synth_courier_sounds.py): hum, load, charge, horn, petals, fire, vent, buzzer, bell, catch, chime, misfire, reset.
- [~] Ponder scene rewritten for the tube.
- NOT BUILT from the reference: the "hard catch" failure (OVERRIDE with CATCH while charged); the address drum only turns to a position worked out from the destination's name; the IN cradle does not lower the empty canister away.
- Open questions for the owner: one tube for both firing and catching (built that way)? REQUEST lets any bay pull another's outbox: fine, or should a bay have to allow it? A bay with no platform no longer sends or receives: parcels wait.
- [ ] Sending players or mobs (not asked for; only if the user wants it).
- [ ] Ponder/guide entry.
- [ ] User confirmed in game.

## 2. Chrono Loom  [~] stage 1 built in 2.142.0; stage 2 (machine, model, animations) in progress

Function: a standing time field set to stop, slow or race, fuelled by power and a Temporal Core that wears down.

Decisions (user, 2026-12-10):
1. Stop inside a radius: mobs, items, shots and crop growth stop; furnaces, redstone, Create keep running.
2. Players inside are FROZEN unless on an allow list kept in the Loom's GUI.
3. Stop, slow and race on a dial. "Experiment with the different controls of the mod": use a spread of control types (knobs, toggles, guarded switches, buttons, needles, bars).
4. Range on a dial, power use rising with size.
5. Power plus a Temporal Core that wears down.
6. Strain builds while it holds; it must rest afterwards.
7. Failure: snap-back (everything frozen lurches at double speed, shots included) PLUS a small uncontrolled time bubble.
8. Self-relieving: eases off by itself; only fails with the safety off.
9. Short start-up: seat core, spin up, weave the field, engage.
10. LARGE, Spire scale, and the radius must match that size so the big machine earns its footprint: range 32 to 256 blocks.
11. White-silver energy with a little orange and gold.
12. Sky trick inside the field (stops when stopped, wheels when racing).
13. Death rewind inside the field: yes.
14. A Ward Pylon blocks it (when Pylons exist); a running Destabilizer nearby adds strain; a core blast inside its field knocks it out.
Also asked for: a failure ANIMATION, and the model.

Stage 1 (behaviour; the Loom is a single stand-in block for now):
- [~] Block, energy, core seating and wear, allow-list GUI.
- [~] Start-up sequence, modes, range, strain, rest, self-relief, safety off, failure with snap-back and small bubble.
- [~] Field: stop / slow / race, players frozen unless allowed, crop growth stopped, shots hang at the wall, late damage, death rewind, sky trick.
- [~] Two consoles with mixed control types.
- [~] Destabilizer strain, core blast knock-out.
- [~] Automated test.
Stage 2 (the machine itself), built in 2.145.0, second pass in 2.147.0 after the owner's first look:
- [~] Multiblock: Loom in the centre of a 13 x 13 Rift Frame platform; Rift Power Port or Rift Kinetic Port in the platform feeds it. 29 blocks tall. Server-tested.
- [~] Logic: no step without power or out of order; switches go back off when refused. Server-tested.
- [~] Model, second pass: dark gunmetal and slate with gold and a little orange; octagonal columns, heavy rings, domed crown, open core cage. Core visible only when seated, claws open when empty, core lamps and safety lamps. Contact check passes (1211 boxes). Seen in Blender renders only.
- [~] Control desk with both consoles a block off the floor, operator facing the machine. Placement server-tested; facing not seen in game.
- [~] Clips, field visuals, sounds as in 2.145, now tied to real progress. NOT seen in game.
- [ ] Owner confirms: model quality, colours, core indicator, console direction, animations only when they should run.
Stage 3 (the Ward Pylon hook) was built with the Ward Pylon in 2.153.0: see section 3.
- [ ] Guide entry. User confirmed in game.
- [~] 2.158: a standing Loom takes away unseen solid cells left in its space from an older shape; removing it clears the whole space; `/riftwalk sweep` clears what earlier removals left behind.
- [~] 2.158: the two heddle rings turn together and the upper is turned ahead of the lower by the warp's twist, so each warp thread stays on its own tooth at both ends (they used to counter-rotate and the thread tops slid across the upper teeth).

## Shared: Rift Control Desk  [~] built in 2.148.0

Rift Walk's own console block, stood by every machine wherever a Create Controlling console would go when that mod is absent or switched off. Same controls, same layout, in a right-click panel. A console design written for a new machine appears on the desk with no extra work; check the panel when adding one. Server-tested without the add-ons (ALL PASS). Panel and block not seen in game.

## 3. Ward Pylon (modular, with console)  [~] built in 2.153.0; waiting on the owner's in-game check

Function: keeps rift effects out of an area. Each pylon is one small tower (one block to place; it stands its own
unseen solid body, three wide at the foot and seven tall); three to sixteen of them (eight until 2.160), linked in a ring by one Ward
Console, enclose the warded shape: the ground inside the ring, from 8 blocks below the lowest foot to 48 above the
highest. Reference and sequence: docs/references/ward_pylon.md. Model notes: docs/ward_pylon_model_notes.md.
Fresh-eyes review and what was done about it: docs/reviews/review-2.153.0.md and the 2.153.0 entry in ROADMAP.md.

- [~] Ward Pylon block. Does nothing by itself.
- [~] Ward Console: a desk block that stands two panels a block off the floor (WARD above it, LAYERS on a pedestal to its right), takes FE on any side (500,000 store), and runs the pylons within 128 blocks (the nearest sixteen; limits raised in 2.157 and 2.160), in order round the ring.
- [~] Power (2.156): the pylons take none themselves. The console's desk block takes FE directly on any free side or from below, and a Rift Power Port or Rift Kinetic Port touching the desk block (any side, or under it) feeds it; the Power Port's comparator reads its store.
- [~] Builder stick (2.156), mode Ward: the console where you click, facing the way you face, a Rift Power Port in the ground under it, and four pylons on the corners of a 16-block square (4 blocks behind the console, 12 in front), each on the ground it finds. Hitting the console or any of its pylons with the stick takes the whole ward away.
- [~] Start-up: MAINS wakes the pylons one after another. LINK (refused while any is still waking, with fewer than three, or with two neighbours more than 64 apart) joins them a second apart: arm up, crown up, vanes turn to the two neighbours, a line of light strung crown to crown; ring closed. Then each layer is its own switch: RIFTS, TIME, FIELDS, and INTRUDERS under a guard with three seconds of warning (again whenever the ring closes with it on). A layer comes on round the ring, pylon after pylon. STRENGTH 1 to 5.
- [~] Shut-down (STOP or MAINS off), the start-up backward: the layers off one a second, last on first off; then the pylons out of the ring a second apart, last in first out, each drawing its own lines in; then dark. MAINS thrown again while it runs goes back off and says so.
- [~] Power: 2 FE a tick, plus for every pylon in the ring (2 + 3 per live layer) x strength. A second without it and the ring drops out at once (every pylon falls out as in a trip) and MAINS goes off. A feed smaller than the draw does not keep it up.
- [~] What each layer does. RIFTS: the Rift Generator cannot set a rift down inside, asked both when the destination is set and when the rift is opened. TIME: a Chrono Loom's field or a core's bubble does not hold, slow or hurry players, mobs, shots, items or falling blocks inside, and a Loom standing inside cannot engage (LOOM STAGE 3). FIELDS: a Destabilizer's field does not set items adrift inside, does not shift mobs about, and its lull does not reach in. INTRUDERS: hostile mobs inside are pushed out (it pushes, it does not kill).
- [~] Load: whatever the ward keeps out loads the two nearest pylons; it drains by itself. A pylon at full load trips (arm falls, crown drops, lines whip back), the ring closes round it, and it comes back by itself after 20 s; the fourth trip inside any five minutes locks it out until RESET. Fewer than three left, or a gap over 64: the ring is open and the ward is down until one comes back. A mob that cannot get out stops loading the ward after three seconds.
- [~] Failure only with the guarded HOLD on: a pylon kept in past 130% arcs for two seconds (take HOLD off in that time and it only trips), then burns out, throwing 40% on each neighbour; no more than one a second. 60 s before RESET, HOLD must be off, and RESET puts the wreck right over two seconds where you can see it (pin back, flap shut, vanes squared).
- [~] A Temporal Core's blast knocks the ward out like any other machine in reach.
- [~] Readable on each pylon: foot strips and core glow (powered; they come up and go down over a second), white pulsing beacon (awake) or steady green (in the ring), arm up or hanging, crown up or seated, where the vanes point, one lit shed band per layer (the top one amber), lit grading rings for strength (on one after another), sheds flushing orange from the bottom up with load, amber beacon flashing (warning, or near the limit), red beacon (tripped: flashing, locked out: steady), pin and red lamp (HOLD), the wreck.
- [~] Sounds (12; link and unlink land on the clip, which runs at two frames a tick), a hum loop on the three nearest pylons that follows load, model and seven clips (model, six clips and sounds by an art agent to a written brief), recipes, start-up test.
- [~] 2.159 Cables: one on the ground from each pylon to the next round the ring and one from the console to its nearest pylon; they follow the ground, are paid out when the console takes a pylon, and carry beads of light while powered.
- [~] 2.159 A machine inside a closed ward doing what a live layer keeps out is shut down by its own ordinary shut-down: RIFTS a Rift Generator or Rift Spire, TIME a Chrono Loom, FIELDS a Rift Destabilizer. It costs the ward a third of a pylon's capacity each time.
- [~] 2.159 More movement: a self-test when MAINS wakes a pylon (flap, vanes, crown, arm, with a lamp test climbing the tower); in the ring the crown turns, a pulse climbs the lamps, and beads run along the lines.
- [~] 2.160.1 The curtain: with any layer on, fine threads of light are let down from the lines between pylons to the ground, and drawn up again when the last layer goes off.
- NOT BUILT yet: the Lance and the Terraformer do not ask the ward. Spire sky rifts are not stopped by RIFTS (only the Generator's destination is). TIME does not shelter crops from a field's growth stop or burst, nor the sky. FIELDS does not stop the rain, the muffled voices or the haze. The console has no lamp per pylon (its display line counts them). A pylon with something in the way of its tower stands a shorter body and says nothing; a console with no room for a panel stands none and says nothing. The Loom's console does not say WARDED (the action bar does). No Ponder scene. Not in the automated test: the LINK refusals, STOP, lock-out and RESET, power loss, reload, and RIFTS, TIME and FIELDS keeping anything out (INTRUDERS is tried).
- Decided without the owner (say if wrong): pale green ward light; no pad under a pylon; LINK takes every free pylon within 128 blocks; intruders are hostile mobs only. (Limits were raised at the owner's word in 2.160: 3 to 16 pylons, 64 between neighbours.)

- 2.162.0: the curtain is now a veil of light that rises from the lines into the sky and closes over the ring (owner's pictures of a shield dome). Light only: the ward still covers the ring's outline at any height.

## 4. Rift Gate (Create trains and other mods)  [~] stage 1 built in 2.161.0; stage 2 (trains) not started

Owner, 2026-12-11: "build rift gate"; trains through the gate within the same dimension as well as between dimensions ("Same dimension as well"). Same-dimension train travel needs a hidden corridor dimension, because Create only carries trains between dimensions (docs/references/rift_gate.md section 1). That part is unproven until it has run.

Stage 1 (2.161.0), what it does:
- Build: 15 x 7 Rift Frame platform (15 along the gate's plane, 7 through it), the Rift Gate block as the centre block of the floor, 14 clear above. The builder stick's "Rift Gate" mode lays it with a power port and a three-block operator's step in front of the desk. The gate's front looks the way the placer looks.
- Desk at the left end of the front row with two consoles: CONTROL (POWER, LINK, FIELD knob, OPEN, SEAL, STOP) and ROUTE (PREV, NEXT, SAFE OFF under a guard, STRAIN bar, RESET, lamps TRAFFIC / LINKED / OPEN / FAULT).
- Sequence: POWER, pick a destination (NEXT), LINK, FIELD to the mark (3), OPEN. Undo: SEAL, LINK off, POWER off, or STOP for all of it. Each step needs the one before; a switch thrown out of turn goes back and says why.
- Crosses: players, mobs, items, shots, minecarts, boats. Any distance, any dimension. Speed and place across the opening kept.
- Strain and safeties: vents at 60%, eases at 80%, seals itself and rests at the limit. SAFE OFF (guarded, bars across the vanes, orange band): at the limit an eight-second horn, then a break that destroys nothing; a minute to cool, SAFETY back on, RESET.
- Power: 2,000,000 FE store; controller, Power Port or Kinetic Port in the platform. Draw: 10 powered, +40 linked, +60 a notch of field, +300 open; crossings 200 / 2,000 / 4,000.
- A ward with RIFTS on refuses and shuts it; a core's blast cuts its power.
- [x] Function sheet (`references/rift_gate_function_sheet.md`).
- [x] Entities and items pass; momentum kept (item and mob tested; player and minecart not tested).
- [x] Consoles, model (811 boxes), eight clips, twenty sounds, recipe, 40 test checks.
- [x] 2.163.0 revamp: new model (4,018 boxes), longer sequences, the four-look portal, booms instead of barriers (the way through is flat for track). See ROADMAP 2.163.0.
- [ ] Owner's in-game check.

Stage 2 (2.164.0): Create trains.
- [x] Track laid square into the opening's bottom row is joined straight through to the other gate (two dimensions: Create's portal track; one dimension: through a lane in the rift corridor). Lines taken up when the link goes.
- [x] Trains held at a gate that is not open; SEAL waits for a train part-way through.
- [x] The way through is flat (2.163 booms).
- [x] 2.165: rifts and arches at the corridor's lane ends; LANE (into the corridor from the desk); TRACK (lines on/off; track up to a gate is kept); AUTO (the gate opens for a waiting train); WAITING and LINE lamps; the gate stands over a track and keeps it.
- [ ] A train actually run through, by the owner (the test makes and lets go of the line but cannot run a train).
- [x] 2.166: Supersized Rift Gate (`rift_gate_large`): opening 13 x 13, platform 27 x 13, 26 high; pairs with supersized and small gates (crossings scaled to fit; trains between sizes only in the small opening's seven middle columns; corridor rifts supersized between two big gates).
- [x] 2.171: Supersized gate: its own detailed model, clips 1.5x slower with settle-back on heavy parts, its own 26 sounds. [ ] Owner's look and listen.

NOT BUILT: power charged for trains; leashed mobs with their holder; a rename screen; collision on the semaphore posts and barriers; Ponder scene.

## Shared: consoles and Lights & Controls  [~] built in 2.167.0 to 2.169.0 (shipped as 2.169.0)

Reference: `references/consoles_deep_dive.md`. Dashpanels is not used (owner: too hard to integrate).
- [x] More Create Controlling parts on the machines: analog levers (gate FIELD, Spire THROTTLE), slider (Ward STRENGTH), large buttons (every STOP, DETONATE), display board (gate ROUTE: where it leads, how far).
- [x] Text lines go to console lines 1 and up (0 is "no line").
- [x] Create Display Link sources for every machine (status, power, strain), from any part of it; goggles readout for every machine (a mixin).
- [x] Keycard second safety: CARD channel on Generator, gate, Destabilizer, Lance. Needed only while a reader is tuned to it.
- [x] Gate: lit boards over the opening (front and back), caged lights on the buttresses, GATE_WARN output for a Smart Speaker alarm.
- [x] Rift Walk's own console parts (Create Controlling API): destination wheel (GATE_DIAL), strain dial, rift scope, arming key, mushroom stop, breaker handle; drawn on the Rift Control Desk too.
- [ ] Owner's in-game look at all of the above.

## Shared: control room  [~] built in 2.170.0

- [x] Rift Relay: bind with a tuned shard; mirrors the machine's channels at any distance or dimension; keeps its chunk loaded; Display Link sources incl. the network board.
- [x] Console copies of every machine design (and a status screen per machine) stamped with a tuned shard; kept in step by the machine.
- [x] Rift Control Desk as an item for control rooms without Create Controlling.
- [x] Six more own parts (knife switch, plunger, rotary selector, engine-order telegraph, rotating beacon, drum counter) placed on the machines; own parts animate.
- [x] Gate crossing for players fixed (was landing near 0,0).
- [x] 2.172: front to front (in at a gate's console side, out of the other's console side; trains too); LANE opens a walkway on any linked gate; selector lands on its notches; breaker ON = powered.
- [x] 3.0: Rift Builder Stick Control room mode (relay and four blank consoles).
- [x] 2.173: the add-ons' parts on every console (Create Controlling 0.3.0, Create: Control Extras); only the breaker handle is Rift Walk's; Invert works on every part; Control Extras graph, tank gauge and alarm speaker where it is in.
- [x] 3.2: the control room as its own structure: Control Room Core, a bay per machine (built by itself, sized to the machine's consoles, free bays reused), Rift Cable and Control Room Ports, drawn cables for shard links, Builder Stick mode builds the entrance.
- [ ] Owner's in-game look (3.2 room: bays, cable, drawn cables, uplink).

## 5. Terraformer  [ ]

Function: slowly converts the ground round it to another dimension's terrain in a spreading ring; REVERT restores it.
Controls: destination dial, radius limit, spread rate, guarded REVERT. Over-run leaks patches outside the ring and lets
that dimension's mobs spawn there.
Changes the map permanently: needs the most care. Must record what it replaced so REVERT is exact. Must respect wards.

- [ ] Function sheet confirmed (including what happens to chests, machines and other block entities in its path: skip them).
- [ ] Console, model, clips, effects, recipe, test.

---

## Ideas the user heard but did not pick (do not build unless asked)
Rift Dredge, Rift Forge, Void Condenser, Rift Observatory, Seismograph, Weather Engine, Rift Suture, Rift Beacon.

## Other open items carried from earlier work
- 2026-12-10: the user said "remember what i told you about the prompt above hot bar". Could not find what they told me. Asked them. Until answered: machine messages go above the hotbar only, never chat, short.
- Core bay console moved upstairs beside the e-stop at (-2, 4, 6), facing guessed (opposite to the desk consoles): confirm in game.
- Rift Machine core (2.139.0): everything client-side, seating the core by hand, DETONATE, the death rewind are unconfirmed in game. Restore point: `RiftWalk-source-2.138.0-before-core.zip`.
- Rift Lance ALL button hits animals and villagers too; offer to limit to hostile mobs.
- Sky rift strands apply to every sky rift.
- Generator and Destabilizer stop buttons still lock out (only the Spire's was changed to a plain shut-down).
- Spire model's painted glow, sky rift and clouds were not recoloured gold.
- Spell circle on the Destabilizer: user undecided whether to keep it.
- Floor scorch mark not built. Ponder scenes outdated. Start-up controls absent without the add-on mods.
