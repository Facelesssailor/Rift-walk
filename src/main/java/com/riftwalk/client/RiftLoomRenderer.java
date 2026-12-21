package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftLoomBlockEntity;
import com.riftwalk.machine.RiftLoomBlockEntity.State;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * 2.145: the Chrono Loom, full size. The model is tools/loom_model.py (checked in Blender), its clips are Blender
 * keyframes baked by tools/clip_author.py: spin and weave are driven by how far the machine has got, hold loops
 * while the field is out, relief and fail play once. The two heddle rings, the shuttle carriage and the escapement
 * turn in code. The warp (threads of light strung between the rings' teeth, twisted into a waist), the field's
 * woven dome and the failure's arcs are drawn here.
 */
public class RiftLoomRenderer implements BlockEntityRenderer<RiftLoomBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/chrono_loom.json");
   private static final float LO = 6.5F, HI = 17.5F, MID = 12.0F, RING_R = 4.2F, TRACK_R = 5.15F, PY = 5.0F;
   private static final int TEETH = 16;
   private static final java.util.List<String> RUNES = Runes.keys(Runes.LOOM);
   private static final float[] SILVER = {0.82F, 0.9F, 1.0F}, ORANGE = {1.0F, 0.56F, 0.16F}, GOLD = {1.0F, 0.84F, 0.36F}, WHITE = {1.0F, 1.0F, 1.0F},
      WILD = {0.8F, 0.62F, 1.0F};

   public RiftLoomRenderer(Context var1) {
   }

   private record Ctx(VertexConsumer vc, int light, int overlay, float ring, float esc, float time, float seat, float coreGlow, float lampGlow, float deskYaw, boolean core, float safeGlow, float ringHi) {
   }

   private static float[] modeColour(int mode) {
      return mode == 0 ? SILVER : (mode == 1 ? ORANGE : GOLD);
   }

   @Override
   public void render(RiftLoomBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      if (!InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (!be.isFormed() || be.getLevel() == null) {
         return;
      }
      MachineModel.Aux model = MachineModel.aux(MODEL);
      if (model == null) {
         return;
      }
      BlockPos pos = be.getBlockPos();
      long now = be.getLevel().getGameTime();
      float time = now + pt;
      float spin = Mth.lerp(pt, be.spinPrev, be.spinNow);
      float weave = Mth.lerp(pt, be.weavePrev, be.weaveNow);
      float engage = Mth.lerp(pt, be.engagePrev, be.engageNow);
      float ring = Mth.lerp(pt, be.ringPrev, be.ringA);
      float esc = Mth.lerp(pt, be.escPrev, be.escA);
      float age = be.stateAt == Long.MIN_VALUE ? 100000.0F : (float)(now - be.stateAt) + pt;
      State state = be.getState();
      boolean torn = state == State.FAILED && be.tore();
      // the wreck stands for two minutes and is drawn back into true over the last five seconds
      float tornW = torn ? Mth.clamp((2400.0F - age) / 100.0F, 0.0F, 1.0F) : 0.0F;
      Clips.Clip cSpin = Clips.get(MODEL, "spin"), cWeave = Clips.get(MODEL, "weave"), cHold = Clips.get(MODEL, "hold"), cRelief = Clips.get(MODEL, "relief"),
         cFail = Clips.get(MODEL, "fail");

      // 2.147: lights only burn when there is power in the machine
      float glow = be.powered() ? 0.18F + 0.82F * Clips.curve(cSpin, "glow", spin * 100.0F, spin) : 0.04F;
      // the core: drawn only when one is seated (it glows by itself, brighter as the Loom works); a failure keeps it
      // in view, flickering, until the snap
      float seat = Mth.lerp(pt, be.seatPrev, be.seatNow);
      boolean dying = torn && age < 78.0F;
      float coreGlow = dying ? (Mth.sin(time * 3.3F) > 0.0F ? 1.0F : 0.3F) : 0.42F + 0.2F * spin + 0.38F * Math.max(weave, engage);
      float lampGlow = seat > 0.5F ? (be.powered() ? 1.0F : 0.5F) : 0.03F;
      if (torn) {
         float flick = Mth.sin(time * 2.9F) * Mth.sin(time * 1.3F) > 0.2F ? 1.0F : 0.15F;
         glow = age < 78.0F ? flick : 0.08F + 0.1F * flick * Mth.clamp(1.0F - (age - 78.0F) / 200.0F, 0.0F, 1.0F);
      }

      // 2.157 (owner: "the weave lines dont spin right or connect to top"): the two heddle rings turn the same way at the
      // same speed, and the upper one is turned ahead of the lower by exactly the twist in the warp. That is how the
      // twist is put in, and it keeps every thread on its own tooth at both ends. (The upper ring used to run the other
      // way at four fifths speed, so the threads' top ends slid across its teeth and the warp turned against it.)
      // A torn warp leaves the upper ring where the weave had it; it is turned back as the wreck is put right
      float twistNow = Clips.curve(cWeave, "twist", weave * 100.0F, weave) * (2.0F + 0.12F * Mth.sin(time * 0.05F) * engage);
      float hiTurn = torn ? 2.0F * tornW : twistNow;

      // the tower is lit by the air beside it, not by the block the controller sits in
      int lit = LevelRenderer.getLightColor(be.getLevel(), pos.offset(2, 3, 0));
      ps.pushPose();
      ps.translate(0.5, 0.0, 0.5);
      Clips.begin(cSpin, spin * 100.0F);
      Clips.add(cWeave, weave * 100.0F, 1.0F);
      Clips.loop(cHold, (now % 80L) + pt, engage);
      if (state == State.REST && age < 59.0F) {
         Clips.add(cRelief, age, 1.0F);
      }
      if (tornW > 0.0F) {
         Clips.add(cFail, age, tornW);
      }
      drawNode(model.root(), ps, new Ctx(buffers.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS)), lit, overlay, ring, esc, time, dying ? 1.0F : seat, coreGlow, lampGlow,
         -be.deskSide().toYRot(), dying || seat > 0.01F, be.safetyOff() && be.powered() ? 0.65F + 0.35F * Mth.sin(time * 0.35F) : 0.03F, ring + hiTurn), glow);
      Clips.end();

      if (StartupFx.level() >= 1) {
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = ps.last().pose();
         float[] col = modeColour(be.mode());
         float tear = torn ? Clips.curve(cFail, "tear", age, 0.0F) * tornW : 0.0F;

         // ---- the warp: one thread from each tooth of the lower ring to the upper, strung one at a time, twisted to a waist
         float warp = Clips.curve(cWeave, "warp", weave * 100.0F, weave);
         float twist = twistNow;
         float threads = torn ? Clips.curve(cFail, "threads", age, 0.0F) : 1.0F;
         if (torn) {
            warp = 1.0F;
            twist = hiTurn + 1.1F * tear * Mth.sin(time * 1.7F);
         }
         if (warp > 0.0F && threads > 0.0F) {
            float pulse = Clips.curve(cHold, "pulse", (now % 80L) + pt, 0.5F);
            float[] tc = Fx.mix(GOLD, col, engage);
            for (int k = 0; k < TEETH; k++) {
               float on = torn ? (Fx.hash(pos.asLong(), k) < threads ? 1.0F : 0.0F) : Mth.clamp(warp * TEETH - k, 0.0F, 1.0F);
               if (on <= 0.0F) {
                  continue;
               }
               float a0 = ring + Mth.TWO_PI * k / TEETH;
               float a1 = a0 + twist;
               Vec3 lo = new Vec3(RING_R * Mth.cos(a0), LO, RING_R * Mth.sin(a0));
               Vec3 hi = new Vec3(RING_R * Mth.cos(a1), HI, RING_R * Mth.sin(a1));
               float al = on * (0.3F + 0.25F * weave + 0.45F * engage * (0.6F + 0.4F * pulse));
               Fx.seg(g, m, cam, lo, hi, 0.1F + 0.06F * engage, tc, al);
               Fx.seg(g, m, cam, lo, hi, 0.035F, WHITE, al * 0.9F);
            }
         }

         // ---- the core's light (only with a core seated, and only once the weave is on it), ribbons climbing the
         // warp while the field is out, and a wisp trailing each shuttle (no balls of light: the owner's standing note)
         Vec3 core = new Vec3(0.0, MID + 0.05F + 0.18F * spin, 0.0);
         if (seat > 0.5F && weave > 0.02F) {
            float beat = 0.85F + 0.15F * Mth.sin(time * (0.12F + 0.25F * engage));
            Fx.flare(g, m, cam, core, (1.0F + 1.4F * engage) * beat, Fx.mix(ORANGE, col, engage), 0.2F * weave + 0.3F * engage);
         }
         if (engage > 0.02F) {
            Fx.ribbons(g, m, cam, new Vec3(0.0, LO, 0.0), 2.6F, HI - LO, 0.4F, 7, col, WHITE, 0.45F * engage, time, pos.asLong());
         }
         if (spin > 0.05F && !torn) {
            for (int k = 0; k < 4; k++) {
               float a = 1.7F * ring + Mth.HALF_PI * k + Mth.PI / 4.0F + 0.6F;
               Vec3 last = new Vec3(TRACK_R * Mth.cos(a), MID + 0.3F, TRACK_R * Mth.sin(a));
               for (int i = 1; i <= 4; i++) {
                  float b = a - 0.16F * i * spin;
                  Vec3 q = new Vec3(TRACK_R * Mth.cos(b), MID + 0.3F, TRACK_R * Mth.sin(b));
                  Fx.seg(g, m, cam, last, q, 0.34F * (1.0F - i / 5.0F), ORANGE, 0.55F * spin * (1.0F - i / 4.5F));
                  last = q;
               }
            }
         }
         // ---- spell circles (2.151: several, not the one). Each inscribes itself as its stage comes up and is unwritten,
         // in the reverse order, as the Loom runs down. They turn against one another.
         if (!torn) {
            float[] cc = Fx.mix(GOLD, col, engage);
            // under the dome, as before: comes with the spin
            if (spin > 0.01F) {
               chart(g, m, cam, 23.3F, 4.3F, time * 0.004F, cc, 0.3F + 0.3F * weave, time, spin);
               // on the platform, round the dais, turning the other way
               chart(g, m, cam, 0.14F, 5.6F, -time * 0.0025F, cc, 0.22F + 0.2F * weave, time, Mth.clamp(spin * 1.4F - 0.4F, 0.0F, 1.0F));
            }
            // two small ones close above and below the core, written by the weave
            if (weave > 0.01F && seat > 0.5F) {
               chart(g, m, cam, MID + 1.9F, 1.9F, time * 0.012F, cc, 0.35F * weave + 0.25F * engage, time, weave);
               chart(g, m, cam, MID - 1.7F, 1.9F, -time * 0.012F, cc, 0.35F * weave + 0.25F * engage, time, Mth.clamp(weave * 1.5F - 0.5F, 0.0F, 1.0F));
            }
            // with the field out: a wide one on the ground beyond the platform, and three rising above the crown,
            // each smaller and faster than the one below
            if (engage > 0.01F) {
               float speed = be.mode() == 0 ? 0.0015F : (be.mode() == 1 ? 0.0008F : 0.02F);
               chart(g, m, cam, 0.2F, 9.5F, time * speed, col, 0.4F * engage, time, engage);
               if (StartupFx.level() >= 2) {
                  for (int k = 0; k < 3; k++) {
                     float e = Mth.clamp(engage * 3.0F - k, 0.0F, 1.0F);
                     if (e > 0.01F) {
                        chart(g, m, cam, 29.5F + 2.6F * k, 3.4F - 0.9F * k, time * speed * (k % 2 == 0 ? -2.0F : 3.0F) * (1.0F + k), col, 0.42F * e, time, e);
                     }
                  }
               }
            }
         }

         // ---- the core at work (2.151). Seated and spinning: three fine wisps wind round it on tilted orbits, like
         // thread on to a bobbin. Woven: they tighten and brighten. Engaged: a line of light stands in the spindle from
         // the dais through the core to the crown, and a slow pulse climbs the outer edge of each column.
         if (seat > 0.5F && spin > 0.05F && !torn) {
            float orbit = 1.5F - 0.45F * weave;
            for (int k = 0; k < 3; k++) {
               float tilt = 0.5F + 0.45F * k, phi = k * 2.094F + time * 0.003F;
               Vec3 u = new Vec3(Mth.cos(phi), 0.0, Mth.sin(phi));
               Vec3 v = new Vec3(-Mth.sin(phi) * Mth.cos(tilt), Mth.sin(tilt), Mth.cos(phi) * Mth.cos(tilt));
               float a0 = time * (0.07F + 0.02F * k) * (0.5F + 0.5F * spin + 0.6F * engage) * (k == 1 ? -1.0F : 1.0F);
               Vec3 last = null;
               for (int q = 0; q <= 9; q++) {
                  float a = a0 - 0.2F * q * (k == 1 ? -1.0F : 1.0F);
                  Vec3 pnt = core.add(u.scale(orbit * Mth.cos(a))).add(v.scale(orbit * Mth.sin(a)));
                  if (last != null) {
                     float fade = 1.0F - q / 10.0F;
                     Fx.seg(g, m, cam, last, pnt, 0.11F * fade, Fx.mix(ORANGE, col, engage), (0.3F * spin + 0.35F * weave) * fade);
                     Fx.seg(g, m, cam, last, pnt, 0.04F * fade, WHITE, (0.25F * spin + 0.4F * weave) * fade);
                  }
                  last = pnt;
               }
            }
         }
         if (engage > 0.02F && !torn) {
            float beat = 0.7F + 0.3F * Clips.curve(cHold, "pulse", (now % 80L) + pt, 0.5F);
            Fx.taper(g, m, cam, core.add(0.0, 0.9, 0.0), new Vec3(0.0, 22.6, 0.0), 0.2F, 0.05F, col, 0.4F * engage * beat);
            Fx.taper(g, m, cam, core.add(0.0, -0.9, 0.0), new Vec3(0.0, 2.0, 0.0), 0.2F, 0.05F, col, 0.4F * engage * beat);
            for (int k = 0; k < 4; k++) {
               float sx = (k & 1) == 0 ? PY + 0.62F : -PY - 0.62F, sz = (k & 2) == 0 ? PY + 0.62F : -PY - 0.62F;
               float up = ((time * 0.012F + 0.25F * k) % 1.0F);
               float y0 = 2.0F + 20.0F * up;
               Fx.taper(g, m, cam, new Vec3(sx, y0, sz), new Vec3(sx, y0 + 2.4F, sz), 0.05F, 0.16F, col, 0.5F * engage * Mth.sin(up * Mth.PI));
            }
         }

         // ---- the field: goes out as a ring along the ground, then stands as a woven dome
         if (engage > 0.0F && be.engagedAt != Long.MIN_VALUE) {
            float out = Fx.ease(Mth.clamp(((float)(now - be.engagedAt) + pt) / 60.0F, 0.0F, 1.0F));
            float r = Mth.lerp(out, 5.0F, be.radius());
            if (out < 1.0F) {
               Vec3 c = new Vec3(0.0, 0.15, 0.0);
               Fx.ring(g, m, cam, c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, 0.5F + 0.02F * r, col, 0.8F * (1.0F - out * out), 0.0F, Mth.TWO_PI);
               Fx.ring(g, m, cam, c, new Vec3(1, 0, 0), new Vec3(0, 0, 1), r * 0.92F, 0.2F + 0.01F * r, WHITE, 0.5F * (1.0F - out), 0.0F, Mth.TWO_PI);
               Fx.flare(g, m, cam, core, 6.0F * (1.0F - out), WHITE, 0.6F * (1.0F - out));
            }
            float turn = be.mode() == 0 ? 0.0F : (be.mode() == 1 ? time * 0.0015F : time * 0.02F);
            float al = engage * (be.mode() == 2 ? 0.16F + 0.06F * Mth.sin(time * 0.3F) : 0.18F);
            dome(g, m, cam, r, col, al, turn, 0L);
         }
         if (be.failBubble(now)) {
            dome(g, m, cam, 48.0F, WILD, 0.12F + 0.08F * Mth.sin(time * 0.9F) * Mth.sin(time * 0.37F), time * 0.01F, (long)(time / 3.0F));
         }

         // ---- relief: the four pylons vent
         if (state == State.REST && age < 59.0F) {
            float vent = Clips.curve(cRelief, "vent", age, 0.0F);
            for (int k = 0; k < 4; k++) {
               float sx = (k & 1) == 0 ? PY : -PY, sz = (k & 2) == 0 ? PY : -PY;
               Vec3 a = new Vec3(sx, 24.4, sz);
               Fx.taper(g, m, cam, a, a.add(sx * 0.15, 2.0 + 3.0 * (1.0F - vent), sz * 0.15), 0.7F, 0.05F, WHITE, 0.5F * vent);
               Fx.flare(g, m, cam, a, 1.2F * vent, ORANGE, 0.5F * vent);
            }
         }

         // ---- failure: arcs jumping between the racked pylons and the crown, then the flash of the snap-back
         if (tear > 0.02F) {
            long seed = pos.asLong() ^ (long)(time / 2.0F) * 7919L;
            for (int k = 0; k < 6; k++) {
               if (Fx.hash(seed, k) > tear * 0.9F) {
                  continue;
               }
               int p = k % 4;
               float sx = (p & 1) == 0 ? PY : -PY, sz = (p & 2) == 0 ? PY : -PY;
               Vec3 a = new Vec3(sx, 8.0 + 14.0 * Fx.hash(seed, 20 + k), sz);
               Vec3 b = k < 4 ? new Vec3(0.0, 4.0 + 20.0 * Fx.hash(seed, 40 + k), 0.0) : new Vec3(-sx, a.y + 2.0, sz);
               Vec3 last = a;
               for (int i = 1; i <= 5; i++) {
                  Vec3 q = a.lerp(b, i / 5.0);
                  if (i < 5) {
                     q = q.add((Fx.hash(seed, 60 + k * 8 + i) - 0.5) * 1.6, (Fx.hash(seed, 120 + k * 8 + i) - 0.5) * 1.6, (Fx.hash(seed, 180 + k * 8 + i) - 0.5) * 1.6);
                  }
                  Fx.seg(g, m, cam, last, q, 0.22F, WILD, 0.8F * tear);
                  Fx.seg(g, m, cam, last, q, 0.07F, WHITE, tear);
                  last = q;
               }
            }
         }
         if (torn) {
            float flash = Clips.curve(cFail, "flash", age, 0.0F);
            if (flash > 0.01F) {
               Fx.flare(g, m, cam, core, 20.0F * flash, WHITE, 0.9F * flash);
               Fx.ring(g, m, cam, new Vec3(0.0, MID, 0.0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 4.0F + 30.0F * (1.0F - flash), 1.2F, WILD, 0.7F * flash, 0.0F,
                  Mth.TWO_PI);
            }
         }
      }
      ps.popPose();
   }

   /**
    * The field's wall above the ground, as cloth: two families of threads spiralling up the hemisphere opposite ways,
    * crossing like a weave, and a selvedge round the foot.
    */
   private static void dome(VertexConsumer g, Matrix4f m, Vec3 cam, float r, float[] col, float alpha, float turn, long jitter) {
      if (alpha <= 0.004F) {
         return;
      }
      float w = Mth.clamp(r * 0.007F, 0.18F, 1.6F);
      int n = 14, steps = 14;
      for (int fam = 0; fam < 2; fam++) {
         float dir = fam == 0 ? 1.0F : -1.0F;
         for (int k = 0; k < n; k++) {
            float a0 = Mth.TWO_PI * k / n + turn * dir;
            Vec3 last = null;
            for (int i = 0; i <= steps; i++) {
               float s = (float)i / steps;
               float el = s * Mth.HALF_PI * 0.97F;
               float az = a0 + dir * s * 2.4F;
               float rr = jitter == 0L ? r : r * (0.96F + 0.08F * Fx.hash(jitter, fam * 1000 + k * 20 + i));
               Vec3 q = new Vec3(rr * Mth.cos(el) * Mth.cos(az), rr * Mth.sin(el), rr * Mth.cos(el) * Mth.sin(az));
               if (last != null) {
                  Fx.seg(g, m, cam, last, q, w, col, alpha * (1.0F - 0.5F * s));
               }
               last = q;
            }
         }
      }
      Fx.ring(g, m, cam, new Vec3(0.0, 0.2, 0.0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, w * 2.0F, col, alpha * 1.6F, 0.0F, Mth.TWO_PI);
   }

   /** One spell circle, flat, at height y, radius r, turned by rot; build 0..1 is how much of it is written. */
   private static void chart(VertexConsumer g, Matrix4f m, Vec3 cam, float y, float r, float rot, float[] col, float alpha, float time, float build) {
      Fx.starChart(g, m, cam, new Vec3(0.0, y, 0.0), new Vec3(Mth.cos(rot), 0, Mth.sin(rot)), new Vec3(-Mth.sin(rot), 0, Mth.cos(rot)), r, RUNES, col, WHITE, alpha, time, build);
   }

   private static void drawNode(MachineModel.Node node, PoseStack ps, Ctx c, float glow) {
      if ("core".equals(node.name)) {
         if (!c.core()) {
            return;
         }
         glow = c.coreGlow();
      } else if ("corelamp".equals(node.name)) {
         glow = c.lampGlow();
      } else if ("safelamp".equals(node.name)) {
         glow = c.safeGlow();
      }
      ps.pushPose();
      ps.translate(node.px, node.py, node.pz);
      if (node.rx != 0.0F || node.ry != 0.0F || node.rz != 0.0F) {
         ps.mulPose(new Quaternionf().rotationXYZ(node.rx, node.ry, node.rz));
      }
      Clips.apply(node.name, ps);
      if (node.name != null) {
         switch (node.name) {
            case "ring_lo" -> ps.mulPose(Axis.YN.rotation(c.ring()));
            case "ring_hi" -> ps.mulPose(Axis.YN.rotation(c.ringHi()));
            case "shuttles" -> ps.mulPose(Axis.YN.rotation(c.ring() * 1.7F));
            case "escapement" -> {
               // it steps: a quick move, then it waits
               float whole = Mth.floor(c.esc()), part = c.esc() - whole;
               float k = Mth.clamp(part * 3.0F, 0.0F, 1.0F);
               ps.mulPose(Axis.YP.rotation((whole + k * k * (3.0F - 2.0F * k)) * Mth.TWO_PI / 16.0F));
            }
            case "desk" -> ps.mulPose(Axis.YP.rotationDegrees(c.deskYaw()));
            case "core" -> {
               // it drops into the claws as it is seated, and turns slowly with the rings
               ps.translate(0.0F, 1.2F * (1.0F - c.seat()) * (1.0F - c.seat()), 0.0F);
               ps.scale(c.seat(), c.seat(), c.seat());
               ps.mulPose(Axis.YP.rotation(c.ring() * 0.35F));
            }
            default -> {
               if (node.name.startsWith("claw_")) {
                  // authored closed on the core; open (splayed out past upright) when the seat is empty
                  ps.mulPose(Axis.ZP.rotation((c.seat() - 1.0F) * 0.8F));
               }
            }
         }
      }
      Pose pose = ps.last();
      float[] v = node.baked;
      int[] boxOf = node.quadBox;
      for (int q = 0; q < boxOf.length; q++) {
         int mat = node.boxes.get(boxOf[q]).mat();
         boolean glows = mat == 10 || mat == 11 || mat == 12 || mat == 14;
         int light = c.light();
         int colour = -1;
         if (glows) {
            int lv = Mth.clamp((int)(glow * 255.0F), 8, 255);
            colour = 0xFF000000 | lv << 16 | lv << 8 | lv;
            light = 15728880;
         }
         for (int i = 0; i < 4; i++) {
            int o = q * 32 + i * 8;
            c.vc().addVertex(pose, v[o], v[o + 1], v[o + 2]).setColor(colour).setUv(v[o + 3], v[o + 4]).setOverlay(c.overlay()).setLight(light).setNormal(pose, v[o + 5], v[o + 6], v[o + 7]);
         }
      }
      for (MachineModel.Node child : node.children) {
         drawNode(child, ps, c, glow);
      }
      ps.popPose();
   }

   @Override
   public boolean shouldRenderOffScreen(RiftLoomBlockEntity be) {
      return true;
   }

   @Override
   public int getViewDistance() {
      return 512;
   }

   @Override
   public AABB getRenderBoundingBox(RiftLoomBlockEntity be) {
      BlockPos p = be.getBlockPos();
      double r = be.getState() == State.ENGAGED ? be.radius() + 2.0 : (be.getState() == State.FAILED ? 50.0 : 6.0);
      return new AABB(p.getX() - r, p.getY() - 1, p.getZ() - r, p.getX() + 1 + r, p.getY() + Math.max(38.0, r), p.getZ() + 1 + r);
   }
}
