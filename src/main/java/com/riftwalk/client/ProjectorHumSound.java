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
import net.minecraft.world.phys.Vec3;

public class ProjectorHumSound extends AbstractTickableSoundInstance {
   private final RiftProjectorBlockEntity be;
   private float fade;
   private boolean ending;

   public ProjectorHumSound(RiftProjectorBlockEntity var1) {
      super((SoundEvent)ModSounds.PROJECTOR_PLASMA_LOOP.get(), SoundSource.BLOCKS, RandomSource.create());
      this.be = var1;
      this.looping = true;
      this.delay = 0;
      this.attenuation = Attenuation.LINEAR;
      Vec3 var2 = var1.local(0.0, 6.5, -0.15);
      this.x = var2.x;
      this.y = var2.y;
      this.z = var2.z;
      this.volume = 0.01F;
      this.pitch = 1.0F;
   }

   public static boolean wants(RiftProjectorBlockEntity var0) {
      if (var0.isRemoved() || var0.getLevel() == null) {
         return false;
      } else {
         return var0.isBreakerOpen()
            ? var0.getLevel().getGameTime() - var0.breakerPulledAt < 14L
            : var0.getState() != State.IDLE || var0.getLevel().getGameTime() - var0.lastRunning < 492L;
      }
   }

   public void tick() {
      if (!wants(this.be)) {
         this.ending = true;
      }

      this.fade = Mth.clamp(this.fade + (this.ending ? -0.08F : 0.1F), 0.0F, 1.0F);
      if (this.ending && this.fade <= 0.0F) {
         this.stop();
      } else {
         float var1 = (float)this.be.getLevel().getGameTime();
         float var2 = this.be.isOverloading() ? this.be.overloadSeverity() : 0.0F;
         float var3 = this.be.isBreakerOpen() ? var1 - (float)this.be.breakerPulledAt : -1.0F;
         ChamberPlasma.Params var4 = ChamberPlasma.timeline(
            this.be.getState(), this.be.getStateTicks(), var1 - (float)this.be.lastRunning, var1, var2 > 0.0F, var3
         );
         float var5 = Math.max(var4.pw * (1.0F + 0.5F * var4.pinch), 0.25F * var4.ember) + 0.6F * var4.flash;
         float var6 = var4.instab > 0.0F && ChamberPlasma.hash(Mth.floor(var1 * 1.3F), 11) < var4.instab * 0.35F ? 0.35F : 1.0F;
         this.volume = this.fade * Mth.clamp(var5 * var6, 0.0F, 1.0F);
         this.pitch = 0.72F
            + 0.3F * Mth.clamp(var4.heat, 0.0F, 1.0F)
            + 0.25F * var4.pinch
            - 0.08F * var2
            + (var2 > 0.0F ? 0.04F * Mth.sin(this.be.getStateTicks() * (0.3F + var2)) : 0.0F);
         this.pitch = Mth.clamp(this.pitch, 0.5F, 2.0F);
      }
   }

   public boolean canStartSilent() {
      return true;
   }

   public boolean isEnding() {
      return this.ending;
   }
}
