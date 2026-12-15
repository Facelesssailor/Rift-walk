package com.riftwalk.registry;

import com.riftwalk.RiftWalkMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
   private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "riftwalk");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_ALARM = SOUNDS.register(
      "projector_alarm", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_alarm"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_CREAK = SOUNDS.register(
      "projector_creak", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_creak"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_ZAP = SOUNDS.register(
      "projector_zap", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_zap"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_SPINUP = SOUNDS.register(
      "projector_spinup", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_spinup"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_SPINDOWN = SOUNDS.register(
      "projector_spindown", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_spindown"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_IRIS = SOUNDS.register(
      "projector_iris", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_iris"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SPIRE_SPINUP = SOUNDS.register(
      "spire_spinup", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("spire_spinup"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SPIRE_CHARGE = SOUNDS.register(
      "spire_charge", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("spire_charge"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SPIRE_FIRE = SOUNDS.register(
      "spire_fire", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("spire_fire"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SPIRE_HUM = SOUNDS.register(
      "spire_hum", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("spire_hum"))
   );
   // 2.150: the Courier launch tube (tools/synth_courier_sounds.py)
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_HUM = SOUNDS.register(
      "courier_hum", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_hum"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_LOAD = SOUNDS.register(
      "courier_load", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_load"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_UNLOAD = SOUNDS.register(
      "courier_unload", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_unload"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_CHARGE = SOUNDS.register(
      "courier_charge", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_charge"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_HORN = SOUNDS.register(
      "courier_horn", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_horn"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_PETALS = SOUNDS.register(
      "courier_petals", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_petals"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_FIRE = SOUNDS.register(
      "courier_fire", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_fire"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_VENT = SOUNDS.register(
      "courier_vent", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_vent"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_BUZZER = SOUNDS.register(
      "courier_buzzer", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_buzzer"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_BELL = SOUNDS.register(
      "courier_bell", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_bell"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_CATCH = SOUNDS.register(
      "courier_catch", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_catch"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_CHIME = SOUNDS.register(
      "courier_chime", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_chime"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_MISFIRE = SOUNDS.register(
      "courier_misfire", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_misfire"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> COURIER_RESET = SOUNDS.register(
      "courier_reset", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("courier_reset"))
   );
   // 2.153: the Ward Pylon (tools/synth_ward_sounds.py)
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_HUM = SOUNDS.register(
      "ward_hum", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_hum"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_WAKE = SOUNDS.register(
      "ward_wake", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_wake"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_LINK = SOUNDS.register(
      "ward_link", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_link"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_READY = SOUNDS.register(
      "ward_ready", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_ready"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_LAYER = SOUNDS.register(
      "ward_layer", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_layer"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_WARN = SOUNDS.register(
      "ward_warn", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_warn"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_HIT = SOUNDS.register(
      "ward_hit", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_hit"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_ARC = SOUNDS.register(
      "ward_arc", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_arc"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_TRIP = SOUNDS.register(
      "ward_trip", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_trip"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_UNLINK = SOUNDS.register(
      "ward_unlink", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_unlink"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_BURN = SOUNDS.register(
      "ward_burn", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_burn"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> WARD_BUZZER = SOUNDS.register(
      "ward_buzzer", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("ward_buzzer"))
   );
   // 2.161: the Rift Gate (tools/synth_gate_sounds.py). gate_pump, gate_roll, gate_field and gate_drone are loops.
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_POWER_ON = reg("gate_power_on");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_POWER_OFF = reg("gate_power_off");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_PUMP = reg("gate_pump");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_ROLL = reg("gate_roll");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_SHOE = reg("gate_shoe");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LINKED = reg("gate_linked");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_UNLINK = reg("gate_unlink");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_FIELD = reg("gate_field");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_CHIME = reg("gate_chime");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_SEAM = reg("gate_seam");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_BILLOW = reg("gate_billow");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_DRONE = reg("gate_drone");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_CROSS = reg("gate_cross");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_BARRIER = reg("gate_barrier");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_ZIP = reg("gate_zip");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_VENT = reg("gate_vent");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_HORN = reg("gate_horn");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_BREAK = reg("gate_break");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_COOL = reg("gate_cool");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_RESET = reg("gate_reset");
   // 2.163: the gate revamp (emitter arms, beams, the tear, locking pins).
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_PIN = reg("gate_pin");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_UNFOLD = reg("gate_unfold");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_CHARGE = reg("gate_charge");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_BEAM = reg("gate_beam");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_RIP = reg("gate_rip");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_FOLD = reg("gate_fold");
   // 2.170: the supersized Rift Gate's own sounds (tools/synth_gate_sounds.py, the gate_large_* set): each of the gate's
   // sounds deeper and heavier and, where it is timed to a clip, as much longer as the supersized gate is slower
   // (RiftGateBlockEntity.SLOW). gate_large_pump, _roll, _field and _drone are loops. gate(sound, large) picks one.
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_POWER_ON = reg("gate_large_power_on");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_POWER_OFF = reg("gate_large_power_off");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_PUMP = reg("gate_large_pump");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_ROLL = reg("gate_large_roll");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_SHOE = reg("gate_large_shoe");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_LINKED = reg("gate_large_linked");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_UNLINK = reg("gate_large_unlink");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_FIELD = reg("gate_large_field");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_CHIME = reg("gate_large_chime");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_SEAM = reg("gate_large_seam");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_BILLOW = reg("gate_large_billow");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_DRONE = reg("gate_large_drone");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_CROSS = reg("gate_large_cross");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_BARRIER = reg("gate_large_barrier");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_ZIP = reg("gate_large_zip");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_VENT = reg("gate_large_vent");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_HORN = reg("gate_large_horn");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_BREAK = reg("gate_large_break");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_COOL = reg("gate_large_cool");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_RESET = reg("gate_large_reset");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_PIN = reg("gate_large_pin");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_UNFOLD = reg("gate_large_unfold");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_CHARGE = reg("gate_large_charge");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_BEAM = reg("gate_large_beam");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_RIP = reg("gate_large_rip");
   public static final DeferredHolder<SoundEvent, SoundEvent> GATE_LARGE_FOLD = reg("gate_large_fold");
   private static final java.util.Map<DeferredHolder<SoundEvent, SoundEvent>, DeferredHolder<SoundEvent, SoundEvent>> GATE_LARGE = java.util.Map.ofEntries(
      java.util.Map.entry(GATE_POWER_ON, GATE_LARGE_POWER_ON),
      java.util.Map.entry(GATE_POWER_OFF, GATE_LARGE_POWER_OFF),
      java.util.Map.entry(GATE_PUMP, GATE_LARGE_PUMP),
      java.util.Map.entry(GATE_ROLL, GATE_LARGE_ROLL),
      java.util.Map.entry(GATE_SHOE, GATE_LARGE_SHOE),
      java.util.Map.entry(GATE_LINKED, GATE_LARGE_LINKED),
      java.util.Map.entry(GATE_UNLINK, GATE_LARGE_UNLINK),
      java.util.Map.entry(GATE_FIELD, GATE_LARGE_FIELD),
      java.util.Map.entry(GATE_CHIME, GATE_LARGE_CHIME),
      java.util.Map.entry(GATE_SEAM, GATE_LARGE_SEAM),
      java.util.Map.entry(GATE_BILLOW, GATE_LARGE_BILLOW),
      java.util.Map.entry(GATE_DRONE, GATE_LARGE_DRONE),
      java.util.Map.entry(GATE_CROSS, GATE_LARGE_CROSS),
      java.util.Map.entry(GATE_BARRIER, GATE_LARGE_BARRIER),
      java.util.Map.entry(GATE_ZIP, GATE_LARGE_ZIP),
      java.util.Map.entry(GATE_VENT, GATE_LARGE_VENT),
      java.util.Map.entry(GATE_HORN, GATE_LARGE_HORN),
      java.util.Map.entry(GATE_BREAK, GATE_LARGE_BREAK),
      java.util.Map.entry(GATE_COOL, GATE_LARGE_COOL),
      java.util.Map.entry(GATE_RESET, GATE_LARGE_RESET),
      java.util.Map.entry(GATE_PIN, GATE_LARGE_PIN),
      java.util.Map.entry(GATE_UNFOLD, GATE_LARGE_UNFOLD),
      java.util.Map.entry(GATE_CHARGE, GATE_LARGE_CHARGE),
      java.util.Map.entry(GATE_BEAM, GATE_LARGE_BEAM),
      java.util.Map.entry(GATE_RIP, GATE_LARGE_RIP),
      java.util.Map.entry(GATE_FOLD, GATE_LARGE_FOLD)
   );

   /** 2.170: a gate sound for a gate of this size: the supersized gate's own (gate_large_*) where it has one. */
   public static SoundEvent gate(DeferredHolder<SoundEvent, SoundEvent> var0, boolean var1) {
      return (var1 ? GATE_LARGE.getOrDefault(var0, var0) : var0).get();
   }
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_HUM = SOUNDS.register(
      "loom_hum", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_hum"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_SPINDOWN = SOUNDS.register(
      "loom_spindown", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_spindown"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_WEAVE = SOUNDS.register(
      "loom_weave", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_weave"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_ENGAGE = SOUNDS.register(
      "loom_engage", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_engage"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_RELIEF = SOUNDS.register(
      "loom_relief", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_relief"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> LOOM_FAIL = SOUNDS.register(
      "loom_fail", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("loom_fail"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_HUM = SOUNDS.register(
      "destabilizer_hum", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_hum"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_CHARGE = SOUNDS.register(
      "destabilizer_charge", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_charge"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_IGNITE = SOUNDS.register(
      "destabilizer_ignite", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_ignite"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_POUR = SOUNDS.register(
      "destabilizer_pour", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_pour"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_CRACKLE = SOUNDS.register(
      "destabilizer_crackle", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_crackle"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> DESTABILIZER_SHUTDOWN = SOUNDS.register(
      "destabilizer_shutdown", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("destabilizer_shutdown"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SKY_TEAR = SOUNDS.register(
      "sky_tear", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("sky_tear"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SKY_RIFT_LOOP = SOUNDS.register(
      "sky_rift_loop", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("sky_rift_loop"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> SKY_RIFT_CLOSE = SOUNDS.register(
      "sky_rift_close", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("sky_rift_close"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_FIRE = SOUNDS.register(
      "projector_fire", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("projector_fire"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_OPEN = SOUNDS.register(
      "rift_open", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("rift_open"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_CLOSE = SOUNDS.register(
      "rift_close", () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id("rift_close"))
   );
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_STRAIN = reg("projector_strain");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_SURGE = reg("projector_surge");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_BREAKER = reg("projector_breaker");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_BREAKER_TRIP = reg("projector_breaker_trip");
   // 2.118: original start-up sounds (synthesised for the mod)
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_SPINUP_LONG = reg("projector_spinup_long");
   public static final DeferredHolder<SoundEvent, SoundEvent> STARTUP_PUMP = reg("startup_pump");
   public static final DeferredHolder<SoundEvent, SoundEvent> STARTUP_CHARGE = reg("startup_charge");
   public static final DeferredHolder<SoundEvent, SoundEvent> STARTUP_IRIS = reg("startup_iris");
   public static final DeferredHolder<SoundEvent, SoundEvent> STARTUP_LOCK = reg("startup_lock");
   public static final DeferredHolder<SoundEvent, SoundEvent> STARTUP_READY = reg("startup_ready");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_MELTDOWN = reg("projector_meltdown");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_COIL_BURST = reg("projector_coil_burst");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_PLASMA_LOOP = reg("projector_plasma_loop");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_PLASMA_IGNITE = reg("projector_plasma_ignite");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_PLASMA_COLLAPSE = reg("projector_plasma_collapse");
   public static final DeferredHolder<SoundEvent, SoundEvent> PROJECTOR_PLASMA_CHOKE = reg("projector_plasma_choke");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_TEAR = reg("rift_lance_tear");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_FIRE = reg("rift_lance_fire");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_CLOSE = reg("rift_lance_close");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_SEEK = reg("rift_lance_seek");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_LOCK = reg("rift_lance_lock");
   public static final DeferredHolder<SoundEvent, SoundEvent> RIFT_LANCE_KEY = reg("rift_lance_key");

   private ModSounds() {
   }

   private static DeferredHolder<SoundEvent, SoundEvent> reg(String var0) {
      return SOUNDS.register(var0, () -> SoundEvent.createVariableRangeEvent(RiftWalkMod.id(var0)));
   }

   public static void register(IEventBus var0) {
      SOUNDS.register(var0);
   }
}
