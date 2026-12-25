# How Rift Walk is tested, and the rules for it

Read this at the start of every working session, before building anything. It exists because of the 0.3.7.14 beta:
three bugs reached players that the checks had passed (CurseForge issues 2, 3 and 4, 19 December 2026).

## What went wrong

1. The Rift Generator could not open a rift, and the Lance could not fire. The new body blocks (0.3.7.9) stood in
   the air the Generator checks at its rift point. The checks proved the body blocks stood; nothing asked the
   Generator to do its job afterwards.
2. The Chrono Loom's console and mast had the wrong shapes. The Loom's desk was left out of the body data because it
   can stand on any side, and no check compared a desk's shape with what is drawn.
3. Opening a machine's entry in the guide book crashed the game (also in 0.3.7.4). No check opened the book.

The pattern: the checks tested that a change did what it was meant to. They did not test that everything else still
worked after it.

## Rules

1. **A machine must do its job after every change to it.** For each machine the test run ends with the machine's
   main function, start to finish, with its body standing: Generator opens a rift, Lance fires, Spire opens, gate
   links and passes a walker and a train, Loom engages, Courier sends, Destabilizer holds a field, ward goes live.
   Where the whole run-up is too long for a test, ask the machine's own pre-flight checks directly
   (`/riftwalk body way <pos>`), and add a pre-flight check to that command whenever a machine gains one.
2. **A new block, shape or tag is a change to every piece of code that reads the world.** Before building, list every
   `isAir`, `canBeReplaced`, collision, raycast, heightmap and "something is in the way" check in the source and say
   for each whether the new thing changes its answer. Use a second reviewer that has not seen the change for this
   (a separate agent); it finds what the author's own reading misses.
3. **Every bug a player reports becomes a check first.** Reproduce it (in the test run, or offline from the model
   data), see the check fail, then fix it, then see it pass. A fix with no failing check before it is a guess, and
   the changelog and the reply to the player say so.
4. **Say what was not tested.** Every build note lists what only a game client can show (drawing, screens, the
   guide book, Ponder, clicking, walking). The owner tries those before a file goes on CurseForge. A beta is not
   uploaded on server checks alone.
5. **Client code is written to fail safe.** A renderer never assumes its block entity is in a world, formed, or the
   one standing at its position (`InWorld.is`). An exception part way through a drawing must not be possible from
   missing world data.
6. **A full run before any file leaves.** Section runs (`RW_ONLY`) are for working. The jar that is installed for
   the owner to upload has had the whole run, on that exact jar, plus `bug_screen.py`.
7. **Reload.** A change that adds blocks to the world is checked after the server is stopped and started again with
   those blocks already there.

## The owner's client pass (before each upload)

Ten minutes, in a test world with one of each machine:
- open the guide book and turn every page; open each machine's Ponder scene
- walk round, into and up each machine: stairs, ladders, doors, decks
- click every desk, lever, panel and screen
- run each machine to its main effect once (rift open, gate open, Loom engaged, Courier sent, Lance fired, ward live)
- break one machine and build it again

## The client lab (since 20 December 2026)

A real Minecraft client runs here on a virtual screen (Xvfb, software OpenGL), joined to the test server. It is slow
(a few frames a second) but it draws everything, and screenshots of it can be looked at.

- `tools/clientlab/smoke.sh <jar>`: starts server and client, opens every entry and page of the guide book and
  every Ponder scene, checks the client is still alive, and leaves `smoke_book.png` and `smoke_ponder.png`.
  LOOK at both sheets. Run it before any build leaves.
- `lab.sh up <jar>` / `client` / `c <server command>` / `shot <name>` / `down`; `x.py key|click|move|hold|btn` sends
  keys and the mouse; `ponder.sh <hotbar slot> <name> <seconds...>`. `start.sh <jar>` does up + three machines + client.
- It holds `test.lock`: never while a test run is going. `Server()` in the test run kills every launcher, the client
  included.
- Set-up, if the machine is new: `/home/claude/client` (Mojang's client and assets, NeoForge installed into it with
  `--installClient`, `mkcmd.py` writes the launch command). Escape closes Ponder AND the inventory. A pointer move
  needs a second small move to register.
- First finds: the guide book crash was reproduced in two minutes and was not what had been guessed; seven Ponder
  scenes ran off the screen.

## Known gaps

- The client lab does not yet walk the machines, click their desks or run them; the owner's client pass still covers that.

- The test run does not restart the server (rule 7 is not automated yet).
- The Generator's full run-up to an open rift is in the test run since 0.3.7.19.

## Page screenshots (20 December 2026)

`tools/clientlab/make_shots.py` writes a copy of the test run with camera stops in it: the test run brings each
machine to its working state by its own steps, and at each stop a spectator client (1600 x 900, `run_client_hd.sh`,
display :78, HUD off) is put at four corners by day and by night and a still is taken. About 100 minutes.
Framing: at a 50 degree field of view, stand about 0.55 of the subject's size out on each axis. Not reached yet:
a Generator with a rift open, a Spire with its tear, the inside of a control room.

## Page screenshots, second pass (20 December 2026, after the owner's notes)

`tools/clientlab/showcase.py <jar> [gen spire gates ward loom]`: a natural world (seed 8423159), each machine alone on
a levelled site 600 blocks from the next (Generator and Destabilizer together), run to its working state with
`/riftwalk link <pos> <input> <value>` (0.3.7.18), shot from four corners at 11500, 12450 and 13600. 2560 x 1440,
scaled to 1920 x 1080 for the page. Owner's rules for the set: one machine a picture (the Generator and Destabilizer
are a pair), machines working, sunset or better light, nothing plain. A gate seals itself after a few minutes: shoot
it first. A site cut into a hill shows a raw cliff: pick the corners that face away from it.

## Added 21 Dec (0.3.7.19)

- `tools/clientlab/pages.sh <jar>` photographs every guide book page whole (bk0.png ...) and the Loom Ponder's last
  captions (lm.png). Look at them: text off the bottom of a page and "Format error" captions only show there.
- `bug_screen.py` check 10: no lone % in a lang string (the game shows the whole line as "Format error").
- The client lab's player must be in creative and must not be clicked while no screen is open: a stray click digs
  straight down through the flat world.

- `tools/restart_test.py` (21 Dec): the server-restart check. Run it with `/home/claude/logs/runrs.sh` on the jar that
  is leaving. It does not yet include the Rift Gate, the ward or the control room.

- Client lab camera work is done in spectator mode (`gamemode spectator Tester`): a creative player teleported into the
  air falls to the ground before the still is taken. `tools/clientlab/b1.sh` and `b2.sh` are the check-list batches for
  the Destabilizer and Generator, and for the Spire and Rift Gates: each still is logged with the server's state.
