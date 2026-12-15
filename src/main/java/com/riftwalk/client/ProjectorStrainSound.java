package com.riftwalk.client;

import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import com.riftwalk.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public class ProjectorStrainSound extends AbstractTickableSoundInstance {
   private final RiftProjectorBlockEntity be;
   private float fade;
   private boolean ending;

   public ProjectorStrainSound(RiftProjectorBlockEntity var1) {
      super((SoundEvent)ModSounds.PROJECTOR_STRAIN.get(), SoundSource.BLOCKS, RandomSource.create());
      this.be = var1;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      this.x = var1.getBlockPos().getX() + 0.5;
      this.y = var1.getBlockPos().getY() + 5.5;
      this.z = var1.getBlockPos().getZ() + 0.5;
      this.volume = 0.01F;
      this.pitch = 0.8F;
   }

   public static boolean wants(RiftProjectorBlockEntity var0) {
      return !var0.isRemoved() && var0.isOverloading();
   }

   public void tick() {
      if (!this.be.isRemoved() && this.be.getState() != State.IDLE) {
         if (!wants(this.be)) {
            this.ending = true;
         }

         this.fade = Mth.clamp(this.fade + (this.ending ? -0.06F : 0.05F), 0.0F, 1.0F);
         if (this.ending && this.fade <= 0.0F) {
            this.stop();
         } else {
            float var1 = this.be.overloadSeverity();
            float var2 = 0.0F;
            int var3 = RiftProjectorBlockEntity.overloadLimitTicks();
            if (var3 > 0) {
               var2 = Mth.clamp(1.0F - (var3 - this.be.getOverloadTicks()) / 200.0F, 0.0F, 1.0F);
            }

            float var4 = var2 > 0.0F ? 0.05F * var2 * Mth.sin(this.be.getStateTicks() * (0.45F + 0.5F * var2)) : 0.0F;
            this.volume = this.fade * (0.3F + 0.55F * var1 + 0.15F * var2);
            this.pitch = 0.75F + 0.4F * var1 + 0.15F * var2 + var4;
            if (this.be.isCascade()) {
               this.pitch += 0.05F;
            }
         }
      } else {
         this.stop();
      }
   }

   public boolean canStartSilent() {
      return true;
   }

   public boolean isEnding() {
      return this.ending;
   }
}
