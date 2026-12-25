package com.riftwalk.compat.ponder;

import com.riftwalk.machine.RiftDestabilizerBlock;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorBlock;
import com.riftwalk.registry.ModBlocks;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RiftPonderPlugin implements PonderPlugin {
   public static void register() {
      PonderIndex.addPlugin(new RiftPonderPlugin());
   }

   public String getModId() {
      return "riftwalk";
   }

   public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> var1) {
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_DESTABILIZER.getId()}).addStoryBoard("destabilizer_build", RiftPonderPlugin::destabilizer);
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_PROJECTOR.getId(), ModBlocks.RIFT_FRAME.getId()})
         .addStoryBoard("rift_machine_build", RiftPonderPlugin::riftMachine);
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_SPIRE.getId(), ModBlocks.RIFT_FRAME.getId(), ModBlocks.RIFT_ANCHOR.getId()})
         .addStoryBoard("spire_build", RiftPonderPlugin::spire);
      // 2.148: the scenes had fallen behind the machines (no start-up sequences, no core bay, no Loom, no Courier)
      var1.forComponents(new ResourceLocation[]{ModBlocks.CHRONO_LOOM.getId(), ModBlocks.TEMPORAL_CORE.getId()}).addStoryBoard("loom_build", RiftPonderPlugin::loom);
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_COURIER.getId()}).addStoryBoard("courier", RiftPonderPlugin::courier);
      // 0.3.7.0 (owner: "Bring Ponder up to date"): the machines that had no scene
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_GATE.getId(), ModBlocks.RIFT_GATE_LARGE.getId()}).addStoryBoard("gate_build", RiftPonderPlugin::gate);
      var1.forComponents(new ResourceLocation[]{ModBlocks.WARD_PYLON.getId(), ModBlocks.WARD_CONSOLE.getId()}).addStoryBoard("ward", RiftPonderPlugin::ward);
      var1.forComponents(new ResourceLocation[]{ModBlocks.RIFT_LANCE.getId()}).addStoryBoard("lance", RiftPonderPlugin::lance);
      var1.forComponents(new ResourceLocation[]{ModBlocks.CONTROL_ROOM_CORE.getId(), ModBlocks.RIFT_RELAY.getId()}).addStoryBoard("control_room", RiftPonderPlugin::controlRoom);
   }

   // 0.3.7.17 (owner: "make a related items category. Like create has, so you can just look at the other ponders. Just
   // from pondering one item"): one tag for every Rift Walk machine. It is in Ponder's index, and it shows beside
   // any of these items' scenes, so each scene is one click from the rest
   public static final ResourceLocation TAG_MACHINES = ResourceLocation.fromNamespaceAndPath("riftwalk", "rift_machines");

   public void registerTags(net.createmod.ponder.api.registration.PonderTagRegistrationHelper<ResourceLocation> h) {
      h.registerTag(TAG_MACHINES)
         .addToIndex()
         .item(ModBlocks.RIFT_PROJECTOR.get(), true, false)
         .title("Rift Machines")
         .description("The machines of Rift Walk: what each is for, how it is built and how it is run")
         .register();
      h.addToTag(TAG_MACHINES)
         .add(ModBlocks.RIFT_DESTABILIZER.getId())
         .add(ModBlocks.RIFT_PROJECTOR.getId())
         .add(ModBlocks.RIFT_LANCE.getId())
         .add(ModBlocks.RIFT_SPIRE.getId())
         .add(ModBlocks.RIFT_GATE.getId())
         .add(ModBlocks.RIFT_GATE_LARGE.getId())
         .add(ModBlocks.CHRONO_LOOM.getId())
         .add(ModBlocks.RIFT_COURIER.getId())
         .add(ModBlocks.WARD_PYLON.getId())
         .add(ModBlocks.WARD_CONSOLE.getId())
         .add(ModBlocks.CONTROL_ROOM_CORE.getId())
         .add(ModBlocks.RIFT_RELAY.getId())
         .add(ModBlocks.RIFT_FRAME.getId())
         .add(ModBlocks.RIFT_ANCHOR.getId())
         .add(ModBlocks.TEMPORAL_CORE.getId());
   }

   /** A line of text pointed at a spot, held for its reading time, with a key frame when it starts a new step. */
   private static void say(SceneBuilder s, Vec3 at, String text, int ticks, PonderPalette color, boolean key) {
      var t = s.overlay().showText(ticks).pointAt(at).text(text).placeNearTarget();
      if (color != null) {
         t.colored(color);
      }
      if (key) {
         t.attachKeyFrame();
      }
      s.idle(ticks + 10);
   }

   private static void gate(SceneBuilder s, SceneBuildingUtil u) {
      s.title("gate_build", "Building and running the Rift Gate");
      s.configureBasePlate(0, 0, 17);
      // 0.3.7.17 (seen in a client): at 0.45 the top of the gate was off the screen
      s.scaleSceneView(0.33F);
      s.setSceneOffsetY(-2.0F);
      s.showBasePlate();
      s.idle(10);
      for (int z = 5; z <= 11; z++) {
         s.world().showSection(u.select().fromTo(1, 1, z, 15, 1, z), Direction.DOWN);
         s.idle(3);
      }
      s.idle(10);
      s.overlay().showOutlineWithText(u.select().fromTo(1, 1, 5, 15, 1, 11), 80).colored(PonderPalette.BLUE).text("Lay a floor of Rift Frames 15 wide and 7 deep").placeNearTarget().attachKeyFrame();
      s.idle(90);
      BlockPos g = u.grid().at(8, 2, 8);
      s.world().showSection(u.select().position(g), Direction.DOWN);
      s.idle(15);
      say(s, u.vector().topOf(g), "Place the Rift Gate in the middle. The side you place it from is its front, where the control desk stands", 90, null, true);
      // 0.3.7.11 (owner: Ponder models "are invisible for the Rift gates and the spire"): nothing ticks in a Ponder
      // scene, so the gate never formed there and its renderer drew nothing
      s.world().modifyBlockEntityNBT(u.select().position(g), com.riftwalk.machine.RiftGateBlockEntity.class, t -> t.putBoolean("Formed", true));
      s.effects().indicateSuccess(g);
      s.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "space", new AABB(1.0, 2.0, 7.0, 16.0, 16.0, 10.0), 90);
      say(s, u.vector().of(8.5, 10.0, 8.5), "It stands up over the floor, 14 blocks tall. Keep the space clear. A Power Port in the floor feeds it", 90, null, true);
      say(s, u.vector().of(14.5, 2.5, 11.5), "At the desk: turn the ROUTE handwheel to the gate you want, LINK, bring FIELD up to its mark, then OPEN. The far gate can be any distance away, in any dimension", 110, PonderPalette.GREEN, true);
      say(s, u.vector().of(8.5, 5.0, 11.5), "Walk in at the front (the desk side) and you come out of the far gate's front, facing away from it. Mobs, items, minecarts and boats cross too, speed kept", 110, null, true);
      say(s, u.vector().of(8.5, 9.0, 8.5), "Strain builds while it is open. The gate vents, eases off and seals itself before anything breaks, unless you take its safety off", 100, PonderPalette.RED, true);
      say(s, u.vector().of(6.5, 2.2, 8.5), "With Create: lay track square into the opening's bottom row and turn TRACK on at both gates. The line is joined straight through. With AUTO, a gate opens for its trains by itself", 120, PonderPalette.BLUE, true);
      say(s, u.vector().of(14.5, 2.5, 11.5), "LANE takes you into the rift corridor beside a stuck train. On a gate with no train line it opens a short walkway; the rift in its side wall leads to either gate's train lanes", 120, null, true);
      say(s, u.vector().of(8.5, 12.0, 8.5), "Rename a gate with a name tag. The Supersized Rift Gate is the same on a 27 by 13 floor, with a 13 by 13 opening", 100, null, true);
      s.markAsFinished();
   }

   private static void ward(SceneBuilder s, SceneBuildingUtil u) {
      s.title("ward", "Raising a Ward");
      s.configureBasePlate(0, 0, 11);
      s.scaleSceneView(0.44F);            // 0.3.7.17 (seen in a client): the back pylons ran off the top at 0.6
      s.setSceneOffsetY(-1.5F);
      s.showBasePlate();
      s.idle(10);
      for (BlockPos p : new BlockPos[]{u.grid().at(2, 1, 2), u.grid().at(8, 1, 2), u.grid().at(8, 1, 8), u.grid().at(2, 1, 8)}) {
         s.world().showSection(u.select().position(p), Direction.DOWN);
         s.idle(8);
      }
      say(s, u.vector().of(5.5, 3.0, 5.5), "A ward keeps rift effects out of an area. Set three to sixteen Ward Pylons round it, no more than 64 blocks apart", 100, PonderPalette.BLUE, true);
      BlockPos c = u.grid().at(5, 1, 10);
      s.world().showSection(u.select().position(c), Direction.DOWN);
      s.idle(15);
      say(s, u.vector().topOf(c), "Put the Ward Console within 128 blocks of them, and a Power Port or Kinetic Port touching it to feed it", 100, null, true);
      say(s, u.vector().topOf(c), "MAINS wakes the pylons one by one. LINK joins them into a ring, crown to crown, and a wall of light rises along it", 100, PonderPalette.GREEN, true);
      say(s, u.vector().of(5.5, 4.0, 5.5), "Four layers switch on separately: RIFTS keeps rifts from being set down inside, TIME keeps Loom fields and time bubbles off, FIELDS keeps out a Destabilizer's field, INTRUDERS keeps hostile mobs out", 130, null, true);
      say(s, u.vector().of(8.5, 4.0, 2.5), "Whatever it keeps out loads the nearest pylons. One at full load trips and comes back by itself; trip it too often and it locks out until you reset it", 110, PonderPalette.RED, true);
      say(s, u.vector().of(8.5, 4.0, 2.5), "The guarded HOLD keeps it up past its limit, and then a pylon burns out and throws its load onto its neighbours", 100, PonderPalette.RED, false);
      s.markAsFinished();
   }

   private static void lance(SceneBuilder s, SceneBuildingUtil u) {
      s.title("lance", "Firing the Rift Lance");
      s.configureBasePlate(0, 0, 5);
      s.scaleSceneView(0.9F);
      s.showBasePlate();
      s.idle(10);
      BlockPos l = u.grid().at(2, 1, 2);
      s.world().showSection(u.select().fromTo(2, 1, 2, 2, 2, 2), Direction.DOWN);
      s.idle(15);
      say(s, u.vector().of(2.5, 2.5, 2.5), "The Rift Lance is the Rift Generator's fire control. Every Generator builds one into its control station, with its own consoles", 100, null, true);
      say(s, u.vector().of(2.5, 2.5, 2.5), "Open its screen and pick a player, then press Seek: each sweep narrows the search until it locks. The Creatures tab locks onto a mob in one sweep. Idle, its scope is a radar of everything within 48 blocks", 130, PonderPalette.BLUE, true);
      say(s, u.vector().of(2.5, 2.0, 3.0), "To fire: turn the KEY, lift the guard and press FIRE. A shot costs 250k FE and the Lance needs 15 seconds to recharge", 110, PonderPalette.RED, true);
      say(s, u.vector().of(2.5, 2.5, 2.5), "Whatever it hits dies, and it burns through blocks except blast-proof ones like obsidian. Pets, bosses, players with PvP off and anyone deep underground are safe, and so are other teams' claims", 130, null, true);
      s.markAsFinished();
   }

   private static void controlRoom(SceneBuilder s, SceneBuildingUtil u) {
      s.title("control_room", "Running machines from a control room");
      s.configureBasePlate(0, 0, 7);
      s.scaleSceneView(0.8F);
      s.showBasePlate();
      s.idle(10);
      BlockPos c = u.grid().at(3, 1, 3);
      s.world().showSection(u.select().position(c), Direction.DOWN);
      s.idle(15);
      say(s, u.vector().topOf(c), "The Control Room Core stands on the supervisor's platform of a control room. The Builder Stick's Control room mode builds the whole room round it", 110, null, true);
      say(s, u.vector().of(3.5, 3.0, 0.5), "Rows of stations step down towards an overview wall with a card for every station. Each station links by itself to a machine of its kind anywhere in the dimension", 120, PonderPalette.BLUE, true);
      say(s, u.vector().topOf(c), "On the platform: the master key hands every machine to the room (REMOTE) or back to its own consoles (LOCAL). A machine's own console always wins", 110, PonderPalette.GREEN, true);
      say(s, u.vector().topOf(c), "The STATIONS console picks a station, CYCLE moves it to the next machine of its kind, and UNLINK (behind its guard) lets it go; PICK takes it back", 110, null, true);
      say(s, u.vector().of(1.5, 2.0, 5.5), "The emergency panel stops every linked machine at once: turn its key, lift the guard, press the big stop", 100, PonderPalette.RED, true);
      say(s, u.vector().topOf(c), "A tuned Rift Shard on the core links a machine from another dimension. /riftwalk room update brings a room up to the newest design; /riftwalk room relink makes its stations look again now", 130, null, true);
      say(s, u.vector().topOf(c), "For a single machine, bind a Rift Relay with a tuned shard: a console beside it, given the same shard, becomes a copy of one of that machine's consoles", 110, null, true);
      s.markAsFinished();
   }

   private static void destabilizer(SceneBuilder var0, SceneBuildingUtil var1) {
      var0.title("destabilizer_build", "Building and powering the Rift Destabilizer");
      var0.configureBasePlate(0, 0, 7);
      var0.scaleSceneView(0.5F);          // 0.3.7.17 (seen in a client): the towers and the ring ran off the top at 0.7
      var0.setSceneOffsetY(-1.5F);
      var0.showBasePlate();
      var0.idle(10);
      Selection var2 = var1.select().fromTo(1, 1, 1, 5, 1, 5);

      for (int var3 = 1; var3 <= 5; var3++) {
         var0.world().showSection(var1.select().fromTo(1, 1, var3, 5, 1, var3), Direction.DOWN);
         var0.idle(3);
      }

      var0.idle(10);
      var0.overlay().showOutlineWithText(var2, 70).colored(PonderPalette.BLUE).text("Lay a 5 by 5 floor of Rift Frames").placeNearTarget().attachKeyFrame();
      var0.idle(80);
      BlockPos var7 = var1.grid().at(3, 2, 3);
      var0.world().showSection(var1.select().position(var7), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(80)
         .pointAt(var1.vector().topOf(var7))
         .text("Place the Rift Destabilizer on the middle frame. The side you place it from becomes its front, where the controls go")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(90);
      var0.world().modifyBlock(var7, var0x -> (BlockState)var0x.setValue(RiftDestabilizerBlock.FORMED, true), false);
      var0.effects().indicateSuccess(var7);
      var0.idle(10);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().of(3.5, 6.0, 3.5))
         .text("Everything else builds itself: the deck, the corner tanks, the pillars, the hoop and the rings round its core")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "space", new AABB(1.0, 2.0, 1.0, 6.0, 10.0, 6.0), 80);
      var0.overlay()
         .showText(80)
         .pointAt(var1.vector().of(5.8, 8.0, 3.5))
         .text("So keep the space above the floor clear, about 8 blocks high")
         .placeNearTarget();
      var0.idle(90);
      BlockPos var4 = var1.grid().at(1, 1, 5);
      var0.world().setBlock(var4, ((RiftPowerPortBlock)ModBlocks.RIFT_POWER_PORT.get()).defaultBlockState(), true);
      var0.idle(10);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().blockSurface(var4, Direction.WEST))
         .text("To power it, swap any frame for a Power Port and feed it FE, or for a Kinetic Port and turn it with a Create shaft")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      Vec3 var5 = var1.vector().of(2.5, 2.5, 5.5);
      Vec3 var6 = var1.vector().of(4.5, 2.6, 5.5);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(3.5, 3.4, 5.5))
         .text("Its controls are the consoles on the front desk. With Create Controlling they are that mod's consoles; without it they are Rift Control Desks: right-click one to open its panel")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      var0.overlay()
         .showText(100)
         .pointAt(var5)
         .colored(PonderPalette.GREEN)
         .text("Start-up, in order: MAINS on, then CAPS to charge the four drums, then lift the guard and throw IGNITE. Nothing charges without power in the machine")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(3.5, 6.0, 3.5))
         .text("The field climbs to full strength and holds. A Rift machine within 48 blocks needs it at full strength before it can open a rift")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(3.5, 3.4, 1.5))
         .colored(PonderPalette.RED)
         .text("The desk behind is overload control: DRIVE 1 to 3, the two bypass channels, SAFE OFF and VENT. With its safeties in it relieves itself; it only runs away with them out")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(80)
         .pointAt(var6)
         .colored(PonderPalette.RED)
         .text("STOP drops the field at once and locks the machine out for 30 seconds")
         .placeNearTarget();
      var0.idle(90);
      var0.markAsFinished();
   }

   private static void riftMachine(SceneBuilder var0, SceneBuildingUtil var1) {
      var0.title("rift_machine_build", "Building the Rift machine");
      var0.configureBasePlate(0, 0, 15);
      // 0.3.7.17 (owner: "Ponder models are skewed for the Rift generator"; seen in a client): at 0.45 the machine ran
      // off the top of the screen and under the title
      var0.scaleSceneView(0.33F);
      var0.setSceneOffsetY(-2.0F);
      var0.showBasePlate();
      var0.idle(10);

      for (int var2 = 1; var2 <= 13; var2 += 2) {
         var0.world().showSection(var1.select().fromTo(3, 1, var2, 11, 1, Math.min(13, var2 + 1)), Direction.DOWN);
         var0.idle(3);
      }

      var0.idle(10);
      var0.overlay()
         .showOutlineWithText(var1.select().fromTo(3, 1, 1, 11, 1, 13), 80)
         .colored(PonderPalette.BLUE)
         .text("Lay a floor of Rift Frames 9 wide and 13 long")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(90);
      BlockPos var4 = var1.grid().at(7, 2, 7);
      var0.world().showSection(var1.select().position(var4), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().topOf(var4))
         .text("Place the Rift Projector in the middle, facing the way you want the rift to open")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.world().showSection(var1.select().fromTo(4, 2, 3, 10, 2, 3).add(var1.select().fromTo(4, 2, 11, 10, 2, 11)), Direction.DOWN);
      var0.world().modifyBlock(var4, var0x -> (BlockState)var0x.setValue(RiftProjectorBlock.FORMED, true), false);
      var0.effects().indicateSuccess(var4);
      var0.idle(10);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(7.5, 6.0, 7.5))
         .text("That is all you place. It builds the rest itself: four Resonance Coils, the control station, the upper deck, stairs and the gangway")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      var0.overlay()
         .showText(80)
         .pointAt(var1.vector().of(7.5, 4.0, 0.5))
         .text("Keep the space above clear, and a lane out the front for the gangway to the rift")
         .placeNearTarget();
      var0.idle(90);
      BlockPos var3 = var1.grid().at(3, 1, 9);
      var0.world().setBlock(var3, ((RiftPowerPortBlock)ModBlocks.RIFT_POWER_PORT.get()).defaultBlockState(), true);
      var0.idle(10);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().blockSurface(var3, Direction.WEST))
         .text("Swap floor frames for Power Ports to feed it FE (or fuel), Signal Ports for redstone, or Kinetic Ports for Create rotation")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 2.0, 1.5))
         .colored(PonderPalette.RED)
         .text("It can't punch through on its own: a Rift Destabilizer within 48 blocks must hold its field at full strength first")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(5.5, 3.0, 1.5))
         .colored(PonderPalette.GREEN)
         .text("Start-up at the desk, in order: PUMPS until the coolant bar is full, CHARGE until the coils are full, then lift the guard and throw RIFT. Each needs power in the machine")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(5.5, 3.0, 1.5))
         .text("The interlock refuses anything out of order. BYPASS takes it out, and then mistakes cost you: cold coils burst, and coolant lost under load boils over")
         .placeNearTarget();
      var0.idle(110);
      // 0.3.7.0: the breaker, the Lance and the control room
      say(var0, var1.vector().of(5.5, 3.0, 1.5), "The breaker handle must be up (ON, green lamp) for the machine to run; pulling it down trips it. The Rift Lance's consoles stand at the same station: see its own scene", 110, null, true);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(5.5, 7.0, 13.5))
         .colored(PonderPalette.RED)
         .text("Upstairs, by the emergency stop, is the CORE BAY console. BAY slides the chamber glass back; right-click the chamber with a Temporal Core to seat it, then close the bay")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(120)
         .pointAt(var1.vector().of(7.5, 7.0, 7.5))
         .colored(PonderPalette.RED)
         .text("Open SAFE 1 and SAFE 2 (each shows on the chamber) and press DETONATE: ten seconds, and closing either safety aborts. The blast wrecks this machine, knocks out the others nearby and leaves a time bubble reaching 128 blocks out for three minutes")
         .placeNearTarget();
      var0.idle(130);
      say(var0, var1.vector().of(7.5, 4.0, 7.5), "Any of these machines can also be run from a control room: see the Control Room Core's scene", 90, null, false);
      var0.markAsFinished();
   }

   private static void spire(SceneBuilder var0, SceneBuildingUtil var1) {
      var0.title("spire_build", "Building and running the Rift Spire");
      var0.configureBasePlate(0, 0, 15);
      // 0.3.7.17 (seen in a client): the Spire is over fifty blocks tall; at 0.45 only its foot was on the screen
      var0.scaleSceneView(0.085F);
      var0.setSceneOffsetY(-20.0F);
      var0.showBasePlate();
      var0.idle(10);

      for (int var2 = 1; var2 <= 13; var2 += 2) {
         var0.world().showSection(var1.select().fromTo(1, 1, var2, 13, 1, Math.min(13, var2 + 1)), Direction.DOWN);
         var0.idle(3);
      }

      var0.idle(10);
      var0.overlay()
         .showOutlineWithText(var1.select().fromTo(1, 1, 1, 13, 1, 13), 80)
         .colored(PonderPalette.BLUE)
         .text("Lay a full 13 by 13 layer of Rift Frames")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(90);
      BlockPos var5 = var1.grid().at(7, 2, 7);
      var0.world().showSection(var1.select().position(var5), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().topOf(var5))
         .text("Set the Rift Spire on the middle frame. The side you place it from is its front: the apron and the control desk run out that way")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      // 0.3.7.11: the same for the Spire, which draws from its block's FORMED and its own formed flag
      var0.world().modifyBlock(var5, st -> (BlockState)st.setValue(com.riftwalk.machine.RiftSpireBlock.FORMED, true), false);
      var0.world().modifyBlockEntityNBT(var1.select().position(var5), com.riftwalk.machine.RiftSpireBlockEntity.class, t -> t.putBoolean("Formed", true));
      var0.effects().indicateSuccess(var5);
      var0.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "space", new AABB(-1.0, 1.0, -1.0, 16.0, 12.0, 20.0), 100);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(7.5, 8.0, 7.5))
         .text("The rest builds itself: a deck 17 across, a tower almost sixty blocks tall, and an apron out the front to the desk. Keep the space clear")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      BlockPos var3 = var1.grid().at(1, 1, 9);
      var0.world().setBlock(var3, ((RiftPowerPortBlock)ModBlocks.RIFT_POWER_PORT.get()).defaultBlockState(), true);
      var0.idle(10);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().blockSurface(var3, Direction.WEST))
         .text("Fill its store through Power Ports or Kinetic Ports in the layer. Once the sky is open, the same ports hand its power back out")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "room", new AABB(4.5, 2.0, 4.5, 10.5, 5.0, 10.5), 120);
      var0.overlay()
         .showText(120)
         .pointAt(var1.vector().of(7.5, 3.5, 10.5))
         .colored(PonderPalette.GREEN)
         .text(
            "A sliding door in the front of the plinth opens onto the operating room: its console, the main breaker on the right-hand wall, and the override lever behind a door in the back wall"
         )
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(130);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 3.0, 14.5))
         .text(
            "Start-up, in order: PYLON on, PRIME to charge the pylons, IRIS open, ALIGN to bring the lens into line, ARM under its guard, then TEAR at the desk out front. Each needs power in the Spire. STOP runs the ordinary shut-down"
         )
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 10.0, 7.5))
         .colored(PonderPalette.RED)
         .text("THROTTLE runs it hot for more power and a bigger tear, but it strains faster. Draw its power off or it overloads, and only the override stops that: the lever behind the operating room's back door, or ARM and RESET on the breaker console in a control room")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(7.5, 11.0, 7.5))
         .text("While the sky is open, step into the ring of light on the pad at the front of the top catwalk and you float up into the tear")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      BlockPos var4 = var1.grid().at(12, 2, 12);
      var0.world().showSection(var1.select().position(var4), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().topOf(var4))
         .colored(PonderPalette.BLUE)
         .text("Set a Rift Anchor down where you want to arrive: a Spire aimed within 64 blocks of one opens its far tear right over it")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().topOf(var4))
         .text(
            "An anchor under an open far tear is the way home: it lights a column up into the tear. Stand on it a moment and it lifts you back through. Bring one with you"
         )
         .placeNearTarget();
      var0.idle(120);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(7.5, 3.0, 12.5))
         .text("A Courier Bay sends its parcels through any open Spire tear: see the Courier Bay's own scene")
         .placeNearTarget();
      var0.idle(110);
      var0.markAsFinished();
   }

   private static void loom(SceneBuilder var0, SceneBuildingUtil var1) {
      var0.title("loom_build", "Building and running the Chrono Loom");
      var0.configureBasePlate(0, 0, 15);
      var0.scaleSceneView(0.2F);          // 0.3.7.17 (seen in a client): the pylons and the upper ring ran off the top at 0.4
      var0.setSceneOffsetY(-4.0F);
      var0.showBasePlate();
      var0.idle(10);

      for (int var2 = 1; var2 <= 13; var2 += 2) {
         var0.world().showSection(var1.select().fromTo(1, 1, var2, 13, 1, Math.min(13, var2 + 1)), Direction.DOWN);
         var0.idle(3);
      }

      var0.idle(10);
      var0.overlay()
         .showOutlineWithText(var1.select().fromTo(1, 1, 1, 13, 1, 13), 80)
         .colored(PonderPalette.BLUE)
         .text("Lay a full 13 by 13 layer of Rift Frames")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(90);
      BlockPos var3 = var1.grid().at(7, 2, 7);
      var0.world().showSection(var1.select().position(var3), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().topOf(var3))
         .text("Set the Chrono Loom on the middle frame. The side you place it from is where its control desk stands")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.world().modifyBlockEntityNBT(var1.select().position(var3), com.riftwalk.machine.RiftLoomBlockEntity.class, var0x -> var0x.putBoolean("Formed", true));
      var0.effects().indicateSuccess(var3);
      var0.overlay().chaseBoundingBoxOutline(PonderPalette.WHITE, "space", new AABB(1.0, 2.0, 1.0, 14.0, 12.0, 14.0), 100);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().of(7.5, 8.0, 7.5))
         .text("The rest builds itself: four columns, two heddle rings, the shuttle track and the domed crown, 29 blocks tall. Keep the space clear")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      BlockPos var4 = var1.grid().at(1, 1, 9);
      var0.world().setBlock(var4, ((RiftPowerPortBlock)ModBlocks.RIFT_POWER_PORT.get()).defaultBlockState(), true);
      var0.idle(10);
      var0.overlay()
         .showText(90)
         .pointAt(var1.vector().blockSurface(var4, Direction.WEST))
         .text("Swap any frame of the platform for a Power Port or a Kinetic Port to feed it")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(100);
      var0.world().modifyBlockEntityNBT(var1.select().position(var3), com.riftwalk.machine.RiftLoomBlockEntity.class, var0x -> {
         var0x.putInt("CoreLife", 36000);
         var0x.putBoolean("Powered", true);
      });
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 6.5, 7.5))
         .colored(PonderPalette.GREEN)
         .text("Right-click the Loom with a Temporal Core to seat it. The claws close on it and a lamp on every column and on the desk lights: no lamp, no core. A core lasts thirty minutes of holding")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.world().modifyBlockEntityNBT(var1.select().position(var3), com.riftwalk.machine.RiftLoomBlockEntity.class, var0x -> var0x.putString("State", "SPUN"));
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 3.0, 12.5))
         .colored(PonderPalette.GREEN)
         .text("At the desk, in order: SPIN brings the rings up to speed, WEAVE strings the field, ENGAGE (under its guard) sends it out. Each needs power, and each needs the one before it")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.world().modifyBlockEntityNBT(var1.select().position(var3), com.riftwalk.machine.RiftLoomBlockEntity.class, var0x -> var0x.putString("State", "WOVEN"));
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 8.0, 7.5))
         .text("MODE picks what the field does to time inside it: STOP, SLOW or RACE. RANGE sets how far it reaches, 32 to 256 blocks; the wider, the more power it takes")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(7.5, 8.0, 7.5))
         .text("Players the Loom should leave alone are ticked on its screen (right-click the machine). Everyone and everything else inside a STOP stands still")
         .placeNearTarget();
      var0.idle(120);
      var0.overlay()
         .showText(120)
         .pointAt(var1.vector().of(7.5, 10.0, 7.5))
         .colored(PonderPalette.RED)
         .text("Holding builds strain. At 85 percent the Loom lets go by itself and rests. With BYPASS thrown (red lamps) it holds on to 100 percent and tears itself out of true: the core is lost, time snaps forward, and it is down for two minutes")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(130);
      var0.markAsFinished();
   }

   private static void courier(SceneBuilder var0, SceneBuildingUtil var1) {
      var0.title("courier", "Sending parcels with the Courier Bay");
      var0.configureBasePlate(0, 0, 7);
      var0.scaleSceneView(0.42F);         // 0.3.7.17 (seen in a client): the top of the tube was off the screen at 0.5
      var0.setSceneOffsetY(-4.0F);
      var0.showBasePlate();
      var0.idle(10);
      BlockPos var2 = var1.grid().at(3, 1, 3);
      var0.world().showSection(var1.select().position(var2), Direction.DOWN);
      var0.idle(15);
      var0.overlay()
         .showText(100)
         .pointAt(var1.vector().topOf(var2))
         .text("A Courier Bay sends up to nine stacks at a time to another bay, any distance away, in any dimension. Stand it in the middle of a 7 x 7 Rift Frame platform")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(110);
      var0.world().modifyBlock(var2, var0x -> var0x.setValue(com.riftwalk.machine.RiftCourierBlock.FORMED, true), false);
      var0.world().modifyBlockEntityNBT(var1.select().position(var2), com.riftwalk.machine.RiftCourierBlockEntity.class, var0x -> {
         var0x.putBoolean("Shown", true);
         var0x.putBoolean("TFormed", true);
         var0x.putInt("TDesk", 0);
         var0x.putInt("TStage", com.riftwalk.machine.CourierTube.Stage.OFF.ordinal());
         var0x.putLong("TStageAt", -100000L);
      });
      var0.effects().indicateSuccess(var2);
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(3.5, 8.0, 3.5))
         .text("It builds itself into a launch tube 14 blocks tall: a breech with a door each side, five coil collars, muzzle petals, a gantry behind. Keep the space clear, and feed it through a Rift Power Port in the platform")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.world().modifyBlockEntityNBT(var1.select().position(var2), com.riftwalk.machine.RiftCourierBlockEntity.class, var0x -> {
         var0x.putBoolean("Shown", true);
         var0x.putBoolean("TFormed", true);
         var0x.putInt("TDesk", 0);
         var0x.putInt("TStage", com.riftwalk.machine.CourierTube.Stage.IDLE.ordinal());
         var0x.putLong("TStageAt", -100000L);
         var0x.putBoolean("TPower", true);
         var0x.putBoolean("THasOut", true);
      });
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(1.0, 2.0, 3.5))
         .colored(PonderPalette.BLUE)
         .text("Its screen: name the bay, pick where it sends, fill the outbox (top row). What is waiting to go stands as a canister on the left-hand cradle. Create funnels and chutes work on any part of its body, and a hopper may take the place of a platform frame under it")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.world().modifyBlockEntityNBT(var1.select().position(var2), com.riftwalk.machine.RiftCourierBlockEntity.class, var0x -> {
         var0x.putBoolean("Shown", true);
         var0x.putBoolean("TFormed", true);
         var0x.putInt("TDesk", 0);
         var0x.putInt("TStage", com.riftwalk.machine.CourierTube.Stage.LOADED.ordinal());
         var0x.putLong("TStageAt", -100000L);
         var0x.putBoolean("TPower", true);
      });
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(3.5, 2.0, 5.0))
         .colored(PonderPalette.GREEN)
         .text("At the desk, in order: POWER, then LOAD slides the canister into the breech and locks it. The gold flag stands up and the slit window lights")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.world().modifyBlockEntityNBT(var1.select().position(var2), com.riftwalk.machine.RiftCourierBlockEntity.class, var0x -> {
         var0x.putBoolean("Shown", true);
         var0x.putBoolean("TFormed", true);
         var0x.putInt("TDesk", 0);
         var0x.putInt("TStage", com.riftwalk.machine.CourierTube.Stage.ARMED.ordinal());
         var0x.putLong("TStageAt", -100000L);
         var0x.putBoolean("TPower", true);
      });
      var0.overlay()
         .showText(130)
         .pointAt(var1.vector().of(3.5, 11.0, 3.5))
         .colored(PonderPalette.GREEN)
         .text("CHARGE lights the five collars from the bottom up. ARM (under its guard) sounds the horn and opens the muzzle. SEND fires the canister into an open Rift Spire tear: any loaded Spire in the same dimension will carry it. AUTO does all of it by itself")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(140);
      var0.world().modifyBlockEntityNBT(var1.select().position(var2), com.riftwalk.machine.RiftCourierBlockEntity.class, var0x -> {
         var0x.putBoolean("Shown", true);
         var0x.putBoolean("TFormed", true);
         var0x.putInt("TDesk", 0);
         var0x.putInt("TStage", com.riftwalk.machine.CourierTube.Stage.IDLE.ordinal());
         var0x.putLong("TStageAt", -100000L);
         var0x.putBoolean("TPower", true);
         var0x.putBoolean("THasIn", true);
      });
      var0.overlay()
         .showText(110)
         .pointAt(var1.vector().of(6.0, 2.0, 3.5))
         .colored(PonderPalette.BLUE)
         .text("With CATCH on the same tube catches what is sent to it: the petals open wide, the collars brake the canister, and it is drawn out to the right-hand cradle. Arrivals land in the inbox (bottom row)")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(120);
      var0.overlay()
         .showText(130)
         .pointAt(var1.vector().of(3.5, 9.0, 3.5))
         .colored(PonderPalette.RED)
         .text("It looks after itself: a charge left unused bleeds off, and if the tear closes nothing is fired. Only with the guarded OVERRIDE on will it fire into a strained tear. Then it misfires, the parcel scatters, and the tube must cool before RESET")
         .placeNearTarget()
         .attachKeyFrame();
      var0.idle(140);
      var0.markAsFinished();
   }

   private RiftPonderPlugin() {
   }
}
