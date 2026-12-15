package com.riftwalk.mixin;

import com.riftwalk.client.TearClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Particle.class)
public abstract class ParticleMixin {
   @Shadow
   protected double x;
   @Shadow
   protected double y;
   @Shadow
   protected double z;
   @Shadow
   protected double xd;
   @Shadow
   protected double yd;
   @Shadow
   protected double zd;

   @Inject(method = "tick", at = @At("TAIL"), require = 0)
   private void riftwalk$tearWind(CallbackInfo var1) {
      Vec3 var2 = TearClient.wind(this.x, this.y, this.z);
      if (var2 != null) {
         this.xd = this.xd + var2.x;
         this.yd = this.yd + var2.y;
         this.zd = this.zd + var2.z;
      }
   }
}
