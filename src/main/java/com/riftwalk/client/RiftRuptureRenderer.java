package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.entity.RiftRuptureEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class RiftRuptureRenderer extends EntityRenderer<RiftRuptureEntity> {
   private static final float[] HOT = new float[]{0.86F, 0.72F, 1.0F};
   private static final float[] DEEP = new float[]{0.5F, 0.12F, 0.95F};
   private static final float[][] FORKS = new float[][]{{0.5F, 0.45F, -0.95F, 0.42F}, {-0.3F, -0.4F, 0.8F, 0.5F}, {-0.7F, 0.3F, -0.6F, 0.3F}};
   private final RiftCrack crack = new RiftCrack();

   public RiftRuptureRenderer(Context var1) {
      super(var1);
   }

   public boolean shouldRender(RiftRuptureEntity var1, Frustum var2, double var3, double var5, double var7) {
      return var1.distanceToSqr(var3, var5, var7) < 65536.0;
   }

   public void render(RiftRuptureEntity var1, float var2, float var3, PoseStack var4, MultiBufferSource var5, int var6) {
      long var7 = var1.level().getGameTime();
      float var9 = (float)Math.max(0L, var7 - var1.born()) + var3;
      float var10 = (float)(var1.closeAt() - var7) - var3;
      float var11 = smooth(Mth.clamp(var9 / 50.0F, 0.0F, 1.0F));
      float var12 = smooth(Mth.clamp(var10 / 120.0F, 0.0F, 1.0F));
      if (!(var12 <= 0.0F)) {
         float var13 = Mth.clamp(var9 / 25.0F, 0.0F, 1.0F);
         float var14 = var11 * var12;
         float var15 = var9;
         float var16 = 0.1F + 0.5F * (1.0F - var11) + 0.35F * (1.0F - var12);
         int var17 = var1.getUUID().hashCode();
         float var18 = 0.82F + 0.18F * Mth.sin(var15 * 1.9F) * Mth.sin(var15 * 0.7F + 1.0F);
         float var19 = Mth.clamp(1.0F - var9 / 30.0F, 0.0F, 1.0F);
         float var20 = Math.min(1.0F, 0.55F + 0.45F * var13) * (0.4F + 0.6F * var12);
         var4.pushPose();
         var4.mulPose(Axis.YP.rotationDegrees(-var1.getYRot()));
         this.part(var4, var5, var17, 4.6F, 13.0F, var13, var14, var15, var16, var18, var20, 1.6F + var19 * 2.0F, 10);

         for (int var21 = 0; var21 < FORKS.length; var21++) {
            float[] var22 = FORKS[var21];
            float var23 = Mth.clamp((var9 - 12.0F - var21 * 8) / 30.0F, 0.0F, 1.0F);
            if (!(var23 <= 0.0F)) {
               var4.pushPose();
               var4.translate(var22[1] * 4.6F, var22[0] * 13.0F, 0.03F * (var21 + 1));
               var4.mulPose(Axis.ZP.rotation(var22[2]));
               this.part(
                  var4,
                  var5,
                  var17 + 977 * (var21 + 1),
                  4.6F * var22[3],
                  13.0F * var22[3],
                  var23,
                  var14 * smooth(var23),
                  var15 + var21 * 40,
                  var16,
                  var18,
                  var20,
                  1.1F,
                  5
               );
               var4.popPose();
            }
         }

         var4.popPose();
         super.render(var1, var2, var3, var4, var5, var6);
      }
   }

   private void part(
      PoseStack var1,
      MultiBufferSource var2,
      int var3,
      float var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      float var12,
      int var13
   ) {
      Matrix4f var14 = var1.last().pose();
      this.crack.build(var3, var4, var5, var6, var7, var8, var9);
      float[][] var15 = this.crack.shards(var3, var4, Math.max(var7, 0.2F * var6), var8);
      VertexConsumer var16 = var2.getBuffer(RenderType.endPortal());
      this.crack.fillVoid(var16, var14);
      if (var7 > 0.05F) {
         for (float[] var20 : var15) {
            RiftCrack.shardVoid(var16, var14, var20);
         }
      }

      VertexConsumer var22 = LateGlow.glow();
      this.crack.edges(var22, var14, var12, HOT, DEEP, var10, var11, var7);
      this.crack.branches(var22, var14, var3, var4, var5, var6, var12, HOT, var11);
      this.crack.crackle(var22, var14, var3, var8, var12, var13, Math.max(var7, 0.6F * var6));
      if (var7 > 0.05F) {
         for (float[] var21 : var15) {
            RiftCrack.shardRim(var22, var14, var21, var12, HOT, 0.9F * var7);
         }
      }
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   public ResourceLocation getTextureLocation(RiftRuptureEntity var1) {
      return TextureAtlas.LOCATION_BLOCKS;
   }
}
