package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public final class RiftCrack {
   public static final int K = 15;
   public static final int E = 29;
   public final float[] sx = new float[15];
   public final float[] sy = new float[15];
   public final float[] w = new float[15];
   public final float[] rr = new float[15];
   public final float[] nx = new float[15];
   public final float[] ny = new float[15];
   public final float[] lx = new float[29];
   public final float[] ly = new float[29];
   public final float[] rx = new float[29];
   public final float[] ry = new float[29];
   private final float[] lnx = new float[29];
   private final float[] lny = new float[29];
   private final float[] rnx = new float[29];
   private final float[] rny = new float[29];
   public float reach;
   static final float[] WHITE = new float[]{1.0F, 1.0F, 1.0F};

   static float hash(int var0, int var1) {
      int var2 = var0 * 73856093 ^ var1 * 19349663;
      var2 ^= var2 >>> 13;
      var2 *= 1540483477;
      var2 ^= var2 >>> 15;
      return (var2 & 65535) / 65536.0F;
   }

   public void build(int var1, float var2, float var3, float var4, float var5, float var6, float var7) {
      int var8 = 1;

      for (int var9 = 0; var9 < 15; var9++) {
         float var10 = var9 / 14.0F;
         float var11 = hash(var1, var9 * 7 + 1);
         float var12 = hash(var1, var9 * 7 + 2);
         float var13 = hash(var1, var9 * 7 + 3);
         float var14 = var10 + (var9 > 0 && var9 < 14 ? (var13 - 0.5F) * 0.5F / 14.0F : 0.0F);
         this.sy[var9] = var3 * (1.0F - 2.0F * var14);
         float var15 = 0.35F + 0.65F * Mth.sin((float) Math.PI * var10);
         if (hash(var1, var9 * 7 + 4) < 0.7F) {
            var8 = -var8;
         }

         this.sx[var9] = var2 * 0.42F * var8 * (0.15F + 0.85F * var11 * var11) * var15 + var7 * var2 * 0.25F * (0.65F * Mth.sin(var6 * 0.33F - var9 * 0.55F) + 0.35F * Mth.sin(var6 * 0.71F + var9 * 0.9F + 1.7F));
         float var16 = 1.0F - Math.abs(var10 - 0.5F) * 2.0F;
         float var17 = Mth.clamp((var4 - (1.0F - var16)) / 0.12F, 0.0F, 1.0F);
         this.rr[var9] = var17;
         this.w[var9] = var2
            * (float)Math.pow(Mth.sin((float) Math.PI * var10), 0.85)
            * (0.5F + 0.5F * var12)
            * var5
            * var17
            * (1.0F + 0.04F * Mth.sin(var6 * 0.13F + var9 * 1.7F) + var7 * 0.3F * (0.7F * Mth.sin(var6 * 0.29F + var9 * 0.5F) + 0.3F * Mth.sin(var6 * 0.67F - var9 * 0.8F)));
      }

      for (int var18 = 0; var18 < 15; var18++) {
         int var20 = Math.max(0, var18 - 1);
         int var22 = Math.min(14, var18 + 1);
         float var24 = this.sx[var22] - this.sx[var20];
         float var26 = this.sy[var22] - this.sy[var20];
         float var28 = Mth.sqrt(var24 * var24 + var26 * var26);
         if (var28 < 1.0E-6F) {
            var28 = 1.0F;
         }

         this.nx[var18] = -var26 / var28;
         this.ny[var18] = var24 / var28;
      }

      for (int var19 = 0; var19 < 15; var19++) {
         this.lx[2 * var19] = this.sx[var19] + this.w[var19];
         this.ly[2 * var19] = this.sy[var19];
         this.rx[2 * var19] = this.sx[var19] - this.w[var19];
         this.ry[2 * var19] = this.sy[var19];
         if (var19 < 14) {
            float var21 = (this.sx[var19] + this.sx[var19 + 1]) / 2.0F;
            float var23 = (this.sy[var19] + this.sy[var19 + 1]) / 2.0F;
            float var25 = (this.w[var19] + this.w[var19 + 1]) / 2.0F;
            float var27 = 1.0F + 0.55F * (hash(var1, var19 * 13 + 5) - 0.35F);
            float var29 = 1.0F + 0.55F * (hash(var1, var19 * 13 + 6) - 0.35F);
            this.lx[2 * var19 + 1] = var21 + var25 * var27;
            this.ly[2 * var19 + 1] = var23;
            this.rx[2 * var19 + 1] = var21 - var25 * var29;
            this.ry[2 * var19 + 1] = var23;
         }
      }

      edgeNormals(this.lx, this.ly, this.lnx, this.lny, 1);
      edgeNormals(this.rx, this.ry, this.rnx, this.rny, -1);
      this.reach = Mth.clamp(var4, 0.0F, 1.0F);
   }

   private static void edgeNormals(float[] var0, float[] var1, float[] var2, float[] var3, int var4) {
      for (int var5 = 0; var5 < 29; var5++) {
         int var6 = Math.max(0, var5 - 1);
         int var7 = Math.min(28, var5 + 1);
         float var8 = var0[var7] - var0[var6];
         float var9 = var1[var7] - var1[var6];
         float var10 = Mth.sqrt(var8 * var8 + var9 * var9);
         if (var10 < 1.0E-6F) {
            var10 = 1.0F;
         }

         var2[var5] = -var9 / var10 * var4;
         var3[var5] = var8 / var10 * var4;
      }
   }

   private float edgeReach(int var1) {
      return this.rr[Math.min(14, Math.round(var1 / 2.0F))];
   }

   public void fillVoid(VertexConsumer var1, Matrix4f var2) {
      for (int var3 = 0; var3 < 28; var3++) {
         if (!(this.edgeReach(var3) <= 0.0F) || !(this.edgeReach(var3 + 1) <= 0.0F)) {
            posQuad(
               var1,
               var2,
               this.lx[var3],
               this.ly[var3],
               this.lx[var3 + 1],
               this.ly[var3 + 1],
               this.rx[var3 + 1],
               this.ry[var3 + 1],
               this.rx[var3],
               this.ry[var3]
            );
         }
      }
   }

   public void fillDark(VertexConsumer var1, Matrix4f var2, float var3, float var4, float var5) {
      for (int var6 = 0; var6 < 28; var6++) {
         if (!(this.edgeReach(var6) <= 0.0F) || !(this.edgeReach(var6 + 1) <= 0.0F)) {
            colQuad(
               var1,
               var2,
               this.lx[var6],
               this.ly[var6],
               var3,
               var4,
               var5,
               1.0F,
               this.lx[var6 + 1],
               this.ly[var6 + 1],
               var3,
               var4,
               var5,
               1.0F,
               this.rx[var6 + 1],
               this.ry[var6 + 1],
               var3,
               var4,
               var5,
               1.0F,
               this.rx[var6],
               this.ry[var6],
               var3,
               var4,
               var5,
               1.0F,
               0.0F
            );
         }
      }
   }

   public void edges(VertexConsumer var1, Matrix4f var2, float var3, float[] var4, float[] var5, float var6, float var7, float var8) {
      for (int var9 = 0; var9 < 2; var9++) {
         float[] var10 = var9 == 0 ? this.lx : this.rx;
         float[] var11 = var9 == 0 ? this.ly : this.ry;
         float[] var12 = var9 == 0 ? this.lnx : this.rnx;
         float[] var13 = var9 == 0 ? this.lny : this.rny;
         this.ribbon(var1, var2, var10, var11, var12, var13, 0.0F, 0.9F * var3, var5, 0.45F * var7, var5, 0.0F);
         this.ribbon(var1, var2, var10, var11, var12, var13, -0.04F * var3, 0.2F * var3, var4, 0.95F * var6 * var7, var5, 0.0F);
         this.ribbon(var1, var2, var10, var11, var12, var13, -0.035F * var3, 0.035F * var3, WHITE, 0.95F * var7, WHITE, 0.95F * var7);
      }

      if (var8 < 0.15F) {
         float var14 = 1.0F - var8 / 0.15F;

         for (int var15 = 0; var15 < 14; var15++) {
            if (!(this.rr[var15] <= 0.0F) && !(this.rr[var15 + 1] <= 0.0F)) {
               line(var1, var2, this.sx[var15], this.sy[var15], this.sx[var15 + 1], this.sy[var15 + 1], 0.05F * var3, WHITE, var14);
               line(var1, var2, this.sx[var15], this.sy[var15], this.sx[var15 + 1], this.sy[var15 + 1], 0.18F * var3, var4, 0.6F * var14);
            }
         }
      }
   }

   private void ribbon(
      VertexConsumer var1,
      Matrix4f var2,
      float[] var3,
      float[] var4,
      float[] var5,
      float[] var6,
      float var7,
      float var8,
      float[] var9,
      float var10,
      float[] var11,
      float var12
   ) {
      for (int var13 = 0; var13 < 28; var13++) {
         float var14 = this.edgeReach(var13);
         float var15 = this.edgeReach(var13 + 1);
         if (!(var14 <= 0.0F) || !(var15 <= 0.0F)) {
            colQuad(
               var1,
               var2,
               var3[var13] + var5[var13] * var7,
               var4[var13] + var6[var13] * var7,
               var9[0],
               var9[1],
               var9[2],
               var10 * var14,
               var3[var13 + 1] + var5[var13 + 1] * var7,
               var4[var13 + 1] + var6[var13 + 1] * var7,
               var9[0],
               var9[1],
               var9[2],
               var10 * var15,
               var3[var13 + 1] + var5[var13 + 1] * var8,
               var4[var13 + 1] + var6[var13 + 1] * var8,
               var11[0],
               var11[1],
               var11[2],
               var12 * var15,
               var3[var13] + var5[var13] * var8,
               var4[var13] + var6[var13] * var8,
               var11[0],
               var11[1],
               var11[2],
               var12 * var14,
               0.001F
            );
         }
      }
   }

   public void branches(VertexConsumer var1, Matrix4f var2, int var3, float var4, float var5, float var6, float var7, float[] var8, float var9) {
      if (!(var6 <= 0.01F)) {
         for (int var10 = 0; var10 < 9; var10++) {
            boolean var11 = (var10 & 1) == 1;
            int var12 = 2 + (int)(hash(var3, 300 + var10) * 25.0F);
            if (!(this.edgeReach(var12) < 1.0F)) {
               float var13 = var11 ? this.lx[var12] : this.rx[var12];
               float var14 = var11 ? this.ly[var12] : this.ry[var12];
               int var15 = Math.min(14, var12 / 2);
               float var16 = var11 ? 1.0F : -1.0F;
               float var17 = this.nx[var15] * var16;
               float var18 = this.ny[var15] * var16 + (hash(var3, 310 + var10) - 0.5F) * 1.2F;
               float var19 = Mth.sqrt(var17 * var17 + var18 * var18);
               var17 /= var19;
               var18 /= var19;
               int var20 = 3 + (int)(hash(var3, 320 + var10) * 3.0F);
               float var21 = (0.35F + 0.5F * hash(var3, 330 + var10)) * Math.max(var4, 0.6F) * 1.6F * var6;

               for (int var22 = 0; var22 < var20; var22++) {
                  float var23 = 1.0F - (float)var22 / var20;
                  float var24 = (hash(var3, 340 + var10 * 9 + var22) - 0.5F) * 1.1F;
                  float var25 = Mth.cos(var24);
                  float var26 = Mth.sin(var24);
                  float var27 = var17 * var25 - var18 * var26;
                  float var28 = var17 * var26 + var18 * var25;
                  var17 = var27;
                  var18 = var28;
                  float var29 = var21 / var20;
                  float var30 = var13 + var17 * var29;
                  float var31 = var14 + var18 * var29;
                  float var32 = 0.022F * var23 + 0.008F;
                  line(var1, var2, var13, var14, var30, var31, var32 * var7 * 2.2F, var8, 0.55F * var23 * var9);
                  line(var1, var2, var13, var14, var30, var31, var32 * var7 * 0.8F, WHITE, 0.9F * var23 * var9);
                  if (hash(var3, 360 + var10 * 9 + var22) < 0.45F) {
                     float var33 = (hash(var3, 370 + var10 * 9 + var22) - 0.5F) * 2.2F;
                     float var34 = var30 + (var17 * Mth.cos(var33) - var18 * Mth.sin(var33)) * var29 * 0.6F;
                     float var35 = var31 + (var17 * Mth.sin(var33) + var18 * Mth.cos(var33)) * var29 * 0.6F;
                     line(var1, var2, var30, var31, var34, var35, (0.012F * var23 + 0.004F) * var7, WHITE, 0.6F * var23 * var9);
                  }

                  var13 = var30;
                  var14 = var31;
               }
            }
         }

         if (!(this.reach < 0.98F)) {
            for (int var36 = 0; var36 < 2; var36++) {
               int var37 = var36 == 0 ? 0 : 14;
               float var38 = this.sx[var37];
               float var39 = this.sy[var37];
               float var40 = var36 == 0 ? 1.0F : -1.0F;
               float var41 = (hash(var3, 400 + var36) - 0.5F) * 0.6F;
               float var42 = var5 * 0.32F * var6;

               for (int var44 = 0; var44 < 4; var44++) {
                  float var46 = 1.0F - var44 / 4.0F;
                  var41 += (hash(var3, 410 + var36 * 7 + var44) - 0.5F) * 0.8F;
                  float var47 = Mth.sqrt(var41 * var41 + var40 * var40);
                  float var48 = var38 + var41 / var47 * var42 / 4.0F;
                  float var49 = var39 + var40 / var47 * var42 / 4.0F;
                  line(var1, var2, var38, var39, var48, var49, (0.03F * var46 + 0.008F) * var7 * 2.2F, var8, 0.55F * var46 * var9);
                  line(var1, var2, var38, var39, var48, var49, (0.03F * var46 + 0.008F) * var7 * 0.8F, WHITE, 0.9F * var46 * var9);
                  var38 = var48;
                  var39 = var49;
               }
            }
         }
      }
   }

   public void crackle(VertexConsumer var1, Matrix4f var2, int var3, float var4, float var5, int var6, float var7) {
      int var8 = (int)(var4 / 2.0F);

      for (int var9 = 0; var9 < var6; var9++) {
         boolean var10 = (var9 & 1) == 1;
         int var11 = (int)(hash(var3 + var8, 600 + var9) * 29.0F);
         if (!(this.edgeReach(var11) < 1.0F)) {
            float var12 = var10 ? this.lx[var11] : this.rx[var11];
            float var13 = var10 ? this.ly[var11] : this.ry[var11];

            for (int var14 = 0; var14 < 4; var14++) {
               float var15 = var12 + (hash(var3 + var8, 610 + var9 * 8 + var14) - 0.5F) * 0.5F * var5;
               float var16 = var13 + (hash(var3 + var8, 620 + var9 * 8 + var14) - 0.5F) * 0.5F * var5;
               line(var1, var2, var12, var13, var15, var16, 0.02F * var5, WHITE, 0.8F * var7);
               var12 = var15;
               var13 = var16;
            }
         }
      }
   }

   public float[][] shards(int var1, float var2, float var3, float var4) {
      float[][] var5 = new float[8][];

      for (int var6 = 0; var6 < 8; var6++) {
         boolean var7 = (var6 & 1) == 1;
         int var8 = 2 + (int)(hash(var1, 500 + var6) * 25.0F);
         float var9 = var7 ? this.lx[var8] : this.rx[var8];
         float var10 = var7 ? this.ly[var8] : this.ry[var8];
         int var11 = Math.min(14, var8 / 2);
         float var12 = var7 ? 1.0F : -1.0F;
         float var13 = (0.25F + 0.5F * hash(var1, 510 + var6)) * Math.max(var2, 0.5F) * (0.6F + 0.4F * Mth.sin(var4 * 0.02F + var6)) * var3;
         float var14 = var9 + this.nx[var11] * var12 * var13;
         float var15 = var10 + this.ny[var11] * var12 * var13 + 0.05F * Mth.sin(var4 * 0.05F + var6);
         float var16 = (0.1F + 0.16F * hash(var1, 520 + var6)) * Math.max(0.6F, var2 * 0.5F) * var3;
         float var17 = var4 * 0.01F * (var6 % 3 - 1) + var6;
         float var18 = Mth.cos(var17);
         float var19 = Mth.sin(var17);
         float[] var20 = new float[]{0.0F, var16, var16 * 0.8F, -var16 * 0.6F, -var16 * 0.7F, -var16 * 0.4F};
         float[] var21 = new float[6];

         for (int var22 = 0; var22 < 3; var22++) {
            var21[2 * var22] = var14 + var20[2 * var22] * var18 - var20[2 * var22 + 1] * var19;
            var21[2 * var22 + 1] = var15 + var20[2 * var22] * var19 + var20[2 * var22 + 1] * var18;
         }

         var5[var6] = var21;
      }

      return var5;
   }

   public static void shardVoid(VertexConsumer var0, Matrix4f var1, float[] var2) {
      posQuad(var0, var1, var2[0], var2[1], var2[2], var2[3], var2[4], var2[5], var2[4], var2[5]);
   }

   public static void shardDark(VertexConsumer var0, Matrix4f var1, float[] var2, float var3, float var4, float var5) {
      colQuad(
         var0,
         var1,
         var2[0],
         var2[1],
         var3,
         var4,
         var5,
         1.0F,
         var2[2],
         var2[3],
         var3,
         var4,
         var5,
         1.0F,
         var2[4],
         var2[5],
         var3,
         var4,
         var5,
         1.0F,
         var2[4],
         var2[5],
         var3,
         var4,
         var5,
         1.0F,
         0.02F
      );
   }

   public static void shardRim(VertexConsumer var0, Matrix4f var1, float[] var2, float var3, float[] var4, float var5) {
      for (int var6 = 0; var6 < 3; var6++) {
         int var7 = (var6 + 1) % 3;
         line(var0, var1, var2[2 * var6], var2[2 * var6 + 1], var2[2 * var7], var2[2 * var7 + 1], 0.018F * var3, var4, var5);
      }
   }

   static void line(VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float var5, float var6, float[] var7, float var8) {
      float var9 = var4 - var2;
      float var10 = var5 - var3;
      float var11 = Mth.sqrt(var9 * var9 + var10 * var10);
      if (!(var11 < 1.0E-4F) && !(var8 <= 0.0F)) {
         float var12 = -var10 / var11 * var6;
         float var13 = var9 / var11 * var6;
         colQuad(
            var0,
            var1,
            var2 - var12,
            var3 - var13,
            var7[0],
            var7[1],
            var7[2],
            var8,
            var2 + var12,
            var3 + var13,
            var7[0],
            var7[1],
            var7[2],
            var8,
            var4 + var12,
            var5 + var13,
            var7[0],
            var7[1],
            var7[2],
            var8,
            var4 - var12,
            var5 - var13,
            var7[0],
            var7[1],
            var7[2],
            var8,
            0.002F
         );
      }
   }

   static void posQuad(VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9) {
      var0.addVertex(var1, var2, var3, 0.0F);
      var0.addVertex(var1, var4, var5, 0.0F);
      var0.addVertex(var1, var6, var7, 0.0F);
      var0.addVertex(var1, var8, var9, 0.0F);
      var0.addVertex(var1, var8, var9, 0.0F);
      var0.addVertex(var1, var6, var7, 0.0F);
      var0.addVertex(var1, var4, var5, 0.0F);
      var0.addVertex(var1, var2, var3, 0.0F);
   }

   static void colQuad(
      VertexConsumer var0,
      Matrix4f var1,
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
      float var17,
      float var18,
      float var19,
      float var20,
      float var21,
      float var22,
      float var23,
      float var24,
      float var25,
      float var26
   ) {
      var0.addVertex(var1, var2, var3, var26).setColor(var4, var5, var6, var7);
      var0.addVertex(var1, var8, var9, var26).setColor(var10, var11, var12, var13);
      var0.addVertex(var1, var14, var15, var26).setColor(var16, var17, var18, var19);
      var0.addVertex(var1, var20, var21, var26).setColor(var22, var23, var24, var25);
      var0.addVertex(var1, var20, var21, -var26).setColor(var22, var23, var24, var25);
      var0.addVertex(var1, var14, var15, -var26).setColor(var16, var17, var18, var19);
      var0.addVertex(var1, var8, var9, -var26).setColor(var10, var11, var12, var13);
      var0.addVertex(var1, var2, var3, -var26).setColor(var4, var5, var6, var7);
   }
}
