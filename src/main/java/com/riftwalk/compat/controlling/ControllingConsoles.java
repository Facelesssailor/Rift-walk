package com.riftwalk.compat.controlling;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.machine.LinkHost.Channel;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;

public final class ControllingConsoles {
   public static final ResourceLocation CONSOLE = ResourceLocation.fromNamespaceAndPath("create_controlling", "control_panel");
   private static boolean broken;
   private static final java.util.Set<String> REBUILT = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private static final int WHITE = 15590612;
   private static final int GOLD = 15777888;
   private static final int RED = 16736336;
   private static final Map<UUID, String> RETIRED = Map.ofEntries(
      new Entry[]{
         Map.entry(id("generator_control", "ready"), "lamp"),
         Map.entry(id("spire_control", "open"), "covered_switch"),
         Map.entry(id("spire_control", "trip"), "toggle_switch"),
         Map.entry(id("destabilizer_control", "interference"), "lamp"),
         Map.entry(id("generator_control", "trip"), "toggle_switch"),
         Map.entry(id("generator_control", "field"), "needle_meter"),
         Map.entry(id("spire_desk", "open"), "lamp"),
         Map.entry(id("destabilizer_control", "state"), "nixie"),
         Map.entry(id("generator_control", "display"), "display_board"),
         Map.entry(id("spire_desk", "display"), "display_board"),
         Map.entry(id("destabilizer_control", "display"), "display_board"),
         Map.entry(id("destabilizer_control", "strain_bar"), "bar_meter"),
         Map.entry(id("destabilizer_control", "drive"), "knob"),
         Map.entry(id("destabilizer_control", "disarm"), "covered_switch"),
         Map.entry(id("destabilizer_control", "vent"), "covered_switch"),
         Map.entry(id("destabilizer_control", "ready_lamp2"), "lamp")
      }
   );

   private ControllingConsoles() {
   }

   /** Create Controlling's console block, or null when that mod is absent, switched off in the config, or failed. */
   public static Block addon() {
      if (!broken && ModList.get().isLoaded("create_controlling") && (Boolean)RiftConfig.get(RiftConfig.ADDON_CONTROLS)) {
         Block var0 = (Block)BuiltInRegistries.BLOCK.get(CONSOLE);
         return var0 == Blocks.AIR ? null : var0;
      } else {
         return null;
      }
   }

   /**
    * 2.148: the block a console is made of. Create Controlling's when it is there; otherwise Rift Walk's own Rift
    * Control Desk, which carries the same controls in a screen. So every machine has its full set of start-up
    * controls with no add-on mod installed (they used to be absent, and the machines sequenced themselves).
    */
   public static Block block() {
      Block var0 = addon();
      return var0 != null ? var0 : (Block)com.riftwalk.registry.ModBlocks.RIFT_CONTROL_DESK.get();
   }

   public static boolean isDesk(BlockState var0) {
      return var0.is((Block)com.riftwalk.registry.ModBlocks.RIFT_CONTROL_DESK.get());
   }

   /** Create Controlling's console block whenever that mod is installed, whatever the config option says. */
   private static Block installed() {
      if (ModList.get().isLoaded("create_controlling")) {
         Block var0 = (Block)BuiltInRegistries.BLOCK.get(CONSOLE);
         return var0 == Blocks.AIR ? null : var0;
      }
      return null;
   }

   public static boolean isConsole(BlockState var0) {
      // 2.149 (review B18): an add-on console is still "a console" with the option switched off, so the machines can
      // find it, swap it for a desk and clear it away
      Block var1 = installed();
      return var1 != null && var0.is(var1) || isDesk(var0);
   }

   /** The parts of a console design in a neutral form (for the Rift Control Desk's screen). Server side. */
   public static java.util.List<PanelPart> parts(Level var0, BlockPos var1, String var2) {
      synchronized (ControllingConsoles.class) {
         lastFace = null;
         CompoundTag var3 = design(var0, var1, var2, 30.0F);
         java.util.List<PanelPart> var4 = new java.util.ArrayList<>();
         if (lastFace == null) {
            return var4;
         }
         ListTag var5 = var3.getCompound("Layout").getList("Elements", 10);
         for (int var6 = 0; var6 < var5.size(); var6++) {
            CompoundTag var7 = var5.getCompound(var6);
            String[] var8 = lastFace.names.get(var7.getUUID("Id"));
            var4.add(new PanelPart(var8 != null ? var8[0] : "", var7.getString("Type"), var7.getFloat("X"), var7.getFloat("Y"), var8 != null && var8[1] != null ? var8[1] : "",
               var7.getString("Color"), var7.getString("Text"), var7.contains("TextColor") ? var7.getInt("TextColor") : 0xFFFFFF, var7.contains("Width") ? var7.getFloat("Width") : 0.0F,
               var7.getInt("Size"), var7.getIntArray("Lines").length, var7.getIntArray("Lines").length > 0 ? var7.getIntArray("Lines")[0] : 0, var7.getBoolean("Inverted")));
         }
         return var4;
      }
   }

   public static String title(Level var0, BlockPos var1, String var2) {
      synchronized (ControllingConsoles.class) {
         return design(var0, var1, var2, 30.0F).getString("Name");
      }
   }

   private static Face lastFace;

   public static boolean place(Level var0, BlockPos var1, Direction var2, BlockPos var3, String var4) {
      return place(var0, var1, var2, var3, var4, 30.0F);
   }

   public static boolean place(Level var0, BlockPos var1, Direction var2, BlockPos var3, String var4, float var5) {
      return put(var0, var1, AttachFace.FLOOR, var2, var3, var4, var5);
   }

   public static UUID id(String var0, String var1) {
      return UUID.nameUUIDFromBytes(("riftwalk:" + var0 + ":" + var1).getBytes(StandardCharsets.UTF_8));
   }

   /** 2.173: is Create: Control Extras in (its selector, telegraph, graph, tank gauge and speaker go on the consoles)? */
   static boolean extras() {
      return ModList.get().isLoaded("create_control_extras");
   }

   /**
    * A part's identity for the "is this console up to date" check: id, type and place. 2.113: the place is put through
    * the same snap (half units) and clamp (inside 1..15) Create Controlling applies when it loads a part, so a design
    * position it adjusts no longer reads as "different" (which rebuilt the console, and reset every switch on it, at
    * each world load).
    */
   private static String sig(CompoundTag e) {
      String type = e.getString("Type");
      float w, d;
      switch (type) {
         case "label" -> { w = e.contains("Width") ? e.getFloat("Width") : 6.0F; d = Math.max(1, e.getInt("Scale")) * Math.max(1, e.getInt("Lines")); }
         case "button", "latching_button" -> { w = 3.0F; d = 3.0F; }
         case "toggle_switch", "covered_switch" -> { w = 2.0F; d = 3.0F; }
         case "knob" -> { w = 4.0F; d = 4.0F; }
         case "lamp" -> { w = 2.0F; d = 2.0F; }
         case "needle_meter" -> { w = 6.0F; d = 5.0F; }
         case "bar_meter" -> { w = 6.0F; d = 2.0F; }
         case "nixie" -> { w = 6.0F; d = 4.0F; }
         case "large_button" -> { w = 5.0F; d = 5.0F; }
         case "analog_lever" -> { w = 3.0F; d = 4.0F; }
         case "slider_h" -> { w = 8.0F; d = 1.5F; }
         case "slider_v" -> { w = 1.5F; d = 8.0F; }
         case "large_lamp" -> { w = 4.0F; d = 4.0F; }
         case "bar_meter_v" -> { w = 2.0F; d = 6.0F; }
         case "nixie_strip" -> { w = 0.5F + 2.5F * Math.max(2, e.getInt("Size")); d = 4.0F; }
         case "display_board" -> { w = Math.max(12, e.getInt("Size")); d = 6.0F; }
         case "riftwalk:destination_wheel" -> { w = 6.0F; d = 4.0F; }
         case "riftwalk:strain_dial", "riftwalk:rift_scope" -> { w = 6.0F; d = 5.0F; }
         case "riftwalk:arming_key" -> { w = 3.0F; d = 3.0F; }
         case "riftwalk:mushroom_stop" -> { w = 5.0F; d = 5.0F; }
         case "riftwalk:breaker_handle" -> { w = 3.0F; d = 5.0F; }
         default -> { w = 1.0F; d = 1.0F; }
      }
      if (type.equals("covered_switch")) {
         type = type + (e.getBoolean("KeepsState") ? "+keep" : "");
      }
      return (e.hasUUID("Id") ? e.getUUID("Id").toString() : "?") + "/" + type + "@" + place(e.getFloat("X"), w) + "," + place(e.getFloat("Y"), d);
   }

   private static int place(float v, float size) {
      float snapped = Math.round(v * 2.0F) / 2.0F;
      return Math.round(Mth.clamp(snapped, 1.0F, Math.max(1.0F, 15.0F - size)) * 2.0F);
   }

