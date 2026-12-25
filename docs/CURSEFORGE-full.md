**Summary (paste into the one-line "Summary" field):**
Two Ender spells for Iron's Spells that rift you anywhere, plus a set of big rift machines: gates for players and Create trains, a sky-tearing spire, a time loom, a parcel launcher, a ward and a control room to run them all.

---

# Rift Walk - Iron's Spells Addon

An addon for [Iron's Spells 'n Spellbooks](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks) about long-distance travel. Cast a spell, type in where you want to go, and a rift opens in front of you, lifts you off your feet, pulls you in and drops you out at your destination, even in another dimension you've visited. For bigger jobs there's a whole set of machines: a generator that holds a rift open and the field destabilizer it needs, a fire-control lance, a tower that tears the sky itself open, a loom that slows or stops time, a parcel launcher, a ward, and gates for players and Create trains, all run from their own consoles or from a control room.

## Rift Walk

Rare, Ender school, levels 1 to 5.

Casting it opens a small window for your destination: X, Y and Z (~ works for relative), and the dimension. It shows the distance, the spell's reach and the extra mana before you commit. Confirm, and a crack splits the air ahead of you and tears wide into starry void, with lightning crawling off its edges and a beam shooting into the sky. You float up, the rift drags you in and snaps shut, and a second later an exit rift throws you out at the other end with a sonic boom that knocks nearby mobs back.

| Level | Range | Mana |
|---|---|---|
| 1 | 2,000 blocks | 60 |
| 3 | 6,000 blocks | 80 |
| 5 | 10,000 blocks | 100 |

Range grows with Ender spell power. Cooldown 45 seconds.

## Grand Rift

Legendary, Ender school, levels 1 to 3.

The slow, loud version. You channel it while streams of light gather overhead, glyphs spiral in, a ring of blue fire spreads across the ground and a heartbeat quickens. Then a gold rift about 13 blocks tall tears open with a dragon's roar, ringed with light and floating shards. The ground breaks up under you as a beam lifts you in. Nearby tamed pets that aren't sitting come too and float down beside you. At the far end you're thrown out and come down like a meteor, with debris, shockwaves and falling embers for a few seconds after.

| Level | Range | Mana |
|---|---|---|
| 1 | 10,000 blocks | 150 |
| 2 | 15,000 blocks | 175 |
| 3 | 20,000 blocks | 200 |

Cooldown 2 minutes.

## Dimensions, mana and safety

Both spells reach any dimension you've visited, modded ones included (in an existing world, the vanilla Nether and End advancements count). Coordinates scale like nether portals. Each trip costs an extra 15 mana per 1,000 blocks, plus 150 to change dimension, and a cross-dimension rift turns red and gold. The window shows the exact cost; back out and you get your mana and cooldown back. In the Nether it looks for space under the bedrock roof.

Nothing breaks blocks, shockwaves only push, and you take no fall damage from a trip. Rifts only open where there's room and a clear path, you can't end up inside a block, and an underground destination moves you up to the nearest open space. Everything is checked on the server (range, mana, world border, visited dimensions), and logging out, dying or being teleported mid-trip cancels cleanly.

## Parties and claims

With a claims mod you can rift into unclaimed land, your own claims, your party's, or an allied party's, but nobody else's, even if they've trusted you. Rift shockwaves and pulls won't move anything in a claim you couldn't rift into. Operators can rift anywhere (configurable). Your party, allies and their pets are never knocked about by your rifts, and party members crouching near you when Grand Rift pulls you in come along. Crouching is how they say yes.

## The Rift Generator

A gate that holds a big two-way rift open for as long as you like. Lay a 9 by 13 floor of Rift Frames, put the Rift Projector in the middle facing the way the rift should open, and leave room above and a lane out the front. The machine builds the rest itself: Resonance Coils, an upper deck with a capacitor bank, a glass plasma chamber in a run of magnets and spinning collars, and a finned emitter that fires a level beam down a gangway into the heart of the rift.

