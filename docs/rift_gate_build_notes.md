# Rift Gate, stage 1: build notes (2.161)

Written by the code builder on 2026-12-11. What was asked for is `docs/references/rift_gate_function_sheet.md`; the
sequence, shapes and things to avoid are `docs/references/rift_gate.md` sections 4 to 7. The model, clips and sounds
are the art agent's (`tools/rift_gate_model.py`, the "2.161: the Rift Gate" part of `tools/clip_author.py`,
`tools/synth_gate_sounds.py`, `docs/rift_gate_model_notes.md`). Stage 2 (Create trains) is not in this build.

## 1. Files

New
- `machine/RiftGateBlock.java`: the controller block. Horizontal `FACING`; ticker on both sides; right-click tells its status.
- `machine/RiftGateThresholdBlock.java`: what fills the opening.
- `machine/RiftGateBlockEntity.java`: everything the gate does (structure, power, the sequence, the pair, the crossing, the consoles, saving, the client's eased values).
- `machine/GateShape.java`: the gate's cells in its own terms (a along the plane, y up from the controller, d out of the front) and `turn()` into the world for a facing.
- `machine/GateNetwork.java`: saved data on the overworld (`riftwalk_gates`): every formed gate, its name and facing.
- `client/RiftGateRenderer.java`, `client/GateLoopSound.java`.
- `compat/create/RiftGateTracks.java`: an empty, marked place for stage 2. No Create code in it.
- Resources: `blockstates/rift_gate.json`, `blockstates/rift_gate_threshold.json`, `models/block/rift_gate.json` (a cube from the courier textures), `models/item/rift_gate.json`, `loot_table/blocks/rift_gate.json`, `recipe/rift_gate.json`.
- `tools/gate_cells.py`: checks the body cells against the model (section 5).
- `docs/rift_gate_build_notes.md` (this file).

Changed
- `machine/RiftChannels.java`: the `GATE_*` channels, the `GATE` list, `case "gate"`.
- `compat/controlling/ControllingConsoles.java`: designs `gate_control` and `gate_route`.
- `machine/RiftControlDeskBlockEntity.java`: the knob `field` steps through five positions like the ward's `strength`.
- `registry/ModBlocks.java`, `ModBlockEntities.java`, `ModTabs.java`, `ModSetup.java` (energy capability on the controller, and through a Power Port in the platform).
- `client/ClientSetup.java` (renderer), `client/ClientHooks.java` (`gateClient`: the four loops and the wreck's smoke), `client/Clips.java` (ten clip layers, was six: the gate's wreck holds seven).
- `StopWatchdog.java` (`RiftGateBlockEntity.forgetAll`).
- `machine/RiftLinkEvents.java`: the gate's consoles and the threshold cannot be broken by hand.
- `machine/RiftPowerPortBlock.java` (comparator), `compat/create/RiftKineticPortBlockEntity.java` (feeds the gate, goggles line).
- `machine/RiftStructureBlock.java`: right-click on the gate's body or a port in its platform tells its status (it has no screen).
- `machine/RiftBuilderItem.java`: mode Gate; any part of a gate removes the whole gate.
- `machine/RiftProjectorBlockEntity.java`: a core's blast knocks the gate out (`blastCore`, `knockOut`).
- `machine/WardConsoleBlockEntity.java`: `quench` shuts a gate under RIFTS.
- `machine/RiftDebugCommands.java`: `/riftwalk sweep` knows a gate's cells are claimed.
- Tags: `machine_floor` (the controller is part of its own floor), `mineable/pickaxe`, `needs_iron_tool`.
- `lang/en_us.json`: block names, `ui.riftwalk.gate.*`, the goggles line, the builder stick's tip.
- `tools/bug_screen.py`: host `GATE`, kind `gate`, `rift_gate_threshold` drops nothing.
- `tools/startup_test.py`: the section "# 2.161: Rift Gate".

## 2. How it works

### Where things are
- The controller is the centre block of a Rift Frame platform (anything in the `machine_floor` tag) 15 along the plane by 7 through it, in the floor layer. `FACING` is the way the front face looks; the block takes the way its placer is looking.
- `GateShape` holds the cells: the 43 opening cells (`OPEN_HALF`, rows 7, 7, 7, 7, 7, 5, 3 wide), the body (ring, buttresses, crown housing, a few extras), the desk (three cells at a = -7, -6, -5 in the front row d = +3) and the two console spots above its outer cells. The space it owns is the platform's area, 14 high.
- `checkStructure` runs once a second (and when the block is set down). Floor whole and, the first time, the body's space free: it stands the body and desk (unseen `rift_structure`), writes each cell it set into `body` (saved), fills the opening with `rift_gate_threshold`, stands the consoles, enrols in `GateNetwork`. Every five seconds `sweepSpace(keep)` takes away unseen cells in its space that are not in the present shape. Floor broken: `unform` takes consoles, body, opening away (the saved list first, then the whole space), resigns from the network, tells the partner, and drops to OFF (a wreck stays a wreck).
- `LOADED` / `LOADED_CLIENT` (per dimension) list the loaded gates; `overFloor` (a platform cell) and `at` (a cell in its space) answer from them without loading a chunk. `StopWatchdog` clears the server list.

### Power
- Store 2,000,000 FE, 20,000 in per tick; only a formed gate takes power. In through the controller block itself, a Rift Power Port or a Rift Kinetic Port anywhere in the platform. Comparator on a Power Port = the store.
- `draw()`: 10 powered, +40 with a partner, +60 for each notch of field actually up, +300 while there is a membrane. Paid every tick while `powerOn`. `deadTicks` counts unpaid ticks and is cleared only when the store holds twenty ticks of the draw; at twenty, `powerFail`.
- Crossings are paid from the gate entered: 2,000 a living thing, 4,000 a vehicle (minecart or boat), 200 anything else.

### State
`state` (OFF, POWERING, IDLE, LINKING, LINKED, OPENING, OPEN, EASING, SEALING, UNLINKING, POWERDOWN, WARNING, BROKEN, RECOVERING) with `stateAt`, and four progress values in clip frames that move one a tick:

| value | range | clip | forward | backward |
|---|---|---|---|---|
| `pPower` | 0..40 | power | POWERING (2 s) | POWERDOWN |
| `pLink` | 0..120 | link | LINKING (6 s) | UNLINKING |
| `pOpen` | 0..100 | open | OPENING (5 s) | SEALING, after the barriers |
| `pClear` | 0..20 | clear | end of OPENING, end of EASING (1 s) | start of SEALING, EASING, WARNING |

A step turned round part-way carries on from where the value stands. The switches as the machine holds them: `powerOn`, `linkOn`, `safetyOff`, `knob` (0..4). Flags: `stopping` (STOP or MAIN POWER off: walk all the way down), `cutLink` (only as far as the link: LINK off, a ward, a lost partner), `darkAfterSeal` (power failed while open), `restAfterSeal` + `restUntil` (it sealed itself: ten seconds' rest), `easeUp`.

- The field: `fieldSteps` (twentieths of a notch) moves one a tick toward `fieldTo` = min(knob, 3, or 4 with SAFETY off) x 20 while the gate is LINKED (and not being taken down) or has a membrane; otherwise toward 0.
- Strain 0..1: with SAFETY on it falls 0.002 a tick (0.004 while venting); with SAFETY off it does not fall, and a field past the mark adds 0.002 a tick per notch while there is a membrane. A crossing adds 0.04 (living), 0.08 (vehicle), 0.004 (other) to both gates.
- OPEN: `venting` at 0.6 (off again below 0.5); EASING at 0.8 (barriers up, held until four seconds from its start, down again); at 1.0 SEALING with `restAfterSeal`. With SAFETY off, at 1.0: WARNING for 160 ticks (horn every two seconds, barriers up); SAFETY back on, the field under the mark or SEAL in that time stops it; otherwise `doBreak`.
- `doBreak`: arrivals of the last ten ticks are put back where they came from, everything within 8 blocks is pushed away from the plane, the link and the field are dropped, BROKEN. The wreck holds `pPower` 40, `pLink` 120, `pOpen` 100 (the pose the break clip is made on). RESET after 1,200 ticks with SAFETY on and power: RECOVERING for 160 ticks, then IDLE with everything but the power at 0.
- `powerFail`: POWERING, IDLE, LINKED go to POWERDOWN (a made link stays made, the partner stays linked); LINKING unlinks both; open or opening seals both and then this gate powers down. Powered again with a link left made, it goes straight to LINKED.
- `stop`: POWERING/IDLE power down; LINKING unlinks; LINKED takes the field down, then releases the link on both gates, then powers down; anything open seals first. Each step at the pace of its own clip.

### The pair
A linked pair is run as one machine: `beginLink`, `beginUnlink`, `beginOpen`, `beginSeal`, `beginEase`, `beginWarning`, `doBreak`, `turnKnob` and `setSafety` each act on this gate and, when called from a control, on the partner too. `partner` (dimension and position) is saved; `partnerNow` only answers when the partner's chunk is loaded and it still names this gate. LINK brings the partner's chunk in (ticket type `riftwalk_gate`, radius 3 like a vanilla portal's, lasting 100 ticks) and each gate renews the ticket on the other every 40 ticks while linked, so the ticket lapses by itself when a gate goes. A destination that turns out not to be in the world any more is struck off the network. A partner that is gone (`partnerLost`): seal if open, then let the link go. While the partner's chunk is simply not loaded, nothing about the pair is decided.

### The crossing
`watchPlane` runs every tick there is a membrane. For everything alive in a box round the opening (8 blocks either side, so a fast shot is seen once before it passes) it keeps last tick's position and signed distance from the plane (`watch`, rebuilt each tick). A change of side whose crossing point lies in one of the 43 cells, and within the membrane's present width (`spread()`: the open clip's `spread` curve worked out from the same frames, 52 to 84; what passes beside a membrane that is still parting passes through air), is a crossing:
- if the way is clear (state OPEN, or the thing was in the plane when the barriers rose: `transit`) and the partner is there: `send`. The place across the opening, the height above the sill and the depth past the plane are kept; speed and yaw are turned by the angle between the two facings (no trigonometry: each is taken apart along this gate's axes and put together along the other's). A player's speed is what it moved this tick, sent back to its client after the teleport. Players go by `ServerPlayer.teleportTo(level, x, y, z, yaw, pitch)`; anything else inside one dimension by a plain `teleportTo(x, y, z)` (its riders go with it) and then its yaw and speed are set; to another dimension by `Entity.changeDimension(new DimensionTransition(...))`, which in 1.21.1 carries riders and sets the speed (`move`). Blocked at the far side (a block in the arrival box) or no power for it: not sent, said once.
- otherwise it does not get through the membrane: it is set back where it was last tick with a small push the way it came.
- A minecart is carried from the edge of the opening's cell to the far edge (its crossing is taken at half a block before the plane and it lands half a block past it), so it goes from the last rail before the gate to the first after it.
- An arrival is marked for ten ticks at the gate it came out of (`marks`), so it is not sent straight back; the mark also remembers where it came from, for a break.
- SEAL waits while anything is in the plane of either gate (`planeBusy`), at most five seconds.

### Consoles
`gate_control` (POWER, LINK, FLD knob, OPEN, SEAL, STOP) on the desk's left cell, `gate_route` (PREV, NEXT, SAFE OFF under a guard, STRAIN bar, RESET, lamps TRAFFIC, LINKED, OPEN, FAULT) on its right; both face the gate (the operator looks the opposite way to `FACING`). `syncConsoles` reports the true switch positions and the display lines every ten ticks; `linkSwitch` gives the same to a Rift Control Desk. The guarded switch is on = SAFETY off, like every other guarded switch in the mod (a lost signal then reads as safe).

### Client
- `getUpdateTag` sends the shown values as of that tick (`SyncAt`), the direction each progress value is moving (`DPower` ...), whether the ring is creeping, and the last four crossings (`Ripples`). `power(pt)`, `link(pt)`, `open(pt)`, `clear(pt)`, `creep(pt)` carry the numbers on from there. The server sends again whenever a direction, the state, the field's target or a switch changes.
- `clientTick` eases what is switched: the field shown (toward the server's), the strain, the safety clip's frame (0..10), the vent clip's frame (0..20), the gold band, the dump bars' heat (`heatK`), the pumps' rate. The first tick goes straight to the state.
- `ClientHooks.gateClient` asks for the four loops (pump, roll, field, drone: at most three gates each, nearest the camera) and makes the wreck's smoke.
- `RiftGateRenderer`: layers power, link, open, clear, vent, safety; a wreck is power 40 + link 120 + open 100 + safety 10 + break; recovery is power 40 + recover. The index ring's angle (counter-clockwise seen from the front) is (bearing + creep) x the link clip's `turn`; in a wreck bearing + creep + a third of a turn x `slew`; in recovery (bearing + creep) x recover's `turn` + a third of a turn x recover's `slew`. `bearing` is worked out by the server at LINK (`bearingTo`): 0.589 rad (the gold mark's parked distance from the pointer) less the partner's direction, taken in the range 0.9 to 0.9 + a whole turn: a partner straight ahead brings the mark under the pointer after just over one turn, and the ring always visibly turns. `creep` grows one turn a minute while OPEN or EASING; whole turns are dropped when it stops (`settleCreep`) and it is zeroed when the ring is back on its mark. In a wreck the lamps go out over eight ticks, not in one frame. Glow pass: the field's two bands along the opening's edge, the seam between the jaw tips, the billow's strands, the membrane (one sheet of additive quads, no depth written), ripples, the tear, the band running once round, wisps at the vanes. A missing model, clip or curve draws nothing or falls back to a plain ramp.

## 3. Hooks into other machines
- Ward: LINK and OPEN ask `Wards.blocks(level, middle, Wards.RIFTS, 0.35F)` for this gate and for the partner. `WardConsoleBlockEntity.quench` calls `wardShut` on a gate inside a ward with RIFTS on that is linking, linked or open (`wardCanStop`): sealed, then its link released, by the ordinary steps, both gates.
- Temporal Core: `RiftProjectorBlockEntity.blastCore` lists gates; `knockOut` cuts the gate's power (`powerFail`): it seals if open and goes dark, its link left made.
- Rift Power Port / Rift Kinetic Port: `RiftGateBlockEntity.overFloor`.
- Rift Control Desk: the `field` knob.
- Builder stick, `/riftwalk sweep`, `RiftStructureBlock` clicks: `RiftGateBlockEntity.at` / `overFloor`.
- Create links: `CreateHook.links(level, gate, "gate")`.

## 4. Sounds
Each one-shot is started on the frame `tools/synth_gate_sounds.py` names: power_on (POWERING begins), power_off (POWERDOWN begins), shoe (link frames 30, 68, 108, each pair pitched a little apart), linked (120), unlink (link falling through 114, 74, 36), chime (OPEN pressed), seam (open 12), billow (open 34), barrier (clear starting either way), zip (open falling through 34), vent (venting begins), horn (WARNING begins, then every 40 ticks), break, cool (three seconds into the wreck, then every fifteen until it is cool), reset, cross (each crossing, at both gates; lower for a vehicle; at most one every three ticks). Loops are the client's.

## 5. The body cells and how they were checked
`GateShape.body()`: the ring, 3 deep (d = -1..1), rows y = 1..9 out to `RING_HALF` = 5, 5, 5, 5, 5, 5, 4, 4, 2 cells each side, less the opening; the buttresses a = 6..7 each side, d = -2..2, y = 1..8; the crown housing a = -1..1, d = -1..1, y = 10..11; and `EXTRA`, mirrored four ways: (5, 8, 0) the caps on the ring's shoulders, (2, 10, 0) the crown's hood, (4, 1, 2) the barriers' kerb blocks, (5, 4, 2) the trunnions.

`python3 tools/gate_cells.py [MODEL.json]` reads those rules out of `GateShape.java`, samples every cell of the gate's space on a 6 x 6 x 6 grid against the model's boxes and prints each layer, the cells the code makes solid that are under a fifth full, the cells left open that are half full or more, and anything in the opening or the way through it. Run against the delivered model (`rift_gate.json`, 811 boxes, 2026-12-11): 328 solid cells, 3 desk, 43 threshold; no solid cell under a fifth full; no open cell half full or more. `RING_HALF`'s eighth row and the four `EXTRA` cells came out of the first run of this check (they were open and 50% to 85% full). In the way through, the model has only the barriers (11% of a cell, a low bar), a deck trim 0.1 high, and the jaws' tips in the opening's top and bottom rows.

Left open on purpose: the two semaphore posts (a thin post in an otherwise empty cell), the barriers (a low bar across the way: a sealed gate is walked through), the jaws' tips in the top and bottom rows of the opening.

## 6. Test hooks (saved values, set with `/data merge block`)
- `TestPress:"..."`: `power_on`, `power_off`, `link_on`, `link_off`, `safety_off`, `safety_on`, `open`, `seal`, `prev`, `next`, `reset`, `stop`. Read in the next tick and cleared; it goes through `linkInput`, the same way a console does.
- `TestField:n` (0..4): the FIELD knob.
- Written straight in: `Energy`, `Strain` (0.9f eases; 1.2f seals itself, or with SAFETY off starts the warning), `StateAt` (set 1,300 ticks back to skip a wreck's cooling).
- Read: `Formed`, `State`, `PowerOn`, `LinkOn`, `SafetyOff`, `Stopping`, `Knob`, `Field` (0..80), `Power`, `Link`, `Open`, `Clear`, `Strain`, `GateName`, `DestPos`, `PartnerPos`.

## 7. Trying it by hand
1. Creative, Rift Builder Stick, sneak-use until it says Rift Gate, use on the ground: platform, port, gate, facing the way you look. Do it twice, some way apart (or in another dimension). Or by hand: lay 15 x 7 Rift Frame, break the centre one and set the Rift Gate there.
2. Feed each (a Power Port in the platform, FE into the controller, or a Kinetic Port). Right-click the controller or the body for a status line.
3. At the desk (front row, left end as you face the front): POWER. Lamp strips climb, vanes twitch, pumps turn.
4. ROUTE console: NEXT until the display names the other gate.
5. LINK: both rings turn, three stops, six shoes; gold insets, then the band.
6. FLD up three clicks: the violet bands climb to the crown. A fourth click goes back ("held at the mark").
7. OPEN: chime, jaws, seam, billow, membrane, barriers down. Walk, throw items, shoot, ride a minecart on rails laid up to the opening on both gates.
8. Throw a lot through quickly: vanes vent at 60%, barriers come up at 80% ("Gate easing: wait").
9. SEAL; LINK off; POWER off. Or STOP from open and watch it walk down.
10. Failure: open, SAFE OFF (bars across the vanes, orange strip), FLD to 4 and wait, or push traffic through: horn for eight seconds, then the break. SAFE OFF back, wait a minute, RESET.
11. Cut the power while open: it seals and goes dark; power it again and it is still linked.
12. Close a ward with RIFTS on round an open gate: it seals and unlinks.

## 8. What the test section covers (`tools/startup_test.py`, "# 2.161: Rift Gate")
Two gates at (62, Y-1, -24) facing south and (62, Y-1, 24) facing west. In order: no platform, no forming; forming, body, opening, desk for both facings, consoles, names; MAIN POWER refused with an empty store (thrown on the console); powered from the console, LINK thrown with it refused; LINK refused without a destination; NEXT; LINK (both linking, the other's switch on), both linked; OPEN refused below the mark; FIELD (both gates, a notch a second); OPEN; an item and a pig through A found at B, east of B's plane; LINK off refused while open; easing at 80%; SEAL, threshold cells kept; self-seal at the limit and the rest; open again; power lost while open (dark, link left made) and powered again; STOP in order; SAFETY off, warning, break, RESET refused twice, cooled, recovered; platform broken; controller removed.
Not covered by it: the ward's two hooks, a core's blast, a player or a minecart crossing, another dimension, the membrane turning things back, a blocked far side, the client (renderer, loops, easing), the Kinetic and Power Ports, the builder stick.

## 9. Changed after the fresh-eyes review (main session, 2026-12-11)
See `reviews/review-2.161.0.md` and the ROADMAP entry. What section 2 above says differently now:
- The ticket on the other gate is renewed only while this gate is powered, and asked for on the first tick after loading. A dark pair with its link left made unloads.
- `Creeping` in the update is `state == OPEN || EASING`, not the tick's flag.
- `beginUnlink` on a gate that is sealing, powering up or powering down sets `cutLink`; the step in hand ends and the link is then released.
- An OPEN gate whose loaded partner is not opening, open, easing or warning seals itself (a pair out of step after a reload).
- LINK off at a dark gate's own switch is refused (no power). A dark gate still lets go when the other gate releases.
- FIELD is refused unless the gate is powered, linked and not on its way down; the knob goes to 0 when the link is released, when the gate goes dark, on a break and on `drop`. A gate powered again with its link left made takes the knob of its partner if that one is still powered.
- The wards are asked last in LINK.
- `sweepSpace(true)` leaves cells another machine claims. `/riftwalk sweep` takes threshold cells with no gate.
- Client: insets follow the power; the warning's lobes are eased (`lobeK`); the rolling loop's level is the ring's speed from the link clip's `turn` curve and it is silent in RECOVERING; the gold arc grows and fades.
- Builder stick: `lay` and Ward mode let a gate dismantle itself; Gate mode lays a three-block step in front of the desk.
- Test: 40 checks (three added: FIELD refused before a link, LINK off refused on a dark gate, the knob back at 0 after a release); the pig is tagged.

## 10. The revamp (2.163.0)
Code side of `docs/references/rift_gate_revamp_sheet.md` (sections 2, 3, 5, 6). The model, clips and sounds are the art agent's; the Java was written against the sheet's contract at the same time. Started by one code agent (stopped by a usage limit), finished by a second; this section covers both.

### Timing
- `T_POWER = 100, T_LINK = 240, T_OPEN = 240, T_CLEAR = 30, T_BREAK = 80, T_RECOVER = 200` (were 40, 120, 100, 20, 60, 160). The progress values still move one frame a tick and the start-up clips still run backward.
- A gate saved by 2.161 has no `ClipSet`; when read, its four progress values are scaled to the same fraction of the new clips (`ClipSet` 2 is now saved and sent). A gate that was powered, linked or open still is.
- Sounds (server): `GATE_SHOE` at link 60, 136, 216 (its clack lands on the hits 72, 148, 228); `GATE_PIN` at 76, 152, 232; `GATE_UNLINK` as the link runs back through 238, 158, 82 (the pins lift, then the shoe lets go on its hit: `tools/synth_gate_sounds.py`); `GATE_UNFOLD` open 10, `GATE_CHARGE` 80, `GATE_BEAM` 120, `GATE_SEAM` 134, `GATE_RIP` 154, `GATE_BILLOW` 178; sealing: `GATE_ZIP` as the open runs back through 154 (the tear has narrowed to the seam), `GATE_FOLD` back through 80 (the last arm starts to fold). `GATE_BARRIER` (now the booms) at clear 0 either way, its bell on frame 26 of the clip. The rest as before.
- The crossing: the plane is watched from the moment the seam is struck (open 134; before that the arms are only unfolding and charging, and the opening is air). How wide the crossing is (`spread()`) is the `rip` window, 154 to 184.
- The break is drawn on top of power 100, link 240, open 240, safety 10; recovery on top of power 100 alone.

### Renderer (`client/RiftGateRenderer.java`)
- Every node is found by name as the model is walked; a node, clip or curve that is not there is not drawn or falls back. A clip is posed even if it is not the contract's length (an older model keeps moving, clamped), but its curves are only read from a clip of the contract's length (`clip()`, `sized()`); otherwise each curve falls back to the sheet's own window as a smooth ramp (`cv()`, `turn()`, `fanAt()`).
- New nodes: six vanes a side; `pinion_*` turn about their own z at -6 x the index ring's angle (so they follow it through the link, the creep, the break's slew and the recovery); `fan_*` turn about their own z by the gate's eased `fan` (run up by the power clip's curve `fan`, faster venting and warning, run down in a wreck; each fan offset by 0.7 rad); `pin_*`, `cap_*`, `emit_*`, `boom_*` are moved by the clips only. Glow nodes: `capglow_<side>_<k>` light as the curve `caps` passes k/3 and pulse slowly (out with the lamps in a wreck, back with `recover`'s `caps`); `emitglow_k` glimmer as arm k unfolds, brighten with `charge`, breathe while open, violet to pale, orange in a warning; `coilglow` with the eased field (and so with the power), orange past the mark. `barrier_*` and `jaw_*` are no longer referred to.
- The beams start at each arm's tip as it is posed this frame: `gate.emit_tip` (in the arm's own space) taken through the arm's pose into model space; with no `emit_tip`, the origin of `emitglow_k`. No arms, no beams.
- The membrane's edge sits on `gate.emit_hold` (the tips in their hold pose) and on the opening's outline (`gate.outline`) between them (`GatePortal.shape`).
- The vanes' breathing comes in with the sheet (open 178 to 214) instead of the old spread.

### The portal (`client/GatePortal.java`)
In the sheet's order, every look from the open clip's curves or the gate's eased values (`lobeK`, `strainC`, and the new `edgeK`: how much the torn edge is moving, eased 0.08 a tick; the embers follow it):
1. beams from the eight tips to the middle (the head travels out over 120-124; they fade 150-165), gathering strokes at the tips while they charge (stopping as the beams fire); the spark is ten curling wisps and four thin rays, drawn out into the seam and gone as the tear opens. No ball.
2. the seam runs from the middle down to the sill and up to the top (`zip`); the tear (`rip`) opens from its middle out to the ring, ragged: the outline is value noise along the edge that only crawls with time, so the same size is the same shape. Its edge burns gold while it is a bare tear and whenever it moves; embers (short strokes) leave it while `edgeK` is up. Inside, a translucent black fill (`LateGlow.fill()`, `RiftRenderTypes.SKY_FILL`, put first in `LateGlow`'s buffers so the glow is laid over it): 0.86, a little more at the tunnel's far end.
3. the tunnel (`depth`): nine rings and fourteen streaks (six and eight at machineEffects 1), each point placed on the plane where the eye would see it if it lay d blocks behind (d to 16 at full depth), so it shifts against the opening as the eye moves, from the front and from the back alike; the rings run away and narrow, turn, and fade toward the far end; everything is cut off at the opening's present edge. Nothing is drawn behind the plane.
4. the sheet (`flood`, `billow`): floods out sideways from the torn seam, its front a soft crest; three crossing trains of slow waves whose crests are soft lines of light, shifted a little with the eye; rings where something crossed (three, spreading, cut off at the edge); the billow swells the sheet out of both faces once and throws a spray off its front, flung toward the ring and out of each face.
5. the veins (`veins`): `WardPylonRenderer.veilAt` at scale 2.4, with its dark regions held at 0.6 of the veins (a new overload with the floor as an argument; the ward's own call passes 0.2 and is unchanged), drawn thin (smoothstep of the pattern), violet toward white, flaring with strain and near a crossing; in a warning orange, with the edge pulled off the ring in lobes; in a break the sheet tears from the top down (curve `tear`), its front burning.
- Grid: 40 x 40 at machineEffects 2, 28 x 28 at 1, over what is open now (its columns run from the tear's left edge to its right, so the ragged edge is the grid's own). Fill and the faint film go to `LateGlow.fill()` and `LateGlow.plain()` (no bloom); strokes to `LateGlow.glow()`. About 1,700 calls to `veilAt` a frame per open gate.

### Preview
`/tmp/gateprev/prev.py` ports `GatePortal` to numpy function for function, with a small software rasteriser and a flat mock of the ring (no model). Stills in `/tmp/rr/gate2/portal_*.png`: beams and spark (open 128), seam (150), tear half open (169), flood with billow (190), late flood (204), open from the front, 40 degrees off axis, behind, close and from the side, a crossing, the warning, a break. Looked at, and changed after looking: the veins (the ward's dark regions left a 7-block sheet all dark or all lit depending on where it stood: the floor), the waves (spots, then lines), the flood (from the seam sideways, not a blob from the middle), the billow's strands (were a comb of chevrons), the warning's veins (were white, now orange). The emitter tips are the model's (`gate.emit_hold` for the edge, `gate.emit_aim` for the beams), read from `rift_gate.json` as written at 20:20.

### Other files
- `client/GateLoopSound.java`: the drone comes with the sheet (open 178 to 214); the roll's level is the turn curve's speed from `RiftGateRenderer.turn` (the clip's, or the sheet's), scaled to the new, slower turn.
- `client/ClientHooks.java`: `gateFan` (the fans' rate for the block entity).
- `client/LateGlow.java`: `fill()`.
- `client/WardPylonRenderer.java`: `veilAt` public, and the overload above.
- `lang/en_us.json`: the six new subtitles and the booms' one, from `tools/gate_lang.json`.
- `tools/startup_test.py`: waits lengthened for the new clips; the expected `Link` 240 and `Power` 100; STOP must now take at least 14 s (was 7); new checks: the link is still linking after six and a half seconds, the gate is still opening (part-way) after seven, and a 2.161 save (`ClipSet:1,Power:40.0f`) is read as power 100 and saved as set 2.
- Not tested by the server test: the sound frames, the crossing's start at the seam, anything on the client.
- `machine/GateShape.java` and `tools/gate_cells.py`: brought into line with the rebuilt model (3,834 boxes, as written at 20:20 on 2026-12-11). Before: 24 cells the model fills half or more were open. Added to `EXTRA` (mirrored four ways): (5, 7, 0), (5, 7, 1), (5, 9, 0), (5, 9, 1), (3, 9, 0), (3, 9, 1), (2, 10, 1); and a new `EXTRA_LR` (mirrored left and right only, because the front corner at a = -5 is the desk and at a = +5 it is empty): (5, 1, -3). `gate_cells.py` reads `EXTRA_LR` too. After: 352 solid cells (was 328), 3 desk, 43 threshold; no solid cell under a fifth full, no open cell half full or more, nothing in the opening or the way through. A standing gate stands the new cells by itself at its next structure check (`standBody` runs on every check while formed). If the art agent changes the model again, run the check again.
