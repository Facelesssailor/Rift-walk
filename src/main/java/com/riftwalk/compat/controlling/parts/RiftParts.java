package com.riftwalk.compat.controlling.parts;

import com.riftwalk.RiftWalkMod;
import dev.mccastle91.createcontrolling.api.ConsoleApi;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PartSound;
import dev.mccastle91.createcontrolling.panel.element.ReceiverElement;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import net.minecraft.world.item.DyeColor;

/**
 * 2.169: Rift Walk's own console parts, added to Create Controlling through its public API (drawn the same way, with
 * the same helper, textures and light as its own parts, and offered in its Console Designer). Only loaded when
 * Create Controlling is installed.
 *
 * - riftwalk:destination_wheel  a ridged drum in a window showing where a gate leads; click left or right to turn it
 * - riftwalk:strain_dial        a gauge with a red band, and a thin tell-tale needle that keeps the highest reading
 * - riftwalk:rift_scope         a small screen with a wave that grows ragged as the reading rises
 * - riftwalk:arming_key         a brass key: turning it on needs a deliberate turn (sneak and click); any click turns it off
 * - riftwalk:mushroom_stop      a red mushroom head: hit it and it stays in; sneak and click to twist it out again
 * - riftwalk:breaker_handle     a T-handle pulled down for on, pushed up for off
 */
public final class RiftParts {
   public static PanelElementType<DestinationWheel> WHEEL;
   public static PanelElementType<StrainDial> DIAL;
   public static PanelElementType<RiftScope> SCOPE;
   public static PanelElementType<ArmingKey> KEY;
   public static PanelElementType<MushroomStop> MUSHROOM;
   public static PanelElementType<BreakerHandle> BREAKER;
   // 2.170: six more (owner: "make more controls")
   public static PanelElementType<KnifeSwitch> KNIFE;
   public static PanelElementType<Plunger> PLUNGER;
   public static PanelElementType<Selector> SELECTOR;
   public static PanelElementType<Telegraph> TELEGRAPH;
   public static PanelElementType<Beacon> BEACON;
   public static PanelElementType<DrumCounter> COUNTER;
   private static boolean done;

   private RiftParts() {
   }

   public static synchronized void register() {
      if (done) {
         return;
      }
      done = true;
      try {
         WHEEL = ConsoleApi.registerComponent("riftwalk:destination_wheel", DestinationWheel::new, 6.0F, 4.0F, 1.6F);
         DIAL = ConsoleApi.registerComponent("riftwalk:strain_dial", StrainDial::new, 6.0F, 5.0F, 0.9F);
         SCOPE = ConsoleApi.registerComponent("riftwalk:rift_scope", RiftScope::new, 6.0F, 5.0F, 0.9F);
         KEY = ConsoleApi.registerComponent("riftwalk:arming_key", ArmingKey::new, 3.0F, 3.0F, 2.2F);
         MUSHROOM = ConsoleApi.registerComponent("riftwalk:mushroom_stop", MushroomStop::new, 5.0F, 5.0F, 2.6F);
         BREAKER = ConsoleApi.registerComponent("riftwalk:breaker_handle", BreakerHandle::new, 3.0F, 5.0F, 2.4F);
         KNIFE = ConsoleApi.registerComponent("riftwalk:knife_switch", KnifeSwitch::new, 3.0F, 4.0F, 2.6F);
         PLUNGER = ConsoleApi.registerComponent("riftwalk:plunger", Plunger::new, 3.0F, 3.0F, 2.4F);
         SELECTOR = ConsoleApi.registerComponent("riftwalk:selector", Selector::new, 4.0F, 4.0F, 1.6F);
         TELEGRAPH = ConsoleApi.registerComponent("riftwalk:telegraph", Telegraph::new, 4.0F, 4.0F, 2.8F);
         BEACON = ConsoleApi.registerComponent("riftwalk:beacon", Beacon::new, 2.5F, 2.5F, 2.0F);
         COUNTER = ConsoleApi.registerComponent("riftwalk:drum_counter", DrumCounter::new, 6.0F, 2.0F, 0.9F);
         ConsoleApi.setCost(KNIFE, "minecraft:copper_ingot", 2, "create:iron_sheet", 1);
         ConsoleApi.setCost(PLUNGER, "create:iron_sheet", 1, "minecraft:red_dye", 1);
         ConsoleApi.setCost(SELECTOR, "create:brass_sheet", 1, "minecraft:black_dye", 1);
         ConsoleApi.setCost(TELEGRAPH, "create:brass_sheet", 2, "minecraft:bell", 1);
         ConsoleApi.setCost(BEACON, "minecraft:orange_stained_glass", 1, "create:iron_sheet", 1);
         ConsoleApi.setCost(COUNTER, "create:brass_sheet", 1, "create:cogwheel", 1);
         ConsoleApi.setCost(WHEEL, "create:brass_sheet", 1, "create:cogwheel", 1, "minecraft:glass_pane", 1);
         ConsoleApi.setCost(DIAL, "create:brass_sheet", 1, "minecraft:redstone", 1, "minecraft:glass_pane", 1);
         ConsoleApi.setCost(SCOPE, "create:brass_sheet", 1, "minecraft:amethyst_shard", 1, "minecraft:glass_pane", 1);
         ConsoleApi.setCost(KEY, "create:brass_nugget", 2, "minecraft:tripwire_hook", 1);
         ConsoleApi.setCost(MUSHROOM, "create:iron_sheet", 1, "minecraft:red_dye", 1, "minecraft:yellow_dye", 1);
         ConsoleApi.setCost(BREAKER, "create:iron_sheet", 1, "create:brass_nugget", 2);
         com.riftwalk.compat.controlling.PartsFlag.registered = true;
         RiftWalkMod.LOGGER.info("Rift Walk: added its console parts to Create Controlling");
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't add its console parts to Create Controlling; the machines use the add-on's own", t);
         WHEEL = null;
      }
   }

