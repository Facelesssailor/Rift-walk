package com.riftwalk.client;

import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * The Rift Destabilizer's drone (2.104): fades in as it charges, swells as the field comes up and stays while it
 * holds. Its pitch climbs with the field's strength and dips for a moment whenever the machine jolts, so it never
 * sits quite still; it fades out as the field drops.
 */
public class DestabHumSound extends AbstractTickableSoundInstance {
   private final RiftDestabilizerBlockEntity be;
   private float fade;
   private boolean ending;

   public DestabHumSound(RiftDestabilizerBlockEntity be) {
      super(ModSounds.DESTABILIZER_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
      this.be = be;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      this.x = be.getBlockPos().getX() + 0.5;
      this.y = be.getBlockPos().getY() + 4.2;
      this.z = be.getBlockPos().getZ() + 0.5;
      this.volume = 0.01F;
      this.pitch = 0.6F;
   }

   public static boolean wants(RiftDestabilizerBlockEntity be) {
      return !be.isRemoved() && be.getLevel() != null && be.isFormed() && be.shownStrength(1.0F) > 0.01F;
   }

   @Override
   public void tick() {
      if (!wants(this.be)) {
         this.ending = true;
      }
      this.fade = Mth.clamp(this.fade + (this.ending ? -0.06F : 0.08F), 0.0F, 1.0F);
      if (this.ending && this.fade <= 0.0F) {
         this.stop();
         return;
      }
      float s = this.be.shownStrength(1.0F);
      float jolt = Mth.clamp(this.be.joltAmount(1.0F), 0.0F, 2.0F);
      this.volume = this.fade * Mth.clamp(0.15F + 0.85F * s, 0.0F, 1.0F) * (1.0F - 0.25F * Mth.clamp(jolt, 0.0F, 1.0F));
      float t = (float)this.be.getLevel().getGameTime();
      this.pitch = Mth.clamp(0.62F + 0.42F * s + 0.015F * Mth.sin(t * 0.09F) - 0.12F * Mth.clamp(jolt, 0.0F, 1.5F), 0.5F, 2.0F);
   }

   @Override
   public boolean canStartSilent() {
      return true;
   }

   public boolean isEnding() {
      return this.ending;
   }
}
