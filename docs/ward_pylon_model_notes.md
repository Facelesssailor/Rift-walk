# Ward Pylon: model, clips and sounds (2.153, art side)

Files
- `tools/ward_pylon_model.py` writes the model (prints the contact check). `tools/clip_author.py`, section
  "2.153: the Ward Pylon", bakes the clips. Installed at `src/main/resources/assets/riftwalk/machine/ward_pylon.json`.
- `tools/synth_ward_sounds.py` writes the twelve `ward_*.ogg` files. Registered in `ModSounds.java` (`WARD_HUM` ...
  `WARD_BUZZER`) and `sounds.json`. Subtitles are in `tools/ward_lang.json` (NOT yet in `en_us.json`).
- Rebuild: `python3 tools/ward_pylon_model.py /tmp/rr/ward/ward_pylon.json; python3 tools/clip_author.py
  /tmp/rr/ward/ward_pylon.json /tmp/rr/ward/out/ward_pylon.json;` copy to the machine folder.
  `python3 tools/synth_ward_sounds.py src/main/resources/assets/riftwalk/sounds`.

## Model

552 boxes. Contact check, authored pose: floating 0, underground 0, footprint +-1.492 x +-1.492, top 6.98.
The same check on the posed models (link=0, link=100, link=100+trip=40, link=100+hold=10+burn=40, intruders=20):
floating 0, underground 0 in all of them. Bug screen check 8 passes it too.

Authored pose: arm UP in its clip, crown SEATED, both vanes along +x, prongs closed, pin withdrawn (out on the +z
side of the clip), flap shut.

Heights: foot 0 to 1.0 (skirt, body, shoulder; four buttresses on the diagonals); lower shaft 1.0 to 2.2; shed stack
2.2 to 4.9 (four sheds, pitch 0.675: 0.255 of bare core with the band, then the shed; radius 1.125 down to 0.95,
16 sides); fixed seat ring 4.9 to 5.0 (carries the clip); lower collar 5.0 to 5.35; upper collar 5.4 to 5.75; neck
5.75 to 6.6 with a spigot to 6.82 (hidden in the lamp stub when seated; the crown stays on it when raised); crown
ring 5.8 to 6.4 seated, dome to 6.6, lamp stub and cap to 6.98.

"ward" numbers in the JSON:

| key | value |
|---|---|
| crown_y | 6.1 |
| lamp_y | 6.89 |
| collar_lo_y | 5.175 |
| collar_hi_y | 5.575 |
| horn_r | 1.3146 |
| arm_hinge | [-1.3, 2.25, 0.0] |
| sheds | [2.33, 3.005, 3.68, 4.355] |
| top | 6.98 |

Extras, not asked for: rise 0.75; grades [5.885, 6.035, 6.185, 6.335, 6.485]; arm_len 2.41; hang 2.56563 (rad);
clip [-1.3, 4.67, 0.0]; flap_hinge [1.05, 2.0, 0.0]; crown_r 1.125; shed_r [1.125, 1.065, 1.005, 0.95].
Top level: glow_from 10; core [0, 3.55, 0]; lens [0, 6.89, 0]; ring 1.125; tips [[1.3146, 5.175, 0], [1.3146, 5.575, 0]].

