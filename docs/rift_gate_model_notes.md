# Rift Gate: model, clips and sounds (2.163 rebuild, art side)

Written by the art agent on 2026-12-11 for the revamp sheet (`docs/references/rift_gate_revamp_sheet.md`). The first
model's notes are kept as `rift_gate_model_notes_v1.md`, its script as `tools/rift_gate_model_v1.py`. Everything here
was run or measured; nothing was seen in game or heard by ear.

## Files and how to rebuild

- `tools/rift_gate_model.py` writes the model and prints the checks. `python3 tools/rift_gate_model.py --check FILE.json
  [index=radians]` runs the same checks on any model file (for example one posed by `tools/pose_model.py`); `--turns`
  after the output name also checks the authored model with the index ring turned 0.6, 2.09 and 2.5 rad.
- `tools/clip_author.py`, section "2.163: the Rift Gate, rebuilt", bakes the eight clips. It imports the model script
  for its numbers (shoe travel, pin drop, cap rises, the arms' unfold and hold angles, vane angles, bar travel), so the
  two cannot drift apart.
- `tools/zfight_check.py`: the gate's held poses are in `HELD['rift_gate']` (see below).
- Installed model: `src/main/resources/assets/riftwalk/machine/rift_gate.json`, 4,018 boxes, md5
  `e7fcf399d3930915c9582d1546772442`.
- `tools/synth_gate_sounds.py` writes the twenty-six `gate_*.ogg` files. All twenty-six are registered in `ModSounds.java`
  and `sounds.json`; subtitles in `tools/gate_lang.json` (the six new lines were added there by the first art agent;
  `en_us.json` was not edited from here).

Rebuild, in this order (one heavy step at a time; none while `/home/claude/logs/test.lock` exists):

```
python3 tools/rift_gate_model.py /tmp/rr/gate2w/raw/rift_gate.json --turns
python3 tools/clip_author.py /tmp/rr/gate2w/raw/rift_gate.json /tmp/rr/gate2w/out/rift_gate.json
python3 tools/zfight_check.py /tmp/rr/gate2w/out/rift_gate.json --fix /tmp/rr/gate2w/out/rift_gate_fixed.json   # about 5.5 min
cp /tmp/rr/gate2w/out/rift_gate_fixed.json src/main/resources/assets/riftwalk/machine/rift_gate.json
python3 tools/synth_gate_sounds.py src/main/resources/assets/riftwalk/sounds
```

The output file must be named `rift_gate.json` for clip_author and zfight_check to find their tables. Do not pipe the
model script into `head`: it writes the file after it prints. After the copy, `gate.top` and `tips` in the installed
file were set to 11.77 by hand to match a later one-line change in the script (the script now writes the same values;
boxes untouched).

## Model

Origin: the centre of the platform's top. +z is the front, +x along the plane to the operator's right. Rotation about
+z is counter-clockwise seen from the front. Authored pose: dead and sealed (shoes back, pins up, caps down, emitters
folded, vanes shut, bars clear, booms down, semaphore arms level).

### The ring, in three layers (axis y 3.5; radii are apothems of the eight-sided outline, chamfer flats 0.04 further out)
- Liner, 3.5 to 3.85, full depth (z -1.45..1.45) with a brass lip and a stepped edge to z 1.525. Its inner face is in
  panels with dark seams. Eight pockets (z -0.25..0.25, 0.33 deep) hold the emitter arms; each pocket has brass end
  blocks and a dark floor. The liner never moves (nothing in any clip touches it).
- Stator, 3.85 to 4.6, recessed: a dark body to z 0.86, copper coil packs (z 0.86..0.99) with copper bands, the glow
  node `coilglow` in the gaps between packs (z 0.86..0.93), five chrome grille bars along each flat at z ~1.06, edge
  frames and bolted cross straps.
- Outer ring, 4.6 to 5.5, z -1.45..1.45, cast steel, with a raised rim band, a bolt every 0.45 on each face's ledge and
  a gilt line at the ledge's inner edge. On the rim: radial ribs, bolted segment joints at 33.75 and 56.25 degrees (and
  mirrored), two lifting eyes each side of each gearbox.
