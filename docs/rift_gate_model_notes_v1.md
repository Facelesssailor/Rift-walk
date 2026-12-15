# Rift Gate: model, clips and sounds (2.161, art side)

Written by the art agent on 2026-12-11. Everything here was run or measured; nothing was seen in game or heard by ear.

## Files and how to rebuild

- `tools/rift_gate_model.py` writes the model and prints the checks (contact, footprint, glow nodes, names, opening).
  `python3 tools/rift_gate_model.py --check FILE.json [index=radians]` runs the same checks on any model file, such as
  one posed by `tools/pose_model.py`.
- `tools/clip_author.py`, section "2.161: the Rift Gate", bakes the eight clips.
- `tools/zfight_check.py`: the gate's held poses are in its `HELD` table under `rift_gate`.
- Installed model: `src/main/resources/assets/riftwalk/machine/rift_gate.json` (811 boxes, md5 `78502c91ee5425e3077eab65c8938bcc`).
- `tools/synth_gate_sounds.py` writes the twenty `gate_*.ogg` files. Registered in `ModSounds.java` (`GATE_POWER_ON` ...
  `GATE_RESET`) and `sounds.json`. Subtitle texts are in `tools/gate_lang.json` (the same twenty lines are already in
  `en_us.json`; that file was not edited from here).

Rebuild, in this order:

```
python3 tools/rift_gate_model.py /tmp/rr/gate/raw/rift_gate.json
python3 tools/clip_author.py /tmp/rr/gate/raw/rift_gate.json /tmp/rr/gate/out/rift_gate.json
python3 tools/zfight_check.py /tmp/rr/gate/out/rift_gate.json --fix /tmp/rr/gate/out/rift_gate_fixed.json
cp /tmp/rr/gate/out/rift_gate_fixed.json src/main/resources/assets/riftwalk/machine/rift_gate.json
python3 tools/synth_gate_sounds.py src/main/resources/assets/riftwalk/sounds
```

The model script must not be piped into `head`: it writes the file after it prints.

## Model

Origin: the centre of the platform's top. +z is the front, +x is along the plane to the operator's right. Rotation
about +z is counter-clockwise seen from the front. Authored pose: dead and sealed.

What stands where (x across, y up, z front to back):

- Fixed ring: axis at y 3.5. Five flats above the deck (0, 45, 90, 135, 180 degrees). A collar, full depth (z -1.5 to
  1.5), from the inner flats (3.5 from the axis; the two chamfer flats 3.54) out to 4.55; a web behind it (z -1.1 to 1.1)
  out to 5.5: the web's two faces are the shelves the index ring rides on. Below y 1.3 the ring goes into the deck as
  a plain body (x 3.5 to 5.6), with the collar stepping in under the index ring's sweep. Top of the ring y 9.0.
- Index ring: on each face, a 32-sided ring from 4.95 to 5.6 out from the axis, z 1.1 to 1.56. Both faces are one node.
  It overhangs the flats by 0.1. Dial and slate tiles alternate, a brass bolt on every joint, a gold mark.
- Roller trucks and coil ribs: on the two upper chamfer flats (45 and 135 degrees) a copper-wound rib goes over the
  rim and over the index ring on both faces, with two rollers each side under it. At 0 and 180 degrees the buttress
  yokes do the same job (rollers show above and below each cheek). At the crown the hood covers the ring.
- Lock shoes: on the six corners of the ring that are above the deck. Each has a fixed boss on the rim's corner with
  a ram housing on each face; the moving part is a wedge pad on each face with its ram.
- Crown housing: x -1.55 to 1.55, y 9.3 to 11.0, z -1.78 to 1.78, roof to y 11.15, a shoulder each side; the gold
  pointer hangs from its front and back edges over the index ring.
- Buttresses: foot x 6.15 to 7.47, y 0 to 1, z -2.5 to 2.5. Pier to y 8, cap to 8.25, z -2.1 to 2.1: inner face upright
  at x 6.15 (0.55 clear of the index ring), outer face battered from x 7.35 at y 1 to 7.0 at y 8. A yoke at y 2.6 to
  4.4 puts a cheek over each face of the ring (z 1.62 to 2.12) with a trunnion disc at (5.05, 3.5). A head arm runs
  from the pier's head in to the rib on the upper flat, with a haunch under it.
