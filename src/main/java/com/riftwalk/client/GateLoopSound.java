package com.riftwalk.client;

import com.riftwalk.machine.RiftGateBlockEntity;
import com.riftwalk.machine.RiftGateBlockEntity.State;
import com.riftwalk.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * 2.161: the Rift Gate's four continuous sounds, each one loop that follows the gate (the pattern of WardHumSound):
 * the coolant pumps while it is powered, the index ring rolling while a link is made or released, the field's hum
 * (its pitch rises with the knob) and the open membrane's drone. Each fades itself out when the gate no longer
 * wants it, and removes itself.
 */
public class GateLoopSound extends AbstractTickableSoundInstance {
   public static final int PUMP = 0, ROLL = 1, FIELD = 2, DRONE = 3, KINDS = 4;
   private final RiftGateBlockEntity be;
   private final int kind;
   private float fade;
   private boolean ending;
   private int ticks;

   /** 2.170: the supersized gate's loops are its own (gate_large_*: deeper, slower). */
   private static SoundEvent event(RiftGateBlockEntity be, int kind) {
      return ModSounds.gate(switch (kind) {
         case PUMP -> ModSounds.GATE_PUMP;
         case ROLL -> ModSounds.GATE_ROLL;
         case FIELD -> ModSounds.GATE_FIELD;
         default -> ModSounds.GATE_DRONE;
      }, be.shape().large);
   }

   public GateLoopSound(RiftGateBlockEntity be, int kind) {
      super(event(be, kind), SoundSource.BLOCKS, RandomSource.create());
      this.be = be;
      this.kind = kind;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      this.x = be.getBlockPos().getX() + 0.5;
      this.y = be.getBlockPos().getY() + 5.0;
      this.z = be.getBlockPos().getZ() + 0.5;
      this.volume = 0.01F;
      this.pitch = 1.0F;
   }

   /** How much of this sound the gate has now: 0 is none. */
   public static float level(RiftGateBlockEntity be, int kind) {
      if (be.isRemoved() || be.getLevel() == null || !be.formed()) {
         return 0.0F;
      }
      State st = be.state();
      return switch (kind) {
         case PUMP -> be.pumpRate;
         // the ring rolls while the link is being made or released, and back to its mark while a wreck recovers
         // (review C5) as loud as the ring is turning: silent through its three stops, where only the shoes are heard.
         // Nothing while a wreck recovers: the reset sound carries that roll itself
         case ROLL -> st == State.LINKING || st == State.UNLINKING ? rolling(be) : 0.0F;
         case FIELD -> st == State.BROKEN ? 0.0F : Mth.clamp(be.fieldC / RiftGateBlockEntity.MARK, 0.0F, 1.4F);
         default -> st == State.OPENING || st == State.OPEN || st == State.EASING || st == State.SEALING || st == State.WARNING
            ? Mth.clamp((be.open(0.0F) - 178.0F) / 36.0F, 0.0F, 1.0F) : 0.0F;      // 2.163: it comes with the sheet (the open clip's flood, frames 178 to 214) and drains with it
      };
   }

   /** How fast the index ring is turning now, 0 to 1, from the link clip's own turn curve. */
   private static float rolling(RiftGateBlockEntity be) {
      // 2.163: the clip's curve if it is the contract's length, otherwise the sheet's own (RiftGateRenderer.turn)
      Clips.Clip c = RiftGateRenderer.clip(be, "link", RiftGateBlockEntity.T_LINK);
      float f = be.link(0.0F), t = RiftGateBlockEntity.T_LINK;
      float d = Math.abs(RiftGateRenderer.turn(c, Math.min(t, f + 1.0F)) - RiftGateRenderer.turn(c, Math.max(0.0F, f - 1.0F)));
      // two frames of the fastest stretch (0.7 of a turn over 52 frames) is about 0.04. 2.170: the supersized gate's
      // clip coasts past each stop and back, which is heard as the roll dying away rather than stopping dead
      return Mth.clamp(d / 0.03F, 0.0F, 1.0F);
   }

   @Override
   public void tick() {
      this.ticks++;
      float lv = level(this.be, this.kind);
      if (lv <= 0.01F) {
         this.ending = true;
      }
      this.fade = Mth.clamp(this.fade + (this.ending ? -0.07F : 0.07F), 0.0F, 1.0F);
      if (this.ending && this.fade <= 0.0F) {
         this.stop();
         return;
      }
      float strain = Mth.clamp(this.be.strainC, 0.0F, 1.0F);
      // 3.3: the hum scaled by the config's gateVolume too
      float g = com.riftwalk.RiftConfig.gateVolume();
      switch (this.kind) {
         case PUMP -> {
            this.volume = g * this.fade * 0.35F * Mth.clamp(lv, 0.0F, 1.0F);
            this.pitch = 0.6F + 0.4F * Mth.clamp(lv, 0.0F, 1.0F);
         }
         case ROLL -> {
            this.volume = g * this.fade * 0.7F * lv;
            this.pitch = 1.0F;
         }
         case FIELD -> {
            this.volume = g * this.fade * (0.15F + 0.25F * Math.min(1.0F, lv));
            this.pitch = Mth.clamp(0.7F + 0.3F * lv, 0.5F, 2.0F);
         }
         default -> {
            // steady and airy; it roughens (a slow waver, deeper) as the strain comes up to the limit
            this.volume = g * this.fade * (0.3F + 0.3F * lv);
            this.pitch = Mth.clamp(0.8F + 0.2F * lv - 0.12F * strain * (0.5F + 0.5F * Mth.sin(this.ticks * 0.35F)), 0.5F, 2.0F);
         }
      }
   }

   @Override
   public boolean canStartSilent() {
      return true;
   }

   public boolean isEnding() {
      return this.ending;
   }

   public void fadeOut() {
      this.ending = true;
   }

   public BlockPos at() {
      return this.be.getBlockPos();
   }

   /** It has ticked a few times (the sound engine does not call a sound active until it has taken it up). */
   public boolean started() {
      return this.ticks > 5;
   }
}
