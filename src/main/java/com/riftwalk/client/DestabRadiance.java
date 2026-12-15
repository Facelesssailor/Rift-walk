package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The Rift Destabilizer's beam (2.99), built from the webtoon reference panels (docs/EFFECTS_REFERENCE.md):
 * a flat inscription circle turns round the core while it charges; when the beam reaches the top of the field,
 * a starburst there and stacked rings of four kinds down the beam. Nothing settles on this machine: the rings
 * flicker as they fade, and while the field holds it only throws brief rings that snap out and tear apart. A source star sits at the core, light streaks race up the beam, glitter
 * drifts inside the dome, and the screen floods with purple light. Drawn in the destabilizer's local space.
 */
public final class DestabRadiance {
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
   private static final float[] HOT = {0.88F, 0.78F, 1.0F};
   private static final float[] SHEATH = {0.66F, 0.42F, 1.0F};
   private static final float[] DEEP = {0.52F, 0.16F, 0.96F};
   /** {fraction up the beam, kind, r0, r1, delay}: kind 0 thin arc, 1 dotted, 2 serrated band, 3 spike crown. */
   private static final float[][] RINGS = {
      {0.88F, 2, 2.5F, 7.0F, 0.0F},
      {0.88F, 3, 1.4F, 3.8F, 0.0F},
      {0.68F, 0, 2.0F, 5.5F, 1.5F},
      {0.5F, 1, 1.8F, 5.0F, 3.0F},
      {0.32F, 0, 1.6F, 4.4F, 4.5F},
      {0.16F, 1, 1.4F, 3.8F, 6.0F}
   };
   /** Snapping rings: in each SNAP-tick window there may be one, at a random moment, lasting SNAP_LIFE ticks. */
   private static final float SNAP = 24.0F;
   private static final float SNAP_LIFE = 16.0F;
   private static final java.util.List<String> RUNES = Runes.keys(Runes.DESTABILIZER);
   private static final Map<Long, float[]> STATE = new HashMap<>();

   private DestabRadiance() {
   }

   /**
    * @param core   local point the beam starts from
    * @param top    local height the beam reaches right now
    * @param beam   0..1 how far the beam has climbed
    * @param hits   whether the beam has reached the top of the field
    * @param charge 0..1 the machine's charge
    * @param t      game time with partial tick
    */
   /** Height of the beam port's rim above the core (model y 7.9, core y 5.2), plus a little clearance. */
   private static final float PORT_Y = 2.85F;