Pick a destination in its screen (an arrow on the energy bar shows what it will cost), then flip up the safety cover on the console and press the red button. About ten seconds later, after the surge has run down the magnets and the emitter has fired, walk down the gangway into the rift. Coming back, you land on the gangway.

The control station on the lower floor is part of the machine: the Rift Console, a four-page Status Display, a Field Gauge (comparators read it), the Rift Breaker that cuts it off, a Landing Scanner that surveys where you'll come out (safe, lava, water, long fall, void, moved out of rock), an Emergency Stop on the upper deck that shuts it down and locks it out for 60 seconds, and the Rift Lance.

**Power.** Forge Energy into the Projector or a Rift Power Port in the floor; Arcane Essence, Ender Pearls, Eyes of Ender, Echo Shards or Nether Stars in its fuel slot (hoppers work through Power Ports); or, with Create, a Rift Kinetic Port that turns rotation into FE. It draws power to run (96 FE/t, plus 12 to hold a rift). Redstone and Dashpanels can open and close it, and a Rift Signal Port puts out its state as a redstone level (0 idle, 3 closing, 5 charging, 10 firing, 12 open, 15 overloading).

**Going wrong.** It is rated for 500,000 blocks and can't reach past 1,000,000; in between it costs more and the open rift overloads. Every start-up also has a 5% chance of a cascading failure a minute in, where only the breaker stops it. Leave either for a minute and it blows: it hurts everything nearby, loses its power, and the upper deck can come down in pieces onto the floor below. It lies in ruins for a minute, then hauls itself back together; nothing needs replacing. Run out of power with a rift open and you get ten seconds to fix it, after which the rift either collapses or bursts into a rift error, a huge tear nothing can close, which hurts what comes near and seals itself after an hour. None of it breaks blocks, and you see all of it on the machine, never in chat.

## Light and effects

When the big machines fire, the light is the brightest thing in the scene. Each beam is a thin white-hot core inside a wide, soft glow. Rings of different kinds hang in the air along it: clean thin arcs, broken rings of sparkle, heavy serrated bands and crowns of spikes. Crackle runs along the beam, light streaks race past, glitter drifts through the glow, a star sparkles where the beam starts and a burst of long sharp rays marks where it lands.

The Rift Lance draws a circle of Norse runes across its beam as it charges. Whatever it kills, it punches a hole straight through and the body comes apart outward from the wound, glowing as it goes. The Spire's pillar fires straight up like a Lance shot into the sky, and a few of its rings stay lit for as long as the sky is held open; the Projector keeps the rings that frame its doorway, and the Destabilizer, being unstable, keeps none. The Projector and the Destabilizer each do the same in their own colours. Close by, the screen floods with the beam's light while the sky dims, and the camera kicks when the Lance strikes.

The air ripples with heat beside a beam while it burns.

A few settings in the effects section control this side of things: screenLight for the light wash, heatShimmer for the ripple beside beams, screenShake to soften or stop the camera kick, impactFrames, off by default, which adds two black-and-white comic-style frames as a Lance strike lands, and oneSidedRifts, also off by default, which keeps player-opened rifts at the angle they were opened at instead of turning to face you.

## The Rift Destabilizer

The generator needs reality worn thin first. Build a 5 by 5 floor of Rift Frames within 48 blocks of it, put the Rift Destabilizer in the middle, and it assembles itself: a deck with capacitor tanks, a coil column, and a great octagonal hoop holding a gimbal with a cracked block of the world inside. Feed it FE (it holds 400k and burns 60 a tick) and throw the breaker on its post.

A beam climbs out of its core, and the barrier pours down from the top like liquid light over a dome 45 blocks across. Inside, the world isn't right: it bends light, so everything seen through the skin twists, small tears open and close, dropped items hang at knee height, creatures slip sideways, gravity lets go every minute or so, sounds come through the skin muffled, rain runs off the dome, compasses spin, and from inside the sky is a violet night. Walking through the skin holds you back for a moment and leaves a ripple. All of it is harmless and can be turned off.

