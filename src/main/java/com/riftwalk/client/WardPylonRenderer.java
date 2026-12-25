package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.WardPylonBlock;
import com.riftwalk.machine.WardPylonBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * 2.153: a Ward Pylon. The model is tools/ward_pylon_model.py, its clips Blender keyframes baked by clip_author.py.
 * Everything drawn comes from what the console last told the pylon (WardPylonBlockEntity): the link clip follows how
 * long it has been in (or out of) the ring (two frames a tick), so joining, a controlled unlink (the same clip backward), a trip and a
 * burn-out each look like what happened. Lights, vanes and lines are eased a step a tick by the pylon itself
 * (WardPylonBlockEntity.clientTick), so nothing comes on, goes off or re-points in one frame. The two vanes turn to the two neighbours; a line of light is strung from
 * the crown half way to each (the neighbour draws the other half, so the two meet in the middle), with one finer
 * stroke under it for each layer that is on, and a faint line along the ground between the feet.
 */
public class WardPylonRenderer implements BlockEntityRenderer<WardPylonBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/ward_pylon.json");
   private static final float[] WARD = {0.62F, 1.0F, 0.72F}, WHITE = {1.0F, 1.0F, 1.0F}, ORANGE = {1.0F, 0.56F, 0.16F}, RED = {1.0F, 0.25F, 0.16F};

   public WardPylonRenderer(Context var1) {
   }

   private record Ctx(VertexConsumer vc, int light, int overlay, float yawLo, float yawHi, float[] band, float[][] bandTint, float[] grade, float foot, float core,
                      float beacon, float[] beaconTint, float amber, float red, float holdLamp, float spin) {
   }

   private static float smooth(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   @Override
   public void render(WardPylonBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      if (!InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      MachineModel.Aux model = MachineModel.aux(MODEL);
      if (model == null || be.getLevel() == null) {
         return;
      }
      BlockPos pos = be.getBlockPos();
      long now = be.getLevel().getGameTime();
      float time = (float)(now % 24000L) + pt;
      float a = Math.max(0.0F, (float)(now - be.modeAt()) + pt);
      int mode = be.mode();
      float link = 0.0F, trip = -1.0F, burn = -1.0F;
      switch (mode) {
         case WardPylonBlockEntity.AWAKE, WardPylonBlockEntity.IN -> link = be.linkShown(a);
         case WardPylonBlockEntity.TRIPPED, WardPylonBlockEntity.LOCKED -> {
            // the trip clip's last frame is the arm hanging and the crown seated, so it is held there
            link = 100.0F;
            trip = Math.min(a, 40.0F);
         }
         case WardPylonBlockEntity.BURNT -> {
            link = 100.0F;
            burn = Math.min(a, 40.0F);
         }
         default -> {
         }
      }
      float mend = (float)(now - be.mendAt()) + pt;
      boolean mending = mend >= 0.0F && mend < 40.0F && (mode == WardPylonBlockEntity.AWAKE || mode == WardPylonBlockEntity.DEAD);
      boolean powered = be.powered();
      boolean in = mode == WardPylonBlockEntity.IN;
      float glow = Mth.lerp(pt, be.glowO, be.glow);
      float load = powered ? be.load() : 0.0F;
      // how hard it is pressed, above what its strength setting alone costs it
      float rest = 0.05F * (be.strength() - 1);
      float heat = mode == WardPylonBlockEntity.DEAD || mode == WardPylonBlockEntity.BURNT ? 0.0F : Mth.clamp((load - rest) / (1.0F - rest), 0.0F, 1.3F);
      boolean warn = in && now < be.warnUntil();
      float blink = (float)(now % 20L) + pt;

      Clips.Clip cLink = Clips.get(MODEL, "link"), cTrip = Clips.get(MODEL, "trip"), cBurn = Clips.get(MODEL, "burn"), cIntr = Clips.get(MODEL, "intruders"),
         cHold = Clips.get(MODEL, "hold"), cShudder = Clips.get(MODEL, "shudder"), cMend = Clips.get(MODEL, "mend");

      // how much of the line is out: strung by the link clip, whipped back by a trip, gone at once in a burn-out
      float up = burn >= 0.0F ? 0.0F : (trip >= 0.0F ? Clips.curve(cTrip, "whip", trip, 0.0F) : Clips.curve(cLink, "line", link, link >= 100.0F ? 1.0F : 0.0F));
      float streak = burn >= 0.0F ? Clips.curve(cBurn, "streak", burn, 0.0F) : 0.0F;
      float holdK = burn >= 0.0F ? 1.0F : Mth.lerp(pt, be.holdKO, be.holdK);

      float[] band = new float[4];
      float[][] bandTint = new float[4][];
      for (int k = 0; k < 4; k++) {
         // a layer's band comes up on its shed; load flushes the sheds toward orange from the bottom one up, so the
         // top (INTRUDERS) band says only what its switch says until the pylon is nearly at its limit
         float on = Mth.lerp(pt, be.bandO[k], be.band[k]);
         band[k] = 0.05F * glow + on * (0.8F + 0.15F * Mth.sin(time * 0.1F + k));
         if (warn && k == 3) {
            band[k] = Math.max(band[k], blink % 10.0F < 5.0F ? 0.7F : 0.1F);
         }
         float hot = Mth.clamp(heat * 4.0F - k, 0.0F, 1.0F);
         bandTint[k] = k == 3 ? Fx.mix(WHITE, RED, hot) : Fx.mix(WARD, ORANGE, hot);
         band[k] = Math.max(band[k], hot);
      }
      float[] grade = new float[5];
      for (int k = 0; k < 5; k++) {
         grade[k] = 0.04F * glow + 0.86F * Mth.lerp(pt, be.gradeO[k], be.grade[k]);
      }
      float beacon = glow * switch (mode) {
         case WardPylonBlockEntity.AWAKE -> 0.35F + 0.45F * (0.5F + 0.5F * Mth.sin(time * 0.12F));       // slow white pulse
         case WardPylonBlockEntity.IN -> warn || heat > 0.75F ? 0.0F : 0.95F;                             // steady, the ward's colour
         default -> 0.0F;
      };
      // 2.159 (owner: "a more animated startup process and runing anaimation"). MAINS reaching a dark pylon runs a
      // self-test (the wake clip: flap, vanes, crown, arm, each once) with a lamp test climbing the tower: the four
      // shed bands, then the five grading rings, one after another. In the ring a pulse climbs the same lamps over
      // and over, quicker under load, the crown turns, and beads of light run along the lines and the cables
      Clips.Clip cWake = Clips.get(MODEL, "wake");
      boolean waking = mode == WardPylonBlockEntity.AWAKE && !be.wasIn() && !mending && a < 40.0F;
      float step = waking ? Clips.curve(cWake, "test", a, 1.0F) * 11.0F : (in ? (time * 0.11F * (1.0F + 1.5F * Mth.clamp(heat, 0.0F, 1.0F))) % 16.0F : -9.0F);
      float boost = waking ? 0.9F : 0.3F;
      for (int k = 0; k < 4; k++) {
         band[k] = Math.max(band[k], boost * glow * Mth.clamp(1.0F - Math.abs(step - (1.0F + k)), 0.0F, 1.0F));
      }
      for (int k = 0; k < 5; k++) {
         grade[k] = Math.max(grade[k], boost * glow * Mth.clamp(1.0F - Math.abs(step - (5.0F + k)), 0.0F, 1.0F));
      }
      float amber = in && (warn || heat > 0.75F) ? (blink % (heat > 0.75F ? 6.0F : 10.0F) < 3.0F ? 1.0F : 0.1F) : 0.0F;
      float red = !powered ? 0.0F : (mode == WardPylonBlockEntity.LOCKED ? 1.0F : (mode == WardPylonBlockEntity.TRIPPED ? (blink < 12.0F ? 1.0F : 0.15F) : 0.0F));

      // lit by the brightest of the air round it, so one block set against it does not darken the whole tower
      int lit = 0, sky = 0;
      for (BlockPos q : new BlockPos[]{pos.offset(2, 1, 0), pos.offset(-2, 1, 0), pos.offset(0, 1, 2), pos.offset(0, 1, -2), pos.above(WardPylonBlock.HEIGHT)}) {
         int l = LevelRenderer.getLightColor(be.getLevel(), q);
         lit = Math.max(lit, l & 0xFFFF);
         sky = Math.max(sky, l >> 16 & 0xFFFF);
      }
      lit |= sky << 16;
      ps.pushPose();
      ps.translate(0.5, 0.0, 0.5);
      Clips.begin(cLink, link);
      Clips.add(cIntr, 20.0F * Mth.lerp(pt, be.prongO, be.prong), 1.0F);
      Clips.add(cHold, mending ? 0.0F : 10.0F * holdK, 1.0F);        // the burn clip starts from the pin across the clip; the mend clip carries it back
      if (in && heat > 0.75F) {
         Clips.loop(cShudder, time, Mth.clamp((heat - 0.75F) * 4.0F, 0.0F, 1.0F));
      }
      if (trip >= 0.0F) {
         Clips.add(cTrip, trip, 1.0F);
      }
      if (burn >= 0.0F) {
         Clips.add(cBurn, burn, 1.0F);
      }
      if (mending) {
         Clips.add(cMend, mend, 1.0F);
      }
      if (waking) {
         Clips.add(cWake, a, 1.0F);
      }
      float yawLo = Mth.lerp(pt, be.yawLoO, be.yawLo), yawHi = Mth.lerp(pt, be.yawHiO, be.yawHi);
      drawNode(model.root(), ps, new Ctx(buffers.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS)), lit, overlay, yawLo, yawHi, band, bandTint, grade,
         0.7F * glow, (0.22F + 0.2F * up) * glow, beacon, in ? WARD : WHITE, amber, red, powered || burn >= 0.0F && burn < 40.0F ? Clips.curve(cHold, "lamp", 10.0F * holdK, holdK) : 0.0F, Mth.lerp(pt, be.spinO, be.spin)), 0.0F, WARD);
      Clips.end();

      // 2.159: the cables. One lies on the ground from this pylon's foot to the next pylon's; the console's cable comes
      // to its nearest pylon. Beads of light run along them while the pylon is powered (toward the pylon on the
      // console's cable, on round the ring on the others)
      VertexConsumer solid = buffers.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS));
      Vec3 camC = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
      float run = powered ? glow : 0.0F;
      if (be.cableTo() != null || be.cable > 0.0F) {
         be.cablePath = cable(be, be.cablePath, be.cableTo(), false, now);
         drawCable((CablePath)be.cablePath, ps, solid, overlay, Mth.lerp(pt, be.cableO, be.cable), in ? run : 0.0F, time, camC, false);
      }
      if (be.feeder() || be.feed > 0.0F) {
         be.feedPath = cable(be, be.feedPath, be.console(), true, now);
         drawCable((CablePath)be.feedPath, ps, solid, overlay, Mth.lerp(pt, be.feedO, be.feed), run, time, camC, true);
      }

      if (StartupFx.level() >= 1 && streak > 0.01F) {
         // burn-out: one hard streak out of the relief flap
         VertexConsumer g = LateGlow.glow();
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         Fx.seg(g, ps.last().pose(), cam, new Vec3(1.1, 1.7, 0.0), new Vec3(1.1 + 2.6 * streak, 1.5, 0.0), 0.22F * streak, ORANGE, 0.85F * streak);
         Fx.seg(g, ps.last().pose(), cam, new Vec3(1.1, 1.7, 0.0), new Vec3(1.1 + 2.0 * streak, 1.55, 0.0), 0.08F * streak, WHITE, 0.9F * streak);
      }
      if (StartupFx.level() >= 1 && up > 0.01F && mode != WardPylonBlockEntity.DEAD && mode != WardPylonBlockEntity.BURNT) {
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = ps.last().pose();
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         // the lamp rides on the crown
         float lampY = model.lens()[1] + (trip >= 0.0F ? 0.75F * (1.0F - Mth.clamp(trip / 4.0F, 0.0F, 1.0F)) : 0.75F * smooth((link - 30.0F) / 33.0F));
         Vec3 lamp = new Vec3(0.0, lampY, 0.0);
         float hit = Mth.clamp(1.0F - ((float)(now - be.hitAt()) + pt) / 14.0F, 0.0F, 1.0F);
         for (int slot = 0; slot < 2; slot++) {
            BlockPos n = be.shown[slot];
            float out = up * Mth.lerp(pt, be.lineO[slot], be.line[slot]);
            if (n == null || n.equals(pos) || out <= 0.01F) {
               continue;
            }
            // half the line: from this lamp to the point midway to the neighbour's (it draws the other half)
            Vec3 d = new Vec3(n.getX() - pos.getX(), n.getY() - pos.getY(), n.getZ() - pos.getZ());
            Vec3 mid = lamp.add(d.scale(0.5));
            double half = Math.max(0.5, d.length() * 0.5), sag = 0.035 * d.length();
            int seg = 24;            // 0.3.7.15: was 10; the sag is a curve, and ten straight pieces showed their corners
            for (int layer = -1; layer < 4; layer++) {
               // under the line, one finer stroke for each layer that is on: it runs out along the line as the layer comes up
               float on = layer < 0 ? 1.0F : Mth.lerp(pt, be.bandO[layer], be.band[layer]);
               if (on <= 0.01F) {
                  continue;
               }
               float[] col = layer == 3 ? ORANGE : WARD;
               float w = layer < 0 ? 0.09F : 0.035F, al = (layer < 0 ? 0.6F : 0.45F) * (0.85F + 0.15F * Mth.sin(time * 0.08F + layer));
               double drop = layer < 0 ? 0.0 : 0.07 * (layer + 1);
               Vec3 last = null;
               for (int i = 0; i <= seg; i++) {
                  float u = i / (float)seg * out * on;
                  // the sag is deepest at the middle of the whole line, which is the end of this half; the strokes
                  // leave the lamp with the line and settle under it over the first block and a half, clear of the crown
                  Vec3 p = lamp.lerp(mid, u).add(0.0, -sag * u * (2.0 - u) - drop * Math.min(1.0, u * half / 1.5), 0.0);
                  if (last != null) {
                     Fx.seg(g, m, cam, last, p, w, col, al);
                     if (layer < 0) {
                        Fx.seg(g, m, cam, last, p, 0.03F, WHITE, al);
                     }
                  }
                  last = p;
               }
            }
            // beads running along the line, the same way round the whole ring: out along the line to the next pylon
            // (slot 1), in along the line from the one before (slot 0). Each pylon draws the half that is its own
            if (in && out > 0.95F) {
               for (int b = 0; b < 3; b++) {
                  float ph = (time * 0.012F * (1.0F + Mth.clamp(heat, 0.0F, 1.0F)) + b / 3.0F) % 1.0F;
                  float u = slot == 1 ? ph * 2.0F : (1.0F - ph) * 2.0F;
                  if (u < 0.0F || u > 1.0F) {
                     continue;
                  }
                  float u0 = Math.max(0.0F, u - 0.05F), u1 = Math.min(1.0F, u + 0.05F);
                  Vec3 p0 = lamp.lerp(mid, u0).add(0.0, -sag * u0 * (2.0 - u0), 0.0), p1 = lamp.lerp(mid, u1).add(0.0, -sag * u1 * (2.0 - u1), 0.0);
                  Fx.seg(g, m, cam, p0, p1, 0.2F, WARD, 0.75F);
                  Fx.seg(g, m, cam, p0, p1, 0.08F, WHITE, 0.9F);
               }
            }
            // 2.161: the curtain. Fine threads hang from this half of the line, a block apart; they are let down to the
            // ground when the first layer comes on (a brighter hem leads the way down) and drawn up when the last goes off
            float cur = smooth(Mth.lerp(pt, be.curtainO, be.curtain));
            if (cur > 0.004F && out > 0.4F && be.domeR > 0.0F) {
               // 2.162 (owner: "curtain should look like this reaching the sky"): a veil of light. It spreads from the
               // line down to the ground and up into the sky, and closes over the middle of the ward: clear for the
               // most part, with slow bright veins wandering through it and finer strands that climb it and fade
               veil(be, pos, d, slot, m, cam, cur, Mth.clamp((out - 0.4F) / 0.55F, 0.0F, 1.0F), time, hit, Mth.clamp(heat, 0.0F, 1.0F),
                  Mth.lerp(pt, be.bandO[3], be.band[3]) > 0.5F, (float)lampY);
            } else if (cur > 0.01F && out > 0.95F) {
               int nThreads = Math.max(2, (int)Math.ceil(half));
               boolean amberHem = Mth.lerp(pt, be.bandO[3], be.band[3]) > 0.5F;
               Vec3 lastHem = null;
               for (int i = 0; i <= nThreads; i++) {
                  float u = Math.max(1.3F / (float)half, i / (float)nThreads);        // the first thread hangs clear of the crown
                  if (u > 1.0F) {
                     continue;
                  }
                  Vec3 top = lamp.lerp(mid, u).add(0.0, -sag * u * (2.0 - u), 0.0);
                  double ground = 0.08 + d.y * 0.5 * u;
                  Vec3 hem = new Vec3(top.x, top.y - (top.y - ground) * cur, top.z);
                  float shimmer = 0.75F + 0.25F * Mth.sin(time * 0.06F + i * 0.7F + slot * 1.9F);
                  Fx.seg(g, m, cam, top, hem, 0.035F, WARD, (0.2F + 0.25F * hit) * shimmer);
                  if (lastHem != null) {
                     Fx.seg(g, m, cam, lastHem, hem, 0.06F, amberHem ? ORANGE : WARD, 0.2F + 0.35F * (1.0F - cur));
                  }
                  lastHem = hem;
               }
            }
            Vec3 foot = new Vec3(0.0, 0.06, 0.0);
            if (hit > 0.0F) {
               // the ward shows where it is pressed: fine upright strokes on this side, fading
               for (int i = 1; i <= 7; i++) {
                  float u = i / 16.0F;
                  Vec3 base = foot.add(d.x * u, d.y * u, d.z * u);
                  float h = (float)lampY * (0.5F + 0.5F * Fx.hash(pos.asLong() + i, (int)(now / 3L)));
                  Fx.seg(g, m, cam, base, base.add(0.0, h, 0.0), 0.04F, Fx.mix(WARD, ORANGE, Mth.clamp(heat, 0.0F, 1.0F)), 0.5F * hit * (1.0F - u * 2.0F));
               }
            }
         }
      }
      ps.popPose();
   }

   // ---- 2.162: the veil
   private static final ImprovedNoise VEIN = new ImprovedNoise(RandomSource.create(7213L)), DRIFT = new ImprovedNoise(RandomSource.create(99173L));

   /** The wall thins out toward its top: full to 35 percent of the way up, then away smoothly to nothing at the top edge (owner, 24 Dec: "more fade out"). */
   private static float topFade(float phi) {
      float t = Mth.clamp((Mth.HALF_PI - phi) / (0.65F * Mth.HALF_PI), 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   /** How high the wall stands over its pylons: the same for every ring, and the same as the height it protects (owner, 24 Dec: "needs to extend higher"). */
   public static float veilHeight(float r) {
      return (float)com.riftwalk.machine.Wards.HEIGHT;
   }

   /**
    * How bright the veil is at a place in the world, 0..1: nothing for the most part, with veins where one slow
    * noise crosses zero (bent by a second, so they wander), finer ones inside them, and whole regions left dark.
    * Taken in world space, so the pieces each pylon draws meet without a seam.
    * 2.163: public, so the Rift Gate's membrane takes its veins from the same pattern (GatePortal).
    */
   public static float veilAt(double wx, double wy, double wz, float t, double scale) {
      return veilAt(wx, wy, wz, t, scale, 0.2);
   }

   /**
    * 2.163: the same, with the floor of the dark regions given: the ward's veil leaves them at 0.2 of the veins'
    * brightness (the call above); the Rift Gate's membrane, a few blocks across, would otherwise be all dark or all lit
    * by where the gate happens to stand, so it asks for a higher floor.
    */
   public static float veilAt(double wx, double wy, double wz, float t, double scale, double floor) {
      double f = 1.0 / scale, qx = wx * f, qy = wy * f, qz = wz * f;
      double ax = qx + 0.9 * DRIFT.noise(qx * 0.5 + 11.3, qy * 0.5 + t * 0.004, qz * 0.5 + 5.1);
      double ay = qy + 0.9 * DRIFT.noise(qx * 0.5 + 41.0, qy * 0.5 + 3.3, qz * 0.5 - t * 0.003) - t * 0.006;
      double az = qz + 0.9 * DRIFT.noise(qx * 0.5 - 7.7, qy * 0.5 - t * 0.003, qz * 0.5 + 23.9) + t * 0.003;
      double r1 = Math.max(0.0, 1.0 - Math.abs(VEIN.noise(ax, ay, az)) * 2.5);
      double r2 = Math.max(0.0, 1.0 - Math.abs(VEIN.noise(ax * 2.3 + 17.0, ay * 2.3 + 9.0, az * 2.3 - 4.0)) * 2.6);
      double cloud = Mth.clamp(0.5 + 0.9 * DRIFT.noise(qx * 0.33 + 90.0, qy * 0.33 + t * 0.002, qz * 0.33 + 60.0), 0.0, 1.0);
      return (float)(0.02 + (0.42 * r1 * r1 * r1 + 0.2 * r2 * r2 * r2 * r2) * (floor + (1.0 - floor) * cloud * cloud));
   }

   /** The shape the veil is drawn on, worked out once per pylon and line. All in the pylon's own space (its foot at 0, 0, 0). */
   private record Dome(double cx, double cz, double apexY, double r, double power, Vec3 d) {
      /**
       * A point of the veil: s along the line to the neighbour (0 at this pylon, 1 half way, 2 at the neighbour), phi
       * from the ground (0) to the top (a quarter turn). Low down it stands upright on the line; higher it rounds
       * into a circle and closes over the middle.
       */
      Vec3 at(double s, double phi) {
         // 1.0.0 (owner: "adjust ward's field to just shoot straight up and down like a wall"): the veil stands straight
         // up from the line between the pylons, which is the shape the ward really guards (everything above the ring).
         // Before, it leaned in and closed over the middle like a dome.
         double bx = this.d.x * 0.5 * s, by = this.d.y * 0.5 * s, bz = this.d.z * 0.5 * s;
         return new Vec3(bx, by + (this.apexY - by) * (phi / Mth.HALF_PI), bz);
      }
   }

   private static void veil(WardPylonBlockEntity be, BlockPos pos, Vec3 d, int slot, Matrix4f m, Vec3 cam, float cur, float lineOut, float time, float hit, float heat,
      boolean amber, float lampY) {
      float r = be.domeR, h = veilHeight(r);
      Dome dome = new Dome(be.domeX - (pos.getX() + 0.5), be.domeZ - (pos.getZ() + 0.5), be.domeY - pos.getY() + h, r, Mth.clamp(r / h, 0.45F, 1.0F), d);
      // the grid: cells sized to the veins (which are sized to the ring), the same number of rows for every pylon of
      // the ring so the pieces meet row for row
      float cell = Mth.clamp(0.04F * r, 1.0F, 5.0F);
      double scale = Mth.clamp(r / 3.5F, 7.0F, 26.0F);
      int rows = Mth.clamp(Mth.ceil(1.4F * h / (1.2F * cell)), 12, 96);
      int cols = Mth.clamp(Mth.ceil((float)Math.sqrt(d.x * d.x + d.z * d.z) * 0.5F / cell), 2, 16);
      // it spreads from the line: down to the ground in the first fifth of the way, up to the top over the whole of it
      float step = Mth.HALF_PI / rows, soft = 1.5F * step;
      float phiLine = (float)Math.asin(Mth.clamp(lampY / h, 0.0F, 0.5F));
      boolean whole = cur >= 0.999F;
      float lo = phiLine * (1.0F - Mth.clamp(cur * 5.0F, 0.0F, 1.0F)), hi = phiLine + (Mth.HALF_PI - phiLine) * cur;
      float[] base = Fx.mix(WARD, ORANGE, 0.7F * heat), hemCol = amber ? ORANGE : WARD;
      double ox = pos.getX() + 0.5, oy = pos.getY(), oz = pos.getZ() + 0.5;

      VertexConsumer g = LateGlow.plain();
      int w = cols + 1;
      float[] px = new float[w * (rows + 1)], py = new float[w * (rows + 1)], pz = new float[w * (rows + 1)], al = new float[w * (rows + 1)], wh = new float[w * (rows + 1)],
         hm = new float[w * (rows + 1)];
      for (int j = 0; j <= rows; j++) {
         float phi = j * step;
         float fade = whole ? 1.0F : Mth.clamp((phi - lo) / soft + (lo <= 0.0F ? 1.0F : 0.0F), 0.0F, 1.0F) * Mth.clamp((hi - phi) / soft, 0.0F, 1.0F);
         // the hem: a brighter edge leads the way up (and the way back down)
         float hem = whole ? 0.0F : (float)Math.exp(-Mth.square((hi - phi) / soft)) * Mth.clamp((hi - phi) / soft + 1.0F, 0.0F, 1.0F)
            * Mth.clamp(cur * 8.0F, 0.0F, 1.0F) * Mth.clamp((1.0F - cur) * 8.0F, 0.0F, 1.0F);      // the hem itself comes and goes gently at both ends of the way
         for (int i = 0; i <= cols; i++) {
            Vec3 p = dome.at(i / (double)cols, phi);
            int k = j * w + i;
            px[k] = (float)p.x;
            py[k] = (float)p.y;
            pz[k] = (float)p.z;
            float v = fade <= 0.0F && hem <= 0.01F ? 0.0F : veilAt(p.x + ox, p.y + oy, p.z + oz, time, scale);
            // pressed: the veil brightens low down on the side that took the blow
            // the wall thins out toward its top edge; it has no roof to close it
            al[k] = lineOut * (v * fade * (1.0F + 1.6F * hit * Mth.cos(phi)) + 0.3F * hem) * topFade(phi);
            wh[k] = Mth.clamp((v - 0.2F) * 2.2F, 0.0F, 0.75F);
            hm[k] = Mth.clamp(hem * 1.4F, 0.0F, 1.0F);
         }
      }
      for (int j = 0; j < rows; j++) {
         for (int i = 0; i < cols; i++) {
            int a = j * w + i, b = a + 1, c = a + w + 1, e = a + w;
            if (al[a] <= 0.004F && al[b] <= 0.004F && al[c] <= 0.004F && al[e] <= 0.004F) {
               continue;
            }
            veilVertex(g, m, px, py, pz, al, wh, hm, a, base, hemCol);
            veilVertex(g, m, px, py, pz, al, wh, hm, b, base, hemCol);
            veilVertex(g, m, px, py, pz, al, wh, hm, c, base, hemCol);
            veilVertex(g, m, px, py, pz, al, wh, hm, e, base, hemCol);
         }
      }

      // finer strands: each starts somewhere on the veil, climbs a wandering way up it, and fades; another then
      // starts somewhere else. The pylon draws those of the whole line to its next neighbour (slot 1)
      if (slot == 1 && cur > 0.25F && StartupFx.level() >= 2) {
         VertexConsumer glow = LateGlow.glow();
         int strands = Mth.clamp(Math.round((float)Math.sqrt(d.x * d.x + d.z * d.z) / 9.0F), 2, 5);
         for (int f = 0; f < strands; f++) {
            long seed = pos.asLong() * 31L + f;
            float period = 150.0F + 130.0F * Fx.hash(seed, 1);
            float turn = (time + period * Fx.hash(seed, 2)) / period;
            int cyc = Mth.floor(turn);
            float u = turn - cyc, env = Mth.square(Mth.sin(Mth.PI * u)), grow = Mth.clamp(u / 0.3F, 0.0F, 1.0F);
            double s0 = 2.0 * Fx.hash(seed, 10 + cyc), phi0 = (0.04 + 0.62 * Fx.hash(seed, 50 + cyc)) * Mth.HALF_PI, span = 0.22 + 0.4 * Fx.hash(seed, 90 + cyc);
            Vec3 last = null;
            int n = Math.round(18.0F * grow);
            for (int q = 0; q <= n; q++) {
               double tau = q / 18.0, phi = Math.min(phi0 + span * tau, Mth.HALF_PI * 0.985);
               if (!whole && (phi < lo || phi > hi)) {
                  last = null;
                  continue;
               }
               double s = Mth.clamp(s0 + 0.9 * DRIFT.noise(tau * 2.6 + cyc * 13.37, f * 7.31 + 0.5, (seed & 1023L) * 0.173), 0.0, 2.0);
               Vec3 p = dome.at(s, phi);
               if (last != null) {
                  float wide = Mth.clamp(0.006F * (float)p.distanceTo(cam), 0.12F, 1.0F);
                  float a = 0.55F * env * lineOut * (1.0F - 0.5F * (float)tau);
                  Fx.seg(glow, m, cam, last, p, wide, base, a);
                  Fx.seg(glow, m, cam, last, p, wide * 0.35F, WHITE, a);
               }
               last = p;
            }
         }
      }
   }

   private static void veilVertex(VertexConsumer g, Matrix4f m, float[] px, float[] py, float[] pz, float[] al, float[] wh, float[] hm, int k, float[] base, float[] hemCol) {
      // veins go toward white where they are strongest; the hem keeps its own colour (orange while INTRUDERS is on)
      float cr = Mth.lerp(hm[k], Mth.lerp(wh[k], base[0], 1.0F), hemCol[0]), cg = Mth.lerp(hm[k], Mth.lerp(wh[k], base[1], 1.0F), hemCol[1]),
         cb = Mth.lerp(hm[k], Mth.lerp(wh[k], base[2], 1.0F), hemCol[2]);
      g.addVertex(m, px[k], py[k], pz[k]).setColor(cr, cg, cb, Mth.clamp(al[k], 0.0F, 1.0F));
   }

   private static void drawNode(MachineModel.Node node, PoseStack ps, Ctx c, float glow, float[] tint) {
      String name = node.name;
      if (name != null) {
         if (name.startsWith("band_")) {
            int k = name.charAt(5) - '0';
            glow = c.band()[k];
            tint = c.bandTint()[k];
         } else if (name.startsWith("grade_")) {
            glow = c.grade()[name.charAt(6) - '0'];
            tint = WARD;
         } else if (name.equals("footstrip")) {
            glow = c.foot();
            tint = WARD;
         } else if (name.equals("coreglow")) {
            glow = c.core();
            tint = WARD;
         } else if (name.equals("beacon")) {
            glow = c.beacon();
            tint = c.beaconTint();
         } else if (name.equals("beaconamber")) {
            glow = c.amber();
            tint = WHITE;
         } else if (name.equals("beaconred")) {
            glow = c.red();
            tint = WHITE;
         } else if (name.equals("holdlamp")) {
            glow = c.holdLamp();
            tint = WHITE;
         }
      }
      ps.pushPose();
      ps.translate(node.px, node.py, node.pz);
      if (node.rx != 0.0F || node.ry != 0.0F || node.rz != 0.0F) {
         ps.mulPose(new Quaternionf().rotationXYZ(node.rx, node.ry, node.rz));
      }
      Clips.apply(name, ps);
      if ("collar_lo".equals(name)) {
         ps.mulPose(Axis.YP.rotation(c.yawLo()));
      } else if ("collar_hi".equals(name)) {
         ps.mulPose(Axis.YP.rotation(c.yawHi()));
      } else if ("crown".equals(name)) {
         ps.mulPose(Axis.YP.rotation(c.spin()));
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
            float lv = Mth.clamp(glow, 0.03F, 1.0F) * 255.0F;
            colour = 0xFF000000 | (int)(lv * tint[0]) << 16 | (int)(lv * tint[1]) << 8 | (int)(lv * tint[2]);
            light = 15728880;
         }
         for (int i = 0; i < 4; i++) {
            int o = q * 32 + i * 8;
            c.vc().addVertex(pose, v[o], v[o + 1], v[o + 2]).setColor(colour).setUv(v[o + 3], v[o + 4]).setOverlay(c.overlay()).setLight(light).setNormal(pose, v[o + 5], v[o + 6], v[o + 7]);
         }
      }
      for (MachineModel.Node child : node.children) {
         drawNode(child, ps, c, glow, tint);
      }
      ps.popPose();
   }

   /** A cable's run along the ground, worked out once and kept on the pylon: points (relative to the pylon's foot centre) and the light at each. */
   private record CablePath(BlockPos to, long madeAt, float[] pts, int[] light) {
   }

   private static final float CABLE = 0.11F;

   private static CablePath cable(WardPylonBlockEntity be, Object kept, BlockPos to, boolean console, long now) {
      CablePath old = kept instanceof CablePath c ? c : null;
      if (to == null) {
         return old;               // let go: the old run is drawn in
      }
      if (old != null && old.to().equals(to) && now - old.madeAt() < 100L && now >= old.madeAt()) {
         return old;
      }
      net.minecraft.world.level.Level lv = be.getLevel();
      BlockPos pos = be.getBlockPos();
      double dx = to.getX() - pos.getX(), dz = to.getZ() - pos.getZ(), dy = to.getY() - pos.getY();
      double len = Math.sqrt(dx * dx + dz * dz);
      if (len < 2.5) {
         return null;
      }
      double ux = dx / len, uz = dz / len;
      // off this foot at its shoulder, down to the ground, along it a block at a time, and up on to the other foot
      // (or the side of the console's desk)
      double endOff = console ? 0.58 : 1.2, endUp = console ? 0.34 : 0.42, downAt = console ? 0.95 : 1.65;
      java.util.List<double[]> run = new java.util.ArrayList<>();
      run.add(new double[]{1.2, 0.42});
      // 0.3.7.15 (owner: "the wires need to be less jumpy. Like some of them are just floating in the middle of the air
      // because the polygons and the faces are too sparse"): the ground is read every eighth of a block, not once a
      // block, and the cable keeps to it: level along each stretch, straight up or down at each step. Before, one
      // straight piece joined the ground a block apart, so over a step or a dip it cut across through the air
      double span = len - 1.65 - downAt;
      int n = Math.max(1, (int)Math.ceil(span * 8.0));
      BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
      double lastH = Double.NaN, lastS = 1.65;
      for (int i = 0; i <= n; i++) {
         double s = 1.65 + span * i / n;
         double x = pos.getX() + 0.5 + ux * s, z = pos.getZ() + 0.5 + uz * s;
         int y0 = pos.getY() + (int)Math.round(dy * s / len) + 3;
         double top = Double.NaN;
         for (int y = y0; y >= y0 - 9; y--) {
            q.set(Mth.floor(x), y, Mth.floor(z));
            net.minecraft.world.level.block.state.BlockState st = lv.getBlockState(q);
            if (st.isAir() || st.is(com.riftwalk.registry.ModBlocks.RIFT_STRUCTURE.get()) || st.is(com.riftwalk.registry.ModBlocks.RIFT_BODY.get())
               || st.is(net.minecraft.tags.BlockTags.LEAVES)) {
               continue;
            }
            net.minecraft.world.phys.shapes.VoxelShape sh = st.getCollisionShape(lv, q);
            if (!sh.isEmpty()) {
               top = y + sh.max(net.minecraft.core.Direction.Axis.Y) - pos.getY();
               break;
            }
         }
         double h = (Double.isNaN(top) ? dy * s / len : top) + CABLE * 0.5 + 0.01;
         if (Double.isNaN(lastH)) {
            run.add(new double[]{s, h});
         } else if (Math.abs(h - lastH) > 0.01) {
            // a step between the last reading and this one: along to it at the old height, then straight to the new
            double edge = (lastS + s) * 0.5;
            run.add(new double[]{edge, lastH});
            run.add(new double[]{edge, h});
         } else if (i == n) {
            run.add(new double[]{s, h});
         }
         lastH = h;
         lastS = s;
      }
      run.add(new double[]{len - endOff, dy + endUp});
      float[] pts = new float[run.size() * 3];
      int[] light = new int[run.size()];
      for (int i = 0; i < run.size(); i++) {
         double[] r = run.get(i);
         pts[i * 3] = (float)(ux * r[0]);
         pts[i * 3 + 1] = (float)r[1];
         pts[i * 3 + 2] = (float)(uz * r[0]);
         light[i] = LevelRenderer.getLightColor(lv, BlockPos.containing(pos.getX() + 0.5 + pts[i * 3], pos.getY() + r[1] + 0.3, pos.getZ() + 0.5 + pts[i * 3 + 2]));
      }
      return new CablePath(to.immutable(), now, pts, light);
   }

   /**
    * @param k    how much of the cable is paid out, from this pylon's end (0..1)
    * @param live 0..1: beads of light run along it
    * @param inward the beads run toward this pylon (the console's cable); otherwise away, on round the ring
    */
   private static void drawCable(CablePath path, PoseStack ps, VertexConsumer vc, int overlay, float k, float live, float time, Vec3 cam, boolean inward) {
      if (path == null || k <= 0.01F) {
         return;
      }
      float[] p = path.pts();
      int n = p.length / 3;
      float total = 0.0F;
      float[] at = new float[n];
      for (int i = 1; i < n; i++) {
         total += Mth.sqrt(Mth.square(p[i * 3] - p[i * 3 - 3]) + Mth.square(p[i * 3 + 1] - p[i * 3 - 2]) + Mth.square(p[i * 3 + 2] - p[i * 3 - 1]));
         at[i] = total;
      }
      Pose pose = ps.last();
      float reach = total * Mth.clamp(k, 0.0F, 1.0F);
      // dark rubber, tile 8 of the atlas
      float u0 = 0.002F, v0 = 2 * 0.125F + 0.002F, du = CABLE * 0.25F * 0.9F;
      for (int i = 1; i < n && at[i - 1] < reach; i++) {
         float f = Math.min(1.0F, (reach - at[i - 1]) / Math.max(1.0E-4F, at[i] - at[i - 1]));
         org.joml.Vector3f a = new org.joml.Vector3f(p[i * 3 - 3], p[i * 3 - 2], p[i * 3 - 1]);
         org.joml.Vector3f b = new org.joml.Vector3f(p[i * 3], p[i * 3 + 1], p[i * 3 + 2]).sub(a).mul(f).add(a);
         org.joml.Vector3f d = new org.joml.Vector3f(b).sub(a);
         float len = d.length();
         if (len < 1.0E-4F) {
            continue;
         }
         d.div(len);
         org.joml.Vector3f side = new org.joml.Vector3f(d).cross(Math.abs(d.y) > 0.9F ? new org.joml.Vector3f(1.0F, 0.0F, 0.0F) : new org.joml.Vector3f(0.0F, 1.0F, 0.0F)).normalize().mul(CABLE / 2.0F);
         org.joml.Vector3f upv = new org.joml.Vector3f(d).cross(side).normalize().mul(CABLE / 2.0F);
         org.joml.Vector3f[] c = {new org.joml.Vector3f(side).add(upv), new org.joml.Vector3f(side).sub(upv), new org.joml.Vector3f(side).negate().sub(upv), new org.joml.Vector3f(side).negate().add(upv)};
         float dv = Math.min(1.0F, len) * 0.125F * 0.95F;
         int l0 = path.light()[i - 1], l1 = path.light()[i];
         for (int e = 0; e < 4; e++) {
            org.joml.Vector3f c0 = c[e], c1 = c[(e + 1) % 4];
            org.joml.Vector3f nr = new org.joml.Vector3f(c0).add(c1).normalize();
            vc.addVertex(pose, a.x + c0.x, a.y + c0.y, a.z + c0.z).setColor(-1).setUv(u0, v0).setOverlay(overlay).setLight(l0).setNormal(pose, nr.x, nr.y, nr.z);
            vc.addVertex(pose, b.x + c0.x, b.y + c0.y, b.z + c0.z).setColor(-1).setUv(u0, v0 + dv).setOverlay(overlay).setLight(l1).setNormal(pose, nr.x, nr.y, nr.z);
            vc.addVertex(pose, b.x + c1.x, b.y + c1.y, b.z + c1.z).setColor(-1).setUv(u0 + du, v0 + dv).setOverlay(overlay).setLight(l1).setNormal(pose, nr.x, nr.y, nr.z);
            vc.addVertex(pose, a.x + c1.x, a.y + c1.y, a.z + c1.z).setColor(-1).setUv(u0 + du, v0).setOverlay(overlay).setLight(l0).setNormal(pose, nr.x, nr.y, nr.z);
         }
      }
      if (live > 0.05F && k > 0.98F && StartupFx.level() >= 1 && total > 1.0F) {
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = pose.pose();
         int beads = Math.max(1, (int)(total / 7.0F));
         for (int bd = 0; bd < beads; bd++) {
            float ph = (time * 0.35F / total + (float)bd / beads) % 1.0F;
            float s = (inward ? 1.0F - ph : ph) * total;
            Vec3 a = along(p, at, Math.max(0.0F, s - 0.3F)), b = along(p, at, Math.min(total, s + 0.3F));
            Fx.seg(g, m, cam, a.add(0.0, 0.03, 0.0), b.add(0.0, 0.03, 0.0), 0.16F, WARD, 0.6F * live);
            Fx.seg(g, m, cam, a.add(0.0, 0.03, 0.0), b.add(0.0, 0.03, 0.0), 0.06F, WHITE, 0.7F * live);
         }
      }
   }

   private static Vec3 along(float[] p, float[] at, float s) {
      int n = at.length;
      for (int i = 1; i < n; i++) {
         if (s <= at[i] || i == n - 1) {
            float f = Mth.clamp((s - at[i - 1]) / Math.max(1.0E-4F, at[i] - at[i - 1]), 0.0F, 1.0F);
            return new Vec3(Mth.lerp(f, p[i * 3 - 3], p[i * 3]), Mth.lerp(f, p[i * 3 - 2], p[i * 3 + 1]), Mth.lerp(f, p[i * 3 - 1], p[i * 3 + 2]));
         }
      }
      return new Vec3(p[0], p[1], p[2]);
   }

   @Override
   public boolean shouldRenderOffScreen(WardPylonBlockEntity be) {
      return true;
   }

   @Override
   public int getViewDistance() {
      return 320;       // 2.162: the veil is seen from far off
   }

   @Override
   public AABB getRenderBoundingBox(WardPylonBlockEntity be) {
      BlockPos p = be.getBlockPos();
      // its half of each line of light reaches half way to a neighbour (they may be 64 apart since 2.160)
      double r = be.mode() == WardPylonBlockEntity.IN || be.mode() == WardPylonBlockEntity.AWAKE ? 34.0 : 2.0;
      AABB box = new AABB(p.getX() - r, p.getY() - 1, p.getZ() - r, p.getX() + 1 + r, p.getY() + 10, p.getZ() + 1 + r);
      // 2.159: its cables are part of it, all the way to the next pylon and (for the console's nearest) the console
      if (be.cableTo() != null) {
         box = box.minmax(new AABB(be.cableTo()).inflate(1.0, 9.0, 1.0));
      }
      if (be.feeder()) {
         box = box.minmax(new AABB(be.console()).inflate(1.0, 9.0, 1.0));
      }
      // 2.162: its piece of the veil reaches from its lines up over the middle of the ring
      if (be.domeR > 0.0F && (be.curtain > 0.0F || be.curtainO > 0.0F)) {
         double reach = be.domeR + 2.0;
         box = box.minmax(new AABB(be.domeX - reach, be.domeY - 2.0, be.domeZ - reach, be.domeX + reach, be.domeY + veilHeight(be.domeR) + 2.0, be.domeZ + reach));
      }
      return box;
   }
}
