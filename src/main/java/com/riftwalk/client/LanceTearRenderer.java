package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.entity.LanceTearEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class LanceTearRenderer extends EntityRenderer<LanceTearEntity> {
   private static final float[] HOT = new float[]{1.0F, 0.82F, 0.68F};
   private static final float[] DEEP = new float[]{0.95F, 0.12F, 0.04F};
   private final RiftCrack crack = new RiftCrack();

   public LanceTearRenderer(Context var1) {
      super(var1);
   }

   public boolean shouldRender(LanceTearEntity var1, Frustum var2, double var3, double var5, double var7) {
      return var1.distanceToSqr(var3, var5, var7) < 25600.0;
   }

   public static float envelope(float var0) {
      int var1 = 24;
      if (var0 < 0.0F || var0 >= var1) {
         return 0.0F;
      }

      if (var0 < 4.0F) {
         return 1.35F - 0.35F * var0 / 4.0F;
      }

      float var2 = 0.9F + 0.1F * Mth.sin(var0 * 2.3F) * Mth.sin(var0 * 0.9F);
      if (var0 > var1 - 7) {
         var2 *= (var1 - var0) / 7.0F;
      }

      return var2;
   }

   public void render(LanceTearEntity var1, float var2, float var3, PoseStack var4, MultiBufferSource var5, int var6) {
      float var7 = var1.age() + var3;
      int var8 = var1.getFireAt();
      Vector3f var9 = var1.getBeam();
      Vec3 var10 = new Vec3(var9.x, var9.y, var9.z);
      float var11 = Mth.clamp(var7 / Math.max(4.0F, var8 * 0.7F), 0.0F, 1.0F);
      float var12 = Mth.clamp((var7 - (var8 - 14)) / 14.0F, 0.0F, 1.0F);
      boolean var13 = var1.isCollapsed();
      float var14 = var13 ? 0.3F : (var7 < var8 ? 0.45F * smooth(var12) : 1.0F);
      float var15 = Mth.clamp((var7 - var1.closeFrom()) / 12.0F, 0.0F, 1.0F);
      var14 *= 1.0F - smooth(var15);
      float var16 = 1.0F - Mth.clamp((var7 - var1.closeFrom() - 12.0F) / 6.0F, 0.0F, 1.0F);
      if (!(var16 <= 0.0F)) {
         boolean var17 = var1.isExit();
         float var18 = var17 ? 1.6F : 2.3F;
         float var19 = var17 ? 0.52F : 0.72F;
         float var20 = Math.max(0.55F, var19 * 0.45F);
         int var21 = var1.getUUID().hashCode();
         float var22 = LanceImpact.beamTime(var7 - var8);
         float var23 = var13 ? 0.0F : envelope(var22);
         float var24 = var7 < var8 ? 0.1F + 0.5F * var12 : (var23 > 0.0F ? 0.35F : 0.12F);
         var4.pushPose();
         double var25 = Math.sqrt(var10.x * var10.x + var10.z * var10.z);
         var4.mulPose(Axis.YP.rotation((float)Math.atan2(var10.x, var10.z)));
         var4.mulPose(Axis.XP.rotation((float)(-Math.atan2(var10.y, var25))));
         float var27 = var22 >= 0.0F && var22 < 6.0F ? 1.0F - var22 / 6.0F : 0.0F;
         var4.scale(1.0F + 0.25F * var27, 1.0F + 0.25F * var27, 1.0F);
         Matrix4f var28 = var4.last().pose();
         this.crack.build(var21, var19, var18, var11, var14, var7, var24);
         float[][] var29 = this.crack.shards(var21, var19, Math.max(var14, 0.2F * var11), var7);
         VertexConsumer var30 = var5.getBuffer(RenderType.debugQuads());
         float var31 = Mth.clamp(var23, 0.0F, 1.0F);
         float var32 = Mth.lerp(var31, 0.05F, 1.0F);
         float var33 = Mth.lerp(var31, 0.005F, 0.55F);
         float var34 = Mth.lerp(var31, 0.003F, 0.3F);
         this.crack.fillDark(var30, var28, var32, var33, var34);
         if (var14 > 0.05F) {
            for (float[] var38 : var29) {
               RiftCrack.shardDark(var30, var28, var38, 0.04F, 0.005F, 0.003F);
            }
         }

         VertexConsumer var43 = LateGlow.glow();
         float var44 = 0.8F + 0.2F * Mth.sin(var7 * 2.7F) * Mth.sin(var7 * 1.3F + 1.0F);
         this.crack.edges(var43, var28, var20, HOT, DEEP, var44, var16 * (0.75F + 0.25F * var11), var14);
         this.crack.branches(var43, var28, var21, var19, var18, var11 * var16, var20, HOT, var16);
         this.crack.crackle(var43, var28, var21, var7, var20, var7 < var8 ? 2 + (int)(var12 * 6.0F) : 4, Math.max(var14, 0.6F * var11));
         if (var14 > 0.05F) {
            for (float[] var40 : var29) {
               RiftCrack.shardRim(var43, var28, var40, var20, HOT, 0.9F * var14);
            }
         }

         if (var15 > 0.0F && var15 < 1.0F) {
            for (int var47 = 0; var47 < 14; var47++) {
               float var51 = var47 / 14.0F;
               float var54 = 1.0F - Math.abs(var51 - 0.5F) * 2.0F;
               if (!(var54 > var15 * 1.2F)) {
                  RiftCrack.line(
                     var43,
                     var28,
                     this.crack.sx[var47],
                     this.crack.sy[var47],
                     this.crack.sx[var47 + 1],
                     this.crack.sy[var47 + 1],
                     0.06F * var20,
                     RiftCrack.WHITE,
                     (1.0F - var15 * 0.6F) * var16
                  );
               }
            }
         }

         var4.popPose();
         if (var17 && var23 > 0.0F) {
            Matrix4f var48 = var4.last().pose();
            Vec3 var52 = this.entityRenderDispatcher.camera.getPosition().subtract(var1.getPosition(var3));
            lance(var43, var48, Vec3.ZERO, var10, var52, var23, var7);
         }

         super.render(var1, var2, var3, var4, var5, var6);
      }
   }

   /**
    * The lance beam, from start to end in the renderer's space, camera at cam. 2.105: the reference beam from the
    * webtoon study (Fx.beam): soft stacked bands in the lance's heat ramp with a white core and fine strands,
    * a little wider than the 2.95 beam so it reads at a distance, plus a hot disc where it lands.
    */
   public static void lance(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6) {
      Vec3 var7 = var3.subtract(var2);
      if (var7.lengthSqr() < 1.0E-6) {
         return;
      }
      float var12 = 0.9F + 0.1F * Mth.sin(var6 * 5.3F);
      Fx.beam(var0, var1, var4, var2, var3, 0.24F * var5, Fx.LANCE_RAMP, var12, var6, true);
      Vec3 var31 = var4.subtract(var3).normalize();
      Vec3 var33 = var31.cross(new Vec3(0.0, 1.0, 0.0));
      var33 = var33.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : var33.normalize();
      Vec3 var36 = var33.cross(var31).normalize();
      disc(var0, var1, var3, var33, var36, 0.0F, 0.9F * var5, 1.0F, 0.9F, 0.75F, 0.8F * var5, 0.0F);
   }

   private static void quad(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8) {
      v(var0, var1, var2.subtract(var4), var5, var6, var7, 0.0F);
      v(var0, var1, var2, var5, var6, var7, var8);
      v(var0, var1, var3, var5, var6, var7, var8);
      v(var0, var1, var3.subtract(var4), var5, var6, var7, 0.0F);
      v(var0, var1, var2, var5, var6, var7, var8);
      v(var0, var1, var2.add(var4), var5, var6, var7, 0.0F);
      v(var0, var1, var3.add(var4), var5, var6, var7, 0.0F);
      v(var0, var1, var3, var5, var6, var7, var8);
   }

   private static void disc(
      VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8, float var9, float var10, float var11
   ) {
      int var12 = 20;

      for (int var13 = 0; var13 < var12; var13++) {
         double var14 = var13 * Math.PI * 2.0 / var12;
         double var16 = (var13 + 1) * Math.PI * 2.0 / var12;
         Vec3 var18 = var3.scale(Math.cos(var14)).add(var4.scale(Math.sin(var14)));
         Vec3 var19 = var3.scale(Math.cos(var16)).add(var4.scale(Math.sin(var16)));
         v(var0, var1, var2.add(var18.scale(var5)), var7, var8, var9, var10);
         v(var0, var1, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var0, var1, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var0, var1, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var0, var1, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var0, var1, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var0, var1, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var0, var1, var2.add(var18.scale(var5)), var7, var8, var9, var10);
      }
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float var3, float var4, float var5, float var6) {
      var0.addVertex(var1, (float)var2.x, (float)var2.y, (float)var2.z).setColor(var3, var4, var5, var6);
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   public ResourceLocation getTextureLocation(LanceTearEntity var1) {
      return TextureAtlas.LOCATION_BLOCKS;
   }
}
