package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The Rift Projector's beam (2.98), built from the webtoon reference panels (docs/EFFECTS_REFERENCE.md):
 * an inscription circle forms across the beam at the head while it charges; when it fires, a source star at
 * the lens, a starburst where the rift tears open, and stacked rings of four kinds down the beam. The projector
 * holds a door open, so the fluted band framing the rift and the flecked ring at the lens stay lit while it is open,
 * and fresh rings ride the beam out to the rift; the rest fade after the firing. Light streaks run along the beam,
 * glitter drifts round it, and the screen floods with cyan light. The forking lightning stays as the crackle.
 * Drawn in the projector's local space by RiftProjectorRenderer.
 */
public final class ProjectorRadiance {
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
   private static final float[] ICE = {0.78F, 0.95F, 1.0F};
   private static final float[] CYAN = {0.35F, 0.82F, 1.0F};
   private static final float[] DEEP = {0.18F, 0.5F, 1.0F};
   private static final float FIRE = 40.0F;
   /**
    * {fraction along the beam, kind, r0, r1, delay, kept}: kind 0 calligraphic stroke, 1 flecks, 2 fluted band,
    * 3 blade crown. kept is how strongly the ring stays while the rift is held open (0 = fades after the firing).
    * 2.101: the projector holds a door open, so the fluted band framing the rift and the flecked ring at the lens stay.
    */
   private static final float[][] RINGS = {
      {0.86F, 2, 0.9F, 2.6F, 0.0F, 0.65F},
      {0.95F, 3, 0.5F, 1.4F, 0.0F, 0.0F},
      {0.72F, 0, 0.8F, 2.1F, 1.0F, 0.0F},
      {0.55F, 1, 0.75F, 1.9F, 2.0F, 0.0F},
      {0.38F, 0, 0.7F, 1.75F, 3.0F, 0.0F},
      {0.12F, 1, 0.5F, 1.3F, 4.0F, 0.45F}
   };

   /** Riding rings while open: one leaves the lens every RIDE ticks and travels to the rift over TRAVEL ticks. */
   private static final float RIDE = 40.0F;
   private static final float TRAVEL = 60.0F;
   private static final java.util.List<String> RUNES = Runes.keys(Runes.PROJECTOR);

   private static final java.util.Map<Long, Float> FIRED = new java.util.HashMap<>();

   private ProjectorRadiance() {
   }

