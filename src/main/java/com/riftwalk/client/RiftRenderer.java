package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.entity.RiftEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class RiftRenderer extends EntityRenderer<RiftEntity> {
   private static final int SEGMENTS = 36;
   private static final float[] WHITE = new float[]{1.0F, 1.0F, 1.0F};
   private final float[] ox = new float[37];
   private final float[] oy = new float[37];
   private final float[] hotMix = new float[3];
   private final float[] deepMix = new float[3];
   private final RiftCrack crack = new RiftCrack();

   public RiftRenderer(Context var1) {
      super(var1);
   }


   public void render(RiftEntity var1, float var2, float var3, PoseStack var4, MultiBufferSource var5, int var6) {
      float var7 = var1.getOpenness(var3);
      if (!(var7 <= 0.01F)) {
         float var8 = var1.tickCount + var3;
         float var9 = Mth.clamp(var7 / 0.4F, 0.0F, 1.0F);
         float var10 = smooth(Mth.clamp((var7 - 0.3F) / 0.7F, 0.0F, 1.0F));
         float var11 = 1.0F + 0.04F * Mth.sin(var8 * 0.3F) + 0.02F * Mth.sin(var8 * 1.3F);
         boolean var12 = var1.isGrand();
         float var13 = var1.halfHeight();
         if (var1.isMachine() && var1.closingSeen()) {
            // 2.147: back to sealing, as it was first meant: the tear narrows to a bright seam (the first two thirds of
            // the close), then the seam zips shut from both ends to nothing. 2.137 had replaced this with the whole tear
            // shrinking to a point, which the owner did not want. It cannot swell back open part-way any more (the
            // closing latch of 2.137 stays), and the idle breathing of the width is held still while it seals
            float c = Mth.clamp(var7, 0.0F, 1.0F);
            var9 = 1.0F;
            var10 = smooth(Mth.clamp((c - 0.35F) / 0.65F, 0.0F, 1.0F));
            float zip = Mth.clamp(c / 0.35F, 0.0F, 1.0F);
            var13 *= zip * zip * (3.0F - 2.0F * zip);
            var11 = 1.0F;
         }
         float var14 = var1.halfWidth() * var11;
         float var15 = Math.max(0.55F, var14 * 0.45F);
         int var16 = var1.getUUID().hashCode();
         float var17 = var1.instability();
         var4.pushPose();
         var4.translate(0.0F, var1.halfHeight(), 0.0F);
         if (var17 > 0.0F) {
            // 2.129: was a 7 rad/tick shake, faster than the frame rate can show, so it read as a random twitch. Now a
            // slow drift made of three unrelated waves, with a heavier sway now and then
            float lurch = 0.5F + 0.5F * Mth.sin(var8 * 0.043F + 1.3F);
            lurch = lurch * lurch * lurch;
            float dx = (0.55F * Mth.sin(var8 * 0.31F) + 0.3F * Mth.sin(var8 * 0.47F + 2.1F) + 0.15F * Mth.sin(var8 * 0.83F + 0.7F)) * (0.6F + 0.9F * lurch);
            float dy = (0.55F * Mth.sin(var8 * 0.27F + 1.0F) + 0.3F * Mth.sin(var8 * 0.53F + 4.0F) + 0.15F * Mth.sin(var8 * 0.91F)) * (0.6F + 0.9F * lurch);
            var4.translate(dx * 0.1F * var17, dy * 0.12F * var17, 0.0F);
         }

         float var18 = var1.isMachine() || com.riftwalk.RiftConfig.get(com.riftwalk.RiftConfig.ONE_SIDED_RIFTS) ? var1.getYRot() : this.entityRenderDispatcher.camera.getYRot();
         var4.mulPose(Axis.YP.rotationDegrees(-var18));
         Matrix4f var19 = var4.last().pose();
         this.crack.build(var16, var14, var13, var9, var10, var8, var17);

         for (int var20 = 0; var20 <= 36; var20++) {
            float var21 = (float) (Math.PI * 2) * (var20 % 36) / 36.0F;
            this.ox[var20] = Mth.sin(var21) * var14 * 1.15F;
            this.oy[var20] = Mth.cos(var21) * var13;
         }

         float[][] var33 = this.crack.shards(var16, var14, var10, var8);
         float[] var22;
         float[] var34;
         if (var1.isMachine()) {
            var34 = new float[]{0.8F, 1.0F, 1.0F};
            var22 = var1.isDimensional() ? new float[]{0.5F, 0.2F, 1.0F} : new float[]{0.1F, 0.55F, 1.0F};
         } else if (var12) {
            var34 = new float[]{1.0F, 0.96F, 0.78F};
            var22 = var1.isDimensional() ? new float[]{1.0F, 0.35F, 0.15F} : new float[]{1.0F, 0.62F, 0.12F};
         } else if (var1.isDimensional()) {
            var34 = new float[]{1.0F, 0.8F, 0.45F};
            var22 = new float[]{0.9F, 0.15F, 0.35F};
         } else if (var1.isExit()) {
            var34 = new float[]{0.75F, 0.92F, 1.0F};
            var22 = new float[]{0.35F, 0.25F, 1.0F};
         } else {
            var34 = new float[]{1.0F, 0.6F, 1.0F};
            var22 = new float[]{0.55F, 0.1F, 0.95F};
         }

         float var23 = 0.85F + 0.15F * Mth.sin(var8 * 0.41F) * Mth.sin(var8 * 0.17F);
         if (var17 > 0.0F) {
            float var24 = var17 * (0.55F + 0.45F * Mth.sin(var8 * 0.9F));
            this.hotMix[0] = Mth.lerp(var24, var34[0], 1.0F);
            this.hotMix[1] = Mth.lerp(var24, var34[1], 0.55F);
            this.hotMix[2] = Mth.lerp(var24, var34[2], 0.4F);
            this.deepMix[0] = Mth.lerp(var24, var22[0], 1.0F);
            this.deepMix[1] = Mth.lerp(var24, var22[1], 0.12F);
            this.deepMix[2] = Mth.lerp(var24, var22[2], 0.1F);
            var34 = this.hotMix;
            var22 = this.deepMix;
            var23 *= 1.0F - 0.45F * var17 * Math.abs(Mth.sin(var8 * 0.61F) * Mth.sin(var8 * 0.37F + 2.0F));
         }

         VertexConsumer var35 = var5.getBuffer(RenderType.endPortal());
         this.crack.fillVoid(var35, var19);
         if (var10 > 0.05F) {
            for (float[] var28 : var33) {
               RiftCrack.shardVoid(var35, var19, var28);
            }
         }

         float[][] var36 = var12 && !var1.isMachine() ? grandShards(var14, var13, var7, var8) : null;
         if (var36 != null) {
            for (float[] var29 : var36) {
               posQuad(var35, var19, var29[0], var29[1], var29[2], var29[3], var29[4], var29[5], var29[6], var29[7]);
            }
         }

         VertexConsumer var38 = LateGlow.glow();
         this.crack.edges(var38, var19, var15, var34, var22, var23, Math.min(1.0F, var7 * 1.5F), var10);
         this.crack.branches(var38, var19, var16, var14, var13, Math.min(1.0F, var9 * 1.2F), var15, var34, Math.min(1.0F, var7 * 1.5F));
         this.crack.crackle(var38, var19, var16, var8, var15, (var12 && !var1.isMachine() ? 6 : 3) + (int)(var17 * 8.0F), var10);
         // 2.136: the gold strands were taken off machine rifts (the user wants them on the Spire's sky rift only)
         if (var10 > 0.05F) {
            for (float[] var30 : var33) {
               RiftCrack.shardRim(var38, var19, var30, var15, var34, 0.9F * var10);
            }
         }

         if (var36 != null) {
            renderGrandExtras(var38, var19, this.ox, this.oy, var36, var7, var8, var34, var22, var23);
         }

         float var41 = var8;
         float var44 = var12 ? 50.0F : 22.0F;
         if (var41 < var44) {
            float var46 = 1.2F + var41 * (var12 ? 0.25F : 0.35F);
            float var48 = 1.0F - var41 / var44;
            ringBand(var38, var19, this.ox, this.oy, var46, var46 + 0.25F, var46 + 0.5F, var34, 0.8F * var48);
         }

         float var47 = var12 ? 90.0F : 30.0F;
         if (var41 < var47 && !var1.isClosing()) {
            float var49 = 1.0F - var41 / var47;
            float var31 = (0.7F * var49 + 0.05F) * (var12 ? 4.0F : 1.0F);
            float var32 = var12 ? 240.0F : 60.0F;
            colQuad(
               var38,
               var19,
               -var31,
               var13,
               var34,
               0.9F * var49,
               var31,
               var13,
               var34,
               0.9F * var49,
               var31 * 0.3F,
               var32,
               var22,
               0.0F,
               -var31 * 0.3F,
               var32,
               var22,
               0.0F
            );
            colQuad(
               var38,
               var19,
               -var31,
               -var13,
               var34,
               0.6F * var49,
               var31,
               -var13,
               var34,
               0.6F * var49,
               var31 * 0.3F,
               -var13 - 4.0F,
               var22,
               0.0F,
               -var31 * 0.3F,
               -var13 - 4.0F,
               var22,
               0.0F
            );
         }

         var4.popPose();
         super.render(var1, var2, var3, var4, var5, var6);
      }
   }

   private static float[][] grandShards(float var0, float var1, float var2, float var3) {
      int var4 = 9;
      float var5 = Math.max(var0, 0.6F) * 3.4F;
      float var6 = var1 * 0.95F;
      float[][] var7 = new float[var4][];

      for (int var8 = 0; var8 < var4; var8++) {
         float var9 = var3 * 0.05F + var8 * ((float) (Math.PI * 2) / var4);
         float var10 = Mth.cos(var9) * var5 * var2;
         float var11 = Mth.sin(var9) * var6 * var2;
         float var12 = 1.1F * var2;
         float var13 = 0.4F * var2;
         float var14 = var9 * 1.5F;
         float var15 = Mth.cos(var14);
         float var16 = Mth.sin(var14);
         var7[var8] = new float[]{
            var10 - var16 * var12,
            var11 + var15 * var12,
            var10 + var15 * var13,
            var11 + var16 * var13,
            var10 + var16 * var12,
            var11 - var15 * var12,
            var10 - var15 * var13,
            var11 - var16 * var13,
            var10,
            var11
         };
      }

      return var7;
   }

   private static void renderGrandExtras(
      VertexConsumer var0, Matrix4f var1, float[] var2, float[] var3, float[][] var4, float var5, float var6, float[] var7, float[] var8, float var9
   ) {
      for (int var10 = 0; var10 < 3; var10++) {
         float var11 = 1.6F + var10 * 0.55F + 0.12F * Mth.sin(var6 * (0.15F + var10 * 0.07F) + var10);
         ringBand(var0, var1, var2, var3, var11, var11 + 0.06F, var11 + 0.14F, var10 == 1 ? WHITE : var7, 0.55F * var5 * var9);
      }

      for (float[] var13 : var4) {
         line(var0, var1, var13[0], var13[1], var13[2], var13[3], 0.09F, var7, 0.9F * var5);
         line(var0, var1, var13[2], var13[3], var13[4], var13[5], 0.09F, var7, 0.9F * var5);
         line(var0, var1, var13[4], var13[5], var13[6], var13[7], 0.09F, var7, 0.9F * var5);
         line(var0, var1, var13[6], var13[7], var13[0], var13[1], 0.09F, var7, 0.9F * var5);
         line(var0, var1, var13[8], var13[9], var13[8] * 0.25F, var13[9] * 0.25F, 0.035F, var8, 0.45F * var5 * var9);
      }
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private static void ring(
      VertexConsumer var0, Matrix4f var1, float[] var2, float[] var3, float var4, float var5, float[] var6, float var7, float[] var8, float var9
   ) {
      for (int var10 = 0; var10 < 36; var10++) {
         float var11 = var2[var10] * var4;
         float var12 = var3[var10] * var4;
         float var13 = var2[var10 + 1] * var4;
         float var14 = var3[var10 + 1] * var4;
         float var15 = var2[var10 + 1] * var5;
         float var16 = var3[var10 + 1] * var5;
         float var17 = var2[var10] * var5;
         float var18 = var3[var10] * var5;
         colQuad(var0, var1, var11, var12, var6, var7, var13, var14, var6, var7, var15, var16, var8, var9, var17, var18, var8, var9);
      }
   }

   private static void ringBand(VertexConsumer var0, Matrix4f var1, float[] var2, float[] var3, float var4, float var5, float var6, float[] var7, float var8) {
      ring(var0, var1, var2, var3, var4, var5, var7, 0.0F, var7, var8);
      ring(var0, var1, var2, var3, var5, var6, var7, var8, var7, 0.0F);
   }

   private static void line(VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float var5, float var6, float[] var7, float var8) {
      float var9 = var4 - var2;
      float var10 = var5 - var3;
      float var11 = Mth.sqrt(var9 * var9 + var10 * var10);
      if (!(var11 < 1.0E-4F)) {
         float var12 = -var10 / var11 * var6;
         float var13 = var9 / var11 * var6;
         colQuad(
            var0,
            var1,
            var2 - var12,
            var3 - var13,
            var7,
            var8,
            var2 + var12,
            var3 + var13,
            var7,
            var8,
            var4 + var12,
            var5 + var13,
            var7,
            var8,
            var4 - var12,
            var5 - var13,
            var7,
            var8
         );
      }
   }

   private static void posQuad(
      VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9
   ) {
      var0.addVertex(var1, var2, var3, 0.0F);
      var0.addVertex(var1, var4, var5, 0.0F);
      var0.addVertex(var1, var6, var7, 0.0F);
      var0.addVertex(var1, var8, var9, 0.0F);
      var0.addVertex(var1, var8, var9, 0.0F);
      var0.addVertex(var1, var6, var7, 0.0F);
      var0.addVertex(var1, var4, var5, 0.0F);
      var0.addVertex(var1, var2, var3, 0.0F);
   }

   private static void colQuad(
      VertexConsumer var0,
      Matrix4f var1,
      float var2,
      float var3,
      float[] var4,
      float var5,
      float var6,
      float var7,
      float[] var8,
      float var9,
      float var10,
      float var11,
      float[] var12,
      float var13,
      float var14,
      float var15,
      float[] var16,
      float var17
   ) {
      float var18 = 0.001F;
      var0.addVertex(var1, var2, var3, var18).setColor(var4[0], var4[1], var4[2], var5);
      var0.addVertex(var1, var6, var7, var18).setColor(var8[0], var8[1], var8[2], var9);
      var0.addVertex(var1, var10, var11, var18).setColor(var12[0], var12[1], var12[2], var13);
      var0.addVertex(var1, var14, var15, var18).setColor(var16[0], var16[1], var16[2], var17);
      var0.addVertex(var1, var14, var15, -var18).setColor(var16[0], var16[1], var16[2], var17);
      var0.addVertex(var1, var10, var11, -var18).setColor(var12[0], var12[1], var12[2], var13);
      var0.addVertex(var1, var6, var7, -var18).setColor(var8[0], var8[1], var8[2], var9);
      var0.addVertex(var1, var2, var3, -var18).setColor(var4[0], var4[1], var4[2], var5);
   }

   public ResourceLocation getTextureLocation(RiftEntity var1) {
      return TextureAtlas.LOCATION_BLOCKS;
   }
}