A destabilizer only covers its own side's generator. Two rival ones within 64 blocks interfere: an arc jumps between them, neither reaches full strength, and after ten seconds the one with less power implodes and is knocked out for a minute. Its beam burns like the Spire's, on a smaller scale. The emergency stop on its other post drops the bubble at once and locks it out for 30 seconds. Don't want one at all? Turn off needsDestabilizer.

## The Rift Lance

The generator's fire-control panel, built into its control station. Pick any online player and press Seek: each sweep narrows the search (256 m, 64 m, 16 m, lock), and the Creatures tab can lock onto a mob in one sweep. Turn the key, lift the guard and press fire. The projector powers up in red while a crack runs open at its rift point, a second crack splits open near the target a few seconds early so they can see it coming, and then a red-white lance pours through. Whatever it hits dies, totems and all, and it burns through blocks except blast-proof ones like obsidian, so an obsidian room is real cover. Nothing breaks.

A shot costs 250k FE with a 15-second recharge. Fire without a lock and it picks a random target, never you. It strikes on unclaimed land, your claims and your party's, never another team's claims, and party members are fair game. Pets, bosses, players with PvP off, anyone more than 20 blocks underground and anything inside a ward with RIFTS on are safe. When idle, the scope is a radar of everything within 48 blocks.

If the target is standing under a sky rift a Rift Spire is holding open, the second crack opens in the sky right above them instead, and the lance comes straight down out of the rift. That needs a clear drop to them; otherwise it opens beside them as usual. Turn off orbitalStrikes to keep every shot at ground level.

## The Rift Spire

The tallest machine in the mod, close to eighty blocks, and it tears the sky open.

**Building it.** Lay a 13 x 13 layer of Rift Frames, with at least one Power Port or Kinetic Port, and set the Rift Spire on the middle one. It assembles itself in front of you: a deck 17 blocks across with five capacitor banks, a plinth with fans, four lattice pylons with masts, a column nearly sixty blocks tall with three catwalks and caged ladders, and an armoured emitter head with an iris that opens into a crown as the emitter rises through it. Under the plinth a sliding door opens onto an operating room with a console, three monitors, the main breaker and, behind a door in the back wall, the override lever. Out front a railed apron leads to the control desk (lever, emergency stop, info button) and a status board. Right-click any part to open its screen; the checklist there tells you what's still missing.

**Running it.** Feed it FE or Create rotation until it's full (4 million FE by default), set a destination (a dimension and X/Z, a saved one, or a linked Rift Generator's), and throw the lever, press Tear the sky, or give it a redstone signal. A Rift Generator within 160 blocks links to it with a heavy cable, and the Spire powers it while the sky is open. The start-up takes about fifty seconds. The column's glow bands climb like a meter, banks vent steam, a steady train of blue rings runs up each pylon, and the masts throw lightning into the head the whole time it runs: corona and streamers at the tips, faint branched leaders, then white-hot strikes that flicker and fade with a crack and sparks. When the beam fires, all four masts strike at once with a peal of thunder, the sky cracks in a web of light, and the tear opens.

**The tear.** A long, narrow slit over seven hundred blocks long, hanging a hundred to a hundred and sixty blocks up, tapering to points. A second, smaller one opens over your destination. It's one-sided (nothing to see from above), visible and audible across the whole dimension, and the clouds part under it. Anything that flies or falls into one tear comes out of the other, keeping its speed. The Spire keeps its chunks loaded while it runs, so both tears stay up wherever you go.

**The lift.** While the sky is open, a ring of light on a pad off the top catwalk floats you up a column of blue rings into the tear. Sneak to sink.

**The far side.** You drop out a dozen blocks under the far tear on Slow Falling. To get home, bring a **Rift Anchor** (ender pearl, two amethyst shards, a Rift Frame, a lodestone): set it down under the far tear and it lifts you back up through. Place one first and aim within 64 blocks of it, and the far tear opens right over it.

