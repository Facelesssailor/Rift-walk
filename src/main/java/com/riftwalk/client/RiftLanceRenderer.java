package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.machine.RiftLanceBlock;
import com.riftwalk.machine.RiftLanceBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class RiftLanceRenderer implements BlockEntityRenderer<RiftLanceBlockEntity> {
   private static final float DESK_PIVOT_Y = 11.0F;
   private static final float DESK_PIVOT_Z = 0.5F;
   private static final float DESK_TILT = -22.5F;
   private static final int BRASS = -3628992;
   private static final int BRASS_D = -7706076;
   private static final int CHROME = -3617066;
   private static final int RED = -5236206;
   private static final int HAZARD = -1525734;
   private static final int GREEN = -12129416;
   private static final int DIM_GREEN = -14783942;
   private static final int AMBER = -21468;
   private static final int OFF = -14015456;
   private static final float COVER_HY = 12.6F;
   private static final float COVER_HZ = 7.7F;
   private static final float COVER_OPEN = 90.0F;
   private final Font font;
   private float framePt;
   private static final float WU = 0.875F;
   private static final float WV = 0.3125F;

   public RiftLanceRenderer(Context var1) {
      this.font = var1.getFont();
   }

   private static void toModel(PoseStack var0, BlockState var1) {
      Direction var2 = (Direction)var1.getValue(RiftLanceBlock.FACING);

      float var3 = switch (var2) {
         case EAST -> 90.0F;
         case SOUTH -> 180.0F;
         case WEST -> 270.0F;
         default -> 0.0F;
      };
      var0.translate(0.5, 0.0, 0.5);
      var0.mulPose(Axis.YP.rotationDegrees(-var3));
      var0.translate(-0.5, 0.0, -0.5);
      var0.scale(0.0625F, 0.0625F, 0.0625F);
   }

   private static void toDesk(PoseStack var0) {
      var0.translate(8.0F, 11.0F, 0.5F);
      var0.mulPose(Axis.XP.rotationDegrees(-22.5F));
      var0.translate(-8.0F, -11.0F, -0.5F);
   }

   private static float ease(float var0) {
      var0 = Mth.clamp(var0, 0.0F, 1.0F);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   public void render(RiftLanceBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (var1.getLevel() != null) {
         this.framePt = var2;
         BlockState var7 = var1.getBlockState();
         float var8 = (float)var1.getLevel().getGameTime() + var2;
         long var9 = var1.getLevel().getGameTime();
         float var11 = ease(var1.armAnim(var2));
         boolean var12 = var1.isLocked(var9);
         float var13 = var1.getCooldownUntil() > var9 ? (float)(var1.getCooldownUntil() - var9) - var2 : 0.0F;
         float var14 = Math.max(1.0F, var1.getCooldownTotal());
         float var15 = 1.0F - Mth.clamp(var13 / var14, 0.0F, 1.0F);
         float var16 = Mth.clamp(1.0F - (var8 - (float)var1.getFiredAt()) / 10.0F, 0.0F, 1.0F);
         boolean var17 = var1.isPowered();
         var3.pushPose();
         toModel(var3, var7);
         VertexConsumer var18 = PanelDraw.buf(var4);
         var3.pushPose();
         toDesk(var3);
         var3.pushPose();
         var3.translate(12.5F, 13.0F, 6.0F);
         var3.mulPose(Axis.YP.rotationDegrees(-90.0F * var11));
         Pose var19 = var3.last();
         box(var19, var18, -0.2F, 0.0F, -0.1F, 0.2F, 0.45F, 0.1F, -7706076, var5, var6);
         box(var19, var18, -0.75F, 0.45F, -0.14F, 0.75F, 1.8F, 0.14F, -3628992, var5, var6);
         box(var19, var18, -0.25F, 0.95F, -0.16F, 0.25F, 1.35F, 0.16F, -7706076, var5, var6);
         var3.popPose();
         Pose var20 = var3.last();
         boolean var21 = var11 > 0.5F;
         boolean var22 = var17 && !var21;
         boolean var23 = var17 && var21;
         int var24 = var22 ? -12129416 : -15058398;
         int var25 = var23 ? ((int)(var8 / 5.0F) % 2 == 0 ? -50646 : -5233640) : -12970992;
         box(var20, var18, 13.2F, 12.3F, 8.2F, 14.0F, 12.55F, 8.8F, var24, var22 ? 15728880 : var5, var6);
         box(var20, var18, 11.0F, 12.3F, 8.2F, 11.8F, 12.55F, 8.8F, var25, var23 ? 15728880 : var5, var6);
         boolean var26 = var17 && var1.isKillLit();
         int var27 = var26 ? -4653112 : -14931424;
         box(var20, var18, 7.3F, 12.3F, 8.15F, 8.7F, 12.6F, 8.85F, var27, var26 ? 15728880 : var5, var6);
         float var28 = var8 - (float)var1.getPressedAt();
         float var29 = var28 >= 0.0F && var28 < 8.0F ? 0.55F * (var28 < 2.0F ? var28 / 2.0F : 1.0F - (var28 - 2.0F) / 6.0F) : 0.0F;
         int var30 = var17 ? -1560534 : -8776688;
         int var31 = var17 ? 15728880 : var5;
         box(var20, var18, 2.2F, 13.0F - var29 * 0.4F, 4.1F, 3.5F, 13.6F - var29, 6.3F, -7728112, var5, var6);
         box(var20, var18, 1.8F, 13.6F - var29, 3.8F, 3.8F, 14.2F - var29, 6.6F, var30, var31, var6);
         box(var20, var18, 2.1F, 14.2F - var29, 4.1F, 3.5F, 14.3F - var29, 6.3F, var17 ? -34214 : -7725032, var31, var6);
         Pose var32 = var3.last();
         boolean var33 = var15 >= 1.0F && var12;

         for (int var34 = 0; var34 < 9; var34++) {
            float var35 = 16.0F - (3.2F + 1.25F * var34);
            float var36 = 16.0F - (2.2F + 1.25F * var34);
            boolean var37 = (var34 + 0.5F) / 9.0F <= var15;
            int var38 = !var17
               ? -14015456
               : (var33 ? ((int)(var8 / 4.0F) % 2 == 0 ? -12129416 : -14783942) : (var37 ? (var13 > 0.0F ? -21468 : -12192) : -14015456));
            box(var32, var18, var35 + 0.05F, 12.5F, 9.55F, var36 - 0.05F, 12.62F, 10.55F, var38, var17 ? 15728880 : var5, var6);
         }

         Pose var55 = var3.last();
         box(var55, var18, 1.2F, 12.5F, 7.6F, 4.4F, 12.95F, 8.05F, -12961222, var5, var6);
         box(var55, var18, 0.9F, 12.5F, 7.7F, 1.2F, 12.85F, 7.95F, -3617066, var5, var6);
         box(var55, var18, 4.4F, 12.5F, 7.7F, 4.7F, 12.85F, 7.95F, -3617066, var5, var6);
         var3.pushPose();
         var3.translate(0.0F, 12.6F, 7.7F);
         var3.mulPose(Axis.XP.rotationDegrees(90.0F * var11));
         var3.translate(0.0F, -12.6F, -7.7F);
         Pose var56 = var3.last();
         float var57 = 0.8F;
         float var58 = 4.8F;
         float var59 = 2.8F;
         float var39 = 7.6F;
         float var40 = 12.5F;
         float var41 = 14.6F;
         float var42 = 0.3F;
         box(var56, var18, var57, var40, var59, var58, var40 + var42, var59 + var42, -1525734, var5, var6);
         box(var56, var18, var57, var40, var39 - var42, var58, var40 + var42, var39, -1525734, var5, var6);
         box(var56, var18, var57, var40, var59 + var42, var57 + var42, var40 + var42, var39 - var42, -1525734, var5, var6);
         box(var56, var18, var58 - var42, var40, var59 + var42, var58, var40 + var42, var39 - var42, -1525734, var5, var6);
         box(var56, var18, var57, var41 - var42, var59, var58, var41, var59 + var42, -1525734, var5, var6);
         box(var56, var18, var57, var41 - var42, var39 - var42, var58, var41, var39, -1525734, var5, var6);
         box(var56, var18, var57, var41 - var42, var59 + var42, var57 + var42, var41, var39 - var42, -1525734, var5, var6);
         box(var56, var18, var58 - var42, var41 - var42, var59 + var42, var58, var41, var39 - var42, -1525734, var5, var6);

         for (float var46 : new float[]{var57, var58 - var42}) {
            for (float var50 : new float[]{var59, var39 - var42}) {
               box(var56, var18, var46, var40 + var42, var50, var46 + var42, var41 - var42, var50 + var42, -1525734, var5, var6);
            }
         }

         var3.popPose();
         var3.popPose();
         var3.pushPose();
         var3.translate(8.0F, 24.0F, 9.66F);
         var3.mulPose(Axis.YP.rotationDegrees(180.0F));
         Pose var60 = var3.last();
         if (var17) {
            this.drawScope(var60, var18, LateGlow.glow(), var1, var8, var9, var12, var11, var13, var16, var6);
         }

         var3.popPose();
         var3.pushPose();
         toDesk(var3);
         var3.translate(0.0F, 12.6F, 7.7F);
         var3.mulPose(Axis.XP.rotationDegrees(90.0F * var11));
         var3.translate(0.0F, -12.6F, -7.7F);
         VertexConsumer var61 = var4.getBuffer(RenderType.entityTranslucent(RiftProjectorRenderer.ATLAS));
         Pose var62 = var3.last();
         int var63 = 1354752255;
         box(var62, var61, 1.1F, 14.42F, 3.1F, 4.5F, 14.5F, 7.3F, var63, var5, var6);
         box(var62, var61, 1.1F, 12.8F, 2.88F, 4.5F, 14.3F, 2.96F, var63, var5, var6);
         box(var62, var61, 1.1F, 12.8F, 7.44F, 4.5F, 14.3F, 7.52F, var63, var5, var6);
         box(var62, var61, 0.88F, 12.8F, 3.1F, 0.96F, 14.3F, 7.3F, var63, var5, var6);
         box(var62, var61, 4.64F, 12.8F, 3.1F, 4.72F, 14.3F, 7.3F, var63, var5, var6);
         var3.popPose();
         if (var17) {
            var3.pushPose();
            var3.translate(8.0F, 24.0F, 9.64F);
            var3.mulPose(Axis.YP.rotationDegrees(180.0F));
            var3.scale(0.065F, -0.065F, 0.065F);
            String var64 = var1.getTargetName().isEmpty() ? Component.translatable("ui.riftwalk.lance.scope.no_target").getString() : var1.getTargetName();
            if (this.font.width(var64) > 120) {
               var64 = this.font.plainSubstrByWidth(var64, 112) + "..";
            }

            this.text(var3, var4, var64, -this.font.width(var64) / 2.0F, -78.0F, var12 ? -38326 : -7542608);
            float var70 = ((float)(var9 - var1.getChargeStart()) + var2) / 209.0F;
            String var66;
            int var68;
            if (var70 >= 0.0F && var70 < 1.2F) {
               var66 = Component.translatable("ui.riftwalk.lance.scope.charging", new Object[]{Math.min(100, Math.round(var70 * 100.0F))}).getString();
               var68 = (int)(var8 / 3.0F) % 2 == 0 ? -50646 : -12128;
            } else if (var13 > 0.0F) {
               var66 = Component.translatable("ui.riftwalk.lance.scope.recharge", new Object[]{(int)Math.ceil(var13 / 20.0F)}).getString();
               var68 = -20416;
            } else if (var1.getSweepProgress() >= 0.0F) {
               var66 = Component.translatable("ui.riftwalk.lance.scope.sweep", new Object[]{var1.getSweep() + 1}).getString();
               var68 = -7542608;
            } else if (var1.getSweep() > 0 && var1.getSweep() < 4) {
               var66 = Component.translatable("ui.riftwalk.lance.scope.within", new Object[]{Math.round(var1.getCircles()[(var1.getSweep() - 1) * 3 + 2])})
                  .getString();
               var68 = -24486;
            } else if (var12) {
               var66 = Component.translatable(var11 > 0.5F ? "ui.riftwalk.lance.scope.armed_lock" : "ui.riftwalk.lance.scope.lock").getString();
               if (var1.isMachineKnown() && var1.isTargetHere()) {
                  double var51 = var1.getRadarX() - var1.getMachineX();
                  double var53 = var1.getRadarZ() - var1.getMachineZ();
                  var66 = var66 + " " + String.format("%,d", new Object[]{(int)Math.sqrt(var51 * var51 + var53 * var53)}) + "m";
               }

               var68 = var11 > 0.5F ? ((int)(var8 / 6.0F) % 2 == 0 ? -50646 : -20320) : -38326;
            } else if (var1.isHidden()) {
               var66 = Component.translatable("ui.riftwalk.lance.scope.hidden").getString();
               var68 = -20416;
            } else {
               var66 = Component.translatable(var11 > 0.5F ? "ui.riftwalk.lance.scope.armed" : "ui.riftwalk.lance.scope.safe").getString();
               var68 = var11 > 0.5F ? -38326 : -10839440;
            }

            if (this.font.width(var66) > 120) {
               var66 = this.font.plainSubstrByWidth(var66, 120);
            }

            this.text(var3, var4, var66, -this.font.width(var66) / 2.0F, 69.0F, var68);
            var3.popPose();
         }

         if (var17 && var11 > 0.05F) {
            VertexConsumer var65 = LateGlow.glow();
            var3.pushPose();
            var3.translate(3.75F, 33.4F, 12.75F);
            var3.mulPose(Axis.YP.rotationDegrees(var8 * 9.0F));
            Matrix4f var67 = var3.last().pose();

            for (int var69 = 0; var69 < 2; var69++) {
               float var71 = var69 == 0 ? 1.0F : -1.0F;
               glowQuad(
                  var67, var65, 0.0F, -0.8F, 0.0F, var71 * 14.0F, -0.2F, 0.0F, var71 * 14.0F, 0.2F, 0.0F, 0.0F, 0.8F, 0.0F, 1.0F, 0.25F, 0.15F, 0.45F * var11
               );
               glowQuad(var67, var65, 0.0F, -0.5F, 0.0F, var71 * 4.0F, -0.3F, 0.0F, var71 * 4.0F, 0.3F, 0.0F, 0.0F, 0.5F, 0.0F, 1.0F, 0.7F, 0.5F, 0.8F * var11);
            }

            var3.popPose();
         }

         var3.popPose();
      }
   }

   private void drawScope(
      Pose var1,
      VertexConsumer var2,
      VertexConsumer var3,
      RiftLanceBlockEntity var4,
      float var5,
      long var6,
      boolean var8,
      float var9,
      float var10,
      float var11,
      int var12
   ) {
      float var13 = 5.3F;
      float var14 = 4.85F;
      int var15 = var9 > 0.5F ? -8775150 : -14788038;
      PanelDraw.arc(var1, var2, 0.0F, (float) (Math.PI * 2), var13, var13 + 0.25F, 0.01F, var15, var12);
      PanelDraw.arc(var1, var2, 0.0F, (float) (Math.PI * 2), 0.0F, var13, 0.005F, -16510968, var12);
      PanelDraw.line(var1, var2, 0.0F, var13 - 0.55F, 0.0F, var13 - 0.1F, 0.18F, 0.013F, -12922502, var12);
      int var16 = Math.min(4, var4.getSweep());
      float[] var17 = var4.getCircles();
      boolean var18 = var16 > 0;
      double var19;
      double var21;
      float var23;
      if (var8) {
         var19 = var4.getAnchorX();
         var21 = var4.getAnchorZ();
         var23 = 24.0F;
      } else if (var18) {
         var19 = var4.getRadarX();
         var21 = var4.getRadarZ();
         var23 = Math.max(8.0F, var17[(var16 - 1) * 3 + 2] * 1.6F);
      } else {
         var19 = var4.getMachineX();
         var21 = var4.getMachineZ();
         var23 = 48.0F;
      }

      float var24 = var14 / var23;

      for (float var28 : new float[]{var14 * 0.5F, var14}) {
         PanelDraw.arc(var1, var2, 0.0F, (float) (Math.PI * 2), var28 - 0.04F, var28 + 0.04F, 0.012F, -15314897, var12);
      }

      PanelDraw.line(var1, var2, -var14, 0.0F, var14, 0.0F, 0.06F, 0.012F, -15581402, var12);
      PanelDraw.line(var1, var2, 0.0F, -var14, 0.0F, var14, 0.06F, 0.012F, -15581402, var12);
      if (var18 && !var8) {
         for (int var41 = 0; var41 < var16; var41++) {
            float var46 = (float)(var17[var41 * 3] - var19) * var24;
            float var50 = -((float)(var17[var41 * 3 + 1] - var21)) * var24;
            clippedRing(var1, var2, var46, var50, var17[var41 * 3 + 2] * var24, var14, 0.1F, true, var41 == var16 - 1 ? -24486 : -7710160, var12);
         }
      }

      if (var4.isMachineKnown() && (!var18 || var4.isTargetHere())) {
         float var42 = (float)(var4.getMachineX() - var19) * var24;
         float var47 = -((float)(var4.getMachineZ() - var21)) * var24;
         float var51 = Mth.sqrt(var42 * var42 + var47 * var47);
         if (var51 <= var14 - 0.3F) {
            PanelDraw.rect(var1, var2, var42 - 0.22F, var47 - 0.22F, var42 + 0.22F, var47 + 0.22F, 0.022F, -8391425, var12);
         } else {
            float var56 = var42 / var51;
            float var29 = var47 / var51;
            float var30 = var56 * (var14 - 0.2F);
            float var31 = var29 * (var14 - 0.2F);
            PanelDraw.line(var1, var2, var30 - var56 * 0.9F - var29 * 0.45F, var31 - var29 * 0.9F + var56 * 0.45F, var30, var31, 0.16F, 0.022F, -8391425, var12);
            PanelDraw.line(var1, var2, var30 - var56 * 0.9F + var29 * 0.45F, var31 - var29 * 0.9F - var56 * 0.45F, var30, var31, 0.16F, 0.022F, -8391425, var12);
         }
      }

      if (!var8 && !var18) {
         float[] var43 = var4.getLocal();
         float var48 = var5 * 0.08F;

         for (int var52 = 0; var52 + 2 < var43.length; var52 += 3) {
            float var57 = var43[var52] * var24;
            float var60 = -var43[var52 + 1] * var24;
            if (!(var57 * var57 + var60 * var60 > (var14 - 0.15F) * (var14 - 0.15F))) {
               float var63 = Mth.positiveModulo(var48 - (float)Math.atan2(var57, var60), (float) (Math.PI * 2)) / (float) (Math.PI * 2);
               int var65 = (int)var43[var52 + 2];
               int var32 = var65 == 0 ? 8385791 : (var65 == 1 ? 16730682 : 5959818);
               int var33 = 0xFF000000 | shade(var32, 1.0F - 0.7F * var63);
               if (var65 == 0) {
                  PanelDraw.line(var1, var2, var57 - 0.24F, var60, var57 + 0.24F, var60, 0.12F, 0.021F, var33, var12);
                  PanelDraw.line(var1, var2, var57, var60 - 0.24F, var57, var60 + 0.24F, 0.12F, 0.021F, var33, var12);
               } else {
                  PanelDraw.rect(var1, var2, var57 - 0.14F, var60 - 0.14F, var57 + 0.14F, var60 + 0.14F, 0.021F, var33, var12);
               }

               if (var63 < 0.08F) {
                  float var34 = 1.0F - var63 / 0.08F;
                  PanelDraw.arc(
                     var1, var3, 0.0F, (float) (Math.PI * 2), 0.0F, 0.35F + 0.25F * (1.0F - var34), 0.031F, (int)(var34 * 144.0F) << 24 | var32, var12
                  );
               }
            }
         }
      }

      if (var8) {
         double var44 = var4.shownX(this.framePt);
         double var53 = var4.shownZ(this.framePt);
         float var61 = (float)(var44 - var19) * var24;
         float var64 = -((float)(var53 - var21)) * var24;
         float[] var66 = var4.getContacts();

         for (int var67 = 0; var67 + 1 < var66.length; var67 += 2) {
            float var69 = (float)(var44 + var66[var67] - var19) * var24;
            float var71 = -((float)(var53 + var66[var67 + 1] - var21)) * var24;
            if (!(var69 * var69 + var71 * var71 > var14 * var14)) {
               PanelDraw.rect(var1, var2, var69 - 0.14F, var71 - 0.14F, var69 + 0.14F, var71 + 0.14F, 0.021F, -4158928, var12);
            }
         }

         float var68 = 0.22F + 0.06F * Mth.sin(var5 * 0.6F);
         PanelDraw.rect(var1, var2, var61 - var68, var64 - var68, var61 + var68, var64 + var68, 0.023F, -42438, var12);
         float var70 = var5 - (float)var4.getLockedAt();
         float var72 = ease(Math.min(1.0F, var70 / 16.0F));
         float var35 = var61 * var72;
         float var36 = var64 * var72;
         float var37 = Mth.lerp(var72, 3.4F, 0.75F) + (var72 >= 1.0F ? 0.08F * Mth.sin(var5 * 0.4F) : 0.0F);
         float var38 = (1.0F - var72) * (float) (Math.PI / 2);
         int var39 = var72 < 1.0F ? -16288 : -46534;
         brackets(var1, var2, var35, var36, var37, var38, var39, var12);
         if (var70 >= 16.0F && var70 < 28.0F) {
            float var40 = (var70 - 16.0F) / 12.0F;
            clippedRing(var1, var2, var61, var64, 0.75F + var40 * 2.4F, var14, 0.12F * (1.0F - var40) + 0.03F, false, -34214, var12);
         }
      }

      boolean var45 = var4.getSweepProgress() >= 0.0F;
      float var49 = var5 * (var45 ? 0.35F : 0.08F);

      for (int var54 = 0; var54 < 6; var54++) {
         float var58 = var49 - var54 * 0.12F;
         int var62 = (var45 ? 192 : 96) - var54 * (var45 ? 30 : 14);
         if (var62 <= 0) {
            break;
         }

         PanelDraw.arc(var1, var3, var58 - 0.12F, var58, 0.2F, var14, 0.03F, var62 << 24 | 3862666, var12);
      }

      for (int var55 = 0; var55 < 4; var55++) {
         float var59 = -1.9F + var55 * 1.0F;
         PanelDraw.rect(var1, var2, var59, -4.45F, var59 + 0.75F, -4.2F, 0.024F, var55 < var16 ? -12922502 : -15323105, var12);
      }

      if (var10 > 0.0F) {
         PanelDraw.arc(var1, var3, 0.0F, (float) (Math.PI * 2), 0.0F, var13, 0.03F, 822059040, var12);
      }

      if (var11 > 0.0F) {
         PanelDraw.arc(var1, var3, 0.0F, (float) (Math.PI * 2), 0.0F, var13, 0.032F, (int)(var11 * 220.0F) << 24 | 16773344, var12);
      }
   }

   private static void brackets(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, int var6, int var7) {
      float var8 = Mth.cos(var5);
      float var9 = Mth.sin(var5);
      float var10 = var4 * 0.55F;
      float var11 = 0.12F;

      for (int var12 = 0; var12 < 4; var12++) {
         float var13 = (var12 & 1) == 0 ? 1.0F : -1.0F;
         float var14 = (var12 & 2) == 0 ? 1.0F : -1.0F;
         float[][] var15 = new float[][]{{var13 * var4, var14 * var4}, {var13 * (var4 - var10), var14 * var4}, {var13 * var4, var14 * (var4 - var10)}};
         float[][] var16 = new float[3][2];

         for (int var17 = 0; var17 < 3; var17++) {
            var16[var17][0] = var2 + var15[var17][0] * var8 - var15[var17][1] * var9;
            var16[var17][1] = var3 + var15[var17][0] * var9 + var15[var17][1] * var8;
         }

         PanelDraw.line(var0, var1, var16[0][0], var16[0][1], var16[1][0], var16[1][1], var11, 0.024F, var6, var7);
         PanelDraw.line(var0, var1, var16[0][0], var16[0][1], var16[2][0], var16[2][1], var11, 0.024F, var6, var7);
      }
   }

   private static void clippedRing(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, boolean var7, int var8, int var9) {
      if (var4 < 0.12F) {
         if (var2 * var2 + var3 * var3 <= var5 * var5) {
            PanelDraw.rect(var0, var1, var2 - 0.12F, var3 - 0.12F, var2 + 0.12F, var3 + 0.12F, 0.02F, var8, var9);
         }
      } else {
         int var10 = Mth.clamp((int)(var4 * 6.0F), 24, 720);

         for (int var11 = 0; var11 < var10; var11++) {
            if (!var7 || var11 % 4 != 3) {
               float var12 = var11 * (float) (Math.PI * 2) / var10;
               float var13 = (var11 + 1) * (float) (Math.PI * 2) / var10;
               float var14 = var2 + Mth.cos(var12) * var4;
               float var15 = var3 + Mth.sin(var12) * var4;
               float var16 = var2 + Mth.cos(var13) * var4;
               float var17 = var3 + Mth.sin(var13) * var4;
               if (!(var14 * var14 + var15 * var15 > var5 * var5) && !(var16 * var16 + var17 * var17 > var5 * var5)) {
                  PanelDraw.line(var0, var1, var14, var15, var16, var17, var6, 0.02F, var8, var9);
               }
            }
         }
      }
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
      var1.addVertex(var0, var2, var3, var4).setColor(var17).setUv(0.875F, 0.3125F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var5, var6, var7).setColor(var17).setUv(0.875F, 0.3125F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var8, var9, var10).setColor(var17).setUv(0.875F, 0.3125F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
      var1.addVertex(var0, var11, var12, var13).setColor(var17).setUv(0.875F, 0.3125F).setOverlay(var19).setLight(var18).setNormal(var0, var14, var15, var16);
   }

   private static void glowQuad(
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

   public AABB getRenderBoundingBox(RiftLanceBlockEntity var1) {
      return new AABB(var1.getBlockPos()).expandTowards(0.0, 1.3, 0.0).inflate(1.2);
   }

   public int getViewDistance() {
      return 48;
   }
}