Nodes (all are children of `frame` unless a parent is given; pos is in the parent's space):

| node | pos | what |
|---|---|---|
| frame | 0, 0, 0 | everything fixed (353 boxes) |
| footstrip | 0, 0, 0 | 4 GLOW strips on the four cardinal flats of the foot, y 0.33 |
| coreglow | 0, 0, 0 | 4 thin GLOW bands round the core, one at the bottom of each gap (y 2.22, 2.90, 3.57, 4.25) |
| band_0..3 | 0, 0, 0 | glow band on the core under each shed's lip, middles at `sheds`. 0..2 GLOW, 3 AMBER |
| collar_lo | 0, 5.175, 0 | lower collar and vane along +x |
| collar_hi | 0, 5.575, 0 | upper collar and vane along +x |
| horn_lo_a / horn_hi_a | 1.04, 0, 0.075 (in its collar) | +z prong, pos at its root |
| horn_lo_b / horn_hi_b | 1.04, 0, -0.075 (in its collar) | -z prong, pos at its root |
| grade_0..4 | 0, 0, 0 | GLOW rings on the neck, middles at `grades`; a fixed gold ring sits under each |
| crown | 0, 6.1, 0 | ring, dome, lamp stub |
| beaconamber | 0, 0, 0 (in crown) | AMBER band on the stub, y 6.66 to 6.73 seated (lowest) |
| beaconred | 0, 0, 0 (in crown) | GLOW_RED band, y 6.75 to 6.82 |
| beacon | 0, 0, 0 (in crown) | GLOW_WHITE band, y 6.84 to 6.94 (top) |
| arm | -1.3, 2.25, 0 | link arm, pos at its hinge; +drz swings it outward and down |
| pin | -1.42, 4.6, 0 | locking pin, lying along z; slides -z across the clip |
| holdlamp | 0, 0, 0 | two GLOW_RED strips on the +z and -z sides of the clip bracket |
| flap | 1.05, 2.0, 0 | relief flap, pos at its top hinge; +drz opens it outward |

Glow nodes hold glow-tile boxes only (the model script checks this). Lamps are bands on the stub, not balls.
The crown uncovers the grading rings at rises of about 0.11, 0.26, 0.41, 0.56, 0.71.

## Clips

| clip | frames | drive | tracks | curves |
|---|---|---|---|---|
| link | 101 | link (progress) | arm, crown | line |
| trip | 41 | time | arm, crown, collar_lo, collar_hi | whip |
| intruders | 21 | intruders (progress) | horn_lo_a, horn_lo_b, horn_hi_a, horn_hi_b | none |
| hold | 11 | hold (progress) | pin | lamp (extra) |
| shudder | 21 | time loop | crown | none |
| burn | 41 | time | flap, arm, crown, pin, collar_lo, collar_hi | streak |

- link. Frame 0: arm drz 2.56563 (147 degrees: hanging 33 degrees out from straight down, its tip 0.19 above the
  ground), crown dy 0. 0 to 23 the arm swings up and slows just short of the clip; 23 to 30 it is pressed home (no
  rebound, it cannot pass the clip). 30 to 63 the crown rises to 0.785, back to 0.75 by 70. 70 to 100 nothing moves.
  line: 0 until 70, straight to 1 at 100.
- trip (on top of link=100). Crown dy to -0.75 by frame 4, a 0.03 jolt, still from 8. Arm falls to 2.56563 at frame
  8 (the clack), rebounds 0.34 rad (back at 16) and 0.1 rad (back at 22). collar_lo dry to +0.5 (swings to 0.56 at
  20, settles by 38); collar_hi dry to -0.5 (starts at 5, settles at 40). whip: 1 to 0, straight, over frames 0 to 16.
  Last frame: arm drz 2.56563, crown dy -0.75, so link=100 + trip=40 equals link=0 for arm and crown exactly.
- intruders. Each prong swings 15 degrees (dry -0.2618 for _a, +0.2618 for _b); lower horn over frames 0 to 16,
  upper 4 to 20.
- hold. pin dz 0 to -0.46.  lamp: 0 until 7, 1 at 10.
- shudder. crown dx and dz, sums of whole cycles (2 and 5, 3 and 4 a loop), largest offset 0.033; frame 20 = frame 0.
- burn (on top of link=100 and hold=10). 0 to 4: flap drz to 1.3, arm to 2.676 (0.11 past its stop), crown dy to
  -0.75 (seats at 4, 0.04 jolt, still from 8). The arm rebounds and is at 2.56563 from 19. The flap bounces and stays
  at 0.55 rad from 30. The pin is knocked out at 1, falls 2.185 and lies across the two ears of the hinge bracket
  from 17. collar_lo dry 0.86 with drz -0.07; collar_hi dry -0.38 with drz +0.05. streak: 0, 1 at frame 2, 0 by 14.
  Last frame is the wreck.

## Sounds

All mono 44.1 kHz. Event times inside each file:

| sound | s | att. | events |
|---|---|---|---|
| ward_hum | 4.0 loop | 48 | 100 Hz hum, two faint beats a loop, a little corona hiss; whole cycles, no seam |
| ward_wake | 1.2 | 48 | one low horn note (D3), 0.16 s attack |
| ward_link | 2.5 | 48 | clack 0.10; servo 0.25 to 1.05; glassy note rising 0.95 to 2.20; tink 2.20 |
| ward_ready | 1.6 | 64 | sweep 0 to 0.7; chime notes 0.75 and 1.05 |
| ward_layer | 1.5 | 48 | one 220 Hz tone, in over 0.5 s, settles, out over the last 0.35 s |
| ward_warn | 3.0 | 96 | horn blasts at 0.05, 1.00, 1.95 (311, 370, 440 Hz) |
| ward_hit | 0.8 | 64 | thump 0.01; wiry ring from 0.02 |
| ward_arc | 0.6 | 48 | zip rising 0 to 0.50; snap 0.50 |
| ward_trip | 1.3 | 64 | small tick 0.02; whine falling 0 to 0.6; HARD CLACK 0.40 (trip frame 8); whip-snap 0.80 (frame 16) |
| ward_unlink | 2.5 | 48 | glassy note falling 0 to 1.2; servo 1.0 to 2.0; soft clack 2.30 |
| ward_burn | 2.0 | 96 | crack 0; hollow pop 0.10; clang 0.20 (burn frame 4), rings out |
| ward_buzzer | 1.0 | 48 | one low buzz, 0.02 to 0.85 |

Fixed seeds. A rerun gives the same audio; the files differ only in the Ogg stream's serial number.

## Renders

`/tmp/rr/ward/`, Blender (`machine_blend.py --mc --res 640 --samples 12`), 640 x 480:
- `ward_authored.png`, `ward_authored_back.png` : authored pose, from +z/+x and from -z/-x
- `ward_link0.png` : link=0 (arm hanging, crown seated)
- `ward_link100.png` : link=100 (arm in the clip, crown raised, the five rings showing)
- `ward_link100_trip40.png` : link=100 + trip=40
- `ward_link100_burn40.png` : link=100 + hold=10 + burn=40
- `ward_burn40_flap.png` : the same pose, close on the open flap
- `ward_intruders20_horns.png` : link=100 + intruders=20, close on the two horns from above
- `ward_hold10_clip.png` : hold=10, close on the clip with the pin across and the lamp
- `sheet_a.png`, `sheet_b.png` : the above pasted together
Twelve Blender renders were run in all (three trial ones were deleted). The foot is cut off at the bottom of some
of the full views. In these renders every glow tile is lit at once; in game the renderer decides.

## What does not match the brief, and why

1. Arm hinge is at y 2.25, not about 1.5. It is on a bracket bolted to the shaft's -x face (plate from 1.5 to 2.2,
   ears to 2.38). An arm from 1.5 to a clip under the lower collar would be 3.4 long and could not hang 30 degrees
   out without going 1.4 below the ground; hinge height h and clip height c need c < 2.15 h. The arm is 2.41 long
   (the reference says about 2).