**The sky and the ground.** Near it, day turns to violet dusk with stars at noon; at night the sky, clouds and fog glow violet, with aurora curtains and a halo round the tear. A storm turns round it, stars spiral in, and cracks spread the longer it stays open. Under it, the world changes too, and nothing breaks:

- Gravity is light: you fall slower and jump higher, and dropped items and experience float.
- A wind blows in toward the line under it. It tears leaves off the trees and grass off the ground and carries them in with smoke, dust and every other particle, including leaves from mods like Falling Leaves. It nudges mobs and items but never players.
- Animals stare up and bolt, endermen gather under it, villagers hurry indoors.
- Violet dust rises off the ground. In rain the drops fall upward, snow drifts up, and the storm round the tear flickers.
- Rift Crystals grow on the ground and glow. Mine them for Rift Shards (two make three Arcane Essence). They crack apart after it closes.
- Now and then something comes through: endermites, or a cache falling out of the sky with shards and sometimes ender pearls, chorus fruit, amethyst, arcane essence or a rare echo shard.

**Throttle.** Steady, Hot (twice the power, a bigger tear, two and a half times the strain) or Overdrive (three and a half times the power, wider still, six times the strain).

**Overload.** Once the store is full, power that doesn't fit strains it. Power you're still feeding in strains it hardest, so cut the input once it's open; drawing power off through the Power Ports or a linked generator eases it. With nothing feeding or drawing, it lasts about twelve minutes; with power still pouring in, about two. The console, screen and status board show the strain. At 100% it overloads for a minute in three stages: alarms and red rings down the column, then the head glows orange and coils burst, then it goes critical, with the beam kinking, shock rings, molten drops, the ground shaking and a heartbeat at the end. The controls lock. Get into the operating room and pull the override lever, or the sky cracks: the tear rips shut, a shockwave throws everything back (breaking nothing), and the Spire burns out for two minutes. Strain only builds while someone is within 160 blocks, so once everyone has gone through, the tears stay open as long as it runs.

**The beam burns.** Get near it and you feel the heat, with a crackle and now and then a lick of fire. Inside it, it burns through armour and kills in about a second, and whatever dies there is unmade: it flares white and comes apart into ash and embers that the beam carries up. What it carried still drops, and loose items are pushed out, never burnt. The lift keeps well clear of it, creative players are safe, and it can be switched off (`beamDamage`, `beamUnmaking`).

**Breaker.** Throw it down and nothing goes in or out: a running Spire seals and everything on it goes dark.

## The Chrono Loom

A standing time field. Lay a 13 by 13 floor of Rift Frames with a Power Port or Kinetic Port in it and set the Chrono Loom in the middle: it builds itself up to 29 blocks tall, columns, heavy rings and a domed crown round an open core cage.

Seat a Temporal Core in it, spin it up, weave the field and engage. The MODE selector picks stop, slow or race, and RANGE sets the field anywhere from 32 to 256 blocks across, drawing more power the larger it is. Inside a stopped field, mobs, dropped items, arrows and crops hold still where they are; furnaces, redstone and Create keep running. Players freeze too, unless they're on the allow list in the Loom's screen. The sky overhead stops when time stops and wheels when it races, and if you die inside the field, time rewinds you.

The core wears down as it runs and strain builds while the field holds, so the Loom has to rest afterwards. It eases off on its own unless you turn the safety off. Then it can fail: everything it held lurches forward at double speed, arrows included, and a small time bubble tears loose for a while.

## The Courier Bay

A launch tube that sends parcels through a Rift Spire's tear. Lay a 7 by 7 floor of Rift Frames, put the Courier Bay in the middle, and a tube 14 blocks tall stands up over it.

