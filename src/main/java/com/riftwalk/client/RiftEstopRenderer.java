package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.machine.RiftEstopBlockEntity;
import com.riftwalk.machine.RiftPanelBlock;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class RiftEstopRenderer implements BlockEntityRenderer<RiftEstopBlockEntity> {
   private static final float HEAD_Y = 13.0F;
   private static final float HEAD_Z = 15.0F;
   private static final float HEAD_TILT = -22.5F;
   private final Font font;
   private static final float WU = 0.875F;
   private static final float WV = 0.625F;

   public RiftEstopRenderer(Context var1) {
      this.font = var1.getFont();
   }

   public void render(RiftEstopBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (var1.getLevel() != null) {
         float var7 = (float)var1.getLevel().getGameTime() + var2;
         float var8 = ((float)var1.getLockUntil() - var7) / 20.0F;
         boolean var9 = var8 > 0.0F;

         float var10 = switch ((Direction)var1.getBlockState().getValue(RiftPanelBlock.FACING)) {
            case EAST -> 90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
         };
         var3.pushPose();
         var3.translate(0.5, 0.0, 0.5);
         var3.mulPose(Axis.YP.rotationDegrees(-var10));
         var3.translate(-0.5, 0.0, -0.5);
         var3.scale(0.0625F, 0.0625F, 0.0625F);
         VertexConsumer var11 = PanelDraw.buf(var4);
         boolean var12 = var1.isLive();
         Pose var13 = var3.last();
         int var14 = var12 && !var9 ? -10819841 : (var9 ? -8771040 : -15454150);
         int var15 = !var12 && !var9 ? var5 : 15728880;
         box(var13, var11, 2.9F, 2.0F, 3.6F, 3.3F, 12.4F, 3.95F, var14, var15, var6);
         box(var13, var11, 12.7F, 2.0F, 3.6F, 13.1F, 12.4F, 3.95F, var14, var15, var6);
         var3.translate(8.0F, 13.0F, 15.0F);
         var3.mulPose(Axis.XP.rotationDegrees(-22.5F));
         var3.translate(-8.0F, -13.0F, -15.0F);
         Pose var16 = var3.last();
         float var17 = var7 - (float)var1.getPressedAt();
         float var18 = var17 >= 0.0F && var17 < 10.0F ? 0.8F * (var17 < 2.0F ? var17 / 2.0F : 1.0F - (var17 - 2.0F) / 8.0F) : 0.0F;
         box(var16, var11, 5.2F, 17.08F, 5.7F, 10.8F, 17.75F, 11.3F, -14802908, var5, var6);
         box(var16, var11, 4.6F, 17.75F - var18, 5.1F, 11.4F, 19.4F - var18, 11.9F, -2612196, var5, var6);
         box(var16, var11, 5.3F, 19.4F - var18, 5.8F, 10.7F, 19.56F - var18, 11.2F, -42424, var5, var6);
         float var19 = 0.5F + 0.5F * Mth.sin(var7 * 0.6F);
         boolean var20 = var9 || var12;
         int var21 = var9 ? 0xFF000000 | (int)(150.0F + 105.0F * var19) << 16 | (int)(20.0F + 40.0F * var19) << 8 | 16 : (var12 ? -11865990 : -14801888);
         box(var16, var11, 12.85F, 17.3F, 13.25F, 14.15F, 19.0F, 14.5F, var21, var20 ? 15728880 : var5, var6);
         if (var20) {
            float var22 = var9 ? 0.25F + 0.35F * var19 : 0.22F;
            float var23 = var9 ? 1.0F : 0.3F;
            float var24 = var9 ? 0.2F : 1.0F;
            float var25 = var9 ? 0.15F : 0.5F;
            Matrix4f var26 = var3.last().pose();
            VertexConsumer var27 = LateGlow.glow();
            float var28 = 13.5F;
            float var29 = 18.15F;
            float var30 = 13.85F;
            float var31 = 2.6F;

            for (int var32 = -1; var32 <= 1; var32 += 2) {
               halo(
                  var26,
                  var27,
                  var28,
                  var29 - var31,
                  var30,
                  var28 + var32 * var31,
                  var29 - var31,
                  var30,
                  var28 + var32 * var31,
                  var29 + var31,
                  var30,
                  var28,
                  var29 + var31,
                  var30,
                  var23,
                  var24,
                  var25,
                  var22
               );
               halo(
                  var26,
                  var27,
                  var28,
                  var29 - var31,
                  var30,
                  var28,
                  var29 - var31,
                  var30 + var32 * var31,
                  var28,
                  var29 + var31,
                  var30 + var32 * var31,
                  var28,
                  var29 + var31,
                  var30,
                  var23,
                  var24,
                  var25,
                  var22
               );
            }
         }

         var3.pushPose();
         var3.translate(8.0F, 17.17F, 3.45F);
         var3.mulPose(Axis.YP.rotationDegrees(180.0F));
         var3.mulPose(Axis.XP.rotationDegrees(-90.0F));
         var3.scale(0.1F, -0.1F, 0.1F);
         String var33 = var9
            ? Component.translatable("ui.riftwalk.estop.readout_locked").getString() + " " + (int)Math.ceil(var8)
            : Component.translatable("ui.riftwalk.estop.readout").getString();
         int var34 = var9 ? ((int)(var7 / 6.0F) % 2 == 0 ? -50646 : -20320) : (var12 ? -21468 : -10864112);
         this.text(var3, var4, var33, -this.font.width(var33) / 2.0F, -4.5F, var34);
         var3.popPose();
         var3.popPose();
      }
   }

   private static void halo(
      Matrix4f var0,
      VertexConsumer var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      float var13,
      float var14,
      float var15,
      float var16,
      float var17
   ) {
      var1.addVertex(var0, var2, var3, var4).setColor(var14, var15, var16, var17);
      var1.addVertex(var0, var5, var6, var7).setColor(var14, var15, var16, 0.0F);
      var1.addVertex(var0, var8, var9, var10).setColor(var14, var15, var16, 0.0F);
      var1.addVertex(var0, var11, var12, var13).setColor(var14, var15, var16, var17);
      var1.addVertex(var0, var11, var12, var13).setColor(var14, var15, var16, var17);
      var1.addVertex(var0, var8, var9, var10).setColor(var14, var15, var16, 0.0F);
      var1.addVertex(var0, var5, var6, var7).setColor(var14, var15, var16, 0.0F);
      var1.addVertex(var0, var2, var3, var4).setColor(var14, var15, var16, var17);
   }

   private void text(PoseStack var1, MultiBufferSource var2, String var3, float var4, float var5, int var6) {
      this.font.drawInBatch(var3, var4, var5, var6, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880);
   }

   private static void box(
      Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, float var7, int var8, int var9, int var10
   ) {
      int var11 = var8;
      int var12 = shade(var8, 0.82F);
      int var13 = shade(var8, 0.68F);
      int var14 = shade(var8, 0.5F);
      quad(var0, var1, var2, var6, var4, var2, var6, var7, var5, var6, var7, var5, var6, var4, 0.0F, 1.0F, 0.0F, var11, var9, var10);
      quad(var0, var1, var2, var3, var7, var2, var3, var4, var5, var3, var4, var5, var3, var7, 0.0F, -1.0F, 0.0F, var14, var9, var10);
      quad(var0, var1, var2, var3, var4, var2, var6, var4, var5, var6, var4, var5, var3, var4, 0.0F, 0.0F, -1.0F, var12, var9, var10);
      quad(var0, var1, var5, var3, var7, var5, var6, var7, var2, var6, var7, var2, var3, var7, 0.0F, 0.0F, 1.0F, var12, var9, var10);
      quad(var0, var1, var2, var3, var7, var2, var6, var7, var2, var6, var4, var2, var3, var4, -1.0F, 0.0F, 0.0F, var13, var9, var10);
      quad(var0, var1, var5, var3, var4, var5, var6, var4, var5, var6, var7, var5, var3, var7, 1.0F, 0.0F, 0.0F, var13, var9, var10);
   }

   private static int shade(int var0, float var1) {
      int var2 = var0 >>> 24;
      int var3 = (int)((var0 >> 16 & 0xFF) * var1);
      int var4 = (int)((var0 >> 8 & 0xFF) * var1);
      int var5 = (int)((var0 & 0xFF) * var1);
      return var2 << 24 | var3 << 16 | var4 << 8 | var5;
   }

   private static void quad(
      Pose var0,
      VertexConsumer var1,
      float var2,
      float var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      float var13,
      float var14,
      float var15,
      float var16,
      int var17,
      int var18,
      int var19
   ) {
      var1.addVertex(var0, var2, var3, var4).setColor(var17).setUv(0.875F, 0.625F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var5, var6, var7).setColor(var17).setUv(0.875F, 0.625F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var8, var9, var10).setColor(var17).setUv(0.875F, 0.625F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var11, var12, var13).setColor(var17).setUv(0.875F, 0.625F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
   }
}
