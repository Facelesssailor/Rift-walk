package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.RiftAnchorBlockEntity;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.machine.SkyRifts.Rift;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class RiftAnchorRenderer implements BlockEntityRenderer<RiftAnchorBlockEntity> {
   public RiftAnchorRenderer(Context var1) {
   }

   public void render(RiftAnchorBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (var1.getLevel() != null) {
         BlockPos var7 = var1.getBlockPos();
         double[] var8 = new double[1];
         Rift var9 = RiftAnchorBlockEntity.over(SkyRifts.client(var1.getLevel()), var7, var8);
         if (var9 != null) {
            float var10 = (float)var1.getLevel().getGameTime() + var2;
            float var11 = Mth.clamp((var9.open() - 0.6F) / 0.3F, 0.0F, 1.0F);
            VertexConsumer var12 = LateGlow.glow();
            Matrix4f var13 = var3.last().pose();
            Vec3 var14 = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(var7.getX(), var7.getY(), var7.getZ());
            float var15 = 1.02F;
            float var16 = (float)(var8[0] - var7.getY());
            float[] var17 = new float[]{0.45F, 0.75F, 1.0F};
            float[] var18 = new float[]{0.8F, 0.92F, 1.0F};
            float[] var19 = new float[]{0.0F, 0.0F, 0.0F};
            float var20 = 0.75F + 0.25F * Mth.sin(var10 * 0.25F);
            ring(var12, var13, var15 + 0.02F, 0.9F, 0.18F, var18, 0.85F * var11 * var20);
            ring(var12, var13, var15 + 0.01F, 1.5F, 0.35F, var17, 0.25F * var11);
            int var21 = 26;

            for (int var22 = 0; var22 < var21; var22++) {
               float var23 = Mth.frac(var10 * 0.008F + (float)var22 / var21);
               float var24 = var15 + 0.3F + (var16 - var15) * var23 * var23;
               ring(
                  var12,
                  var13,
                  var24,
                  1.0F + 0.3F * var23,
                  0.12F,
                  var22 % 3 == 0 ? var18 : var17,
                  0.5F * var11 * (1.0F - var23) * Math.min(1.0F, var23 * 30.0F)
               );
            }

            Vec3 var26 = new Vec3(0.5, var15, 0.5);
            Vec3 var27 = new Vec3(0.5, var16, 0.5);
            Vec3 var28 = var27.subtract(var26).cross(var26.subtract(var14));
            if (var28.lengthSqr() > 1.0E-6) {
               var28 = var28.normalize().scale(1.1);
               float var25 = 0.08F * var11;
               v(var12, var13, var26.subtract(var28), var19, 0.0F);
               v(var12, var13, var27.subtract(var28), var19, 0.0F);
               v(var12, var13, var27, var17, var25);
               v(var12, var13, var26, var17, var25);
               v(var12, var13, var26, var17, var25);
               v(var12, var13, var27, var17, var25);
               v(var12, var13, var27.add(var28), var19, 0.0F);
               v(var12, var13, var26.add(var28), var19, 0.0F);
            }
         }
      }
   }

   private static void ring(VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float[] var5, float var6) {
      if (!(var6 <= 0.003F)) {
         float[] var7 = new float[]{0.0F, 0.0F, 0.0F};
         int var8 = 32;

         for (int var9 = 0; var9 < var8; var9++) {
            double var10 = var9 * Math.PI * 2.0 / var8;
            double var12 = (var9 + 1) * Math.PI * 2.0 / var8;
            Vec3 var14 = p(var10, var3, var2);
            Vec3 var15 = p(var12, var3, var2);
            Vec3 var16 = p(var10, var3 - var4, var2);
            Vec3 var17 = p(var12, var3 - var4, var2);
            Vec3 var18 = p(var10, var3 + var4, var2);
            Vec3 var19 = p(var12, var3 + var4, var2);
            v(var0, var1, var16, var7, 0.0F);
            v(var0, var1, var17, var7, 0.0F);
            v(var0, var1, var15, var5, var6);
            v(var0, var1, var14, var5, var6);
            v(var0, var1, var14, var5, var6);
            v(var0, var1, var15, var5, var6);
            v(var0, var1, var19, var7, 0.0F);
            v(var0, var1, var18, var7, 0.0F);
         }
      }
   }

   private static Vec3 p(double var0, double var2, double var4) {
      return new Vec3(0.5 + Math.cos(var0) * var2, var4, 0.5 + Math.sin(var0) * var2);
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float[] var3, float var4) {
      TwoSided.v(var0, var1, var2, var3, var4);
   }

   public boolean shouldRenderOffScreen(RiftAnchorBlockEntity var1) {
      return true;
   }

   public int getViewDistance() {
      return 320;
   }

   public AABB getRenderBoundingBox(RiftAnchorBlockEntity var1) {
      BlockPos var2 = var1.getBlockPos();
      return new AABB(var2.getX() - 2, var2.getY(), var2.getZ() - 2, var2.getX() + 3, var2.getY() + 320, var2.getZ() + 3);
   }
}
