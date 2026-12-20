package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.riftwalk.machine.RiftGaugeBlockEntity;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public class RiftGaugeRenderer implements BlockEntityRenderer<RiftGaugeBlockEntity> {
   private static final float SWEEP = 2.35F;
   private final Font font;

   public RiftGaugeRenderer(Context var1) {
      this.font = var1.getFont();
   }

   private static float angle(float var0) {
      return -2.35F + 4.7F * Mth.clamp(var0 / 1.2F, 0.0F, 1.0F);
   }

   public void render(RiftGaugeBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      float var7 = var1.intensity();
      float var8 = (float)(var1.getLevel() != null ? var1.getLevel().getGameTime() : 0L) + var2;
      if (var7 > 1.0F) {
         var7 += 0.02F * Mth.sin(var8 * 2.3F);
      }

      var1.shown = var1.shown + (var7 - var1.shown) * 0.12F;
      var3.pushPose();
      PanelDraw.toFace(var3, var1.getBlockState(), 4);
      var3.translate(0.0F, 0.04F, 0.0F);
      Pose var9 = var3.last();
      VertexConsumer var10 = PanelDraw.buf(var4);
      PanelDraw.arc(var9, var10, -3.2F, 3.2F, 0.0F, 0.42F, 0.0F, -16051174, var6);
      PanelDraw.arc(var9, var10, -3.2F, 3.2F, 0.42F, 0.45F, 5.0E-4F, -7694424, var6);
      PanelDraw.arc(var9, var10, angle(0.0F), angle(0.8F), 0.3F, 0.36F, 0.001F, -13648016, var6);
      PanelDraw.arc(var9, var10, angle(0.8F), angle(1.0F), 0.3F, 0.36F, 0.001F, -2056144, var6);
      PanelDraw.arc(var9, var10, angle(1.0F), angle(1.2F), 0.3F, 0.36F, 0.001F, -2084816, var6);

      for (int var11 = 0; var11 <= 12; var11++) {
         float var12 = angle(var11 * 0.1F);
         float var13 = var11 % 2 == 0 ? 0.27F : 0.3F;
         PanelDraw.line(
            var9, var10, Mth.sin(var12) * var13, Mth.cos(var12) * var13, Mth.sin(var12) * 0.37F, Mth.cos(var12) * 0.37F, 0.012F, 0.0015F, -2562834, var6
         );
      }

      float var14 = angle(var1.shown);
      PanelDraw.line(
         var9,
         var10,
         -Mth.sin(var14) * 0.06F,
         -Mth.cos(var14) * 0.06F,
         Mth.sin(var14) * 0.34F,
         Mth.cos(var14) * 0.34F,
         0.025F,
         0.003F,
         var1.shown > 1.0F ? -40896 : -854278,
         var6
      );
      PanelDraw.arc(var9, var10, -3.2F, 3.2F, 0.0F, 0.045F, 0.004F, -10853264, var6);
      var3.pushPose();
      var3.translate(0.0F, -0.2F, 0.005F);
      var3.scale(0.009090909F, -0.009090909F, 0.009090909F);
      String var15 = Component.translatable("display.riftwalk.gauge_label").getString();
      this.font.drawInBatch(var15, -this.font.width(var15) / 2.0F, 0.0F, -6310720, false, var3.last().pose(), var4, DisplayMode.POLYGON_OFFSET, 0, 15728880);
      String var16 = Math.round(var1.shown * 100.0F) + "%";
      this.font
         .drawInBatch(
            var16,
            -this.font.width(var16) / 2.0F,
            10.0F,
            var1.shown > 1.0F ? -44976 : -1509633,
            false,
            var3.last().pose(),
            var4,
            DisplayMode.POLYGON_OFFSET,
            0,
            15728880
         );
      var3.popPose();
      var3.popPose();
   }

   public int getViewDistance() {
      return 32;
   }
}