   /**
    * 2.120 (from the user's sketch): the field is made inside the gyroscope and drawn up into the port. A ball of
    * turning field lines sits in the spinner; streams peel off its upper half, wind inward as they climb, and pinch
    * together in the port ring on top of the frame, where the wide soft flow is squeezed into the narrow beam.
    * form: 0..1 as the field builds (the ball and streams appear); beam: 0..1 once the beam is out (the flow quickens
    * and the pinch brightens).
    */
   private static void funnel(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 core, Vec3 x, Vec3 z, float t, float form, float beam) {
      if (form <= 0.01F || StartupFx.level() < 1) {
         return;
      }
      Vec3 up = new Vec3(0, 1, 0);
      float live = 0.55F + 0.45F * beam;
      // the ball of field in the spinner: three hoops of field lines turning on different axes, and a soft heart
      float R = 0.62F * (0.7F + 0.3F * Fx.ease(form)) * (1.0F + 0.04F * Mth.sin(t * 0.21F));
      for (int i = 0; i < 3; i++) {
         double a = t * (0.035 + 0.012 * i) + i * 2.1;
         Vec3 u = x.scale(Math.cos(a)).add(z.scale(Math.sin(a)));
         Vec3 v = i == 0 ? up : up.scale(Math.cos(0.9 + i)).add(x.scale(-Math.sin(a)).add(z.scale(Math.cos(a))).scale(Math.sin(0.9 + i)));
         Fx.ring(g, m, cam, core, u, v, R, 0.05F, DEEP, 0.55F * form * live, 0.0F, 6.2832F);
         Fx.ring(g, m, cam, core, u, v, R, 0.018F, HOT, 0.8F * form * live, t * 0.09F + i, 2.2F);
      }
      Fx.flare(g, m, cam, core, 1.5F * R, DEEP, 0.3F * form);
      Fx.flare(g, m, cam, core, 0.45F, HOT, 0.5F * form * live);
      // the streams: off the ball's shoulder, inward and upward, into the port
      int n = 7, steps = 14;
      float flow = t * (0.02F + 0.035F * beam);
      for (int k = 0; k < n; k++) {
         double base = k * 6.2832 / n + t * 0.012;
         Vec3 prev = null;
         for (int i = 0; i <= steps; i++) {
            float s = i / (float)steps;
            // from the shoulder of the ball (radius ~R, a little above its centre) to the port (radius ~0.1)
            float rad = 0.1F + (0.95F * R - 0.1F) * (float)Math.pow(1.0F - s, 1.7);
            float y = 0.55F * R + (PORT_Y - 0.55F * R) * (float)Math.pow(s, 0.8);
            double ang = base + s * 2.6;
            Vec3 p = core.add(x.scale(Math.cos(ang) * rad)).add(z.scale(Math.sin(ang) * rad)).add(0.0, y, 0.0);
            if (prev != null) {
               // a bright pulse runs up each stream
               float pulse = 1.0F - Math.min(1.0F, Math.abs(Mth.frac(flow + k * 0.37F) - s) * 5.0F);
               float fade = Mth.sin((float)Math.PI * Math.min(1.0F, s * 1.15F));
               Fx.seg(g, m, cam, prev, p, 0.05F - 0.025F * s, DEEP, form * live * (0.3F + 0.25F * fade));
               if (pulse > 0.0F) {
                  Fx.seg(g, m, cam, prev, p, 0.03F, HOT, form * pulse * (0.5F + 0.5F * beam));
               }
            }
            prev = p;
         }
      }
      // the pinch in the port: the flow squeezed thin, brightest once the beam is out
      Vec3 port = core.add(0.0, PORT_Y, 0.0);
      for (int i = 0; i < 3; i++) {
         float ph = Mth.frac(flow * 1.5F + i / 3.0F);
         Fx.ringBand(g, m, cam, port.add(0.0, -0.55 + 0.6 * ph, 0.0), x, z, 0.34F - 0.2F * ph, 0.07F, DEEP, HOT, form * live * Mth.sin((float)Math.PI * ph) * 0.8F, t * 0.05F + i);
      }
      Fx.flare(g, m, cam, port, 0.7F + 0.5F * beam, HOT, form * (0.25F + 0.45F * beam));
   }

