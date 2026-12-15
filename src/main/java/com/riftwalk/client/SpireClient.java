package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.compat.light.Glows.Glow;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity.State;
import com.riftwalk.network.SpirePayloads.Open;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class SpireClient {
   private static final Map<Long, Float> LAST_BEAM = new HashMap();
   private static final Map<Long, Float> LAST_PROGRESS = new HashMap();
   private static final Map<Long, Float> RUPTURE_AT = new HashMap();
   private static final Map<Long, Boolean> LAST_BURNT = new HashMap();
   private static final Set<Long> RIDING = new HashSet();

   private SpireClient() {
   }

   public static float sinceRupture(RiftSpireBlockEntity var0) {
      Float var1 = (Float)RUPTURE_AT.get(var0.getBlockPos().asLong());
      return var1 != null && var0.getLevel() != null
         ? (float)var0.getLevel().getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false) - var1
         : -1.0F;
   }

   private static void lift(Minecraft var0, RiftSpireBlockEntity var1) {
      long var2 = var1.getBlockPos().asLong();
      RandomSource var4 = var0.level.random;
      boolean var5 = var1.getState() == State.OPEN && var1.openAmount(0.0F) > 0.6F && !var1.overloading();
      Vec3 var6 = var1.toWorld(0.0, 0.0, 5.7);
      if (var5 && var0.player.distanceToSqr(var6.x, var1.getBlockPos().getY() + 44, var6.z) < 4096.0 && var4.nextFloat() < 0.6F) {
         double var7 = var4.nextDouble() * Math.PI * 2.0;
         double var9 = var4.nextDouble() * 0.8;
         var0.level
            .addParticle(
               ParticleTypes.END_ROD,
               var6.x + Math.cos(var7) * var9,
               var1.getBlockPos().getY() + 43.0 + 0.2,
               var6.z + Math.sin(var7) * var9,
               0.0,
               0.15 + var4.nextDouble() * 0.15,
               0.0
            );
      }

      LocalPlayer var15 = var0.player;
      boolean var8 = var5 && !var15.getAbilities().flying && var1.inLift(var15);
      if (var8) {
         Vec3 var16 = var15.getDeltaMovement();
         var15.setDeltaMovement(var16.x * 0.8 + (var6.x - var15.getX()) * 0.06, var16.y, var16.z * 0.8 + (var6.z - var15.getZ()) * 0.06);
         var15.fallDistance = 0.0F;

         for (int var10 = 0; var10 < 3; var10++) {
            double var11 = var4.nextDouble() * Math.PI * 2.0;
            double var13 = 0.6 + var4.nextDouble() * 0.4;
            var0.level
               .addParticle(
                  var10 == 0 ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
                  var15.getX() + Math.cos(var11) * var13,
                  var15.getY() + 3.0 + var4.nextDouble() * 3.0,
                  var15.getZ() + Math.sin(var11) * var13,
                  0.0,
                  -0.4 - var4.nextDouble() * 0.3,
                  0.0
               );
         }

         if (!RIDING.contains(var2)) {
            var0.level.playLocalSound(var15.getX(), var15.getY(), var15.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.9F, 1.6F, false);
         }

         if (var0.level.getGameTime() % 30L == 0L) {
            float var17 = (float)((var15.getY() - var1.getBlockPos().getY() - 43.0) / Math.max(1.0, var1.riftHeight() - 43.0));
            var0.level
               .playLocalSound(var15.getX(), var15.getY(), var15.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.2F + 0.8F * var17, false);
         }

         Glows.want("spire_rider:" + var2, new Glow(var15.getX(), var15.getY() + 1.0, var15.getZ(), 7.0F, 0.5F, 0.78F, 1.0F, 1.2F));
         RIDING.add(var2);
      } else {
         RIDING.remove(var2);
      }
   }

   private static void lights(Minecraft var0, RiftSpireBlockEntity var1, float var2) {
      BlockPos var3 = var1.getBlockPos();
      double var4 = var0.player.distanceToSqr(var3.getX() + 0.5, var3.getY() + 40, var3.getZ() + 0.5);
      if (!(var4 > 78400.0)) {
         int var6 = RiftConfig.<Integer>get(RiftConfig.SPIRE_EFFECTS);
         boolean var7 = var4 < (var6 >= 2 ? 12544 : (var6 == 1 ? 5184 : 0));
         long var8 = var3.asLong();
         double var10 = var3.getX() + 0.5;
         double var12 = var3.getY();
         double var14 = var3.getZ() + 0.5;
         float var16 = (float)var0.level.getGameTime();
         float var17 = SpireLightning.flash(var1, var16);
         boolean var18 = var1.hasPower();
         float var19 = 65.1F - 2.9F * (1.0F - RiftSpireBlockEntity.emerge(var2));
         if (var2 > 0.01F || var17 > 0.02F) {
            want("spire:" + var8, var10, var12 + var19, var14, 20.0F + 20.0F * var2 + 10.0F * var17, 0.7F, 0.45F, 1.0F, 2.0F * var2 + 2.5F * var17);
         }

         float var20 = var1.beam(0.0F);
         if (var20 > 0.3F) {
            float var21 = 71.1F;
            float var22 = var21 + (var1.riftHeight() - var21) * var20;
            int var23 = var7 ? 6 : 3;

            for (int var24 = 0; var24 < var23; var24++) {
               want(
                  "spire_beam:" + var8 + ":" + var24,
                  var10,
                  var12 + var21 + (var22 - var21) * (var24 + 0.5F) / var23,
                  var14,
                  var7 ? 24.0F : 36.0F,
                  0.62F,
                  0.55F,
                  1.0F,
                  1.5F * var20
               );
            }

            want("spire_deck:" + var8, var10, var12 + 6.0, var14, 28.0F, 0.5F, 0.6F, 1.0F, 1.2F * var20);
         }

         if (var7) {
            float var26 = var18 ? var1.meter(0.0F) : 0.0F;
            float[] var27 = new float[]{13.0F, 25.0F, 37.0F, 49.0F};

            for (int var28 = 0; var28 < var27.length; var28++) {
               float var33 = (var27[var28] - 5.4F) / 52.0F;
               if (var1.overloading()) {
                  float var25 = Mth.frac(var16 * (0.008F + 0.02F * var1.overloadFraction()) + var28 / 4.0F);
                  want("spire_band:" + var8 + ":" + var28, var10, var12 + var27[var28], var14, 10.0F, 1.0F, 0.15F, 0.1F, 1.3F * (0.3F + 0.7F * (1.0F - var25)));
               } else if (var26 > var33) {
                  want(
                     "spire_band:" + var8 + ":" + var28,
                     var10,
                     var12 + var27[var28],
                     var14,
                     9.0F,
                     0.6F,
                     0.45F,
                     1.0F,
                     0.7F * Math.min(1.0F, (var26 - var33) * 8.0F)
                  );
               }
            }

            if (var1.isFormed()) {
               Vec3 var29 = var1.toWorld(0.0, 2.5, 0.0);
               if (var1.overloading()) {
                  float var34 = var16 % 20.0F < 10.0F ? 1.0F : 0.25F;
                  want("spire_room:" + var8, var29.x, var29.y, var29.z, 8.0F, 1.0F, 0.12F, 0.08F, 1.6F * var34);
               } else if (!var1.breakerOff() || var1.getState() != State.IDLE) {
                  want("spire_room:" + var8, var29.x, var29.y, var29.z, 7.0F, 0.92F, 0.95F, 1.0F, 1.0F);
               }

               if (!var1.breakerOff()) {
                  Vec3 var35 = var1.toWorld(-1.4, 3.2, 11.05);
                  want("spire_desk:" + var8, var35.x, var35.y, var35.z, 9.0F, 1.0F, 0.9F, 0.75F, 0.9F);
               }
            }

            if (var1.getState() == State.OPEN && var1.openAmount(0.0F) > 0.6F && !var1.overloading()) {
               Vec3 var30 = var1.toWorld(0.0, 44.2, 5.7);
               want("spire_lift:" + var8, var30.x, var30.y, var30.z, 10.0F, 0.5F, 0.78F, 1.0F, 1.3F);
            }

            if (var1.overloading()) {
               float var31 = var1.overloadFraction();
               float var36 = 0.6F + 0.4F * Mth.sin(var16 * (0.6F + 1.2F * var31));
               want("spire_alarm:" + var8, var10, var12 + 65.1 - 2.0, var14, 40.0F, 1.0F, 0.15F + 0.35F * var31, 0.1F, (2.2F + 1.5F * var31) * var36);
            } else if (var1.burntOut() && var1.getState() == State.IDLE) {
               float var32 = 0.5F + 0.3F * Mth.sin(var16 * 1.7F) + 0.2F * Mth.sin(var16 * 4.3F);
               want("spire_alarm:" + var8, var10, var12 + 65.1 - 2.0, var14, 16.0F, 1.0F, 0.45F, 0.15F, 1.2F * var32);
            }
         }
      }
   }

   private static void want(String var0, double var1, double var3, double var5, float var7, float var8, float var9, float var10, float var11) {
      Glows.want(var0, new Glow(var1, var3, var5, var7, var8, var9, var10, var11));
   }

   public static void open(Open var0) {
      Minecraft.getInstance().setScreen(new SpireScreen(var0));
   }

   public static void tick(RiftSpireBlockEntity var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && var0.isFormed()) {
         BlockPos var2 = var0.getBlockPos();
         float var3 = var0.charge(0.0F);
         lights(var1, var0, var3);
         lift(var1, var0);
         SpireLightning.tick(var0);
         boolean var4 = var0.burntOut() && var0.burntSecondsLeft() >= 118;
         Boolean var5 = (Boolean)LAST_BURNT.put(var2.asLong(), var4);
         if (var4 && var5 != null && !var5) {
            RUPTURE_AT.put(var2.asLong(), (float)var1.level.getGameTime());
         }

         if (var0.built(0.0F) < 1.0F && var1.level.getGameTime() % 9L == 0L) {
            RandomSource var6 = var1.level.random;

            for (int var7 = 0; var7 < 14; var7++) {
               double var8 = var6.nextDouble() * Math.PI * 2.0;
               double var10 = 2.0 + var6.nextDouble() * 6.0;
               var1.level
                  .addParticle(
                     var7 % 4 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.POOF,
                     var2.getX() + 0.5 + Math.cos(var8) * var10,
                     var2.getY() + 0.7,
                     var2.getZ() + 0.5 + Math.sin(var8) * var10,
                     Math.cos(var8) * 0.15,
                     0.05 + var6.nextDouble() * 0.1,
                     Math.sin(var8) * 0.15
                  );
            }
         }

         RandomSource var24 = var1.level.random;
         double var25 = var2.getX() + 0.5;
         double var9 = var2.getZ() + 0.5;
         double var11 = var2.getY();
         boolean var13 = var1.player != null && var1.player.distanceToSqr(var25, var11 + 30.0, var9) < 32400.0;
         float var14 = var0.spool(0.0F);
         if (var13 && var0.hasPower()) {
            float var15 = Math.max(var14, var3);

            for (int var16 = 0; var16 < 3; var16++) {
               if (!(var24.nextFloat() > var15 * 0.9F)) {
                  double var17 = var24.nextDouble() * Math.PI * 2.0;
                  double var19 = 6.0 + var24.nextDouble() * 48.0;
                  double var21 = 2.6 - (var19 - 5.4) / 2.0 * 0.045 + 0.5;
                  var1.level
                     .addParticle(
                        ParticleTypes.END_ROD,
                        var25 + Math.cos(var17) * var21,
                        var11 + var19,
                        var9 + Math.sin(var17) * var21,
                        -Math.sin(var17) * 0.08,
                        0.35 + 0.5 * var15,
                        Math.cos(var17) * 0.08
                     );
               }
            }

            if (var0.getState() == State.OPEN || var14 > 0.6F) {
               for (int var29 = 0; var29 < RiftSpireBlockEntity.BANKS.length; var29++) {
                  if (!(var24.nextFloat() > 0.08F)) {
                     Vec3 var33 = var0.bank(var29);
                     double var18 = var25 + var33.x;
                     double var20 = var9 + var33.z;
                     var1.level
                        .addParticle(
                           ParticleTypes.CLOUD,
                           var18 + (var24.nextDouble() - 0.5) * 0.4,
                           var11 + 6.3,
                           var20 + (var24.nextDouble() - 0.5) * 0.4,
                           (var24.nextDouble() - 0.5) * 0.04,
                           0.12 + var24.nextDouble() * 0.08,
                           (var24.nextDouble() - 0.5) * 0.04
                        );
                  }
               }
            }

            if (var0.beam(0.0F) > 0.3F && var24.nextFloat() < 0.6F) {
               double var30 = var24.nextDouble() * Math.PI * 2.0;
               double var42 = 1.5 + var24.nextDouble() * 2.5;
               var1.level
                  .addParticle(
                     ParticleTypes.FIREWORK,
                     var25 + Math.cos(var30) * var42,
                     var11 + 65.1 + var24.nextDouble() * 4.0,
                     var9 + Math.sin(var30) * var42,
                     Math.cos(var30) * 0.12,
                     -0.05 - var24.nextDouble() * 0.1,
                     Math.sin(var30) * 0.12
                  );
            }
         }

         if (var13 && var0.burntOut() && var0.getState() == State.IDLE) {
            for (int var26 = 0; var26 < 2; var26++) {
               var1.level
                  .addParticle(
                     ParticleTypes.LARGE_SMOKE,
                     var25 + (var24.nextDouble() - 0.5) * 5.0,
                     var11 + 65.1 - 3.0 + var24.nextDouble() * 4.0,
                     var9 + (var24.nextDouble() - 0.5) * 5.0,
                     0.0,
                     0.12 + var24.nextDouble() * 0.1,
                     0.0
                  );
            }

            if (var24.nextFloat() < 0.15F) {
               var1.level
                  .addParticle(
                     ParticleTypes.LAVA, var25 + (var24.nextDouble() - 0.5) * 4.0, var11 + 65.1, var9 + (var24.nextDouble() - 0.5) * 4.0, 0.0, 0.0, 0.0
                  );
            }
         }

         if (var13 && var0.overloading()) {
            float var27 = var0.overloadFraction();
            float var31 = Mth.clamp((var27 - 0.35F + 0.1F) / 0.4F, 0.0F, 1.0F);

            for (int var34 = 0; var34 < 4 && var31 > 0.0F; var34++) {
               if (!(var24.nextFloat() > 0.35F + 0.5F * var31)) {
                  double var43 = var34 * Math.PI / 2.0 + (Math.PI / 4);
                  double var51 = Math.sin(var43);
                  double var22 = Math.cos(var43);
                  var1.level
                     .addParticle(
                        ParticleTypes.CLOUD,
                        var25 + var51 * 3.2,
                        var11 + 65.1 - 4.4,
                        var9 + var22 * 3.2,
                        var51 * (0.3 + 0.3 * var31),
                        0.02 + var24.nextDouble() * 0.05,
                        var22 * (0.3 + 0.3 * var31)
                     );
               }
            }

            for (int var35 = 0; var35 < (int)(4.0F * var31); var35++) {
               double var44 = var24.nextDouble() * Math.PI * 2.0;
               double var52 = 2.5 + var24.nextDouble() * 1.5;
               var1.level
                  .addParticle(
                     var35 % 2 == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.FIREWORK,
                     var25 + Math.cos(var44) * var52,
                     var11 + 65.1 - 5.0,
                     var9 + Math.sin(var44) * var52,
                     Math.cos(var44) * 0.1,
                     -0.2 - var24.nextDouble() * 0.2,
                     Math.sin(var44) * 0.1
                  );
            }

            if (var27 > 0.7F) {
               if (var24.nextFloat() < 0.4F) {
                  var1.level
                     .addParticle(
                        ParticleTypes.DRIPPING_LAVA,
                        var25 + (var24.nextDouble() - 0.5) * 5.0,
                        var11 + 65.1 - 6.0,
                        var9 + (var24.nextDouble() - 0.5) * 5.0,
                        0.0,
                        0.0,
                        0.0
                     );
               }

               if (var24.nextFloat() < 0.3F) {
                  double var36 = var24.nextDouble() * Math.PI * 2.0;
                  var1.level
                     .addParticle(
                        ParticleTypes.CLOUD,
                        var25 + Math.cos(var36) * 5.0,
                        var11 + 0.8,
                        var9 + Math.sin(var36) * 5.0,
                        Math.cos(var36) * 0.25,
                        0.05,
                        Math.sin(var36) * 0.25
                     );
               }
            }

            for (int var37 = 0; var37 < 2; var37++) {
               double var45 = var24.nextDouble() * Math.PI * 2.0;
               double var53 = 2.0 + var24.nextDouble() * 2.5;
               var1.level
                  .addParticle(
                     ParticleTypes.LARGE_SMOKE,
                     var25 + Math.cos(var45) * var53,
                     var11 + 65.1 - 4.0 + var24.nextDouble() * 4.0,
                     var9 + Math.sin(var45) * var53,
                     Math.cos(var45) * 0.05,
                     0.15 + var24.nextDouble() * 0.1,
                     Math.sin(var45) * 0.05
                  );
            }

            for (int var38 = 0; var38 < RiftSpireBlockEntity.BANKS.length; var38++) {
               Vec3 var46 = var0.bank(var38);
               var1.level
                  .addParticle(
                     ParticleTypes.CLOUD,
                     var25 + var46.x,
                     var11 + 6.2,
                     var9 + var46.z,
                     (var24.nextDouble() - 0.5) * 0.1,
                     0.3 + var24.nextDouble() * 0.2,
                     (var24.nextDouble() - 0.5) * 0.1
                  );
            }
         }

         float var28 = var0.getState() == State.RUNUP ? var0.progress(0.0F) : -1.0F;
         Float var32 = (Float)LAST_PROGRESS.put(var2.asLong(), var28);
         if (var13 && var32 != null && var28 >= 0.0F) {
            for (float var54 : new float[]{0.08F, 0.25F, 0.4F, 0.55F}) {
               if (var32 < var54 && var28 >= var54) {
                  for (int var56 = 0; var56 < RiftSpireBlockEntity.BANKS.length; var56++) {
                     Vec3 var57 = var0.bank(var56);

                     for (int var23 = 0; var23 < 12; var23++) {
                        var1.level
                           .addParticle(
                              ParticleTypes.CLOUD,
                              var25 + var57.x,
                              var11 + 6.0,
                              var9 + var57.z,
                              (var24.nextDouble() - 0.5) * 0.25,
                              0.25 + var24.nextDouble() * 0.3,
                              (var24.nextDouble() - 0.5) * 0.25
                           );
                     }
                  }

                  var1.level.playLocalSound(var25, var11 + 4.0, var9, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3.0F, 0.5F + var54, false);
                  var1.level.playLocalSound(var25, var11 + 6.0, var9, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 2.0F, 0.6F, false);
               }
            }
         }

         if (var13 && var0.getState() == State.RUNUP && var14 > 0.25F && var24.nextFloat() < var14 * 0.8F) {
            double var40 = var24.nextDouble() * Math.PI * 2.0;
            var1.level
               .addParticle(
                  ParticleTypes.CLOUD,
                  var25 + Math.cos(var40) * 7.5,
                  var11 + 0.7,
                  var9 + Math.sin(var40) * 7.5,
                  Math.cos(var40) * 0.08,
                  -0.005,
                  Math.sin(var40) * 0.08
               );
         }

         float var41 = var0.beam(0.0F);
         Float var48 = (Float)LAST_BEAM.put(var2.asLong(), var41);
         if (var13 && var48 != null && var48 < 0.05F && var41 >= 0.05F) {
            for (int var50 = 0; var50 < 90; var50++) {
               double var55 = var50 * Math.PI * 2.0 / 90.0;
               double var58 = 0.5 + var24.nextDouble() * 0.4;
               var1.level
                  .addParticle(
                     var50 % 3 == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.POOF,
                     var25 + Math.cos(var55) * 4.5,
                     var11 + 0.8,
                     var9 + Math.sin(var55) * 4.5,
                     Math.cos(var55) * var58,
                     0.03,
                     Math.sin(var55) * var58
                  );
            }
         }
      }
   }
}
