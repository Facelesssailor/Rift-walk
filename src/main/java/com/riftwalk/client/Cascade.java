package com.riftwalk.client;

import net.minecraft.world.phys.Vec3;

public final class Cascade {
   public final Vec3 d0;
   public final Vec3 u;
   public final Vec3 v;
   public final double far;
   public final double t;
   private final int seed;
   private static final int FINGERS = 26;
   private final double[] fPhi = new double[26];
   private final double[] fWide = new double[26];
   private final double[] fLead = new double[26];

   public Cascade(Vec3 var1, double var2, double var4, double var6, int var8) {
      this.d0 = var1;
      Vec3 var9 = var1.cross(Math.abs(var1.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
      this.u = var9;
      this.v = var1.cross(var9);
      double var10 = -var4;
      double var12 = Math.sqrt(Math.max(0.0, var2 * var2 - var10 * var10));
      double var14 = Math.sqrt(var1.x * var1.x + var1.z * var1.z);
      this.far = Math.acos(Math.max(-1.0, Math.min(1.0, (var10 * var1.y - var12 * var14) / var2)));
      this.t = var6;
      this.seed = var8;

      for (int var16 = 0; var16 < 26; var16++) {
         this.fPhi[var16] = RiftCrack.hash(var8, 700 + var16) * Math.PI * 2.0;
         this.fWide[var16] = 0.05 + 0.09 * RiftCrack.hash(var8, 760 + var16);
         this.fLead[var16] = 0.07 + 0.22 * RiftCrack.hash(var8, 820 + var16);
      }
   }

   private double body() {
      return Math.pow(this.t, 1.6) * (this.far + 0.04);
   }

   public double lead(double var1) {
      double var3 = 0.0;

      for (int var5 = 0; var5 < 26; var5++) {
         double var6 = Math.IEEEremainder(var1 - this.fPhi[var5], Math.PI * 2) / this.fWide[var5];
         var3 = Math.max(var3, this.fLead[var5] * Math.exp(-var6 * var6));
      }

      double var9 = 0.015 * Math.sin(var1 * 11.0 + this.seed) + 0.01 * Math.sin(var1 * 23.0 - this.seed * 0.3);
      double var7 = Math.min(1.0, this.t * 2.2);
      return (var3 + var9) * var7;
   }

   public double front(double var1) {
      return this.t <= 0.0 ? -1.0 : Math.min(Math.PI, this.body() + this.lead(var1));
   }

   public Vec3 point(Vec3 var1, double var2, double var4, double var6) {
      Vec3 var8 = this.u.scale(Math.cos(var6)).add(this.v.scale(Math.sin(var6)));
      return var1.add(this.d0.scale(Math.cos(var4) * var2)).add(var8.scale(Math.sin(var4) * var2));
   }

   public double[] polar(Vec3 var1) {
      double var2 = Math.acos(Math.max(-1.0, Math.min(1.0, var1.dot(this.d0))));
      double var4 = Math.atan2(var1.dot(this.v), var1.dot(this.u));
      return new double[]{var2, var4};
   }

   public boolean reached(Vec3 var1) {
      double[] var2 = this.polar(var1);
      return this.front(var2[1]) >= var2[0];
   }
}