   public static void draw(VertexConsumer g, Matrix4f m, Vec3 cam, BlockPos pos, Vec3 core, float top, float beam, boolean hits, float charge, float t) {
      long key = pos.asLong();
      // {hits, when it hit, wind-up phase, last frame time, last thump, ignition time, previous beam}
      float[] st = STATE.computeIfAbsent(key, k -> new float[]{0.0F, -1.0E9F, 0.0F, -1.0E9F, -1.0E9F, -1.0E9F, 0.0F});
      if (st[0] < 0.5F && hits) {
         st[1] = t;
      }
      st[0] = hits ? 1.0F : 0.0F;
      Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
      boolean detail = cam.subtract(core).lengthSqr() < 96.0 * 96.0;
      windUp(g, m, cam, pos, core, beam, charge, t, st);

      // flat inscription circle round the core while it charges, fading once the beam is up
      float form = Mth.clamp((charge - 0.4F) / 0.5F, 0.0F, 1.0F) * (1.0F - Mth.clamp((beam - 0.3F) / 0.5F, 0.0F, 1.0F));
      // 2.111: the circle sits flat over the beam port on top of the frame (it used to cut through the middle of the
      // machine); it forms as the charge builds and stays on, fainter, round the beam while the field holds
      float circle = Mth.clamp((charge - 0.4F) / 0.5F, 0.0F, 1.0F) * (1.0F - 0.55F * Mth.clamp((beam - 0.3F) / 0.5F, 0.0F, 1.0F));
      if (circle > 0.0F) {
         Fx.starChart(g, m, cam, core.add(0.0, PORT_Y, 0.0), x, z, 1.7F * (0.85F + 0.15F * Fx.ease(circle)), RUNES, DEEP, HOT, circle, t);
      }
      funnel(g, m, cam, core, x, z, t, Mth.clamp((charge - 0.25F) / 0.5F, 0.0F, 1.0F), beam);
      if (form > 0.0F) {
         if (detail) {
            Fx.ribbons(g, m, cam, core.add(0.0, -2.5, 0.0), 2.6F, 5.0F, 0.55F, 9, SHEATH, HOT, form, t, key);
         }
      }
      if (beam <= 0.01F) {
         return;
      }
      float span = Math.max(1.0F, top - (float)core.y);

      // source star at the core: the fused knot, second orb and bead chains
      float star = Math.min(1.0F, beam * 2.0F);
      Fx.star(g, m, cam, core, 0.26F * star, SHEATH, star, new Vec3(0, 1, 0), t, true);

      float since = t - st[1];
      Vec3 tip = new Vec3(core.x, top, core.z);
      // starburst where the beam meets the top of the field
      if (hits && since >= 0.0F && since < 30.0F) {
         float k = (1.0F - 0.45F * Mth.clamp(since / 12.0F, 0.0F, 1.0F)) * (1.0F - Mth.clamp((since - 18.0F) / 12.0F, 0.0F, 1.0F));
         Fx.flare(g, m, cam, tip, 6.0F * k, SHEATH, 0.5F * k);
         Fx.flare(g, m, cam, tip, 2.2F * k, WHITE, k);
         Vec3[] ft = Fx.facing(tip, cam);
         for (int i = 0; i < 7; i++) {
            double ang = i == 0 ? -Math.PI / 2 : (i == 1 ? Math.PI / 2 : Fx.hash(key + (long)st[1], i) * Math.PI * 2.0);
            float l = (i == 0 ? 10.0F : (i == 1 ? 6.0F : 3.0F + 5.0F * Fx.hash(key + (long)st[1], 20 + i))) * k;
            Vec3 rd = ft[0].scale(Math.cos(ang)).add(ft[1].scale(Math.sin(ang)));
            Fx.spike(g, m, cam, tip, tip.add(rd.scale(l)), (i < 2 ? 0.16F : 0.1F) * k, WHITE, 0.95F * k);
         }
      }

      if (detail) {
         float on = Mth.clamp(beam, 0.0F, 1.0F);
         // 2.109.1: the light streaks that raced up the beam are gone (read as streaking while the field ran)
         // glitter drifting inside the light
         if (hits) {
            for (int i = 0; i < 80; i++) {
               float rad = (float)Math.pow(Fx.hash(key, 900 + i), 0.8) * 9.0F;
               double ang = Fx.hash(key, 1000 + i) * Math.PI * 2.0 + t * 0.003;
               float h = (Fx.hash(key, 1100 + i) * span - t * (0.02F + 0.04F * Fx.hash(key, 1200 + i))) % span;
               if (h < 0.0F) {
                  h += span;
               }
               float tw = Math.max(0.0F, Mth.sin(t * 0.42F + Fx.hash(key, 1300 + i) * 40.0F));
               float a = tw * (1.0F - rad / 10.0F);
               if (a < 0.03F) {
                  continue;
               }
               Vec3 p = core.add(Math.cos(ang) * rad, h, Math.sin(ang) * rad);
               float s = 0.07F + 0.13F * Fx.hash(key, 1400 + i);
               Fx.flare(g, m, cam, p, s * 2.5F, SHEATH, 0.35F * a);
               Fx.twinkle(g, m, cam, p, s, WHITE, a);
            }
         }
      }

      // 2.108.1 rings, as soft continuous bands: a stack blooms down the beam when it reaches the top of the field and
      // fades over two seconds; while the field holds, two bands keep rising slowly up the beam and opening out
      if (hits && since >= 0.0F && since < 70.0F) {
         for (float[] R : RINGS) {
            float age = since - R[4];
            if (age < 0.0F || R[1] == 3) {
               continue;
            }
            float f = Mth.clamp(age / 50.0F, 0.0F, 1.0F);
            float r = R[2] + (R[3] - R[2]) * Fx.ease(Math.min(1.0F, age / 18.0F));
            float a = Math.min(1.0F, age / 2.0F) * (1.0F - f) * (1.0F - f);
            Fx.ringBand(g, m, cam, core.add(0.0, span * R[0], 0.0), x, z, r, 0.3F + 0.6F * f, DEEP, HOT, 0.85F * a, t * 0.04F + R[0] * 10.0F);
         }
      }
      if (hits) {
         for (int k = 0; k < 2; k++) {
            float ph = Mth.frac(t / 70.0F + k * 0.5F);
            float a = Mth.sin((float)Math.PI * ph) * Mth.clamp(since / 30.0F, 0.0F, 1.0F);
            Fx.ringBand(g, m, cam, core.add(0.0, span * (0.08F + 0.85F * ph), 0.0), x, z, 1.1F + 1.6F * ph, 0.25F + 0.35F * ph, DEEP, HOT, 0.5F * a, t * 0.03F + k);
         }
      }

      // heat shimmer beside the beam
      ScreenLight.shimmerLocal(m, core, tip, 0.4F, beam * 0.4F);

      // flood the screen with the beam's light
      double d = Math.sqrt(cam.x * cam.x + cam.z * cam.z);
      float wash = beam * (hits ? 1.0F : 0.6F) * (float)Mth.clamp(1.0 - (d - 24.0) / 110.0, 0.0, 1.0);
      if (wash > 0.0F) {
         ScreenLight.request(Vec3.atBottomCenterOf(pos).add(0.0, core.y + 4.0, 0.0), 0.75F * wash, 0.78F, 0.55F, 1.0F);
      }
   }

