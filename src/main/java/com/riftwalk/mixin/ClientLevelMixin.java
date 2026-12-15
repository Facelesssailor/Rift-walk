package com.riftwalk.mixin;

import com.riftwalk.client.BubbleHaze;
import com.riftwalk.client.SkyRiftClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
   @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true, require = 0)
   private void riftwalk$nightThroughTheSkin(Vec3 var1, float var2, CallbackInfoReturnable<Vec3> var3) {
      float var4 = SkyRiftClient.dusk();
      if (var4 > 0.001F) {
         Vec3 var5 = (Vec3)var3.getReturnValue();
         var3.setReturnValue(new Vec3(var5.x + (0.07 - var5.x) * var4, var5.y + (0.03 - var5.y) * var4, var5.z + (0.16 - var5.z) * var4));
      }

      float var8 = SkyRiftClient.glow() * 0.85F;
      if (var8 > 0.001F) {
         Vec3 var6 = (Vec3)var3.getReturnValue();
         var3.setReturnValue(new Vec3(var6.x + (0.27 - var6.x) * var8, var6.y + (0.1 - var6.y) * var8, var6.z + (0.47 - var6.z) * var8));
      }

      float var9 = BubbleHaze.nightInside();
      if (!(var9 <= 0.001F)) {
         Vec3 var7 = (Vec3)var3.getReturnValue();
         var3.setReturnValue(new Vec3(var7.x + (0.05 - var7.x) * var9, var7.y + (0.03 - var7.y) * var9, var7.z + (0.13 - var7.z) * var9));
      }
   }

   @Inject(method = "getStarBrightness", at = @At("RETURN"), cancellable = true, require = 0)
   private void riftwalk$starsThroughTheSkin(float var1, CallbackInfoReturnable<Float> var2) {
      float var3 = Math.max(BubbleHaze.starsByDay(), SkyRiftClient.stars());
      if (var3 > var2.getReturnValueF()) {
         var2.setReturnValue(var3);
      }
   }

   @Inject(method = "getSkyDarken", at = @At("RETURN"), cancellable = true, require = 0)
   private void riftwalk$duskUnderTheRift(float var1, CallbackInfoReturnable<Float> var2) {
      float var3 = SkyRiftClient.dusk();
      if (!(var3 <= 0.001F)) {
         float var4 = var2.getReturnValueF();
         var2.setReturnValue(var4 + (Math.min(var4, 0.42F) - var4) * var3);
      }
   }

   @Inject(method = "getCloudColor", at = @At("RETURN"), cancellable = true, require = 0)
   private void riftwalk$violetClouds(float var1, CallbackInfoReturnable<Vec3> var2) {
      float var3 = SkyRiftClient.dusk();
      if (!(var3 <= 0.001F)) {
         Vec3 var4 = (Vec3)var2.getReturnValue();
         float var5 = var3 * 0.8F;
         var4 = new Vec3(var4.x + (0.38 - var4.x) * var5, var4.y + (0.22 - var4.y) * var5, var4.z + (0.55 - var4.z) * var5);
         float var6 = SkyRiftClient.glow() * 0.85F;
         if (var6 > 0.001F) {
            var4 = new Vec3(var4.x + (0.6 - var4.x) * var6, var4.y + (0.34 - var4.y) * var6, var4.z + (0.9 - var4.z) * var6);
         }

         var2.setReturnValue(var4);
      }
   }
}
