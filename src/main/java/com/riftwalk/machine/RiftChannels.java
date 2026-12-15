package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

public final class RiftChannels {
   public static final LinkHost.Channel OPEN = new LinkHost.Channel("open", true, Items.LEVER);
   public static final LinkHost.Channel ESTOP = new LinkHost.Channel("estop", true, Items.STONE_BUTTON);
   public static final LinkHost.Channel TRIP = new LinkHost.Channel("trip", true, Items.TRIPWIRE_HOOK);
   public static final LinkHost.Channel THROTTLE = new LinkHost.Channel("throttle", true, Items.CLOCK);
   public static final LinkHost.Channel READY = new LinkHost.Channel("ready", false, Items.LIME_DYE);
   public static final LinkHost.Channel CHARGING = new LinkHost.Channel("charging", false, Items.YELLOW_DYE);
   public static final LinkHost.Channel RIFT_OPEN = new LinkHost.Channel("rift_open", false, Items.LIGHT_BLUE_DYE);
   public static final LinkHost.Channel CLOSING = new LinkHost.Channel("closing", false, Items.ORANGE_DYE);
   public static final LinkHost.Channel FAULT = new LinkHost.Channel("fault", false, Items.RED_DYE);
   /**
    * 3.3 (proposal 6): every machine with a FAULT channel has these two as well (added by RiftLinks, not in its own
    * list): HORN is on while the machine is at fault until SILENCE is pressed (a new fault sounds it again); the alarm
    * speakers listen to HORN. SILENCE stops the horn only: the alarm windows keep flashing until acknowledged.
    */
   public static final LinkHost.Channel HORN = new LinkHost.Channel("horn", false, Items.JUKEBOX);
   public static final LinkHost.Channel SILENCE = new LinkHost.Channel("silence", true, Items.WHITE_WOOL);
   public static final LinkHost.Channel BUBBLE = new LinkHost.Channel("bubble", false, Items.PURPLE_DYE);
   public static final LinkHost.Channel OVERLOAD = new LinkHost.Channel("overload", false, Items.BLAZE_POWDER);
   /**
    * 3.6.4 (owner: "no overload reset switch for spire in control rooms"): the Spire's overload override from a console.
    * OVERRIDE_ARM is a guarded switch, OVERRIDE a button: the guard lifted and the switch on, then RESET, two separate
    * actions, as the lever behind the Spire's panel is (the panel opened, then the lever pulled). Only in an overload.
    */
   public static final LinkHost.Channel OVERRIDE_ARM = new LinkHost.Channel("override_arm", true, Items.HEAVY_WEIGHTED_PRESSURE_PLATE);
   public static final LinkHost.Channel OVERRIDE = new LinkHost.Channel("override", true, Items.CRIMSON_BUTTON);
   public static final LinkHost.Channel CASCADE = new LinkHost.Channel("cascade", false, Items.MAGMA_CREAM);
   public static final LinkHost.Channel POWER_LOSS = new LinkHost.Channel("power_loss", false, Items.GLOWSTONE_DUST);
   public static final LinkHost.Channel LOCKOUT = new LinkHost.Channel("lockout", false, Items.CHAIN);
   public static final LinkHost.Channel BREAKER = new LinkHost.Channel("breaker", false, Items.IRON_BARS);
   public static final LinkHost.Channel BURNT = new LinkHost.Channel("burnt", false, Items.CHARCOAL);
   public static final LinkHost.Channel LIFT = new LinkHost.Channel("lift", false, Items.FEATHER);
   public static final LinkHost.Channel ENERGY = new LinkHost.Channel("energy", false, Items.REDSTONE);
   public static final LinkHost.Channel FIELD = new LinkHost.Channel("field", false, Items.COMPASS);
   public static final LinkHost.Channel STRAIN = new LinkHost.Channel("strain", false, Items.GUNPOWDER);
   /** 2.167: a Lights & Controls card reader tuned here: while one is, the worst action needs a swipe first. */
   public static final LinkHost.Channel CARD = new LinkHost.Channel("card", true, Items.NAME_TAG);
   public static final LinkHost.Channel LEVEL = new LinkHost.Channel("throttle_level", false, Items.REPEATER);
   public static final LinkHost.Channel STATE = new LinkHost.Channel("state", false, Items.COMPARATOR);
   public static final LinkHost.Channel INTERFERENCE = new LinkHost.Channel("interference", false, Items.AMETHYST_SHARD);
   public static final LinkHost.Channel ARM = new LinkHost.Channel("arm", true, Items.TRIAL_KEY);
   public static final LinkHost.Channel SEEK = new LinkHost.Channel("seek", true, Items.SPYGLASS);
   public static final LinkHost.Channel FIRE = new LinkHost.Channel("fire", true, Items.FIRE_CHARGE);
   public static final LinkHost.Channel ARMED = new LinkHost.Channel("armed", false, Items.REDSTONE_TORCH);
   public static final LinkHost.Channel LOCKED = new LinkHost.Channel("locked", false, Items.TARGET);
   public static final LinkHost.Channel COOLING = new LinkHost.Channel("cooling", false, Items.BLUE_ICE);
   public static final LinkHost.Channel LOCK_LEVEL = new LinkHost.Channel("sweep", false, Items.RECOVERY_COMPASS);
   // 2.108.1 Destabilizer overload controls: DRIVE knob (0..15 maps to notches 1..3), SAFETIES OFF guarded switch, VENT
   public static final LinkHost.Channel DRIVE = new LinkHost.Channel("drive", true, Items.PISTON);
   public static final LinkHost.Channel DISARM = new LinkHost.Channel("disarm", true, Items.SHEARS);
   public static final LinkHost.Channel VENT = new LinkHost.Channel("vent", true, Items.CAULDRON);
   // 2.109.1 trip channel bypasses (on = that channel bypassed)
   public static final LinkHost.Channel BYPASS_A = new LinkHost.Channel("bypass_a", true, Items.STRING);
   public static final LinkHost.Channel BYPASS_B = new LinkHost.Channel("bypass_b", true, Items.LEAD);
   // 2.110 start-up procedure
   public static final LinkHost.Channel CAPS = new LinkHost.Channel("caps", true, Items.COPPER_INGOT);
   public static final LinkHost.Channel IGNITE = new LinkHost.Channel("ignite", true, Items.FLINT_AND_STEEL);
   public static final LinkHost.Channel CAPS_FULL = new LinkHost.Channel("caps_full", false, Items.LIGHTNING_ROD);
   // 2.111 start-up procedures for the Generator (pumps, coil pre-charge) and the Spire (pylons, lens alignment)
   public static final LinkHost.Channel PUMPS = new LinkHost.Channel("pumps", true, Items.WATER_BUCKET);
   public static final LinkHost.Channel PRECHARGE = new LinkHost.Channel("precharge", true, Items.COPPER_BLOCK);
   public static final LinkHost.Channel COOLANT = new LinkHost.Channel("coolant", false, Items.ICE);
   public static final LinkHost.Channel PURGE = new LinkHost.Channel("purge", true, Items.POWDER_SNOW_BUCKET);
   public static final LinkHost.Channel PRIME = new LinkHost.Channel("prime", true, Items.ECHO_SHARD);
   public static final LinkHost.Channel PYLONS = new LinkHost.Channel("pylons", true, Items.END_ROD);
   public static final LinkHost.Channel IRIS = new LinkHost.Channel("iris", true, Items.IRON_TRAPDOOR);
   public static final LinkHost.Channel ALIGN = new LinkHost.Channel("align", true, Items.AMETHYST_SHARD);
   public static final LinkHost.Channel ALIGNED = new LinkHost.Channel("aligned", false, Items.ENDER_EYE);
   // 2.139: the core bay
   public static final LinkHost.Channel BAY = new LinkHost.Channel("bay", true, Items.STICKY_PISTON);
   public static final LinkHost.Channel CORE_SAFE_A = new LinkHost.Channel("core_safe_a", true, Items.SOUL_TORCH);
   public static final LinkHost.Channel CORE_SAFE_B = new LinkHost.Channel("core_safe_b", true, Items.SOUL_LANTERN);
   public static final LinkHost.Channel DETONATE = new LinkHost.Channel("detonate", true, Items.TNT);
   public static final LinkHost.Channel CORE = new LinkHost.Channel("core", false, Items.NETHER_STAR);
   // 2.140: SEND for the Courier Bay beside the Spire
   public static final LinkHost.Channel COURIER = new LinkHost.Channel("courier", true, Items.CHEST_MINECART);
   public static final LinkHost.Channel COURIER_NEXT = new LinkHost.Channel("courier_next", true, Items.COMPASS);
   public static final LinkHost.Channel COURIER_AUTO = new LinkHost.Channel("courier_auto", true, Items.REPEATER);
   public static final LinkHost.Channel COURIER_FLIGHT = new LinkHost.Channel("courier_flight", false, Items.FIREWORK_ROCKET);
   public static final LinkHost.Channel COURIER_INBOX = new LinkHost.Channel("courier_inbox", false, Items.CHEST);
   // 2.150: the launch tube's own sequence
   public static final LinkHost.Channel COURIER_POWER = new LinkHost.Channel("courier_power", true, Items.LEVER);
   public static final LinkHost.Channel COURIER_PREV = new LinkHost.Channel("courier_prev", true, Items.RECOVERY_COMPASS);
   public static final LinkHost.Channel COURIER_LOAD = new LinkHost.Channel("courier_load", true, Items.HOPPER);
   public static final LinkHost.Channel COURIER_CHARGE = new LinkHost.Channel("courier_charge", true, Items.COPPER_INGOT);
   public static final LinkHost.Channel COURIER_ARM = new LinkHost.Channel("courier_arm", true, Items.TRIAL_KEY);
   public static final LinkHost.Channel COURIER_CATCH = new LinkHost.Channel("courier_catch", true, Items.SLIME_BALL);
   public static final LinkHost.Channel COURIER_OVERRIDE = new LinkHost.Channel("courier_override", true, Items.TNT);
   public static final LinkHost.Channel COURIER_RESET = new LinkHost.Channel("courier_reset", true, Items.ANVIL);
   public static final LinkHost.Channel COURIER_ON = new LinkHost.Channel("courier_on", false, Items.GLOWSTONE_DUST);
   public static final LinkHost.Channel COURIER_ROUTE = new LinkHost.Channel("courier_route", false, Items.MAP);
   public static final LinkHost.Channel COURIER_LOADED = new LinkHost.Channel("courier_loaded", false, Items.BARREL);
   public static final LinkHost.Channel COURIER_LEVEL = new LinkHost.Channel("courier_level", false, Items.LIGHTNING_ROD);
   public static final LinkHost.Channel COURIER_ARMED = new LinkHost.Channel("courier_armed", false, Items.REDSTONE_TORCH);
   public static final LinkHost.Channel COURIER_INBOUND = new LinkHost.Channel("courier_inbound", false, Items.BELL);
   public static final List<LinkHost.Channel> COURIER_BAY = List.of(
      COURIER, COURIER_NEXT, COURIER_PREV, COURIER_AUTO, COURIER_POWER, COURIER_LOAD, COURIER_CHARGE, COURIER_ARM, COURIER_CATCH, COURIER_OVERRIDE, COURIER_RESET, ESTOP,
      READY, COURIER_FLIGHT, COURIER_INBOX, COURIER_ON, COURIER_ROUTE, COURIER_LOADED, COURIER_LEVEL, COURIER_ARMED, COURIER_INBOUND, FAULT, ENERGY
   );
   // 2.142: Chrono Loom
   // 2.153: the Ward Console
   public static final LinkHost.Channel WARD_MAINS = new LinkHost.Channel("ward_mains", true, Items.LEVER);
   public static final LinkHost.Channel WARD_LINK = new LinkHost.Channel("ward_link", true, Items.CHAIN);
   public static final LinkHost.Channel WARD_RIFTS = new LinkHost.Channel("ward_rifts", true, Items.ENDER_PEARL);
   public static final LinkHost.Channel WARD_TIME = new LinkHost.Channel("ward_time", true, Items.CLOCK);
   public static final LinkHost.Channel WARD_FIELDS = new LinkHost.Channel("ward_fields", true, Items.LODESTONE);
   public static final LinkHost.Channel WARD_INTRUDERS = new LinkHost.Channel("ward_intruders", true, Items.IRON_SWORD);
   public static final LinkHost.Channel WARD_STRENGTH = new LinkHost.Channel("ward_strength", true, Items.COMPARATOR);
   public static final LinkHost.Channel WARD_HOLD = new LinkHost.Channel("ward_hold", true, Items.TNT);
   public static final LinkHost.Channel WARD_RESET = new LinkHost.Channel("ward_reset", true, Items.ANVIL);
   public static final LinkHost.Channel WARD_ON = new LinkHost.Channel("ward_on", false, Items.GLOWSTONE_DUST);
   public static final LinkHost.Channel WARD_RING = new LinkHost.Channel("ward_ring", false, Items.LIME_DYE);
   public static final LinkHost.Channel WARD_LIVE = new LinkHost.Channel("ward_live", false, Items.SHIELD);
   public static final LinkHost.Channel WARD_LOAD = new LinkHost.Channel("ward_load", false, Items.LIGHTNING_ROD);
   public static final List<LinkHost.Channel> WARD = List.of(
      WARD_MAINS, WARD_LINK, WARD_RIFTS, WARD_TIME, WARD_FIELDS, WARD_INTRUDERS, WARD_STRENGTH, WARD_HOLD, WARD_RESET, ESTOP, WARD_ON, WARD_RING, WARD_LIVE, WARD_LOAD, FAULT, ENERGY
   );
   // 2.161: the Rift Gate. Every channel of one machine needs an item of its own (the item is half of its link frequency)
   public static final LinkHost.Channel GATE_POWER = new LinkHost.Channel("gate_power", true, Items.LEVER);
   public static final LinkHost.Channel GATE_LINK = new LinkHost.Channel("gate_link", true, Items.CHAIN);
   public static final LinkHost.Channel GATE_FIELD = new LinkHost.Channel("gate_field", true, Items.COMPARATOR);
   public static final LinkHost.Channel GATE_OPEN = new LinkHost.Channel("gate_open", true, Items.ENDER_EYE);
   public static final LinkHost.Channel GATE_SEAL = new LinkHost.Channel("gate_seal", true, Items.IRON_DOOR);
   public static final LinkHost.Channel GATE_PREV = new LinkHost.Channel("gate_prev", true, Items.RECOVERY_COMPASS);
   public static final LinkHost.Channel GATE_NEXT = new LinkHost.Channel("gate_next", true, Items.COMPASS);
   public static final LinkHost.Channel GATE_SAFETY = new LinkHost.Channel("gate_safety", true, Items.TNT);
   public static final LinkHost.Channel GATE_RESET = new LinkHost.Channel("gate_reset", true, Items.ANVIL);
   public static final LinkHost.Channel GATE_ON = new LinkHost.Channel("gate_on", false, Items.GLOWSTONE_DUST);
   public static final LinkHost.Channel GATE_LINKED = new LinkHost.Channel("gate_linked", false, Items.LIME_DYE);
   /** 2.167: on through the warning before a forced seal: a Smart Speaker tuned here sounds the alarm. */
   /** 2.169: the destination wheel: a value stepping round 1..15; each step it moves is one destination on or back. */
   public static final LinkHost.Channel GATE_DIAL = new LinkHost.Channel("gate_dial", true, Items.SPYGLASS);
   public static final LinkHost.Channel GATE_WARN = new LinkHost.Channel("gate_warn", false, Items.GOAT_HORN);
   public static final LinkHost.Channel GATE_MARK = new LinkHost.Channel("gate_mark", false, Items.AMETHYST_SHARD);
   public static final LinkHost.Channel GATE_PASS = new LinkHost.Channel("gate_pass", false, Items.LIGHT_BLUE_DYE);
   public static final LinkHost.Channel GATE_TRAFFIC = new LinkHost.Channel("gate_traffic", false, Items.MINECART);
   // 2.164: into the rift corridor, to see to a train stuck there
   public static final LinkHost.Channel GATE_LANE = new LinkHost.Channel("gate_lane", true, Items.POWERED_RAIL);
   // 2.165: trains: a line through the gate (TRACK), the gate opening itself for them (AUTO), a train waiting at it, a line through it
   public static final LinkHost.Channel GATE_TRACK = new LinkHost.Channel("gate_track", true, Items.RAIL);
   public static final LinkHost.Channel GATE_AUTO = new LinkHost.Channel("gate_auto", true, Items.DETECTOR_RAIL);
   public static final LinkHost.Channel GATE_HELD = new LinkHost.Channel("gate_held", false, Items.ACTIVATOR_RAIL);
   public static final LinkHost.Channel GATE_LINE = new LinkHost.Channel("gate_line", false, Items.CHEST_MINECART);
   public static final List<LinkHost.Channel> GATE = List.of(
      GATE_POWER, GATE_LINK, GATE_FIELD, GATE_OPEN, GATE_SEAL, GATE_PREV, GATE_NEXT, GATE_SAFETY, GATE_RESET, GATE_LANE, GATE_TRACK, GATE_AUTO, ESTOP, GATE_ON, GATE_LINKED, GATE_MARK, GATE_PASS, GATE_TRAFFIC, GATE_HELD, GATE_LINE, GATE_WARN, GATE_DIAL, FAULT, STRAIN, ENERGY, CARD
   );
   public static final LinkHost.Channel LOOM_SPIN = new LinkHost.Channel("loom_spin", true, Items.CLOCK);
   public static final LinkHost.Channel LOOM_WEAVE = new LinkHost.Channel("loom_weave", true, Items.STRING);
   public static final LinkHost.Channel LOOM_ENGAGE = new LinkHost.Channel("loom_engage", true, Items.TRIPWIRE_HOOK);
   public static final LinkHost.Channel LOOM_SAFETY = new LinkHost.Channel("loom_safety", true, Items.SHIELD);
   public static final LinkHost.Channel LOOM_MODE = new LinkHost.Channel("loom_mode", true, Items.COMPARATOR);
   public static final LinkHost.Channel LOOM_RANGE = new LinkHost.Channel("loom_range", true, Items.SPYGLASS);
   public static final LinkHost.Channel LOOM_WEAR = new LinkHost.Channel("loom_wear", false, Items.GLOWSTONE_DUST);
   public static final LinkHost.Channel LOOM_SPUN = new LinkHost.Channel("loom_spun", false, Items.MINECART);
   public static final LinkHost.Channel LOOM_HOLD = new LinkHost.Channel("loom_hold", false, Items.BEACON);
   public static final LinkHost.Channel LOOM_REST = new LinkHost.Channel("loom_rest", false, Items.WHITE_BED);
   public static final List<LinkHost.Channel> LOOM = List.of(
      LOOM_SPIN, LOOM_WEAVE, LOOM_ENGAGE, LOOM_SAFETY, LOOM_MODE, LOOM_RANGE, ESTOP, STRAIN, ENERGY, LOOM_WEAR, LOOM_SPUN, READY, LOOM_HOLD, LOOM_REST, FAULT
   );
   public static final List<LinkHost.Channel> GENERATOR = List.of(
      new LinkHost.Channel[]{
         OPEN, ESTOP, TRIP, PUMPS, PRECHARGE, BYPASS_A, READY, CHARGING, RIFT_OPEN, CLOSING, FAULT, BUBBLE, OVERLOAD, CASCADE, POWER_LOSS, LOCKOUT, BREAKER, ARMED, COOLANT, CAPS_FULL, ENERGY, FIELD, STATE, BAY, CORE_SAFE_A, CORE_SAFE_B, DETONATE, CORE, CARD
      }
   );
   public static final List<LinkHost.Channel> SPIRE = List.of(
      new LinkHost.Channel[]{
         COURIER, OPEN, ESTOP, TRIP, THROTTLE, PYLONS, PRIME, IRIS, ALIGN, ARM, ARMED, READY, CHARGING, RIFT_OPEN, CLOSING, FAULT, OVERLOAD, OVERRIDE_ARM, OVERRIDE, BURNT, BREAKER, LIFT, ALIGNED, CAPS_FULL, ENERGY, STRAIN, LEVEL, STATE
      }
   );
   public static final List<LinkHost.Channel> DESTABILIZER = List.of(
      new LinkHost.Channel[]{
         OPEN, ESTOP, CAPS, IGNITE, DRIVE, DISARM, VENT, BYPASS_A, BYPASS_B, READY, CAPS_FULL, CHARGING, BUBBLE, FAULT, POWER_LOSS, LOCKOUT, INTERFERENCE, ARMED, OVERLOAD, ENERGY, FIELD, STRAIN, STATE, CARD
      }
   );
   public static final List<LinkHost.Channel> LANCE = List.of(
      new LinkHost.Channel[]{ARM, SEEK, FIRE, PURGE, READY, ARMED, LOCKED, CHARGING, COOLING, FAULT, LOCK_LEVEL, ENERGY, CARD}
   );