   /**
    * 2.108.1: weight before the beam. While the machine winds up (charge rising, beam not yet out) it thumps: deep
    * pulses coming faster and harder as it nears ignition, each one kicking the camera, flaring the core and sending a
    * pressure ring across the floor. In the last stretch light spirals in to the core. When the beam fires, a hard
    * hit: a ground shockwave out past the frame, a ring standing round the core, ink focus lines, a boom, a camera kick.
    */
   private static void windUp(VertexConsumer g, Matrix4f m, Vec3 cam, BlockPos pos, Vec3 core, float beam, float charge, float t, float[] st) {
      net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
      Vec3 world = Vec3.atBottomCenterOf(pos).add(core);
      float near = (float)Mth.clamp(1.0 - (cam.subtract(core).length() - 8.0) / 56.0, 0.0, 1.0);
      float dt = Mth.clamp(t - st[3], 0.0F, 5.0F);
      st[3] = t;
      Vec3 x = new Vec3(1, 0, 0), y = new Vec3(0, 1, 0), z = new Vec3(0, 0, 1);
      Vec3 floor = new Vec3(core.x, 0.62, core.z);
      boolean winding = beam < 0.02F && charge > 0.04F;
      if (winding) {
         float period = Mth.lerp((float)Math.pow(charge, 1.4), 30.0F, 6.0F);
         st[2] += dt / period;
         if (st[2] >= 1.0F) {
            st[2] -= 1.0F;
            st[4] = t;
            if (mc.level != null && dt > 0.0F) {
               mc.level.playLocalSound(world.x, world.y - 2.0, world.z, net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, net.minecraft.sounds.SoundSource.BLOCKS,
                  1.0F + 1.2F * charge, 0.5F + 0.3F * charge, false);
               if (charge > 0.5F) {
                  mc.level.playLocalSound(world.x, world.y, world.z, net.minecraft.sounds.SoundEvents.RESPAWN_ANCHOR_CHARGE, net.minecraft.sounds.SoundSource.BLOCKS,
                     0.5F * charge, 0.5F, false);
               }
            }
            LanceImpact.kick((0.2F + 0.7F * charge * charge) * near);
         }
      } else {
         st[2] = 0.0F;
      }
      float pa = t - st[4];
      if (pa >= 0.0F && pa < 16.0F) {
         float f = pa / 16.0F;
         float k = (1.0F - f) * (1.0F - f) * (0.35F + 0.65F * charge);
         Fx.ringBand(g, m, cam, floor, x, z, 1.6F + 6.5F * Fx.ease(f), 0.3F + 0.5F * f, DEEP, HOT, 0.8F * k, t * 0.05F);
         Fx.flare(g, m, cam, core, 0.8F + 1.6F * charge * (1.0F - f), HOT, 0.6F * k);
      }
      // the last stretch: light spiralling in to the core
      float gather = Mth.clamp((charge - 0.55F) / 0.4F, 0.0F, 1.0F) * (1.0F - Mth.clamp(beam * 4.0F, 0.0F, 1.0F));
      if (gather > 0.01F) {
         for (int k = 0; k < 9; k++) {
            float ph = Mth.frac(t / 26.0F + k / 9.0F);
            float a0 = k * 0.698F + t * 0.03F;
            Vec3 prev = null;
            float pw = 0.0F;
            for (int i = 0; i <= 14; i++) {
               float f = i / 14.0F;
               float rr = (1.0F - f) * (3.6F - 1.8F * ph) + 0.08F;
               float ang = a0 + 2.4F * f;
               Vec3 p = core.add(Math.cos(ang) * rr, (1.0F - f) * (1.6F - 3.2F * Fx.hash(k, 3)), Math.sin(ang) * rr);
               float w = 0.12F * (0.3F + 0.7F * f);
               if (prev != null) {
                  float a = gather * Mth.sin((float)Math.PI * ph) * (0.4F + 0.6F * f);
                  Fx.taper(g, m, cam, prev, p, pw * 3.0F, w * 3.0F, DEEP, 0.25F * a);
                  Fx.taper(g, m, cam, prev, p, pw, w, HOT, 0.85F * a);
               }
               prev = p;
               pw = w;
            }
         }
      }
      // ignition
      if (st[6] < 0.02F && beam >= 0.02F) {
         st[5] = t;
         if (near > 0.0F) {
            ScreenLight.hatchPulse(world, 1.0F, 0.6F);
            LanceImpact.kick(1.6F * near);
            if (mc.level != null) {
               mc.level.playLocalSound(world.x, world.y, world.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.BLOCKS,
                  1.4F, 0.55F, false);
            }
         }
      }
      st[6] = beam;
      float ia = t - st[5];
      if (ia >= 0.0F && ia < 34.0F) {
         float f = ia / 34.0F;
         float k = (float)Math.pow(1.0F - f, 1.5);
         Fx.ringBand(g, m, cam, floor, x, z, 1.5F + 16.0F * Fx.ease(f), 0.6F + 1.6F * f, DEEP, HOT, k, t * 0.04F);
         Fx.ringBand(g, m, cam, core, x, y, 1.0F + 5.0F * Fx.ease(Math.min(1.0F, f * 1.6F)), 0.3F + 0.6F * f, DEEP, HOT, 0.8F * k, t * 0.05F);
         Fx.flare(g, m, cam, core, 5.0F * k, HOT, 0.6F * k);
         Fx.flare(g, m, cam, core, 1.8F * k, WHITE, k);
      }
   }