- Vane bank: in a recess 0.3 deep in each buttress's outer face (face height 2.05 to 4.82, z -1.45 to 1.95). Four
  slats hang from hinges at 4.36, 3.88, 3.40, 2.92; the locking bar runs on two rails and parks at z 1.62.
- Dump bars: two finned blocks above each bank (face height 5.15 and 5.95).
- Pumps: the shaft runs through each pier along z at (6.85, 1.9); a casing and a coupling disc on the pier's front and
  on its back, a copper trunk from each casing over the foot to the platform.
- Jaws: crown halves hang from the crown flat (y 6.25 to 7.0), sill halves stand on the deck (y 0 to 0.36). Each
  half is 0.9 long; the two meet on x = 0. Each pair runs on two gilded guide rails 0.1 high (0.08 at the sill).
- Barriers: at z 2.0 and -2.0, a bar 7.0 long between two posts (x 3.52 to 4.02, 1.0 high). Up: y 0.635 to 0.835.
  Down: y 0.005 to 0.205, between two chequer kerbs 0.2 high with a ramp each side.
- Semaphores: post at (-4.15, 2.95) for the front, (4.15, -2.95) for the back, pivot at y 4.3, arm 2 long pointing
  away from the way.
- Desk: three plinths 1 high at x -7.5 to -4.5, z 2.5 to 3.5 (node `desk`).

### Checks

`rift_gate_model.py`, authored pose: 811 boxes; footprint +-7.500 x +-3.500; top 11.150; floating 0; underground 0
apart from the index ring's arc under the deck (38 boxes, lowest y -2.10: see "Departures", 1); outside the 15 x 7:
none; glow nodes with a non-glow box: none; named nodes missing: none; boxes in the 43 cells within half a block
of the plane, jaws and their four guide rails aside: none.

The same check on models posed from the installed file with `tools/pose_model.py` printed floating 0, underground
0 (and the same 38 index boxes) and footprint +-7.500 x +-3.500 for every one of these:

| pose | clips |
|---|---|
| authored | none |
| powered | power=40 |
| linked | power=40 link=120 |
| open | power=40 link=120 open=100 clear=20 |
| open, easing | power=40 link=120 open=100 clear=20 vent=20 |
| open, safety off | power=40 link=120 open=100 clear=20 safety=10 |
| broken | power=40 link=120 open=100 safety=10 break=60 |
| recover start, middle, end | power=40 recover=0, recover=80, recover=160 |
| part-way | break=3, break=8, break=14 on the broken pose's base; power=40 link=33; power=40 link=120 open=20; power=40 link=120 open=100 clear=10; power=40 recover=10 |

The authored model was also checked with the index ring turned 0.6, 2.09 and 2.5 rad: floating 0 each time.

`zfight_check.py` on the installed file: 0 pairs at rest and in each of the seven held poses, TOTAL 0. The fix moved
no faces on the final build: the 62 to 68 pairs of the first build were removed in the model script.
`bug_screen.py`: `RESULT: CLEAN` (check 8 notes "rift_gate.json 811 boxes, 34 below ground": the same arc, counted
from 0.1 under the deck).

### The "gate" numbers