- Index ring (node `index`, origin on the axis, turned by the renderer about z): on each face, z 1.47..1.75, 4.95 to
  5.42 in 48 segments (slate inner band with a bolt per joint, dial outer band, a gilt tick every 45 degrees), 96 steel
  teeth out to 5.6 (pitch radius 5.51), the gold mark at 56.25 degrees as before. Its lower arc is under the deck, as in
  2.161 (departure 1). Seven roller trucks per face on the outer ring's ledge (0, 45, 90, 135, 180, -30, 210 degrees):
  two rollers on the ring's inner edge and a strap over its face.
- Drive: a gearbox on each upper chamfer (45 and 135 degrees, radius 5.5..7.1) with a ribbed motor drum on top; four
  pinions `pinion_0..3` (0 front right, 1 front left, 2 back right, 3 back left) of pitch radius 0.918 = 5.51 / 6, 16
  brass teeth, centred 6.43 from the axis at z +-1.61. At the authored angle a pinion gap faces a ring tooth, so the
  renderer's -6 x index turn keeps them meshed.
- Yokes at 0 and 180 degrees: a block from the rim to the pier, a cheek over each face (z 1.86..2.33) with copper
  bands, a trunnion and bolts.
- Lock shoes at -22.5, 22.5, 67.5, 202.5, 157.5, 112.5 degrees (pairs 0+3, 1+4, 2+5 mirror). Fixed: a boss on the
  corner, a ram housing on each face with a band, an end cap, a gaiter, bolts, and a pin housing on the side of the ram
  housing. Moving (`shoe_k`, x = the radius outward): on each face a toothed copper nose, a brass wedge pad, a ram, the
  pin plate and the pin socket; `inset_k` (glow) on the pad. `pin_k`: a chrome pin with a red head on each face, over
  the socket in the seated position.
- Crown housing x -1.6..1.6, y 9.0..10.85, cornice and roof vent to 11.41, two lifting eyes, a warning lamp case (glass,
  not glow) to 11.77; shoulders with grilles, louvres, a bearing scale, an access door, a maker's plate, the pointer
  over the index ring (`gate.pointer`). Copper conduits from the shoulders down the chamfer rim to the gearboxes.

### Buttresses (right one built, mirrored)
- Foot x 5.95..7.5, z +-2.5, y 0..0.42 with anchor bolts. Core: an inner wall (x 6.15..6.62) and a body whose outer face
  is battered (x 7.30 at y 0.4, coming in 0.35 over 7.4). Truss: H-section columns at the four corners (the outer ones
  leaning with the face), girders across the front and back at y 2.55, 4.55, 6.35, 7.65, X-braces with gussets and a
  centre plate in the three upper bays, dark vent panels behind them, rivet lines; girders along the outer face; an
  X-brace under the vane bank. A cable tray with three copper cables up each inner column, front and back.
- Outer face: the vane bank of six in a recess (y 1.75..5.32, z -1.3..1.95), the locking bar's two rails, wear streaks;
  a finned dump bar above it (glow `dump_r`/`dump_l` between the fins); two fan cowls above that (fans at y 6.79, z 1.12
  and -0.42) with shrouds, guards and motors; a ladder at z -1.92..-1.48 from the foot to the walkway, with a cage round
  its upper part.
- Top: a cap plate and a grating walkway (top y 7.95), toe boards, gilt handrails on posts all round (gap where the
  ladder arrives), a junction box with copper feeds across to the gearbox's motor; a head beam and haunch from the pier
  to the gearbox.
- Pump: a casing on the front and back faces in the lowest bay, the shaft `pump_r`/`pump_l` along z at (+-6.84, 1.45)
  with a coupling disc and three keys at each end; a discharge pipe down to the deck.
- Lamp strips: `strip_0`, `strip_1` on the sill blocks beside the way; `strip_2..5` up the inner columns' front and back
  faces in four lengths; `strip_6` on the chamfer rim each side of the gearbox; `strip_7` across the crown hood.

### Caps, booms, semaphores, deck, desk
- Capacitor stacks at (+-5.15, -2.92), between the ring and the buttress at the back: a fixed base (octagonal can, bands,
  gilt collar, terminal box, a copper busbar to the buttress). Stages `cap_x_0` (child of frame, pos at the base's top
  y 1.3), `cap_x_1` (child of 0), `cap_x_2` (child of 1, with an insulator terminal): fluted bodies, steel and chrome
  rings, a gilt collar; `capglow_x_k` a ring on each stage. Down, they nest inside each other; each `dy` rises 1.0, 0.95,
  0.9 out of the one below and stays engaged.
