package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.RiftSpireBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * The Rift Spire's pillar of light, built from the webtoon reference panels (docs/EFFECTS_REFERENCE.md).
 * 2.101: the pillar is a Lance strike fired straight up. A source star flares at the lens, a bright head races up
 * the soft column throwing out rings as it passes them, and where it punches into the sky there is a blown-out
 * burst with bent rays, arcs wrapping the tear and spray thrown on upward. Rings that stay: while the sky is held
 * open, the fluted band low on the pillar, the flecked ring at its middle and the blade crown round the tear stay
 * lit and breathe, and fresh rings leave the lens and ride the pillar up into the tear. The rest fade with the
 * strike. Drawn in the spire's local space by RiftSpireRenderer.
 */
public final class SpireRadiance {
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
   private static final float[] ICE = {1.0F, 0.95F, 0.78F};
   private static final float[] PALE = {1.0F, 0.9F, 0.6F};
   private static final float[] VIOLET = {1.0F, 0.76F, 0.3F};
   private static final java.util.List<String> RUNES = Runes.keys(Runes.SPIRE);
   /** Rising rings while the sky is open: one leaves the lens every RISE ticks and climbs the pillar over CLIMB ticks. */
   private static final float RISE = 55.0F;
   private static final float CLIMB = 90.0F;
   /**
    * The strike rings, laid out like the Lance's but up the pillar: {fraction of pillar height, kind, r0, r1, kept}.
    * kind 0 calligraphic stroke, 1 flecks, 2 fluted band, 3 blade crown. kept is how strongly the ring stays while
    * the sky is held open (0 = it fades with the strike).
    */
   private static final float[][] RINGS = {
      {0.18F, 2, 4.0F, 11.0F, 0.7F},
      {0.18F, 3, 2.2F, 6.0F, 0.0F},
      {0.38F, 0, 3.5F, 9.0F, 0.0F},
      {0.53F, 1, 3.2F, 8.0F, 0.4F},
      {0.67F, 0, 3.0F, 7.4F, 0.0F},
      {0.8F, 1, 2.6F, 6.4F, 0.0F}
   };
   private static final Map<Long, float[]> STATE = new HashMap<>();

   private SpireRadiance() {
   }

   public static void forget(BlockPos pos) {
      STATE.remove(pos.asLong());
   }

