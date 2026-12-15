package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.machine.RiftPanelBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class PanelDraw {
   private static final float WU = 0.875F;
   private static final float WV = 0.3125F;
   static final int FULL = 15728880;

   private PanelDraw() {
   }

   static void toFace(PoseStack var0, BlockState var1, int var2) {
      Direction var3 = (Direction)var1.getValue(RiftPanelBlock.FACING);
      var0.translate(0.5, 0.5, 0.5);
      var0.mulPose(Axis.YP.rotationDegrees(180.0F - var3.toYRot()));
      var0.mulPose(Axis.YP.rotationDegrees(180.0F));
      var0.translate(0.0, 0.0, -0.5 + var2 / 16.0F + 0.002F);
   }

   static VertexConsumer buf(MultiBufferSource var0) {
      return var0.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS));
   }

   static void rect(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, int var7, int var8) {
      var1.addVertex(var0, var2, var3, var6).setColor(var7).setUv(0.875F, 0.3125F).setOverlay(var8).setLight(15728880).setNormal(var0, 0.0F, 0.0F, 1.0F);
      var1.addVertex(var0, var4, var3, var6).setColor(var7).setUv(0.875F, 0.3125F).setOverlay(var8).setLight(15728880).setNormal(var0, 0.0F, 0.0F, 1.0F);
      var1.addVertex(var0, var4, var5, var6).setColor(var7).setUv(0.875F, 0.3125F).setOverlay(var8).setLight(15728880).setNormal(var0, 0.0F, 0.0F, 1.0F);
      var1.addVertex(var0, var2, var5, var6).setColor(var7).setUv(0.875F, 0.3125F).setOverlay(var8).setLight(15728880).setNormal(var0, 0.0F, 0.0F, 1.0F);
   }

   static void line(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8, int var9) {
      float var10 = var4 - var2;
      float var11 = var5 - var3;
      float var12 = (float)Math.sqrt(var10 * var10 + var11 * var11);
      if (!(var12 < 1.0E-5F)) {
         float var13 = -var11 / var12 * var6 / 2.0F;
         float var14 = var10 / var12 * var6 / 2.0F;
         var1.addVertex(var0, var2 - var13, var3 - var14, var7)
            .setColor(var8)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var9)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var4 - var13, var5 - var14, var7)
            .setColor(var8)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var9)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var4 + var13, var5 + var14, var7)
            .setColor(var8)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var9)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var2 + var13, var3 + var14, var7)
            .setColor(var8)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var9)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
      }
   }

   static void arc(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, int var7, int var8) {
      int var9 = Math.max(2, (int)(Math.abs(var3 - var2) * 12.0F));

      for (int var10 = 0; var10 < var9; var10++) {
         float var11 = var2 + (var3 - var2) * var10 / var9;
         float var12 = var2 + (var3 - var2) * (var10 + 1) / var9;
         float var13 = (float)Math.sin(var11);
         float var14 = (float)Math.cos(var11);
         float var15 = (float)Math.sin(var12);
         float var16 = (float)Math.cos(var12);
         var1.addVertex(var0, var13 * var4, var14 * var4, var6)
            .setColor(var7)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var8)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var15 * var4, var16 * var4, var6)
            .setColor(var7)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var8)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var15 * var5, var16 * var5, var6)
            .setColor(var7)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var8)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
         var1.addVertex(var0, var13 * var5, var14 * var5, var6)
            .setColor(var7)
            .setUv(0.875F, 0.3125F)
            .setOverlay(var8)
            .setLight(15728880)
            .setNormal(var0, 0.0F, 0.0F, 1.0F);
      }
   }
}
