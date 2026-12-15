package com.riftwalk.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.entity.LanceTearEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The Rift Lance strike (2.96), built from the webtoon reference panels (docs/EFFECTS_REFERENCE.md):
 * an inscription circle standing across the beam while it charges, thin licks of light, a source star,
 * crackle filaments, stacked rings of four kinds that hang on after the beam, light streaks along the beam,
 * a starburst at the hit, arcs wrapping the target, ink-black debris and embers, glitter, a warm light wash
 * over a cooled sky, a camera kick and a brief hit-stop. Strikes outlive their tear entity so the lingering
 * light can fade on its own time.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class LanceImpact {
   static final int BEAM = LanceTearEntity.BEAM_TICKS;
   /** Ticks the beam animation holds almost still at the moment of impact. */
   static final float HIT_STOP = 2.0F;
   private static final int LINGER = 60;
   private static final int WASH_TAIL = 40;

   /** Ring kinds: 0 thin unfinished arc, 1 dotted, 2 serrated band, 3 spike crown. {along, kind, r0, r1, delay, gap} */
   private static final float[][] RINGS = {
      {0.16F, 2, 0.9F, 2.6F, 0.0F, 0.0F},
      {0.16F, 3, 0.5F, 1.3F, 0.0F, 0.0F},
      {0.33F, 0, 0.7F, 2.0F, 0.8F, 0.7F},
      {0.48F, 1, 0.65F, 1.8F, 1.6F, 0.0F},
      {0.62F, 0, 0.6F, 1.65F, 2.4F, 2.4F},
      {0.76F, 1, 0.55F, 1.5F, 3.2F, 0.0F},
      {0.88F, 0, 0.5F, 1.3F, 4.0F, 4.1F}
   };

   private static final Map<Integer, Strike> STRIKES = new HashMap<>();
   private static final List<Bit> BITS = new ArrayList<>();
   private static final RandomSource RNG = RandomSource.create();

   private static float shake, prevShake;
   private static long inkStart = Long.MIN_VALUE;
   private static Strike washing;

   private LanceImpact() {
   }

   static final class Strike {
      final int id;
      final long seed;
      Vec3 start;
      Vec3 end;
      long fireGt;
      boolean exit;
      boolean fired;
      boolean burst;
      boolean collapsed;
      boolean gone;
      long goneGt;
      float washStrength;
      final float[][] rays = new float[7][];
      final float[][][] glyphs = new float[40][][];

      Strike(int id) {
         this.id = id;
         this.seed = RNG.nextLong();
         RandomSource r = RandomSource.create(this.seed);
         this.rays[0] = new float[]{-1.0F, 7.0F, 0.11F};   // along the beam, back toward the tear
         this.rays[1] = new float[]{-2.0F, 4.2F, 0.09F};   // along the beam, onward
         for (int i = 2; i < this.rays.length; i++) {
            this.rays[i] = new float[]{r.nextFloat() * 6.283F, 2.0F + r.nextFloat() * 3.6F, 0.05F + r.nextFloat() * 0.05F};
         }
         for (int i = 0; i < this.glyphs.length; i++) {
            int n = 2 + r.nextInt(3);
            this.glyphs[i] = new float[n][4];
            for (int j = 0; j < n; j++) {
               for (int k = 0; k < 4; k++) {
                  this.glyphs[i][j][k] = r.nextFloat() * 2.0F - 1.0F;
               }
            }
         }
      }
   }

   /** One loose piece. kind: 0 debris chunk, 1 ember, 2 glitter mote, 3 rising lick of light. */
   static final class Bit {
      int kind;
      double x, y, z, px, py, pz;
      double vx, vy, vz;
      float size, life, age, spin, bend;
      final Quaternionf rot = new Quaternionf();
      final Quaternionf prevRot = new Quaternionf();
      Vector3f axis;
      float[] shape;
   }

   // ------------------------------------------------------------------ hooks

   /** Called every client tick by each lance tear. */
   public static void clientTick(LanceTearEntity e) {
      ClientLevel level = (ClientLevel)e.level();
      long gt = level.getGameTime();
      Strike s = STRIKES.computeIfAbsent(e.getId(), Strike::new);
      Vector3f b = e.getBeam();
      s.start = e.position();
      s.end = s.start.add(b.x, b.y, b.z);
      s.exit = e.isExit();
      s.fireGt = gt - e.age() + e.getFireAt();
      s.gone = false;
      if (e.isCollapsed()) {
         s.collapsed = true;
         return;
      }
      if (!s.exit) {
         int sinceFire = e.age() - e.getFireAt();
         if (!s.fired && sinceFire >= 0 && sinceFire < 4) {
            s.fired = true;
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            kick(1.0F * falloff(cam.distanceTo(s.start), 6.0, 40.0));
         }
         return;
      }
      int sinceFire = e.age() - e.getFireAt();
      if (!s.fired && sinceFire >= 0 && sinceFire < 4) {
         s.fired = true;
         onFire(s);
      }
      // the struck end is only final a tick after firing, once the server's hit point has arrived
      if (!s.burst && sinceFire >= 1 && sinceFire < 6) {
         s.burst = true;
         debris(s);
         Disintegrate.consider(level, s.start, s.end);
      }
      if (sinceFire >= 1 && sinceFire < BEAM) {
         if (RNG.nextFloat() < 0.7F) {
            ember(s);
         }
         glitter(s, 2);
      } else if (sinceFire >= BEAM && sinceFire < BEAM + 16) {
         glitter(s, RNG.nextFloat() < 0.4F ? 1 : 0);
      }
   }

   /** The beam's own clock, held almost still for a moment at impact. */
   public static float beamTime(float sinceFire) {
      if (sinceFire < 0.0F) {
         return sinceFire;
      }
      return sinceFire < HIT_STOP ? sinceFire * 0.1F : sinceFire - HIT_STOP * 0.9F;
   }

   private static void onFire(Strike s) {
      Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
      double d = Math.min(cam.distanceTo(s.end), cam.distanceTo(s.start));
      kick(2.2F * falloff(d, 10.0, 80.0));
      ScreenLight.hatchPulse(s.end, 1.0F, 0.55F);
      s.washStrength = falloff(d, 24.0, 110.0);
      if (s.washStrength > 0.0F && (washing == null || washing.gone || s.washStrength >= washing.washStrength)) {
         washing = s;
         inkStart = System.nanoTime();
      }
   }

   static void kick(float amount) {
      shake = Math.max(shake, amount);
   }

   private static float falloff(double d, double full, double none) {
      return (float)Mth.clamp(1.0 - (d - full) / (none - full), 0.0, 1.0);
   }

   private static void debris(Strike s) {
      for (int i = 0; i < 34; i++) {
         Bit b = new Bit();
         b.kind = 0;
         place(b, s.end, 0.4);
         Vec3 v = randomDir().scale(0.25 + RNG.nextDouble() * 0.65).add(0.0, 0.22, 0.0);
         b.vx = v.x;
         b.vy = v.y;
         b.vz = v.z;
         b.size = 0.12F + RNG.nextFloat() * 0.26F;
         b.life = 24.0F + RNG.nextFloat() * 22.0F;
         b.axis = randomDir().toVector3f();
         b.spin = (RNG.nextFloat() - 0.5F) * 0.8F;
         b.rot.rotateAxis(RNG.nextFloat() * 6.28F, b.axis);
         b.prevRot.set(b.rot);
         int n = 5 + RNG.nextInt(3);
         b.shape = new float[n * 2];
         for (int j = 0; j < n; j++) {
            float q = j * 6.283F / n;
            float r = 0.5F + RNG.nextFloat() * 0.5F;
            b.shape[j * 2] = Mth.cos(q) * r;
            b.shape[j * 2 + 1] = Mth.sin(q) * r;
         }
         BITS.add(b);
      }
   }

   /** A spark from somewhere else (the disintegration): an ember, or a fast streak blown out along the beam. */
   public static void spark(Vec3 at, Vec3 vel, boolean streak) {
      Bit b = new Bit();
      b.kind = streak ? 4 : 1;
      place(b, at, 0.0);
      b.vx = vel.x;
      b.vy = vel.y;
      b.vz = vel.z;
      b.size = streak ? 0.03F : 0.035F + RNG.nextFloat() * 0.05F;
      b.life = streak ? 6.0F + RNG.nextFloat() * 8.0F : 10.0F + RNG.nextFloat() * 22.0F;
      BITS.add(b);
   }

   private static void ember(Strike s) {
      Bit b = new Bit();
      b.kind = 1;
      place(b, s.end, 0.8);
      Vec3 v = randomDir();
      v = new Vec3(v.x, Math.abs(v.y), v.z).scale(0.06 + RNG.nextDouble() * 0.2);
      b.vx = v.x;
      b.vy = v.y;
      b.vz = v.z;
      b.size = 0.04F + RNG.nextFloat() * 0.05F;
      b.life = 12.0F + RNG.nextFloat() * 22.0F;
      BITS.add(b);
   }

   private static void glitter(Strike s, int n) {
      Vec3 d = s.end.subtract(s.start);
      for (int i = 0; i < n; i++) {
         Bit b = new Bit();
         b.kind = 2;
         Vec3 at = s.start.add(d.scale(RNG.nextDouble())).add(randomDir().scale(Math.pow(RNG.nextDouble(), 1.6) * 3.2));
         place(b, at, 0.0);
         b.vx = (RNG.nextDouble() - 0.5) * 0.02;
         b.vy = (RNG.nextDouble() - 0.4) * 0.02;
         b.vz = (RNG.nextDouble() - 0.5) * 0.02;
         b.size = 0.05F + RNG.nextFloat() * 0.12F;
         b.life = 24.0F + RNG.nextFloat() * 32.0F;
         b.spin = RNG.nextFloat() * 6.28F;
         BITS.add(b);
      }
   }

   private static void place(Bit b, Vec3 at, double spread) {
      b.x = b.px = at.x + (RNG.nextDouble() - 0.5) * spread;
      b.y = b.py = at.y + (RNG.nextDouble() - 0.5) * spread;
      b.z = b.pz = at.z + (RNG.nextDouble() - 0.5) * spread;
   }

   private static Vec3 randomDir() {
      double u = RNG.nextDouble() * 2.0 - 1.0, a = RNG.nextDouble() * Math.PI * 2.0, r = Math.sqrt(1.0 - u * u);
      return new Vec3(r * Math.cos(a), u, r * Math.sin(a));
   }

   @SubscribeEvent
   public static void onTick(ClientTickEvent.Post event) {
      prevShake = shake;
      shake *= 0.72F;
      if (shake < 0.01F) {
         shake = 0.0F;
      }
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         STRIKES.clear();
         BITS.clear();
         washing = null;
         return;
      }
      long gt = level.getGameTime();
      Iterator<Strike> it = STRIKES.values().iterator();
      while (it.hasNext()) {
         Strike s = it.next();
         if (!(level.getEntity(s.id) instanceof LanceTearEntity) && !s.gone) {
            s.gone = true;
            s.goneGt = gt;
         }
         if (s.gone && (gt - s.fireGt > BEAM + LINGER + 10 || gt - s.goneGt > LINGER + 10 || gt < s.fireGt - 40)) {
            if (washing == s) {
               washing = null;
            }
            it.remove();
         }
      }
      Iterator<Bit> bi = BITS.iterator();
      while (bi.hasNext()) {
         Bit b = bi.next();
         b.px = b.x;
         b.py = b.y;
         b.pz = b.z;
         b.prevRot.set(b.rot);
         b.age++;
         if (b.kind == 0) {
            b.vy -= 0.045;
            b.vx *= 0.96;
            b.vz *= 0.96;
            double ny = b.y + b.vy;
            BlockPos below = BlockPos.containing(b.x, ny, b.z);
            if (b.vy < 0.0 && !level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
               b.vy *= -0.25;
               b.vx *= 0.5;
               b.vz *= 0.5;
               b.spin *= 0.4F;
            } else {
               b.y = ny;
            }
            b.x += b.vx;
            b.z += b.vz;
            b.rot.rotateAxis(b.spin, b.axis);
         } else if (b.kind == 1) {
            b.vy += 0.003;
            b.vx *= 0.9;
            b.vy *= 0.94;
            b.vz *= 0.9;
            b.x += b.vx;
            b.y += b.vy;
            b.z += b.vz;
         } else if (b.kind == 4) {
            b.vy -= 0.01;
            b.vx *= 0.93;
            b.vy *= 0.93;
            b.vz *= 0.93;
            b.x += b.vx;
            b.y += b.vy;
            b.z += b.vz;
         } else if (b.kind == 2) {
            b.x += b.vx;
            b.y += b.vy;
            b.z += b.vz;
         }
         if (b.age >= b.life) {
            bi.remove();
         }
      }
      if (BITS.size() > 2000) {
         BITS.subList(0, BITS.size() - 2000).clear();
      }
   }

   @SubscribeEvent
   public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
      float amp = Mth.lerp((float)event.getPartialTick(), prevShake, shake) * RiftConfig.<Double>get(RiftConfig.SCREEN_SHAKE).floatValue();
      if (amp <= 0.001F) {
         return;
      }
      double t = System.nanoTime() / 1.0E9;
      event.setRoll(event.getRoll() + amp * (float)(Math.sin(t * 61.0) * 0.6 + Math.sin(t * 37.0) * 0.4));
      event.setPitch(event.getPitch() + amp * 0.55F * (float)(Math.sin(t * 53.0 + 1.3) * 0.6 + Math.sin(t * 29.0) * 0.4));
      event.setYaw(event.getYaw() + amp * 0.35F * (float)Math.sin(t * 47.0 + 2.1));
   }

   // ------------------------------------------------------------------ world drawing

   @SubscribeEvent
   public static void onStage(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_PARTICLES) {
         screen(event.getPartialTick().getGameTimeDeltaPartialTick(false));
         if (STRIKES.isEmpty() && BITS.isEmpty()) {
            return;
         }
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null) {
            return;
         }
         try {
            float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            float now = (float)mc.level.getGameTime() + pt;
            Camera camera = event.getCamera();
            Vec3 cam = camera.getPosition();
            Vector3f up = new Vector3f(camera.getUpVector());
            Vector3f left = new Vector3f(camera.getLeftVector());
            Vector3f look = new Vector3f(camera.getLookVector());
            VertexConsumer glow = LateGlow.glow();
            for (Strike s : STRIKES.values()) {
               if (s.exit && !s.collapsed && s.start != null) {
                  drawStrike(glow, s, now - s.fireGt, cam, left, up, look);
               }
            }
            BufferSource buffers = mc.renderBuffers().bufferSource();
            VertexConsumer dark = buffers.getBuffer(RenderType.debugQuads());
            for (Bit b : BITS) {
               double x = Mth.lerp(pt, b.px, b.x) - cam.x, y = Mth.lerp(pt, b.py, b.y) - cam.y, z = Mth.lerp(pt, b.pz, b.z) - cam.z;
               float k = Mth.clamp((b.age + pt) / b.life, 0.0F, 1.0F);
               if (b.kind == 0) {
                  chunk(dark, glow, b, x, y, z, k, pt);
               } else if (b.kind == 1) {
                  float[] c = heat(0.6F - 0.4F * k);
                  billboard(glow, x, y, z, left, up, b.size * 3.0F, c, 0.35F * (1.0F - k));
                  billboard(glow, x, y, z, left, up, b.size, c, 1.0F - k);
               } else if (b.kind == 2) {
                  float tw = Math.max(0.0F, Mth.sin((b.age + pt) * 0.45F + b.spin));
                  float a = Mth.sin((float)Math.PI * k) * tw;
                  if (a > 0.02F) {
                     Vec3 p = new Vec3(x, y, z);
                     flare(glow, p, b.size * 2.2F, heat(0.9F), 0.4F * a);
                     twinkle(glow, p, left, up, b.size, heat(1.0F), a);
                  }
               } else if (b.kind == 4) {
                  Vec3 p = new Vec3(x, y, z), tail = p.subtract(new Vec3(b.vx, b.vy, b.vz).scale(3.0));
                  Fx.taper(glow, ID, Vec3.ZERO, p, tail, 0.05F, 0.0F, heat(0.95F - 0.4F * k), 1.0F - k);
               }
            }
            buffers.endBatch(RenderType.debugQuads());
         } catch (Throwable t) {
            RiftWalkMod.LOGGER.warn("Rift Walk: a lance strike effect failed to draw", t);
            STRIKES.clear();
            BITS.clear();
         }
      }
   }

   private static final Matrix4f ID = new Matrix4f();
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
   private static final java.util.List<String> RUNES = Runes.keys(Runes.LANCE);

   /** Every strike element, in camera-relative space (the shared Fx shapes with an identity matrix and the camera at the origin). */
   private static void drawStrike(VertexConsumer g, Strike s, float t, Vec3 cam, Vector3f left, Vector3f up, Vector3f look) {
      Vec3 a = s.start.subtract(cam), b = s.end.subtract(cam), O = Vec3.ZERO;
      Vec3 dir = b.subtract(a);
      double len = dir.length();
      if (len < 0.01) {
         return;
      }
      dir = dir.scale(1.0 / len);
      Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
      Vec3 v = dir.cross(u).normalize();
      float fire = t;
      float charge = Mth.clamp((fire + 8.0F) / 8.0F, 0.0F, 1.0F);
      float beamOn = fire < 0.0F ? 0.0F : 1.0F - Mth.clamp((fire - (BEAM - 4)) / 8.0F, 0.0F, 1.0F);
      float[] hot = heat(0.92F), glowC = heat(0.6F), ember = heat(0.75F);

      // the rune star chart, standing across the beam at the tear
      float form = smooth(charge) * (1.0F - Mth.clamp((fire - 2.0F) / 20.0F, 0.0F, 1.0F));
      if (form > 0.0F) {
         Fx.starChart(g, ID, O, a.add(dir.scale(0.35)), u, v, 2.2F * (0.85F + 0.15F * ease(form)), RUNES, glowC, hot, form, t);
      }
      // smoke-light ribbons sweeping up round the tear while it charges
      float rib = charge * (1.0F - Mth.clamp((fire - 1.0F) / 14.0F, 0.0F, 1.0F));
      if (rib > 0.0F) {
         Fx.ribbons(g, ID, O, a.add(0.0, -1.6, 0.0), 1.6F, 3.4F, 0.45F, 9, heat(0.55F), hot, rib, t, s.seed);
      }
      // the source star where the beam leaves the tear
      float star = fire < 0.0F ? smooth(Mth.clamp((fire + 5.0F) / 5.0F, 0.0F, 1.0F)) * 0.8F : 1.0F - Mth.clamp((fire - (BEAM - 2)) / 20.0F, 0.0F, 1.0F);
      if (star > 0.0F) {
         Fx.star(g, ID, O, a, 0.22F * Math.max(0.35F, star), glowC, star, dir, t, true);
      }
      if (fire < 0.0F) {
         return;
      }

      // the hairline crackle: one meandering line, smooth runs, sharp kinks, the odd loop
      if (beamOn > 0.0F) {
         long jag = System.nanoTime() / 70_000_000L;
         RandomSource r = RandomSource.create(s.seed ^ jag);
         double off = (r.nextDouble() - 0.5) * 0.5, sAlong = 0.0;
         Vec3 prev = a.add(u.scale(off));
         while (sAlong < len) {
            double kind = r.nextDouble();
            if (kind < 0.3) {
               off = Mth.clamp(off + (r.nextDouble() - 0.5) * 0.7, -0.5, 0.5);
               sAlong += 0.05;
            } else {
               sAlong += 0.4 + 1.2 * r.nextDouble();
               off += (r.nextDouble() - 0.5) * 0.08;
            }
            Vec3 p = a.add(dir.scale(Math.min(len, sAlong))).add(u.scale(off * Math.sin(Math.PI * Math.min(1.0, sAlong / len))));
            Fx.seg(g, ID, O, prev, p, 0.035F, WHITE, 0.85F * beamOn);
            prev = p;
         }
      }

      // the four ring kinds along the beam, lingering after it
      float linger = fire < BEAM ? 1.0F : 1.0F - Mth.clamp((fire - BEAM) / 36.0F, 0.0F, 1.0F);
      if (linger > 0.0F) {
         float[][] rest = {{0.38F, 0, 0.9F, 2.3F, 1.0F, 0.6F}, {0.67F, 0, 0.75F, 1.85F, 3.0F, 2.4F}};
         for (float[] R : rest) {
            float age = fire - 2.0F - R[4];
            if (age < 0.0F) {
               continue;
            }
            float rr = R[2] + (R[3] - R[2]) * ease(age / 9.0F) + 0.005F * age;
            Vec3 c = a.add(dir.scale(len * R[0]));
            float al = linger * Math.min(1.0F, age);
            if (R[1] == 0) {
               Fx.ringBrush(g, ID, O, c, u, v, rr, 0.13F, glowC, hot, al, R[5]);
            } else {
               Fx.ringFlecks(g, ID, O, c, u, v, rr, 0.03F, glowC, hot, al, s.seed + (long)(R[0] * 100));
            }
         }
      }

      // light rain running with the beam
      float rain = beamOn + 0.3F * (fire >= BEAM ? 1.0F - Mth.clamp((fire - BEAM) / 16.0F, 0.0F, 1.0F) : 0.0F);
      if (rain > 0.0F) {
         double span = len + 12.0;
         for (int i = 0; i < 80; i++) {
            double rad = 0.4 + Math.pow(Fx.hash(s.seed, 300 + i), 1.3) * 5.0, ang = Fx.hash(s.seed, 400 + i) * Math.PI * 2.0;
            double l = 1.0 + 5.0 * Fx.hash(s.seed, 500 + i), speed = 0.9 + 0.9 * Fx.hash(s.seed, 600 + i);
            double along = (Fx.hash(s.seed, 700 + i) * span + t * speed) % span - 6.0;
            Vec3 p0 = a.add(dir.scale(along)).add(u.scale(Math.cos(ang) * rad)).add(v.scale(Math.sin(ang) * rad));
            Fx.seg(g, ID, O, p0, p0.add(dir.scale(l)), 0.025F + 0.02F * Fx.hash(s.seed, 800 + i), ember, 0.35F * rain * (float)(1.0 - rad / 5.6));
         }
      }

      // the burst where it lands: blown-out point and long, uneven, slightly bent rays
      float peak = 1.0F - 0.45F * Mth.clamp((fire - 1.0F) / 12.0F, 0.0F, 1.0F);
      float burstK = fire < 1.0F ? 0.0F : peak * (1.0F - Mth.clamp((fire - (BEAM - 3)) / 10.0F, 0.0F, 1.0F));
      if (burstK > 0.0F) {
         Fx.flare(g, ID, O, b, 4.0F * burstK, heat(0.85F), 0.45F * burstK);
         Fx.flare(g, ID, O, b, 0.9F * burstK, WHITE, burstK);
         Vec3 lv = new Vec3(left), uv = new Vec3(up);
         Vec3 sd = dir.subtract(new Vec3(look).scale(dir.dot(new Vec3(look))));
         double beamAng = sd.lengthSqr() < 1.0E-6 ? 0.0 : Math.atan2(sd.dot(uv), sd.dot(lv));
         for (float[] ray : s.rays) {
            double ang0 = ray[0] == -1.0F ? beamAng + Math.PI : (ray[0] == -2.0F ? beamAng : ray[0]);
            double bend = (Fx.hash(s.seed, (int)(ray[1] * 100)) - 0.5) * 0.3;
            Vec3 prev = b;
            for (int i = 1; i <= 8; i++) {
               float f = i / 8.0F, f0 = (i - 1) / 8.0F;
               double ang = ang0 + bend * f * f;
               Vec3 p = b.add(lv.scale(Math.cos(ang)).add(uv.scale(Math.sin(ang))).scale(ray[1] * burstK * f));
               Fx.taper(g, ID, O, prev, p, ray[2] * 2.0F * burstK * (1.0F - f0), ray[2] * 2.0F * burstK * (1.0F - f), WHITE, 0.95F * burstK);
               prev = p;
            }
         }
      }

      // arcs wrapping the target
      float arcs = fire < 1.0F ? 0.0F : Mth.clamp((fire - 1.0F) / 4.0F, 0.0F, 1.0F) * (1.0F - Mth.clamp((fire - (BEAM - 2)) / 24.0F, 0.0F, 1.0F));
      if (arcs > 0.0F) {
         float[][] defs = {{2.6F, 0.42F, 0.0F, 2.3F, 0.05F}, {2.1F, 0.6F, 2.4F, 1.9F, -0.065F}, {3.1F, 0.3F, 4.2F, 1.6F, 0.04F}};
         Vec3 c = b.add(0.0, 0.3, 0.0);
         for (float[] d : defs) {
            Vec3 prev = null;
            float st = d[2] + t * d[4];
            float pw = 0.0F;
            for (int i = 0; i <= 24; i++) {
               float f = i / 24.0F;
               double ang = st + d[3] * f;
               Vec3 p = c.add(Math.cos(ang) * d[0], Math.sin(ang) * d[0] * d[1] * 0.35, Math.sin(ang) * d[0]);
               float w = 0.13F * Mth.sin((float)Math.PI * f);
               if (prev != null) {
                  Fx.taper(g, ID, O, prev, p, pw * 3.0F, w * 3.0F, heat(0.55F), 0.3F * arcs);
                  Fx.taper(g, ID, O, prev, p, pw, w, heat(0.75F), 0.9F * arcs);
               }
               prev = p;
               pw = w;
            }
         }
      }
   }

   private static void chunk(VertexConsumer dark, VertexConsumer glow, Bit b, double x, double y, double z, float k, float pt) {
      Quaternionf q = new Quaternionf(b.prevRot).slerp(b.rot, pt);
      int n = b.shape.length / 2;
      Vec3 c = new Vec3(x, y, z);
      float[] ink = {0.03F, 0.012F, 0.02F};
      float a = 1.0F - Mth.clamp((k - 0.8F) / 0.2F, 0.0F, 1.0F);
      for (int i = 0; i < n; i++) {
         int j = (i + 1) % n;
         Vector3f p0 = q.transform(new Vector3f(b.shape[i * 2] * b.size, b.shape[i * 2 + 1] * b.size, 0.0F));
         Vector3f p1 = q.transform(new Vector3f(b.shape[j * 2] * b.size, b.shape[j * 2 + 1] * b.size, 0.0F));
         v(dark, c, ink, a);
         v(dark, c, ink, a);
         v(dark, c.add(p0.x, p0.y, p0.z), ink, a);
         v(dark, c.add(p1.x, p1.y, p1.z), ink, a);
      }
   }

   /** Hands this frame's light wash and optional ink frame to the shared screen pass. */
   private static void screen(float pt) {
      Strike s = washing;
      Minecraft mc = Minecraft.getInstance();
      if (s == null || s.start == null || mc.level == null) {
         return;
      }
      float fire = (float)mc.level.getGameTime() + pt - s.fireGt;
      if (fire > BEAM + WASH_TAIL) {
         washing = null;
         return;
      }
      float in = Mth.clamp(fire / 3.0F, 0.0F, 1.0F), out = 1.0F - Mth.clamp((fire - BEAM) / WASH_TAIL, 0.0F, 1.0F);
      ScreenLight.request(s.end, in * out * s.washStrength, 1.0F, 0.62F, 0.32F);
      float since = (System.nanoTime() - inkStart) / 1.0E9F;
      if (RiftConfig.<Boolean>get(RiftConfig.IMPACT_FRAMES) && since < 0.16F) {
         ScreenLight.ink(since < 0.085F ? 1.0F : 2.0F, s.end);
      }
   }

   // ------------------------------------------------------------------ geometry helpers (camera-relative)

   /** White -> pale gold -> ember orange -> lance red -> dark, by heat 1..0. */
   static float[] heat(float h) {
      h = Mth.clamp(h, 0.0F, 1.0F);
      float[][] stops = {{0.0F, 0.16F, 0.02F, 0.01F}, {0.3F, 0.95F, 0.12F, 0.04F}, {0.55F, 1.0F, 0.42F, 0.16F}, {0.8F, 1.0F, 0.84F, 0.59F}, {1.0F, 1.0F, 0.99F, 0.94F}};
      int i = 0;
      while (i < stops.length - 2 && h > stops[i + 1][0]) {
         i++;
      }
      float[] s0 = stops[i], s1 = stops[i + 1];
      float k = (h - s0[0]) / (s1[0] - s0[0]);
      return new float[]{Mth.lerp(k, s0[1], s1[1]), Mth.lerp(k, s0[2], s1[2]), Mth.lerp(k, s0[3], s1[3])};
   }

   /** An arc round c in the plane of unit vectors u and v, from angle start through span radians. */
   private static void ring(VertexConsumer g, Vec3 c, Vec3 u, Vec3 v, float r, float width, float[] col, float alpha, float start, float span) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      int n = Math.max(8, (int)(48 * span / 6.283F));
      Vec3 prev = null;
      for (int i = 0; i <= n; i++) {
         double ang = start + span * i / n;
         Vec3 p = c.add(u.scale(Math.cos(ang) * r)).add(v.scale(Math.sin(ang) * r));
         if (prev != null) {
            seg(g, prev, p, width, col, alpha);
         }
         prev = p;
      }
   }

   /** A line from a to b as a quad turned to face the camera, bright down the middle and fading to its edges. */
   private static void seg(VertexConsumer g, Vec3 a, Vec3 b, float width, float[] col, float alpha) {
      if (alpha <= 0.003F || width <= 0.0F) {
         return;
      }
      Vec3 mid = a.add(b).scale(0.5);
      Vec3 side = b.subtract(a).cross(mid);
      if (side.lengthSqr() < 1.0E-10) {
         return;
      }
      side = side.normalize().scale(width * 0.5);
      v(g, a.subtract(side), col, 0.0F);
      v(g, a, col, alpha);
      v(g, b, col, alpha);
      v(g, b.subtract(side), col, 0.0F);
      v(g, a, col, alpha);
      v(g, a.add(side), col, 0.0F);
      v(g, b.add(side), col, 0.0F);
      v(g, b, col, alpha);
   }

   /** A sharp ray: full width at a, a point at b, facing the camera. */
   private static void spike(VertexConsumer g, Vec3 a, Vec3 b, float width, float[] col, float alpha) {
      if (alpha <= 0.003F) {
         return;
      }
      Vec3 mid = a.add(b).scale(0.5);
      Vec3 side = b.subtract(a).cross(mid);
      if (side.lengthSqr() < 1.0E-10) {
         return;
      }
      side = side.normalize().scale(width * 0.5);
      v(g, a.subtract(side), col, 0.0F);
      v(g, a, col, alpha);
      v(g, b, col, alpha * 0.6F);
      v(g, b, col, alpha * 0.6F);
      v(g, a, col, alpha);
      v(g, a.add(side), col, 0.0F);
      v(g, b, col, alpha * 0.6F);
      v(g, b, col, alpha * 0.6F);
   }

   private static void twinkle(VertexConsumer g, Vec3 c, Vector3f left, Vector3f up, float s, float[] col, float alpha) {
      Vec3 lv = new Vec3(left), uv = new Vec3(up);
      spike(g, c, c.add(lv.scale(s * 3.0F)), s * 0.35F, col, alpha);
      spike(g, c, c.add(lv.scale(-s * 3.0F)), s * 0.35F, col, alpha);
      spike(g, c, c.add(uv.scale(s * 2.2F)), s * 0.35F, col, alpha);
      spike(g, c, c.add(uv.scale(-s * 2.2F)), s * 0.35F, col, alpha);
   }

   /** A soft disc of light facing the camera. */
   private static void flare(VertexConsumer g, Vec3 c, float r, float[] col, float alpha) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      Vec3 f = c.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : c.normalize();
      Vec3 u = f.cross(Math.abs(f.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
      Vec3 v = f.cross(u).normalize();
      int n = 20;
      for (int i = 0; i < n; i++) {
         double a0 = i * Math.PI * 2.0 / n, a1 = (i + 1) * Math.PI * 2.0 / n;
         Vec3 p0 = c.add(u.scale(Math.cos(a0) * r)).add(v.scale(Math.sin(a0) * r));
         Vec3 p1 = c.add(u.scale(Math.cos(a1) * r)).add(v.scale(Math.sin(a1) * r));
         v(g, c, col, alpha);
         v(g, c, col, alpha);
         v(g, p0, col, 0.0F);
         v(g, p1, col, 0.0F);
      }
   }

   private static void billboard(VertexConsumer g, double x, double y, double z, Vector3f left, Vector3f up, float s, float[] col, float alpha) {
      if (alpha <= 0.003F) {
         return;
      }
      float lx = left.x * s, ly = left.y * s, lz = left.z * s, ux = up.x * s, uy = up.y * s, uz = up.z * s;
      g.addVertex((float)(x - lx - ux), (float)(y - ly - uy), (float)(z - lz - uz)).setColor(col[0], col[1], col[2], alpha);
      g.addVertex((float)(x - lx + ux), (float)(y - ly + uy), (float)(z - lz + uz)).setColor(col[0], col[1], col[2], alpha);
      g.addVertex((float)(x + lx + ux), (float)(y + ly + uy), (float)(z + lz + uz)).setColor(col[0], col[1], col[2], alpha);
      g.addVertex((float)(x + lx - ux), (float)(y + ly - uy), (float)(z + lz - uz)).setColor(col[0], col[1], col[2], alpha);
   }

   private static void v(VertexConsumer g, Vec3 p, float[] col, float alpha) {
      g.addVertex((float)p.x, (float)p.y, (float)p.z).setColor(col[0], col[1], col[2], alpha);
   }

   private static float smooth(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   private static float ease(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return 1.0F - (1.0F - x) * (1.0F - x) * (1.0F - x);
   }
}
