package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.riftwalk.machine.RiftDisplayBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class RiftScannerRenderer implements BlockEntityRenderer<RiftDisplayBlockEntity> {
   private static final int[] GRID_COL = new int[]{-12603542, -10919314, -38370, -13665281, -8758742, -16447734};
   private static final int[] COL_COL = new int[]{-15523798, -9603454, -38370, -13665281};
   private final Font font;

   public RiftScannerRenderer(Context var1) {
      this.font = var1.getFont();
   }

   public void render(RiftDisplayBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      var3.pushPose();
      PanelDraw.toFace(var3, var1.getBlockState(), 4);
      Pose var7 = var3.last();
      VertexConsumer var8 = PanelDraw.buf(var4);
      PanelDraw.rect(var7, var8, -0.44F, -0.44F, 0.44F, 0.44F, 0.0F, -16379366, var6);
      RiftProjectorBlockEntity var9 = var1.controller();
      if (var9 != null && var9.isBreakerOpen()) {
         PanelDraw.rect(var7, var8, -0.44F, -0.44F, 0.44F, 0.44F, 5.0E-4F, -16645372, var6);
         PanelDraw.rect(var7, var8, 0.36F, -0.4F, 0.4F, -0.36F, 0.001F, -11530224, var6);
         var3.popPose();
      } else {
         float var10 = (float)(var1.getLevel() != null ? var1.getLevel().getGameTime() : 0L) + var2;
         boolean var11 = (int)(var10 / 8.0F) % 2 == 0;
         String var12;
         int var13;
         if (var9 == null) {
            var12 = Component.translatable("display.riftwalk.no_link").getString();
            var13 = -16320;
         } else if (var9.hasSurvey() && var9.getTarget() != null) {
            var12 = Component.translatable(var9.landVerdictKey(), new Object[]{var9.getLandFall(), var9.getLandShift()}).getString();
            var13 = var9.landIsDangerous() ? (var11 ? -44976 : -26016) : (var9.getLandFlags() == 0 ? -10420304 : -16320);
            byte[] var14 = var9.getLandGrid();
            float var15 = 0.06F;
            float var16 = -0.4F;
            float var17 = 0.2F;
            PanelDraw.rect(var7, var8, var16 - 0.01F, var17 - 9.0F * var15 - 0.01F, var16 + 9.0F * var15 + 0.01F, var17 + 0.01F, 5.0E-4F, -14721160, var6);

            for (int var18 = 0; var18 < 9; var18++) {
               for (int var19 = 0; var19 < 9; var19++) {
                  int var20 = Mth.clamp(var14[var18 * 9 + var19], 0, GRID_COL.length - 1);
                  float var21 = var16 + var19 * var15;
                  float var22 = var17 - var18 * var15;
                  PanelDraw.rect(var7, var8, var21 + 0.004F, var22 - var15 + 0.004F, var21 + var15 - 0.004F, var22 - 0.004F, 0.001F, GRID_COL[var20], var6);
               }
            }

            float var33 = var16 + 4.0F * var15;
            float var34 = var17 - 4.0F * var15;
            PanelDraw.rect(var7, var8, var33 + 0.016F, var34 - var15 + 0.016F, var33 + var15 - 0.016F, var34 - 0.016F, 0.002F, var11 ? -1 : -4198401, var6);
            byte[] var35 = var9.getLandColumn();
            float var36 = 0.2F;
            float var37 = 0.16F;
            float var23 = 0.033F;
            float var24 = 0.2F;
            PanelDraw.rect(var7, var8, var36 - 0.01F, var24 - 16.0F * var23 - 0.01F, var36 + var37 + 0.01F, var24 + 0.01F, 5.0E-4F, -14721160, var6);

            for (int var25 = 0; var25 < 16; var25++) {
               int var26 = Mth.clamp(var35[15 - var25], 0, COL_COL.length - 1);
               float var27 = var24 - var25 * var23;
               PanelDraw.rect(var7, var8, var36, var27 - var23 + 0.002F, var36 + var37, var27 - 0.002F, 0.001F, COL_COL[var26], var6);
            }

            float var38 = var24 - 7.0F * var23;
            PanelDraw.rect(var7, var8, var36 + 0.05F, var38 - 2.0F * var23 + 0.004F, var36 + var37 - 0.05F, var38 - 0.004F, 0.002F, -1, var6);
            int[] var39 = new int[]{0, 1, 2, 3, 4, 5};

            for (int var40 = 0; var40 < var39.length; var40++) {
               float var28 = -0.4F + var40 * 0.13F;
               PanelDraw.rect(var7, var8, var28, -0.4F, var28 + 0.035F, -0.365F, 0.001F, GRID_COL[var39[var40]], var6);
            }
         } else {
            var12 = Component.translatable("survey.riftwalk.none").getString();
            var13 = -10645594;
         }

         var3.pushPose();
         var3.translate(-0.42F, 0.42F, 0.004F);
         var3.scale(0.009090909F, -0.009090909F, 0.009090909F);
         this.font
            .drawInBatch(
               Component.translatable("display.riftwalk.scanner").getString(),
               0.0F,
               0.0F,
               -8394497,
               false,
               var3.last().pose(),
               var4,
               DisplayMode.POLYGON_OFFSET,
               0,
               15728880
            );
         this.font.drawInBatch(var12, 0.0F, 11.0F, var13, false, var3.last().pose(), var4, DisplayMode.POLYGON_OFFSET, 0, 15728880);
         if (var9 != null && var9.getTarget() != null && var9.hasSurvey()) {
            Vec3 var29 = var9.getTarget();
            this.font
               .drawInBatch(
                  Mth.floor(var29.x) + " " + Mth.floor(var29.y) + " " + Mth.floor(var29.z),
                  0.0F,
                  82.0F,
                  -6310720,
                  false,
                  var3.last().pose(),
                  var4,
                  DisplayMode.POLYGON_OFFSET,
                  0,
                  15728880
               );
            String[] var30 = new String[]{"ok", "wall", "lava", "water", "fall", "void"};
            var3.pushPose();
            var3.scale(0.62F, 0.62F, 0.62F);

            for (int var31 = 0; var31 < var30.length; var31++) {
               String var32 = Component.translatable("survey.riftwalk.key." + var30[var31]).getString();
               this.font
                  .drawInBatch(
                     var32,
                     (var31 * 0.13F + 0.045F) * 110.0F / 0.62F,
                     142.82257F,
                     -6310720,
                     false,
                     var3.last().pose(),
                     var4,
                     DisplayMode.POLYGON_OFFSET,
                     0,
                     15728880
                  );
            }

            var3.popPose();
         }

         var3.popPose();
         var3.popPose();
      }
   }

   public int getViewDistance() {
      return 32;
   }
}
