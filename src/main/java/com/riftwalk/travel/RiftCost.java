package com.riftwalk.travel;

import net.minecraft.world.phys.Vec3;

public final class RiftCost {
   private RiftCost() {
   }

   public static double distance(Vec3 var0, double var1, double var3, Vec3 var5) {
      double var6 = var1 / var3;
      Vec3 var8 = new Vec3(var0.x * var6, var0.y, var0.z * var6);
      return var8.distanceTo(var5);
   }

   public static Vec3 convert(Vec3 var0, double var1, double var3) {
      double var5 = var1 / var3;
      return new Vec3(var0.x * var5, var0.y, var0.z * var5);
   }

   public static int extraMana(double var0, boolean var2, int var3, int var4) {
      return (int)(var0 / 1000.0) * var3 + (var2 ? var4 : 0);
   }
}
