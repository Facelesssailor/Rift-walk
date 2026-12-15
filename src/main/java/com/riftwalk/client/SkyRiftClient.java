package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.compat.light.Glows.Glow;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.machine.SkyRifts.Rift;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class SkyRiftClient {
   private static final Map<Long, SkyRiftClient.Shown> SHOWN = new HashMap();
   private static float tint;
   private static ResourceKey<Level> lastDim;
   private static float night;
   private static float cloudless;

   private SkyRiftClient() {
   }

   public static List<Rift> visible(float var0) {
      ArrayList var1 = new ArrayList(SHOWN.size());

      for (SkyRiftClient.Shown var3 : SHOWN.values()) {
         float var4 = Mth.lerp(var0, var3.prevOpen, var3.open);
         if (!(var4 < 0.002F)) {
            Rift var5 = var3.last;
            var1.add(new Rift(var5.id(), var5.x(), var5.y(), var5.z(), var5.yaw(), var5.length(), var5.width(), var4, (int)var3.age, var5.exit()));
         }
      }

      return var1;
   }

   public static float dusk() {
      return tint;
   }

   public static boolean partsClouds() {
      return cloudless > 0.1F;
   }

   public static float night() {
      return night;
   }

   public static float glow() {
      return tint * night * RiftConfig.<Integer>get(RiftConfig.SKY_NIGHT_GLOW).intValue() / 100.0F;
   }

   public static float stars() {
      return Math.min(1.0F, tint * 1.6F);
   }

   @SubscribeEvent
   public static void onFogColour(ComputeFogColor var0) {
      float var1 = tint * 0.75F;
      if (!(var1 <= 0.001F)) {
         var0.setRed(var0.getRed() + (0.12F - var0.getRed()) * var1);
         var0.setGreen(var0.getGreen() + (0.05F - var0.getGreen()) * var1);
         var0.setBlue(var0.getBlue() + (0.22F - var0.getBlue()) * var1);
         float var2 = glow() * 0.7F;
         if (!(var2 <= 0.001F)) {
            var0.setRed(var0.getRed() + (0.25F - var0.getRed()) * var2);
            var0.setGreen(var0.getGreen() + (0.09F - var0.getGreen()) * var2);
            var0.setBlue(var0.getBlue() + (0.42F - var0.getBlue()) * var2);
         }
      }
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && var1.player != null) {
         if (lastDim != null && !lastDim.equals(var1.level.dimension())) {
            for (SkyRiftClient.Shown var21 : SHOWN.values()) {
               if (var21.drone != null) {
                  var21.drone.stopNow();
               }
            }

            SHOWN.clear();
         }

         lastDim = var1.level.dimension();
         List var20 = SkyRifts.client(var1.level);
         HashSet var22 = new HashSet();

         for (Rift var5 : (java.lang.Iterable<Rift>)(Object)(var20)) {
            var22.add(var5.id());
            SkyRiftClient.Shown var6 = (SkyRiftClient.Shown)SHOWN.computeIfAbsent(var5.id(), var0x -> new SkyRiftClient.Shown());
            var6.last = var5;
            if (Math.abs(var5.open() - var6.target) > 1.0E-5F) {
               var6.rate = Mth.clamp((var5.open() - var6.target) / Math.max(1, var6.since), -0.05F, 0.05F);
               var6.since = 0;
               var6.falling = var5.open() < var6.target;
            }

            var6.target = var5.open();
            var6.age = Math.max(var6.age, var5.age());
         }

         Vec3 var23 = var1.gameRenderer.getMainCamera().getPosition();
         float var24 = 0.0F;
         float var25 = 0.0F;
         boolean var7 = RiftConfig.<Boolean>get(RiftConfig.SKY_ATMOSPHERE);
         Iterator var8 = SHOWN.entrySet().iterator();

         while (var8.hasNext()) {
            SkyRiftClient.Shown var9 = (SkyRiftClient.Shown)((Entry)var8.next()).getValue();
            if (!var22.contains(var9.last.id())) {
               var9.target = 0.0F;
               var9.rate = Math.min(var9.rate, -0.012F);
               var9.falling = true;
            }

            float var10 = var9.open;
            var9.prevOpen = var9.open;
            var9.since++;
            float var11 = Mth.clamp(var9.target + var9.rate * Math.min(var9.since, 12), 0.0F, 1.0F);
            if (var9.rate > 0.0F) {
               var11 = Math.min(var11, 1.0F);
            }

            var9.open = var9.open + Mth.clamp((var11 - var9.open) * 0.3F, -0.03F, 0.03F);
            if (var9.target <= 0.0F && var9.open < 0.002F) {
               var9.open = 0.0F;
            }

            if (var9.open > 0.98F) {
               var9.age++;
            }

            Rift var12 = var9.last;
            double var13 = nearest(var12, var23).distanceTo(var23);
            float var15 = (float)Mth.clamp(1.0 - var13 / 900.0, 0.0, 1.0);
            if (!var9.torn && var9.target > 0.02F) {
               var9.torn = true;
               play((SoundEvent)ModSounds.SKY_TEAR.get(), var12, var23, 0.25F + 0.9F * var15, 1.0F);
            }

            if (var9.torn && !var9.sealing && var9.falling && var9.open > 0.1F) {
               var9.sealing = true;
               var1.getSoundManager().stop(((SoundEvent)ModSounds.SKY_TEAR.get()).getLocation(), SoundSource.AMBIENT);
               play((SoundEvent)ModSounds.SKY_RIFT_CLOSE.get(), var12, var23, 0.25F + 0.9F * var15, 1.0F);
            }

            if (!var9.falling) {
               var9.sealing = false;
            }

            if (var9.open > 0.05F && (var9.drone == null || var9.drone.isStopped())) {
               var9.drone = new SkyRiftClient.Drone(var9);
               var1.getSoundManager().play(var9.drone);
            }

            double var16 = var12.length() * 1.8;
            float var18 = (float)Mth.clamp(1.0 - Math.hypot(var23.x - var12.x(), var23.z - var12.z()) / var16, 0.0, 1.0);
            if (var7) {
               var24 = Math.max(var24, var9.open * (var18 * var18 * (3.0F - 2.0F * var18)) * 0.78F);
            }

            if (var9.open > 0.002F || var9.target > 0.0F) {
               var25 = Math.max(var25, var18);
            }

            shards(var1, var12, var9.open, var23);
            if (var7) {
               storm(var1, var12, var9.open, var23);
            }

            if (var9.open <= 0.001F && var9.target <= 0.0F) {
               if (var9.drone != null) {
                  var9.drone.stopNow();
               }

               var8.remove();
            }
         }

         tint = tint + (var24 - tint) * 0.05F;
         cloudless = var25;
         float var26 = 1.0F;
         if (var1.level.dimensionType().hasSkyLight() && !var1.level.dimensionType().hasCeiling()) {
            float var27 = Mth.clamp(Mth.cos(var1.level.getTimeOfDay(1.0F) * (float) (Math.PI * 2)) * 2.0F + 0.5F, 0.0F, 1.0F);
            var26 = 1.0F - var27 * (1.0F - var1.level.getRainLevel(1.0F) * 0.4F);
         }

         night = night + (var26 - night) * 0.05F;
         nightAir(var1, var23);
      } else {
         for (SkyRiftClient.Shown var3 : SHOWN.values()) {
            if (var3.drone != null) {
               var3.drone.stopNow();
            }
         }

         SHOWN.clear();
         SkyRifts.clientSet(null, List.of());
         lastDim = null;
         tint = 0.0F;
      }
   }

   private static void nightAir(Minecraft var0, Vec3 var1) {
      float var2 = glow();
      if (!(var2 < 0.03F) && !var0.isPaused() && RiftConfig.<Boolean>get(RiftConfig.SKY_ATMOSPHERE)) {
         LocalPlayer var3 = var0.player;
         Glows.want("sky_glow", new Glow(var3.getX(), var3.getY() + 14.0, var3.getZ(), 44.0F, 0.55F, 0.32F, 1.0F, 0.55F * var2));
         RandomSource var4 = var0.level.random;

         for (int var5 = 0; var5 < 4; var5++) {
            if (!(var4.nextFloat() > var2)) {
               double var6 = var3.getX() + (var4.nextDouble() - 0.5) * 36.0;
               double var8 = var3.getZ() + (var4.nextDouble() - 0.5) * 36.0;
               int var10 = var0.level.getHeight(Types.MOTION_BLOCKING, (int)Math.floor(var6), (int)Math.floor(var8));
               if (!(Math.abs(var10 - var3.getY()) > 24.0)) {
                  double var11 = var10 + 0.2 + var4.nextDouble() * (var5 == 0 ? 6.0 : 1.5);
                  var0.level
                     .addParticle(
                        var5 % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                        var6,
                        var11,
                        var8,
                        (var4.nextDouble() - 0.5) * 0.01,
                        0.03 + var4.nextDouble() * 0.05,
                        (var4.nextDouble() - 0.5) * 0.01
                     );
               }
            }
         }
      }
   }

   static Vec3 nearest(Rift var0, Vec3 var1) {
      double var2 = Mth.clamp(var1.subtract(var0.centre()).dot(var0.dir()) / var0.length() + 0.5, 0.02, 0.98);
      return SkyRifts.axis(var0, var2);
   }

   private static void play(SoundEvent var0, Rift var1, Vec3 var2, float var3, float var4) {
      Vec3 var5 = nearest(var1, var2).subtract(var2).normalize().scale(10.0);
      Minecraft.getInstance()
         .getSoundManager()
         .play(
            new SimpleSoundInstance(
               var0.getLocation(),
               SoundSource.AMBIENT,
               var3,
               var4,
               SoundInstance.createUnseededRandom(),
               false,
               0,
               Attenuation.NONE,
               var2.x + var5.x,
               var2.y + var5.y,
               var2.z + var5.z,
               false
            )
         );
   }

   private static void storm(Minecraft var0, Rift var1, float var2, Vec3 var3) {
      if (!(var2 < 0.15F) && !var0.isPaused()) {
         RandomSource var4 = var0.level.random;
         double var5 = Math.hypot(var3.x - var1.x(), var3.z - var1.z());
         if (var5 < var1.length() * 0.7) {
            float var7 = (float)(1.0 - var5 / (var1.length() * 0.7)) * var2;

            for (int var8 = 0; var8 < 3; var8++) {
               if (!(var4.nextFloat() > var7)) {
                  double var9 = var3.x + (var4.nextDouble() - 0.5) * 60.0;
                  double var11 = var3.z + (var4.nextDouble() - 0.5) * 60.0;
                  double var13 = var3.y + (var4.nextDouble() - 0.3) * 20.0;
                  var0.level
                     .addParticle(
                        var4.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD,
                        var9,
                        var13,
                        var11,
                        (var1.x() - var9) * 0.002,
                        0.25 + var4.nextDouble() * 0.35,
                        (var1.z() - var11) * 0.002
                     );
               }
            }
         }
      }
   }

   private static void shards(Minecraft var0, Rift var1, float var2, Vec3 var3) {
      if (!(var2 < 0.2F) && !var0.isPaused()) {
         RandomSource var4 = var0.level.random;

         for (int var5 = 0; var5 < 6; var5++) {
            double var6 = 0.05 + var4.nextDouble() * 0.9;
            Vec3 var8 = SkyRifts.axis(var1, var6);
            if (!(var8.distanceToSqr(var3) > 19600.0)) {
               double var9 = SkyRifts.halfWidth(var1, var6);
               Vec3 var11 = SkyRifts.across(var1, var1.dir());
               double var12 = var4.nextBoolean() ? 1.0 : -1.0;
               Vec3 var14 = var8.add(var11.scale(var9 * var12 * 0.9)).add(0.0, (var4.nextDouble() - 0.5) * 4.0, 0.0);
               var0.level
                  .addParticle(
                     var4.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
                     var14.x,
                     var14.y,
                     var14.z,
                     (var4.nextDouble() - 0.5) * 0.05,
                     -0.08 - var4.nextDouble() * 0.15,
                     (var4.nextDouble() - 0.5) * 0.05
                  );
            }
         }
      }
   }

   private static final class Drone extends AbstractTickableSoundInstance {
      private final SkyRiftClient.Shown s;

      Drone(SkyRiftClient.Shown var1) {
         super((SoundEvent)ModSounds.SKY_RIFT_LOOP.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
         this.s = var1;
         this.looping = true;
         this.delay = 0;
         this.attenuation = Attenuation.NONE;
         this.volume = 0.01F;
         this.relative = false;
         this.place();
      }

      private void place() {
         Vec3 var1 = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
         Vec3 var2 = SkyRiftClient.nearest(this.s.last, var1);
         double var3 = var2.distanceTo(var1);
         Vec3 var5 = var2.subtract(var1).normalize().scale(8.0);
         this.x = var1.x + var5.x;
         this.y = var1.y + var5.y;
         this.z = var1.z + var5.z;
         this.volume = Math.max(0.001F, this.s.open * (0.15F + 0.85F * (float)Mth.clamp(1.0 - var3 / 700.0, 0.0, 1.0)));
      }

      public void tick() {
         if (this.s.open <= 0.002F) {
            this.stop();
         } else {
            this.place();
         }
      }

      void stopNow() {
         this.stop();
      }

      public boolean canStartSilent() {
         return true;
      }
   }

   private static final class Shown {
      Rift last;
      float open;
      float prevOpen;
      float target;
      float rate;
      int since;
      boolean falling;
      float age;
      boolean torn;
      boolean sealing;
      SkyRiftClient.Drone drone;
   }
}