Put up to nine stacks in its outbox and work down the desk: POWER, pick a destination bay, LOAD, CHARGE, ARM, SEND. The canister slides into the breech, the collars charge one by one, the petals open and it fires up into an open Spire tear in the same dimension, then comes down the far bay's tube. With CATCH on, a bay takes in arrivals by itself. AUTO runs the whole sequence for you, and Create funnels, chutes and hoppers can feed the outbox and empty the inbox.

It runs off its own store (a million FE, 50,000 a shot). Nothing goes wrong unless you throw the guarded OVERRIDE: then a shot into a strained or closing tear misfires, scatters the parcel and wrecks the tube until it's reset.

## The Ward

A ring of pylons that keeps rift effects out of an area. Place three to sixteen Ward Pylons round the area, no more than 64 blocks apart, and a Ward Console within 128 blocks of them. MAINS wakes the pylons one after another; LINK joins them into a ring, strung crown to crown with lines of light, and a wall of light rises straight up from the lines, 160 blocks above the pylons, fading toward its open top. The ward guards everything inside the ring from 8 blocks below the lowest pylon to the top of the wall.

Four layers can be switched on separately: RIFTS stops rift generators from setting a rift down inside and turns the Rift Lance away from anything inside (the Lance puts no load on the ward), TIME keeps Loom fields and core bubbles off anyone inside, FIELDS keeps out a Destabilizer's field, and INTRUDERS keeps hostile mobs out. Whatever the ward keeps out loads the nearest pylons. One at full load trips and comes back by itself after a while; trip it too often and it locks out until you reset it. Hold it up past its limit with the guarded HOLD and a pylon burns out and throws its load onto its neighbours.

## The Rift Gate

A gate you can walk, ride or run a train through. Lay a 15 by 7 floor of Rift Frames with the Rift Gate block in the middle of it; the gate stands up over it, 14 blocks tall, with its control desk on the front corner.

Power it, pick a destination gate, LINK, bring the FIELD up to the mark and OPEN. The far gate can be any distance away, in any dimension. Players, mobs, items, arrows, minecarts and boats cross with their speed kept, and you go in one gate's front (the console side) and come out of the other's front, facing away from it. Strain builds while it's open: the gate vents, eases off and seals itself before anything breaks, unless you take the safety off.

**Trains.** With Create, lay track square into the opening's bottom row and turn on TRACK at both linked gates. The line is joined straight through, across dimensions or, inside one dimension, through a lane in a hidden rift corridor. Trains wait at a gate that isn't open, and with AUTO the gate opens for them by itself. LANE drops you into the corridor so you can walk to a train that's stuck in there, or, on a gate with no train line, into a short walkway between the two gates. A rift in the walkway's side wall takes you into either gate's train lanes.

**Names and routing.** Rename a gate with a name tag. Each pair of gates gets its own lane in the corridor and keeps it. With AUTO on, a gate reads the Create schedules of trains on its line: if a train's next stop is a station its track can't reach, the gate links to the gate nearest that station, opens for the train, and lets go again once it's through. A train still inside the corridor keeps both gates open.

**The Supersized Rift Gate.** A 27 by 13 platform and a 13 by 13 opening, built heavier, slower and louder, with its own model and sounds. It pairs with other supersized gates and with small ones.

## Control rooms