   public static void keep(Level var0, BlockPos var1, Direction var2, BlockPos var3, String var4, float var5) {
      if (!var0.getBlockState(var1).is(block())) {
         // the other kind of console stands here (the add-on was added, removed or switched off): swap it
         var0.removeBlock(var1, false);
         put(var0, var1, AttachFace.FLOOR, var2, var3, var4, var5);
         return;
      }
      face(var0, var1, var2);
      if (isDesk(var0.getBlockState(var1))) {
         if (var0.getBlockEntity(var1) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity var20) {
            var20.set(var4, var3);
         }
         return;
      }

      try {
         BlockEntity var6 = var0.getBlockEntity(var1);
         if (var6 == null) {
            return;
         }

         CompoundTag var7 = var6.saveWithoutMetadata(var0.registryAccess());
         ListTag var8 = var7.getCompound("Layout").getList("Elements", 10);
         // 2.110.1: rebuild whenever the console's parts are not exactly the current design's (by id, type and place).
         // The retired list alone missed consoles still on the original layout, so new controls never appeared.
         CompoundTag want = design(var0, var3, var4, var5);
         ListTag wantEls = want.getCompound("Layout").getList("Elements", 10);
         java.util.Set<String> have = new java.util.HashSet<>(), need = new java.util.HashSet<>();
         for (int i = 0; i < var8.size(); i++) {
            CompoundTag e = var8.getCompound(i);
            have.add(sig(e));
         }
         for (int i = 0; i < wantEls.size(); i++) {
            CompoundTag e = wantEls.getCompound(i);
            need.add(sig(e));
         }
         boolean var9 = !have.equals(need);
         for (int var10 = 0; var10 < var8.size() && !var9; var10++) {
            CompoundTag var11 = var8.getCompound(var10);
            // 3.3: (the 2.108.1 one-off rebuild of consoles with a lime READY lamp is gone: green is READY again, by IEC 60073)
            var9 = false;
         }
         if (var9) {
            String key = var0.dimension().location() + "@" + var1.asLong() + "/" + var4;
            if (!REBUILT.add(key)) {
               if (WARNED.add(key)) {
                  RiftWalkMod.LOGGER.warn("Rift Walk: console {} at {} still differs from its design after a rebuild; leaving it", var4, var1);
               }
               var9 = false;
            }
         }

         if (!var9) {
            return;
         }

         // 2.113: a rebuild keeps every switch and knob where the operator left it
         java.util.Map<String, CompoundTag> old = new java.util.HashMap<>();
         for (int i = 0; i < var8.size(); i++) {
            CompoundTag e = var8.getCompound(i);
            if (e.hasUUID("Id")) {
               old.put(e.getUUID("Id") + "/" + e.getString("Type"), e);
            }
         }
         for (int i = 0; i < wantEls.size(); i++) {
            CompoundTag e = wantEls.getCompound(i);
            CompoundTag was = e.hasUUID("Id") ? old.get(e.getUUID("Id") + "/" + e.getString("Type")) : null;
            if (was != null) {
               // 3.1: and a keypad's code, a selector's position and a telegraph's order
               for (String k : new String[]{"On", "Value", "GuardOpen", "Code", "Position", "Order"}) {
                  if (was.contains(k) && e.contains(k)) {
                     e.put(k, was.get(k).copy());
                  }
               }
            }
         }
         if (com.riftwalk.RiftConfig.logActivity())
            RiftWalkMod.LOGGER.info("Rift Walk: console {} at {} brought up to date (switch positions kept)", var4, var1);
         var6.loadWithComponents(want, var0.registryAccess());
         var6.setChanged();
         var0.sendBlockUpdated(var1, var0.getBlockState(var1), var0.getBlockState(var1), 3);
      } catch (Throwable var12) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't bring a Create Controlling console up to date", var12);
      }
   }

   /**
    * 2.170: stamp one of a machine's console designs on a console standing somewhere else (a control room). The
    * console keeps its own casing, slope and colour; only its parts and name change. A Rift Control Desk is set up the
    * same way. The machine may be in another dimension (its own level makes the parts' frequencies).
    */
   public static boolean stampOn(net.minecraft.server.level.ServerLevel cl, BlockPos cp, net.minecraft.server.level.ServerLevel ml, BlockPos mp, String design) {
      BlockState st = cl.getBlockState(cp);
      if (isDesk(st)) {
         if (cl.getBlockEntity(cp) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity desk) {
            desk.set(design, mp, ml.dimension());
            return true;
         }
         return false;
      }
      if (!isConsole(st)) {
         return false;
      }
      try {
         BlockEntity be = cl.getBlockEntity(cp);
         if (be == null) {
            return false;
         }
         CompoundTag want;
         synchronized (ControllingConsoles.class) {
            want = design(ml, mp, design, 30.0F);
         }
         CompoundTag have = be.saveWithoutMetadata(cl.registryAccess());
         RemoteConsoles.forgetLock(cl, cp);
         have.put("Layout", want.getCompound("Layout"));
         have.putString("Name", want.getString("Name"));
         be.loadWithComponents(have, cl.registryAccess());
         be.setChanged();
         cl.sendBlockUpdated(cp, st, st, 3);
         if (com.riftwalk.RiftConfig.logActivity())
            RiftWalkMod.LOGGER.info("Rift Walk: console {} stamped at {} {} {}", design, cp.getX(), cp.getY(), cp.getZ());
         return true;
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't stamp a console design", t);
         return false;
      }
   }

   public static boolean placeOnWall(Level var0, BlockPos var1, Direction var2, BlockPos var3, String var4) {
      return put(var0, var1, AttachFace.WALL, var2, var3, var4, 0.0F);
   }

   private static boolean put(Level var0, BlockPos var1, AttachFace var2, Direction var3, BlockPos var4, String var5, float var6) {
      Block var7 = block();
      if (var7 == null) {
         return false;
      }
      if (addon() == null) {
         BlockState var20 = var7.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, var3);
         var0.setBlock(var1, var20, 3);
         if (var0.getBlockEntity(var1) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity var21) {
            var21.set(var5, var4);
            if (com.riftwalk.RiftConfig.logActivity())
               RiftWalkMod.LOGGER.info("Rift Walk: console {} placed at {} {} {}", var5, var1.getX(), var1.getY(), var1.getZ());
            return true;
         }
         var0.removeBlock(var1, false);
         return false;
      }

      try {
         BlockState var8 = var7.defaultBlockState();
         if (var8.hasProperty(BlockStateProperties.ATTACH_FACE)) {
            var8 = (BlockState)var8.setValue(BlockStateProperties.ATTACH_FACE, var2);
         }

         if (var8.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            var8 = (BlockState)var8.setValue(BlockStateProperties.HORIZONTAL_FACING, var3);
         }

         if (!var8.canSurvive(var0, var1)) {
            return false;
         } else {
            var0.setBlock(var1, var8, 3);
            BlockEntity var9 = var0.getBlockEntity(var1);
            if (var9 == null) {
               var0.removeBlock(var1, false);
               return false;
            } else {
               // 2.118: logged, so a console that keeps being replaced shows up as repeated lines (and for the start-up test)
               if (com.riftwalk.RiftConfig.logActivity())
                  RiftWalkMod.LOGGER.info("Rift Walk: console {} placed at {} {} {}", var5, var1.getX(), var1.getY(), var1.getZ());
               var9.loadWithComponents(design(var0, var4, var5, var6), var0.registryAccess());
               var9.setChanged();
               var0.sendBlockUpdated(var1, var8, var8, 3);
               // 3.3: a host console's board goes up above it
               if (var2 == AttachFace.FLOOR) {
                  AlarmBoards.hostPlaced(var0, var1, var3, var4, var5);
               }
               return true;
            }
         }
      } catch (Throwable var10) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't set up a Create Controlling console; the machines keep their own controls", var10);
         if (var0.getBlockState(var1).is(var7)) {
            var0.removeBlock(var1, false);
         }

         return false;
      }
   }

   /** 3.3: one of the upright boards (AlarmBoards): a console on the wall face, flat, facing the operator. */
   static boolean putBoard(Level var0, BlockPos var1, Direction var2, BlockPos var3, String var4) {
      return put(var0, var1, AttachFace.WALL, var2, var3, var4, 0.0F);
   }

   /**
    * 3.3: a machine's console seen in use (its status kept up to date): if it carries a board that is not up yet, the
    * board goes up (consoles placed before 3.3 get theirs); a console of a machine that does not look after its
    * consoles' layouts itself (the gate, the Loom, the Courier, the Ward) is brought up to date once.
    */
   private static final java.util.Set<String> SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

   static void seen(Level var0, BlockPos var1, BlockPos var2, String var3) {
      if (addon() == null || !(var0 instanceof net.minecraft.server.level.ServerLevel) || !SEEN.add(var0.dimension().location() + "@" + var1.asLong() + "/" + var3)) {
         return;
      }
      BlockState var4 = var0.getBlockState(var1);
      if (!isConsole(var4) || !onFloor(var4) || !var4.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         return;
      }
      Direction var5 = var4.getValue(BlockStateProperties.HORIZONTAL_FACING);
      if (var3.startsWith("gate_") || var3.startsWith("loom_") || var3.startsWith("courier_") || var3.startsWith("ward_")) {
         keep(var0, var1, var5, var2, var3, 30.0F);
      }
      if (AlarmBoards.HOSTS.containsKey(var3) && !AlarmBoards.isBoard(var0, var1.above())) {
         AlarmBoards.hostPlaced(var0, var1, var5, var2, var3);
      }
   }

   public static boolean onFloor(BlockState var0) {
      return !var0.hasProperty(BlockStateProperties.ATTACH_FACE) || var0.getValue(BlockStateProperties.ATTACH_FACE) == AttachFace.FLOOR;
   }

   public static void face(Level var0, BlockPos var1, Direction var2) {
      BlockState var3 = var0.getBlockState(var1);
      if (var3.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && var3.getValue(BlockStateProperties.HORIZONTAL_FACING) != var2) {
         var0.setBlock(var1, (BlockState)var3.setValue(BlockStateProperties.HORIZONTAL_FACING, var2), 3);
      }
   }

   private static final Map<String, String> SCREEN_TITLES = Map.of("generator", "RIFT GENERATOR", "spire", "RIFT SPIRE", "destabilizer", "DESTABILIZER",
      "lance", "RIFT LANCE", "loom", "CHRONO LOOM", "courier", "COURIER BAY", "ward", "WARD", "gate", "RIFT GATE");

   private static CompoundTag design(Level var0, BlockPos var1, String var2, float var3) {
      ControllingConsoles.Face var4;
      String var5;
      // 2.110.3: every layout re-checked against Create Controlling's real part sizes (top-left placement, 1..15 face
      // area): no part outside the area (it would be pushed back onto its own label), labels sized to their words and
      // centred clear below their part. Lamps a status console already shows are left off the control consoles.
      switch (var2) {
         case "generator_status":
            // 3.3 (proposals 1, 3, 5): the alarms are on the board above; this is the process and its status. Top, the
            // process as a flow line (a mimic): POWER > COILS > FIELD > RIFT, each lamp lit as that stage is live;
            // below, the status lamps, green for ready and running, yellow while it changes, white for information
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator status";
            var4.title("RIFT GENERATOR", 15777888);
            var4.lamp("m_power", 1.5F, 3.0F, RiftChannels.ENERGY, "lime", "POWER");
            var4.arrow("m_a1", 4.6F, 3.0F);
            var4.lamp("m_coils", 5.5F, 3.0F, RiftChannels.CAPS_FULL, "lime", "COILS");
            var4.arrow("m_a2", 8.6F, 3.0F);
            var4.lamp("m_field", 9.5F, 3.0F, RiftChannels.FIELD, "lime", "FIELD");
            var4.arrow("m_a3", 12.1F, 3.0F);
            var4.lamp("m_rift", 13.0F, 3.0F, RiftChannels.RIFT_OPEN, "lime", "RIFT");
            var4.header("h_status", 7.5F, "STATUS");
            var4.lamp("ready", 1.5F, 8.6F, RiftChannels.READY, "lime", "READY");
            var4.lamp("charging", 6.5F, 8.6F, RiftChannels.CHARGING, "yellow", "CHARGE");
            var4.lamp("closing", 11.5F, 8.6F, RiftChannels.CLOSING, "yellow", "CLOSING");
            var4.lamp("bubble", 1.5F, 12.0F, RiftChannels.BUBBLE, "white", "BUBBLE");
            var4.lamp("breaker", 11.5F, 12.0F, RiftChannels.BREAKER, "lime", "BKR OPEN");
            break;
         case "generator_control":
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator controls";
            var4.title("RIFT GENERATOR", 15777888);
            var4.needle("power_gauge", 1.5F, 2.2F, RiftChannels.ENERGY, "POWER");
            if (PartsFlag.ownParts()) {
               var4.scope("field_gauge", 8.5F, 2.2F, RiftChannels.FIELD, "FIELD");
            } else {
               var4.needle("field_gauge", 8.5F, 2.2F, RiftChannels.FIELD, "FIELD");
            }
            var4.guarded("open", 2.0F, 10.2F, RiftChannels.OPEN, "RIFT");
            var4.lamp("ready_lamp", 5.5F, 10.7F, RiftChannels.READY, "lime", "READY");
            var4.bigStop("estop", 10.0F, 8.6F, RiftChannels.ESTOP);
            break;
         case "generator_start":
            // 2.111: the start-up desk: pumps first, then the coil pre-charge; BYPASS takes the interlock out
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator start-up";
            var4.title("START-UP", 15777888);
            var4.bar("coolant", 1.2F, 2.4F, RiftChannels.COOLANT, "light_blue", "COOLANT");
            var4.bar("coil_charge", 8.8F, 2.4F, RiftChannels.CAPS_FULL, "orange", "COILS");
            // 3.1: PUMPS and CHARGE are pull handles
            var4.pull("pumps", 1.5F, 7.2F, RiftChannels.PUMPS, "PUMPS");
            var4.pull("precharge", 6.5F, 7.2F, RiftChannels.PRECHARGE, "CHARGE");
            var4.guarded("bypass", 12.0F, 7.2F, RiftChannels.BYPASS_A, "BYPASS");
            var4.lamp("interlock_lamp", 7.0F, 11.8F, RiftChannels.ARMED, "blue", "INTERLOCK");
            break;
         case "generator_core":
            // 2.139: the core bay: open and close it, and behind two guarded safeties, DETONATE
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator core bay";
            var4.title("CORE BAY", 16736336);
            var4.toggle("bay", 2.5F, 3.0F, RiftChannels.BAY, "BAY");
            var4.lamp("core_lamp", 10.5F, 3.4F, RiftChannels.CORE, "white", "CORE IN");
            var4.guarded("safe_a", 1.2F, 9.2F, RiftChannels.CORE_SAFE_A, "SAFE 1");
            var4.guarded("safe_b", 6.2F, 9.2F, RiftChannels.CORE_SAFE_B, "SAFE 2");
            // 2.167: DETONATE is the large red button
            var4.big("detonate", 9.6F, 8.6F, RiftChannels.DETONATE, "red", "DETONATE", 16736336);
            // 3.1: the code lock on DETONATE
            var4.keypad("code", 5.0F, 2.0F, RiftChannels.CARD);
            break;
         case "courier_bay":
            // 2.141: the Courier Bay's own console
            var4 = new ControllingConsoles.Face(var0, var1, "courier", var2);
            var5 = "Courier Bay";
            var4.title("COURIER", 15777888);
            var4.button("send", 1.6F, 3.0F, RiftChannels.COURIER, "light_blue", "SEND", 15590612);
            var4.button("next", 6.5F, 3.0F, RiftChannels.COURIER_NEXT, "yellow", "NEXT", 15590612);
            var4.toggle("auto", 12.0F, 3.0F, RiftChannels.COURIER_AUTO, "AUTO");
            var4.lamp("ready", 2.1F, 9.6F, RiftChannels.READY, "lime", "READY");
            var4.lamp("flight", 7.0F, 9.6F, RiftChannels.COURIER_FLIGHT, "white", "FLIGHT");
            var4.lamp("inbox", 11.9F, 9.6F, RiftChannels.COURIER_INBOX, "white", "INBOX");
            break;
         case "courier_dispatch":
            // 2.150: the launch tube's left-hand console: the send, in the order it is worked
            var4 = new ControllingConsoles.Face(var0, var1, "courier", var2);
            var5 = "Courier dispatch";
            var4.title("DISPATCH", 15777888);
            // 3.1: POWER is a start-stop pair
            var4.startStop("power", 1.2F, 2.0F, RiftChannels.COURIER_POWER, "POWER");
            var4.button("load", 6.0F, 2.2F, RiftChannels.COURIER_LOAD, "white", "LOAD", 15590612);
            var4.toggle("charge", 11.6F, 2.2F, RiftChannels.COURIER_CHARGE, "CHARGE");
            var4.guarded("arm", 1.2F, 7.8F, RiftChannels.COURIER_ARM, "ARM");
            var4.button("send", 6.0F, 7.8F, RiftChannels.COURIER, "red", "SEND", 16736336);
            var4.stop("stop", 11.2F, 7.6F, RiftChannels.ESTOP);
            var4.lamp("loaded", 1.6F, 12.2F, RiftChannels.COURIER_LOADED, "white", "LOADED");
            var4.lamp("armed", 6.6F, 12.2F, RiftChannels.COURIER_ARMED, "red", "ARMED");
            break;
         case "courier_traffic":
            // 2.150: the right-hand console: where it goes, what comes in, and the guarded OVERRIDE
            var4 = new ControllingConsoles.Face(var0, var1, "courier", var2);
            var5 = "Courier traffic";
            var4.title("TRAFFIC", 15777888);
            var4.button("prev", 1.6F, 2.2F, RiftChannels.COURIER_PREV, "yellow", "PREV", 15590612);
            var4.button("next", 6.0F, 2.2F, RiftChannels.COURIER_NEXT, "yellow", "NEXT", 15590612);
            var4.toggle("auto", 11.6F, 2.2F, RiftChannels.COURIER_AUTO, "AUTO");
            var4.toggle("catch", 0.6F, 6.8F, RiftChannels.COURIER_CATCH, "CATCH");
            var4.guarded("override", 6.2F, 6.8F, RiftChannels.COURIER_OVERRIDE, "OVERRIDE");
            var4.button("reset", 11.8F, 6.8F, RiftChannels.COURIER_RESET, "blue", "RESET", 15590612);
            var4.lamp("route", 1.6F, 11.8F, RiftChannels.COURIER_ROUTE, "white", "ROUTE");
            var4.lamp("inbound", 6.6F, 11.8F, RiftChannels.COURIER_INBOUND, "white", "INBOUND");
            var4.lamp("inbox", 11.6F, 11.8F, RiftChannels.COURIER_INBOX, "white", "INBOX");
            break;
         case "ward_console":
            // 2.153: the Ward Console: the ring
            var4 = new ControllingConsoles.Face(var0, var1, "ward", var2);
            var5 = "Ward console";
            var4.title("WARD", 9498256);
            // 2.173: MAINS is Create Controlling's knife switch; STRENGTH a slider (five positions); STOP the emergency stop
            var4.knife("mains", 1.0F, 2.2F, RiftChannels.WARD_MAINS, "MAINS");
            var4.button("link", 5.0F, 3.0F, RiftChannels.WARD_LINK, "white", "LINK", 15590612);
            var4.button("reset", 8.6F, 3.0F, RiftChannels.WARD_RESET, "blue", "RESET", 15590612);
            var4.guarded("hold", 12.5F, 3.0F, RiftChannels.WARD_HOLD, "HOLD");
            var4.slider("strength", 1.0F, 9.8F, RiftChannels.WARD_STRENGTH, "STRENGTH");
            var4.bigStop("stop", 10.0F, 8.4F, RiftChannels.ESTOP);
            break;
         case "ward_layers":
            // 2.153: the Ward Console's second panel: what the ward keeps out
            var4 = new ControllingConsoles.Face(var0, var1, "ward", var2);
            var5 = "Ward layers";
            var4.title("LAYERS", 9498256);
            var4.toggle("rifts", 1.2F, 2.2F, RiftChannels.WARD_RIFTS, "RIFTS");
            var4.toggle("time", 6.4F, 2.2F, RiftChannels.WARD_TIME, "TIME");
            var4.toggle("fields", 11.6F, 2.2F, RiftChannels.WARD_FIELDS, "FIELDS");
            var4.guarded("intruders", 1.2F, 6.8F, RiftChannels.WARD_INTRUDERS, "INTRUDERS");
            var4.bar("load", 7.6F, 7.2F, RiftChannels.WARD_LOAD, "orange", "LOAD");
            var4.lamp("ring", 1.6F, 11.8F, RiftChannels.WARD_RING, "white", "RING");
            var4.lamp("live", 6.6F, 11.8F, RiftChannels.WARD_LIVE, "lime", "LIVE");
            break;
         case "gate_control":
            // 2.161: the Rift Gate's left-hand console: the sequence, in the order it is worked
            var4 = new ControllingConsoles.Face(var0, var1, "gate", var2);
            var5 = "Rift Gate control";
            var4.title("RIFT GATE", 12163327);
            // 2.173: FIELD is a five-position selector (its positions 0 to 4 are the field's notches), STOP the emergency stop
            // 3.1: POWER is a start-stop pair
            var4.startStop("power", 1.0F, 2.0F, RiftChannels.GATE_POWER, "POWER");
            var4.toggle("link", 5.0F, 2.0F, RiftChannels.GATE_LINK, "LINK");
            var4.selector("field", 8.0F, 2.0F, RiftChannels.GATE_FIELD, 5, "", "FIELD");
            var4.button("reset", 4.5F, 6.6F, RiftChannels.GATE_RESET, "blue", "RESET", 15590612);
            var4.button("open", 1.0F, 10.8F, RiftChannels.GATE_OPEN, "purple", "OPEN", 15590612);
            var4.button("seal", 4.5F, 10.8F, RiftChannels.GATE_SEAL, "yellow", "SEAL", 15590612);
            var4.bigStop("stop", 9.5F, 9.7F, RiftChannels.ESTOP);
            break;
         case "gate_route":
            // 2.161: the right-hand console: where it leads, how hard it is pressed, and the guarded SAFETY
            var4 = new ControllingConsoles.Face(var0, var1, "gate", var2);
            var5 = "Rift Gate route";
            var4.title("GATE ROUTE", 12163327);
            // 2.167: a display board shows where the gate leads and how far; the lamps and the strain bar moved to TRAINS, RESET to CONTROL
            var4.screen("where", 1.0F, 2.2F, 14, 1, 2);
            // 2.169: the destination wheel in place of PREV and NEXT (2.173: Create Controlling's handwheel, always)
            var4.wheel("dial", 1.0F, 8.8F, RiftChannels.GATE_DIAL, "WHERE TO");
            // 3.1: the code lock on SAFETY (it was SAFE OFF; the shorter label makes room for the keypad)
            var4.guarded("safety", 7.5F, 8.8F, RiftChannels.GATE_SAFETY, "SAFETY");
            var4.keypad("code", 11.0F, 8.6F, RiftChannels.CARD);
            break;
         case "gate_trains":
            // 2.165: the middle console: trains through the gate (Create)
            var4 = new ControllingConsoles.Face(var0, var1, "gate", var2);
            var5 = "Rift Gate trains";
            var4.title("TRAINS", 12163327);
            var4.toggle("track", 2.0F, 2.5F, RiftChannels.GATE_TRACK, "TRACK");
            var4.toggle("auto", 5.0F, 2.5F, RiftChannels.GATE_AUTO, "AUTO");
            var4.button("lane", 7.4F, 2.5F, RiftChannels.GATE_LANE, "purple", "LANE", 15590612);
            var4.beacon("traffic", 11.55F, 2.55F, RiftChannels.GATE_TRAFFIC, "BUSY");
            var4.bar("strain", 1.0F, 7.0F, RiftChannels.STRAIN, "orange", "STRAIN");
            var4.lamp("linked", 9.0F, 7.0F, RiftChannels.GATE_LINKED, "lime", "LINKED");
            var4.lamp("open", 12.5F, 7.0F, RiftChannels.GATE_PASS, "lime", "OPEN");
            var4.lamp("held", 2.5F, 11.0F, RiftChannels.GATE_HELD, "yellow", "WAITING");
            var4.lamp("line", 7.0F, 11.0F, RiftChannels.GATE_LINE, "white", "LINE");
            break;
         case "loom_control":
            // 2.142: Chrono Loom. A spread of control types on purpose: a toggle, a button, two guarded switches, two
            // knobs and a stop
            var4 = new ControllingConsoles.Face(var0, var1, "loom", var2);
            var5 = "Chrono Loom control";
            var4.title("CHRONO LOOM", 16777215);
            // 2.173: MODE (three settings) is a selector; RANGE a slider
            // 3.1: SPIN is a start-stop pair
            var4.startStop("spin", 1.0F, 2.0F, RiftChannels.LOOM_SPIN, "SPIN");
            var4.button("weave", 4.6F, 2.4F, RiftChannels.LOOM_WEAVE, "white", "WEAVE", 15590612);
            var4.selector("mode", 8.0F, 2.2F, RiftChannels.LOOM_MODE, 3, "STOP,SLOW,RACE", "MODE");
            var4.guarded("engage", 1.0F, 8.2F, RiftChannels.LOOM_ENGAGE, "ENGAGE");
            var4.guarded("safety", 12.6F, 10.6F, RiftChannels.LOOM_SAFETY, "BYPASS");
            var4.slider("range", 1.0F, 12.4F, RiftChannels.LOOM_RANGE, "RANGE");
            break;
         case "loom_status":
            var4 = new ControllingConsoles.Face(var0, var1, "loom", var2);
            var5 = "Chrono Loom status";
            var4.title("LOOM STATUS", 16777215);
            if (PartsFlag.ownParts()) {
               var4.dial("strain", 1.5F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            } else {
               var4.needle("strain", 1.5F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            }
            var4.needle("energy", 8.5F, 2.2F, RiftChannels.ENERGY, "POWER");
            var4.bar("wear", 1.5F, 10.2F, RiftChannels.LOOM_WEAR, "orange", "CORE");
            var4.lamp("spun", 9.0F, 8.6F, RiftChannels.LOOM_SPUN, "white", "SPUN");
            var4.lamp("ready", 12.6F, 8.6F, RiftChannels.READY, "lime", "WOVEN");
            var4.lamp("hold", 9.0F, 11.8F, RiftChannels.LOOM_HOLD, "yellow", "HOLD");
            var4.lamp("rest", 12.6F, 11.8F, RiftChannels.LOOM_REST, "yellow", "REST");
            break;
         case "generator_breaker":
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator breaker";
            var4.title("MAIN BREAKER", 15777888);
            if (PartsFlag.ownParts()) {
               var4.breaker("trip", 6.5F, 2.4F, RiftChannels.TRIP, "BREAKER");
            } else {
               var4.toggle("trip", 7.0F, 3.4F, RiftChannels.TRIP, "TRIP");
            }
            // 3.3 (proposal 4): the breaker's position, as on a power station's control board: red CLOSED, green OPEN
            var4.lampInv("closed", 2.0F, 3.0F, RiftChannels.BREAKER, "red", "CLOSED");
            var4.lamp("breaker", 12.0F, 3.0F, RiftChannels.BREAKER, "lime", "OPEN");
            var4.counter("energy", 5.0F, 11.5F, RiftChannels.ENERGY, "POWER %");
            break;
         case "spire_desk":
            var4 = new ControllingConsoles.Face(var0, var1, "spire", var2);
            var5 = "Rift Spire desk";
            var4.title("RIFT SPIRE", 15777888);
            var4.needle("charge_gauge", 1.5F, 2.2F, RiftChannels.ENERGY, "CHARGE");
            if (PartsFlag.ownParts()) {
               var4.dial("strain_gauge", 8.5F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            } else {
               var4.needle("strain_gauge", 8.5F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            }
            var4.guarded("open", 2.0F, 10.2F, RiftChannels.OPEN, "TEAR");
            // 2.167: the throttle is a lever (three positions)
            var4.throttle("throttle", 8.8F, 8.4F, RiftChannels.THROTTLE, "");
            break;
         case "spire_breaker":
            var4 = new ControllingConsoles.Face(var0, var1, "spire", var2);
            var5 = "Rift Spire breaker";
            var4.title("MAIN BREAKER", 15777888);
            if (PartsFlag.ownParts()) {
               var4.breaker("trip", 6.5F, 2.4F, RiftChannels.TRIP, "BREAKER");
            } else {
               var4.toggle("trip", 7.0F, 3.4F, RiftChannels.TRIP, "TRIP");
            }
            // 3.3 (proposal 4): the breaker's position, as on a power station's control board: red CLOSED, green OPEN
            var4.lampInv("closed", 2.0F, 3.0F, RiftChannels.BREAKER, "red", "CLOSED");
            var4.lamp("breaker", 12.0F, 3.0F, RiftChannels.BREAKER, "lime", "OPEN");
            // 3.6.4 (owner: "no overload reset switch for spire in control rooms"): the overload override, guard then
            // button; on this console, so the control room's copy has it too
            var4.guarded("override_arm", 1.5F, 6.0F, RiftChannels.OVERRIDE_ARM, "ARM");
            var4.button("override", 11.0F, 6.0F, RiftChannels.OVERRIDE, "red", "RESET", 16736336);
            var4.bar("strain", 5.0F, 11.5F, RiftChannels.STRAIN, "red", "STRAIN");
            break;
         case "destabilizer_control_l":
            // 2.110.2: the front desk is three consoles wide. Left: the field
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer field";
            var4.title("FIELD", 15777888);
            var4.needle("bubble_gauge", 5.0F, 2.2F, RiftChannels.FIELD, "BUBBLE");
            var4.lamp("ready_lamp", 3.0F, 10.0F, RiftChannels.READY, "lime", "READY");
            // 2.111: was RIFT OPEN, a signal the Destabilizer never sends; HOLDING lights when the bubble is up and in use
            var4.lamp("holding_lamp", 11.0F, 10.0F, RiftChannels.BUBBLE, "white", "HOLDING");
            break;
         case "destabilizer_control":
            // 2.110: the start-up procedure: MAINS, CAPS (charge the four drums), IGNITE under a guard
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer controls";
            var4.title("DESTABILIZER", 15777888);
            var4.needle("power_gauge", 1.5F, 2.2F, RiftChannels.ENERGY, "POWER");
            var4.lamp("caps_lamp", 11.4F, 3.5F, RiftChannels.CAPS_FULL, "lime", "CHARGED");
            // 3.1: MAINS is a start-stop pair
            var4.startStop("power", 1.5F, 9.0F, RiftChannels.OPEN, "MAINS");
            var4.toggle("caps", 7.0F, 10.2F, RiftChannels.CAPS, "CAPS");
            var4.guarded("ignite", 12.0F, 10.2F, RiftChannels.IGNITE, "IGNITE");
            break;
         case "destabilizer_control_r":
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer safety";
            var4.title("SAFETY", 16736336);
            var4.bigStop("estop", 5.5F, 7.5F, RiftChannels.ESTOP);
            break;
         case "destabilizer_overload_l":
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer strain";
            var4.title("STRAIN", 16736336);
            if (PartsFlag.ownParts()) {
               var4.dial("strain_gauge", 5.0F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            } else {
               var4.needle("strain_gauge", 5.0F, 2.2F, RiftChannels.STRAIN, "STRAIN");
            }
            var4.lamp("armed_lamp", 3.0F, 10.0F, RiftChannels.ARMED, "red", "ARMED");
            break;
         case "destabilizer_overload":
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer overload control";
            var4.title("OVERLOAD CONTROL", 16736336);
            var4.selector("drive", 4.5F, 2.2F, RiftChannels.DRIVE, 3, "1,2,3", "DRIVE");
            var4.toggle("bypass_a", 3.0F, 10.2F, RiftChannels.BYPASS_A, "BYP A");
            var4.toggle("bypass_b", 11.0F, 10.2F, RiftChannels.BYPASS_B, "BYP B");
            break;
         case "destabilizer_overload_r":
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer safeties";
            var4.title("SAFETIES", 15777888);
            var4.guarded("disarm", 3.0F, 8.5F, RiftChannels.DISARM, "SAFE OFF");
            var4.button("vent", 10.5F, 8.5F, RiftChannels.VENT, "red", "VENT", 16736336);
            // 3.1: the code lock on SAFE OFF
            var4.keypad("code", 11.0F, 2.0F, RiftChannels.CARD);
            break;
         case "lance_control":
            // 3.3 (proposal 6): aiming and firing; the arming key and the code lock are on the SAFETY board above
            var4 = new ControllingConsoles.Face(var0, var1, "lance", var2);
            var5 = "Rift Lance controls";
            var4.title("RIFT LANCE", 15777888);
            var4.button("seek", 1.5F, 2.4F, RiftChannels.SEEK, "yellow", "SEEK", 15590612);
            var4.plunger("fire", 6.0F, 2.4F, RiftChannels.FIRE, "FIRE", 16736336);
            var4.lamp("ready", 11.5F, 3.0F, RiftChannels.READY, "lime", "READY");
            var4.lamp("locked", 1.8F, 7.6F, RiftChannels.LOCKED, "white", "LOCKED");
            var4.lamp("cooling", 6.3F, 7.6F, RiftChannels.COOLING, "yellow", "COOLING");
            // 2.118: PURGE (halves the cool-down, once a shot) takes the place of the power bar; the Lance's own screen shows power
            var4.button("purge", 10.5F, 7.2F, RiftChannels.PURGE, "blue", "PURGE", 15590612);
            var4.bar("sweep", 5.0F, 12.0F, RiftChannels.LOCK_LEVEL, "red", "LOCK");
            break;
         case "lance_safety":
            // 3.3 (proposal 6): the board above the Lance console: the arming key, the code lock, ARMED and the Lance's fault
            var4 = new ControllingConsoles.Face(var0, var1, "lance", var2);
            var5 = "Rift Lance safety";
            var4.title("LANCE SAFETY", 16736336);
            if (PartsFlag.ownParts()) {
               var4.key("arm", 2.0F, 3.0F, RiftChannels.ARM, "KEY");
            } else {
               var4.toggle("arm", 2.5F, 3.0F, RiftChannels.ARM, "KEY");
            }
            var4.keypad("code", 10.5F, 2.4F, RiftChannels.CARD);
            var4.lamp("armed", 6.5F, 3.5F, RiftChannels.ARMED, "red", "ARMED");
            var4.alarm("fault", 3.0F, 10.0F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            break;
         case "generator_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "generator", var2);
            var5 = "Rift Generator alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 2.5F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            var4.alarm("overload", 7.0F, 2.6F, RiftChannels.OVERLOAD, "red", "OVERLOAD", "red", "O/LOAD");
            var4.alarm("cascade", 11.5F, 2.6F, RiftChannels.CASCADE, "red", "CASCADE", "red", "CASCADE");
            var4.alarm("power_loss", 4.75F, 5.9F, RiftChannels.POWER_LOSS, "orange", "NO POWER", "orange", "NO PWR");
            var4.alarm("lockout", 9.25F, 5.9F, RiftChannels.LOCKOUT, "red", "LOCKOUT", "red", "LOCKED");
            break;
         case "spire_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "spire", var2);
            var5 = "Rift Spire alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 2.5F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            var4.alarm("overload", 7.0F, 2.6F, RiftChannels.OVERLOAD, "red", "OVERLOAD", "red", "O/LOAD");
            var4.alarm("burnt", 11.5F, 2.6F, RiftChannels.BURNT, "red", "BURNT", "red", "BURNT");
            break;
         case "destabilizer_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "destabilizer", var2);
            var5 = "Rift Destabilizer alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 2.5F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            var4.alarm("overload", 7.0F, 2.6F, RiftChannels.OVERLOAD, "red", "OVERLOAD", "red", "O/LOAD");
            var4.alarm("power_loss", 11.5F, 2.6F, RiftChannels.POWER_LOSS, "orange", "NO POWER", "orange", "NO PWR");
            break;
         case "gate_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "gate", var2);
            var5 = "Rift Gate alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 4.75F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            var4.alarm("warn", 9.25F, 2.6F, RiftChannels.GATE_WARN, "orange", "AT LIMIT", "orange", "LIMIT");
            break;
         case "loom_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "loom", var2);
            var5 = "Chrono Loom alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 7.0F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            break;
         case "courier_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "courier", var2);
            var5 = "Courier alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 7.0F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            break;
         case "ward_alarms":
            var4 = new ControllingConsoles.Face(var0, var1, "ward", var2);
            var5 = "Ward alarms";
            var4.title("ALARMS", 16736336);
            var4.alarm("fault", 7.0F, 2.6F, RiftChannels.FAULT, "red", "FAULT", "red", "FAULT");
            break;
         case "generator_stop":
         case "spire_stop":
         case "destabilizer_stop":
            String var11 = var2.substring(0, var2.indexOf(95));
            var4 = new ControllingConsoles.Face(var0, var1, var11, var2);
            var5 = "Emergency stop";
            var4.title("EMERGENCY", 16736336);
            if (PartsFlag.ownParts()) {
               var4.mushroom("estop", 5.5F, 3.0F, RiftChannels.ESTOP);
            } else {
               var4.bigStop("estop", 5.5F, 3.0F, RiftChannels.ESTOP);
            }
            // 2.170: the fault light on the emergency panels is a turning beacon
            var4.beacon("fault", 6.75F, 9.75F, RiftChannels.FAULT, "FAULT");
            if (extras()) {
               // 2.173: with Create: Control Extras, an alarm sounds from the panel while the machine is at fault
               // 3.3 (proposal 6): the horn sounds on HORN (the fault, until SILENCE is pressed); SILENCE stops the horn only,
               // the alarm windows keep flashing until acknowledged, as on a real annunciator
               var4.speaker("alarm", 9.5F, 9.25F, RiftChannels.HORN, "create_control_extras:speaker.alarm", "ALARM");
               var4.button("silence", 1.5F, 9.5F, RiftChannels.SILENCE, "black", "SILENCE", 15590612);
            }
            break;
         case "spire_status":
            var4 = new ControllingConsoles.Face(var0, var1, "spire", var2);
            var5 = "Rift Spire status";
            var4.title("RIFT SPIRE", 15777888);
            var4.lamp("ready", 2.3F, 2.3F, RiftChannels.READY, "lime", "READY");
            var4.lamp("charging", 2.3F, 5.4F, RiftChannels.CHARGING, "yellow", "RUN-UP");
            var4.lamp("lift", 2.3F, 8.5F, RiftChannels.LIFT, "white", "LIFT");
            var4.lamp("open", 7.0F, 2.3F, RiftChannels.RIFT_OPEN, "lime", "SKY OPEN");
            var4.lamp("closing", 7.0F, 5.4F, RiftChannels.CLOSING, "yellow", "SEALING");
            var4.lamp("breaker", 11.6F, 8.5F, RiftChannels.BREAKER, "lime", "BKR OPEN");
            var4.bar("strain", 1.2F, 11.8F, RiftChannels.STRAIN, "red", "STRAIN");
            var4.bar("energy", 8.8F, 11.8F, RiftChannels.ENERGY, "light_blue", "CHARGE");
            break;
         case "generator_screens":
         case "spire_screens":
         case "destabilizer_screens":
         case "lance_screens":
         case "loom_screens":
         case "courier_screens":
         case "ward_screens":
         case "gate_screens": {
            // 2.170: a control room's status screen for one machine: its state and detail on a display board, its power
            // and strain on nixie tubes (lines 2 and 3, 5 and 6, kept by RemoteConsoles from the machine's own lines)
            String var12 = var2.substring(0, var2.indexOf("_screens"));
            var4 = new ControllingConsoles.Face(var0, var1, var12, var2);
            String var13 = SCREEN_TITLES.getOrDefault(var12, "RIFT GATE");
            var5 = var13.charAt(0) + var13.substring(1).toLowerCase(java.util.Locale.ROOT) + " status screen";
            var4.title(var13, 15777888);
            var4.screen("status", 1.0F, 2.2F, 14, 2, 3);
            if (extras()) {
               // 2.173: with Create: Control Extras, strain is drawn over the last minute on its graph and power fills
               // its tank gauge
               var4.graph("strain", 1.0F, 8.8F, RiftChannels.STRAIN, 9, 4, "red", "STRAIN");
               var4.tank("power", 11.5F, 8.8F, RiftChannels.ENERGY, 3, 4, "light_blue", "POWER");
            } else {
               // 3.1: segmented readouts
               var4.segment("power", 1.0F, 9.0F, 3, 5, "POWER");
               var4.segment("strain", 8.0F, 9.0F, 3, 6, "STRAIN");
            }
            break;
         }
         case "gate_select":
            // 3.6.2 (owner: "for gates only have a local selector so you can switch between them then a screen control
            // board as well"): at the end of a control room's gate station. Turn GATE to look through every gate in the
            // dimension on the screen (its name, whether it is linked here, what it is doing); SET links the station to it
            var4 = new ControllingConsoles.Face(var0, var1, "room", var2);
            var5 = "Gate selector";
            var4.title("GATE SELECT", 15777888);
            var4.screen("list", 1.0F, 2.2F, 14, 1, 3);
            var4.knob("gate", 2.0F, 9.3F, RiftChannels.SILENCE, "GATE");
            var4.button("set", 10.0F, 9.6F, RiftChannels.SILENCE, "lime", "SET", 15590612);
            break;
         case "room_emergency":
            // 3.6.1 (owner: "ok put in", for the emergency panel with a key, a guarded switch and the big stop): every
            // linked machine stopped at once. The key turned and the guard lifted first, then the stop: two separate
            // actions before the one that stops everything
            var4 = new ControllingConsoles.Face(var0, var1, "room", var2);
            var5 = "Control room emergency stop";
            var4.title("EMERGENCY", 16736336);
            var4.key("key", 1.0F, 3.0F, RiftChannels.SILENCE, "KEY");
            var4.guarded("arm", 5.5F, 3.0F, RiftChannels.SILENCE, "ARM");
            var4.bigStop("stop", 10.0F, 2.5F, RiftChannels.SILENCE);
            var4.header("how", 9.8F, "KEY + ARM, THEN STOP");
            var4.header("what", 11.6F, "STOPS EVERY MACHINE");
            break;
         case "room_links":
            // 3.5.2 (owner: "add a command to cycle or disconnect from a control room, or just like add it in as a
            // console system"; answers: button and guarded switch, at the supervisor's desk): STATION picks a station
            // (the screen shows it and what it is linked to), CYCLE links it to the next machine of its kind, and
            // DISCONNECT, with ARM lifted first, takes its machine out and keeps it free until CYCLE
            var4 = new ControllingConsoles.Face(var0, var1, "room", var2);
            var5 = "Control room stations";
            var4.title("STATIONS", 15777888);
            var4.screen("sel", 1.0F, 2.2F, 9, 1, 2);
            var4.guarded("arm", 11.5F, 3.0F, RiftChannels.SILENCE, "ARM");
            // 3.6.2 (owner: "Pick and cycle are reversed. And there's no option to re-add a machine"): CYCLE steps through
            // the stations, PICK links the one shown (or, linked, moves it to the next machine of its kind)
            var4.button("next", 1.5F, 9.0F, RiftChannels.SILENCE, "white", "CYCLE", 15590612);
            var4.button("pick", 6.0F, 9.0F, RiftChannels.SILENCE, "lime", "PICK", 15590612);
            var4.button("disconnect", 11.0F, 9.0F, RiftChannels.SILENCE, "red", "UNLINK", 16736336);
            break;
         case "room_master":
            // 3.5.2 (owner: a LOCAL / REMOTE key "on the control room area", "One master key"): the supervisor's key.
            // ON (REMOTE): the room's consoles run the machines. OFF (LOCAL): every machine is run from its own console
            // only; the room's consoles still show everything, but their controls do nothing
            var4 = new ControllingConsoles.Face(var0, var1, "room", var2);
            var5 = "Control room master key";
            var4.title("CONTROL ROOM", 15777888);
            var4.key("remote", 6.5F, 3.5F, RiftChannels.SILENCE, "REMOTE");
            var4.header("on_line", 9.6F, "ON: ROOM RUNS MACHINES");
            var4.header("off_line", 11.4F, "OFF: LOCAL CONSOLES");
            for (int ki = 0; ki < var4.parts.size(); ki++) {
               CompoundTag kp = var4.parts.getCompound(ki);
               if (kp.hasUUID("Id") && kp.getUUID("Id").equals(id("room_master", "remote"))) {
                  kp.putBoolean("On", true);
               }
            }
            break;
         default:
            // 2.118: the panel inside the Spire runs the whole start-up, left to right, top to bottom, and can fire it:
            // PYLON, PRIME, IRIS, ALIGN; their three lamps; then ARM, TEAR and STOP
            var4 = new ControllingConsoles.Face(var0, var1, "spire", "spire_control");
            var5 = "Rift Spire start-up";
            var4.title("SPIRE START-UP", 15777888);
            var4.toggle("pylons", 1.0F, 2.4F, RiftChannels.PYLONS, "PYLON");
            var4.button("prime", 5.0F, 2.4F, RiftChannels.PRIME, "orange", "PRIME", 15590612);
            var4.toggle("iris", 9.0F, 2.4F, RiftChannels.IRIS, "IRIS");
            var4.button("align", 12.0F, 2.4F, RiftChannels.ALIGN, "yellow", "ALIGN", 15590612);
            var4.lamp("pylon_lamp", 2.0F, 6.6F, RiftChannels.CAPS_FULL, "lime", "CHARGED");
            var4.lamp("aligned_lamp", 7.0F, 6.6F, RiftChannels.ALIGNED, "white", "LENS");
            var4.lamp("armed_lamp", 11.5F, 6.6F, RiftChannels.ARMED, "red", "ARMED");
            var4.guarded("arm", 2.0F, 11.0F, RiftChannels.ARM, "ARM");
            var4.guarded("open", 6.5F, 11.0F, RiftChannels.OPEN, "TEAR");
            var4.stop("estop", 11.0F, 11.0F, RiftChannels.ESTOP);
      }

      CompoundTag var9 = new CompoundTag();
      var9.putInt("Version", 2);
      var9.put("Elements", var4.parts);
      CompoundTag var10 = new CompoundTag();
      var10.putFloat("Angle", var3);
      var10.putFloat("Front", 2.0F);
      CompoundTag var14 = new CompoundTag();
      var14.put("Layout", var9);
      var14.put("Shape", var10);
      var14.putString("Casing", "industrial_iron");
      var14.putString("Name", var5);
      lastFace = var4;
      return var14;
   }

   private static final class Face {
      final ListTag parts = new ListTag();
      /** part id -> {short name, channel key or null}: what the Rift Control Desk needs to know about each part. */
      final Map<UUID, String[]> names = new java.util.HashMap<>();
      final ItemStack shard;
      final Level level;
      final String design;

      Face(Level var1, BlockPos var2, String var3, String var4) {
         this.level = var1;
         this.design = var4;
         this.shard = RiftChannels.tunedShard(var1, var2, var3, 1);
      }

      CompoundTag part(String var1, String var2, float var3, float var4, Channel var5) {
         CompoundTag var6 = this.base(var1, var2, var3, var4);
         CompoundTag var7 = new CompoundTag();
         var7.put("First", new ItemStack(var5.item()).save(this.level.registryAccess()));
         var7.put("Second", this.shard.save(this.level.registryAccess()));
         var6.put("Frequency", var7);
         this.parts.add(var6);
         this.names.put(var6.getUUID("Id"), new String[]{var1, var5.key()});
         return var6;
      }

      void label(String var1, float var2, float var3, float var4, String var5, int var6) {
         CompoundTag var7 = this.base(var1, "label", var2, var3);
         var7.putString("Text", var5);
         var7.putInt("TextColor", var6);
         var7.putInt("Scale", 1);
         var7.putString("Align", "CENTER");
         var7.putFloat("Width", var4);
         this.parts.add(var7);
      }

      // 2.110.3: every label is sized to its text (Minecraft font, 9 font pixels to a grid unit) and centred clear
      // below its control, so nothing sits under or inside a part. Parts are given as top-left and must stay inside
      // the 1..15 face area, or Create Controlling pushes them back in on top of their labels.
      static float tw(String var0) {
         int var1 = 0;
         for (int var2 = 0; var2 < var0.length(); var2++) {
            char var3 = var0.charAt(var2);
            var1 += var3 == 'I' || var3 == ' ' ? 4 : (var3 == '.' || var3 == ',' || var3 == '!' || var3 == ':' ? 2 : 6);
         }
         return var1 / 9.0F + 0.4F;
      }

      void under(String var1, float var2, float var3, String var4, int var5) {
         float var6 = tw(var4);
         this.label(var1 + "_l", var2 - var6 / 2.0F, var3, var6, var4, var5);
      }

      /**
       * 3.2 (owner: "just annunciator", modelled on real control rooms): an alarm window. With Create: Control Extras,
       * its annunciator (4 x 2, the caption lit in the window, red for a trip or fault, amber for a warning; it flashes
       * until clicked to acknowledge, then stays lit until the alarm clears: the ISA-18.1 sequence real annunciator
       * panels follow). Without it, the lamp and label it replaced. Status lamps (READY, OPEN...) stay lamps, as on a
       * real board: annunciator windows are for alarms only. The breakers' lamps too (owner: a breaker on or off is
       * "just power off"): a breaker's position is status, not an alarm.
       */
      void alarm(String var1, float var2, float var3, Channel var4, String var5, String var6, String var7, String var8) {
         this.alarm(var1, var2, var3, var3, var4, var5, var6, var7, var8);
      }

      /** An alarm window whose annunciator sits lower than the lamp it replaces (where a label above is in the way). */
      void alarm(String var1, float var2, float var3, float annY, Channel var4, String var5, String var6, String var7, String var8) {
         if (extras()) {
            CompoundTag var9 = this.part(var1, "create_control_extras:annunciator", var2 - 1.0F, annY, var4);
            var9.putString("Color", var5);
            var9.putString("Caption", var6);
            var9.putInt("TileWidth", 4);
            var9.putInt("TileHeight", 2);
         } else {
            this.lamp(var1, var2, var3, var4, var7, var8);
         }
      }

      /** 3.3: a lamp lit while its channel is quiet (Create Controlling's Invert): the breaker's red CLOSED. */
      void lampInv(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         CompoundTag var7 = this.part(var1, "lamp", var2, var3, var4);
         var7.putString("Color", var5);
         var7.putBoolean("Inverted", true);
         this.under(var1, var2 + 1.0F, var3 + 2.15F, var6, 15590612);
      }

      /** 3.3: a flow arrow between two lamps of a mimic line. */
      void arrow(String var1, float var2, float var3) {
         this.label(var1, var2, var3 + 0.5F, 1.0F, ">", 15777888);
      }

      /** 3.3: a group header across the console. */
      void header(String var1, float var2, String var3) {
         float var4 = Math.max(tw(var3), 4.0F);
         this.label(var1, 8.0F - var4 / 2.0F, var2, var4, var3, 10526880);
      }

      void lamp(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         this.part(var1, "lamp", var2, var3, var4).putString("Color", var5);
         this.under(var1, var2 + 1.0F, var3 + 2.15F, var6, 15590612);
      }

      void bar(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         CompoundTag var7 = this.part(var1, "bar_meter", var2, var3, var4);
         var7.putString("Color", var5);
         var7.putFloat("Length", 6.0F);
         this.under(var1, var2 + 3.0F, var3 + 2.15F, var6, 15590612);
      }

      void guarded(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "covered_switch", var2, var3, var4);
         var6.putBoolean("GuardOpen", false);
         var6.putBoolean("On", false);
         // 2.115: closing the guard no longer flips the switch back off; its position always shows the real state
         var6.putBoolean("KeepsState", true);
         var6.putString("Color", "red");
         this.under(var1, var2 + 1.0F, var3 + 3.15F, var5, 15590612);
      }

      void toggle(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "toggle_switch", var2, var3, var4);
         var6.putBoolean("On", false);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 1.0F, var3 + 3.15F, var5, 15590612);
      }

      void button(String var1, float var2, float var3, Channel var4, String var5, String var6, int var7) {
         CompoundTag var8 = this.part(var1, "button", var2, var3, var4);
         var8.putInt("PulseTicks", 10);
         var8.putString("Color", var5);
         this.under(var1, var2 + 1.5F, var3 + 3.15F, var6, var7);
      }

      void knob(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "knob", var2, var3, var4);
         var6.putInt("Value", 0);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 2.0F, var3 + 4.15F, var5, 15590612);
      }

      void nixie(String var1, float var2, float var3, Channel var4, String var5) {
         this.part(var1, "nixie", var2, var3, var4);
         this.under(var1, var2 + 3.0F, var3 + 4.15F, var5, 15590612);
      }

      void title(String var1, int var2) {
         float var3 = Math.max(tw(var1), 6.0F);
         this.label("title", 8.0F - var3 / 2.0F, 1.0F, var3, var1, var2);
      }

      void board(String var1, float var2, float var3, int var4, int var5) {
         CompoundTag var6 = this.base(var1, "display_board", var2, var3);
         var6.putInt("Size", var4);
         int[] var7 = new int[var5];
         int var8 = 0;

         while (var8 < var5) {
            var7[var8] = var8++;
         }

         var6.putIntArray("Lines", var7);
         this.parts.add(var6);
      }

      // ---- 2.167: the rest of Create Controlling's parts
      /** An analog lever (3 x 4): a throttle, 0 to 15. */
      /** 3.1: Create Controlling's T-handle lever (4 x 4), 0 to 15. */
      void lever(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "t_lever", var2, var3, var4);
         var6.putInt("Value", 0);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 2.0F, var3 + 4.15F, var5, 15590612);
      }

      /** 3.1: Create Controlling's start-stop pair (3 x 5): green I starts, red O stops. For a machine's POWER. */
      void startStop(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "start_stop", var2, var3, var4);
         var6.putBoolean("On", false);
         this.under(var1, var2 + 1.5F, var3 + 5.15F, var5, 15590612);
      }

      /** 3.1: Create Controlling's pull handle (3 x 3): pulled out for on. */
      void pull(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "pull_handle", var2, var3, var4);
         var6.putBoolean("On", false);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 1.5F, var3 + 3.15F, var5, 15590612);
      }

      /** 3.1: Create Controlling's segmented readout (2 x digits + 1 wide, 4 deep) showing one of the machine's text lines. */
      void segment(String var1, float var2, float var3, int var4, int var5, String var6) {
         CompoundTag var7 = this.base(var1, "segment_readout", var2, var3);
         var7.putInt("Size", var4);
         var7.putIntArray("Lines", new int[]{var5});
         var7.putString("Color", "red");
         this.parts.add(var7);
         this.under(var1, var2 + (2.0F * var4 + 1.0F) / 2.0F, var3 + 4.15F, var6, 15590612);
      }

      /** A horizontal slider (8 x 1.5), 0 to 15; its label sits under it. */
      void slider(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "slider_h", var2, var3, var4);
         var6.putInt("Value", 0);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 4.0F, var3 + 1.65F, var5, 15590612);
      }

      /** A large button (5 x 5): the stops and the worst actions, so they look like what they are. */
      void big(String var1, float var2, float var3, Channel var4, String var5, String var6, int var7) {
         CompoundTag var8 = this.part(var1, "large_button", var2, var3, var4);
         var8.putInt("PulseTicks", 10);
         var8.putString("Color", var5);
         this.under(var1, var2 + 2.5F, var3 + 5.15F, var6, var7);
      }

      void bigStop(String var1, float var2, float var3, Channel var4) {
         // 2.173: every large STOP is Create Controlling's emergency stop
         this.mushroom(var1, var2, var3, var4);
      }

      /** A latching button (3 x 3): push on, push off, lit while on. */
      void latch(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         CompoundTag var7 = this.part(var1, "latching_button", var2, var3, var4);
         var7.putBoolean("On", false);
         var7.putString("Color", var5);
         this.under(var1, var2 + 1.5F, var3 + 3.15F, var6, 15590612);
      }

      /** A large lamp (4 x 4): the one light that must be seen from across the room. */
      void bigLamp(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         this.part(var1, "large_lamp", var2, var3, var4).putString("Color", var5);
         this.under(var1, var2 + 2.0F, var3 + 4.15F, var6, 15590612);
      }

      /** A vertical bar meter (2 x 6), filling upwards. */
      void vbar(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         CompoundTag var7 = this.part(var1, "bar_meter_v", var2, var3, var4);
         var7.putString("Color", var5);
         var7.putFloat("Length", 6.0F);
         this.under(var1, var2 + 1.0F, var3 + 6.15F, var6, 15590612);
      }

      /** A nixie strip of 2 to 5 tubes showing one of the machine's text lines (numbers fitted to the tubes). */
      void strip(String var1, float var2, float var3, int var4, int var5, String var6) {
         CompoundTag var7 = this.base(var1, "nixie_strip", var2, var3);
         var7.putInt("Size", var4);
         var7.putIntArray("Lines", new int[]{var5});
         this.parts.add(var7);
         this.under(var1, var2 + (0.5F + 2.5F * var4) / 2.0F, var3 + 4.15F, var6, 15590612);
      }

      /** A display board (12 to 14 columns, 6 deep) showing two of the machine's text lines. */
      void screen(String var1, float var2, float var3, int var4, int var5, int var6) {
         CompoundTag var7 = this.base(var1, "display_board", var2, var3);
         var7.putInt("Size", var4);
         var7.putIntArray("Lines", new int[]{var5, var6});
         this.parts.add(var7);
      }

      // ---- 2.173 (owner: "replace Everything you made control console wise but the breaker ... with" the add-ons'
      // parts): Rift Walk's console parts are swapped for Create Controlling 0.3.0's and Create: Control Extras' own;
      // only the breaker handle stays Rift Walk's. Each helper keeps its old name and place.
      /** WHERE TO: Create Controlling's handwheel (5 x 5), 1 to 15; each step turned is a destination on or back. */
      void wheel(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "handwheel", var2, var3, var4);
         var6.putInt("Min", 1);
         var6.putInt("Max", 15);
         var6.putInt("Value", 1);
         var6.putString("Color", "black");
         this.under(var1, var2 + 2.5F, var3 + 5.15F, var5, 15590612);
      }

      void dial(String var1, float var2, float var3, Channel var4, String var5) {
         this.needle(var1, var2, var3, var4, var5);
      }

      void scope(String var1, float var2, float var3, Channel var4, String var5) {
         this.needle(var1, var2, var3, var4, var5);
      }

      /** The Lance's KEY: Create Controlling's key switch (2 x 2). */
      void key(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "key_switch", var2 + 0.5F, var3 + 0.5F, var4);
         var6.putBoolean("On", false);
         var6.putString("Color", "red");
         this.under(var1, var2 + 1.5F, var3 + 2.65F, var5, 15590612);
      }

      /** Every STOP: Create Controlling's emergency stop (4 x 4, red on its yellow plate, needing no label): pushed in it stays in until pulled out. */
      void mushroom(String var1, float var2, float var3, Channel var4) {
         CompoundTag var5 = this.part(var1, "emergency_stop", var2 + 0.5F, var3 + 0.5F, var4);
         var5.putBoolean("On", false);
         var5.putString("Color", "red");
      }

      /** Rift Walk's breaker handle (the one part kept): ON is closed, power flows. */
      void breaker(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "riftwalk:breaker_handle", var2, var3, var4);
         // 2.172: ON is closed (power flows, the TRIP channel quiet); the machine sets it to match its own breaker
         var6.putBoolean("On", true);
         var6.putBoolean("OnIsClosed", true);
         var6.putString("Color", "red");
         this.under(var1, var2 + 1.5F, var3 + 5.15F, var5, 15590612);
      }

      /**
       * 3.1: the code lock (4 x 6): Rift Walk's keypad, starting with no code; the first code entered on it becomes the
       * machine's. It works the machine's CARD channel (one dangerous action let through after the right code). Only
       * where Create: Control Extras is installed; without it the space stays empty and the machine needs no code.
       */
      void keypad(String var1, float var2, float var3, Channel var4) {
         if (!PartsFlag.keypad) {
            return;
         }
         CompoundTag var5 = this.part(var1, "riftwalk:keypad", var2, var3, var4);
         var5.putString("Code", "");
         var5.putInt("OpenFor", 5);
      }

      /** MAINS: Create Controlling's knife switch (3 x 6). */
      void knife(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "knife_switch", var2, var3, var4);
         var6.putBoolean("On", false);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 1.5F, var3 + 6.15F, var5, 15590612);
      }

      /** FIRE: a red button. */
      void plunger(String var1, float var2, float var3, Channel var4, String var5, int var6) {
         this.button(var1, var2, var3, var4, "red", var5, var6);
      }

      /**
       * A setting with a few notches: Create: Control Extras' selector (7 x 7, named positions) where that add-on is
       * in, else Create Controlling's rotary selector (4 x 4, in the middle of that space) held to the same notches.
       * Either sends its position, 0 up (RiftChannels.notch3 / field5).
       */
      void selector(String var1, float var2, float var3, Channel var4, int var5, String var6, String var7) {
         if (extras()) {
            CompoundTag var8 = this.part(var1, "create_control_extras:selector", var2, var3, var4);
            var8.putInt("Positions", var5);
            var8.putInt("Position", 0);
            if (!var6.isEmpty()) {
               var8.putString("Names", var6);
            }
            this.under(var1, var2 + 3.5F, var3 + 7.15F, var7, 15590612);
         } else {
            CompoundTag var8 = this.part(var1, "rotary_selector", var2 + 1.5F, var3 + 1.5F, var4);
            var8.putInt("Min", 0);
            var8.putInt("Max", var5 - 1);
            var8.putInt("Value", 0);
            var8.putString("Color", "black");
            this.under(var1, var2 + 3.5F, var3 + 5.65F, var7, 15590612);
         }
      }

      /**
       * The Spire's THROTTLE: Create: Control Extras' engine-order telegraph (6 x 6) where that add-on is in (STOP,
       * HALF and FULL AHEAD send 0, 8 and 15; astern is stop), else Create Controlling's analog lever.
       */
      void throttle(String var1, float var2, float var3, Channel var4, String var5) {
         if (extras()) {
            CompoundTag var6 = this.part(var1, "create_control_extras:telegraph", var2, var3, var4);
            var6.putInt("Order", 0);
            var6.putInt("Half", 8);
            var6.putInt("Full", 15);
            if (!var5.isEmpty()) {
               this.under(var1, var2 + 3.0F, var3 + 6.15F, var5, 15590612);
            }
         } else {
            this.lever(var1, var2 + 1.0F, var3 + 0.5F, var4, var5.isEmpty() ? "THROTTLE" : var5);
         }
      }

      /** A warning light: Create Controlling's beacon (3 x 3). */
      void beacon(String var1, float var2, float var3, Channel var4, String var5) {
         CompoundTag var6 = this.part(var1, "beacon", var2 - 0.25F, var3 - 0.25F, var4);
         var6.putString("Color", "orange");
         this.under(var1, var2 + 1.25F, var3 + 2.9F, var5, 15590612);
      }

      /** A reading as a bar. */
      void counter(String var1, float var2, float var3, Channel var4, String var5) {
         this.bar(var1, var2, var3, var4, "light_blue", var5);
      }

      // ---- 2.173: Create: Control Extras parts (only placed where that add-on is in)
      /** A graph (w x h) plotting a signal over the last minute. */
      void graph(String var1, float var2, float var3, Channel var4, int var5, int var6, String var7, String var8) {
         CompoundTag var9 = this.part(var1, "create_control_extras:graph", var2, var3, var4);
         var9.putInt("GraphWidth", var5);
         var9.putInt("GraphHeight", var6);
         var9.putInt("Span", 60);
         var9.putString("Color", var7);
         this.under(var1, var2 + var5 / 2.0F, var3 + var6 + 0.15F, var8, 15590612);
      }

      /** A glass tank gauge (w x h) that fills with the signal. */
      void tank(String var1, float var2, float var3, Channel var4, int var5, int var6, String var7, String var8) {
         CompoundTag var9 = this.part(var1, "create_control_extras:tank_gauge", var2, var3, var4);
         var9.putInt("TankWidth", var5);
         var9.putInt("TankHeight", var6);
         var9.putString("Color", var7);
         this.under(var1, var2 + var5 / 2.0F, var3 + var6 + 0.15F, var8, 15590612);
      }

      /** A speaker (4 x 4) that sounds, looped, while its signal is on. */
      void speaker(String var1, float var2, float var3, Channel var4, String var5, String var6) {
         CompoundTag var7 = this.part(var1, "create_control_extras:speaker", var2, var3, var4);
         var7.putString("Sound", var5);
         var7.putInt("Range", 32);
         var7.putInt("Pitch", 100);
         var7.putBoolean("Loop", true);
         this.under(var1, var2 + 2.0F, var3 + 4.15F, var6, 15590612);
      }

      void needle(String var1, float var2, float var3, Channel var4, String var5) {
         this.part(var1, "needle_meter", var2, var3, var4);
         this.under(var1, var2 + 3.0F, var3 + 5.15F, var5, 15590612);
      }

      void stop(String var1, float var2, float var3, Channel var4) {
         CompoundTag var5 = this.part(var1, "button", var2, var3, var4);
         var5.putInt("PulseTicks", 10);
         var5.putString("Color", "red");
         this.under(var1, var2 + 1.5F, var3 + 3.15F, "STOP", 16736336);
      }

      CompoundTag base(String var1, String var2, float var3, float var4) {
         CompoundTag var5 = new CompoundTag();
         var5.putString("Type", var2);
         var5.putUUID("Id", UUID.nameUUIDFromBytes(("riftwalk:" + this.design + ":" + var1).getBytes(StandardCharsets.UTF_8)));
         var5.putFloat("X", var3);
         var5.putFloat("Y", var4);
         return var5;
      }
   }
}