   private RiftChannels() {
   }

   public static List<LinkHost.Channel> of(String var0) {
      return switch (var0) {
         case "spire" -> SPIRE;
         case "destabilizer" -> DESTABILIZER;
         case "lance" -> LANCE;
         case "courier" -> COURIER_BAY;
         case "loom" -> LOOM;
         case "ward" -> WARD;
         case "gate" -> GATE;
         default -> GENERATOR;
      };
   }

   public static int colour(Level var0, BlockPos var1) {
      long var2 = var1.asLong() * -7046029254386353131L ^ var0.dimension().location().hashCode() * -4417276706812531889L;
      var2 ^= var2 >>> 29;
      var2 *= -4658895280553007687L;
      var2 ^= var2 >>> 32;
      int var4 = (int)(var2 & 16777215L);
      return var4 == 0 ? 5909960 : var4;
   }

   public static ItemStack tunedShard(Level var0, BlockPos var1, String var2, int var3) {
      ItemStack var4 = new ItemStack((ItemLike)ModBlocks.RIFT_SHARD.get(), var3);
      tune(var4, var0, var1, var2);
      return var4;
   }

   public static void tune(ItemStack var0, Level var1, BlockPos var2, String var3) {
      var0.set(DataComponents.DYED_COLOR, new DyedItemColor(colour(var1, var2), false));
      CompoundTag var4 = new CompoundTag();
      var4.putLong("RiftMachine", var2.asLong());
      var4.putString("RiftDim", var1.dimension().location().toString());
      var4.putString("RiftKind", var3);
      var0.set(DataComponents.CUSTOM_DATA, CustomData.of(var4));
   }

