package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.compat.light.Glows.Glow;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.machine.SkyRifts.Rift;
import com.riftwalk.registry.ModParticles;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class TearClient {
   private static Rift windRift;
   private static float here;
   private static double px;
   private static double pz;
   private static boolean hideRain;
   private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.62F, 0.42F, 1.0F), 1.1F);

   private TearClient() {
   }

   public static boolean hideRain() {
      return hideRain;
   }

   public static Vec3 wind(double var0, double var2, double var4) {
      Rift var6 = windRift;
      if (var6 == null) {
         return null;
      }

      double var7 = var0 - px;
      double var9 = var4 - pz;
      if (var7 * var7 + var9 * var9 > 5184.0) {
         return null;
      }

      float var11 = SkyRifts.under(var6, var0, var4);
      if (var11 < 0.02F) {
         return null;
      }

      Vec3 var12 = SkyRifts.underLine(var6, var0, var2, var4);
      double var13 = var12.x - var0;
      double var15 = var12.z - var4;
      double var17 = Math.sqrt(var13 * var13 + var15 * var15);
      if (var17 < 2.0) {
         return new Vec3(0.0, 0.002 * var11, 0.0);
      }

      double var19 = 0.0035 * var11 * Math.min(1.0, (var17 - 2.0) / 6.0);
      return new Vec3(var13 / var17 * var19, 8.0E-4 * var11, var15 / var17 * var19);
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      ClientLevel var2 = var1.level;
      windRift = null;
      hideRain = false;
      if (var2 != null && var1.player != null && !var1.isPaused() && RiftConfig.<Boolean>get(RiftConfig.TEAR_WORLD)) {
         List var3 = SkyRifts.client(var2);
         if (!var3.isEmpty()) {
            LocalPlayer var4 = var1.player;
            px = var4.getX();
            pz = var4.getZ();
            Rift[] var5 = new Rift[1];
            here = SkyRifts.under(var3, px, pz, var5);
            float var6 = here;
            if (var5[0] == null) {
               for (int var7 = 0; var7 < 4 && var5[0] == null; var7++) {
                  double var8 = var7 * Math.PI / 2.0;
                  var6 = SkyRifts.under(var3, px + Math.cos(var8) * 40.0, pz + Math.sin(var8) * 40.0, var5);
               }
            }

            if (var5[0] != null) {
               Rift var10 = var5[0];
               boolean var11 = RiftConfig.<Boolean>get(RiftConfig.TEAR_WIND);
               if (var11) {
                  windRift = var10;
               }

               RandomSource var9 = var2.random;
               if (var11 && var6 > 0.05F) {
                  leaves(var1, var2, var10, var9);
                  grass(var1, var2, var10, var9);
               }

               haze(var1, var2, var9);
               rain(var1, var2, var9);
            }
         }
      }
   }

   private static void leaves(Minecraft var0, ClientLevel var1, Rift var2, RandomSource var3) {
      MutableBlockPos var4 = new MutableBlockPos();

      for (int var5 = 0; var5 < 40; var5++) {
         var4.set(px + (var3.nextDouble() - 0.5) * 40.0, var0.player.getY() - 4.0 + var3.nextInt(18), pz + (var3.nextDouble() - 0.5) * 40.0);
         BlockState var6 = var1.getBlockState(var4);
         if (var6.is(BlockTags.LEAVES)) {
            float var7 = SkyRifts.under(var2, var4.getX(), var4.getZ());
            if (!(var3.nextFloat() > 0.35F * var7) && var1.getBlockState(var4.below()).isAir()) {
               int var8 = var0.getBlockColors().getColor(var6, var1, var4, 0);
               if (var8 == -1) {
                  var8 = BiomeColors.getAverageFoliageColor(var1, var4);
               }

               spawn(
                  var0,
                  (SimpleParticleType)ModParticles.TEAR_LEAF.get(),
                  var4.getX() + var3.nextDouble(),
                  var4.getY() - 0.05,
                  var4.getZ() + var3.nextDouble(),
                  gust(var2, var4, var7, 0.03),
                  var8,
                  1.0F
               );
            }
         }
      }
   }

   private static void grass(Minecraft var0, ClientLevel var1, Rift var2, RandomSource var3) {
      MutableBlockPos var4 = new MutableBlockPos();

      for (int var5 = 0; var5 < 30; var5++) {
         int var6 = Mth.floor(px + (var3.nextDouble() - 0.5) * 36.0);
         int var7 = Mth.floor(pz + (var3.nextDouble() - 0.5) * 36.0);
         int var8 = var1.getHeight(Types.WORLD_SURFACE, var6, var7);
         if (!(Math.abs(var8 - var0.player.getY()) > 16.0)) {
            var4.set(var6, var8 - 1, var7);
            BlockState var9 = var1.getBlockState(var4);
            float var10;
            if (var9.is(Blocks.SHORT_GRASS) || var9.is(Blocks.TALL_GRASS) || var9.is(Blocks.FERN) || var9.is(Blocks.LARGE_FERN)) {
               var10 = 0.3F;
            } else if (var9.is(Blocks.GRASS_BLOCK)) {
               var10 = 0.06F;
            } else {
               if (!var9.is(BlockTags.FLOWERS)) {
                  continue;
               }

               var10 = 0.12F;
            }

            float var11 = SkyRifts.under(var2, var6, var7);
            if (!(var3.nextFloat() > var10 * var11)) {
               double var12 = var9.is(Blocks.GRASS_BLOCK) ? var8 + 0.05 : var8 - 1 + 0.4 + var3.nextDouble() * 0.4;
               spawn(
                  var0,
                  (SimpleParticleType)ModParticles.TEAR_BLADE.get(),
                  var6 + var3.nextDouble(),
                  var12,
                  var7 + var3.nextDouble(),
                  gust(var2, var4, var11, 0.05),
                  BiomeColors.getAverageGrassColor(var1, var4),
                  1.0F
               );
            }
         }
      }
   }

   private static Vec3 gust(Rift var0, BlockPos var1, float var2, double var3) {
      Vec3 var5 = SkyRifts.underLine(var0, var1.getX(), var1.getY(), var1.getZ());
      double var6 = var5.x - var1.getX();
      double var8 = var5.z - var1.getZ();
      double var10 = Math.max(1.0, Math.hypot(var6, var8));
      return new Vec3(var6 / var10 * 0.07 * var2, var3 * (0.5 + var2), var8 / var10 * 0.07 * var2);
   }

   private static void spawn(Minecraft var0, SimpleParticleType var1, double var2, double var4, double var6, Vec3 var8, int var9, float var10) {
      Particle var11 = var0.particleEngine.createParticle(var1, var2, var4, var6, var8.x, var8.y, var8.z);
      if (var11 != null) {
         TearParticle.tint(var11, var9, var10);
      }
   }

   private static void haze(Minecraft var0, ClientLevel var1, RandomSource var2) {
      if (!(here < 0.05F)) {
         LocalPlayer var3 = var0.player;
         Glows.want("tear_ground", new Glow(px, var3.getY() + 3.0, pz, 30.0F, 0.6F, 0.35F, 1.0F, 0.45F * here));

         for (int var4 = 0; var4 < 8; var4++) {
            if (!(var2.nextFloat() > here)) {
               double var5 = px + (var2.nextDouble() - 0.5) * 30.0;
               double var7 = pz + (var2.nextDouble() - 0.5) * 30.0;
               int var9 = var1.getHeight(Types.MOTION_BLOCKING, Mth.floor(var5), Mth.floor(var7));
               if (!(Math.abs(var9 - var3.getY()) > 12.0)) {
                  double var10 = var9 + 0.1 + var2.nextDouble() * 1.4;
                  if (var4 == 0 && var2.nextInt(3) == 0) {
                     var1.addParticle(ParticleTypes.END_ROD, var5, var10, var7, 0.0, 0.01 + var2.nextDouble() * 0.02, 0.0);
                  } else {
                     var1.addParticle(DUST, var5, var10, var7, 0.0, 0.02 + var2.nextDouble() * 0.03, 0.0);
                  }
               }
            }
         }
      }
   }

   private static void rain(Minecraft var0, ClientLevel var1, RandomSource var2) {
      float var3 = var1.getRainLevel(1.0F);
      if (!(var3 < 0.1F) && !(here < 0.3F)) {
         hideRain = here > 0.45F;
         LocalPlayer var4 = var0.player;
         BlockPos var5 = var4.blockPosition();
         Precipitation var6 = ((Biome)var1.getBiome(var5).value()).getPrecipitationAt(var5);
         if (var6 != Precipitation.NONE) {
            boolean var7 = var6 == Precipitation.SNOW;
            int var8 = Math.round((var7 ? 6 : 14) * var3 * here);

            for (int var9 = 0; var9 < var8; var9++) {
               double var10 = px + (var2.nextDouble() - 0.5) * 28.0;
               double var12 = pz + (var2.nextDouble() - 0.5) * 28.0;
               int var14 = var1.getHeight(Types.MOTION_BLOCKING, Mth.floor(var10), Mth.floor(var12));
               if (!(var14 > var4.getY() + 10.0) && !(var14 < var4.getY() - 14.0)) {
                  double var15 = var14 + var2.nextDouble() * 3.0;
                  double var17 = var7 ? 0.08 + var2.nextDouble() * 0.06 : 0.45 + var2.nextDouble() * 0.3;
                  if (var7) {
                     spawn(
                        var0,
                        (SimpleParticleType)ModParticles.TEAR_RAIN.get(),
                        var10,
                        var15,
                        var12,
                        new Vec3((var2.nextDouble() - 0.5) * 0.04, var17, (var2.nextDouble() - 0.5) * 0.04),
                        16054015,
                        0.9F
                     );
                  } else {
                     spawn(var0, (SimpleParticleType)ModParticles.TEAR_RAIN.get(), var10, var15, var12, new Vec3(0.0, var17, 0.0), 12571903, 0.8F);
                  }

                  if (!var7 && var9 % 4 == 0) {
                     var1.addParticle(ParticleTypes.SPLASH, var10, var14 + 0.05, var12, 0.0, 0.1, 0.0);
                  }
               }
            }
         }
      }
   }
}
