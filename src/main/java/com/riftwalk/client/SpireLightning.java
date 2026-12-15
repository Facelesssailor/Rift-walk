package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class SpireLightning {
   private static final float LEADER = 1.6F;
   private static final float STROKE = 1.2F;
   private static final float AFTERGLOW = 7.0F;
   private static final Map<Long, List<SpireLightning.Strike>> STRIKES = new HashMap();
   private static final Map<Long, List<SpireLightning.Ring>> RINGS = new HashMap();
   private static final float CLIMB = 36.0F;
   private static final Map<Long, Float> LAST_BEAM = new HashMap();
   private static final float[] WHITE = new float[]{1.0F, 1.0F, 1.0F};
   private static final float[] ICE = new float[]{0.78F, 0.88F, 1.0F};
   private static final float[] VIOLET = new float[]{0.55F, 0.35F, 1.0F};
   private static final float[] HAZE = new float[]{0.4F, 0.25F, 0.9F};
   private static final float[] LEADER_COL = new float[]{0.5F, 0.45F, 1.0F};
   private static final float[] BLUE = new float[]{0.3F, 0.6F, 1.0F};
   private static final float[] BLUE_HOT = new float[]{0.7F, 0.88F, 1.0F};

   private SpireLightning() {
   }

   private static double ringY(float var0, double var1) {
      return 3.4 + (var1 - 0.9 - 3.4) * Math.pow(Mth.clamp(var0, 0.0F, 1.0F), 1.35);
   }

   private static double ringR(double var0) {
      if (var0 > 30.4) {
         return 0.62;
      }

      double var2 = 0.9 - (var0 - 3.2) / 26.8 * 0.45;
      return var2 * 1.414 + 0.55;
   }

   private static float hash(long var0, int var2) {
      return SkyRifts.hash(var0, var2);
   }

   private static Vec3[] channel(Vec3 var0, Vec3 var1, long var2, int var4, int var5) {
      double var6 = var0.distanceTo(var1);
      Vec3[] var8 = new Vec3[var4 + 1];
      var8[0] = var0;
      var8[var4] = var1;
      Vec3 var9 = var1.subtract(var0).normalize();
      Vec3 var10 = var9.cross(new Vec3(0.0, 1.0, 0.0));
      var10 = var10.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var10.normalize();
      Vec3 var11 = var9.cross(var10).normalize();
      double var12 = 0.0;
      double var14 = 0.0;

      for (int var16 = 1; var16 < var4; var16++) {
         var12 = var12 * 0.6 + (hash(var2, 100 + var16) - 0.5) * 0.5;
         var14 = var14 * 0.6 + (hash(var2, 200 + var16) - 0.5) * 0.5;
         double var17 = (double)var16 / var4;
         double var19 = Math.sin(Math.PI * var17);
         var8[var16] = var0.add(var1.subtract(var0).scale(var17)).add(var10.scale(var12 * var6 * 0.35 * var19)).add(var11.scale(var14 * var6 * 0.35 * var19));
      }

      double var24 = var6 / var4 * 0.35;
      int var18 = 300;

      for (int var27 = 0; var27 < var5; var27++) {
         Vec3[] var20 = new Vec3[var8.length * 2 - 1];

         for (int var21 = 0; var21 < var8.length - 1; var21++) {
            var20[var21 * 2] = var8[var21];
            Vec3 var22 = var8[var21].add(var8[var21 + 1]).scale(0.5);
            var20[var21 * 2 + 1] = var22.add(
               (hash(var2, var18++) - 0.5) * 2.0 * var24, (hash(var2, var18++) - 0.5) * 2.0 * var24, (hash(var2, var18++) - 0.5) * 2.0 * var24
            );
         }

         var20[var20.length - 1] = var8[var8.length - 1];
         var8 = var20;
         var24 *= 0.5;
      }

      return var8;
   }

   public static void tick(RiftSpireBlockEntity var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && var1.player != null) {
         BlockPos var2 = var0.getBlockPos();
         long var3 = var2.asLong();
         float var5 = (float)var1.level.getGameTime();
         List<SpireLightning.Strike> var6 = STRIKES.computeIfAbsent(var3, var0x -> new ArrayList<>());
         var6.removeIf(var1x -> var5 - var1x.t0 > var1x.life());
         boolean var7 = var1.player.distanceToSqr(var2.getX() + 0.5, var2.getY() + 40, var2.getZ() + 0.5) < 65536.0;
         float var8 = var0.arcs(0.0F);
         Vec3[] var9 = tips(var0);
         Vec3 var10 = new Vec3(0.0, 65.1, 0.0);
         RandomSource var11 = var1.level.random;
         List<SpireLightning.Ring> var12 = RINGS.computeIfAbsent(var3, var0x -> new ArrayList<>());
         var12.removeIf(var1x -> var5 - var1x.t0 > 44.0F || var5 < var1x.t0);
         if (var7 && var8 > 0.5F) {
            for (int var13 = 0; var13 < 4; var13++) {
               if (var11.nextFloat() < (0.015F + 0.11F * var8) * 0.22F) {
                  var6.add(
                     new SpireLightning.Strike(var9[var13], var9[(var13 + 1 + var11.nextInt(3)) % 4], var11.nextLong(), var5, 0.6F + 0.4F * var8, 0.28F, false)
                  );
               }
            }
         }

         float var29 = var0.pump(0.0F);
         if (var7 && var29 > 0.05F) {
            int var14 = Math.max(
               7,
               Math.round(20.0F / (0.5F + 0.5F * var29) / (1.0F + 0.3F * var0.throttle() + (var0.overloading() ? 0.5F + 1.2F * var0.overloadFraction() : 0.0F)))
            );
            long var15 = (long)var5;

            for (int var17 = 0; var17 < 4; var17++) {
               if ((var15 + (long)var17 * var14 / 4L) % var14 == 0L) {
                  var12.add(new SpireLightning.Ring(var17, var5));
               }
            }
         }

         float var30 = Math.max(var8, 0.4F * var29);

         for (SpireLightning.Ring var16 : (java.lang.Iterable<SpireLightning.Ring>)(Object)(var12)) {
            if (!var16.arrived && !(var5 - var16.t0 < 36.0F)) {
               var16.arrived = true;
               if (var7 && var30 > 0.02F && var11.nextFloat() < 0.75F) {
                  Vec3 var36 = var10.add((var11.nextDouble() - 0.5) * 1.4, -1.5 + var11.nextDouble(), (var11.nextDouble() - 0.5) * 1.4);
                  var6.add(new SpireLightning.Strike(var9[var16.pylon], var36, var11.nextLong(), var5, 0.6F + 0.4F * var30, 0.38F, false));
               }
            }
         }

         if (var7 && var1.player.distanceToSqr(var2.getX() + 0.5, var2.getY() + 20, var2.getZ() + 0.5) < 16384.0) {
            for (int var32 = 0; var32 < 4; var32++) {
               float var34 = -1.0F;

               for (SpireLightning.Ring var18 : (java.lang.Iterable<SpireLightning.Ring>)(Object)(var12)) {
                  if (var18.pylon == var32 && !var18.arrived) {
                     var34 = Math.max(var34, (var5 - var18.t0) / 36.0F);
                  }
               }

               if (!(var34 < 0.0F)) {
                  double var38 = ringY(var34, var9[var32].y);
                  Glows.want(
                     "spire_ring:" + var3 + ":" + var32,
                     new Glows.Glow(var2.getX() + 0.5 + var9[var32].x, var2.getY() + var38, var2.getZ() + 0.5 + var9[var32].z, 8.0F, 0.35F, 0.6F, 1.0F, 1.4F)
                  );
               }
            }
         }

         float var33 = var0.beam(0.0F);
         Float var35 = (Float)LAST_BEAM.put(var3, var33);
         if (var7 && var35 != null && var35 < 0.02F && var33 >= 0.02F) {
            for (int var39 = 0; var39 < 4; var39++) {
               var6.add(new SpireLightning.Strike(var9[var39], var10, var11.nextLong(), var5, 1.2F, 0.6F, true));
            }

            var1.level.setSkyFlashTime(3);
            var1.level
               .playLocalSound(
                  var2.getX() + 0.5, var2.getY() + 65.1, var2.getZ() + 0.5, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 3.0F, 0.75F, false
               );
         }

         for (SpireLightning.Strike var41 : (java.lang.Iterable<SpireLightning.Strike>)(Object)(var6)) {
            if (!var41.struck && var5 - var41.t0 >= 1.6F) {
               var41.struck = true;
               Vec3 var19 = var41.main[var41.main.length - 1];
               double var20 = var2.getX() + 0.5 + var19.x;
               double var22 = var2.getY() + var19.y;
               double var24 = var2.getZ() + 0.5 + var19.z;
               double var26 = Math.sqrt(var1.player.distanceToSqr(var20, var22, var24));
               var1.level
                  .playLocalSound(
                     var20,
                     var22,
                     var24,
                     (SoundEvent)ModSounds.PROJECTOR_ZAP.get(),
                     SoundSource.BLOCKS,
                     (float)Mth.clamp(1.2 - var26 / 160.0, 0.12, 1.2) * (var41.big ? 1.2F : 0.6F),
                     0.9F + var11.nextFloat() * 0.4F,
                     false
                  );

               for (int var28 = 0; var28 < (var41.big ? 16 : 6); var28++) {
                  var1.level
                     .addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        var20,
                        var22,
                        var24,
                        (var11.nextDouble() - 0.5) * 0.6,
                        var11.nextDouble() * 0.4,
                        (var11.nextDouble() - 0.5) * 0.6
                     );
               }

               var1.level.addParticle(ParticleTypes.SMOKE, var20, var22, var24, 0.0, 0.05, 0.0);
               Glows.want(
                  "spire_bolt:" + var3 + ":" + (var41.seed & 7L),
                  new Glows.Glow(var20, var22, var24, var41.big ? 30.0F : 14.0F, 0.75F, 0.7F, 1.0F, var41.big ? 3.0F : 1.5F)
               );
            }
         }
      }
   }

   private static Vec3[] tips(RiftSpireBlockEntity var0) {
      double var1 = 31.5 + 8.0 * var0.deploy(0.0F);
      int var3 = 6;
      return new Vec3[]{new Vec3(-var3, var1, -var3), new Vec3(var3, var1, -var3), new Vec3(var3, var1, var3), new Vec3(-var3, var1, var3)};
   }

   public static void render(VertexConsumer var0, Matrix4f var1, Vec3 var2, RiftSpireBlockEntity var3, float var4, boolean var5) {
      List var6 = (List)STRIKES.get(var3.getBlockPos().asLong());
      float var7 = Math.max(var3.arcs(0.0F), 0.35F * var3.pump(0.0F));
      Vec3[] var8 = tips(var3);
      if (var7 > 0.02F && var5) {
         brush(var0, var1, var2, var8, var4, var7);
      }

      List var9 = (List)RINGS.get(var3.getBlockPos().asLong());
      if (var9 != null) {
         for (SpireLightning.Ring var11 : (java.lang.Iterable<SpireLightning.Ring>)(Object)(var9)) {
            float var12 = (var4 - var11.t0) / 36.0F;
            if (!(var12 < 0.0F)) {
               Vec3 var13 = var8[var11.pylon];
               if (var12 >= 1.0F) {
                  float var29 = 1.0F - (var12 - 1.0F) * 36.0F / 8.0F;
                  if (var29 > 0.0F) {
                     billboard(var0, var1, var13, var2, 1.4F, BLUE_HOT, 0.6F * var29);
                  }
               } else {
                  float var14 = Math.min(1.0F, var12 * 6.0F);

                  for (int var15 = 0; var15 < (var5 ? 3 : 1); var15++) {
                     float var16 = var12 - var15 * 0.05F;
                     if (var16 < 0.0F) {
                        break;
                     }

                     double var17 = ringY(var16, var13.y);
                     double var19 = ringR(var17);
                     if (var15 == 0) {
                        band(var0, var1, var13.x, var17, var13.z, var19 + 0.08, 0.55, BLUE, 0.28F * var14);
                        band(var0, var1, var13.x, var17, var13.z, var19, 0.16, BLUE_HOT, 0.9F * var14);
                     } else {
                        band(var0, var1, var13.x, var17, var13.z, var19, 0.12, BLUE, 0.45F * var14 / var15);
                     }
                  }
               }
            }
         }
      }

      if (var6 != null) {
         for (SpireLightning.Strike var25 : (java.lang.Iterable<SpireLightning.Strike>)(Object)(var6)) {
            float var26 = var4 - var25.t0;
            if (!(var26 < 0.0F)) {
               if (var26 < 1.6F) {
                  float var28 = var26 / 1.6F;
                  float var31 = var28 * var28;
                  draw(var0, var1, var2, var25.main, var31, var25.width * 1.6F, HAZE, 0.18F * var25.power, 0.0F);
                  draw(var0, var1, var2, var25.main, var31, var25.width * 0.55F, LEADER_COL, 0.6F * var25.power, 0.0F);
                  billboard(var0, var1, at(var25.main, var31), var2, var25.width * 1.5F, ICE, 0.5F * var25.power);

                  for (Vec3[] var36 : var25.branches) {
                     draw(var0, var1, var2, var36, Mth.clamp(var31 * 1.4F - 0.3F, 0.0F, 1.0F), var25.width * 0.35F, LEADER_COL, 0.4F * var25.power, 0.0F);
                  }
               } else {
                  float var27 = var26 - 1.6F;
                  float var30 = stroke(var27, var25.power);

                  for (int var32 = 0; var32 < var25.restrikes.length; var32++) {
                     var30 = Math.max(var30, stroke(var27 - var25.restrikes[var32], var25.power * (float)Math.pow(0.7, var32 + 1)));
                  }

                  float var33 = var25.restrikes.length > 0 ? var25.restrikes[var25.restrikes.length - 1] : 0.0F;
                  float var35 = Mth.clamp(1.0F - (var27 - var33 - 1.2F) / 7.0F, 0.0F, 1.0F);
                  float var37 = stroke(var27, var25.power) * 0.45F;
                  float var18 = Math.max(var30, 0.45F * var35 * var35 * var25.power);
                  if (!(var18 < 0.01F)) {
                     float var38 = Mth.clamp(var30, 0.0F, 1.0F);
                     draw(var0, var1, var2, var25.main, 1.0F, var25.width * 7.0F, HAZE, 0.06F * var18, 0.0F);
                     draw(var0, var1, var2, var25.main, 1.0F, var25.width * 2.6F, VIOLET, 0.3F * var18, 0.0F);
                     if (var38 > 0.02F) {
                        draw(var0, var1, var2, var25.main, 1.0F, var25.width, ICE, 0.75F * var38, 0.25F);
                        draw(var0, var1, var2, var25.main, 1.0F, var25.width * 0.32F, WHITE, Math.min(1.0F, 1.1F * var38), 0.25F);
                     }

                     if (var37 > 0.01F || var35 > 0.05F) {
                        for (Vec3[] var21 : var25.branches) {
                           float var22 = Math.max(var37, 0.15F * var35 * var35 * var25.power);
                           draw(var0, var1, var2, var21, 1.0F, var25.width * 1.4F, VIOLET, 0.25F * var22, 0.0F);
                           draw(var0, var1, var2, var21, 1.0F, var25.width * 0.35F, ICE, 0.7F * var22, 0.4F);
                        }
                     }

                     if (var38 > 0.05F) {
                        for (int var23 : var25.beads) {
                           if (var23 > 0) {
                              billboard(var0, var1, var25.main[var23], var2, var25.width * 2.2F, ICE, 0.7F * var38);
                           }
                        }

                        Vec3 var40 = var25.main[var25.main.length - 1];
                        billboard(var0, var1, var40, var2, var25.width * (var25.big ? 7.0F : 5.0F), VIOLET, 0.5F * var38);
                        billboard(var0, var1, var40, var2, var25.width * (var25.big ? 2.2F : 1.6F), WHITE, 0.8F * var38);
                        billboard(var0, var1, var25.main[0], var2, var25.width * 3.0F, ICE, 0.6F * var38);
                     }
                  }
               }
            }
         }
      }
   }

   private static void band(VertexConsumer var0, Matrix4f var1, double var2, double var4, double var6, double var8, double var10, float[] var12, float var13) {
      if (!(var13 <= 0.003F)) {
         float[] var14 = new float[]{0.0F, 0.0F, 0.0F};
         int var15 = 24;

         for (int var16 = 0; var16 < var15; var16++) {
            double var17 = var16 * Math.PI * 2.0 / var15;
            double var19 = (var16 + 1) * Math.PI * 2.0 / var15;
            Vec3 var21 = new Vec3(var2 + Math.cos(var17) * var8, var4, var6 + Math.sin(var17) * var8);
            Vec3 var22 = new Vec3(var2 + Math.cos(var19) * var8, var4, var6 + Math.sin(var19) * var8);
            Vec3 var23 = new Vec3(0.0, var10, 0.0);

            for (int var24 = -1; var24 <= 1; var24 += 2) {
               Vec3 var25 = var21.add(var23.scale(var24));
               Vec3 var26 = var22.add(var23.scale(var24));
               v(var0, var1, var21, var12, var13);
               v(var0, var1, var22, var12, var13);
               v(var0, var1, var26, var14, 0.0F);
               v(var0, var1, var25, var14, 0.0F);
            }
         }
      }
   }

   private static Vec3[] circle(Vec3 var0, double var1, int var3) {
      Vec3[] var4 = new Vec3[var3 + 1];

      for (int var5 = 0; var5 <= var3; var5++) {
         double var6 = var5 * Math.PI * 2.0 / var3;
         var4[var5] = var0.add(Math.cos(var6) * var1, 0.0, Math.sin(var6) * var1);
      }

      return var4;
   }

   private static Vec3 at(Vec3[] var0, float var1) {
      float var2 = Mth.clamp(var1, 0.0F, 1.0F) * (var0.length - 1);
      int var3 = Math.min(var0.length - 2, (int)var2);
      return var0[var3].add(var0[var3 + 1].subtract(var0[var3]).scale(var2 - var3));
   }

   private static float stroke(float var0, float var1) {
      if (!(var0 < 0.0F) && !(var0 > 1.2F)) {
         float var2 = 1.0F - var0 / 1.2F;
         return var1 * var2 * var2;
      } else {
         return 0.0F;
      }
   }

   private static void brush(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3[] var3, float var4, float var5) {
      long var6 = (long)var4;

      for (int var8 = 0; var8 < var3.length; var8++) {
         Vec3 var9 = var3[var8];
         billboard(var0, var1, var9, var2, 0.9F + 1.1F * var5, HAZE, 0.35F * var5);
         billboard(var0, var1, var9, var2, 0.35F + 0.25F * var5, ICE, 0.5F * var5);
         Vec3 var10 = new Vec3(var9.x, 0.0, var9.z).normalize().add(0.0, 0.6, 0.0).normalize();
         int var11 = 3 + (int)(6.0F * var5);

         for (int var12 = 0; var12 < var11; var12++) {
            long var13 = var6 * 977L + var8 * 131 + var12 * 17;
            Vec3 var15 = var10.add((hash(var13, 1) - 0.5) * 1.6, (hash(var13, 2) - 0.5) * 1.2, (hash(var13, 3) - 0.5) * 1.6).normalize();
            double var16 = 0.6 + 1.6 * var5 * hash(var13, 4);
            Vec3[] var18 = channel(var9, var9.add(var15.scale(var16)), var13, 3, 2);
            float var19 = (0.25F + 0.35F * var5) * (0.5F + 0.5F * hash(var13, 5));
            draw(var0, var1, var2, var18, 1.0F, 0.12F, VIOLET, var19 * 0.5F, 0.6F);
            draw(var0, var1, var2, var18, 1.0F, 0.04F, ICE, var19, 0.6F);
         }
      }
   }

   private static void draw(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3[] var3, float var4, float var5, float[] var6, float var7, float var8) {
      if (!(var7 <= 0.003F)) {
         int var9 = var3.length - 1;
         float var10 = var4 * var9;

         for (int var11 = 0; var11 < var9 && var11 < var10; var11++) {
            Vec3 var12 = var3[var11];
            Vec3 var13 = var3[var11 + 1];
            float var14 = Math.min(1.0F, var10 - var11);
            if (var14 < 1.0F) {
               var13 = var12.add(var13.subtract(var12).scale(var14));
            }

            float var15 = var5 * (1.0F - var8 * var11 / var9);
            float var16 = var5 * (1.0F - var8 * (var11 + 1) / var9);
            Vec3 var17 = var13.subtract(var12);
            Vec3 var18 = var17.cross(var12.subtract(var2));
            Vec3 var19 = var17.cross(var13.subtract(var2));
            if (!(var18.lengthSqr() < 1.0E-9) && !(var19.lengthSqr() < 1.0E-9)) {
               var18 = var18.normalize().scale(var15 / 2.0F);
               var19 = var19.normalize().scale(var16 / 2.0F);
               v(var0, var1, var12.add(var18), var6, var7);
               v(var0, var1, var13.add(var19), var6, var7);
               v(var0, var1, var13.subtract(var19), var6, var7);
               v(var0, var1, var12.subtract(var18), var6, var7);
            }
         }
      }
   }

   private static void billboard(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, float var4, float[] var5, float var6) {
      Vec3 var7 = var2.subtract(var3).normalize();
      Vec3 var8 = var7.cross(new Vec3(0.0, 1.0, 0.0));
      var8 = var8.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var8.normalize();
      Vec3 var9 = var8.cross(var7).normalize();
      float[] var10 = new float[]{0.0F, 0.0F, 0.0F};
      Vec3[] var11 = new Vec3[]{var8.scale(var4), var9.scale(var4), var8.scale(-var4), var9.scale(-var4)};

      for (int var12 = 0; var12 < 4; var12++) {
         Vec3 var13 = var11[var12].add(var11[(var12 + 1) % 4]).scale(0.5);
         v(var0, var1, var2, var5, var6);
         v(var0, var1, var2.add(var11[var12]), var10, 0.0F);
         v(var0, var1, var2.add(var13), var10, 0.0F);
         v(var0, var1, var2.add(var11[(var12 + 1) % 4]), var10, 0.0F);
      }
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float[] var3, float var4) {
      TwoSided.v(var0, var1, var2, var3, var4);
   }

   public static float flash(RiftSpireBlockEntity var0, float var1) {
      List var2 = (List)STRIKES.get(var0.getBlockPos().asLong());
      if (var2 == null) {
         return 0.0F;
      }

      float var3 = 0.0F;

      for (SpireLightning.Strike var5 : (java.lang.Iterable<SpireLightning.Strike>)(Object)(var2)) {
         float var6 = var1 - var5.t0 - 1.6F;
         if (!(var6 < 0.0F)) {
            float var7 = stroke(var6, var5.power);

            for (int var8 = 0; var8 < var5.restrikes.length; var8++) {
               var7 = Math.max(var7, stroke(var6 - var5.restrikes[var8], var5.power * (float)Math.pow(0.7, var8 + 1)));
            }

            var3 = Math.max(var3, var7);
         }
      }

      return var3;
   }

   public static void forget(BlockPos var0) {
      STRIKES.remove(var0.asLong());
      RINGS.remove(var0.asLong());
      LAST_BEAM.remove(var0.asLong());
   }

   private static final class Ring {
      final int pylon;
      final float t0;
      boolean arrived;

      Ring(int var1, float var2) {
         this.pylon = var1;
         this.t0 = var2;
      }
   }

   private static final class Strike {
      final Vec3[] main;
      final List<Vec3[]> branches = new ArrayList();
      final int[] beads;
      final float t0;
      final float power;
      final float width;
      final float[] restrikes;
      final long seed;
      final boolean big;
      boolean struck;

      Strike(Vec3 var1, Vec3 var2, long var3, float var5, float var6, float var7, boolean var8) {
         this.seed = var3;
         this.t0 = var5;
         this.power = var6;
         this.width = var7;
         this.big = var8;
         this.main = SpireLightning.channel(var1, var2, var3, 7, 3);
         int var9 = var8 ? 6 : 3 + (int)(SpireLightning.hash(var3, 1) * 3.0F);

         for (int var10 = 0; var10 < var9; var10++) {
            int var11 = 2 + (int)(SpireLightning.hash(var3, 10 + var10) * (this.main.length * 0.7));
            Vec3 var12 = this.main[Math.min(this.main.length - 1, var11 + 3)].subtract(this.main[var11]).normalize();
            Vec3 var13 = new Vec3(
                  SpireLightning.hash(var3, 20 + var10) - 0.5, SpireLightning.hash(var3, 30 + var10) - 0.5, SpireLightning.hash(var3, 40 + var10) - 0.5
               )
               .normalize();
            double var14 = var1.distanceTo(var2) * (0.12 + 0.22 * SpireLightning.hash(var3, 50 + var10));
            Vec3 var16 = this.main[var11].add(var12.scale(0.7).add(var13.scale(0.8)).normalize().scale(var14));
            this.branches.add(SpireLightning.channel(this.main[var11], var16, var3 * 31L + var10, 4, 2));
         }

         int[] var17 = new int[]{-1, -1};
         double[] var18 = new double[]{0.0, 0.0};

         for (int var19 = 1; var19 < this.main.length - 1; var19++) {
            Vec3 var21 = this.main[var19].subtract(this.main[var19 - 1]).normalize();
            Vec3 var23 = this.main[var19 + 1].subtract(this.main[var19]).normalize();
            double var15 = 1.0 - var21.dot(var23);
            if (var15 > var18[0]) {
               var18[1] = var18[0];
               var17[1] = var17[0];
               var18[0] = var15;
               var17[0] = var19;
            } else if (var15 > var18[1]) {
               var18[1] = var15;
               var17[1] = var19;
            }
         }

         this.beads = var17;
         int var20 = var8 ? 3 : (int)(SpireLightning.hash(var3, 3) * 3.2);
         this.restrikes = new float[var20];
         float var22 = 0.0F;

         for (int var24 = 0; var24 < var20; var24++) {
            var22 += 1.6F + 1.4F * SpireLightning.hash(var3, 60 + var24);
            this.restrikes[var24] = var22;
         }
      }

      float life() {
         return 1.6F + (this.restrikes.length > 0 ? this.restrikes[this.restrikes.length - 1] : 0.0F) + 1.2F + 7.0F;
      }
   }
}
