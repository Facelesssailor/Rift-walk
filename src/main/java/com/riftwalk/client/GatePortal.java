package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 2.163: what stands in the Rift Gate's opening (docs/references/rift_gate_revamp_sheet.md section 5). Four looks in
 * one, each driven by a number the renderer hands in (the open clip's curves and the gate's own eased values), so
 * nothing here is switched:
 *   the beams from the eight emitter tips and the spark where they meet (strokes and wisps, no ball of light);
 *   the seam struck from the spark, torn open into a ragged tear whose edge burns gold and sheds embers while it
 *   moves; the dark inside it is a translucent black fill, not a hole;
 *   the tunnel inside the dark: rings and streaks running away and turning. It is drawn IN the gate's plane, each
 *   line put where the eye would see it if it lay that deep behind the plane (so it shifts against the opening as
 *   the eye moves) and cut off at the opening's edge. Nothing is drawn behind the gate;
 *   the liquid sheet flooding out from the middle over the tunnel, with slow highlights that move with the eye,
 *   rings where something crosses, and one soft swell out of both faces as it comes;
 *   the veins (WardPylonRenderer.veilAt: ridged noise, bent by a second) wandering across the sheet, flaring near
 *   a crossing and with strain, orange in a warning.
 * One grid is laid over what is open at the moment (its columns run from the tear's left edge to its right, its rows
 * from the sill to the top), so the ragged edge is the grid's own edge: 40 x 40 at machineEffects 2, 28 x 28 at 1.
 * The same grid carries the dark fill (LateGlow.fill), and the film, highlights and veins together (LateGlow.plain,
 * no bloom); lines go to LateGlow.glow. The maths is ported number for number to a numpy preview
 * (docs/rift_gate_build_notes.md section 10 says where and what was looked at).
 */
public final class GatePortal {
   private static final float[] VIOLET = {0.62F, 0.36F, 1.0F}, PALE = {0.84F, 0.72F, 1.0F}, WHITE = {1.0F, 1.0F, 1.0F}, GOLD = {1.0F, 0.84F, 0.36F},
      ORANGE = {1.0F, 0.56F, 0.16F}, HOT = {1.0F, 0.93F, 0.72F};
   /** Half the seam's width; how ragged the tear's edge is; how far its two ends lag behind its middle; how ragged a break's front is. */
   private static final float SEAM_W = 0.035F, JAG = 0.55F, ENDS = 0.35F, JCUT = 0.35F;
   /** The veins: the scale of WardPylonRenderer.veilAt's pattern on the sheet, and how bright its dark regions stay. */
   private static final double VSCALE = 2.4, VFLOOR = 0.6;
   /** The tunnel: its radius where it has rounded out, and how many places round the opening its mouth is measured at. */
   private static final float RC = 3.3F;
   private static final int NR = 64;
   private static final int MAX = 41;

   private GatePortal() {
   }

   /**
    * The opening: its right-hand edge from the sill up, closed on the centre line ({across, up} points); the height
    * of its middle; and where the membrane's edge is pulled in to an emitter tip in its hold pose (each {where along
    * that edge, how far in}), on the two sides, the top and the bottom.
    */
   public record Shape(float[][] edge, float sill, float top, float yc, float[][] sideR, float[][] sideL, float[][] topD, float[][] botD, float[] rout) {
      /** Half the bare opening's width at this height. */
      public float w0(float y) {
         for (int i = 1; i < this.edge.length; i++) {
            if (y <= this.edge[i][1] && this.edge[i][1] > this.edge[i - 1][1]) {
               return Mth.lerp((y - this.edge[i - 1][1]) / (this.edge[i][1] - this.edge[i - 1][1]), this.edge[i - 1][0], this.edge[i][0]);
            }
         }
         return 0.0F;
      }

      float wside(float y, boolean right) {
         return this.wside(y, right, 1.0F);
      }

      /** dent: how far the edge is still pulled in to the emitter tips, 1 while the tear opens, 0 once the sheet has filled it (2.163, owner: no ripples on the edge once open). */
      float wside(float y, boolean right, float dent) {
         float w = this.w0(y);
         for (float[] d : right ? this.sideR : this.sideL) {
            w -= dent * d[1] * bump((y - d[0]) / 0.6F);
         }
         return w;
      }

      float ybot(float x) {
         return this.ybot(x, 1.0F);
      }

      float ybot(float x, float dent) {
         float y = this.sill;
         for (float[] d : this.botD) {
            y += dent * d[1] * bump((x - d[0]) / 0.6F);
         }
         return y;
      }

      float ytop(float x) {
         return this.ytop(x, 1.0F);
      }

      float ytop(float x, float dent) {
         float y = this.top;
         for (float[] d : this.topD) {
            y -= dent * d[1] * bump((x - d[0]) / 0.6F);
         }
         return y;
      }

      /** How far the bare opening's edge is from its middle in this direction. */
      float radius(float th) {
         float f = th / Mth.TWO_PI;
         f = (f - Mth.floor(f)) * NR;
         int i = Mth.floor(f) % NR;
         return Mth.lerp(f - Mth.floor(f), this.rout[i], this.rout[(i + 1) % NR]);
      }
   }

