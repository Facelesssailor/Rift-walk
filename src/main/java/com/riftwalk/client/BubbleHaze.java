package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.Bubbles;
import com.riftwalk.machine.Bubbles.Bubble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer.FogMode;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor;
import net.neoforged.neoforge.client.event.ViewportEvent.RenderFog;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class BubbleHaze {
   private static float haze;
   private static float prevHaze;
   private static float inside;
   private static float prevInside;
   private static final double REACH = 7.0;

   private BubbleHaze() {
   }

   private static boolean enabled() {
      return RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_SCREEN_WARP);
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      prevHaze = haze;
      prevInside = inside;
      float var2 = 0.0F;
      float var3 = 0.0F;
      Vec3 var4 = null;
      Bubble var5 = null;
      if (var1.level != null && var1.player != null && enabled()) {
         var4 = var1.gameRenderer.getMainCamera().getPosition();

         for (Bubble var7 : Bubbles.active(var1.level)) {
            double var8 = Math.sqrt(
               (var4.x - var7.x()) * (var4.x - var7.x()) + (var4.y - var7.y()) * (var4.y - var7.y()) + (var4.z - var7.z()) * (var4.z - var7.z())
            );
            double var10 = Math.abs(var8 - var7.r());
            float var12 = (float)Mth.clamp(1.0 - var10 / 7.0, 0.0, 1.0);
            if (var12 > var2) {
               var2 = var12;
               var5 = var7;
            }

            if (var8 < var7.r()) {
               var3 = 1.0F;
            }
         }
      }

      haze = haze + Mth.clamp(var2 * var2 - haze, -0.05F, 0.05F);
      inside = inside + Mth.clamp(var3 - inside, -0.03F, 0.03F);
      if (var5 != null && haze > 0.05F && var1.level != null) {
         RandomSource var13 = var1.level.random;

         for (int var14 = 0; var14 < 3; var14++) {
            if (!(var13.nextFloat() > haze)) {
               Vec3 var15 = var4.add((var13.nextDouble() - 0.5) * 12.0, (var13.nextDouble() - 0.5) * 6.0, (var13.nextDouble() - 0.5) * 12.0);
               Vec3 var9 = new Vec3(var5.x(), var5.y(), var5.z());
               Vec3 var16 = var15.subtract(var9);
               if (!(var16.lengthSqr() < 1.0E-4)) {
                  Vec3 var11 = var9.add(var16.normalize().scale(var5.r() + (var13.nextDouble() - 0.5) * 2.5));
                  if (!(var11.distanceToSqr(var4) < 4.0)) {
                     float var17 = 0.75F + 0.25F * var13.nextFloat();
                     var1.level
                        .addParticle(
                           new DustParticleOptions(new Vector3f(0.55F * var17, 0.36F * var17, 0.95F * var17), 1.6F + var13.nextFloat()),
                           var11.x,
                           var11.y,
                           var11.z,
                           0.0,
                           0.004,
                           0.0
                        );
                  }
               }
            }
         }
      }
   }

   private static float hazeAt(double var0) {
      return Mth.lerp((float)var0, prevHaze, haze);
   }

   @SubscribeEvent
   public static void onFog(RenderFog var0) {
      float var1 = hazeAt(var0.getPartialTick());
      if (!(var1 <= 0.001F) && var0.getType() == FogType.NONE && var0.getMode() == FogMode.FOG_TERRAIN) {
         float var2 = Mth.lerp(var1 * 0.9F, var0.getFarPlaneDistance(), Math.min(var0.getFarPlaneDistance(), 18.0F));
         var0.setFarPlaneDistance(var2);
         var0.setNearPlaneDistance(Math.min(var0.getNearPlaneDistance(), var2 * 0.15F));
         var0.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onFogColour(ComputeFogColor var0) {
      float var1 = nightInside() * 0.7F;
      if (var1 > 0.001F) {
         var0.setRed(Mth.lerp(var1, var0.getRed(), 0.1F));
         var0.setGreen(Mth.lerp(var1, var0.getGreen(), 0.07F));
         var0.setBlue(Mth.lerp(var1, var0.getBlue(), 0.2F));
      }

      float var2 = hazeAt(var0.getPartialTick()) * 0.6F;
      if (!(var2 <= 0.001F)) {
         var0.setRed(Mth.lerp(var2, var0.getRed(), 0.5F));
         var0.setGreen(Mth.lerp(var2, var0.getGreen(), 0.32F));
         var0.setBlue(Mth.lerp(var2, var0.getBlue(), 0.82F));
      }
   }

   public static float nightInside() {
      if (!enabled()) {
         return 0.0F;
      }

      float var0 = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
      return 0.78F * Mth.lerp(var0, prevInside, inside);
   }

   public static float starsByDay() {
      float var0 = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
      return 1.0F * Mth.lerp(var0, prevInside, inside);
   }
}