   /**
    * @param a      beam start (the head's lens), local
    * @param b      beam end (where the rift opens), local
    * @param state  projector state
    * @param since  ticks in the current state
    * @param charge 0..1 while charging
    * @param t      game time with partial tick
    */
   public static void draw(VertexConsumer g, Matrix4f m, Vec3 cam, BlockPos pos, Vec3 a, Vec3 b, State state, float since, float charge, float t) {
      Vec3 d = b.subtract(a);
      double len = d.length();
      if (len < 0.05) {
         return;
      }
      long key = pos.asLong();
      Vec3 dir = d.scale(1.0 / len);
      Vec3 u = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
      Vec3 v = dir.cross(u).normalize();
      boolean detail = cam.subtract(a).lengthSqr() < 96.0 * 96.0;

      // how long since the beam fired, or negative while charging
      float fired = switch (state) {
         case CHARGING -> -1.0F;
         case FIRING -> since;
         case OPEN -> FIRE + since;
         case CLOSING -> FIRE + 400.0F + since;
         default -> -1.0E6F;
      };
      if (fired < -1.0E5F) {
         return;
      }

      // inscription circle across the beam at the head: forms as the charge peaks, fades once the beam is away
      float form = state == State.CHARGING ? Mth.clamp((charge - 0.55F) / 0.4F, 0.0F, 1.0F) : (state == State.FIRING ? 1.0F - Mth.clamp((since - 4.0F) / 22.0F, 0.0F, 1.0F) : 0.0F);
      if (form > 0.0F) {
         Fx.starChart(g, m, cam, a.add(dir.scale(0.35)), u, v, 1.9F * (0.85F + 0.15F * Fx.ease(form)), RUNES, DEEP, ICE, form, t);
         Fx.ribbons(g, m, cam, a.add(0.0, -1.8, 0.0), 1.8F, 3.6F, 0.45F, 9, DEEP, ICE, form, t, key);
      }
      if (fired < 0.0F) {
         return;
      }
      float strength = state == State.FIRING ? 1.0F : (state == State.OPEN ? 0.45F : Math.max(0.0F, 0.3F * (1.0F - since / 30.0F)));

      // 2.108.1: the moment it fires, ink focus lines; then soft rings bloom along the beam, overlapping, and fade
      if (state == State.FIRING) {
         Float last = FIRED.put(key, since);
         if (last == null || since < last || last < 0.0F) {
            if (since < 3.0F) {
               ScreenLight.hatchPulse(Vec3.atCenterOf(pos), 0.9F, 0.5F);
            }
         }
         for (int i = 0; i < 4; i++) {
            float age = since - i * 2.5F;
            if (age < 0.0F || age > 45.0F) {
               continue;
            }
            float f = age / 45.0F;
            float r = (0.6F + 0.25F * i) + (1.6F + 0.5F * i) * Fx.ease(Math.min(1.0F, age / 16.0F));
            Fx.ringBand(g, m, cam, a.add(dir.scale(len * (0.2F + 0.2F * i))), u, v, r, 0.18F + 0.4F * f, DEEP, ICE, 0.8F * (1.0F - f) * (1.0F - f) * Math.min(1.0F, age / 2.0F), t * 0.05F + i);
         }
      } else {
         FIRED.remove(key);
      }

      // source star at the lens: the fused knot, second orb and bead chains
      Fx.star(g, m, cam, a, 0.2F * Math.max(0.4F, strength), CYAN, strength, dir, t, true);

      // starburst where the rift tears open
      if (state == State.FIRING) {
         // 2.156: b is the beam's head until it reaches the rift point (BEAM_LEAD ticks); the burst is timed from the arrival
         float hit = Math.max(0.0F, since - com.riftwalk.machine.RiftProjectorBlockEntity.BEAM_LEAD);
         float k = (since < com.riftwalk.machine.RiftProjectorBlockEntity.BEAM_LEAD ? 0.45F : 1.0F) * (1.0F - 0.45F * Mth.clamp(hit / 14.0F, 0.0F, 1.0F)) * (1.0F - Mth.clamp((since - 30.0F) / 10.0F, 0.0F, 1.0F));
         Fx.flare(g, m, cam, b, 4.5F * k, CYAN, 0.5F * k);
         Fx.flare(g, m, cam, b, 1.6F * k, WHITE, k);
         Vec3[] fb = Fx.facing(b, cam);
         Vec3 sd = dir.subtract(b.subtract(cam).normalize().scale(dir.dot(b.subtract(cam).normalize())));
         double beamAng = sd.lengthSqr() < 1.0E-6 ? 0.0 : Math.atan2(sd.dot(fb[1]), sd.dot(fb[0]));
         for (int i = 0; i < 7; i++) {
            double ang = i == 0 ? beamAng + Math.PI : (i == 1 ? beamAng : Fx.hash(key, 70 + i) * Math.PI * 2.0);
            float l = (i == 0 ? 6.5F : (i == 1 ? 4.0F : 2.0F + 3.4F * Fx.hash(key, 80 + i))) * k;
            Vec3 rd = fb[0].scale(Math.cos(ang)).add(fb[1].scale(Math.sin(ang)));
            Fx.spike(g, m, cam, b, b.add(rd.scale(l)), (i < 2 ? 0.1F : 0.07F) * k, WHITE, 0.95F * k);
         }
      }

      if (detail && strength > 0.05F) {
         // light streaks running along the beam
         double span = len + 8.0;
         for (int i = 0; i < 50; i++) {
            double rad = 0.4 + Math.pow(Fx.hash(key, 300 + i), 1.3) * 3.4, ang = Fx.hash(key, 400 + i) * Math.PI * 2.0;
            double l = 0.8 + 4.0 * Fx.hash(key, 500 + i), speed = 0.8 + 0.8 * Fx.hash(key, 600 + i);
            double along = (Fx.hash(key, 700 + i) * span + t * speed) % span - 4.0;
            Vec3 off = u.scale(Math.cos(ang) * rad).add(v.scale(Math.sin(ang) * rad));
            Vec3 p0 = a.add(dir.scale(along)).add(off);
            Fx.seg(g, m, cam, p0, p0.add(dir.scale(l)), 0.03F, ICE, 0.32F * strength * (float)(1.0 - rad / 4.0));
         }
         // glitter round the beam
         for (int i = 0; i < 60; i++) {
            double k = Fx.hash(key, 900 + i), rad = Math.pow(Fx.hash(key, 1000 + i), 1.5) * 3.0, ang = Fx.hash(key, 1100 + i) * Math.PI * 2.0 + t * 0.01;
            float tw = Math.max(0.0F, Mth.sin(t * 0.45F + Fx.hash(key, 1200 + i) * 40.0F));
            float al = tw * strength;
            if (al < 0.03F) {
               continue;
            }
            Vec3 p = a.add(dir.scale(len * k)).add(u.scale(Math.cos(ang) * rad)).add(v.scale(Math.sin(ang) * rad)).add(0.0, -0.02 * ((t + i * 13) % 60), 0.0);
            float s = 0.05F + 0.09F * Fx.hash(key, 1300 + i);
            Fx.flare(g, m, cam, p, s * 2.4F, CYAN, 0.35F * al);
            Fx.twinkle(g, m, cam, p, s, WHITE, al);
         }
      }

      // flood the screen with the beam's light
      double dist = cam.subtract(b).length();
      float wash = strength * (float)Mth.clamp(1.0 - (dist - 16.0) / 90.0, 0.0, 1.0);
      if (wash > 0.0F) {
         ScreenLight.request(Vec3.atCenterOf(pos), 0.8F * wash, 0.6F, 0.85F, 1.0F);
      }
   }

   private static void ring(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, int kind, float r, float a, long seed, float age, float t) {
      if (a <= 0.003F) {
         return;
      }
      switch (kind) {
         case 0 -> Fx.ringBrush(g, m, cam, c, u, v, r, 0.12F, DEEP, ICE, a, Fx.hash(seed, 1) * 6.283F);
         case 1 -> Fx.ringFlecks(g, m, cam, c, u, v, r, 0.03F, CYAN, ICE, a, seed);
         case 2 -> Fx.ringFluted(g, m, cam, c, u, v, r, 0.3F, 0.15F, DEEP, ICE, a, t * 0.02F);
         default -> Fx.ringCrown(g, m, cam, c, u, v, r, 0.13F, CYAN, WHITE, a * (1.0F - Mth.clamp((age - 6.0F) / 18.0F, 0.0F, 1.0F)), seed);
      }
   }
}
