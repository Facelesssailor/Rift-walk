package com.riftwalk.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.riftwalk.client.SkyRiftClient;
import com.riftwalk.client.TearClient;
import com.riftwalk.machine.Bubbles;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
   @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true, require = 0)
   private void riftwalk$tearPartsTheClouds(PoseStack var1, Matrix4f var2, Matrix4f var3, float var4, double var5, double var7, double var9, CallbackInfo var11) {
      if (SkyRiftClient.partsClouds()) {
         var11.cancel();
      }
   }

   @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true, require = 0)
   private void riftwalk$rainRisesUnderTheTear(CallbackInfo var1) {
      if (TearClient.hideRain()) {
         var1.cancel();
      }
   }

   @Inject(method = "tickRain", at = @At("HEAD"), cancellable = true, require = 0)
   private void riftwalk$noSplashesUnderTheTear(CallbackInfo var1) {
      if (TearClient.hideRain()) {
         var1.cancel();
      }
   }

   @Redirect(
      method = "renderSnowAndRain",
      require = 0,
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I")
   )
   private int riftwalk$rainStopsAtSkin(Level var1, Types var2, int var3, int var4) {
      int var5 = var1.getHeight(var2, var3, var4);
      double var6 = Bubbles.skinTop(var1, var3 + 0.5, var4 + 0.5);
      return Double.isNaN(var6) ? var5 : Math.max(var5, Mth.ceil(var6));
   }

   @Redirect(
      method = "tickRain",
      require = 0,
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/LevelReader;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"
      )
   )
   private BlockPos riftwalk$splashOnSkin(LevelReader var1, Types var2, BlockPos var3) {
      BlockPos var4 = var1.getHeightmapPos(var2, var3);
      if (!(var1 instanceof Level var5)) {
         return var4;
      } else {
         double var6 = Bubbles.skinTop(var5, var3.getX() + 0.5, var3.getZ() + 0.5);
         return !Double.isNaN(var6) && !(var6 <= var4.getY()) ? new BlockPos(var4.getX(), Mth.ceil(var6), var4.getZ()) : var4;
      }
   }
}