| key | value |
|---|---|
| opening | 43 cells `[x, y]`: x -3..3 for y 0..4, x -2..2 for y 5, x -1..1 for y 6 (cell x spans x - 0.5 to x + 0.5, cell y spans y to y + 1) |
| ring_r | 5.275 (the middle of the index ring's width) |
| ring_z | 1.56 (the index ring's outer face; the back one is at -1.56) |
| sill_y | 0.36 (tip of the sill jaw: the seam's foot) |
| crown_y | 6.25 (tip of the crown jaw: the seam's head) |
| pointer | [0, 9.12, 1.71] (the pointer's tip; another at z -1.71) |

Added, not asked for:

| key | value |
|---|---|
| centre | [0, 3.5, 0] |
| ring_in, ring_out | 4.95, 5.6 |
| inner, half_depth | 3.5, 1.5 |
| outline | [-3.5, 0] [3.5, 0] [3.5, 5.0063] [1.5063, 7.0] [-1.5063, 7.0] [-3.5, 5.0063]: the opening's true edge |
| mark | 0.98175 rad: where the gold mark is parked, measured from +x (56.25 degrees; 33.75 clockwise of the crown from the front). A turn of 0.589 rad puts it under the pointer |
| slew | 2.0944 (a third of a turn) |
| shoes | -0.3927, 0.3927, 1.1781, 3.53429, 2.74889, 1.9635: the direction of shoe_0..5 from the axis |
| shoe_gap, jaw_part | 0.3, 0.5 |
| barrier_z, barrier_drop | 2.0, -0.63 |
| sema, sema_drop | [-4.15, 4.3, 3.28] and [4.15, 4.3, -3.28]; 0.87 rad |
| vane_y, vane_ajar, vane_wide, vane_hang | [4.36, 3.88, 3.4, 2.92]; 0.14, 0.85, 1.1 rad |
| bar_travel | -1.62 |
| pumps, pump_axis | [6.85, 1.9, 0] and [-6.85, 1.9, 0]; "z" |
| lean, pier_top, top, strips | 0.04996 rad; 8.25; 11.15; 8 |

Top level besides: glow_from 10; core [0, 3.5, 0]; lens [0, 7, 0]; ring 5.6; tips [[0, 11.15, 0]].

### Nodes

All are children of `frame` unless a parent is given. Positions are in the parent's space.

| node | pos | rot | boxes | what, and which way it moves |
|---|---|---|---|---|
| frame | 0, 0, 0 | | 452 | everything fixed |
| desk | 0, 0, 0 | | 11 | the three desk plinths (added) |
| index | 0, 3.5, 0 | | 132 | both index rings. The renderer turns it about z; no tracks |
| shoe_0 | 5.2014, 1.3455, 0 | z -0.3927 | 6 | lower right. Its x axis is the radius, pointing out: dx -0.3 is on the ring |
| shoe_1 | 5.2014, 5.6545, 0 | z 0.3927 | 6 | right, above the yoke. The one that lets go |
| shoe_2 | 2.1545, 8.7014, 0 | z 1.1781 | 6 | right of the crown |
| shoe_3 | -5.2014, 1.3455, 0 | z 3.5343 | 6 | lower left (shoe_0's mirror) |
| shoe_4 | -5.2014, 5.6545, 0 | z 2.7489 | 6 | left, above the yoke |
| shoe_5 | -2.1545, 8.7014, 0 | z 1.9635 | 6 | left of the crown |
| inset_0..5 | 0, 0, 0 in its shoe | | 2 | a glow strip on the outer face of each pad; moves with the shoe |
| jaw_crown_l, jaw_crown_r | 0, 0, 0 | | 4 | the -x and +x halves; dx -0.5 and +0.5 parts them |
| jaw_sill_l, jaw_sill_r | 0, 0, 0 | | 4 | the same on the deck |
| vane_r_0..3 | 6.9723, 4.3495 / 6.9963, 3.8695 / 7.0203, 3.3895 / 7.0443, 2.9095 (z 0) | z 0.05 | 3 | pos on the hinge, 0 at the top; +drz swings the slat's lower edge outward |
| vane_l_0..3 | the same with x negative | y 3.1416, z 0.05 | 3 | turned half round, so +drz opens these outward too |
| bar_r | 7.1985, 3.4285, 1.62 | z 0.05 | 4 | parked at the +z end of its rails; dz -1.62 puts it across the middle of the bank |
| bar_l | -7.1985, 3.4285, 1.62 | z -0.05 | 4 | the same; dz -1.62 |
| barrier_f, barrier_b | 0, 0.72, 2.0 and 0, 0.72, -2.0 | | 2 | dy -0.63 sinks it into its kerbs |
| sema_f | -4.15, 4.3, 3.28 | | 5 | pos on the pivot, arm along -x; +drz drops the tip |
| sema_b | 4.15, 4.3, -3.28 | y 3.1416 | 5 | arm along +x in the world; +drz drops the tip |
| pump_r, pump_l | 6.85, 1.9, 0 and -6.85, 1.9, 0 | | 23 | shaft along z with a disc at z 2.3 to 2.42 and -2.3 to -2.42; the renderer spins it about z; no tracks |
| strip_0, strip_1 | 0, 0, 0 | | 4 | on top of the four sill housings, y 0.6: x 3.6 to 4.5, then 4.62 to 5.56 |
| strip_2..5 | 0, 0, 0 | | 4 | up each pier's front and back face at x 6.24 to 6.36: y 1.15-2.55, 2.7-4.3, 4.45-6.05, 6.2-7.75 |
| strip_6 | 0, 0, 0 | | 2 | on the rim of each upper chamfer flat, from the rib toward the crown |
| strip_7 | 0, 0, 0 | | 2 | across the hood's front and back, y 10.5 to 10.62 |
| linkband | 0, 0, 0 | | 10 | a band on both faces of the collar, 4.33 to 4.43 out from the axis, round the five flats |
| safeglow | 0, 0, 0 | | 14 | a band on both faces at the opening's edge, round the five flats and down both legs to y 0.36. Amber tile |
| dump_r, dump_l | 0, 0, 0 | | 2 | the glow between the fins of the two dump bars. Amber tile |
| lanelamp | 0, 0, 0 | | 4 | inlays in the deck at x 1.35 and -1.35, z 0.56 to 1.2 and -0.56 to -1.2 |

Glow nodes hold glow tiles only: tile 10 for strips, insets, linkband and lanelamp, tile 12 for safeglow and the dump
bars. No glow tile is used outside a glow node.

## Clips

20 frames a second. SINE, QUAD, EXPO, LINEAR and CONSTANT only: no BOUNCE, ELASTIC, BACK or BEZIER. The baked
tracks were scanned for turning points: the only ones are the vane's one test movement in `power`, the billow, the two
reversals in `turn`, and shoe_1's dx in `recover` (the node's origin moves in as the shoe is squared up about its
pivot, then out as it is drawn back; the part itself does not reverse).

| clip | frames | drive | sits on | tracks | curves |
|---|---|---|---|---|---|
| power | 41 | progress | nothing | vane_l_0..3, vane_r_0..3 | strips |
| link | 121 | progress | power | shoe_0..5 | turn, inset_0, inset_1, inset_2 |
| open | 101 | progress | power, link | jaw_sill_l, jaw_sill_r, jaw_crown_l, jaw_crown_r | seam, billow, spread |
| clear | 21 | progress | the above | barrier_f, barrier_b, sema_f, sema_b | none |
| vent | 21 | progress | power = 40 | the eight vanes | none |
| safety | 11 | progress | power | bar_l, bar_r | lamp |
| break | 61 | time | power = 40, link = 120, open = 100, safety = 10 | shoe_1, the four jaw halves, bar_l, bar_r, the eight vanes | slew, tear |
| recover | 161 | time | power = 40 alone | shoe_0..5, bar_l, bar_r, the eight vanes | slew, turn, strips |

- power. Each vane opens to 0.42 rad and settles at 0.14 (ajar), once: vane k of the left bank starts at frame
  5 + 3k, peaks 5 frames later and is still 13 frames after its start; the right bank is one frame behind. All still
  from frame 28. strips: 0 until frame 2, straight to 1 at 38.
- link. turn: 0 to 0.6 over frames 2-28, back to 0.3 over 42-66, on to 1.0 over 80-106 (slow at both ends each
  time). Shoes: dx 0 to -0.3, speeding up all the way and stopping dead: pair 0+3 over frames 30-36, pair 1+4 over
  68-74, pair 2+5 over 108-114. HITS: frames 36, 74, 114. inset_p: 0 until the hit, 1 four frames later.
- open. Frames 0-14 nothing. Sill halves part over 14-22 (fast first, so that backward they shut fast and stop:
  HIT at frame 14 when sealing). Crown halves part over 18-30. seam 0 to 1 over 18-34. billow 0 at 34, 1 at 40, 0 at
  52. spread 0 to 1 over 52-84. Frames 84-100 nothing.
- clear. barrier_f dy 0 to -0.63 over frames 0-15, barrier_b over 2-17. sema_f drz 0 to 0.87 over 5-17, sema_b over
  6-18. HIT (the bell): frame 17.
- vent. Each vane drz 0 to 0.71 (0.14 + 0.71 = 0.85, wide): vane k over frames 1 + 2k to 13 + 2k.
- safety. Both bars dz 0 to -1.62 over frames 0-8. lamp: 0 until 7, 1 at 10.
- break. shoe_1: dx 0 to 0.18 by frame 3 (it slips two thirds of the way back along its ram), then over 5-18 it
  droops 0.42 rad about the mouth of its ram's gaiter (dx to 0.23997, dy to -0.28135, drz to 0.42) and stays. tear: 1 to
  0 over frames 0-12. Bars: dz 0 to 1.64 over 2-9, dy to -0.08 over 5-10, drx to 0.14 over 5-13 (knocked back to just
  past park, out of the upper rail, leaning; the lower slide stays in the lower rail). Vanes: drz 0 to 0.96 (1.1 in
  all) over frames 4-11 or 5-12. slew: 0 to 1 over frames 2-24, faster and faster, dead stop at 24. Jaws: all four
  halves shut over 22-26, speeding up, dead stop. HITS: frame 0 (crack), frame 26 (slam). Still from 26.
  No track for the barriers or the semaphore arms: the clip is not on top of `clear`, so they stand as authored (up,
  level). The code sets clear to 0 in the wreck.
- recover. Frame 0, compared number by number with the baked sum of link 120 + open 100 + safety 10 + break 60:
  largest difference 2e-16. shoe_1 [dx -0.06003, dy -0.28135, drz 0.42]; shoes 0, 2, 3, 4, 5 dx -0.3; bars
  [dy -0.08, dz 0.02, drx 0.14]; vanes drz 0.96; jaws 0 (no track). Frame 160: every track 0.
  4-16 shoe_1 is squared up, 16-20 drawn back to its stop (HIT 20). Shoes 2 and 5 release over 26-34, shoe 4 over
  38-46, shoes 0 and 3 over 50-58 (HITS at the start of each: 26, 38, 50). slew and turn: both 1 until 62, 0 at
  132. Vanes pull in to ajar over 16 frames each, vane 3 from frame 100, vane 0 from 112. Bars: stood up over
  122-131, slid home over 133-140 (HIT 140). strips: 0 until 140, 1 at 158.
  While recovering, the ring's angle is bearing x turn + a third of a turn x slew (both from this clip).

## Sounds

Mono, 44.1 kHz, Ogg Vorbis. Times were measured on the decoded files (steepest rise of the level near each hit).
"Start" is the clip frame the sound is meant to be started on.

| sound | s | att. | start | events (seconds into the file) |
|---|---|---|---|---|
| gate_power_on | 2.2 | 48 | power 0 | contactor clunk 0.02; hum rising 0.10 to 1.90 |
| gate_power_off | 2.1 | 48 | power 40, going down | hum falling 0 to 1.70; contactor drop 1.75 |
| gate_pump | 4.0 loop | 32 | | 50 Hz hum, two beats a loop, shaft flutter |
| gate_roll | 4.0 loop | 48 | | rumble; a roller tick every 0.5 s from 0.25 |
| gate_shoe | 0.9 | 48 | link 30, 68, 108 | push 0 to 0.30; clack 0.30 (frames 36, 74, 114) |
| gate_linked | 2.6 | 64 | link 120 | D2 + A2 chord, soft attack |
| gate_unlink | 0.9 | 48 | link falling through 114, 74, 36 | release clack 0.02; a short exhale |
| gate_field | 3.0 loop | 32 | | 120 Hz hum, faint crackle |
| gate_chime | 1.0 | 48 | open 0 | tones at 0.05 and 0.45 (E5, A5) |
| gate_seam | 1.4 | 64 | open 12 | breath in 0 to 0.30; tear 0.30 to 1.10 (frames 18 to 34) |
| gate_billow | 1.2 | 64 | open 34 | loudest at 0.31 (frame 40) |
| gate_drone | 6.0 loop | 40 | | airy tone, slow movement |
| gate_cross | 0.6 | 32 | | swallow 0.05 to 0.35 |
| gate_barrier | 1.3 | 32 | clear 0, either way | hydraulics 0 to 0.80; bell 0.87 (frame 17) |
| gate_zip | 1.5 | 64 | open falling through 34 | zip 0 to 0.80 (frames 34 to 18); thud 1.00 (frame 14) |
| gate_vent | 1.6 | 40 | vent 0 | hiss and flutter, full by 0.25, gone by 1.5 |
| gate_horn | 2.0 | 96 | | low tone 0.05 to 0.90, high tone 1.00 to 1.85 |
| gate_break | 3.2 | 96 | break 0 | crack 0.00; groan 0.10 to 1.20 (frames 2 to 24); slam 1.30 (frame 26) |
| gate_cool | 5.0 | 32 | | ticks 0.21 0.58 1.02 1.31 1.97 2.36 3.05 3.42 4.17 4.61; thin hiss |
| gate_reset | 8.0 | 48 | recover 0 | clack 1.00 (frame 20); releases 1.30, 1.90, 2.50 (26, 38, 50); rumble 3.10 to 6.60 (62 to 132), soft stop 6.60; bars home 7.00 (140); eight relay ticks 7.10 to 7.80 |

Measured hit times: power_on 0.020; power_off 1.750; shoe 0.300; unlink 0.020; chime 0.050 and 0.450; barrier 0.870;
zip 1.000; break 0.001 and 1.300; reset 1.000, 1.300, 1.900, 2.500, 6.600, 7.000.

Loops, measured on the decoded file played end to start: the step across the seam against the largest step anywhere
in the file was 0.0030 against 0.0075 (pump), 0.0030 against 0.0602 (roll), 0.0247 against 0.0449 (field), 0.0067
against 0.0385 (drone). Every partial makes a whole number of cycles in its loop and the noise is built in the
frequency domain to loop.

Fixed seeds: a rerun gives the same audio.

## Renders

`/tmp/rr/gate/`, Blender, `machine_blend.py --mc --res 640 --samples 12`, 640 x 480. Twelve files (fourteen frames
were rendered in all: the first two were redone on the final model).

- `gate_authored_front.png`, `gate_authored_iso.png`: authored pose from the front and from the front right.
- `gate_authored_close0.png`: right buttress: vanes shut, bar parked, pump disc, trunnion.
- `gate_authored_close1.png`: front barrier up, the semaphore post, the desk.
- `gate_open_iso.png`: power=40 link=120 open=100 clear=20, index turned 0.589 (mark under the pointer).
- `gate_open_close0.png`: the crown jaw parted, the pointer over the mark, shoes 2 and 5 on the ring.
- `gate_open_close1.png`: the sill jaw parted, the lane inlays, both barriers down in their kerbs.
- `gate_open_close2.png`: the front semaphore arm dropped.
- `gate_broken_iso.png`: power=40 link=120 open=100 safety=10 break=60, index turned 0.589 + 2.0944.
- `gate_broken_close0.png`: shoe_1 hanging.
- `gate_broken_close1.png`: the right vane bank hanging wide, the bar leaning out of its upper rail.
- `gate_armed_close0.png`: power=40 link=120 open=100 clear=20 safety=10: the bar across the vanes.

In these renders every glow tile is lit, pale blue and untinted. In game the renderer tints them and they are dark
until lit. The ground plane hides the index ring's arc under the deck, as the platform will.

What looks wrong, plainly:
1. The lock shoes are small against the ring. From across the platform a shoe's 0.3 of travel is hard to see; the
   inset is what shows.
2. The collar and the piers show the steel and plate tiles one to a block, so the tall piers read as stacked panels.
3. The jaws are small in a 7-wide opening (1.8 across when shut).
4. From the front the buttresses are 1.2 wide at the base, slab-like rather than massive.
5. The crown housing is a plain box with a strip and a plate.
6. `gate_broken_close0.png` is a poor picture of the hanging shoe: the head arm and the rib crowd it. The shoe is
   askew and off the ring in it, but it is clearer in the front view of the broken pose, which was not rendered.
7. No render shows the ring part-way through a turn. The check with the ring turned found nothing floating.

## Departures from the contract and the brief, and why

1. The index ring is a whole ring, and 38 of its boxes are under the deck (lowest y -2.10) in every pose. The brief
   said nothing below y = 0. A ring round an opening that is 7 wide at deck level must pass under the deck; the
   reference says so ("its lowest part is sunk in the plinth"). The contact check prints "underground: 0" for
   everything else and counts these separately. They are inside the platform's blocks and below them: a gate whose
   platform stands over open air would show an arc of the ring up to 1.1 below the platform's underside.
   `SUNK_ARC = False` in the model script leaves them out; the check then prints none, and a gap comes up out of
   the deck as soon as the ring turns.
2. The shoe pairs are mirror pairs, not opposite pairs: 0+3 low on each side (22.5 degrees below level), 1+4 above
   the yokes (22.5 above), 2+5 either side of the crown. The points opposite the upper four are under the deck.
3. The opening is five full rows of 7, then 5, then 3 (43 cells). "Upright for 4" does not give 43. The two chamfer
   flats are 0.04 further out than a regular octagon so the corners of the cells are clear.
4. The barriers sink onto the deck, not into it: down, a bar is a strip 0.2 high between two kerbs of the same
   height with ramps. Nothing may go below y = 0. The kerbs and ramps cross the whole 7-wide way at z 1.26 to 2.74 on
   each face.
5. There is no sill housing below the deck. The sill jaw stands on the deck (0.36 high at its tips, 1.8 across) in
   the middle of the way, on two rails. The index ring runs into the deck through four low housings beside the way.
6. The buttresses are 1.32 wide at the foot and 1.2 to 0.85 up the pier, not 2: the lock shoes need the 0.55 between
   ring and pier. The inner face is upright and the outer face battered; a head arm leans in to the ring.
7. The vane banks are in recesses, so a vane hanging wide stays inside the platform (it reaches x 7.473 in the wreck, 7.427 when venting).
8. The pump shafts run along z through the piers and show as a coupling disc on the front and back of each buttress,
   not as a shaft on the outer face. They are turned about z; "gate" carries `pump_axis: "z"`.
9. The index ring is 0.65 wide, not 1: 4.95 is the least inner radius that clears the sill, and 5.6 already overhangs
   the flats.
10. Two coil ribs, not eight; rollers show at four of the eight flats. The other flats are under the yokes, the hood
    or the deck.
11. `break` moves no barrier and no semaphore arm ("barriers up" is the authored pose, since the clip is not on top
    of `clear`), and its vane tracks start from ajar, not from `vent`.
12. shoe_1 "hangs" on its ram: it slips 0.18 back and droops 0.42 rad. It does not come off.
13. `recover` carries `turn` and `strips` as well as `slew`.
14. In `open` nothing moves in frames 0-14 and 84-100.
15. `gate_unlink` is one pair's release, to be played three times as the link runs down; `gate_roll` is the loop
    only (no separate start or brake squeal: twenty files were named).
16. The semaphore arms point away from the way, so a 5-high train clears them. sema_b and the four vane_l nodes are
    turned half round in the model so that +drz means the same on both sides.
17. Added: the `desk` node (the contract names no desk; its three cells have nothing else to show them), the extra
    keys in "gate", the sound start frames.
18. Top of the model is 11.15, not 14.

Not done: nothing was seen in game or listened to by ear. The lamp colours are the renderer's. The start-up test and
`build.py` were not run from here.
