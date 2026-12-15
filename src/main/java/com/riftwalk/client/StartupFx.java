package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 2.111: what the start-up procedures look like on the machines themselves.
 * Rift Generator: the four coolant pump fans at the base turn only while the pumps run (spinning up and coasting
 * down), and each coil stack's top lights as the pre-charge fills, one stack after another.
 * Rift Spire: each pylon crystal lights as the pylons charge; the lens alignment sweep is two points of light
 * circling in on the lens, and a steady glint once it is aligned.
 */
public final class StartupFx {
   /** Angle for nodes named "pump", set by the Generator's renderer before it draws the node tree. */
   public static float pump;
   private static final Map<Object, float[]> PUMPS = new WeakHashMap<>();
   private static final float[] CYAN = {0.45F, 0.85F, 1.0F};
   private static final float[] AMBER = {1.0F, 0.7F, 0.3F};
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};
   private static final float[][] COILS = {{-3.0F, 3.5F, -4.0F}, {3.0F, 3.5F, -4.0F}, {-3.0F, 3.5F, 4.0F}, {3.0F, 3.5F, 4.0F}};

   private StartupFx() {
   }

   /** 2.118: 0 only the charge lights, 1 no sky spiral or climbing bands, 2 everything (config machineEffects). */
   public static int level() {
      return com.riftwalk.RiftConfig.get(com.riftwalk.RiftConfig.MACHINE_EFFECTS);
   }

   /**
    * 2.118: real section light-up. While a named section is being drawn this is how lit its glowing parts are (0..1),
    * or -1 for "no change". The Generator sets it for each coil stack from that stack's share of the pre-charge.
    */
   public static float section = -1.0F;
   public static final float[] COIL_FILL = new float[4];

   public static void coilFill(RiftProjectorBlockEntity be) {
      float q = be.coilCharge() * 4.0F;
      for (int i = 0; i < 4; i++) {
         COIL_FILL[i] = Mth.clamp(q - i, 0.0F, 1.0F);
      }
   }

   /** How far the Spire's crown petals are open for the iris (0..1), set before its node tree is drawn. */
   public static float irisNow;
   private static final Map<Object, float[]> IRIS = new WeakHashMap<>();

   /** The iris eases open over about two seconds and closes the same way. */
   public static float iris(RiftSpireBlockEntity be, float t) {
      float[] st = IRIS.computeIfAbsent(be, k -> new float[]{be.irisOpen() ? 1.0F : 0.0F, t});
      float dt = Mth.clamp(t - st[1], 0.0F, 5.0F);
      st[1] = t;
      st[0] = Mth.clamp(st[0] + (be.irisOpen() ? dt : -dt) / 40.0F, 0.0F, 1.0F);
      return st[0];
   }

   private static final float[] CLOUD = {0.78F, 0.74F, 0.95F};

   /**
    * 2.114: the sky round an open tear. Three long arms of pale light wind slowly in toward it, like cloud being
    * drawn into a spiral; they fade in as the tear opens and thin out toward their tips.
    */
   public static void spireSky(VertexConsumer g, Matrix4f m, Vec3 cam, float riftY, float open, float t) {
      if (open <= 0.02F || level() < 2) {
         return;
      }
      Vec3 c = new Vec3(0.0, riftY - 3.0, 0.0), u = new Vec3(1, 0, 0), v = new Vec3(0, 0, 1);
      for (int arm = 0; arm < 3; arm++) {
         for (int i = 0; i < 14; i++) {
            float r = 10.0F + 5.5F * i;
            float ang = arm * 2.0944F + r * 0.055F - t * 0.006F;
            float a = 0.16F * open * (1.0F - i / 15.0F) * (0.8F + 0.2F * Mth.sin(t * 0.02F + i + arm));
            Fx.ring(g, m, cam, c.add(0.0, -0.04 * r, 0.0), u, v, r, 2.5F + 0.12F * r, CLOUD, a, ang, 0.62F);
         }
      }
   }

   /** The pump fans' angle: speed eases toward 0.45 rad a tick with the pumps on, and coasts down when they stop. */
   public static float pumpAngle(RiftProjectorBlockEntity be, float t) {
      float[] st = PUMPS.computeIfAbsent(be, k -> new float[]{0.0F, t, be.pumpsOn() ? 0.45F : 0.0F});
      float dt = Mth.clamp(t - st[1], 0.0F, 5.0F);
      st[1] = t;
      float want = be.pumpsOn() && !be.isBreakerOpen() ? 0.45F : 0.0F;
      st[2] += Mth.clamp(want - st[2], -0.004F * dt, 0.012F * dt);
      st[0] = (st[0] + st[2] * dt) % ((float)Math.PI * 2.0F);
      return st[0];
   }

   /** charging: 0..1 through the opening charge, or -1; firing: ticks since the rift fired, or -1. */
   public static void generator(VertexConsumer g, Matrix4f m, Vec3 cam, RiftProjectorBlockEntity be, float t, float charging, float firing, Vec3 head, Vec3 arcTarget) {
      float q = be.coilCharge() * 4.0F;
      if (q < 4.0F && q > 0.0F) {
         for (int i = 0; i < 4; i++) {
            float a = Mth.clamp(q - i, 0.0F, 1.0F);
            if (a > 0.01F) {
               Vec3 p = new Vec3(COILS[i][0], COILS[i][1], COILS[i][2]);
               float k = a * (0.8F + 0.2F * Mth.sin(t * 0.3F + i));
               // 2.125: no light balls on the stacks. Thin horizontal wisps drift round each stack instead, only as
               // high as the charge has climbed
               wisps(g, m, cam, COILS[i][0], COILS[i][2], a, k, t, i);
            }
         }
      }
      // 2.123: the charge goes up the feed that is already there, not through the air: from each stack's top along the
      // copper strap to the cable tray, across to the junction box, and up the cable into the machine. In the feed
      // beat a pulse of light runs that conductor for each stack in turn, and the conductor stays faintly lit behind it
      if (charging >= 0.0F && level() >= 1) {
         for (int i = 0; i < 4; i++) {
            float w = (charging - (0.27F + 0.1F * i)) / 0.12F;
            if (w <= 0.0F) {
               continue;
            }
            float sx = Math.signum(COILS[i][0]), sz = Math.signum(COILS[i][2]);
            Vec3[] path = {
               new Vec3(2.74 * sx, 3.26, 3.84 * sz), new Vec3(2.49 * sx, 3.74, 3.84 * sz), new Vec3(2.5 * sx, 3.82, 3.5 * sz), new Vec3(1.45 * sx, 3.82, 3.5 * sz),
               new Vec3(1.3 * sx, 4.27, 3.25 * sz), new Vec3(1.3 * sx, 4.9, 3.4 * sz), new Vec3(1.18 * sx, 5.85, 3.52 * sz), new Vec3(1.0 * sx, 6.5, 3.55 * sz)
            };
            float lit = Math.min(1.0F, w), afterglow = w >= 1.0F ? Math.max(0.25F, 1.0F - (w - 1.0F) * 0.5F) : 1.0F;
            float total = 0.0F;
            for (int k = 0; k < path.length - 1; k++) {
               total += (float)path[k].distanceTo(path[k + 1]);
            }
            float reach = lit * total, run = 0.0F;
            for (int k = 0; k < path.length - 1 && run < reach; k++) {
               float len = (float)path[k].distanceTo(path[k + 1]);
               Vec3 end = run + len <= reach ? path[k + 1] : path[k].lerp(path[k + 1], (reach - run) / len);
               Fx.seg(g, m, cam, path[k], end, 0.07F, AMBER, 0.45F * afterglow);
               Fx.seg(g, m, cam, path[k], end, 0.025F, WHITE, 0.6F * afterglow);
               if (run + len > reach && w < 1.0F) {
                  // the head of the pulse: a short brighter length of the conductor, no ball
                  Vec3 back = end.add(path[k].subtract(end).normalize().scale(Math.min(0.35, end.distanceTo(path[k]))));
                  Fx.seg(g, m, cam, back, end, 0.11F, WHITE, 0.9F);
               }
               run += len;
            }
         }
      }
      // the suspend beat is stillness: nothing moves and nothing arcs, only a low steady glow at the mouth of the head
      float hang = charging >= 0.0F ? Mth.clamp((charging - 0.68F) / 0.16F, 0.0F, 1.0F) : 0.0F;
      if (hang > 0.01F && level() >= 1) {
         Fx.flare(g, m, cam, head.add(0.0, 0.0, -2.3), 1.6F + 0.5F * hang, CYAN, 0.22F * hang * (0.85F + 0.15F * Mth.sin(t * 0.07F)));
      }
      // overload, middle stage on: arcs jump between the coil stacks
      float sev = be.overloadSeverity();
      if (sev > 0.4F && level() >= 1) {
         long beat = (long)(t / 6.0F);
         int a0 = (int)(Fx.hash(beat, 1) * 4.0F) & 3, b0 = (a0 + 1 + ((int)(Fx.hash(beat, 2) * 3.0F) % 3)) & 3;
         float life = 1.0F - Mth.frac(t / 6.0F);
         if (Fx.hash(beat, 3) < 0.25F + sev * 0.6F) {
            arc(g, m, cam, new Vec3(COILS[a0][0], COILS[a0][1] - 0.8F, COILS[a0][2]), new Vec3(COILS[b0][0], COILS[b0][1] - 0.8F, COILS[b0][2]), RED, life, beat * 13L, 1.6F);
         }
      }
      // 2.122 emergency stop: red warning lights at the four corner beacons and on every stack, pulsing through the
      // lock-out
      if (be.isEstopped()) {
         float k = 0.35F + 0.65F * (Mth.sin(t * 0.35F) > 0.0F ? 1.0F : 0.15F);
         for (int i = 0; i < 4; i++) {
            Fx.flare(g, m, cam, new Vec3(i < 2 ? -4.47 : 4.47, 5.3, i % 2 == 0 ? -6.47 : 6.47), 1.8F, RED, 0.7F * k);
            Fx.flare(g, m, cam, new Vec3(COILS[i][0], COILS[i][1] + 0.1F, COILS[i][2]), 0.9F, RED, 0.6F * k);
         }
      }
      // 2.122 cascade: the overload reaching across to the next machine, a thick arc that holds for two seconds
      float arcAge = t - (float)be.arcAt();
      if (arcAge >= 0.0F && arcAge < 50.0F && arcTarget != null) {
         Vec3 rel = arcTarget;
         float a = arcAge < 40.0F ? Math.min(1.0F, arcAge / 4.0F) : 1.0F - (arcAge - 40.0F) / 10.0F;
         for (int i = 0; i < 3; i++) {
            arc(g, m, cam, head, rel, i == 0 ? WHITE : RED, a, (long)(t / 2.0F) * 17L + i * 101L, 3.5F);
         }
         Fx.flare(g, m, cam, rel, 6.0F, WHITE, 0.6F * a);
      }
      // the last tenth before a meltdown: the whole machine strobes white
      if (sev > 0.9F) {
         float fin = (sev - 0.9F) / 0.1F;
         float strobe = Fx.hash((long)(t / 2.0F), 7) < 0.25F + 0.5F * fin ? 1.0F : 0.0F;
         Fx.flare(g, m, cam, head, 5.0F + 9.0F * fin, WHITE, 0.5F * fin * strobe);
         Fx.flare(g, m, cam, new Vec3(0.0, 3.0, 0.0), 14.0F, RED, 0.25F * fin);
      }
      // the punch: a ring thrown off the head and a ring across the floor
      if (firing >= 0.0F && firing < 24.0F && level() >= 1) {
         float f = firing / 24.0F, k = (1.0F - f) * (1.0F - f);
         Fx.ringBand(g, m, cam, head, new Vec3(1, 0, 0), new Vec3(0, 1, 0), 1.0F + 9.0F * Fx.ease(f), 0.4F + 1.2F * f, AMBER, WHITE, 0.9F * k, t * 0.05F);
         Fx.ringBand(g, m, cam, new Vec3(0.0, 0.15, 0.0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 2.0F + 16.0F * Fx.ease(f), 0.5F + 1.0F * f, AMBER, WHITE, 0.7F * k, t * 0.04F);
         Fx.flare(g, m, cam, head, 6.0F * (1.0F - f), WHITE, 0.6F * k);
      }
      // coil burst: a white flash on the stack that blew
      float burst = t - (float)be.burstAt();
      if (burst >= 0.0F && burst < 16.0F) {
         float k = 1.0F - burst / 16.0F;
         Vec3 p = new Vec3(COILS[0][0], COILS[0][1] - 0.6F, COILS[0][2]);
         Fx.flare(g, m, cam, p, 7.0F * k, WHITE, 0.8F * k);
         Fx.flare(g, m, cam, p, 3.0F, AMBER, 0.9F * k);
      }
      // boil-over: the pump corners glow a dull pulsing red
      if (be.boilingOver()) {
         float k = 0.5F + 0.5F * Mth.sin(t * 0.25F);
         for (int i = 0; i < 4; i++) {
            Fx.flare(g, m, cam, new Vec3(i < 2 ? -1.7 : 1.7, 1.0, i % 2 == 0 ? -2.67 : 2.67), 1.6F, RED, 0.25F + 0.3F * k);
         }
      }
   }

   private static final float[] GOLD = {1.0F, 0.78F, 0.32F};
   private static final float[] PALE_GOLD = {1.0F, 0.93F, 0.7F};

   /**
    * 2.127: the Rift Spire's pillar as a pillar of sparks (the user's reference): rings of light at the lens, a stream of
    * gold sparks winding up the beam to the sky, and a four-point burst at its tip. sc scales the widths. strength is
    * the state's weight (1 firing, less while held); shot is 0..1 through the firing punch, or -1 outside it.
    */
   public static void sparkPillar(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float strength, float t, float shot, long seed, float sc, float[] beam, float drop) {
      if (level() < 1 || strength <= 0.01F) {
         return;
      }
      Vec3 axis = b.subtract(a);
      double len = axis.length();
      if (len < 0.5) {
         return;
      }
      axis = axis.scale(1.0 / len);
      Vec3 u = axis.cross(new Vec3(0.0, 1.0, 0.0));
      if (u.lengthSqr() < 1.0E-6) {
         u = new Vec3(1.0, 0.0, 0.0);
      }
      u = u.normalize();
      Vec3 v = axis.cross(u).normalize();
      float punch = shot >= 0.0F ? 1.0F - shot : 0.0F;
      // the stream reaches out from the head during the punch, then runs the whole way
      float reach = shot >= 0.0F ? Mth.clamp(shot * 2.5F, 0.0F, 1.0F) : 1.0F;
      // rings at the mouth: two broken rings turning against each other, and a third thrown forward along the beam
      float ra = 0.6F * strength;
      // 2.128: blended into the beam. Everything starts in the beam's own colour at the lens and warms to gold as it
      // climbs, so the pillar reads as one thing and not gold laid over blue
      float[] low = Fx.mix(beam, PALE_GOLD, 0.25F), GOLD = Fx.mix(beam, StartupFx.GOLD, 0.45F), PALE_GOLD = Fx.mix(beam, StartupFx.PALE_GOLD, 0.6F);
      // the fog: long soft streams that start wide around the crown, wind inward and converge on the beam
      // 2.135: more of them, and they reach the ground: each starts out wide at the foot of the machine (drop blocks
      // below the lens), climbs past the tower and closes onto the beam above it
      int streams = level() >= 2 ? 22 : 10;
      float total = drop + (float)len * 0.92F;
      for (int j = 0; j < streams; j++) {
         float h0 = Fx.hash(seed + 77L, j * 2), h1 = Fx.hash(seed + 77L, j * 2 + 1);
         float a0 = j * 6.2832F / streams + h0 * 0.6F, wind = (2.6F + 2.0F * h1) * (j % 2 == 0 ? 1.0F : -0.7F);
         float wide = drop > 0.0F ? 9.0F + 6.0F * h1 : sc * (3.2F + 1.6F * h1);
         Vec3 prev = null;
         int steps = 44;
         for (int q = 0; q <= steps; q++) {
            float s01 = q / (float)steps;
            float along = -drop + total * s01 + (q == 0 ? 0.15F : 0.0F);
            float r = wide * (float)Math.pow(1.0F - s01, 1.8) + 0.06F * sc;
            float ang = a0 + wind * s01 + t * 0.006F * (j % 2 == 0 ? 1.0F : -1.0F) + 0.25F * Mth.sin(s01 * 9.0F + t * 0.03F + j);
            Vec3 p = a.add(axis.scale(along)).add(u.scale(r * Mth.cos(ang))).add(v.scale(r * Mth.sin(ang)));
            if (prev != null) {
               float ends = Mth.clamp(s01 * 14.0F, 0.0F, 1.0F) * Mth.clamp((1.0F - s01) * 6.0F, 0.0F, 1.0F);
               float drift = 0.65F + 0.35F * Mth.sin(s01 * 13.0F - t * 0.09F + j * 2.1F);
               float[] col = Fx.mix(low, StartupFx.PALE_GOLD, s01);
               float w = sc * (0.55F * (1.0F - s01) + 0.1F);
               Fx.seg(g, m, cam, prev, p, w * 2.0F, col, 0.2F * strength * ends * drift);
               Fx.seg(g, m, cam, p, prev, w * 2.0F, col, 0.2F * strength * ends * drift);
               Fx.seg(g, m, cam, prev, p, w * 0.5F, col, 0.45F * strength * ends * drift);
            }
            prev = p;
         }
      }
      Fx.ring(g, m, cam, a, u, v, sc * (0.95F + 0.3F * punch), 0.07F * sc, GOLD, ra, t * 0.04F, 4.6F);
      Fx.ring(g, m, cam, a.add(axis.scale(0.25 * sc)), u, v, sc * (0.6F + 0.2F * punch), 0.05F * sc, PALE_GOLD, ra, -t * 0.07F, 3.8F);
      float thrown = (t * 0.02F) % 1.0F;
      Fx.ring(g, m, cam, a.add(axis.scale(sc * (0.4 + 2.2 * thrown))), u, v, sc * (0.5F + 0.5F * thrown), 0.04F * sc, GOLD, ra * (1.0F - thrown), t * 0.05F, 6.2832F);
      // the sparks
      float longer = (float)Mth.clamp(len / 11.0, 1.0, 3.0);
      int n = (int)((level() >= 2 ? 26 : 12) * longer);
      for (int i = 0; i < n; i++) {
         float h0 = Fx.hash(seed, i * 3), h1 = Fx.hash(seed, i * 3 + 1), h2 = Fx.hash(seed, i * 3 + 2);
         float f = (h0 + t * (0.012F + 0.012F * h1) / longer) % 1.0F;
         if (f > reach) {
            continue;
         }
         float ang = h1 * 6.2832F + f * (3.0F + 4.0F * h2) + t * 0.02F;
         float r = sc * (0.08F + (0.3F + 1.2F * h2) * (1.0F - f) * (1.0F - f));
         Vec3 p = a.add(axis.scale(len * f)).add(u.scale(r * Mth.cos(ang))).add(v.scale(r * Mth.sin(ang)));
         float fade = Mth.clamp(f * 8.0F, 0.0F, 1.0F) * Mth.clamp((1.0F - f) * 8.0F, 0.0F, 1.0F);
         float tw = 0.6F + 0.4F * Mth.sin(t * 0.5F + i * 1.9F);
         float al = strength * fade * tw;
         if (i % 5 == 0) {
            Fx.twinkle(g, m, cam, p, sc * (0.07F + 0.05F * h2), PALE_GOLD, 0.9F * al);
         } else {
            Fx.dot(g, m, cam, p, sc * (0.03F + 0.035F * h1), Fx.mix(low, PALE_GOLD, f), 0.7F * al);
            // a short trail behind each spark
            Fx.seg(g, m, cam, p, p.subtract(axis.scale(sc * (0.25 + 0.3 * h1))), 0.03F * sc, Fx.mix(low, GOLD, f), 0.3F * al);
         }
      }
      // the burst where it lands
      if (reach >= 1.0F) {
         float land = shot >= 0.0F ? Mth.clamp((shot - 0.4F) / 0.6F, 0.0F, 1.0F) : 1.0F;
         float size = shot >= 0.0F ? 0.5F + 1.1F * Mth.sin(land * Mth.PI) + 0.25F * land : 0.3F + 0.04F * Mth.sin(t * 0.2F);
         Fx.twinkle(g, m, cam, b, size * sc, PALE_GOLD, 0.9F * strength);
         Fx.twinkle(g, m, cam, b, size * 0.5F * sc, WHITE, strength);
         if (shot >= 0.0F) {
            Fx.ring(g, m, cam, b, u, v, sc * (0.4F + 2.6F * land), 0.06F * sc, GOLD, 0.8F * strength * (1.0F - land), 0.0F, 6.2832F);
         }
      }
   }

   private static final float[] WISP = {0.8F, 0.94F, 1.0F};

   /** Thin horizontal wisps of light drifting round a coil stack: each is a short arc that fades in, slides and fades out. */
   private static void wisps(VertexConsumer g, Matrix4f m, Vec3 cam, float cx, float cz, float fill, float k, float t, int stack) {
      int n = level() >= 2 ? 6 : 3;
      for (int j = 0; j < n; j++) {
         float seed = stack * 1.7F + j * 0.618F;
         float life = (t * (0.006F + 0.002F * (j % 3)) + seed) % 1.0F;
         float y = 1.1F + 2.0F * ((seed * 3.31F + (float)Math.floor(t * (0.006F + 0.002F * (j % 3)) + seed) * 0.37F) % 1.0F);
         if (y > 1.0F + 2.2F * fill) {
            continue;
         }
         float fade = Mth.sin(life * Mth.PI);
         float dir = j % 2 == 0 ? 1.0F : -1.0F;
         float a0 = seed * 4.0F + dir * life * 2.4F, span = 0.9F + 0.5F * (j % 2), r = 0.6F + 0.06F * (j % 3);
         Vec3 prev = null;
         for (int q = 0; q <= 6; q++) {
            float u = q / 6.0F, ang = a0 + dir * span * u;
            Vec3 p = new Vec3(cx + r * Mth.cos(ang), y, cz + r * Mth.sin(ang));
            if (prev != null) {
               float taper = Mth.sin((u - 1.0F / 12.0F) * Mth.PI);
               Fx.seg(g, m, cam, prev, p, 0.05F, WISP, 0.55F * k * fade * taper);
               Fx.seg(g, m, cam, prev, p, 0.018F, WHITE, 0.5F * k * fade * taper);
            }
            prev = p;
         }
      }
   }

   private static final float[] RED = {1.0F, 0.2F, 0.08F};

   /** A jagged arc from a to b, re-rolled every couple of ticks. */
   private static void arc(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float[] col, float alpha, long seed, float wander) {
      Vec3 prev = a;
      for (int i = 1; i <= 7; i++) {
         Vec3 p = i == 7 ? b : a.lerp(b, i / 7.0F).add((Fx.hash(seed, i) - 0.5) * wander, (Fx.hash(seed, i + 9) - 0.5) * wander, (Fx.hash(seed, i + 18) - 0.5) * wander);
         Fx.seg(g, m, cam, prev, p, 0.2F, col, 0.8F * alpha);
         Fx.seg(g, m, cam, prev, p, 0.06F, WHITE, alpha);
         prev = p;
      }
      Fx.flare(g, m, cam, a, 1.8F, col, 0.7F * alpha);
   }

   /** crystals: the pylon crystal positions this frame (they ride the masts); lens: the lens centre. */
   /** 2.139: how far the Generator's core bay is open (0..1, eased), set before its node tree is drawn. */
   public static float bay;
   /** 2.143: how hard the glass rattles in the run-up to a detonation (0..1). */
   public static float rattle;
   private static final Map<Object, float[]> BAY = new WeakHashMap<>();

   public static float bayNow(RiftProjectorBlockEntity be, float t) {
      float[] st = BAY.computeIfAbsent(be, k -> new float[]{be.bayOpen() ? 1.0F : 0.0F, t});
      float dt = Mth.clamp(t - st[1], 0.0F, 5.0F);
      st[1] = t;
      st[0] = Mth.clamp(st[0] + (be.bayOpen() ? dt : -dt) / 70.0F, 0.0F, 1.0F);
      bayMoving = st[0] > 0.0F && st[0] < 1.0F;
      return st[0];
   }

   private static boolean bayMoving;
   private static final float[] ICE_BLUE = {0.6F, 0.85F, 1.0F};
   private static final float[] DUSK = {0.7F, 0.5F, 1.0F};

   /**
    * 2.139 / 2.143: the core bay's lights, the seated core, the detonation and the dome of the time bubble.
    * The detonation runs in steps: ARMING (rings drawn in to the core), CONTAINMENT FAILING from T-7 (red arcs from the
    * core to the four coil stacks, the glass rattling), IMPLOSION from T-3 (streaks of light pulled in from all round),
    * then the FLASH, a beat with only a white point left, and the SHOCKWAVE.
    */
   public static void core(VertexConsumer g, Matrix4f m, Vec3 cam, RiftProjectorBlockEntity be, float t) {
      Vec3 c = new Vec3(0.0, 6.5, -0.15);
      Vec3 x = new Vec3(1, 0, 0), y = new Vec3(0, 1, 0), z = new Vec3(0, 0, 1);
      if (bay > 0.0F) {
         // the bay working: an amber beacon turning at each end of the tube while the shutters move, a band of light
         // running along it with them, puffs of vapour off the top seam at the start; once open, a soft cradle light
         float[] warn = AMBER;
         if (bayMoving) {
            for (int e = 0; e < 2; e++) {
               Vec3 at = new Vec3(0.0, 7.55, e == 0 ? -1.2 : 0.9);
               float sweep = t * 0.35F + e * Mth.PI;
               Fx.twinkle(g, m, cam, at, 0.16F, warn, 0.9F);
               Fx.seg(g, m, cam, at, at.add(Mth.cos(sweep) * 1.4, 0.0, Mth.sin(sweep) * 1.4), 0.12F, warn, 0.5F);
               Fx.seg(g, m, cam, at, at.add(-Mth.cos(sweep) * 1.4, 0.0, -Mth.sin(sweep) * 1.4), 0.12F, warn, 0.5F);
            }
            float along = -1.1F + 1.95F * ((t * 0.03F) % 1.0F);
            Fx.ring(g, m, cam, new Vec3(0.0, 6.5, along), x, y, 0.92F, 0.04F, PALE_GOLD, 0.7F, 0.0F, 6.2832F);
            if (bay < 0.35F) {
               for (int i = 0; i < 6; i++) {
                  float f = (t * 0.03F + i / 6.0F) % 1.0F;
                  Vec3 p = new Vec3((Fx.hash(i, 3) - 0.5F) * 0.4F, 7.4 + 1.2 * f, -1.0 + 1.8 * Fx.hash(i, 4));
                  Fx.dot(g, m, cam, p, 0.08F + 0.1F * f, WHITE, 0.35F * (1.0F - f));
               }
            }
         }
         if (!be.hasCore()) {
            Fx.ring(g, m, cam, c, x, y, 0.3F, 0.03F, PALE_GOLD, 0.5F * bay, t * 0.02F, 6.2832F);
            Fx.twinkle(g, m, cam, c, 0.08F, PALE_GOLD, 0.6F * bay * (0.7F + 0.3F * Mth.sin(t * 0.15F)));
         }
      }
      // 2.148: each of the two core safeties shows on the machine, and they show differently (the owner's rule).
      //   SAFETY A releases the front collar: a red band lights round the front of the chamber and four latch
      //   flags stand out from it.
      //   SAFETY B charges the firing rails: two red lines run the length of the chamber, one each side, with a
      //   pulse travelling along them toward the core.
      // With both thrown the two join: the pulses quicken and a second band closes the rear.
      if (be.coreSafeA()) {
         Vec3 front = new Vec3(0.0, 6.5, -1.25);
         float a = 0.65F + 0.35F * Mth.sin(t * 0.25F);
         Fx.ring(g, m, cam, front, x, y, 1.02F, 0.09F, RED, 0.85F * a, 0.0F, 6.2832F);
         for (int i = 0; i < 4; i++) {
            float ang = Mth.HALF_PI * i + Mth.PI / 4.0F;
            Vec3 foot = front.add(Mth.cos(ang) * 1.02, Mth.sin(ang) * 1.02, 0.0);
            Fx.seg(g, m, cam, foot, foot.add(Mth.cos(ang) * 0.4, Mth.sin(ang) * 0.4, -0.12), 0.1F, RED, 0.9F);
         }
      }
      if (be.coreSafeB()) {
         float speed = be.coreSafeA() ? 0.09F : 0.035F;
         for (int side = -1; side <= 1; side += 2) {
            Vec3 from = new Vec3(side * 1.05, 6.5, -1.2), to = new Vec3(side * 1.05, 6.5, 0.9);
            Fx.seg(g, m, cam, from, to, 0.06F, RED, 0.55F);
            for (int i = 0; i < 2; i++) {
               float f = (t * speed + i * 0.5F) % 1.0F;
               // the pulses run in from both ends toward the core in the middle
               float zz = i == 0 ? Mth.lerp(f, -1.2F, -0.15F) : Mth.lerp(f, 0.9F, -0.15F);
               Vec3 p = new Vec3(side * 1.05, 6.5, zz);
               Fx.seg(g, m, cam, p.add(0.0, 0.0, -0.14), p.add(0.0, 0.0, 0.14), 0.14F, WHITE, 0.9F * (1.0F - f * 0.5F));
            }
         }
         if (be.coreSafeA()) {
            Fx.ring(g, m, cam, new Vec3(0.0, 6.5, 0.92), x, y, 1.02F, 0.07F, RED, 0.6F + 0.3F * Mth.sin(t * 0.5F), 0.0F, 6.2832F);
         }
      }
      boolean counting = be.detonateAt() != Long.MIN_VALUE;
      float count = counting ? Mth.clamp(1.0F - ((float)be.detonateAt() - t) / 200.0F, 0.0F, 1.0F) : -1.0F;
      if (be.hasCore()) {
         float[] col = count >= 0.0F ? Fx.mix(GOLD, RED, 0.3F + 0.7F * count) : GOLD;
         float beat = count >= 0.0F ? 0.6F + 0.4F * Mth.sin(t * (0.3F + 1.6F * count)) : 0.85F + 0.15F * Mth.sin(t * 0.08F);
         float sp = count >= 0.0F ? 0.08F + 0.5F * count : 0.03F;
         Fx.twinkle(g, m, cam, c, 0.22F + 0.1F * beat, WHITE, 0.95F);
         Fx.twinkle(g, m, cam, c, 0.4F + 0.2F * beat, col, 0.7F * beat);
         Fx.ring(g, m, cam, c, x, y, 0.45F, 0.05F, col, 0.9F * beat, t * sp, 5.2F);
         Fx.ring(g, m, cam, c, y, z, 0.58F, 0.05F, PALE_GOLD, 0.8F * beat, -t * sp * 1.3F, 5.2F);
         Fx.ring(g, m, cam, c, x, z, 0.7F, 0.04F, col, 0.7F * beat, t * sp * 0.7F, 5.2F);
         if (count >= 0.0F) {
            // ARMING: rings of light drawn in to the core, faster and faster
            for (int i = 0; i < 3; i++) {
               float f = (t * (0.02F + 0.06F * count) + i / 3.0F) % 1.0F;
               Fx.ring(g, m, cam, c, x, z, 0.8F + 9.0F * (1.0F - f), 0.08F, col, 0.8F * f, 0.0F, 6.2832F);
            }
            Fx.twinkle(g, m, cam, c, 0.6F + 1.6F * count * beat, RED, 0.6F * count);
            // CONTAINMENT FAILING (T-7 on): the core arcs to the four coil stacks
            if (count > 0.3F) {
               float fail = (count - 0.3F) / 0.7F;
               for (int i = 0; i < 4; i++) {
                  int tick = (int)(t / 3.0F) + i * 7;
                  if (Fx.hash(tick, 11 + i) < 0.25F + 0.6F * fail) {
                     Vec3 top = new Vec3(COILS[i][0], 3.3, COILS[i][2]);
                     Vec3 prev = c;
                     for (int q = 1; q <= 6; q++) {
                        float f = q / 6.0F;
                        Vec3 p = c.lerp(top, f).add((Fx.hash(tick, q * 3 + i) - 0.5F) * 1.2F * Mth.sin(f * Mth.PI), (Fx.hash(tick, q * 3 + 1 + i) - 0.5F) * 1.2F * Mth.sin(f * Mth.PI), (Fx.hash(tick, q * 3 + 2 + i) - 0.5F) * 1.2F * Mth.sin(f * Mth.PI));
                        Fx.seg(g, m, cam, prev, p, 0.09F, RED, 0.8F);
                        Fx.seg(g, m, cam, prev, p, 0.03F, WHITE, 0.9F);
                        prev = p;
                     }
                     Fx.twinkle(g, m, cam, top, 0.35F, RED, 0.8F);
                  }
               }
            }
            // IMPLOSION (T-3 on): light pulled in from every side
            if (count > 0.7F) {
               float pull = (count - 0.7F) / 0.3F;
               int n = level() >= 2 ? 48 : 20;
               for (int i = 0; i < n; i++) {
                  float f = (t * (0.03F + 0.05F * pull) + Fx.hash(i, 21)) % 1.0F;
                  float az = Fx.hash(i, 22) * 6.2832F, el = (Fx.hash(i, 23) - 0.3F) * 1.6F;
                  Vec3 dir = new Vec3(Mth.cos(el) * Mth.cos(az), Mth.sin(el), Mth.cos(el) * Mth.sin(az));
                  double r0 = 22.0 * (1.0 - f) * (1.0 - f) + 0.6, r1 = r0 + 1.5 + 3.0 * (1.0 - f);
                  Fx.seg(g, m, cam, c.add(dir.scale(r1)), c.add(dir.scale(r0)), 0.07F, Fx.mix(PALE_GOLD, WHITE, f), 0.8F * pull * f);
               }
               Fx.ring(g, m, cam, c, x, z, 14.0F * (1.0F - pull) + 1.0F, 0.25F, WHITE, 0.6F * pull, 0.0F, 6.2832F);
            }
         }
      }
      if (be.blastAt() != Long.MIN_VALUE && t < be.blastAt()) {
         // the FLASH, then the beat: everything collapses to a white point that hangs for a moment
         float f = Mth.clamp(1.0F - ((float)be.blastAt() - t) / 30.0F, 0.0F, 1.0F);
         float size = f < 0.2F ? 40.0F * (f / 0.2F) : 40.0F * (float)Math.pow(1.0F - (f - 0.2F) / 0.8F, 3.0) + 0.25F;
         Fx.twinkle(g, m, cam, c, size, WHITE, 1.0F);
         Fx.twinkle(g, m, cam, c, size * 0.6F, PALE_GOLD, 1.0F);
         if (f < 0.4F) {
            Fx.ring(g, m, cam, c, x, z, 30.0F * f / 0.4F, 1.2F, WHITE, 1.0F - f / 0.4F, 0.0F, 6.2832F);
         }
      }
      if (be.bubbleUntil() != Long.MIN_VALUE && t < be.bubbleUntil() && t >= be.bubbleAt()) {
         float age = t - be.bubbleAt(), left = be.bubbleUntil() - t;
         float R = com.riftwalk.machine.TimeBubble.RADIUS;
         int phase = com.riftwalk.machine.TimeBubble.phase((long)age);
         float[] col = phase == 0 ? ICE_BLUE : (phase == 1 ? PALE_GOLD : DUSK);
         float grow = Fx.ease(Mth.clamp(age / 50.0F, 0.0F, 1.0F));
         float a = Mth.clamp(left / 60.0F, 0.0F, 1.0F) * (0.35F + 0.1F * Mth.sin(t * 0.05F));
         float Rn = R * grow;
         // the dome: rings of latitude and arcs of longitude, turning slowly (stopped dead while time is frozen)
         float turn = phase == 0 ? 0.0F : t * (phase == 1 ? 0.01F : 0.002F);
         for (int i = 0; i <= 5; i++) {
            float el = i * 0.27F;
            Fx.ring(g, m, cam, c.add(0.0, Rn * Mth.sin(el), 0.0), x, z, Rn * Mth.cos(el), 0.7F, col, a, turn, 6.2832F);
         }
         for (int i = 0; i < 8; i++) {
            float q = i * 0.7854F + turn;
            Fx.ring(g, m, cam, c, new Vec3(Mth.cos(q), 0, Mth.sin(q)), y, Rn, 0.5F, col, a * 0.7F, 0.0F, 3.1416F);
         }
         if (age < 100.0F) {
            // the SHOCKWAVE: a ground front, a second one a moment behind, a rising column, embers
            float f = age / 80.0F;
            if (f < 1.0F) {
               Fx.ring(g, m, cam, c, x, z, R * Fx.ease(f), 2.5F * (1.0F - f) + 0.5F, WHITE, 0.9F * (1.0F - f), 0.0F, 6.2832F);
               Fx.twinkle(g, m, cam, c, 6.0F * (1.0F - f), WHITE, 1.0F - f);
            }
            float f2 = (age - 12.0F) / 80.0F;
            if (f2 > 0.0F && f2 < 1.0F) {
               Fx.ring(g, m, cam, c.add(0.0, -5.5, 0.0), x, z, R * 0.8F * Fx.ease(f2), 1.5F * (1.0F - f2) + 0.3F, PALE_GOLD, 0.7F * (1.0F - f2), 0.0F, 6.2832F);
               Fx.ring(g, m, cam, c, x, y, R * 0.5F * Fx.ease(f2), 1.0F, DUSK, 0.5F * (1.0F - f2), 0.0F, 3.1416F);
            }
            float col2 = Mth.clamp(age / 40.0F, 0.0F, 1.0F);
            Fx.taper(g, m, cam, c, c.add(0.0, 60.0 * Fx.ease(col2), 0.0), 3.0F * (1.0F - age / 100.0F), 0.0F, WHITE, 0.8F * (1.0F - age / 100.0F));
            int n = level() >= 2 ? 40 : 16;
            for (int i = 0; i < n; i++) {
               float az = Fx.hash(i, 31) * 6.2832F, sp = 0.15F + 0.5F * Fx.hash(i, 32);
               double r = age * sp, hgt = age * (0.1 + 0.3 * Fx.hash(i, 33)) - 0.004 * age * age;
               Fx.dot(g, m, cam, c.add(Mth.cos(az) * r, hgt, Mth.sin(az) * r), 0.12F, i % 2 == 0 ? PALE_GOLD : RED, 0.9F * (1.0F - age / 100.0F));
            }
         }
      }
   }

   private static final float[] SPIRE_GOLD = {1.0F, 0.84F, 0.42F};

   public static void spire(VertexConsumer g, Matrix4f m, Vec3 cam, RiftSpireBlockEntity be, float[][] crystals, Vec3 lens, float t, float partial) {
      float q = be.pylonCharge() * 4.0F;
      if (crystals != null && q > 0.0F) {
         int n = 0;
         for (float[] c : crystals) {
            if (c[3] < 1.5F) {
               continue;
            }
            float a = Mth.clamp(q - n, 0.0F, 1.0F);
            n++;
            if (a > 0.01F) {
               Vec3 p = new Vec3(c[0], c[1], c[2]);
               float k = a * (0.8F + 0.2F * Mth.sin(t * 0.25F + n));
               if (a < 1.0F && level() >= 2) {
                  Fx.ringBand(g, m, cam, p.add(0.0, -9.0 * (1.0F - a) - 0.8, 0.0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.7F, 0.3F, SPIRE_GOLD, WHITE, 0.7F, t * 0.05F);
               }
               Fx.flare(g, m, cam, p, 2.2F, SPIRE_GOLD, 0.4F * k);
               Fx.flare(g, m, cam, p, 0.6F, WHITE, 0.8F * k);
            }
         }
      }
      float al = be.alignment(partial);
      if (al > 0.0F && al < 1.0F) {
         float r = 3.0F * (1.0F - Fx.ease(al));
         float ang = t * 0.35F + al * 9.0F;
         for (int i = 0; i < 2; i++) {
            Vec3 p = lens.add(Math.cos(ang + i * Math.PI) * r, 0.0, Math.sin(ang + i * Math.PI) * r);
            Fx.flare(g, m, cam, p, 1.4F, SPIRE_GOLD, 0.6F);
            Fx.flare(g, m, cam, p, 0.4F, WHITE, 0.9F);
         }
         // the lock: in the last tenth a pilot beam snaps up out of the lens
         if (al > 0.9F) {
            float k = (al - 0.9F) / 0.1F;
            Fx.taper(g, m, cam, lens, lens.add(0.0, 60.0 * k, 0.0), 0.35F, 0.05F, SPIRE_GOLD, 0.8F);
            Fx.flare(g, m, cam, lens, 3.0F * k, WHITE, 0.7F);
         }
      } else if (al >= 1.0F && be.pylonCharge() >= 1.0F && be.readyToStart()) {
         // aligned and ready: a thin steady pilot beam marks the line into the sky
         Fx.flare(g, m, cam, lens, 1.0F, SPIRE_GOLD, 0.25F + 0.08F * Mth.sin(t * 0.1F));
         Fx.taper(g, m, cam, lens, lens.add(0.0, 60.0, 0.0), 0.12F, 0.02F, SPIRE_GOLD, 0.22F + 0.06F * Mth.sin(t * 0.13F));
      }
   }
}