Place a Control Room Core and it builds a control room round itself, facing the way you look (in creative, the Builder Stick's Control room mode does the same): a designed building of its own blocks. You come in through a vestibule onto a supervisor's platform with the Control Room Core, and rows of stations step down towards the overview wall, one big live screen with a tile and a card for every station: its machine's name, status and alarms. There's a station for every kind of machine, consoles already in place, and each links wirelessly to a machine of its kind anywhere in the dimension, even one far from the room. On the platform, a master key hands every machine to the room (REMOTE) or back to its own console (LOCAL), and a STATIONS console picks a station, cycles it to the next machine of its kind, or unlinks it behind a guard. A machine's own console always wins over the room's copy. An emergency panel by the pit stops every linked machine at once, once its key is turned and its guard lifted. When any machine has an alarm, the ceiling lights turn red and the beacons in the overview wall's corners light up; sneak-use the core to silence every horn. Camera screens line the side wall and a shift board stands by the platform. A tuned Rift Shard on the core links a machine from another dimension, and extra machines get stations of their own as the room grows: wider first, then a new row in front, a step lower. The room only builds into air, plants and natural ground, and tells you if something is in the way. After updating the mod, `/riftwalk room update` brings an existing room up to the newest design and keeps its links and anything you've placed inside, and `/riftwalk room relink` makes its stations look for their machines right away. The Spire's breaker console in the room has an overload reset: lift the guard, switch ARM on, then press RESET.

You can also run a single machine from a Rift Relay. Tune a Rift Shard to a machine, then bind a Rift Relay with it: the relay carries all of that machine's channels from any distance or dimension and keeps its chunk loaded. Use the same shard on a console beside the relay and it becomes a copy of one of that machine's consoles, or a status screen with its state, strain and power. Sneak-use to step back through the designs. A Display Link on a relay can show one machine's status, or a network board listing every machine you've linked.

## Consoles

Each machine stands its own control consoles a block off the floor, facing the machine, already wired to it. With Create Controlling they're its Control Consoles. Without it, Rift Walk's own Rift Control Desk takes their place with the same controls in a right-click panel.

The consoles use Create Controlling's switches, buttons, emergency stops, key and knife switches, handwheels, needle gauges and beacons, and Rift Walk adds a breaker handle of its own. With Create: Control Extras, notched settings get its named selectors, the Spire's throttle becomes an engine-order telegraph, and the status screens draw strain on a graph and power in a tank gauge. Emergency panels sound an alarm while a machine is at fault. Create Controlling's Invert option works on every part. POWER is a start/stop pair, the Generator's pumps and charge are pull handles, and with Control Extras the dangerous actions are behind a keypad code lock: the first code typed on a machine becomes its code, and a rebuilt machine asks for a new one.

## Works with other mods

Iron's Spells 'n Spellbooks is required. Everything else is optional: Rift Walk picks it up when it's installed and leaves it alone when it isn't.

- **Create 6**: Create trains run through Rift Gates, across dimensions and within one. The Rift Kinetic Port turns rotation into power for every machine (8 su and 4 FE/t per RPM, configurable), with stress, output and charge on Engineer's Goggles. Display Links read the Rift Generator's status and energy onto Display Boards or Nixie Tubes.
- **Create's Redstone Links**: every machine has its own link channels. Sneak-use Rift Shards on a machine to tune them to it (the shard's tooltip lists its channels with Shift held); a tuned shard in a link's second slot puts it on that machine, and the first slot's item picks the channel, the same item meaning the same thing on both: a Lever opens the rift (or tears the sky) while on and closes it when switched off, a Stone Button is the emergency stop, a Tripwire Hook trips the breaker, and on the Spire a Clock sets the throttle. They send READY, CHARGING, OPEN, CLOSING and FAULT on Lime, Yellow, Light Blue, Orange and Red Dye, OVERLOAD on Blaze Powder, BREAKER on Iron Bars, power on Redstone and their status level on a Comparator; the Generator adds its bubble, cascade, power loss, lockout and field drive, the Spire its strain, throttle, lift and burn-out. Hold Shift over a tuned shard for its machine's full list.
- **Create Controlling 0.3.0 or newer**: every machine gets its Control Consoles, already wired to its channels. Restyle or rearrange them in the console's designer; they can't be broken or wrenched off while the machine stands, and go with it. Build your own anywhere in link range with tuned shards, or run any machine from a control room through a Rift Relay.
- **Ponder** (comes with Create): hold W over the Rift Generator, Rift Destabilizer, Rift Lance, Rift Spire, Chrono Loom, Courier Bay, Ward Pylon, Rift Gate or Control Room Core for a scene showing how it's built and run.
- **Patchouli**: craft a book with an ender pearl for the Rift Walk Field Manual, whose build pages can project a ghost of each machine for you to build over.
- **Xaero's Minimap and World Map**: your Rift Generators, your Destabilizers and the far end of every open generator rift show on both maps, and your saved waypoints appear in the Rift Generator's destination list.
- **Waystones**: every waystone you've activated is a destination in the Rift Generator's list.
- **Open Parties and Claims, FTB Chunks, FTB Teams**: claims and parties decide where you can rift, who your rifts push, who rides along with Grand Rift, and where the Lance can strike. Vanilla scoreboard teams work too.
- **Cold Sweat**: the machines warm the air round them while they run, more in an overload, and the Spire's and Destabilizer's beams are scorching close to. Stand near one for long and you'll overheat.
- **Simple Voice Chat**: voices through a bubble's skin come through muffled, like the game's sounds.
- **Veil**: everything that glows blooms. The machines and rifts can also cast real light (the veilLights setting, off by default because it can distort how rifts are drawn).
- **Iris and Oculus**: bloom and the bubble's lens step aside when a shader pack loader is installed.
- **Create: Control Extras**: named selectors, an engine-order telegraph, graphs, tank gauges and alarm speakers on the machines' consoles.
- **Create: Lights and Controls**: lit boards and caged lights on Rift Gates, a Smart Speaker alarm before a gate is forced shut, and card readers as a second safety on the Generator, Rift Gate, Destabilizer and Lance.
- **Any Forge Energy mod**: powers every machine.
- **Particle mods** such as Falling Leaves: their particles ride the wind under an open sky rift.
- **Modded dimensions**: both spells and every machine reach any dimension you've visited.

