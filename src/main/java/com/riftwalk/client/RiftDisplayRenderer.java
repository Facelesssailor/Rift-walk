package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.riftwalk.RiftConfig;
import com.riftwalk.machine.RiftDisplayBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class RiftDisplayRenderer implements BlockEntityRenderer<RiftDisplayBlockEntity> {
   private static final float PX = 0.01F;
   private static final int CYAN = -8394497;
   private static final int DIM = -10645594;
   private static final int GOOD = -10420304;
   private static final int WARN = -16320;
   private static final int BAD = -44976;
   private static final int WHITE = -1509633;
   private final Font font;

   public RiftDisplayRenderer(Context var1) {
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
      PanelDraw.rect(var7, var8, -0.44F, 0.31F, 0.44F, 0.315F, 0.001F, -14721160, var6);
      RiftProjectorBlockEntity var9 = var1.controller();
      if (var9 != null && var9.isBreakerOpen()) {
         PanelDraw.rect(var7, var8, -0.44F, -0.44F, 0.44F, 0.44F, 5.0E-4F, -16645372, var6);
         PanelDraw.rect(var7, var8, 0.36F, -0.4F, 0.4F, -0.36F, 0.001F, -11530224, var6);
         var3.popPose();
      } else {
         float var10 = (float)(var1.getLevel() != null ? var1.getLevel().getGameTime() : 0L) + var2;
         boolean var11 = (int)(var10 / 8.0F) % 2 == 0;
         int var12 = var1.getPage();

         for (int var13 = 0; var13 < 4; var13++) {
            float var14 = -0.09F + var13 * 0.06F;
            PanelDraw.rect(var7, var8, var14, -0.41F, var14 + 0.03F, -0.38F, 0.001F, var13 == var12 ? -8394497 : -14465710, var6);
         }

         if (var9 != null && var12 == 1) {
            float var16 = Mth.clamp((float)var9.getEnergyK() / Math.max(1, var9.getCapacityK()), 0.0F, 1.0F);
            bar(var7, var8, -0.4F, 0.0F, 0.4F, 0.1F, var16, -13984513, var6);
            if (var9.getTarget() != null) {
               float var19 = Mth.clamp(var9.getOpenCost() / 1000.0F / Math.max(1, var9.getCapacityK()), 0.0F, 1.0F);
               float var15 = -0.4F + 0.8F * var19;
               PanelDraw.rect(var7, var8, var15 - 0.006F, -0.01F, var15 + 0.006F, 0.11F, 0.003F, -16320, var6);
            }
         }

         if (var9 != null && var12 == 2) {
            float var17 = var9.fieldIntensity();
            float var20 = 0.8333333F;
            PanelDraw.rect(var7, var8, -0.4F + 0.8F * var20, 0.0F, 0.4F, 0.1F, 0.001F, -12972016, var6);
            bar(var7, var8, -0.4F, 0.0F, 0.4F, 0.1F, Mth.clamp(var17 / 1.2F, 0.0F, 1.0F), var17 > 1.0F ? (var11 ? -49088 : -5627872) : -10420304, var6);
         }

         var3.pushPose();
         var3.translate(-0.42F, 0.42F, 0.004F);
         var3.scale(0.01F, -0.01F, 0.01F);
         RiftDisplayRenderer.Matrix var18 = new RiftDisplayRenderer.Matrix(var3, var4);
         var18.text(Component.translatable("display.riftwalk.header").getString(), 0.0F, 0.0F, -8394497);
         String var21 = var12 + 1 + "/4";
         var18.text(var21, 84 - this.font.width(var21), 0.0F, -10645594);
         if (var9 == null) {
            var18.text(Component.translatable("display.riftwalk.no_link").getString(), 0.0F, 20.0F, -16320);
         } else {
            switch (var12) {
               case 0:
                  this.status(var18, var9, var11);
                  break;
               case 1:
                  this.energy(var18, var9);
                  break;
               case 2:
                  this.beam(var18, var9, var11);
                  break;
               default:
                  this.systems(var18, var9);
            }
         }

         var3.popPose();
         var3.popPose();
      }
   }

   private static void bar(Pose var0, VertexConsumer var1, float var2, float var3, float var4, float var5, float var6, int var7, int var8) {
      PanelDraw.rect(var0, var1, var2 - 0.01F, var3 - 0.01F, var4 + 0.01F, var5 + 0.01F, 5.0E-4F, -14721160, var8);
      PanelDraw.rect(var0, var1, var2, var3, var4, var5, 0.001F, -16114136, var8);
      if (var6 > 0.0F) {
         PanelDraw.rect(var0, var1, var2, var3, var2 + (var4 - var2) * var6, var5, 0.002F, var7, var8);
      }
   }

   private void status(RiftDisplayRenderer.Matrix var1, RiftProjectorBlockEntity var2, boolean var3) {
      State var4 = var2.getState();
      if (var2.isOverloading()) {
         int var5 = Math.max(0, (RiftProjectorBlockEntity.overloadLimitTicks() - var2.getOverloadTicks()) / 20);
         var1.text(
            Component.translatable(var2.isCascade() ? "display.riftwalk.cascade" : "display.riftwalk.overload", new Object[]{var5}).getString(),
            0.0F,
            16.0F,
            var3 ? -44976 : -16320
         );
         if (var2.isCascade()) {
            var1.text(Component.translatable("display.riftwalk.pull_breaker").getString(), 0.0F, 26.0F, var3 ? -16320 : -44976);
         }
      } else {
         int var7 = switch (var4) {
            case IDLE -> -10645594;
            case OPEN -> -10420304;
            case CLOSING -> -16320;
            default -> -16320;
         };
         String var6 = var4 == State.CHARGING
            ? Component.translatable("display.riftwalk.charging", new Object[]{Mth.clamp(var2.getStateTicks() * 100 / 200, 0, 100)}).getString()
            : Component.translatable("ui.riftwalk.projector.state." + var4.name().toLowerCase()).getString();
         var1.text(var6, 0.0F, 16.0F, var7);
      }

      Vec3 var8 = var2.getTarget();
      if (var8 != null && var2.getTargetDim() != null) {
         var1.text(Component.translatable("display.riftwalk.target").getString(), 0.0F, 32.0F, -10645594);
         var1.text(Mth.floor(var8.x) + " " + Mth.floor(var8.y) + " " + Mth.floor(var8.z), 0.0F, 42.0F, -1509633);
         String var9 = var2.getTargetDim().location().getPath().replace('_', ' ');
         var1.text(var9.length() > 16 ? var9.substring(0, 16) : var9, 0.0F, 52.0F, -10645594);
         if (var2.isOverloadTarget()) {
            var1.text(Component.translatable("ui.riftwalk.projector.unsafe_badge").getString(), 0.0F, 64.0F, -44976);
         } else if (var2.hasSurvey()) {
            var1.text(
               Component.translatable(var2.landVerdictKey(), new Object[]{var2.getLandFall(), var2.getLandShift()}).getString(),
               0.0F,
               64.0F,
               var2.landIsDangerous() ? -44976 : (var2.getLandFlags() == 0 ? -10420304 : -16320)
            );
         }
      } else {
         var1.text(Component.translatable("display.riftwalk.no_target").getString(), 0.0F, 32.0F, -10645594);
      }

      if (var2.isBreakerOpen()) {
         var1.text(Component.translatable("display.riftwalk.breaker_off").getString(), 0.0F, 74.0F, var3 ? -44976 : -16320);
      }
   }

   private void energy(RiftDisplayRenderer.Matrix var1, RiftProjectorBlockEntity var2) {
      var1.text(Component.translatable("display.riftwalk.energy_title").getString(), 0.0F, 16.0F, -10645594);
      var1.text(String.format("%,d / %,d kFE", new Object[]{var2.getEnergyK(), var2.getCapacityK()}), 0.0F, 26.0F, -1509633);
      if (var2.getTarget() != null) {
         int var3 = var2.getOpenCost() / 1000;
         var1.text(
            Component.translatable("display.riftwalk.need", new Object[]{String.format("%,d", new Object[]{var3})}).getString(),
            0.0F,
            54.0F,
            var3 <= var2.getEnergyK() ? -10420304 : -16320
         );
      }

      int var5 = var2.getKineticPerTick();
      if (var5 > 0) {
         var1.text(
            Component.translatable("display.riftwalk.kinetic_total", new Object[]{String.format("%,d", new Object[]{var5})}).getString(), 0.0F, 66.0F, -8394497
         );
      }

      int var4 = RiftProjectorBlockEntity.operatingDraw(var2.getState());
      if (var4 > 0) {
         var1.text(
            Component.translatable("display.riftwalk.draw", new Object[]{String.format("%,d", new Object[]{var4})}).getString(),
            0.0F,
            var5 > 0 ? 76.0F : 66.0F,
            -16320
         );
      }
   }

   private void beam(RiftDisplayRenderer.Matrix var1, RiftProjectorBlockEntity var2, boolean var3) {
      float var4 = var2.fieldIntensity();
      var1.text(Component.translatable("display.riftwalk.field").getString(), 0.0F, 16.0F, -10645594);
      var1.text(Math.round(var4 * 100.0F) + "%", 0.0F, 26.0F, var4 > 1.0F ? -44976 : -1509633);
      if (var2.isOverloading()) {
         var1.text(Component.translatable("display.riftwalk.unstable").getString(), 0.0F, 54.0F, var3 ? -44976 : -16320);
      } else if (var2.getState() == State.OPEN) {
         var1.text(Component.translatable("display.riftwalk.stable").getString(), 0.0F, 54.0F, -10420304);
      } else {
         var1.text(Component.translatable("display.riftwalk.field_idle").getString(), 0.0F, 54.0F, -10645594);
      }

      int var5 = RiftConfig.<Integer>get(RiftConfig.PROJECTOR_MAX_RANGE);
      var1.text(
         Component.translatable("display.riftwalk.safe", new Object[]{String.format("%,d", new Object[]{var5 / 1000})}).getString(), 0.0F, 66.0F, -10645594
      );
   }

   private void systems(RiftDisplayRenderer.Matrix var1, RiftProjectorBlockEntity var2) {
      if (var2.isWrecked()) {
         var1.text(
            Component.translatable("display.riftwalk.frame_wrecked", new Object[]{(int)Math.ceil(var2.wreckLeft(0.0F) / 20.0F)}).getString(),
            0.0F,
            16.0F,
            -44976
         );
      } else {
         var1.text(
            Component.translatable(var2.isFormed() ? "display.riftwalk.frame_ok" : "display.riftwalk.frame_bad").getString(),
            0.0F,
            16.0F,
            var2.isFormed() ? -10420304 : -44976
         );
      }

      int var3 = 0;
      int var4 = 0;
      int var5 = 0;

      for (int var9 : var2.getPorts()) {
         int var10 = var9 >> 8;
         if (var10 == 0) {
            var3++;
         } else if (var10 == 1) {
            var4++;
         } else {
            var5++;
         }
      }

      var1.text(Component.translatable("display.riftwalk.ports", new Object[]{var3, var4, var5}).getString(), 0.0F, 28.0F, -1509633);
      var1.text(
         Component.translatable(var2.isBreakerOpen() ? "display.riftwalk.breaker_off" : "display.riftwalk.breaker_on").getString(),
         0.0F,
         40.0F,
         var2.isBreakerOpen() ? -44976 : -10420304
      );
      var1.text(Component.translatable("display.riftwalk.redstone." + var2.getRedstoneMode().name().toLowerCase()).getString(), 0.0F, 52.0F, -10645594);
      var1.text(Component.translatable("display.riftwalk.flip").getString(), 0.0F, 70.0F, -12753290);
   }

   public int getViewDistance() {
      return 32;
   }

   private final class Matrix {
      private final PoseStack ps;
      private final MultiBufferSource buffers;

      Matrix(PoseStack nullx, MultiBufferSource nullxx) {
         this.ps = nullx;
         this.buffers = nullxx;
      }

      void text(String var1, float var2, float var3, int var4) {
         RiftDisplayRenderer.this.font.drawInBatch(var1, var2, var3, var4, false, this.ps.last().pose(), this.buffers, DisplayMode.POLYGON_OFFSET, 0, 15728880);
      }
   }
}