- Booms `boom_f_l`, `boom_f_r`, `boom_b_l`, `boom_b_r`: pivots at (+-3.97, 1.06, +-2.0), arm along local +x (the right
  ones turned half round), 3.95 long so each pair meets on x = 0 with a 0.04 gap; hazard-striped, steel bands, red tip,
  a counterweight behind the pivot. Posts at z +-2.27 with a hub bracket, a red cap and a plate. `+drz` raises (pi/2
  upright, standing beside the way at |x| ~3.97).
- Semaphores as 2.161, moved to x +-4.2, arm pivot z +-3.42 (post z +-3.06), with a lamp case (glass) on the post and a
  lens on the arm.
- Deck: tread down the middle of the way, plate either side, hazard chevrons at z +-(0.5..0.88), four drains, gilt
  edges; nothing on the way stands higher than 0.03 (`lanelamp` 0.028, drains 0.026, chevrons 0.025). Outside the way:
  tread plates, a grated trench beside the ring's foot and one beside each boom post toward the buttress, hazard edges;
  sill blocks where the index ring goes into the deck.
- Desk: three plinths as before (`desk`).

### Emitter arms
`emit_0..7`, clockwise seen from the front starting at the crown (0 crown right, 1 right chamfer, 2 right side upper,
3 right side lower, 4..7 their mirrors going up the left side). Each node's origin is its hinge, 0.1 behind the liner
face, at z 0; local +x runs along the arm, local +y points into the opening once folded (the left arms use rot y = pi
so that the same numbers mean the same thing). `+drz` unfolds. Lengths: 1.3 (crown arms, two share the 3-wide crown),
2.0 (chamfers), 1.9 (sides). Unfold angles (pointing at the centre 0, 3.5): 1.1879, 1.2474, 1.4328, 0.8599. Hold angles
(tip about 0.5 inside the liner): 0.4797, 0.3047, 0.3213, 0.3213. `emitglow_k` (glow, child of its arm) at the tip.

### Checks (installed file, all run by me)
- `rift_gate_model.py --check`: 4,018 boxes; footprint +-7.500 x +-3.500; top 11.769; floating 0; underground 0 apart
  from the index ring's arc (140 boxes, lowest -2.10); outside the 15 x 7: none; glow problems (a glow tile outside a
  glow node, or a non-glow tile in one): none; named nodes missing: none, duplicated: none, old names (barriers, jaws)
  left: none; boxes in the 43 cells within half a block of the plane: none. Its two other lines are coarse: "in the
  opening's outline further out" counts the deck decals (chevrons, drains, lane lamps, up to 0.028 high) and "in the
  way" is a bounding-box test that the index ring's slanted segments trip; a corner-by-corner test found the index
  ring's highest corner over |x| < 3.5 at y -0.0185 (turned through one segment in 7 steps), and `gate_cells.py` found
  nothing in the opening or the way.
- A corner test of every fixed box against the opening's outline at any depth, above y 0.04: 0 boxes inside.
- The same contact check with the index ring turned 0.6, 2.0944, 2.5 rad: floating 0 each time.
- Posed with `pose_model.py` from the installed file, floating 0, underground 0 (index arc aside) and inside the 15 x 7
  for all 35 of: the seven HELD poses; power=14, 26, 40, 58; power=100 link=66, 79; power=100 link=240 open=17, 24, 40,
  80, 120, 200; ... open=240 clear=11, 18; ... clear=30 vent=8; ... safety=10 break=3, 10, 20, 28; power=100 recover=0,
  10, 24, 38, 54, 100, 145, 170, 200.
- `zfight_check.py --fix`: about 810 pairs per pose before, 542 faces moved, 0 after at rest and in all seven held poses,
  TOTAL 0. Different materials decided: the largest groups were dark seams over the liner panels, copper over gilt,
  slate over dial on the index ring (the two bands overlap 0.02), plate over gilt.
- `bug_screen.py` (whole run): RESULT CLEAN; check 8 "rift_gate.json 4018 boxes, 136 below ground" (the index arc counted
  from 0.1 under), check 9 "rift_gate.json 0".
- `gate_cells.py` against the present `GateShape.java` (352 solid, 3 desk, 43 threshold): solid but under a fifth full 0;
  open but half full or more 0; anything in the opening or the way 0. See "Body cells" below.