   /** hold: the emitter tips in their hold pose ({x, y, ...} in model space), or null. */
   public static Shape shape(float[][] edge, float yc, float[][] hold) {
      float sill = edge[0][1], top = edge[edge.length - 1][1];
      java.util.List<float[]> sr = new java.util.ArrayList<>(), sl = new java.util.ArrayList<>(), td = new java.util.ArrayList<>(), bd = new java.util.ArrayList<>();
      Shape bare = new Shape(edge, sill, top, yc, new float[0][], new float[0][], new float[0][], new float[0][], new float[NR]);
      if (hold != null) {
         float flat = edge.length >= 2 ? edge[edge.length - 2][0] + 0.2F : 0.0F;
         for (float[] t : hold) {
            if (t == null || t.length < 2 || t[1] <= sill + 0.05F) {
               continue;         // a tip lying in the deck holds nothing up: the sheet stands on the sill there
            }
            float dSide = bare.w0(t[1]) - Math.abs(t[0]), dTop = top - t[1], dBot = t[1] - sill;
            if (Math.abs(t[0]) <= flat && dTop <= dSide && dTop <= dBot) {
               td.add(new float[]{t[0], Mth.clamp(dTop, 0.0F, 1.2F)});
            } else if (dBot <= dSide && dBot <= dTop) {
               bd.add(new float[]{t[0], Mth.clamp(dBot, 0.0F, 1.2F)});
            } else {
               (t[0] >= 0.0F ? sr : sl).add(new float[]{t[1], Mth.clamp(dSide, 0.0F, 1.2F)});
            }
         }
      }
      float[] rout = new float[NR];
      for (int k = 0; k < NR; k++) {
         float th = Mth.TWO_PI * k / NR, lo = 0.0F, hi = 8.0F;
         for (int it = 0; it < 24; it++) {
            float mid = 0.5F * (lo + hi), x = mid * Mth.cos(th), y = yc + mid * Mth.sin(th);
            if (y >= sill && y <= top && Math.abs(x) <= bare.w0(y)) {
               lo = mid;
            } else {
               hi = mid;
            }
         }
         rout[k] = lo;
      }
      return new Shape(edge, sill, top, yc, sr.toArray(new float[0][]), sl.toArray(new float[0][]), td.toArray(new float[0][]), bd.toArray(new float[0][]), rout);
   }

   /** Everything the portal is drawn from, as of this frame. */
   public static final class Look {
      /** The open clip's curves (each 0..1), and whether the beams are on their way out to the middle (or fading after it). */
      public float charge, beam, spark, zip, rip, flood, billow, depth, veins;
      public boolean beamRising;
      /** The gate's own eased values: the warning's lobes, how much of the sheet a break has left (1 = whole), the strain, and how fast the edge is moving (0..1). */
      public float lobes, cut = 1.0F, strain, move;
      public float time;
      /** The eye, in the gate's model space. */
      public Vec3 cam = Vec3.ZERO;
      /** The emitter tips as posed now (model space), null where the model has none. */
      public float[][] tips;
      /** The last crossings: ticks ago (negative: none), and where on the sheet. */
      public final float[] rippleAge = {-1.0F, -1.0F, -1.0F, -1.0F}, rippleX = new float[4], rippleY = new float[4];
      public int level = 2;
      /** Where the gate stands (the veins are taken in the world's own space) and a number of its own (so two gates do not tear alike). */
      public double wx, wy, wz;
      public long seed;
   }

