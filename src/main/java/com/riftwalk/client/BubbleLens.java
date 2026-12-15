package com.riftwalk.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class BubbleLens {
   private static final ResourceLocation CHAIN = RiftWalkMod.id("shaders/post/bubble_warp.json");
   private static final double REACH = 260.0;
   private static Vec3 fedCentre;
   private static Vec3 centre;
   private static float fedRadius;
   private static float fedStrength;
   private static float radius;
   private static float strength;
   private static float prevStrength;
   private static double fedGap = Double.MAX_VALUE;
   private static PostChain chain;
   private static int chainW;
   private static int chainH;
   private static boolean broken;
   private static Boolean shaderLoader;

   private BubbleLens() {
   }

   public static void feed(Vec3 var0, float var1, float var2, Vec3 var3) {
      double var4 = Math.abs(var3.distanceTo(var0) - var1);
      if (!(var4 >= fedGap)) {
         fedGap = var4;
         fedCentre = var0;
         fedRadius = var1;
         fedStrength = var2;
      }
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      prevStrength = strength;
      if (fedCentre != null) {
         centre = fedCentre;
         radius = fedRadius;
         strength = fedStrength;
      } else {
         strength = Math.max(0.0F, strength - 0.05F);
         if (strength <= 0.0F) {
            centre = null;
         }
      }

      fedCentre = null;
      fedGap = Double.MAX_VALUE;
   }

   public static void reset() {
      if (chain != null) {
         chain.close();
      }

      chain = null;
      broken = false;
   }

   /** 2.120: what the lens is doing right now, for /rwfx warp. */
   public static String debug() {
      return "lens: " + (broken ? "SWITCHED OFF after an error" : "ok") + ", bubble " + (centre == null ? "none fed" : String.format("fed, radius %.1f, strength %.2f", radius, strength))
         + ", setting " + (RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_SCREEN_WARP) ? "on" : "OFF") + ", shader pack loader " + (shaderLoaderPresent() ? "PRESENT (lens disabled)" : "absent");
   }

   private static boolean shaderLoaderPresent() {
      if (shaderLoader == null) {
         shaderLoader = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
      }

      return shaderLoader;
   }

   @SubscribeEvent
   public static void onStage(RenderLevelStageEvent var0) {
      if (var0.getStage() == Stage.AFTER_LEVEL && !broken && centre != null) {
         float var1 = var0.getPartialTick().getGameTimeDeltaPartialTick(false);
         float var2 = Mth.lerp(var1, prevStrength, strength);
         if (!(var2 <= 0.004F) && RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_SCREEN_WARP) && !shaderLoaderPresent()) {
            Minecraft var3 = Minecraft.getInstance();
            Vec3 var4 = centre.subtract(var0.getCamera().getPosition());
            if (!(var4.length() - radius > 260.0)) {
               try {
                  RenderTarget var5 = var3.getMainRenderTarget();
                  if (chain == null) {
                     chain = new PostChain(var3.getTextureManager(), var3.getResourceManager(), var5, CHAIN);
                     chainH = -1;
                     chainW = -1;
                  }

                  if (chainW != var5.width || chainH != var5.height) {
                     chainW = var5.width;
                     chainH = var5.height;
                     chain.resize(chainW, chainH);
                  }

                  Matrix4f var6 = new Matrix4f(var0.getProjectionMatrix()).invert();
                  Vector3f var7 = unproject(var6, 0.0F, 0.0F);
                  Vector3f var8 = unproject(var6, 1.0F, 0.0F);
                  Vector3f var9 = unproject(var6, 0.0F, 1.0F);
                  Vector3f var10 = new Vector3f(var7).normalize();
                  var8.div(var8.dot(var10)).sub(var10);
                  var9.div(var9.dot(var10)).sub(var10);
                  float var11 = var8.length();
                  float var12 = var9.length();
                  if (var11 < 1.0E-5F || var12 < 1.0E-5F) {
                     return;
                  }

                  Matrix3f var13 = new Matrix3f(var0.getModelViewMatrix()).transpose();
                  var13.transform(var10);
                  var13.transform(var8.div(var11));
                  var13.transform(var9.div(var12));
                  chain.setUniform("CentreX", (float)var4.x);
                  chain.setUniform("CentreY", (float)var4.y);
                  chain.setUniform("CentreZ", (float)var4.z);
                  chain.setUniform("BubbleR", radius);
                  chain.setUniform("Strength", var2);
                  chain.setUniform("WarpTime", ((float)(var3.level == null ? 0L : var3.level.getGameTime() % 72000L) + var1) / 20.0F);
                  chain.setUniform("TanX", var11);
                  chain.setUniform("TanY", var12);
                  chain.setUniform("Near", 0.05F);
                  chain.setUniform("Far", var3.gameRenderer.getDepthFar());
                  chain.setUniform("RightX", var8.x);
                  chain.setUniform("RightY", var8.y);
                  chain.setUniform("RightZ", var8.z);
                  chain.setUniform("UpX", var9.x);
                  chain.setUniform("UpY", var9.y);
                  chain.setUniform("UpZ", var9.z);
                  chain.setUniform("FwdX", var10.x);
                  chain.setUniform("FwdY", var10.y);
                  chain.setUniform("FwdZ", var10.z);
                  RenderSystem.disableBlend();
                  RenderSystem.disableDepthTest();
                  RenderSystem.depthMask(false);
                  RenderSystem.resetTextureMatrix();
                  chain.process(var1);
                  RenderSystem.depthMask(true);
                  RenderSystem.enableDepthTest();
                  var5.bindWrite(false);
               } catch (Throwable var15) {
                  broken = true;
                  RiftWalkMod.LOGGER.warn("Rift Walk: the bubble's lens effect could not run and has been switched off", var15);

                  try {
                     RenderSystem.depthMask(true);
                     RenderSystem.enableDepthTest();
                     var3.getMainRenderTarget().bindWrite(false);
                     if (chain != null) {
                        chain.close();
                     }
                  } catch (Throwable var14) {
                  }

                  chain = null;
               }
            }
         }
      }
   }

   private static Vector3f unproject(Matrix4f var0, float var1, float var2) {
      Vector4f var3 = var0.transform(new Vector4f(var1, var2, 1.0F, 1.0F));
      return new Vector3f(var3.x / var3.w, var3.y / var3.w, var3.z / var3.w);
   }
}
