package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class ChamberPlasma {
   private static final int CHARGE = 200;
   private static final int IGN = 80;
   private static final int CLOSE = 100;
   private static final int COLLAPSE = 46;
   private static final int POP = 6;
   private static final int EMBER = 420;
   public static final int AFTERGLOW_TICKS = 492;

   private ChamberPlasma() {
   }

   public static ChamberPlasma.Params timeline(State var0, float var1, float var2, float var3, boolean var4, float var5) {
      ChamberPlasma.Params var6 = new ChamberPlasma.Params();
      var6.abs = var3;
      var6.red = var4;
      if (var5 >= 0.0F) {
         float var13 = var5;
         if (var13 < 10.0F) {
            var6.pw = 0.9F;
            var6.pinch = var13 / 10.0F;
            var6.reach = 0.5F * (1.0F - var13 / 10.0F);
            var6.instab = 1.0F;
            var6.heat = 0.7F;
         } else if (var13 < 14.0F) {
            var6.flash = 1.0F - (var13 - 10.0F) / 4.0F;
         }

         var6.t = var3;
         return var6;
      } else {
         switch (var0) {
            case CHARGING:
               if (var1 < 80.0F) {
                  float var11 = var1 / 80.0F;
                  int var14 = Mth.floor(var3 / 3.0F);
                  var6.pw = hash(var14, 7) < 0.12F + 0.4F * var11 ? 0.12F + 0.25F * var11 : 0.0F;
                  var6.reach = 0.3F + 0.4F * var11;
                  var6.instab = 1.0F;
                  var6.heat = 0.7F;
               } else {
                  float var12 = (var1 - 80.0F) / 12.0F;
                  var6.flash = Math.max(0.0F, 1.0F - var12);
                  float var15 = Mth.clamp((var1 - 80.0F) / 120.0F, 0.0F, 1.0F);
                  var6.pw = 0.45F + 0.5F * var15;
                  var6.reach = 0.55F + 0.45F * smooth(var15);
                  var6.instab = 0.5F * (1.0F - var15);
                  var6.heat = 0.75F + 0.25F * var15;
               }

               var6.t = var3;
               break;
            case FIRING:
               var6.pw = 1.0F;
               var6.reach = 1.0F;
               var6.firing = true;
               var6.t = var3;
               break;
            case OPEN:
               var6.pw = 0.85F;
               var6.reach = 1.0F;
               var6.t = var3;
               break;
            case CLOSING:
               float var10 = Mth.clamp(var1 / 100.0F, 0.0F, 1.0F);
               var6.pw = 0.85F - 0.25F * var10;
               var6.reach = 1.0F - 0.4F * var10 * var10;
               var6.heat = 1.0F - 0.4F * var10;
               var6.instab = 0.1F + 0.7F * var10;
               var6.elec = var10;
               var6.t = var3 - var1 + (var1 - 0.35F * var1 * var1 / 100.0F);
               break;
            default:
               float var7 = var2;
               float var8 = var3 - var7 - 100.0F + 65.0F;
               if (var7 < 46.0F) {
                  float var9 = var7 / 46.0F;
                  var6.pw = 0.6F + 0.35F * var9 * var9;
                  var6.reach = 0.6F * (1.0F - var9) * (1.0F - var9);
                  var6.pinch = smooth(var9);
                  var6.heat = 0.6F - 0.2F * var9;
                  var6.instab = 0.8F * (1.0F - var9);
                  var6.elec = 1.0F;
                  var6.t = var8 + var7 * (0.65F - 0.4F * var9);
               } else if (var7 < 52.0F) {
                  float var16 = (var7 - 46.0F) / 6.0F;
                  var6.flash = (1.0F - var16) * 0.85F;
                  var6.ember = 1.0F;
                  var6.elec = 1.0F;
                  var6.heat = 0.35F;
                  var6.t = var8 + 20.699999F;
               } else {
                  float var17 = var7 - 46.0F - 6.0F;
                  var6.ember = var17 < 420.0F ? (float)Math.pow(1.0F - var17 / 420.0F, 2.2) : 0.0F;
                  var6.elec = (float)Math.exp(-var17 / 160.0F);
                  var6.heat = 0.3F * Math.max(0.0F, 1.0F - var17 / 420.0F);
                  var6.t = var8 + 20.699999F + var17 * 0.12F;
                  if (var6.ember < 0.02F && hash(Mth.floor(var3 / 4.0F), 3) < 0.015625F) {
                     var6.ember = 0.18F;
                  }
               }
         }

         return var6;
      }
   }

   public static void draw(float[] var0, Matrix4f var1, VertexConsumer var2, Vec3 var3, ChamberPlasma.Params var4) {
      float var5 = var0[0];
      float var6 = var0[1];
      float var7 = var0[2];
      float var8 = var0[3] - 0.06F;
      float var9 = var6 - var7;
      Vec3 var10 = new Vec3(0.0, var5, (var6 + var7) / 2.0F);
      float var11 = var4.t;
      float var12 = var4.abs;
      boolean var13 = var4.red;
      float var14 = Mth.clamp(var4.heat, 0.0F, 1.0F);
      float var15 = var13 ? 1.0F : Mth.lerp(var14, 0.62F, 0.82F);
      float var16 = var13 ? 0.72F : Mth.lerp(var14, 0.45F, 0.97F);
      float var17 = 1.0F;
      float var18 = var13 ? 1.0F : Mth.lerp(var14, 0.5F, 0.42F);
      float var19 = var13 ? 0.28F : Mth.lerp(var14, 0.16F, 0.55F);
      float var20 = var13 ? 0.32F : Mth.lerp(var14, 0.85F, 1.0F);
      Vec3[] var21 = billboard(var3, var10);
      Vec3 var22 = var21[0];
      Vec3 var23 = var21[1];
      float var24 = var4.instab > 0.0F && hash(Mth.floor(var12 * 1.3F), 11) < var4.instab * 0.35F ? 0.35F : 1.0F;
      float var25 = var4.pw * var24;
      Vec3 var26 = new Vec3(0.0, var5, var6 - 0.32F);
      Vec3 var27 = new Vec3(0.0, var5, var7 + 0.32F);
      float var28 = 1.0F - 0.65F * var4.pinch;
      float var29 = 1.0F + 0.9F * var4.pinch;
      if (var25 > 0.01F) {
         int var30 = 14;
         Vec3[] var31 = new Vec3[var30 + 1];
         float[] var32 = new float[var30 + 1];

         for (int var33 = 0; var33 <= var30; var33++) {
            float var34 = (float)var33 / var30;
            double var35 = Mth.lerp(var34, var26.z, var27.z);
            float var37 = (0.05F + 0.05F * var4.instab) * var28 * Mth.sin((float) Math.PI * var34);
            var31[var33] = new Vec3(var37 * wander(var11 * 0.05F + var34 * 3.0F, 1.3F), var5 + var37 * wander(var11 * 0.045F + var34 * 3.4F, 4.1F), var35);
            var32[var33] = 0.5F + 0.5F * Mth.sin((float)var35 * 7.5F + var11 * 0.18F);
         }

         Vec3[] var72 = nodeSides(var31, var3);
         float var75 = 0.85F + 0.15F * Mth.sin(var11 * 1.7F) * Mth.sin(var11 * 0.6F);
         float[] var77 = new float[var30 + 1];
         float[] var36 = new float[var30 + 1];
         float[] var80 = new float[var30 + 1];

         for (int var38 = 0; var38 <= var30; var38++) {
            var77[var38] = 0.28F * var25 * var75;
            var36[var38] = Math.min(1.0F, (0.55F + 0.4F * var32[var38]) * var25 * var75 * var29);
            var80[var38] = Math.min(1.0F, (0.35F + 0.5F * var32[var38]) * var25 * var29);
         }

         float var82 = (0.46F + 0.1F * var25) * var28;
         float var39 = (0.16F + 0.05F * var25) * var28;
         strip(var1, var2, var31, var72, var82, var82, var18, var19, var20, var77);
         strip(var1, var2, var31, var72, var39, var39, var15, var16, var17, var36);
         strip(var1, var2, var31, var72, 0.05F * var28, 0.05F * var28, 1.0F, 1.0F, 1.0F, var80);
         disc(var1, var2, var26, var22, var23, 0.0F, 0.22F + 0.06F * var25, var15, var16, var17, 0.85F * var25 * var29, 0.0F, 16);
         disc(var1, var2, var27, var22, var23, 0.0F, 0.22F + 0.06F * var25, var15, var16, var17, 0.85F * var25 * var29, 0.0F, 16);
         int var40 = var4.firing ? 12 : 9;
         float var41 = Mth.clamp(var4.reach, 0.0F, 1.0F);
         if (var41 > 0.03F) {
            int var42 = 10;
            Vec3[] var43 = new Vec3[var42 + 1];
            float[] var44 = new float[var42 + 1];

            for (int var45 = 0; var45 < var40; var45++) {
               float var46 = var45 * 2.39996F;
               float var47 = var11 * 0.005F + (float)var45 / var40;
               var47 -= Mth.floor(var47);
               float var48 = (float)var26.z - 0.05F - var47 * (var9 - 0.75F);
               float var49 = Math.min(1.0F, Math.min(var47, 1.0F - var47) * 6.0F);
               float var50 = var46 + var11 * 0.012F * ((var45 & 1) != 0 ? -1 : 1) + 0.8F * wander(var11 * 0.03F, var46);
               float var51 = (0.55F + 0.45F * Math.abs(Mth.sin(var11 * 0.21F + var46))) * var25 * var49;
               if (var4.instab > 0.0F && hash(Mth.floor(var12 * 0.9F) + var45 * 31, 5) < var4.instab * 0.5F) {
                  var51 *= 0.15F;
               }

               if (!(var51 < 0.01F)) {
                  float var52 = 0.018F + 0.03F * var4.instab;
                  int var53 = Mth.floor(var12 * 1.6F);
                  var43[0] = new Vec3(0.0, var5, var48);
                  Vec3 var54 = null;
                  float var55 = 0.0F;

                  for (int var56 = 1; var56 <= var42; var56++) {
                     float var57 = (float)var56 / var42;
                     float var58 = var50 + 0.45F * var57 * wander(var11 * 0.11F + var56 * 0.7F, var46);
                     float var59 = var57 * var8 * var41;
                     float var60 = var48 - 0.28F * var57 * var41 + 0.18F * var57 * wander(var11 * 0.09F + var56 * 0.9F, var46 + 2.0F);
                     Vec3 var61 = new Vec3(
                        Mth.cos(var58) * var59 + var52 * (hash(var53 + var56, var45) - 0.5F) * var57,
                        var5 + Mth.sin(var58) * var59 + var52 * (hash(var53 + var56, var45 + 50) - 0.5F) * var57,
                        var60
                     );
                     if (var56 == 7) {
                        var54 = var61;
                        var55 = var58;
                     }

                     var43[var56] = var61;
                  }

                  Vec3[] var96 = nodeSides(var43, var3);

                  for (int var97 = 0; var97 <= var42; var97++) {
                     var44[var97] = 0.22F * var51;
                  }

                  strip(var1, var2, var43, var96, 0.15F, 0.07F, var18, var19, var20, var44);

                  for (int var98 = 1; var98 <= var42; var98++) {
                     float var100 = (float)var98 / var42;
                     float var103 = Mth.lerp(var100, var15, var18);
                     float var106 = Mth.lerp(var100, var16, var19);
                     float var108 = Mth.lerp(var100, var17, var20);
                     float var62 = 0.04F * (1.0F - 0.55F * (var98 - 1) / var42) + 0.008F;
                     float var63 = 0.04F * (1.0F - 0.55F * var100) + 0.008F;
                     quad2(
                        var1,
                        var2,
                        var43[var98 - 1],
                        var43[var98],
                        var96[var98 - 1].scale(var62),
                        var96[var98].scale(var63),
                        var103,
                        var106,
                        var108,
                        0.9F * var51,
                        0.9F * var51
                     );
                  }

                  Vec3 var99 = var43[var42];
                  if (var41 > 0.85F) {
                     Vec3 var101 = new Vec3(var99.x, var99.y - var5, 0.0).normalize();
                     Vec3 var104 = var101.cross(new Vec3(0.0, 0.0, 1.0)).normalize();
                     disc(
                        var1, var2, var99, var104, new Vec3(0.0, 0.0, 1.0), 0.0F, 0.2F, var15, var16, var17, 0.65F * var51 * (var41 - 0.85F) / 0.15F, 0.0F, 12
                     );
                  }

                  if (var54 != null && var45 % 3 != 1) {
                     int var102 = (var45 & 1) != 0 ? 1 : -1;
                     Vec3 var105 = var54;

                     for (int var107 = 1; var107 <= 3; var107++) {
                        float var109 = (float)(6 + var107) / var42;
                        float var110 = var55 + var102 * (0.2F + 0.12F * var107) + 0.2F * wander(var11 * 0.13F + var107, var46 + 5.0F);
                        float var111 = Math.min(var8, var109 * var8 * var41 * 0.97F);
                        Vec3 var64 = new Vec3(Mth.cos(var110) * var111, var5 + Mth.sin(var110) * var111, var54.z - 0.05F * var107);
                        Vec3 var65 = side(var105, var64, var3);
                        quad(var1, var2, var105, var64, var65.scale(0.04F), var18, var19, var20, 0.22F * var51);
                        quad(var1, var2, var105, var64, var65.scale(0.014F), var15, var16, var17, 0.7F * var51 * (1.0F - var107 / 4.0F));
                        var105 = var64;
                     }
                  }
               }
            }
         }

         for (int var87 = 0; var87 < 10; var87++) {
            float var88 = var87 * 1.618F;
            float var89 = var11 * 0.0045F + var87 / 10.0F;
            var89 -= Mth.floor(var89);
            float var91 = var6 - 0.2F - var89 * (var9 - 0.4F);
            float var92 = Math.min(1.0F, Math.min(var89, 1.0F - var89) * 5.0F);
            float var94 = 0.38F * Math.abs(wander(var11 * 0.04F, var88)) * Math.max(0.3F, var41) * var28;
            float var95 = var88 + var11 * 0.01F;
            disc(
               var1,
               var2,
               new Vec3(Mth.cos(var95) * var94, var5 + Mth.sin(var95) * var94, var91),
               var22,
               var23,
               0.0F,
               (0.34F + 0.08F * wander(var11 * 0.07F, var88)) * Math.max(0.5F, var28),
               var18,
               var19,
               var20,
               0.2F * var25 * var92,
               0.0F,
               16
            );
         }

         disc(var1, var2, var10, var22, var23, 0.0F, 1.15F, var18, var19, var20, 0.08F * var25 * var28, 0.0F, 20);
      }

      if (var4.ember > 0.005F) {
         float var66 = var4.ember;
         float var68 = 0.75F + 0.25F * Mth.sin(var12 * 0.13F) * Mth.sin(var12 * 0.047F + 1.0F);
         Vec3 var70 = new Vec3(0.03F * wander(var12 * 0.02F, 2.0F), var5 + 0.03F * wander(var12 * 0.017F, 7.0F), var10.z + 0.08F * wander(var12 * 0.011F, 3.0F));
         disc(var1, var2, var70, var22, var23, 0.0F, 0.55F * (0.5F + 0.5F * var66), var18, var19, var20, 0.45F * var66 * var68, 0.0F, 20);
         disc(var1, var2, var70, var22, var23, 0.0F, 0.2F * (0.6F + 0.4F * var66), var15, var16, var17, Math.min(1.0F, 1.1F * var66 * var68), 0.0F, 16);
         int var73 = Mth.floor(var12 / 5.0F);
         if (hash(var73, 21) < 0.35F * var66 + 0.05F) {
            float var76 = hash(var73, 22) * 6.28F;
            float var78 = var12 / 5.0F - var73;
            float var79 = var8 * (0.35F + 0.5F * var66) * Math.min(1.0F, var78 * 4.0F);
            Vec3 var81 = var70;

            for (int var83 = 1; var83 <= 5; var83++) {
               float var84 = var83 / 5.0F;
               float var85 = var76 + 0.5F * var84 * wander(var12 * 0.2F + var83, var76);
               Vec3 var86 = new Vec3(var70.x + Mth.cos(var85) * var79 * var84, var70.y + Mth.sin(var85) * var79 * var84, var70.z - 0.15F * var84);
               quad(
                  var1, var2, var81, var86, side(var81, var86, var3).scale(0.035F), var15, var16, var17, 0.8F * var66 * (1.0F - var78) * (1.0F - var84 * 0.6F)
               );
               var81 = var86;
            }
         }
      }

      if (var4.elec > 0.01F) {
         for (Vec3 var74 : new Vec3[]{var26, var27}) {
            disc(var1, var2, var74, var22, var23, 0.0F, 0.13F, 1.0F, 0.42F, 0.12F, 0.75F * var4.elec, 0.0F, 14);
            disc(var1, var2, var74, var22, var23, 0.0F, 0.05F, 1.0F, 0.75F, 0.4F, 0.9F * var4.elec, 0.0F, 10);
         }
      }

      if (var4.flash > 0.0F) {
         disc(var1, var2, var10, var22, var23, 0.0F, 0.55F + 0.4F * (1.0F - var4.flash), 0.75F, 0.9F, 1.0F, 0.75F * var4.flash, 0.0F, 20);
         disc(var1, var2, var10, var22, var23, 0.0F, 0.28F, 1.0F, 1.0F, 1.0F, var4.flash, 0.0F, 16);
      }
   }

   static float hash(int var0, int var1) {
      int var2 = var0 * 73856093 ^ var1 * 19349663;
      var2 ^= var2 >>> 13;
      var2 *= 1540483477;
      var2 ^= var2 >>> 15;
      return (var2 & 65535) / 65536.0F;
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private static float wander(float var0, float var1) {
      return 0.5F * Mth.sin(var0 * 1.3F + var1) + 0.3F * Mth.sin(var0 * 2.9F + var1 * 1.7F) + 0.2F * Mth.sin(var0 * 5.1F + var1 * 0.6F);
   }

   private static Vec3[] billboard(Vec3 var0, Vec3 var1) {
      Vec3 var2 = var0.subtract(var1).normalize();
      Vec3 var3 = var2.cross(new Vec3(0.0, 1.0, 0.0));
      var3 = var3.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : var3.normalize();
      return new Vec3[]{var3, var3.cross(var2).normalize()};
   }

   private static Vec3 side(Vec3 var0, Vec3 var1, Vec3 var2) {
      Vec3 var3 = var1.subtract(var0).cross(var2.subtract(var0));
      return var3.lengthSqr() < 1.0E-8 ? new Vec3(0.0, 1.0, 0.0) : var3.normalize();
   }

   private static Vec3[] nodeSides(Vec3[] var0, Vec3 var1) {
      int var2 = var0.length;
      Vec3[] var3 = new Vec3[var2];

      for (int var4 = 0; var4 < var2; var4++) {
         var3[var4] = side(var0[Math.max(0, var4 - 1)], var0[Math.min(var2 - 1, var4 + 1)], var1);
      }

      return var3;
   }

   private static void strip(
      Matrix4f var0, VertexConsumer var1, Vec3[] var2, Vec3[] var3, float var4, float var5, float var6, float var7, float var8, float[] var9
   ) {
      int var10 = var2.length;

      for (int var11 = 1; var11 < var10; var11++) {
         float var12 = (float)(var11 - 1) / (var10 - 1);
         float var13 = (float)var11 / (var10 - 1);
         quad2(
            var0,
            var1,
            var2[var11 - 1],
            var2[var11],
            var3[var11 - 1].scale(Mth.lerp(var12, var4, var5)),
            var3[var11].scale(Mth.lerp(var13, var4, var5)),
            var6,
            var7,
            var8,
            var9[var11 - 1],
            var9[var11]
         );
      }
   }

   private static void quad2(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, Vec3 var5, float var6, float var7, float var8, float var9, float var10
   ) {
      v(var1, var0, var2.subtract(var4), var6, var7, var8, 0.0F);
      v(var1, var0, var2, var6, var7, var8, var9);
      v(var1, var0, var3, var6, var7, var8, var10);
      v(var1, var0, var3.subtract(var5), var6, var7, var8, 0.0F);
      v(var1, var0, var2, var6, var7, var8, var9);
      v(var1, var0, var2.add(var4), var6, var7, var8, 0.0F);
      v(var1, var0, var3.add(var5), var6, var7, var8, 0.0F);
      v(var1, var0, var3, var6, var7, var8, var10);
   }

   private static void quad(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8) {
      quad2(var0, var1, var2, var3, var4, var4, var5, var6, var7, var8, var8);
   }

   private static void disc(
      Matrix4f var0,
      VertexConsumer var1,
      Vec3 var2,
      Vec3 var3,
      Vec3 var4,
      float var5,
      float var6,
      float var7,
      float var8,
      float var9,
      float var10,
      float var11,
      int var12
   ) {
      for (int var13 = 0; var13 < var12; var13++) {
         double var14 = var13 * Math.PI * 2.0 / var12;
         double var16 = (var13 + 1) * Math.PI * 2.0 / var12;
         Vec3 var18 = var3.scale(Math.cos(var14)).add(var4.scale(Math.sin(var14)));
         Vec3 var19 = var3.scale(Math.cos(var16)).add(var4.scale(Math.sin(var16)));
         v(var1, var0, var2.add(var18.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var18.scale(var5)), var7, var8, var9, var10);
      }
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float var3, float var4, float var5, float var6) {
      var0.addVertex(var1, (float)var2.x, (float)var2.y, (float)var2.z).setColor(var3, var4, var5, var6);
   }

   public static final class Params {
      float pw;
      float reach;
      float heat = 1.0F;
      float instab;
      float pinch;
      float ember;
      float elec;
      float flash;
      float t;
      float abs;
      boolean red;
      boolean firing;

      public boolean visible() {
         return this.pw > 0.01F || this.ember > 0.005F || this.elec > 0.01F || this.flash > 0.0F;
      }
   }
}