## Config

Server settings are in `riftwalk-server.toml`:

- `rangePerSpellPower`, `grandRangePerSpellPower`: how far the spells reach
- `manaPer1000Blocks`, `crossDimensionMana`: the extra costs
- `allowCrossDimension`, `requireVisited`, `dimensionBlacklist`: dimension travel
- `carryPets`, `carryPartyMembers`, `partyCarryRadius`: who rides along with Grand Rift
- `respectClaims`, `opsBypassClaims`: claimed land
- `pullNearbyEntities`: rifts tugging at nearby items and mobs
- `lightningEffects`: visual vanilla lightning strikes (off by default)
- `skyRiftAtmosphere`, `skyRiftNightGlow`: the sky round an open tear
- `skyRiftWorldEffects`, `skyRiftLightGravity`, `skyRiftWind`, `skyRiftCrystals`, `skyRiftArrivals`: the ground under it
- `beamDamage`, `beamUnmaking`: whether the Spire's and Destabilizer's beams burn, and whatever dies in them comes apart
- `spireEffects`: how much of the Spire's effects to draw (2, 1 or 0)
- the `projector`, `lance` and `spire` sections: power, costs, timings, overloads and the rest
- `logConsoleActivity` (in `debug`): log console placement and syncing, for troubleshooting (off by default)

Base mana cost, cooldown and max level are in Iron's own spell config.

## Rift Builder Stick

Creative only. Use it on the ground to clear the space and lay a whole machine's foundation with its controller, facing you; sneak-use to choose which machine. Hit a machine with it to remove it, foundation and all. It clears whatever is in the way, so aim carefully.

## Getting the spells

The scrolls turn up with the rest of the Iron's Spells scrolls and inscribe into spellbooks like any other. In creative, they're in the Iron's Spells tab.

## Requirements

- Minecraft 1.21.1, NeoForge 21.1.x
- Iron's Spells 'n Spellbooks 3.x and its dependencies
- For the machines: any mod that generates Forge Energy, or Create. The spells need neither.

---

Iron's Spells 'n Spellbooks is made by Iron431. This addon doesn't include any of its code or assets, it just requires it to be installed.

Made by FacelessSailor with help from AI. Released under the MIT license.

Found a bug? Report it on [GitHub](https://github.com/Facelesssailor/Rift-walk/issues) with your Rift Walk version, your mod list and your `latest.log`.
