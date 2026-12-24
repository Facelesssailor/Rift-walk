package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Shared light shapes for the 2.96+ effects, in a block's local space. Every shape faces the camera, given as a
 * point in the same local space, and is drawn into an additive glow buffer: bright along its middle, fading to
 * nothing at its edges, so overlapping strokes build up the way painted light does.
 */
public final class Fx {
   private Fx() {
   }

   /** A line from a to b, width wide. */
   public static void seg(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float width, float[] col, float alpha) {
      if (alpha <= 0.003F || width <= 0.0F) {
         return;
      }
      Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5).subtract(cam));
      if (side.lengthSqr() < 1.0E-10) {
         return;
      }
      side = side.normalize().scale(width * 0.5);
      v(g, m, a.subtract(side), col, 0.0F);
      v(g, m, a, col, alpha);
      v(g, m, b, col, alpha);
      v(g, m, b.subtract(side), col, 0.0F);
      v(g, m, a, col, alpha);
      v(g, m, a.add(side), col, 0.0F);
      v(g, m, b.add(side), col, 0.0F);
      v(g, m, b, col, alpha);
   }

   /** A sharp ray: full width at a, coming to a point at b. */
   public static void spike(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float width, float[] col, float alpha) {
      if (alpha <= 0.003F) {
         return;
      }
      Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5).subtract(cam));
      if (side.lengthSqr() < 1.0E-10) {
         return;
      }
      side = side.normalize().scale(width * 0.5);
      v(g, m, a.subtract(side), col, 0.0F);
      v(g, m, a, col, alpha);
      v(g, m, b, col, alpha * 0.6F);
      v(g, m, b, col, alpha * 0.6F);
      v(g, m, a, col, alpha);
      v(g, m, a.add(side), col, 0.0F);
      v(g, m, b, col, alpha * 0.6F);
      v(g, m, b, col, alpha * 0.6F);
   }

   /** An arc round c in the plane of unit vectors u and v, from angle start through span radians. */
   public static void ring(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float width, float[] col, float alpha, float start, float span) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      int n = Math.max(8, (int)(Math.min(96.0F, 24.0F + r * 4.0F) * span / 6.283F));
      Vec3 prev = null;
      for (int i = 0; i <= n; i++) {
         double ang = start + span * i / n;
         Vec3 p = c.add(u.scale(Math.cos(ang) * r)).add(v.scale(Math.sin(ang) * r));
         if (prev != null) {
            seg(g, m, cam, prev, p, width, col, alpha);
         }
         prev = p;
      }
   }

   /** A soft disc of light facing the camera. */
   public static void flare(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, float r, float[] col, float alpha) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      Vec3[] uv = facing(c, cam);
      int n = 20;
      for (int i = 0; i < n; i++) {
         double a0 = i * Math.PI * 2.0 / n, a1 = (i + 1) * Math.PI * 2.0 / n;
         Vec3 p0 = c.add(uv[0].scale(Math.cos(a0) * r)).add(uv[1].scale(Math.sin(a0) * r));
         Vec3 p1 = c.add(uv[0].scale(Math.cos(a1) * r)).add(uv[1].scale(Math.sin(a1) * r));
         v(g, m, c, col, alpha);
         v(g, m, c, col, alpha);
         v(g, m, p0, col, 0.0F);
         v(g, m, p1, col, 0.0F);
      }
   }

   /** A four-point twinkle: long across, shorter up and down. */
   public static void twinkle(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, float s, float[] col, float alpha) {
      if (alpha <= 0.003F) {
         return;
      }
      Vec3[] uv = facing(c, cam);
      spike(g, m, cam, c, c.add(uv[0].scale(s * 3.0F)), s * 0.35F, col, alpha);
      spike(g, m, cam, c, c.add(uv[0].scale(-s * 3.0F)), s * 0.35F, col, alpha);
      spike(g, m, cam, c, c.add(uv[1].scale(s * 2.2F)), s * 0.35F, col, alpha);
      spike(g, m, cam, c, c.add(uv[1].scale(-s * 2.2F)), s * 0.35F, col, alpha);
   }

   /** A small square of light facing the camera. */
   public static void dot(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, float s, float[] col, float alpha) {
      if (alpha <= 0.003F) {
         return;
      }
      Vec3[] uv = facing(c, cam);
      Vec3 a = uv[0].scale(s), b = uv[1].scale(s);
      v(g, m, c.subtract(a).subtract(b), col, alpha);
      v(g, m, c.subtract(a).add(b), col, alpha);
      v(g, m, c.add(a).add(b), col, alpha);
      v(g, m, c.add(a).subtract(b), col, alpha);
   }

   /** Two unit vectors spanning the plane that faces the camera at c: across (horizontal) and up. */
   public static Vec3[] facing(Vec3 c, Vec3 cam) {
      Vec3 f = c.subtract(cam);
      f = f.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : f.normalize();
      Vec3 u = f.cross(new Vec3(0, 1, 0));
      u = u.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : u.normalize();
      Vec3 v = u.cross(f).normalize();
      return new Vec3[]{u, v};
   }

   /** Blend two colours. */
   public static float[] mix(float[] a, float[] b, float k) {
      k = Mth.clamp(k, 0.0F, 1.0F);
      return new float[]{Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])};
   }

   public static float ease(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return 1.0F - (1.0F - x) * (1.0F - x) * (1.0F - x);
   }

   public static float hash(long seed, int i) {
      long h = seed * 0x9E3779B97F4A7C15L + i * 0xC2B2AE3D27D4EB4FL;
      h ^= h >>> 31;
      h *= 0xBF58476D1CE4E5B9L;
      h ^= h >>> 29;
      return (h >>> 40) / (float)(1L << 24);
   }

   private static void v(VertexConsumer g, Matrix4f m, Vec3 p, float[] col, float alpha) {
      g.addVertex(m, (float)p.x, (float)p.y, (float)p.z).setColor(col[0], col[1], col[2], alpha);
   }

   /**
    * A soft band of light round c in the plane of u and v (2.106): one continuous ribbon, height tall along the
    * axis, brightest on its centre line and fading to nothing at its top and bottom edges, brighter on the side
    * facing the camera, with a slow shimmer of pleats running round it. It replaces the fleck and fluted rings,
    * which were built from separate grains and strokes and so read as rows of dots in game, where there is no blur.
    */
   public static void ringBand(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float height, float[] glow, float[] body, float alpha, float rot) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      Vec3 axis = u.cross(v).normalize();
      int n = Mth.clamp((int)(r * 10.0F), 48, 128);
      float[][] layers = {{2.2F, 0.22F}, {1.0F, 0.7F}, {0.22F, 1.0F}};
      for (int L = 0; L < layers.length; L++) {
         float hh = height * 0.5F * layers[L][0];
         float[] col = L == 0 ? glow : (L == 1 ? body : WHITE_);
         for (int i = 0; i < n; i++) {
            double a0 = i * Math.PI * 2.0 / n, a1 = (i + 1) * Math.PI * 2.0 / n;
            Vec3 r0 = u.scale(Math.cos(a0)).add(v.scale(Math.sin(a0))), r1 = u.scale(Math.cos(a1)).add(v.scale(Math.sin(a1)));
            float k0 = 0.3F + 0.7F * near(c, r0, cam), k1 = 0.3F + 0.7F * near(c, r1, cam);
            k0 *= 0.8F + 0.2F * Mth.sin((float)a0 * 14.0F + rot);
            k1 *= 0.8F + 0.2F * Mth.sin((float)a1 * 14.0F + rot);
            float al0 = layers[L][1] * alpha * k0, al1 = layers[L][1] * alpha * k1;
            Vec3 p0 = c.add(r0.scale(r)), p1 = c.add(r1.scale(r));
            Vec3 up = axis.scale(hh);
            v(g, m, p0.subtract(up), col, 0.0F);
            v(g, m, p0, col, al0);
            v(g, m, p1, col, al1);
            v(g, m, p1.subtract(up), col, 0.0F);
            v(g, m, p0, col, al0);
            v(g, m, p0.add(up), col, 0.0F);
            v(g, m, p1.add(up), col, 0.0F);
            v(g, m, p1, col, al1);
         }
      }
   }

   // ------------------------------------------------------------------ 2.105: the reference beam, at in-game strength

   /** Heat ramps from the reference study, dark ember (0) to white hot (1). */
   public static final float[][] LANCE_RAMP = {{0F, 36, 6, 4}, {0.3F, 235, 40, 16}, {0.55F, 255, 112, 44}, {0.8F, 255, 214, 158}, {1F, 255, 253, 244}};
   public static final float[][] SPIRE_RAMP = {{0F, 30, 18, 60}, {0.3F, 110, 70, 230}, {0.55F, 170, 140, 255}, {0.8F, 215, 205, 255}, {1F, 250, 250, 255}};

   /** A colour from a heat ramp at heat h (0..1), as 0..1 floats. */
   public static float[] heat(float[][] ramp, float h) {
      h = Mth.clamp(h, 0.0F, 1.0F);
      int i = 0;
      while (i < ramp.length - 2 && h > ramp[i + 1][0]) {
         i++;
      }
      float k = (h - ramp[i][0]) / (ramp[i + 1][0] - ramp[i][0]);
      return new float[]{
         Mth.lerp(k, ramp[i][1], ramp[i + 1][1]) / 255.0F, Mth.lerp(k, ramp[i][2], ramp[i + 1][2]) / 255.0F, Mth.lerp(k, ramp[i][3], ramp[i + 1][3]) / 255.0F
      };
   }

   /**
    * The reference beam: a column of light built from five soft bands stacked across it, each brightest on the centre
    * line and fading to nothing at its edges (a wide haze, a glow, a hot edge, a cream body and a white core), with
    * a width that breathes unevenly along its length and, optionally, three fine strands running inside the core.
    * hw is the half width of the cream body in blocks; the haze reaches seven times that. Colours come from a heat
    * ramp. This is the browser study's FX.column at in-game widths: the 2.100 attempt passed full widths where half
    * widths were meant and kept only the thinnest layers, so in game it all but vanished.
    */
   public static void beam(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float hw, float[][] ramp, float alpha, float t, boolean strands) {
      Vec3 d = b.subtract(a);
      double len = d.length();
      if (len < 0.01 || alpha <= 0.003F || hw <= 0.0F) {
         return;
      }
      Vec3 dir = d.scale(1.0 / len);
      Vec3 side = dir.cross(a.add(b).scale(0.5).subtract(cam));
      side = side.lengthSqr() < 1.0E-8 ? new Vec3(1, 0, 0) : side.normalize();
      float[][] layers = {{7.0F, 0.55F, 0.16F}, {3.2F, 0.72F, 0.32F}, {2.0F, 0.72F, 0.55F}, {1.0F, 0.9F, 0.9F}, {0.45F, 1.0F, 1.0F}};
      int n = Mth.clamp((int)(len * 1.5), 8, 64);
      float[] w = new float[n + 1];
      for (int i = 0; i <= n; i++) {
         float s = (float)(len * i / n);
         w[i] = hw * (1.0F + 0.06F * Mth.sin(s * 0.8F - t * 0.45F) + 0.04F * Mth.sin(s * 2.1F + t * 0.65F));
      }
      for (float[] L : layers) {
         float[] col = heat(ramp, L[1]);
         float al = L[2] * alpha;
         for (int i = 0; i < n; i++) {
            Vec3 p0 = a.add(dir.scale(len * i / n)), p1 = a.add(dir.scale(len * (i + 1) / n));
            Vec3 s0 = side.scale(w[i] * L[0]), s1 = side.scale(w[i + 1] * L[0]);
            v(g, m, p0.subtract(s0), col, 0.0F);
            v(g, m, p0, col, al);
            v(g, m, p1, col, al);
            v(g, m, p1.subtract(s1), col, 0.0F);
            v(g, m, p0, col, al);
            v(g, m, p0.add(s0), col, 0.0F);
            v(g, m, p1.add(s1), col, 0.0F);
            v(g, m, p1, col, al);
         }
      }
      if (strands) {
         // up close the core resolves into a few fine parallel lines
         float[] white = heat(ramp, 1.0F);
         for (int k = -1; k <= 1; k++) {
            Vec3 off = side.scale(hw * (0.55F * k + 0.05F * Mth.sin(t * 1.0F + k)));
            seg(g, m, cam, a.add(off), b.add(off), hw * 0.14F, white, 0.55F * alpha);
         }
      }
   }

   // ------------------------------------------------------------------ 2.100: shapes rebuilt from the reference study

   /** A stroke from a to b that tapers from width w0 to w1, facing the camera. */
   public static void taper(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float w0, float w1, float[] col, float alpha) {
      if (alpha <= 0.003F || (w0 <= 0.0F && w1 <= 0.0F)) {
         return;
      }
      Vec3 side = b.subtract(a).cross(a.add(b).scale(0.5).subtract(cam));
      if (side.lengthSqr() < 1.0E-10) {
         return;
      }
      side = side.normalize();
      Vec3 sa = side.scale(w0 * 0.5), sb = side.scale(w1 * 0.5);
      v(g, m, a.subtract(sa), col, 0.0F);
      v(g, m, a, col, alpha);
      v(g, m, b, col, alpha);
      v(g, m, b.subtract(sb), col, 0.0F);
      v(g, m, a, col, alpha);
      v(g, m, a.add(sa), col, 0.0F);
      v(g, m, b.add(sb), col, 0.0F);
      v(g, m, b, col, alpha);
   }

   private static float swell(float f) {
      return (float)Math.pow(Math.sin(Math.PI * Mth.clamp(f, 0.0F, 1.0F)), 0.7);
   }

   /** How much the point of a ring at radial direction rd faces the camera, 0..1. */
   private static float near(Vec3 c, Vec3 rd, Vec3 cam) {
      Vec3 to = cam.subtract(c);
      double l = to.length();
      return l < 1.0E-6 ? 0.5F : (float)(0.5 + 0.5 * rd.dot(to) / l);
   }

   /** Brush-stroke ring: one stroke that swells on the side facing the camera and overshoots its own ends, with a thin stroke crossing behind. */
   public static void ringBrush(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float width, float[] glow, float[] body, float alpha, float start) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      int n = 72;
      float over = 0.55F;
      Vec3 prev = null;
      float pw = 0.0F;
      for (int i = 0; i <= n; i++) {
         float f = (float)i / n;
         double ang = start + f * (Math.PI * 2.0 + over);
         float rr = r * (1.0F + 0.04F * (float)Math.sin(ang * 3.0 + start) + 0.06F * f);
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         Vec3 p = c.add(rd.scale(rr));
         float w = width * (0.12F + 0.88F * (float)Math.pow(near(c, rd, cam), 1.5)) * swell(f);
         if (prev != null) {
            taper(g, m, cam, prev, p, pw * 3.5F + width * 0.4F, w * 3.5F + width * 0.4F, glow, 0.3F * alpha);
            taper(g, m, cam, prev, p, pw, w, body, 0.95F * alpha);
            taper(g, m, cam, prev, p, pw * 0.35F, w * 0.35F, WHITE_, alpha);
         }
         prev = p;
         pw = w;
      }
      prev = null;
      for (int i = 0; i <= 24; i++) {
         float f = i / 24.0F;
         double ang = start + Math.PI * 1.05 + f * 1.6;
         Vec3 p = c.add(u.scale(Math.cos(ang) * r * 1.02)).add(v.scale(Math.sin(ang) * r * 0.98));
         if (prev != null) {
            float w = width * 0.35F * swell(f);
            taper(g, m, cam, prev, p, w, w, body, 0.6F * alpha);
         }
         prev = p;
      }
   }

   /** Fleck ring: grains of light along the ring with small ticks along the axis; bright and dense on the near side, sparse behind. */
   public static void ringFlecks(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float grain, float[] glow, float[] body, float alpha, long seed) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      Vec3 axis = u.cross(v).normalize();
      int n = 130;
      for (int i = 0; i < n; i++) {
         double ang = i * Math.PI * 2.0 / n + (hash(seed, i) - 0.5) * 0.04;
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         float nk = near(c, rd, cam);
         if (hash(seed, 1000 + i) < 0.12F + 0.35F * (1.0F - nk)) {
            continue;
         }
         float rr = r * (0.97F + 0.06F * hash(seed, 2000 + i)), len = 0.02F + 0.05F * hash(seed, 3000 + i);
         Vec3 p0 = c.add(rd.scale(rr));
         Vec3 p1 = c.add(u.scale(Math.cos(ang + len) * rr)).add(v.scale(Math.sin(ang + len) * rr));
         float bright = hash(seed, 4000 + i), al = alpha * (0.3F + 0.7F * nk) * (0.6F + 0.4F * bright);
         seg(g, m, cam, p0, p1, grain * 2.6F, glow, 0.3F * al);
         seg(g, m, cam, p0, p1, grain * (0.6F + 0.8F * nk), bright > 0.8F ? WHITE_ : body, al);
         if (hash(seed, 5000 + i) > 0.55F) {
            seg(g, m, cam, p0, p0.add(axis.scale(grain * (2.0F + 6.0F * hash(seed, 6000 + i) * nk))), grain * 0.6F, body, al);
         }
      }
   }

   /** Fluted band: soft pleats standing along the axis round the ring, far side dimmer, beads of light along the front. */
   public static void ringFluted(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float height, float pleat, float[] glow, float[] body, float alpha, float rot) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      Vec3 axis = u.cross(v).normalize();
      int n = 56;
      for (int i = 0; i < n; i++) {
         double ang = i * Math.PI * 2.0 / n + rot;
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         float k = near(c, rd, cam);
         Vec3 p = c.add(rd.scale(r));
         float h = height * (0.7F + 0.3F * k);
         seg(g, m, cam, p.subtract(axis.scale(h)), p.add(axis.scale(h)), pleat * 2.4F * (0.6F + 0.4F * k), glow, 0.22F * (0.35F + 0.65F * k) * alpha);
         seg(g, m, cam, p.subtract(axis.scale(h * 0.7F)), p.add(axis.scale(h * 0.7F)), pleat * (0.6F + 0.4F * k), mix(glow, body, k), (0.35F + 0.65F * k) * 0.8F * alpha);
      }
      for (int i = 0; i < 44; i++) {
         double ang = i * Math.PI * 2.0 / 44.0 + rot * 1.3;
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         if (near(c, rd, cam) < 0.55F) {
            continue;
         }
         Vec3 p = c.add(rd.scale(r * 0.93F));
         float s = pleat * (0.25F + 0.35F * hash((long)(rot * 100), i));
         flare(g, m, cam, p, s * 2.5F, glow, 0.4F * alpha);
         flare(g, m, cam, p, s, WHITE_, 0.9F * alpha);
      }
   }

   /** Blade crown: soft blades of light thrown outward round the beam, smeared as if moving, with fine needles spraying from the middle. */
   public static void ringCrown(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float blade, float[] glow, float[] body, float alpha, long seed) {
      if (alpha <= 0.003F || r <= 0.0F) {
         return;
      }
      int n = 34;
      for (int i = 0; i < n; i++) {
         double ang = i * Math.PI * 2.0 / n + (hash(seed, i) - 0.5) * 0.12;
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         float k = near(c, rd, cam), len = r * (0.45F + 0.5F * hash(seed, 100 + i));
         Vec3 a = c.add(rd.scale(r * 0.75F));
         for (int s = 0; s < 3; s++) {
            Vec3 a2 = a.add(rd.scale(len * 0.08F * s));
            spike(g, m, cam, a2, a2.add(rd.scale(len)), blade * (0.6F + 0.4F * k) * (1.0F - 0.2F * s), s == 0 ? body : glow, (0.35F + 0.5F * k) * alpha * (1.0F - 0.25F * s));
         }
      }
      for (int i = 0; i < 26; i++) {
         double ang = hash(seed, 300 + i) * Math.PI * 2.0;
         Vec3 rd = u.scale(Math.cos(ang)).add(v.scale(Math.sin(ang)));
         spike(g, m, cam, c.add(rd.scale(r * 0.1F)), c.add(rd.scale(r * (0.2F + 0.7F * hash(seed, 400 + i)))), blade * 0.2F, WHITE_, 0.8F * alpha);
      }
   }

   /** The star: a fused knot of short rays in a large halo, a second orb on its axis, and chains of light beads running out. */
   public static void star(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 p, float s, float[] glow, float alpha, Vec3 axis, float t, boolean chains) {
      if (alpha <= 0.003F || s <= 0.0F) {
         return;
      }
      Vec3[] f = facing(p, cam);
      flare(g, m, cam, p, s * 6.0F, glow, 0.3F * alpha);
      flare(g, m, cam, p, s * 1.8F, mix(glow, WHITE_, 0.7F), 0.9F * alpha);
      for (int i = 0; i < 8; i++) {
         double a = i * Math.PI / 4.0 + 0.12 * Math.sin(t * 0.1 + i);
         Vec3 rd = f[0].scale(Math.cos(a)).add(f[1].scale(Math.sin(a)));
         spike(g, m, cam, p, p.add(rd.scale(s * (4.5F + 2.0F * hash(7, i)) * (i % 2 == 1 ? 0.6F : 1.0F))), s * 0.7F, WHITE_, 0.95F * alpha);
         spike(g, m, cam, p, p.add(rd.scale(s * (6.0F + 2.0F * hash(7, i)) * (i % 2 == 1 ? 0.6F : 1.0F))), s * 2.0F, glow, 0.35F * alpha);
      }
      for (int i = 0; i < 16; i++) {
         double a = hash(11, i) * Math.PI * 2.0;
         Vec3 rd = f[0].scale(Math.cos(a)).add(f[1].scale(Math.sin(a)));
         spike(g, m, cam, p, p.add(rd.scale(s * (2.0F + 2.6F * hash(13, i)))), s * 0.3F, WHITE_, 0.7F * alpha);
      }
      flare(g, m, cam, p, s * 1.1F, WHITE_, alpha);
      // 2.105: no second orb and no bead chains. In game they read as a blob and rows of polka dots; the axis and
      // chains arguments are kept so callers stay unchanged.
   }

   /** A comet: the star's knot at the head and a long tapering tail with sparkle along it. tail points from the head back along the path. */
   public static void comet(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 head, Vec3 tail, float len, float s, float[] glow, float alpha, float t) {
      if (alpha <= 0.003F) {
         return;
      }
      Vec3 dir = tail.normalize();
      Vec3 prev = head;
      for (int i = 1; i <= 24; i++) {
         float f = i / 24.0F, f0 = (i - 1) / 24.0F;
         Vec3 p = head.add(dir.scale(len * f));
         taper(g, m, cam, prev, p, s * 4.0F * (1.0F - f0), s * 4.0F * (1.0F - f), glow, 0.45F * alpha);
         taper(g, m, cam, prev, p, s * 0.9F * (float)Math.pow(1.0F - f0, 1.5), s * 0.9F * (float)Math.pow(1.0F - f, 1.5), WHITE_, alpha);
         prev = p;
      }
      Vec3[] fc = facing(head, cam);
      for (int i = 0; i < 18; i++) {
         float f = hash(17, i) * 0.9F;
         Vec3 p = head.add(dir.scale(len * f)).add(fc[0].scale((hash(19, i) - 0.5F) * s * 2.0F));
         twinkle(g, m, cam, p, s * (0.15F + 0.3F * hash(23, i)), WHITE_, alpha * Math.max(0.0F, Mth.sin(t * 0.7F + i)));
      }
      flare(g, m, cam, head, s * 14.0F, glow, 0.5F * alpha);
      star(g, m, cam, head, s, glow, alpha, dir.scale(-1.0), t, false);
   }

   /**
    * Smoke-light ribbons: broad bands with a soft body and one bright edge, sweeping round an upright axis and rising.
    * centre is the foot of the swirl; radius, rise and width are in blocks.
    */
   /** Ribbons round an upright axis (rising). */
   public static void ribbons(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 centre, float radius, float rise, float width, int count, float[] glow, float[] edge, float alpha, float t, long seed) {
      ribbons(g, m, cam, centre, radius, rise, width, count, glow, edge, alpha, t, seed, new Vec3(0, 1, 0));
   }

   /** 0.3.7.20: ribbons spiralling round any axis: they wind round it and travel along it (the Generator's lie along its beam). */
   public static void ribbons(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 centre, float radius, float rise, float width, int count, float[] glow, float[] edge, float alpha, float t, long seed, Vec3 axis) {
      Vec3 ru = axis.cross(Math.abs(axis.y) > 0.9 ? new Vec3(0, 0, 1) : new Vec3(0, 1, 0)).normalize();
      Vec3 rv = ru.cross(axis).normalize();
      if (alpha <= 0.003F) {
         return;
      }
      for (int i = 0; i < count; i++) {
         float r0 = radius * (0.6F + 0.6F * hash(seed, i)), ph = hash(seed, 100 + i) * 6.283F;
         float spin = (hash(seed, 200 + i) < 0.5F ? -1.0F : 1.0F) * (0.6F + 0.6F * hash(seed, 300 + i));
         float rs = rise * (0.5F + hash(seed, 400 + i)), w = width * (0.5F + 0.7F * hash(seed, 500 + i));
         float span = 3.6F + 3.0F * hash(seed, 600 + i);
         float life = (t * (0.015F + 0.0125F * hash(seed, 700 + i)) + hash(seed, 800 + i)) % 1.0F;
         float al = alpha * Mth.sin((float)Math.PI * life) * (0.6F + 0.4F * hash(seed, 900 + i));
         if (al <= 0.01F) {
            continue;
         }
         Vec3 prev = null, prevEdge = null;
         float pw = 0.0F;
         for (int j = 0; j <= 32; j++) {
            float f = j / 32.0F;
            double ang = ph + spin * (t * 0.04F + f * span);
            float rr = r0 * (0.55F + 0.75F * f), up = rs * (f * 0.8F + life * 0.7F);
            Vec3 out = ru.scale(Math.cos(ang)).add(rv.scale(Math.sin(ang)));
            Vec3 p = centre.add(out.scale(rr)).add(axis.scale(up));
            float ww = w * swell(f);
            Vec3 pe = p.add(out.scale(ww * 0.45F)).add(axis.scale(ww * 0.2F));
            if (prev != null) {
               taper(g, m, cam, prev, p, pw, ww, glow, 0.28F * al);
               taper(g, m, cam, prevEdge, pe, pw * 0.12F + 0.02F, ww * 0.12F + 0.02F, edge, 0.9F * al);
            }
            prev = p;
            prevEdge = pe;
            pw = ww;
         }
      }
   }

   /** The rune star chart, complete. */
   public static void starChart(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float R, java.util.List<String> runes, float[] glow, float[] ink, float alpha, float t) {
      starChart(g, m, cam, c, u, v, R, runes, glow, ink, alpha, t, 1.0F);
   }

   private static float stage(float build, float from, float to) {
      return Mth.clamp((build - from) / (to - from), 0.0F, 1.0F);
   }

   /**
    * The rune star chart: double ring with an inscription between, degree ticks, spokes, node circles, crossing arcs and
    * a constellation. 2.134: build (0..1) draws it piece by piece, the way it would be inscribed: the outer ring sweeps
    * round, the inner rings follow, the degree ticks count round, the runes come up, the spokes reach out to their
    * nodes, and the arcs and constellation come last.
    */
   public static void starChart(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float R, java.util.List<String> runes, float[] glow, float[] ink, float alpha, float t, float build) {
      if (alpha <= 0.003F || R <= 0.0F || build <= 0.0F) {
         return;
      }
      float line = Math.max(0.025F, R * 0.012F);
      float sOuter = ease(stage(build, 0.0F, 0.22F)), sInner = ease(stage(build, 0.12F, 0.38F)), sTicks = stage(build, 0.25F, 0.55F);
      float sRunes = ease(stage(build, 0.4F, 0.65F)), sSpokes = ease(stage(build, 0.55F, 0.82F)), sLast = ease(stage(build, 0.75F, 1.0F));
      float full = 6.283F;
      ring(g, m, cam, c, u, v, R, line * 6.0F, glow, 0.22F * alpha, 0.0F, full * sOuter);
      ring(g, m, cam, c, u, v, R * 0.62F, line * 5.0F, glow, 0.2F * alpha, 0.0F, full * sInner);
      ring(g, m, cam, c, u, v, R, line * 1.4F, ink, 0.95F * alpha, 0.0F, full * sOuter);
      ring(g, m, cam, c, u, v, R * 0.86F, line, ink, 0.85F * alpha, full * (1.0F - sOuter), full * sOuter);
      if (sOuter < 1.0F && sOuter > 0.0F) {
         // the point of light doing the drawing
         double q0 = full * sOuter;
         Vec3 pen = c.add(u.scale(Math.cos(q0) * R)).add(v.scale(Math.sin(q0) * R));
         twinkle(g, m, cam, pen, R * 0.03F, WHITE_, alpha);
      }
      if (sRunes > 0.0F) {
         runeBand(g, m, cam, c, u, v, R * 0.885F, R * 0.095F, runes, ink, alpha * sRunes, t * 0.006F, line);
      }
      int ticks = (int)(120 * sTicks);
      for (int i = 0; i < ticks; i++) {
         double q = i * Math.PI * 2.0 / 120.0 - t * 0.003;
         float L = i % 10 == 0 ? 0.07F : (i % 5 == 0 ? 0.045F : 0.025F);
         Vec3 rd = u.scale(Math.cos(q)).add(v.scale(Math.sin(q)));
         seg(g, m, cam, c.add(rd.scale(R * 0.84F)), c.add(rd.scale(R * (0.84F - L))), i % 10 == 0 ? line * 1.2F : line * 0.7F, ink, alpha * (0.4F + 0.5F * near(c, rd, cam)));
      }
      ring(g, m, cam, c, u, v, R * 0.62F, line * 1.1F, ink, 0.9F * alpha, 0.0F, full * sInner);
      ring(g, m, cam, c, u, v, R * 0.3F, line * 0.9F, ink, 0.8F * alpha, full * (1.0F - sInner), full * sInner);
      if (sSpokes > 0.0F) {
         for (int i = 0; i < 12; i++) {
            double q = i * Math.PI * 2.0 / 12.0 + t * 0.0025;
            Vec3 rd = u.scale(Math.cos(q)).add(v.scale(Math.sin(q)));
            float sp = Mth.clamp(sSpokes * 12.0F - i * 0.6F, 0.0F, 1.0F);
            if (sp <= 0.0F) {
               continue;
            }
            seg(g, m, cam, c.add(rd.scale(R * 0.3F)), c.add(rd.scale(R * (0.3F + 0.47F * sp))), line * 0.7F, ink, 0.6F * alpha);
            if (i % 3 == 0 && sp >= 1.0F) {
               ring(g, m, cam, c.add(rd.scale(R * 0.62F)), u, v, R * 0.07F, line * 0.9F, ink, 0.9F * alpha, 0.0F, 6.283F);
            }
         }
      }
      if (sLast <= 0.0F) {
         return;
      }
      float[][] arcs = {{0.25F, 0.1F, 0.55F, 0.4F, 2.4F}, {-0.2F, 0.22F, 0.5F, 3.4F, 2.2F}, {0.05F, -0.28F, 0.45F, 5.0F, 2.0F}};
      for (float[] a : arcs) {
         ring(g, m, cam, c.add(u.scale(a[0] * R)).add(v.scale(a[1] * R)), u, v, a[2] * R, line * 0.7F, ink, 0.5F * alpha, a[3] + t * 0.0015F, a[4] * sLast);
      }
      float[][] stars = {{-0.12F, -0.18F}, {0.05F, -0.1F}, {0.16F, 0.04F}, {0.06F, 0.17F}, {-0.1F, 0.12F}, {-0.2F, 0.0F}};
      double q = t * 0.0025;
      Vec3 first = null, prev = null;
      for (float[] sp : stars) {
         double cu = sp[0] * Math.cos(q) - sp[1] * Math.sin(q), cv = sp[0] * Math.sin(q) + sp[1] * Math.cos(q);
         Vec3 p = c.add(u.scale(cu * R)).add(v.scale(cv * R));
         if (prev != null) {
            seg(g, m, cam, prev, p, line * 0.6F, ink, 0.6F * alpha * sLast);
         } else {
            first = p;
         }
         twinkle(g, m, cam, p, R * 0.02F, glow, 0.8F * alpha * sLast);
         twinkle(g, m, cam, p, R * 0.012F, WHITE_, alpha * sLast);
         prev = p;
      }
      seg(g, m, cam, prev, first, line * 0.6F, ink, 0.6F * alpha * sLast);
   }

   /** Runes standing on a circle: baseline at radius r, h tall (outward), turned by rot radians. */
   public static void runeBand(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 c, Vec3 u, Vec3 v, float r, float h, java.util.List<String> keys, float[] col, float alpha, float rot, float line) {
      float total = 0.0F;
      for (String k : keys) {
         total += Runes.advance(k);
      }
      if (total <= 0.0F) {
         return;
      }
      int repeat = Math.max(1, (int)Math.floor(6.283F * r / (total * h)));
      float scale = 6.283F * r / (total * h * repeat);
      float s = 0.0F;
      for (int rep = 0; rep < repeat; rep++) {
         for (String k : keys) {
            float w = Runes.advance(k) * h * scale;
            float ang0 = rot + s / r;
            Vec3 mid = u.scale(Math.cos(ang0 + w * 0.4F / r)).add(v.scale(Math.sin(ang0 + w * 0.4F / r)));
            float al = alpha * (0.35F + 0.65F * near(c, mid, cam));
            if (k.equals(".") || k.equals(":")) {
               float[] ys = k.equals(".") ? new float[]{0.5F} : new float[]{0.3F, 0.7F};
               for (float yv : ys) {
                  flare(g, m, cam, runePoint(c, u, v, ang0, 0.15F, yv, r, h, scale), line * 1.6F, col, al);
               }
            } else {
               float[][][] glyph = Runes.GLYPHS.get(k);
               if (glyph != null) {
                  for (float[][] stroke : glyph) {
                     for (int i = 1; i < stroke.length; i++) {
                        seg(g, m, cam, runePoint(c, u, v, ang0, stroke[i - 1][0], stroke[i - 1][1], r, h, scale),
                           runePoint(c, u, v, ang0, stroke[i][0], stroke[i][1], r, h, scale), line * 1.3F, col, al);
                     }
                  }
               }
            }
            s += w;
         }
      }
   }

   private static Vec3 runePoint(Vec3 c, Vec3 u, Vec3 v, float ang0, float bx, float by, float r, float h, float scale) {
      double ang = ang0 + bx * h * scale / r;
      float rr = r + h * (1.0F - by);
      return c.add(u.scale(Math.cos(ang) * rr)).add(v.scale(Math.sin(ang) * rr));
   }

   /** A soft column of light: wide haze, cream body, white core and a few fine strands along it. */
   public static void column(VertexConsumer g, Matrix4f m, Vec3 cam, Vec3 a, Vec3 b, float width, float[] haze, float[] body, float alpha, float t) {
      if (alpha <= 0.003F) {
         return;
      }
      seg(g, m, cam, a, b, width * 7.0F, haze, 0.1F * alpha);
      seg(g, m, cam, a, b, width * 3.0F, haze, 0.22F * alpha);
      seg(g, m, cam, a, b, width * 1.6F, body, 0.6F * alpha);
      seg(g, m, cam, a, b, width * 0.8F, mix(body, WHITE_, 0.6F), 0.9F * alpha);
      seg(g, m, cam, a, b, width * 0.35F, WHITE_, alpha);
      Vec3 d = b.subtract(a);
      Vec3 side = d.cross(a.add(b).scale(0.5).subtract(cam));
      if (side.lengthSqr() > 1.0E-10) {
         side = side.normalize();
         for (int k = -1; k <= 1; k++) {
            Vec3 off = side.scale(k * width * 0.28F + Math.sin(t * 1.0F + k) * width * 0.03F);
            seg(g, m, cam, a.add(off), b.add(off), width * 0.08F, WHITE_, 0.55F * alpha);
         }
      }
   }

   private static final float[] WHITE_ = {1.0F, 1.0F, 1.0F};
}
