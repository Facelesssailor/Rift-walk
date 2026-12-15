package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class TwoSided {
   private static final float[][] POS = new float[4][3];
   private static final float[][] COL = new float[4][4];
   private static int n;
   private static VertexConsumer to;
   private static Matrix4f with;

   private TwoSided() {
   }

   static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float[] var3, float var4) {
      if (n > 0 && (var0 != to || var1 != with)) {
         n = 0;
      }

      to = var0;
      with = var1;
      POS[n][0] = (float)var2.x;
      POS[n][1] = (float)var2.y;
      POS[n][2] = (float)var2.z;
      COL[n][0] = var3[0];
      COL[n][1] = var3[1];
      COL[n][2] = var3[2];
      COL[n][3] = Mth.clamp(var4, 0.0F, 1.0F);
      if (++n >= 4) {
         n = 0;

         for (int var5 = 0; var5 < 4; var5++) {
            put(var0, var1, var5);
         }

         for (int var6 = 3; var6 >= 0; var6--) {
            put(var0, var1, var6);
         }
      }
   }

   private static void put(VertexConsumer var0, Matrix4f var1, int var2) {
      var0.addVertex(var1, POS[var2][0], POS[var2][1], POS[var2][2]).setColor(COL[var2][0], COL[var2][1], COL[var2][2], COL[var2][3]);
   }
}
