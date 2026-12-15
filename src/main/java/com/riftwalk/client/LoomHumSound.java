package com.riftwalk.client;

import com.riftwalk.machine.RiftLoomBlockEntity;
import com.riftwalk.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * 2.151: the Chrono Loom's hum, as one continuous loop that follows the rings: it comes up with the spin, rises a
 * little when the field is out, and winds down in pitch and loudness as the rings run down. (It was a four-second
 * sound the server sent every four seconds to whoever was within 25 blocks at that moment, so it kept cutting off.)
 */
public class LoomHumSound extends AbstractTickableSoundInstance {
   private final RiftLoomBlockEntity be;
   private float fade;
   private boolean ending;

   public LoomHumSound(RiftLoomBlockEntity be) {
      super(ModSounds.LOOM_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
      this.be = be;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      this.x = be.getBlockPos().getX() + 0.5;
      this.y = be.getBlockPos().getY() + 8.0;
      this.z = be.getBlockPos().getZ() + 0.5;
      this.volume = 0.01F;
      this.pitch = 0.6F;
   }

   public static boolean wants(RiftLoomBlockEntity be) {
      return !be.isRemoved() && be.getLevel() != null && be.isFormed() && be.spinNow > 0.01F;
   }

   @Override
   public void tick() {
      if (!wants(this.be)) {
         this.ending = true;
      }
      this.fade = Mth.clamp(this.fade + (this.ending ? -0.08F : 0.1F), 0.0F, 1.0F);
      if (this.ending && this.fade <= 0.0F) {
         this.stop();
         return;
      }
      float s = Mth.clamp(this.be.spinNow, 0.0F, 1.0F), e = Mth.clamp(this.be.engageNow, 0.0F, 1.0F);
      this.volume = this.fade * Mth.clamp(0.1F + 0.9F * s, 0.0F, 1.0F) * (0.8F + 0.2F * e);
      this.pitch = Mth.clamp(0.55F + 0.45F * s + 0.12F * e, 0.5F, 2.0F);
   }

   @Override
   public boolean canStartSilent() {
      return true;
   }

   public boolean isEnding() {
      return this.ending;
   }
}