2. Hang angle is 33 degrees from straight down, not 30, to leave room for burn's throw past the stop.
3. The hanging arm reaches x = -2.67, which is 1.17 outside the 3 x 3 (link=0, tripped, wreck). With the arm up
   everything is inside. During a trip the falling arm sweeps out to x = -3.7 for a few frames. The flap reaches
   x = 1.79 for frames 1 to 5 of burn and rests at 1.49.
4. Lower shaft is 1.0 to 2.2 and the stack 2.2 to 4.9 (reference: 1 to 2 and 2 to 5), to make room for the hinge
   and for a fixed seat ring under the lower collar.
5. Horn prongs: each swings 15 degrees, so they end 30 degrees apart. Read literally the brief asks for 15 apart;
   7.5 each moves a tip 0.04 and cannot be seen. Change `WARD_PRONG` in clip_author.py to halve it.
6. burn assumes hold=10 as well as link=100 (the failure only happens with HOLD thrown). Its pin track starts from
   the pin across the clip. Without hold the pin ends 0.46 further along +z, resting on one ear.
7. ward_trip order is tick, whine, clack at 0.40 s, snap at 0.80 s (the brief lists the clack first). The clack is
   on the frame the arm reaches its stop; the snap is where 'whip' reaches 0. Play it at trip frame 0.
8. Sheds use the dark plate tile (2) with a gold line on each drip edge, not the slate tile (21): that tile's gold
   frame draws a star of lines on the shed tops, which were to stay plain. The crown uses the same plate tile.
9. holdlamp is two strips on the sides of the clip bracket: seen from +z and -z and at an angle, not from straight
   -x (nothing fixed can stand in the height the vanes sweep, and the bracket's end is at the edge of the 3 x 3).
10. Extras that were not asked for: the 'lamp' curve in hold; the extra keys in "ward"; a fixed gold ring under each
    glow grading ring.
11. The glow tiles are the atlas's pale blue-white (10), white (11), amber (12), red (14). The ward's own light
    colour is still the owner's to decide.

Not done: subtitles are not in `en_us.json` (told not to edit it); the bug screen reports the twelve as missing until
`tools/ward_lang.json` is merged. Nothing was listened to by ear; levels and event times were measured.