   private static final Map<Long, long[]> RUPTURE_SEEN = new HashMap<>();

   /**
    * 2.109: the overload and the frozen detonation, drawn whether or not the machine is still charged.
    * While the countdown runs: arcs jumping between the capacitor tops and the core, and in the last 1.5 seconds light
    * pulled in to the core. At rupture (rt ticks since): the blast grows for BLAST_LEAD ticks, then hangs frozen for
    * FREEZE_TICKS (held mid-blast, trembling very slightly, ink lines held), then thaws and finishes: the dome and the
    * ground shockwave run out, the rays lengthen and fade, and a cracked scar of violet light stays on the floor.
    */
   public static void overload(VertexConsumer g, Matrix4f m, Vec3 cam, com.riftwalk.machine.RiftDestabilizerBlockEntity be, Vec3 core, float[][] tips, float t) {
      BlockPos pos = be.getBlockPos();
      long key = pos.asLong();
      Vec3 world = Vec3.atBottomCenterOf(pos).add(core);
      int ovl = be.getOverloadTicks();
      Vec3 x = new Vec3(1, 0, 0), y = new Vec3(0, 1, 0), z = new Vec3(0, 0, 1);
      if (ovl > 0) {
         float frac = 1.0F - ovl / (float)com.riftwalk.machine.RiftDestabilizerBlockEntity.OVERLOAD_TICKS;
         long jag = (long)(t / 3.0F);
         for (int i = 0; i < tips.length; i++) {
            if (Fx.hash(key + jag * 17L + i, 1) > 0.35F + 0.6F * frac) {
               continue;
            }
            Vec3 a = new Vec3(tips[i][0], tips[i][1], tips[i][2]);
            Vec3 prev = a;
            for (int j = 1; j <= 8; j++) {
               float f = j / 8.0F;
               Vec3 p = a.lerp(core, f).add((Fx.hash(jag * 31L + i * 7 + j, 2) - 0.5F) * 0.9F * (1.0F - f), (Fx.hash(jag * 31L + i * 7 + j, 3) - 0.5F) * 0.9F, (Fx.hash(jag * 31L + i * 7 + j, 4) - 0.5F) * 0.9F * (1.0F - f));
               if (j == 8) {
                  p = core;
               }
               Fx.taper(g, m, cam, prev, p, 0.3F, 0.3F, DEEP, 0.3F);
               Fx.taper(g, m, cam, prev, p, 0.08F, 0.08F, WHITE, 0.9F);
               prev = p;
            }
         }
         if (ovl <= 30) {
            float k = 1.0F - ovl / 30.0F;
            for (int i = 0; i < 16; i++) {
               double ang = i * Math.PI / 8.0 + t * 0.05;
               float ph = Mth.frac(t / 10.0F + i / 16.0F);
               float rr = 9.0F * (1.0F - ph);
               Vec3 p0 = core.add(Math.cos(ang) * rr, (Fx.hash(i, 5) - 0.5F) * 6.0F * (1.0F - ph), Math.sin(ang) * rr);
               Vec3 p1 = core.add(p0.subtract(core).scale(0.55));
               Fx.taper(g, m, cam, p0, p1, 0.05F, 0.3F * k, HOT, 0.8F * k * Mth.sin((float)Math.PI * ph));
            }
            Fx.flare(g, m, cam, core, 1.0F + 3.0F * k, HOT, 0.7F * k);
         }
      }
      long ra = be.getRuptureAt();
      float rt = t - ra;
      int lead = com.riftwalk.machine.RiftDestabilizerBlockEntity.BLAST_LEAD, freeze = com.riftwalk.machine.RiftDestabilizerBlockEntity.FREEZE_TICKS;
      if (ra < 0L || rt < 0.0F || rt > 700.0F) {
         return;
      }
      // the punctuation, once each per rupture: the crack at the start, the thaw when time comes back
      long[] seen = RUPTURE_SEEN.computeIfAbsent(key, k -> new long[]{Long.MIN_VALUE, Long.MIN_VALUE});
      double d = cam.subtract(core).length();
      float near = (float)Mth.clamp(1.0 - (d - 10.0) / 90.0, 0.0, 1.0);
      if (seen[0] != ra) {
         seen[0] = ra;
         ScreenLight.hatchPulse(world, 1.0F, (lead + freeze) / 20.0F + 0.2F);
         LanceImpact.kick(1.2F * near);
      }
      if (rt >= lead + freeze && seen[1] != ra) {
         seen[1] = ra;
         ScreenLight.hatchPulse(world, 1.0F, 0.7F);
         LanceImpact.kick(3.0F * near);
      }
      boolean held = rt >= lead && rt < lead + freeze;
      float tau = rt < lead ? rt : (held ? lead : lead + (rt - lead - freeze));
      float tremble = held ? 0.04F * Mth.sin(t * 9.0F) : 0.0F;
      Vec3 c = core.add(tremble, 0.0, -tremble);
      Vec3 floor = new Vec3(core.x, 0.62, core.z);
      float live = held ? 0.0F : t;   // effects that animate in place stop moving while time is held
      if (tau < 40.0F) {
         float f = tau / 40.0F;
         float grow = Fx.ease(Math.min(1.0F, tau / 10.0F));
         float fade = 1.0F - Fx.ease(Mth.clamp((tau - 10.0F) / 30.0F, 0.0F, 1.0F));
         Fx.flare(g, m, cam, c, 3.0F + 14.0F * grow, HOT, 0.6F * fade);
         Fx.flare(g, m, cam, c, 1.5F + 5.0F * grow, WHITE, fade);
         // the dome: bands of latitude on a sphere running out from the core
         float R = 20.0F * Fx.ease(Math.min(1.0F, tau / 32.0F));
         for (int i = -3; i <= 3; i++) {
            double lat = i * Math.PI / 9.0;
            float a = (float)Math.pow(1.0F - f, 1.5) * (1.0F - Math.abs(i) * 0.12F);
            Fx.ringBand(g, m, cam, c.add(0.0, R * Math.sin(lat), 0.0), x, z, (float)(R * Math.cos(lat)) + 0.1F, 0.5F + 1.5F * f, DEEP, HOT, 0.6F * a, live * 0.03F + i);
         }
         Fx.ringBand(g, m, cam, floor, x, z, 1.0F + 30.0F * Fx.ease(Math.min(1.0F, tau / 36.0F)), 0.8F + 2.0F * f, DEEP, HOT, (1.0F - f) * (1.0F - f), live * 0.04F);
         Fx.ringBand(g, m, cam, c, x, y, 1.0F + 9.0F * grow, 0.4F + 1.0F * f, DEEP, HOT, 0.8F * (1.0F - f), live * 0.05F);
         // rays, long and uneven, bending slightly
         Vec3[] ft = Fx.facing(c, cam);
         for (int i = 0; i < 14; i++) {
            double ang = Fx.hash(key + ra, i) * Math.PI * 2.0;
            float len = (5.0F + 22.0F * Fx.hash(key + ra, 40 + i)) * Fx.ease(Math.min(1.0F, tau / 14.0F)) * (i < 2 ? 1.6F : 1.0F);
            Vec3 prev = c;
            for (int j = 1; j <= 12; j++) {
               float u = j / 12.0F, u0 = (j - 1) / 12.0F;
               double aa = ang + (Fx.hash(key + ra, 80 + i) - 0.5) * 0.3 * u * u;
               Vec3 p = c.add(ft[0].scale(Math.cos(aa) * len * u)).add(ft[1].scale(Math.sin(aa) * len * u));
               float w = 0.5F * fade;
               Fx.taper(g, m, cam, prev, p, w * 3.5F * (float)Math.pow(1.0F - u0, 1.5), w * 3.5F * (float)Math.pow(1.0F - u, 1.5), HOT, 0.25F * fade);
               Fx.taper(g, m, cam, prev, p, w * (float)Math.pow(1.0F - u0, 1.5), w * (float)Math.pow(1.0F - u, 1.5), WHITE, 0.9F * fade);
               prev = p;
            }
         }
         if (held) {
            // held mid-blast: the light dulls toward grey-violet and the screen keeps its ink lines
            ScreenLight.request(world, 0.9F, 0.72F, 0.68F, 0.9F);
         } else {
            ScreenLight.request(world, 1.0F * fade, 0.85F, 0.6F, 1.0F);
         }
      }
      // the scar left on the floor, crackling, for as long as the machine is down
      if (tau > 20.0F) {
         float a = Math.min(1.0F, (tau - 20.0F) / 20.0F) * (1.0F - Mth.clamp((rt - 600.0F) / 100.0F, 0.0F, 1.0F));
         Fx.ringBand(g, m, cam, floor, x, z, 5.0F + 0.3F * Mth.sin(t * 0.3F), 0.35F, DEEP, HOT, 0.45F * a * (0.7F + 0.3F * Mth.sin(t * 1.7F)), t * 0.02F);
         long jag = (long)(t / 4.0F);
         for (int i = 0; i < 10; i++) {
            double ang = Fx.hash(key + ra, 200 + i) * Math.PI * 2.0;
            Vec3 prev = floor.add(Math.cos(ang) * 1.5, 0.0, Math.sin(ang) * 1.5);
            for (int j = 1; j <= 6; j++) {
               double rr = 1.5 + j * 1.2;
               double aa = ang + (Fx.hash(jag * 13L + i * 7 + j, 9) - 0.5) * 0.35;
               Vec3 p = floor.add(Math.cos(aa) * rr, 0.02, Math.sin(aa) * rr);
               Fx.seg(g, m, cam, prev, p, 0.08F, HOT, 0.7F * a * (1.0F - j / 7.0F));
               prev = p;
            }
         }
      }
   }

   private static void ring(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, int kind, float r, float a, long seed, float age) {
      if (a <= 0.003F) {
         return;
      }
      switch (kind) {
         case 0 -> Fx.ringBrush(g, m, cam, c, u, v, r, 0.3F, DEEP, HOT, a, Fx.hash(seed, 1) * 6.283F);
         case 1 -> Fx.ringFlecks(g, m, cam, c, u, v, r, 0.07F, SHEATH, HOT, a, seed);
         case 2 -> Fx.ringFluted(g, m, cam, c, u, v, r, 0.7F, 0.35F, DEEP, HOT, a, age * 0.03F);
         default -> Fx.ringCrown(g, m, cam, c, u, v, r, 0.3F, SHEATH, WHITE, a * (1.0F - Mth.clamp((age - 8.0F) / 22.0F, 0.0F, 1.0F)), seed);
      }
   }
}
