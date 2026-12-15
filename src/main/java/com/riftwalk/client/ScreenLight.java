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
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * One screen pass shared by every big rift effect (2.96+): the strongest source this frame floods the lower
 * screen with its own coloured light round where it sits and cools the sky, the way the reference panels let
 * the power be the brightest, warmest thing in a darker scene. Sources ask each frame before the level finishes
 * drawing; the pass runs once at the end of the level. 2.103: the same pass ripples the air beside the
 * strongest beam on screen (heat shimmer), strongest just outside the beam and fading over a few beam widths.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class ScreenLight {
   private static final ResourceLocation CHAIN = RiftWalkMod.id("shaders/post/lance_ink.json");
   private static PostChain chain;
   private static int chainW, chainH;
   private static boolean broken;
   private static Boolean shaderLoader;

   private static Vec3 at;
   private static float strength, ink;
   private static float tr = 1.0F, tg = 0.62F, tb = 0.32F;
   /** Heat shimmer (2.103): the strongest beam this frame, as two world points, a half width and an amount. */
   private static Vec3 heatA, heatB;
   private static float heatW, heat;

   private ScreenLight() {
   }

   /** Ask for light this frame from a world position. Only the strongest request is drawn. */
   public static void request(Vec3 worldPos, float amount, float r, float g, float b) {
      if (amount > strength) {
         strength = amount;
         at = worldPos;
         tr = r;
         tg = g;
         tb = b;
      }
   }

   /** Ask for heat shimmer beside a beam from a to b (world positions) this frame. Only the strongest is drawn. */
   public static void shimmer(Vec3 a, Vec3 b, float halfWidth, float amount) {
      if (amount > heat) {
         heat = amount;
         heatA = a;
         heatB = b;
         heatW = halfWidth;
      }
   }

   /** As shimmer, for points in a renderer's local space: m maps them to camera-relative world space. */
   public static void shimmerLocal(Matrix4f m, Vec3 a, Vec3 b, float halfWidth, float amount) {
      if (amount <= heat) {
         return;
      }
      Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
      org.joml.Vector3f pa = m.transformPosition(new org.joml.Vector3f((float)a.x, (float)a.y, (float)a.z));
      org.joml.Vector3f pb = m.transformPosition(new org.joml.Vector3f((float)b.x, (float)b.y, (float)b.z));
      shimmer(cam.add(pa.x, pa.y, pa.z), cam.add(pb.x, pb.y, pb.z), halfWidth, amount);
   }

   // 2.108.1: manhwa focus-line pulses from machine moments: {x, y, z, strength, start (seconds), length (seconds)}
   private static final java.util.List<double[]> HATCH = new java.util.ArrayList<>();

   /**
    * A burst of ink focus lines round a world point: slams in, holds a beat, and clears. Strength 0..1 before distance
    * falloff (full within 28 blocks, gone by 120). With impact frames turned on, the first instant also flashes the
    * black-and-white ink frames.
    */
   public static void hatchPulse(Vec3 world, float strength, float seconds) {
      if (HATCH.size() > 8) {
         HATCH.remove(0);
      }
      HATCH.add(new double[]{world.x, world.y, world.z, strength, System.nanoTime() / 1.0E9, seconds});
   }

   private static float hatchNow(Vec3 cam, Vec3[] where) {
      double now = System.nanoTime() / 1.0E9;
      float best = 0.0F;
      java.util.Iterator<double[]> it = HATCH.iterator();
      while (it.hasNext()) {
         double[] h = it.next();
         double age = now - h[4];
         if (age > h[5]) {
            it.remove();
            continue;
         }
         float in = (float)Mth.clamp(age / 0.05, 0.0, 1.0);
         float out = 1.0F - (float)Mth.clamp((age - h[5] * 0.45) / (h[5] * 0.55), 0.0, 1.0);
         double d = cam.distanceTo(new Vec3(h[0], h[1], h[2]));
         float k = (float)(h[3] * in * out * Mth.clamp(1.0 - (d - 28.0) / 92.0, 0.0, 1.0));
         if (k > best) {
            best = k;
            where[0] = new Vec3(h[0], h[1], h[2]);
            where[1] = age < 0.08 ? where[0] : null;
         }
      }
      return best;
   }

   /** Ask for the optional ink frame (1 or 2) this frame. */
   public static void ink(float mode, Vec3 worldPos) {
      ink = Math.max(ink, mode);
      if (at == null) {
         at = worldPos;
      }
   }

   /** 2.120: for /rwfx warp. */
   public static String debug() {
      return "screen light and beam shimmer: " + (broken ? "SWITCHED OFF after an error" : "ok") + ", shader pack loader " + (shaderLoaderPresent() ? "PRESENT (disabled)" : "absent");
   }

   private static boolean shaderLoaderPresent() {
      if (shaderLoader == null) {
         shaderLoader = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
      }
      return shaderLoader;
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void onStage(RenderLevelStageEvent event) {
      if (event.getStage() != Stage.AFTER_LEVEL) {
         return;
      }
      float wash = RiftConfig.<Boolean>get(RiftConfig.SCREEN_LIGHT) ? strength : 0.0F;
      float mode = ink;
      Vec3 where = at;
      float shim = RiftConfig.<Boolean>get(RiftConfig.HEAT_SHIMMER) ? heat : 0.0F;
      Vec3 ha = heatA, hb = heatB;
      float hw = heatW;
      strength = 0.0F;
      ink = 0.0F;
      at = null;
      heat = 0.0F;
      heatA = heatB = null;
      if (where == null && ha != null) {
         where = ha;
         wash = 0.0F;
      }
      Vec3[] hw2 = new Vec3[2];
      float hatch = RiftConfig.<Boolean>get(RiftConfig.SCREEN_LIGHT) ? hatchNow(event.getCamera().getPosition(), hw2) : 0.0F;
      // 2.113: the black-and-white ink lines and ink frames are gone. A pulse is now a swell of light from its
      // source that blooms and fades; the ink frame requests are ignored.
      mode = 0.0F;
      if (hatch > 0.002F) {
         if (where == null) {
            where = hw2[0];
         }
         wash = Math.max(wash, 0.8F * hatch);
         hatch = 0.0F;
      }
      if (where == null || broken || shaderLoaderPresent() || (wash <= 0.002F && mode == 0.0F && shim <= 0.002F && hatch <= 0.002F)) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      Matrix4f pv = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
      Vec3 camPos = event.getCamera().getPosition();
      Vec3 rel = where.subtract(camPos);
      Vector4f clip = pv.transform(new Vector4f((float)rel.x, (float)rel.y, (float)rel.z, 1.0F));
      // the shimmering beam on screen: clip it to the near plane, then project both ends
      float ax = 0, ay = 0, bx = 0, by = 0, sw = 0.01F;
      if (shim > 0.002F && ha != null) {
         Vector4f ca = pv.transform(new Vector4f((float)(ha.x - camPos.x), (float)(ha.y - camPos.y), (float)(ha.z - camPos.z), 1.0F));
         Vector4f cb = pv.transform(new Vector4f((float)(hb.x - camPos.x), (float)(hb.y - camPos.y), (float)(hb.z - camPos.z), 1.0F));
         float near = 0.1F;
         if (ca.w < near && cb.w < near) {
            shim = 0.0F;
         } else {
            if (ca.w < near) {
               ca.lerp(cb, (near - ca.w) / (cb.w - ca.w));
            } else if (cb.w < near) {
               cb.lerp(ca, (near - cb.w) / (ca.w - cb.w));
            }
            ax = ca.x / ca.w * 0.5F + 0.5F;
            ay = ca.y / ca.w * 0.5F + 0.5F;
            bx = cb.x / cb.w * 0.5F + 0.5F;
            by = cb.y / cb.w * 0.5F + 0.5F;
            float wMid = Math.max(near, Math.min(ca.w, cb.w) * 0.5F + Math.max(ca.w, cb.w) * 0.5F);
            sw = Mth.clamp(hw * event.getProjectionMatrix().m11() / wMid * 0.5F, 0.004F, 0.2F);
            // nearer beams shimmer more; far ones barely
            shim *= Mth.clamp(1.6F - wMid / 60.0F, 0.0F, 1.0F);
         }
      }
      float cx = 0.5F, cy = 0.45F;
      if (clip.w > 0.05F) {
         cx = Mth.clamp(clip.x / clip.w * 0.5F + 0.5F, -0.3F, 1.3F);
         cy = Mth.clamp(clip.y / clip.w * 0.5F + 0.5F, -0.3F, 1.3F);
      } else {
         // the source is behind you: no glow on screen at all (it used to fall back to the middle of the screen, so
         // turning away from a machine lit up the centre of the view), only a weaker version of the overall grade
         cx = -4.0F;
         cy = -4.0F;
         wash *= 0.35F;
      }
      try {
         RenderTarget main = mc.getMainRenderTarget();
         if (chain == null) {
            chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), main, CHAIN);
            chainW = chainH = -1;
         }
         if (chainW != main.width || chainH != main.height) {
            chainW = main.width;
            chainH = main.height;
            chain.resize(chainW, chainH);
         }
         chain.setUniform("Ink", mode);
         chain.setUniform("Wash", Mth.clamp(wash, 0.0F, 1.0F));
         chain.setUniform("CX", cx);
         chain.setUniform("CY", cy);
         chain.setUniform("TintR", tr);
         chain.setUniform("TintG", tg);
         chain.setUniform("TintB", tb);
         chain.setUniform("Heat", Mth.clamp(shim, 0.0F, 1.0F));
         chain.setUniform("HeatAX", ax);
         chain.setUniform("HeatAY", ay);
         chain.setUniform("HeatBX", bx);
         chain.setUniform("HeatBY", by);
         chain.setUniform("HeatW", sw);
         chain.setUniform("Time", (float)((System.nanoTime() / 1_000_000L) % 600_000L) / 1000.0F);
         chain.setUniform("Hatch", Mth.clamp(hatch, 0.0F, 1.0F));
         RenderSystem.disableBlend();
         RenderSystem.disableDepthTest();
         RenderSystem.depthMask(false);
         RenderSystem.resetTextureMatrix();
         chain.process(event.getPartialTick().getGameTimeDeltaPartialTick(false));
         RenderSystem.depthMask(true);
         RenderSystem.enableDepthTest();
         main.bindWrite(false);
      } catch (Throwable t) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: the screen light pass could not run and has been switched off", t);
         try {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            mc.getMainRenderTarget().bindWrite(false);
            if (chain != null) {
               chain.close();
            }
         } catch (Throwable ignored) {
         }
         chain = null;
      }
   }
}