   public static BlockPos tunedTo(ItemStack var0) {
      CustomData var1 = (CustomData)var0.get(DataComponents.CUSTOM_DATA);
      if (var1 == null) {
         return null;
      }

      CompoundTag var2 = var1.copyTag();
      return var2.contains("RiftMachine") ? BlockPos.of(var2.getLong("RiftMachine")) : null;
   }

   public static String kindOf(ItemStack var0) {
      CustomData var1 = (CustomData)var0.get(DataComponents.CUSTOM_DATA);
      return var1 == null ? "generator" : (var1.copyTag().getString("RiftKind").isEmpty() ? "generator" : var1.copyTag().getString("RiftKind"));
   }

   /**
    * 2.173: a setting with three notches (Loom MODE, Destabilizer DRIVE), as it arrives on its channel. A selector
    * (Create: Control Extras, or Create Controlling's rotary selector) sends its position, 0, 1 or 2; a knob or
    * redstone sends 0 to 15, read as before (under 5, under 11, the rest).
    */
   public static int notch3(int v) {
      return v <= 2 ? Math.max(0, v) : (v < 5 ? 0 : (v < 11 ? 1 : 2));
   }

   /** 2.173: the Rift Gate's five FIELD notches: a selector's position 0 to 4, or 5 to 15 read as before (4, 8, 11, 15). */
   public static int field5(int v) {
      return v <= 4 ? Math.max(0, v) : (v < 6 ? 1 : (v < 10 ? 2 : (v < 13 ? 3 : 4)));
   }

   public static int level(float var0) {
      return Math.max(0, Math.min(15, Math.round(var0 * 15.0F)));
   }
}