   public static boolean ready() {
      return WHEEL != null && DIAL != null && SCOPE != null && KEY != null && MUSHROOM != null && BREAKER != null && KNIFE != null && PLUNGER != null
         && SELECTOR != null && TELEGRAPH != null && BEACON != null && COUNTER != null;
   }

   /** The wheel: an analog value that steps round 1..15 (never 0), one step a click; the machine reads the steps. */
   public static class DestinationWheel extends AnalogElement {
      /** Client side, for the drum's turn: the value last drawn and when it changed. */
      public int drawnValue = -1;
      public long turnedAt;
      public int turnDir;

      public DestinationWheel(PanelElementType<? extends DestinationWheel> type) {
         super(type, DyeColor.WHITE);
         this.setValue(1);
      }

      @Override
      protected DyeColor defaultColor() {
         return DyeColor.WHITE;
      }

      @Override
      public boolean click(float localX, float localY, boolean sneaking) {
         return this.step(localX < this.width() / 2.0F ? -1 : 1);
      }

      @Override
      public boolean scroll(int delta) {
         return this.step(delta > 0 ? 1 : -1);
      }

      @Override
      public boolean takesSneakClicks() {
         return false;
      }

      public boolean step(int dir) {
         int v = this.value() <= 0 ? 1 : this.value();
         int next = v + dir;
         if (next > 15) {
            next = 1;
         } else if (next < 1) {
            next = 15;
         }
         boolean changed = this.setValue(next);
         if (changed) {
            this.sound(PartSound.detent(next));
         }
         return changed;
      }
   }

   /** The strain dial: a meter (0..15). The tell-tale needle is kept on the client from what it is shown. */
   public static class StrainDial extends ReceiverElement {
      // 2.173: Create Controlling 0.3.0's Invert option: it shows the opposite of its signal
      @Override
      public boolean invertible() {
         return true;
      }

      public float peak;
      public long peakAt;

      public StrainDial(PanelElementType<? extends StrainDial> type) {
         super(type);
      }
   }

   /** The rift scope: a meter (0..15) drawn as a moving wave. */
   public static class RiftScope extends ReceiverElement {
      // 2.173: Create Controlling 0.3.0's Invert option: it shows the opposite of its signal
      @Override
      public boolean invertible() {
         return true;
      }

      public RiftScope(PanelElementType<? extends RiftScope> type) {
         super(type);
      }
   }

   /** The arming key: a switch; on takes a deliberate turn (sneak and click), off any click. */
   public static class ArmingKey extends SwitchElement {
      public ArmingKey(PanelElementType<? extends ArmingKey> type) {
         super(type);
      }

      @Override
      public boolean takesSneakClicks() {
         return true;
      }

      @Override
      public boolean click(float localX, float localY, boolean sneaking) {
         if (!this.isOn() && !sneaking) {
            this.sound(PartSound.lid(false));
            return false;
         }
         return super.click(localX, localY, sneaking);
      }
   }

   /** The mushroom stop: hit, it stays in (on) until twisted out (sneak and click). */
   public static class MushroomStop extends SwitchElement {
      public MushroomStop(PanelElementType<? extends MushroomStop> type) {
         super(type);
      }

      @Override
      public boolean takesSneakClicks() {
         return true;
      }

      @Override
      public boolean click(float localX, float localY, boolean sneaking) {
         if (!this.isOn()) {
            this.setOn(true);
            this.sound(PartSound.button(true, true));
            return true;
         }
         if (sneaking) {
            this.setOn(false);
            this.sound(PartSound.button(false, true));
            return true;
         }
         return false;
      }
   }

   /** The breaker handle: a plain switch, drawn as a T-handle. */
   public static class BreakerHandle extends SwitchElement {
      public BreakerHandle(PanelElementType<? extends BreakerHandle> type) {
         super(type);
      }