   private static float smooth(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   private static float bump(float s) {
      return Math.abs(s) < 1.0F ? Mth.square(1.0F - s * s) : 0.0F;
   }

   /** Value noise along a line, 0..1: the same for the same place every frame. */
   private static float vn(float x, long seed) {
      int f = Mth.floor(x);
      float k = x - f;
      return Mth.lerp(k * k * (3.0F - 2.0F * k), Fx.hash(seed, f), Fx.hash(seed, f + 1));
   }

   // one gate is drawn at a time, on the render thread: the grid's numbers are kept between calls rather than made anew each frame
   private static float DENT = 1.0F;
   private static final float[] YHAT = new float[MAX], ZMASK = new float[MAX], HWR = new float[MAX], HWL = new float[MAX];
   private static final float[] PX = new float[MAX * MAX], PY = new float[MAX * MAX], FILL = new float[MAX * MAX], CR = new float[MAX * MAX], CG = new float[MAX * MAX],
      CB = new float[MAX * MAX], CA = new float[MAX * MAX], FV = new float[MAX * MAX], HL = new float[MAX * MAX], RHO = new float[MAX * MAX];
   private static final float[] SX = new float[64], SY = new float[64], SA = new float[64], SW = new float[64], NX = new float[64], NY = new float[64];

   /** Is this point of the plane inside what is open now, 0 (outside) to 1 (well inside)? For cutting the tunnel's lines and the rings off at the edge. */
   private static float inside(Shape sh, float cut, int rows, float qx, float qy) {
      float fv = Mth.clamp((qy - sh.sill()) / Math.max(1.0E-3F, (sh.top() - sh.sill()) * cut), 0.0F, 1.0F) * rows;
      int j0 = Math.min(Mth.floor(fv), rows - 1);
      float k = fv - j0;
      float wr = Mth.lerp(k, HWR[j0], HWR[j0 + 1]), wl = Mth.lerp(k, HWL[j0], HWL[j0 + 1]);
      float d = Math.min(Math.min(wr - qx, qx + wl), Math.min(qy - sh.ybot(qx, DENT), sh.sill() + (sh.ytop(qx, DENT) - sh.sill()) * cut - qy));
      // 2.163: things on the sheet (the crossing rings) fade out over the last block before the edge, once it has settled
      return Mth.clamp(d / Mth.lerp(1.0F - DENT, 0.12F, 1.0F), 0.0F, 1.0F);
   }

   /** A line lying in the gate's plane, its brightness and width given point by point: bright along its middle, nothing at its edges. */
   private static void strip(VertexConsumer g, Matrix4f m, int n, float[] col) {
      for (int i = 0; i < n; i++) {
         int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
         float tx = SX[b] - SX[a], ty = SY[b] - SY[a], len = Math.max(1.0E-6F, Mth.sqrt(tx * tx + ty * ty));
         NX[i] = -ty / len;
         NY[i] = tx / len;
      }
      for (int i = 0; i < n - 1; i++) {
         if (SA[i] <= 0.004F && SA[i + 1] <= 0.004F) {
            continue;
         }
         float ox0 = NX[i] * SW[i] * 0.5F, oy0 = NY[i] * SW[i] * 0.5F, ox1 = NX[i + 1] * SW[i + 1] * 0.5F, oy1 = NY[i + 1] * SW[i + 1] * 0.5F;
         float a0 = Mth.clamp(SA[i], 0.0F, 1.0F), a1 = Mth.clamp(SA[i + 1], 0.0F, 1.0F);
         g.addVertex(m, SX[i] - ox0, SY[i] - oy0, 0.0F).setColor(col[0], col[1], col[2], 0.0F);
         g.addVertex(m, SX[i], SY[i], 0.0F).setColor(col[0], col[1], col[2], a0);
         g.addVertex(m, SX[i + 1], SY[i + 1], 0.0F).setColor(col[0], col[1], col[2], a1);
         g.addVertex(m, SX[i + 1] - ox1, SY[i + 1] - oy1, 0.0F).setColor(col[0], col[1], col[2], 0.0F);
         g.addVertex(m, SX[i], SY[i], 0.0F).setColor(col[0], col[1], col[2], a0);
         g.addVertex(m, SX[i] + ox0, SY[i] + oy0, 0.0F).setColor(col[0], col[1], col[2], 0.0F);
         g.addVertex(m, SX[i + 1] + ox1, SY[i + 1] + oy1, 0.0F).setColor(col[0], col[1], col[2], 0.0F);
         g.addVertex(m, SX[i + 1], SY[i + 1], 0.0F).setColor(col[0], col[1], col[2], a1);
      }
   }

   /** Where the tunnel's middle line has wandered to at this depth: it bends away, slowly, and the bend itself turns. */
   private static float axisX(float d, float t) {
      return Mth.cos(0.0041F * t + 0.6F) * Mth.square(d / 16.0F) * 3.6F;
   }

   private static float axisY(float d, float t) {
      return 0.6F * Mth.sin(0.0033F * t) * Mth.square(d / 16.0F) * 3.6F;
   }

   private static float narrow(float d) {
      return 1.0F / (1.0F + d / 9.0F);
   }

   public static void draw(Shape sh, Look p, Matrix4f m) {
      if (p.zip <= 0.001F && p.spark <= 0.001F && p.beam <= 0.001F && p.charge <= 0.001F) {
         return;
      }
      VertexConsumer glow = LateGlow.overGlow();      // (review 2.163 C2) after the dark fill
      float t = p.time, k = Mth.clamp(p.lobes, 0.0F, 1.0F), cut = Mth.clamp(p.cut, 0.0F, 1.0F);
      float sill = sh.sill(), top = sh.top(), yc = sh.yc();
      Vec3 cam = p.cam;
      float camX = (float)cam.x, camY = (float)cam.y, cz = Math.max(Math.abs((float)cam.z), 0.05F);
      int rows = p.level >= 2 ? 40 : 28, cols = rows, w = cols + 1;

      if (p.zip > 0.001F && cut > 0.0F) {
         // ---- the rows: how wide the tear stands at each height, on each side. The seam runs from the spark down
         // to the sill and up to the top; the tear opens from its middle first, and its edge is ragged: the
         // raggedness is noise along the edge that only crawls, so the outline is the same whenever it is the same size
         float ylo = yc - p.zip * (yc - sill + 0.3F), yhi = yc + p.zip * (top - yc + 0.3F), crawl = t * 0.004F;
         float span = Math.max(yc - sill, top - yc);
         // 2.163 (owner: "once gate is open i dont want ripples on the edge touching the gate"): as the sheet fills the
         // tear, its edge settles flush and still against the ring: the raggedness, the pull to the emitter tips and the
         // warning's lobes all go, and nothing that moves on the sheet reaches its last half block
         float settle = smooth(p.flood), dent = 1.0F - settle;
         DENT = dent;
         for (int j = 0; j <= rows; j++) {
            float y = sill + (top - sill) * j / rows * cut;
            YHAT[j] = y;
            ZMASK[j] = Mth.clamp((y - ylo) / 0.25F, 0.0F, 1.0F) * Mth.clamp((yhi - y) / 0.25F, 0.0F, 1.0F);
            float e = Math.abs(y - yc) / span;
            for (int side = 0; side < 2; side++) {
               float so = side == 0 ? 17.0F : 61.0F;
               float n = 0.5F * vn(y * 0.9F + so + crawl, p.seed) + 0.3F * vn(y * 2.1F + so * 3.0F - crawl * 1.7F, p.seed + 1L) + 0.2F * vn(y * 2.8F + so * 7.0F, p.seed + 2L);
               float f = Mth.lerp(settle, Mth.clamp(p.rip * (1.0F + JAG + ENDS) - JAG * n - ENDS * e, 0.0F, 1.0F), 1.0F);
               float hw = ZMASK[j] * Math.max(SEAM_W, f * sh.wside(y, side == 0, dent));
               if (side == 0) {
                  HWR[j] = hw;
               } else {
                  HWL[j] = hw;
               }
            }
         }

         // ---- the tunnel's far end as the eye sees it, for the dark and the haze
         float zmax = 3.0F + 13.0F * p.depth, tpf = cz / (cz + zmax);
         float qfx = camX + (axisX(zmax, t) - camX) * tpf, qfy = camY + (yc + axisY(zmax, t) - camY) * tpf;
         float rf = Math.max(0.5F, RC * narrow(zmax) * tpf * 1.5F);
         float flareAll = 1.0F + 0.6F * p.strain + 0.4F * k + 1.0F * (1.0F - cut);
         float baseR = Mth.lerp(k, VIOLET[0], ORANGE[0]), baseG = Mth.lerp(k, VIOLET[1], ORANGE[1]), baseB = Mth.lerp(k, VIOLET[2], ORANGE[2]);

         // ---- the grid
         for (int j = 0; j <= rows; j++) {
            float v = (float)j / rows;
            for (int i = 0; i <= cols; i++) {
               float u = -1.0F + 2.0F * i / cols;
               int q = j * w + i;
               float x = u * (u >= 0.0F ? HWR[j] : HWL[j]);
               float yb = sh.ybot(x, dent), yt = sh.ytop(x, dent);
               // a break: the sheet tears down from the top, its front ragged
               float cf = cut < 1.0F ? Mth.clamp(cut * (1.0F + JCUT) - JCUT * vn(x * 1.7F + 5.0F + crawl, p.seed + 3L), 0.0F, 1.0F) : 1.0F;
               float y = yb + (yt - yb) * v * cf;
               PX[q] = x;
               PY[q] = y;
               float far = p.depth * (float)Math.exp(-(Mth.square(x - qfx) + Mth.square(y - qfy)) / (rf * rf));
               FILL[q] = 0.86F + 0.11F * far;
               // the sheet floods out from the middle; its front is a soft crest
               // (sideways first, from the torn seam; the two ends last)
               float rho = (float)Math.sqrt(Math.sqrt(Mth.square(Mth.square(u)) + Mth.square(Mth.square(0.6F * (2.0F * v - 1.0F)))));
               float wob = 0.5F + 0.5F * Mth.sin(5.0F * (float)Mth.atan2(2.0F * v - 1.0F, u) + 1.3F);
               float fl = smooth((p.flood * 1.5F - rho - 0.1F * wob) / 0.14F);
               float crest = 4.0F * fl * (1.0F - fl);
               // slow ripples: three trains of waves through each other; where they sit shifts a little with the eye, as a shine on water does
               float par = 0.35F * 6.0F / (cz + 3.0F);
               // each crest is a soft line of light, so they read as ripples crossing, not as spots
               float w1 = Mth.sin(2.3F * x + 0.8F * y + 0.35F * Mth.sin(0.9F * y + 0.011F * t) + 0.045F * t + par * (camX - x));
               float w2 = Mth.sin(-0.9F * x + 2.6F * y + 0.35F * Mth.sin(0.8F * x - 0.013F * t) - 0.038F * t + par * (camY - y));
               float w3 = Mth.sin(1.6F * x - 1.9F * y + 0.029F * t);
               float hl = Mth.clamp(0.55F * smooth((w1 - 0.55F) / 0.45F) + 0.45F * smooth((w2 - 0.6F) / 0.4F) + 0.3F * smooth((w3 - 0.7F) / 0.3F), 0.0F, 1.0F);
               // calm: 0 on the edge, 1 from three quarters of a block in; the ripples and the crossing rings fade out before the rim
               float de = Math.min((1.0F - Math.abs(u)) * Math.max(HWR[j], HWL[j]), (yt - yb) * Math.min(v, 1.0F - v));
               float calm = Mth.lerp(settle, 1.0F, smooth((de - 0.25F) / 0.5F));
               hl *= calm;
               float aL = fl * (0.05F + 0.32F * hl * hl) + crest * 0.35F;
               float flare = flareAll;
               for (int r = 0; r < 4; r++) {
                  float age = p.rippleAge[r];
                  if (age < 0.0F || age >= 40.0F) {
                     continue;
                  }
                  float dist = Mth.sqrt(Mth.square(x - p.rippleX[r]) + Mth.square(y - p.rippleY[r]));
                  for (int ring = 0; ring < 3; ring++) {
                     float ra = age - 6.0F * ring;
                     if (ra > 0.0F) {
                        aL += calm * fl * (1.0F - age / 40.0F) * (ring == 0 ? 0.5F : (ring == 1 ? 0.25F : 0.125F)) * (float)Math.exp(-Mth.square((dist - (0.3F + 0.13F * ra)) / 0.22F));
                     }
                  }
                  flare += 2.0F * calm * (float)Math.exp(-Mth.square(dist / 1.6F)) * (1.0F - age / 40.0F);
               }
               float wL = 0.5F * hl + 0.5F * crest;
               float r = aL * Mth.lerp(wL, VIOLET[0], PALE[0]), gg = aL * Mth.lerp(wL, VIOLET[1], PALE[1]), b = aL * Mth.lerp(wL, VIOLET[2], PALE[2]);
               // the veins: violet toward white where they are strongest; orange in a warning
               if (p.veins > 0.001F && fl > 0.002F) {
                  // the ward's pattern with its dark regions held up (VFLOOR): a few blocks of sheet must not be all dark
                  // or all lit by where the gate stands; drawn thin and bright, the cloud between them left dark
                  float val = WardPylonRenderer.veilAt(p.wx + x, p.wy + y, p.wz, t, VSCALE, VFLOOR), vv = smooth((val - 0.10F) / 0.30F);
                  float aV = p.veins * fl * 0.6F * vv * flare, wV = Mth.clamp(vv * 0.85F * (1.0F - 0.7F * k), 0.0F, 0.75F);       // (in a warning they stay orange, not white)
                  r += aV * Mth.lerp(wV, baseR, 1.0F);
                  gg += aV * Mth.lerp(wV, baseG, 1.0F);
                  b += aV * Mth.lerp(wV, baseB, 1.0F);
               }
               // a faint light on the tunnel's walls, none at its far end
               float aT = p.depth * 0.06F * (1.0F - far);
               r += aT * VIOLET[0];
               gg += aT * VIOLET[1];
               b += aT * VIOLET[2];
               float a = Mth.clamp(Math.max(r, Math.max(gg, b)), 0.0F, 1.0F);
               CA[q] = a;
               if (a > 1.0E-4F) {
                  CR[q] = Math.min(1.0F, r / a);
                  CG[q] = Math.min(1.0F, gg / a);
                  CB[q] = Math.min(1.0F, b / a);
               }
               FV[q] = fl;
               HL[q] = hl;
               RHO[q] = rho;
            }
         }
         VertexConsumer fill = LateGlow.fill(), plain = LateGlow.overPlain();
         for (int j = 0; j < rows; j++) {
            if (ZMASK[j] <= 0.0F && ZMASK[j + 1] <= 0.0F) {
               continue;
            }
            for (int i = 0; i < cols; i++) {
               int a = j * w + i, b = a + 1, c = a + w + 1, e = a + w;
               fill.addVertex(m, PX[a], PY[a], 0.0F).setColor(0.0F, 0.0F, 0.0F, FILL[a]);
               fill.addVertex(m, PX[b], PY[b], 0.0F).setColor(0.0F, 0.0F, 0.0F, FILL[b]);
               fill.addVertex(m, PX[c], PY[c], 0.0F).setColor(0.0F, 0.0F, 0.0F, FILL[c]);
               fill.addVertex(m, PX[e], PY[e], 0.0F).setColor(0.0F, 0.0F, 0.0F, FILL[e]);
               if (CA[a] > 0.004F || CA[b] > 0.004F || CA[c] > 0.004F || CA[e] > 0.004F) {
                  plain.addVertex(m, PX[a], PY[a], 0.0F).setColor(CR[a], CG[a], CB[a], CA[a]);
                  plain.addVertex(m, PX[b], PY[b], 0.0F).setColor(CR[b], CG[b], CB[b], CA[b]);
                  plain.addVertex(m, PX[c], PY[c], 0.0F).setColor(CR[c], CG[c], CB[c], CA[c]);
                  plain.addVertex(m, PX[e], PY[e], 0.0F).setColor(CR[e], CG[e], CB[e], CA[e]);
               }
            }
         }

         // ---- the tunnel: rings that run away and turn, and streaks along its walls. Each point is where the eye
         // would see it on the plane if it lay d blocks behind it; the opening's edge cuts it off, as the wall would
         if (p.depth > 0.01F) {
            int rings = p.level >= 2 ? 9 : 6;
            for (int kr = 0; kr < rings; kr++) {
               float ph = (float)kr / rings + t * 0.004F;
               ph -= Mth.floor(ph);
               float d = zmax * (float)Math.pow(ph, 1.4), a = p.depth * Math.min(1.0F, ph * 8.0F) * (float)Math.pow(1.0F - ph, 1.3) * 0.6F;
               float sc = narrow(d), mo = smooth(d / 6.0F), tp = cz / (cz + d), ax = axisX(d, t), ay = yc + axisY(d, t);
               for (int i = 0; i <= 48; i++) {
                  float th = Mth.TWO_PI * i / 48.0F, rad = Mth.lerp(mo, sh.radius(th), RC) * sc;
                  float qx = camX + (ax + rad * Mth.cos(th) - camX) * tp, qy = camY + (ay + rad * Mth.sin(th) - camY) * tp;
                  SX[i] = qx;
                  SY[i] = qy;
                  SA[i] = a * (0.35F + 0.65F * Mth.square(0.5F + 0.5F * Mth.cos(3.0F * (th - 0.3F * d - 0.008F * t)))) * inside(sh, cut, rows, qx, qy);
                  SW[i] = Math.max(0.04F, 0.2F * sc * tp);
               }
               strip(glow, m, 49, Fx.mix(PALE, VIOLET, ph));
            }
            int streaks = p.level >= 2 ? 14 : 8;
            for (int js = 0; js < streaks; js++) {
               float th0 = Mth.TWO_PI * (js + 0.5F * Fx.hash(p.seed + 9L, js)) / streaks, off = Fx.hash(p.seed + 10L, js);
               for (int i = 0; i <= 10; i++) {
                  float d = zmax * (float)Math.pow(i / 10.0, 1.4), th = th0 + 0.3F * d + 0.008F * t;
                  float sc = narrow(d), mo = smooth(d / 6.0F), tp = cz / (cz + d), rad = Mth.lerp(mo, sh.radius(th), RC) * sc;
                  float qx = camX + (axisX(d, t) + rad * Mth.cos(th) - camX) * tp, qy = camY + (yc + axisY(d, t) + rad * Mth.sin(th) - camY) * tp;
                  float gph = d / 6.0F - t * 0.012F + off;
                  gph -= Mth.floor(gph);
                  SX[i] = qx;
                  SY[i] = qy;
                  SA[i] = p.depth * 0.55F * (float)Math.exp(-Mth.square((gph - 0.5F) / 0.18F)) * (float)Math.pow(Math.max(0.0F, 1.0F - d / zmax), 1.2) * Math.min(1.0F, d / 0.6F)
                     * inside(sh, cut, rows, qx, qy);
                  SW[i] = Math.max(0.03F, 0.08F * sc * tp);
               }
               strip(glow, m, 11, PALE);
            }
         }

         // ---- rings on the water where something crossed: three, spreading and dying, cut off at the edge
         for (int r = 0; r < 4; r++) {
            float age = p.rippleAge[r];
            if (age < 0.0F || age >= 40.0F || p.flood <= 0.01F) {
               continue;
            }
            for (int ring = 0; ring < 3; ring++) {
               float ra = age - 6.0F * ring;
               if (ra <= 0.0F) {
                  continue;
               }
               float rad = 0.3F + 0.13F * ra, al = 0.7F * (1.0F - age / 40.0F) * (ring == 0 ? 1.0F : (ring == 1 ? 0.6F : 0.36F)) * p.flood;
               for (int i = 0; i <= 36; i++) {
                  float th = Mth.TWO_PI * i / 36.0F;
                  SX[i] = p.rippleX[r] + rad * Mth.cos(th);
                  SY[i] = p.rippleY[r] + rad * Mth.sin(th);
                  SA[i] = al * inside(sh, cut, rows, SX[i], SY[i]);
                  SW[i] = 0.13F;
               }
               strip(glow, m, 37, PALE);
            }
         }

         // ---- the edge: the seam is white on violet; the tear's edge burns gold while it is a bare tear (and
         // whenever it moves); once the sheet has reached it, it is a quiet rim on the ring, orange in a warning
         float tearK = smooth(p.rip * 6.0F), seamK = 1.0F - tearK, fs = smooth(p.flood);
         float goldK = Math.min(1.0F, tearK * (1.0F - fs) + 0.8F * p.move * tearK), rimK = tearK * fs;
         float[] halo = new float[3], core = new float[3];
         for (int ch = 0; ch < 3; ch++) {
            halo[ch] = VIOLET[ch] * seamK + GOLD[ch] * goldK + Mth.lerp(k, PALE[ch], ORANGE[ch]) * rimK;
            core[ch] = WHITE[ch] * seamK + HOT[ch] * goldK + PALE[ch] * rimK;
         }
         float haloA = 0.6F * seamK + 0.65F * goldK + (0.22F + 0.4F * k) * rimK, coreA = 0.9F * seamK + 0.9F * goldK + (0.2F + 0.2F * k) * rimK;
         float hs = Math.max(1.0E-3F, Math.max(halo[0], Math.max(halo[1], halo[2]))), cs = Math.max(1.0E-3F, Math.max(core[0], Math.max(core[1], core[2])));
         for (int ch = 0; ch < 3; ch++) {
            halo[ch] = Math.min(1.0F, halo[ch] / hs);
            core[ch] = Math.min(1.0F, core[ch] / cs);
         }
         for (int side = 0; side < 2; side++) {
            int col = side == 0 ? cols : 0;
            for (int j = 0; j < rows; j++) {
               if (ZMASK[j] <= 0.0F && ZMASK[j + 1] <= 0.0F) {
                  continue;
               }
               int a = j * w + col, b = a + w;
               Vec3 p0 = new Vec3(PX[a], PY[a], 0.0), p1 = new Vec3(PX[b], PY[b], 0.0);
               // the burning is uneven along the edge and crawls; the seam and the rim are steady
               float shim = 0.65F + 0.35F * 0.5F * (vn(YHAT[j] * 2.3F + t * 0.06F + side * 40.0F, p.seed + 4L) + vn(YHAT[j + 1] * 2.3F + t * 0.06F + side * 40.0F, p.seed + 4L));
               float sm = shim * goldK + (1.0F - goldK), zm = Math.min(1.0F, 4.0F * Math.max(ZMASK[j], ZMASK[j + 1]));
               Fx.seg(glow, m, cam, p0, p1, 0.34F, halo, haloA * hs * sm * zm);
               Fx.seg(glow, m, cam, p0, p1, 0.09F, core, coreA * cs * sm * zm);
            }
         }
         if (cut < 1.0F) {
            // a break's front, burning its way down
            float fk = Math.min(1.0F, (1.0F - cut) * 8.0F) * Math.min(1.0F, cut * 8.0F);
            for (int i = 0; i < cols; i++) {
               int a = rows * w + i;
               Vec3 p0 = new Vec3(PX[a], PY[a], 0.0), p1 = new Vec3(PX[a + 1], PY[a + 1], 0.0);
               Fx.seg(glow, m, cam, p0, p1, 0.4F, ORANGE, 0.7F * fk);
               Fx.seg(glow, m, cam, p0, p1, 0.1F, HOT, 0.9F * fk);
            }
         }
         if (rimK > 0.01F) {
            // the sill and the top carry the same quiet rim once the tear has reached them
            for (int j = 0; j <= rows; j += rows) {
               if (cut < 1.0F && j == rows) {
                  continue;
               }
               for (int i = 0; i < cols; i++) {
                  int a = j * w + i;
                  Fx.seg(glow, m, cam, new Vec3(PX[a], PY[a], 0.0), new Vec3(PX[a + 1], PY[a + 1], 0.0), 0.34F, halo, (0.22F + 0.4F * k) * rimK * hs * ZMASK[j]);
               }
            }
         }

         // ---- embers: short strokes that leave the edge while it moves, drift up and off it, and go out
         float emberK = smooth((p.zip - 0.3F) / 0.4F);      // (review 2.163 B2) eased in with the seam, never switched
         if (p.move > 0.02F && emberK > 0.0F) {
            int embers = p.level >= 2 ? 36 : 18;
            for (int je = 0; je < embers; je++) {
               float life = 16.0F + 12.0F * Fx.hash(p.seed + 20L, je);
               float turn = (t + life * Fx.hash(p.seed + 21L, je)) / life;
               int cyc = Mth.floor(turn), id = je * 131 + cyc;
               float uu = turn - cyc;
               int side = Fx.hash(p.seed + 22L, id) < 0.5F ? 1 : -1;
               float fy = Fx.hash(p.seed + 23L, id) * rows;
               int j0 = Math.min((int)fy, rows - 1);
               if (ZMASK[j0] <= 0.0F) {
                  continue;
               }
               float emberA = emberK * Math.min(1.0F, 4.0F * ZMASK[j0]);
               float kk = fy - j0;
               int a = j0 * w + (side > 0 ? cols : 0);
               float ex = Mth.lerp(kk, PX[a], PX[a + w]), ey = Mth.lerp(kk, PY[a], PY[a + w]);
               float h1 = Fx.hash(p.seed + 24L, id), h2 = Fx.hash(p.seed + 25L, id);
               Vec3 vel = new Vec3(-side * 0.02F + (h1 - 0.5F) * 0.05F, 0.025F + 0.02F * h2, (h2 - 0.5F) * 0.09F);
               Vec3 at = new Vec3(ex, ey, 0.0).add(vel.scale(uu * life));
               Fx.taper(glow, m, cam, at, at.add(vel.scale(5.0)), 0.07F, 0.02F, Fx.mix(HOT, ORANGE, uu), emberA * p.move * (float)Math.pow(Mth.sin(Mth.PI * uu), 0.7) * 0.9F);
            }
         }

         // ---- the billow: as the sheet comes it swells once out of both faces and falls back, and throws off fine strands
         if (p.billow > 0.01F) {
            VertexConsumer pl = LateGlow.overPlain();
            for (int face = -1; face <= 1; face += 2) {
               for (int j = 0; j + 2 <= rows; j += 2) {
                  if (ZMASK[j] <= 0.0F && ZMASK[j + 2] <= 0.0F) {
                     continue;
                  }
                  for (int i = 0; i + 2 <= cols; i += 2) {
                     int a = j * w + i, b = a + 2, c = a + 2 * w + 2, e = a + 2 * w;
                     float aa = swellA(p, a), ab = swellA(p, b), ac = swellA(p, c), ae = swellA(p, e);
                     if (aa <= 0.004F && ab <= 0.004F && ac <= 0.004F && ae <= 0.004F) {
                        continue;
                     }
                     pl.addVertex(m, PX[a], PY[a], face * swellZ(p, a)).setColor(PALE[0], PALE[1], PALE[2], aa);
                     pl.addVertex(m, PX[b], PY[b], face * swellZ(p, b)).setColor(PALE[0], PALE[1], PALE[2], ab);
                     pl.addVertex(m, PX[c], PY[c], face * swellZ(p, c)).setColor(PALE[0], PALE[1], PALE[2], ac);
                     pl.addVertex(m, PX[e], PY[e], face * swellZ(p, e)).setColor(PALE[0], PALE[1], PALE[2], ae);
                  }
               }
            }
            // spray off the sheet's front as it runs out to the ring: flung sideways and out of each face, falling. From the
            // front a spray thrown toward the ring, from the side an arc out of the face
            int strands = p.level >= 2 ? 18 : 10;
            float reach0 = Math.min(1.0F, p.flood * 1.5F);
            for (int i = 0; i < strands; i++) {
               float sd = Fx.hash(p.seed + 34L, i) < 0.5F ? 1.0F : -1.0F, yy = sill + (top - sill) * (0.08F + 0.84F * Fx.hash(p.seed + 30L, i));
               Vec3 from = new Vec3(sd * sh.w0(yy) * reach0 * (0.55F + 0.4F * Fx.hash(p.seed + 31L, i)), yy, 0.0);
               float reach = (0.9F + 0.6F * Fx.hash(p.seed + 32L, i)) * 1.3F * p.billow, droop = 0.5F * p.billow * p.billow + 0.25F * Fx.hash(p.seed + 33L, i);
               for (int face = -1; face <= 1; face += 2) {
                  Vec3 prev = from;
                  for (int kq = 1; kq <= 3; kq++) {
                     float sq = kq / 3.0F;
                     Vec3 next = from.add(sd * reach * sq, 0.15F * sq - droop * sq * sq, face * reach * 0.6F * Mth.sin(sq * 2.2F));
                     Fx.taper(glow, m, cam, prev, next, 0.1F - 0.03F * kq, 0.12F - 0.03F * (kq + 1), kq == 1 ? PALE : VIOLET, (0.5F - 0.08F * kq) * p.billow);
                     prev = next;
                  }
               }
            }
         }
      }

      // ---- the beams from the emitter tips to the middle, and the charge gathering at each tip before they fire
      Vec3 mid3 = new Vec3(0.0, yc, 0.0);
      if (p.tips != null) {
         float reach = p.beamRising ? Mth.clamp(p.beam, 0.0F, 1.0F) : 1.0F, ba = p.beamRising ? Math.min(1.0F, p.beam * 3.0F) : p.beam;
         for (int kt = 0; kt < p.tips.length; kt++) {
            float[] tp = p.tips[kt];
            if (tp == null) {
               continue;
            }
            Vec3 tip = new Vec3(tp[0], tp[1], tp[2]);
            if (p.charge > 0.01F && p.beam < 0.99F) {
               for (int q = 0; q < 3; q++) {
                  float ph = t * 0.05F + Fx.hash(p.seed + 40L, kt * 7 + q);
                  ph -= Mth.floor(ph);
                  Vec3 dir = new Vec3(Mth.cos(kt * 2.4F + q * 2.1F), Mth.sin(kt * 2.4F + q * 2.1F), 0.6F * Mth.sin(kt + q * 1.7F));
                  Fx.taper(glow, m, cam, tip.add(dir.scale(0.55F * (1.0F - ph))), tip.add(dir.scale(0.55F * (1.0F - ph) - 0.22F)), 0.02F, 0.09F, PALE,
                     0.7F * p.charge * (1.0F - p.beam) * Mth.sin(Mth.PI * ph));
               }
            }
            if (ba > 0.01F) {
               // seen to travel: the head runs from the tip to the middle as the beam comes on
               Vec3 head = tip.add(mid3.subtract(tip).scale(reach));
               Fx.seg(glow, m, cam, tip, head, 0.34F * (0.9F + 0.1F * Mth.sin(t * 0.4F + kt)), VIOLET, 0.75F * ba);
               Fx.seg(glow, m, cam, tip, head, 0.1F, WHITE, 0.95F * ba);
            }
         }
      }
      // ---- the spark where they meet: curling wisps and four fine rays. It is drawn out into the seam and gone by the time the seam tears
      float sk = p.spark * (1.0F - 0.8F * p.zip) * (1.0F - smooth(p.rip * 4.0F));
      if (sk > 0.01F) {
         Vec3 f = cam.subtract(mid3);
         f = f.lengthSqr() < 1.0E-8 ? new Vec3(0, 0, 1) : f.normalize();
         Vec3 ux = new Vec3(0, 1, 0).cross(f);
         ux = ux.lengthSqr() < 1.0E-8 ? new Vec3(1, 0, 0) : ux.normalize();
         Vec3 uy = f.cross(ux);
         for (int q = 0; q < 10; q++) {
            float ang = Mth.TWO_PI * q / 10.0F + 0.013F * t + 0.6F * Mth.sin(0.02F * t + q);
            float len = (0.55F + 0.5F * Fx.hash(p.seed + 50L, q)) * sk * (0.85F + 0.15F * Mth.sin(0.11F * t + q * 1.9F));
            Vec3 d1 = ux.scale(Mth.cos(ang)).add(uy.scale(Mth.sin(ang))), d2 = ux.scale(Mth.cos(ang + 0.5F)).add(uy.scale(Mth.sin(ang + 0.5F)));
            Vec3 m1 = mid3.add(d1.scale(len * 0.55F)), e1 = m1.add(d2.scale(len * 0.55F));
            Fx.taper(glow, m, cam, mid3, m1, 0.11F, 0.07F, PALE, 0.75F * sk);
            Fx.taper(glow, m, cam, m1, e1, 0.07F, 0.0F, VIOLET, 0.55F * sk);
         }
         Fx.taper(glow, m, cam, mid3, mid3.add(ux.scale(1.5F * sk)), 0.12F, 0.0F, WHITE, 0.9F * sk);
         Fx.taper(glow, m, cam, mid3, mid3.add(ux.scale(-1.5F * sk)), 0.12F, 0.0F, WHITE, 0.9F * sk);
         Fx.taper(glow, m, cam, mid3, mid3.add(uy.scale(1.1F * sk)), 0.12F, 0.0F, WHITE, 0.9F * sk);
         Fx.taper(glow, m, cam, mid3, mid3.add(uy.scale(-1.1F * sk)), 0.12F, 0.0F, WHITE, 0.9F * sk);
      }
   }

   /** The billow's swell at a grid point: how far out of the plane, and how bright. */
   private static float swellZ(Look p, int q) {
      return 0.9F * p.billow * Mth.square(Mth.cos(Mth.clamp(RHO[q], 0.0F, 1.0F) * Mth.HALF_PI)) * FV[q];
   }

   private static float swellA(Look p, int q) {
      return Mth.clamp(p.billow * FV[q] * (0.05F + 0.10F * HL[q]), 0.0F, 1.0F);
   }
}
