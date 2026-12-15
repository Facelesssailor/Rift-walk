package com.riftwalk.client;

import com.riftwalk.compat.light.Glows;
import com.riftwalk.machine.RiftAnchorBlockEntity;
import com.riftwalk.machine.SkyRifts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class AnchorClient {
   private static int dwell;
   private static long dwellAt;

   private AnchorClient() {
   }

   public static void tick(Level var0, BlockPos var1) {
      Minecraft var2 = Minecraft.getInstance();
      LocalPlayer var3 = var2.player;
      if (var3 != null && var0 == var2.level) {
         double var4 = var1.getX() + 0.5;
         double var6 = var1.getZ() + 0.5;
         double var8 = var1.getY() + 1;
         if (!(Math.hypot(var3.getX() - var4, var3.getZ() - var6) > 96.0)) {
            double[] var10 = new double[1];
            if (RiftAnchorBlockEntity.over(SkyRifts.client(var0), var1, var10) != null) {
               RandomSource var11 = var0.random;
               if (var11.nextFloat() < 0.6F) {
                  double var12 = var11.nextDouble() * Math.PI * 2.0;
                  double var14 = var11.nextDouble() * 0.9;
                  var0.addParticle(
                     ParticleTypes.END_ROD,
                     var4 + Math.cos(var12) * var14,
                     var8 + 0.1,
                     var6 + Math.sin(var12) * var14,
                     0.0,
                     0.15 + var11.nextDouble() * 0.15,
                     0.0
                  );
               }

               Glows.want("anchor_lift:" + var1.asLong(), new Glows.Glow(var4, var8 + 1.5, var6, 10.0F, 0.5F, 0.78F, 1.0F, 1.3F));
               double var23 = var3.getX() - var4;
               double var24 = var3.getZ() - var6;
               boolean var16 = var23 * var23 + var24 * var24 < 0.9025 && !var3.getAbilities().flying;
               long var17 = var0.getGameTime();
               if (var16 && var3.getY() <= var8 + 1.0) {
                  if (var17 != dwellAt) {
                     dwell++;
                     dwellAt = var17;
                  }

                  float var19 = Math.min(1.0F, dwell / 30.0F);

                  for (int var20 = 0; var20 < 1 + (int)(4.0F * var19); var20++) {
                     double var21 = var17 * (0.2 + 0.4 * var19) + var20 * 1.3;
                     var0.addParticle(
                        ParticleTypes.ELECTRIC_SPARK,
                        var4 + Math.cos(var21) * 0.9,
                        var3.getY() + 0.1 + var19 * 1.6 * var11.nextDouble(),
                        var6 + Math.sin(var21) * 0.9,
                        0.0,
                        0.05,
                        0.0
                     );
                  }
               } else if (var17 - dwellAt > 2L) {
                  dwell = 0;
               }

               if (var16 && var3.getY() > var8 + 1.0 && var3.hasEffect(MobEffects.LEVITATION)) {
                  Vec3 var25 = var3.getDeltaMovement();
                  var3.setDeltaMovement(var25.x * 0.8 + (var4 - var3.getX()) * 0.06, var25.y, var25.z * 0.8 + (var6 - var3.getZ()) * 0.06);
                  var3.fallDistance = 0.0F;
                  if (var11.nextFloat() < 0.6F) {
                     var0.addParticle(
                        ParticleTypes.END_ROD,
                        var3.getX() + (var11.nextDouble() - 0.5) * 1.6,
                        var3.getY() + 3.0 + var11.nextDouble() * 3.0,
                        var3.getZ() + (var11.nextDouble() - 0.5) * 1.6,
                        0.0,
                        -0.5,
                        0.0
                     );
                  }
               }
            }
         }
      }
   }
}