      // 2.172 (owner: "it should be off, powered on. But right now, when it's off, the machine's powered on"): a
      // breaker is ON when it is closed and the power flows. It works a machine's TRIP channel, so ON sends nothing
      // and OFF sends the trip. A new one starts OFF, open, as a breaker fresh from the box should.
      @Override
      public int transmittedStrength() {
         return this.isOn() ? 0 : 15;
      }

      @Override
      public boolean operate(int strength) {
         return super.operate(strength > 0 ? 0 : 15);
      }

      // a breaker saved before 2.172 kept ON for tripped: read it the other way round once, so a running machine is
      // not tripped by the update (and a tripped one stays tripped)
      @Override
      protected void saveOptions(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider r) {
         super.saveOptions(tag, r);
         tag.putBoolean("OnIsClosed", true);
      }

      @Override
      protected void loadOptions(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider r) {
         super.loadOptions(tag, r);
         if (!tag.getBoolean("OnIsClosed")) {
            this.setOn(!this.isOn());
         }
      }
   }

   /** A knife switch: a copper blade on a hinge, thrown up into its jaws for on. */
   public static class KnifeSwitch extends SwitchElement {
      public KnifeSwitch(PanelElementType<? extends KnifeSwitch> type) {
         super(type);
      }
   }

   /** A plunger: pushed in, it sends a short pulse, then springs back out. */
   public static class Plunger extends dev.mccastle91.createcontrolling.panel.element.ButtonElement {
      public Plunger(PanelElementType<? extends Plunger> type) {
         super(type);
      }
   }

   /**
    * A rotary selector: a chunky pointer knob with three detents, at 0, 8 and 15, the three notches every machine
    * setting it works reads (Loom MODE, Destabilizer DRIVE: low under 5, middle to 10, high above). However it is
    * turned (dragged, scrolled, clicked or set by its machine) it lands on a detent, so what it sends is always one of
    * the three.
    */
   public static class Selector extends AnalogElement {
      public Selector(PanelElementType<? extends Selector> type) {
         super(type, DyeColor.BLACK);
      }

      @Override
      protected DyeColor defaultColor() {
         return DyeColor.BLACK;
      }

      public int[] stopsAt() {
         return new int[]{0, 8, 15};
      }

      public int positions() {
         return this.stopsAt().length;
      }

      /** The detent nearest a value (halfway goes up). */
      public int nearest(int v) {
         int[] s = this.stopsAt();
         int best = 0;
         for (int i = 1; i < s.length; i++) {
            if (Math.abs(s[i] - v) <= Math.abs(s[best] - v)) {
               best = i;
            }
         }
         return best;
      }

      public int position() {
         return this.nearest(this.value());
      }

      @Override
      public boolean turnTo(int requested) {
         return super.turnTo(this.stopsAt()[this.nearest(requested)]);
      }

      @Override
      public boolean click(float localX, float localY, boolean sneaking) {
         return this.notch(localX < this.width() / 2.0F ? -1 : 1);
      }

      @Override
      public boolean scroll(int delta) {
         return this.notch(delta > 0 ? 1 : -1);
      }

      @Override
      public boolean takesSneakClicks() {
         return false;
      }

      public boolean notch(int dir) {
         int[] s = this.stopsAt();
         int p = Math.max(0, Math.min(s.length - 1, this.position() + dir));
         return super.turnTo(s[p]);
      }

      @Override
      protected void loadOptions(net.minecraft.nbt.CompoundTag tag, net.minecraft.core.HolderLookup.Provider r) {
         super.loadOptions(tag, r);
         this.setValue(this.stopsAt()[this.nearest(this.value())]);
      }
   }

   /**
    * An engine-order telegraph: five orders round a dial (STOP, SLOW, HALF, FULL, MAX at 0, 4, 8, 11, 15, the Rift
    * Gate's five field settings), a handle swung to one; it always lands on an order.
    */
   public static class Telegraph extends Selector {
      public Telegraph(PanelElementType<? extends Telegraph> type) {
         super(type);
      }

      @Override
      public int[] stopsAt() {
         return new int[]{0, 4, 8, 11, 15};
      }
   }

   /** A rotating beacon: a reflector spinning in an amber dome while its signal is on. */
   public static class Beacon extends ReceiverElement {
      // 2.173: Create Controlling 0.3.0's Invert option: it shows the opposite of its signal
      @Override
      public boolean invertible() {
         return true;
      }

      public Beacon(PanelElementType<? extends Beacon> type) {
         super(type);
      }
   }

   /** A drum counter: number wheels rolling to the reading, as a percentage (0..15 shown as 0..100). */
   public static class DrumCounter extends ReceiverElement {
      // 2.173: Create Controlling 0.3.0's Invert option: it shows the opposite of its signal
      @Override
      public boolean invertible() {
         return true;
      }

      public DrumCounter(PanelElementType<? extends DrumCounter> type) {
         super(type);
      }
   }
}