   /**
    * @param t      game time with partial tick
    * @param beam   0..1 how far the pillar has climbed
    * @param lensY  local height the pillar starts at
    * @param top    local height of the pillar's tip right now
    * @param rift   local height of the sky rift
    * @param open   whether the rift is held open
    * @param detail whether the close-range extras (streaks, glitter, crackle) are wanted
    */
   public static void draw(VertexConsumer g, Matrix4f m, Vec3 cam, RiftSpireBlockEntity be, float t, float beam, float lensY, float top, float rift,
                           boolean open, boolean detail) {
      long key = be.getBlockPos().asLong();
      // {previous beam, when the pillar left the lens, when it reached the sky, then when it passed each strike ring}
      float[] st = STATE.computeIfAbsent(key, k -> {
         float[] f = new float[3 + RINGS.length];
         java.util.Arrays.fill(f, -1.0E9F);
         f[0] = 0.0F;
         return f;
      });
      // /rwfx replay (2.106): replay the strike on spires near the player while they stay open, for checking the look
      boolean replaying = replayAt > -1.0E8F && t - replayAt >= 0.0F && t - replayAt < 160.0F && be.getBlockPos().distSqr(replayPos) < 200 * 200;
      if (replaying) {
         float rp = t - replayAt;
         st[1] = replayAt;
         st[2] = rp >= 20.0F ? replayAt + 20.0F : -1.0E9F;
         for (int i = 0; i < RINGS.length; i++) {
            st[3 + i] = rp >= 20.0F * RINGS[i][0] ? replayAt + 20.0F * RINGS[i][0] : -1.0E9F;
         }
         beam = Math.min(beam, Mth.clamp(rp / 20.0F, 0.0F, 1.0F) + 0.0001F);
         top = lensY + (rift - lensY) * beam;
      }
      Vec3 worldLens = Vec3.atBottomCenterOf(be.getBlockPos()).add(0.0, lensY, 0.0);
      if (!replaying && st[0] < 0.02F && beam >= 0.02F) {
         java.util.Arrays.fill(st, 1, st.length, -1.0E9F);
         st[1] = t;
         ScreenLight.hatchPulse(worldLens, 0.8F, 0.45F);
      }
      if (!replaying && st[0] < 0.98F && beam >= 0.98F) {
         st[2] = t;
         ScreenLight.hatchPulse(Vec3.atBottomCenterOf(be.getBlockPos()).add(0.0, rift, 0.0), 1.0F, 0.6F);
      }
      for (int i = 0; i < RINGS.length; i++) {
         if (!replaying && st[0] < RINGS[i][0] && beam >= RINGS[i][0] && st[1] > -1.0E8F) {
            st[3 + i] = t;
         }
      }
      st[0] = beam;
      // while it runs up: the rune star chart lying flat round the head, and ribbons swirling up the column
      if (be.getState() == RiftSpireBlockEntity.State.RUNUP) {
         // 2.134: the circle starts the moment TEAR is pressed, not when the pillar fires. Through the first 40% of the
         // run-up it is drawn piece by piece; then it powers up, brightening and swelling with a quickening pulse,
         // until the pillar leaves the lens and it fades
         float p = be.progress(0.0F);
         float build = Mth.clamp(p / 0.4F, 0.0F, 1.0F);
         float power = Mth.clamp((p - 0.4F) / 0.2F, 0.0F, 1.0F);
         float gone = 1.0F - Mth.clamp(beam * 3.0F, 0.0F, 1.0F);
         float run = (0.6F + 0.4F * power * (0.75F + 0.25F * Mth.sin(t * (0.15F + 0.5F * power)))) * gone;
         if (run > 0.0F && build > 0.0F) {
            float R = 7.5F * (0.85F + 0.15F * Fx.ease(power));
            Vec3 at = new Vec3(0.0, lensY + 0.6, 0.0);
            Fx.starChart(g, m, cam, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), R, RUNES, VIOLET, PALE, run, t, build);
            if (power > 0.0F) {
               // powering up: a second, brighter trace of the outer ring and a ring of light closing in on the lens
               Fx.ring(g, m, cam, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), R, 0.3F * power, WHITE, 0.5F * power * gone, t * 0.02F, 6.283F);
               float close = (t * (0.012F + 0.02F * power)) % 1.0F;
               Fx.ring(g, m, cam, at, new Vec3(1, 0, 0), new Vec3(0, 0, 1), R * (1.0F - 0.85F * close), 0.12F, PALE, 0.7F * power * gone * (1.0F - close), 0.0F, 6.283F);
            }
            if (detail && power > 0.0F) {
               Fx.ribbons(g, m, cam, new Vec3(0.0, 4.0, 0.0), 6.0F, 26.0F, 1.6F, 10, VIOLET, PALE, power * gone, t, key);
            }
         }
      }
      if (beam <= 0.001F) {
         return;
      }
      float span = Math.max(1.0F, rift - lensY);
      Vec3 lens = new Vec3(0.0, lensY, 0.0), tip = new Vec3(0.0, top, 0.0), sky = new Vec3(0.0, rift, 0.0);
      Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
      boolean fired = st[1] > -1.0E8F, landed = st[2] > -1.0E8F;
      float fire = fired ? t - st[1] : 1.0E6F;
      float hit = landed ? t - st[2] : 1.0E6F;
      // flash: the moment it leaves the lens; strike: the moment it hits the sky
      float flash = fired ? 1.0F - Mth.clamp(fire / 20.0F, 0.0F, 1.0F) : 0.0F;
      float strike = landed ? (hit < 2.0F ? hit / 2.0F : 1.0F - Mth.clamp((hit - 2.0F) / 40.0F, 0.0F, 1.0F)) : 0.0F;
      float keep = open ? Mth.clamp(beam * 1.2F - 0.2F, 0.0F, 1.0F) : 0.0F;

      // 2.101: the star no longer falls. The pillar fires upward the way the Lance fires down: a source star at the
      // lens, the soft column with its strands, a bright head racing up, rings thrown out as the head passes them,
      // and the burst, wrapping arcs and spray where it punches into the sky.
      Fx.star(g, m, cam, lens, 1.3F * (0.7F + 0.3F * beam + 0.6F * flash), VIOLET, Math.min(1.0F, 0.75F + flash + strike), new Vec3(0, 1, 0), t, true);
      if (beam < 0.98F) {
         // the head of the strike, still climbing
         Fx.flare(g, m, cam, tip, 5.0F, VIOLET, 0.5F);
         Fx.flare(g, m, cam, tip, 1.6F, WHITE, 0.95F);
         Fx.taper(g, m, cam, tip, tip.add(0.0, -9.0, 0.0), 1.1F, 0.0F, WHITE, 0.8F);
      }

      // 2.108.1: the strike wake. Instead of rings popping out one by one at fixed heights, a continuous funnel of
      // soft bands trails the climbing head (narrow at the head, opening below it); when the head reaches the sky the
      // whole wake lets go together and wspreads out as it fades. One band blooms at the lens as it fires and one at
      // the sky as it lands, both overlapping the wake rather than taking turns.
      int wakeN = 12;
      float wspread = landed ? Fx.ease(Mth.clamp(hit / 26.0F, 0.0F, 1.0F)) : 0.0F;
      float wakeA = landed ? 1.0F - Mth.clamp(hit / 34.0F, 0.0F, 1.0F) : (fired ? Math.min(1.0F, fire / 3.0F) : 0.0F);
      if (wakeA > 0.003F) {
         float headY = landed ? rift : top;
         for (int k = 1; k <= wakeN; k++) {
            float kf = (float)k / wakeN;
            float below = kf * Math.min(26.0F, Math.max(2.0F, headY - lensY));
            float y = headY - below;
            if (y < lensY) {
               continue;
            }
            float r = 0.8F + 0.42F * below + wspread * (4.0F + 5.0F * kf);
            float a = wakeA * (1.0F - kf) * (1.0F - kf) * (0.6F + 0.4F * (1.0F - wspread));
            Fx.ringBand(g, m, cam, new Vec3(0.0, y, 0.0), x, z, r, 0.35F + 0.5F * kf + 0.6F * wspread, VIOLET, PALE, 0.8F * a, t * 0.04F + k);
         }
      }
      if (fired && fire < 40.0F) {
         float f = fire / 40.0F;
         Fx.ringBand(g, m, cam, new Vec3(0.0, lensY + 0.4, 0.0), x, z, 2.5F + 8.0F * Fx.ease(f), 0.6F + 1.6F * f, VIOLET, PALE, (1.0F - f) * (1.0F - f), t * 0.03F);
      }
      if (landed && hit < 60.0F) {
         float f = hit / 60.0F;
         Fx.ringBand(g, m, cam, new Vec3(0.0, rift - 0.5, 0.0), x, z, 3.0F + 22.0F * Fx.ease(f), 1.0F + 3.0F * f, VIOLET, PALE, Math.min(1.0F, hit / 2.0F) * (1.0F - f) * (1.0F - f), t * 0.02F);
      }

      // where the pillar meets the sky: the fused knot, and a blade crown round the tear that stays while it is open
      if (beam > 0.98F) {
         Fx.star(g, m, cam, sky, 2.6F, VIOLET, 0.95F, new Vec3(0, -1, 0), t, true);
      }

      // the burst where it punches into the sky: blown-out point and long, uneven, slightly bent rays
      if (landed && hit < 40.0F) {
         float k = Fx.ease(Math.min(1.0F, (hit + 0.3F) / 1.5F)) * (1.0F - Fx.ease(Mth.clamp(hit / 40.0F, 0.0F, 1.0F)));
         Fx.flare(g, m, cam, sky, 12.0F * k, PALE, 0.5F * k);
         Fx.flare(g, m, cam, sky, 3.0F * k, WHITE, k);
         Vec3[] uv = Fx.facing(sky, cam);
         Vec3 look = sky.subtract(cam).normalize();
         Vec3 sd = new Vec3(0, 1, 0).subtract(look.scale(look.y));
         double beamAng = sd.lengthSqr() < 1.0E-6 ? Math.PI / 2 : Math.atan2(sd.dot(uv[1]), sd.dot(uv[0]));
         long seed = key + (long)st[2];
         for (int i = 0; i < 9; i++) {
            double ang0 = i == 0 ? beamAng : (i == 1 ? beamAng + Math.PI : Fx.hash(seed, i) * Math.PI * 2.0);
            float len = (i == 0 ? 30.0F : i == 1 ? 15.0F : 7.0F + 12.0F * Fx.hash(seed, 20 + i)) * k;
            double bend = (Fx.hash(seed, 60 + i) - 0.5) * 0.3;
            Vec3 prev = sky;
            for (int j = 1; j <= 18; j++) {
               float f = j / 18.0F, f0 = (j - 1) / 18.0F;
               double ang = ang0 + bend * f * f;
               Vec3 p = sky.add(uv[0].scale(Math.cos(ang)).add(uv[1].scale(Math.sin(ang))).scale(len * f));
               float w = i < 2 ? 0.8F : 0.45F;
               float w0 = w * k * (float)Math.pow(1.0F - f0, 1.6), w1 = w * k * (float)Math.pow(1.0F - f, 1.6);
               Fx.taper(g, m, cam, prev, p, w0 * 4.0F, w1 * 4.0F, PALE, 0.22F * k);
               Fx.taper(g, m, cam, prev, p, w0, w1, WHITE, 0.9F * k);
               prev = p;
            }
         }
         // spray thrown on up through the tear
         for (int i = 0; i < 26; i++) {
            float life = 14.0F + 14.0F * Fx.hash(seed, 100 + i);
            if (hit > life) {
               continue;
            }
            double ang = Fx.hash(seed, 130 + i) * Math.PI * 2.0, spread = 0.15 + 0.6 * Fx.hash(seed, 160 + i);
            Vec3 dir = new Vec3(Math.cos(ang) * spread, 1.0, Math.sin(ang) * spread).normalize();
            float speed = 1.2F + 1.6F * Fx.hash(seed, 190 + i);
            Vec3 p = sky.add(dir.scale(speed * hit * (1.0F - 0.3F * hit / life)));
            float fade = 1.0F - hit / life;
            Fx.taper(g, m, cam, p, p.subtract(dir.scale(3.5 * speed)), 0.25F * fade, 0.0F, ICE, fade);
         }
      }

      if (detail && beam > 0.3F) {
         float on = Mth.clamp((beam - 0.3F) / 0.7F, 0.0F, 1.0F);
         // the hairline crackle, as on the Lance: meandering lines with smooth runs, sharp kinks and the odd loop
         long jag = System.nanoTime() / 140_000_000L;
         float len = top - lensY;
         for (int f = 0; f < 2; f++) {
            net.minecraft.util.RandomSource r = net.minecraft.util.RandomSource.create(key * 7 + f ^ jag);
            double ph = r.nextDouble() * Math.PI * 2.0, off = (r.nextDouble() - 0.5) * 2.0, along = 0.0;
            Vec3 prev = lens;
            while (along < len) {
               if (r.nextDouble() < 0.3) {
                  off = Mth.clamp(off + (r.nextDouble() - 0.5) * 2.8, -2.0, 2.0);
                  along += 0.2;
               } else {
                  along += 1.6 + 4.8 * r.nextDouble();
                  off += (r.nextDouble() - 0.5) * 0.3;
               }
               double w = off * Math.sin(Math.PI * Math.min(1.0, along / len));
               Vec3 p = new Vec3(Math.cos(ph) * w, lensY + Math.min(len, along), Math.sin(ph) * w);
               Fx.seg(g, m, cam, prev, p, 0.1F, WHITE, 0.6F * on);
               prev = p;
            }
         }
         // light streaks racing up round the pillar
         for (int i = 0; i < 70; i++) {
            float rad = 1.5F + (float)Math.pow(Fx.hash(key, 300 + i), 1.4) * 15.0F;
            double ang = Fx.hash(key, 400 + i) * Math.PI * 2.0;
            float l = 3.0F + 11.0F * Fx.hash(key, 500 + i), speed = 1.0F + Fx.hash(key, 600 + i);
            float h = (Fx.hash(key, 700 + i) * (span + 20.0F) + t * speed) % (span + 20.0F) - 10.0F;
            Vec3 p0 = new Vec3(Math.cos(ang) * rad, lensY + h, Math.sin(ang) * rad);
            float fall = 1.0F - rad / 17.0F;
            Fx.seg(g, m, cam, p0, p0.add(0.0, l, 0.0), 0.12F, ICE, 0.3F * on * fall * (1.0F + 1.2F * Math.max(flash, strike)));
         }
         // glitter drifting down through the light
         for (int i = 0; i < 120; i++) {
            float rad = (float)Math.pow(Fx.hash(key, 900 + i), 0.8) * 18.0F;
            double ang = Fx.hash(key, 1000 + i) * Math.PI * 2.0 + t * 0.002;
            float range = 60.0F;
            float h = (Fx.hash(key, 1100 + i) * range - t * (0.03F + 0.05F * Fx.hash(key, 1200 + i))) % range;
            if (h < 0.0F) {
               h += range;
            }
            float tw = Math.max(0.0F, Mth.sin(t * 0.4F + Fx.hash(key, 1300 + i) * 40.0F));
            float a = tw * on * (1.0F - rad / 19.0F);
            if (a < 0.03F) {
               continue;
            }
            Vec3 p = new Vec3(Math.cos(ang) * rad, lensY + h, Math.sin(ang) * rad);
            float s = 0.12F + 0.25F * Fx.hash(key, 1400 + i);
            Fx.flare(g, m, cam, p, s * 2.6F, PALE, 0.35F * a);
            Fx.twinkle(g, m, cam, p, s, WHITE, a);
         }
      }

      // flood the ground with the pillar's light
      Vec3 world = Vec3.atBottomCenterOf(be.getBlockPos()).add(0.0, lensY + 6.0, 0.0);
      double d = Math.sqrt(cam.x * cam.x + cam.z * cam.z);
      float wash = beam * (1.0F + 0.35F * strike) * (float)Mth.clamp(1.0 - (d - 40.0) / 180.0, 0.0, 1.0);
      if (wash > 0.0F) {
         ScreenLight.request(world, 0.85F * wash, 0.8F, 0.7F, 1.0F);
      }
   }

   static float replayAt = -1.0E9F;
   static net.minecraft.core.BlockPos replayPos = net.minecraft.core.BlockPos.ZERO;

   /** Start a replay of the strike on spires within 200 blocks of pos, from game time now. */
   public static void replay(float now, net.minecraft.core.BlockPos pos) {
      replayAt = now;
      replayPos = pos;
   }


   /**
    * 2.108.1: the wisp cone in the crown, between the core ring and the lens. Twelve wisps rise from just inside the
    * ring, twist a quarter turn and close on the lens like a rocket's nose cone (wide at the base, curving in to a
    * point), each one continuous stroke whose brightness flows upward; an inner column runs core to lens, and the
    * point where they meet burns white under the lens.
    */
   public static void wispCone(VertexConsumer g, Matrix4f m, Vec3 cam, float coreY, float lensY, float ringR, float amount, float t) {
      if (amount <= 0.01F || lensY <= coreY) {
         return;
      }
      float H = lensY - coreY;
      float R = ringR * 2.1F;   // 2.134: base radius widened (was 0.78 of the ring) so the cone flares well outside the crown
      // 2.130 refined: more strands, each much thinner, in two sets that wind opposite ways so they braid; the wide
      // haze is nearly gone and the brightness runs up each strand as a fine moving thread
      int wisps = level2() ? 22 : 12, seg = 30;
      for (int k = 0; k < wisps; k++) {
         boolean back = (k & 1) == 1;
         float phase = k * (float)(Math.PI * 2.0) / wisps + t * (back ? -0.009F : 0.012F);
         float wob = Fx.hash(k, 5) * 6.283F;
         float inset = back ? 0.82F : 1.0F;
         Vec3 prev = null;
         float pw = 0.0F;
         for (int i = 0; i <= seg; i++) {
            float f = (float)i / seg;
            float r = R * inset * (float)Math.sqrt(Math.max(0.0, 1.0 - f * f)) * (1.0F - 0.08F * f) + 0.03F;
            r *= 1.0F + 0.03F * Mth.sin(t * 0.17F + wob + f * 5.0F);
            float ang = phase + (back ? -2.1F : 1.6F) * f * f;
            Vec3 p = new Vec3(Math.cos(ang) * r, coreY + H * Fx.ease(f) * 0.985F, Math.sin(ang) * r);
            float w = (0.2F * (1.0F - f) + 0.04F) * (0.75F + 0.25F * amount) * (back ? 0.7F : 1.0F);
            if (prev != null) {
               float flow = 0.6F + 0.4F * Mth.sin(f * 12.0F - t * 0.3F + wob);
               float a = amount * flow * (0.3F + 0.7F * f) * Mth.clamp(f * 6.0F, 0.0F, 1.0F);
               Fx.taper(g, m, cam, prev, p, pw * 2.4F, w * 2.4F, VIOLET, 0.18F * a);
               Fx.taper(g, m, cam, prev, p, pw, w, PALE, 0.8F * a);
               Fx.taper(g, m, cam, prev, p, pw * 0.35F, w * 0.35F, WHITE, 0.9F * a);
            }
            prev = p;
            pw = w;
         }
      }
      float[][] ramp = {{0.0F, 50, 28, 6}, {0.55F, 255, 190, 70}, {0.8F, 255, 232, 160}, {1.0F, 255, 255, 255}};
      Fx.beam(g, m, cam, new Vec3(0.0, coreY, 0.0), new Vec3(0.0, lensY, 0.0), 0.14F * (0.6F + 0.4F * amount), ramp, 0.8F * amount, t, false);
      Vec3 tip = new Vec3(0.0, lensY - 0.15, 0.0);
      Fx.twinkle(g, m, cam, tip, 0.22F + 0.03F * Mth.sin(t * 0.5F), PALE, 0.8F * amount);
      Fx.twinkle(g, m, cam, tip, 0.1F, WHITE, 0.9F * amount);
   }

   private static boolean level2() {
      return StartupFx.level() >= 2;
   }

   private static void ringKind(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, int kind, float r, float a, long seed, float age, float t) {
      if (a <= 0.003F) {
         return;
      }
      switch (kind) {
         case 0 -> Fx.ringBrush(g, m, cam, c, u, v, r, 0.9F, VIOLET, PALE, a, Fx.hash(seed, 1) * 6.283F);
         case 1 -> Fx.ringBand(g, m, cam, c, u, v, r, 0.5F, VIOLET, ICE, a, t * 0.05F);
         case 2 -> Fx.ringBand(g, m, cam, c, u, v, r, 2.4F, VIOLET, PALE, a, t * 0.03F);
         default -> Fx.ringCrown(g, m, cam, c, u, v, r, 0.8F, VIOLET, WHITE, a, seed);
      }
   }
}