### The "gate" numbers
Kept with the same meaning: opening, ring_r 5.275, ring_z 1.75 (the index ring's outer face; was 1.56), centre, ring_in
4.95, ring_out 5.6, inner 3.5, half_depth 1.5, outline (unchanged), mark, slew, shoes, shoe_gap 0.35 (was 0.3), sema,
sema_drop, vane_y (six now), vane_ajar 0.14, vane_wide 0.85, vane_hang 1.1, bar_travel -1.62, pumps (+-6.84, 1.45, 0),
pump_axis z, lean 0.04726, pier_top 7.95, top 11.77, strips 8. sill_y 0.03 and crown_y 7.0 are now the deck and the
liner's crown (there are no jaws). Gone: jaw_part, barrier_z, barrier_drop.
New: emit_tip (per arm, in its own space: [L, -0.06, 0]), emit_hold (each tip in model space in the hold pose), emit_aim
(each tip fully unfolded), emit_unfold, emit_hold_angle, pin_drop 0.3, teeth 96, pinion_ratio -6, pinions (centres),
booms (pivots), boom_raise pi/2, caps (base tops), cap_rise [1.0, 0.95, 0.9], fans (centres), fan_axis.

## Clips
20 frames a second. SINE, QUAD, EXPO, LINEAR and CONSTANT only (no BOUNCE, ELASTIC, BACK or BEZIER in the gate's section).

| clip | frames | drive | sits on | tracks | curves |
|---|---|---|---|---|---|
| power | 101 | progress | nothing | cap_l/r_0..2 (dy), the 12 vanes | strips, fan, caps |
| link | 241 | progress | power | shoe_0..5 (dx), pin_0..5 (dy) | turn, inset_0..2 |
| open | 241 | progress | power, link | emit_0..7 (drz) | charge, beam, spark, zip, rip, flood, billow, depth, veins |
| clear | 31 | progress | the above | the four booms, sema_f, sema_b | none |
| vent | 21 | progress | power = 100 | the 12 vanes | none |
| safety | 11 | progress | power | bar_l, bar_r | lamp |
| break | 81 | time | power 100, link 240, open 240, safety 10 | shoe_1, pin_1, the 8 arms, cap_l_2, cap_r_2, bars, vanes | slew, tear |
| recover | 201 | time | power 100 alone | shoes, pins 0,2,3,4,5, emit_1, emit_6, bars, vanes, cap_l_2, cap_r_2 | slew, turn, strips, caps |

- power: left stage k rises over 8+12k .. 20+12k, the right one 4 frames behind (SINE in-out); `caps` steps up a sixth
  as each stage seats (20, 24, 32, 36, 44, 48; 6 x caps = rings lit). `fan` 0 to 1 over 30-90. Vanes: left k from
  50+3k, right k from 52+3k, out to 0.45 rad by +6, back to ajar 0.14 by +17; all still from 84. `strips` 0 until 4,
  1 at 96.
- link: `turn` 0 to 0.6 over 4-56, back to 0.3 over 84-132, on to 1 over 160-212. Shoes dx 0 to -0.35 over hit-12 to
  hit (QUAD in: speeding up into the ring), HITS 72, 148, 228 for pairs 0+3, 1+4, 2+5. Pins dy 0 to -0.3 over hit+4 to
  hit+10 (QUAD in). `inset_p` 0 until the hit, 1 eight frames later.
- open: emit_k drz 0 to its unfold angle over 10+8k .. 24+8k (SINE in-out), held, then back to its hold angle over
  190+2k .. 206+2k. Curves exactly as the sheet: charge 80-120, beam up 120-124 held to 150 down by 165, spark
  122-134, zip 134-154, rip 154-184, flood 178-214, billow 0 at 178 / 1 at 188 / 0 at 206, depth 196-236, veins 206-236.
- clear: front booms drz 0 to pi/2 over 0-22, back over 3-25 (SINE in-out); semaphore arms 0 to 0.87 over 8-26 (QUAD
  in, into their stops). HIT (bell) 26.
- vent: vane k (left) 0 to 0.71 over 2k .. 2k+9, right one frame later. safety: bars dz -1.62 over 0-8; lamp 7-10.
- break (all on top of its four base clips): HIT 0. pin_1 dy +0.3 over 0-2 (shot back up). shoe_1 slips back to
  net -0.14 over 2-5, then droops 0.42 rad about the gaiter's mouth over 6-24 (net dx -0.074, dy -0.310, drz 0.42).
  emit_1 and emit_6 are thrown back toward the back face (dry +-0.9 over 1-8) and hang (drz +1.55 over 8-22, +1.7 by
  50). The six other arms snap home (drz -hold over 26-30, QUAD in). cap_l_2 and cap_r_2 drop (dy -0.9 over 25-30,
  QUAD in). Bars knocked back past park, dropped and leaning (2-13); vanes blown to hang 1.1 (4-13). `tear` 1 to 0 over
  0-20; `slew` 0 to 1 over 2-30 (QUAD in, dead stop). The SLAM is frame 30 (arms home, top stages down, ring jammed).
  Nothing moves after 30 but the two hanging arms' last 0.15 rad of sag (to 50).
- recover: frame 0, compared number by number with link 240 + open 240 + safety 10 + break 80: largest difference
  2.0e-16 (bar_l); every track and curve at frame 200 is 0 but strips = caps = 1 (as power 100). Sequence: hanging arms
  lifted back into the plane 4-18 and folded home 14-32; shoe_1 squared up 24-36, drawn back 36-40 (HIT 40); pins 2+5
  lift 44-50, shoes 2+5 release 50-58; pin 4 56-62, shoe 4 62-70; pins 0+3 68-74, shoes 0+3 74-82; `slew` and `turn`
  1 to 0 over 86-150; vanes back to ajar 120-152 (lowest first); bars stood up 140-150 and home 152-160 (HIT 160);
  the top stages rise again 162-176 (left) and 166-180 (right); `caps` 0 until 150, 4/6 at 160, 5/6 at 178, 1 at 182;
  `strips` 0 until 160, 1 at 196.
- Every clip's frame 0 is all zeros (break's `tear` curve starts at 1, as asked).

## Sounds
Mono, 44.1 kHz, Ogg Vorbis, fixed seeds. Times are seconds into the file; "measured" is the steepest rise of the level
near each event on the decoded file (ffmpeg).

| sound | s | start on | events (measured) |
|---|---|---|---|
| gate_power_on | 5.2 | power 0 | clunk 0.018; stage seats 0.998 1.198 1.599 1.798 2.198 2.398 (frames 20 24 32 36 44 48); hum rising 0.1-4.8; fans 1.5-4.5; vane flutter 2.5-4.2 |
| gate_power_off | 5.2 | power 100, going down | stages land 3.199 3.415 3.799 3.998 4.398 4.598 (frames 36 32 24 20 12 8); contactor 4.898 |
| gate_shoe | 1.0 | link 60, 136, 216 | push 0-0.6; clack 0.598 (72, 148, 228) |
| gate_pin | 0.8 | link hit + 4 (76, 152, 232) | slide 0-0.3; thunk 0.298 (hit + 10) |
| gate_linked | 3.0 | link 240 | chord D2 A2 D3, soft attack |
| gate_unlink | 1.4 | link falling through 238, 158, 82 | pin lift tick 0.298; release clack 0.498 |
| gate_unfold | 3.6 | open 10 | arm k latches at 0.4k + 0.7: 0.698 1.099 1.498 1.899 2.299 2.700 3.099 3.498 |
| gate_charge | 2.0 | open 80 | rising whine, fullest at 2.0 (120) |
| gate_beam | 2.4 | open 120 | firing 0.004; held to 1.5 (150); gone 2.25 (165) |
| gate_rip | 1.5 | open 154 | the tear 0-1.5 (154-184) |
| gate_fold | 3.6 | open falling through 80 | arms 7..0 seat at 0.712 1.112 1.524 1.899 2.298 2.712 3.112 3.498 |
| gate_barrier | 2.0 | clear 0, either way | booms 0-1.25; bell 1.298 (26) |
| gate_break | 3.6 | break 0 | crack 0.004; groan 0.1-1.5; slam 1.498 (30) |
| gate_reset | 10.2 | recover 0 | arms 0.2-1.6; shoe home 1.998 (40); releases 2.498 3.098 3.698 (50 62 74), pin lifts 0.3 before each; rumble 4.3-7.5, stop 7.499 (150); bars 7.998 (160); stages seat 8.798 8.998 (176 180); relays 8.1-9.8 |

Kept as they were (re-written by the same code, same seeds): gate_pump, gate_roll, gate_field, gate_drone (loops),
gate_chime, gate_cross, gate_seam, gate_billow, gate_zip, gate_vent, gate_horn, gate_cool. Loop seams as printed by the
script: pump 0.0070 against 0.0075 inside, roll 0.0013 / 0.0615, field 0.0163 / 0.0498, drone 0.0144 / 0.0401.

## Body cells
Against the 2.161 set (328 solid), the rebuilt model needs these 24 cells solid (sampled fill in the new model, and in
the first model): (+-5, 7, -1..1) 57-59% (28-33%), (+-5, 9, -1..1) 52-76% (0%), (+-3, 9, -1..1) 58-59% (27-31%),
(+-2, 10, +-1) 72% (38%), (+-5, 1, -3) 64% (0%: the capacitor bases). The code side's present `GateShape` already has
all 24 (EXTRA and EXTRA_LR, 352 solid). No solid cell of the 2.161 set drops under a fifth full. Cells that changed but
stay under half full (open, partly filled): (+-5, 2, -3) 39%, (+-5, 3/5, +-2) 41%, (+-5, 9, +-2) 23%, (+-4, 8, +-2)
24-25%, (+-4, 9, -1..1) 27-31%, (+-3, 10, -1..1) 30-33%, (+-2, 11, -1..1) 20-22%, (-1..1, 12, 0) 20-33%; and (+-7, 9,
-1..1) and (0, 7, 0) went from about a fifth full to nearly empty.

## Renders
`/tmp/rr/gate2/`, Blender, `machine_blend.py --mc --res 640 --samples 12`, one render per process, 640 x 480:
gate_authored_front, gate_authored_iso, gate_power_done_iso, gate_power_done_side, gate_link_done_iso (index turned
0.589), gate_open_hold_iso / _front / _back (open 240, clear 30, arms in the hold pose, booms raised), gate_broken_iso /
_front (break 80, index 0.589 + 2.0944), gate_close_ring, gate_close_arm_unfolded (open 150), gate_close_caps_raised,
gate_close_booms_down, gate_close_booms_raised, gate_close_shoe_hanging, gate_close_buttress, gate_beside_generator
(the gate and the Generator from the same camera, distance 26). Every glow tile renders lit and untinted in Blender;
in game they are tinted and dark until lit. The ground hides the index ring's arc under the deck.

What looks wrong or weak, plainly:
1. From the iso view the powered, linked and authored poses look much alike: the caps stand behind the ring, the pins
   and shoes are small at that distance, and Blender lights every glow tile in all of them.
2. The buttresses' front faces are only 1.35 wide, so their truss reads as a narrow dark column with braces; the
   outer face (vanes, dump bar, fans, ladder) carries most of their detail.
3. The back semaphore arm passes 0.03 clear of the right capacitor stack when the stack is raised; close but not
   touching (checked by numbers, and it looks tight in gate_close_caps_raised).
4. The hanging shoe in the wreck is hard to pick out among the trucks and pin housings even in its close-up.

## Departures from the sheet, and why
1. The index ring is whole and its lower arc is under the deck (140 boxes, lowest -2.10), as in 2.161: a ring round a
   sill 7 wide at deck level cannot stay above y 0.
2. Emitter arms are not one length: the two crown arms share the 3-wide crown flat and are 1.3 long; the chamfer arms
   are 2.0 and the side arms 1.9. None sits at the sill (an arm folded into the deck would stand in the flat way), so
   the eight are four mirror pairs: crown, chamfer, upper side, lower side.
3. Hold angles differ per arm (gate.emit_hold_angle) so every tip ends about 0.5 inside the liner.
4. `pin_k` "drops" along its own -y, which is across the ram (tangential), nearly vertical for the side shoes and
   nearly horizontal for shoes 2 and 5 by the crown.
5. The fans are on the buttresses' outer faces (axis along the face's normal, leaning with it), not on the front or
   back faces: the front and back faces are too narrow between the columns.
6. Capacitor stacks stand at the back, between the ring and each buttress (x +-5.15, z -2.92): the desk takes the
   front-left corner and the fans and ladder take the outer faces.
7. The shoe travel is 0.35 (was 0.3), so the drive in reads from further off.
8. `gate_billow` and `gate_zip` were kept as asked, but they were timed for the old clip: billow peaks 0.30 s after its
   start and the new `billow` curve peaks 10 frames (0.5 s) after 178; zip's thud at 1.00 s was the old sill jaw
   closing, and there are no jaws now.
9. Top of the model 11.77, not 14.

## Not done
Nothing was seen in game or listened to by ear. The start-up test and `build.py` were not run from here. `en_us.json`
was not edited. The renders do not show the portal (code side).
