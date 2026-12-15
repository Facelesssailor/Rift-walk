package com.riftwalk.client;

import com.riftwalk.machine.WardPylonBlockEntity;
import com.riftwalk.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** 2.153: a Ward Pylon's hum: one loop per pylon that follows it (quiet when only awake, fuller in the ring, higher and harder with strength and load). */
public class WardHumSound extends AbstractTickableSoundInstance {
   private final WardPylonBlockEntity be;
   private float fade;
   private boolean ending;
   private int ticks;

   public WardHumSound(WardPylonBlockEntity be) {
      super(ModSounds.WARD_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
      this.be = be;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      this.x = be.getBlockPos().getX() + 0.5;
      this.y = be.getBlockPos().getY() + 4.0;
      this.z = be.getBlockPos().getZ() + 0.5;
      this.volume = 0.01F;
      this.pitch = 0.9F;
   }

   public static boolean wants(WardPylonBlockEntity be) {
      int m = be.mode();
      return !be.isRemoved() && be.getLevel() != null && (m == WardPylonBlockEntity.AWAKE || m == WardPylonBlockEntity.IN);
   }

   @Override
   public void tick() {
      this.ticks++;
      if (!wants(this.be)) {
         this.ending = true;
      }
      this.fade = Mth.clamp(this.fade + (this.ending ? -0.05F : 0.05F), 0.0F, 1.0F);
      if (this.ending && this.fade <= 0.0F) {
         this.stop();
         return;
      }
      boolean in = this.be.mode() == WardPylonBlockEntity.IN;
      float load = Mth.clamp(this.be.load(), 0.0F, 1.3F);
      this.volume = this.fade * (in ? 0.45F + 0.3F * load : 0.2F);
      this.pitch = Mth.clamp(0.9F + (in ? 0.05F * (this.be.strength() - 1) + 0.3F * load : 0.0F), 0.5F, 2.0F);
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

   public net.minecraft.core.BlockPos at() {
      return this.be.getBlockPos();
   }

   /** It has ticked at least once (the sound engine does not call a sound active until it has taken it up). */
   public boolean started() {
      return this.ticks > 5;
   }
}
