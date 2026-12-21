package com.riftwalk.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftGateBlockEntity;
import com.riftwalk.machine.RiftGateBlockEntity.State;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * 2.161: the Rift Gate. The model is tools/rift_gate_model.py, its clips Blender keyframes baked by clip_author.py
 * (the contract is in docs/references/rift_gate_function_sheet.md; what the art agent changed is in
 * docs/rift_gate_model_notes.md). The model's origin is the middle of the platform's top, +z the gate's front.
 *
 * Everything drawn comes from the gate's real progress (RiftGateBlockEntity: power, link, open, clear, in clip frames,
 * carried on from what the server last sent), so a step turned round part-way runs back from where it stands:
 *   power   the capacitor stacks rise a stage at a time (their glow rings follow the curve caps), the fans run up,
 *           the vanes make their test movement and settle ajar, the lamp strips climb (curve strips)
 *   link    three stops, a pair of shoes driven home and pinned at each; the index ring is turned here by the clip's
 *           curve turn, and the four pinions with it (six times as fast, the other way)
 *   open    the eight emitter arms unfold, charge (curve charge) and fire; the portal follows the clip's curves
 *           beam, spark, zip, rip, flood, billow, depth, veins (GatePortal draws it)
 *   clear   booms raised, semaphore arms dropped
 *   vent, safety   switched: eased a frame a tick by the gate itself, so neither jumps
 *   break   on top of power 100, link 240, open 240, safety 10; recover on top of power 100 alone, from where break ends
 * 2.163 (the revamp, docs/references/rift_gate_revamp_sheet.md): the nodes are found by name as the model is walked,
 * so a model without one of them simply does not draw it, and a clip or a curve that is missing (or is not the length
 * the contract gives) falls back to the sheet's own frames.
 * The field's two bands, the portal, the gold arc and the vanes' wisps are drawn in the glow pass (no depth written:
 * what glows behind the membrane is still seen through it).
 */
public class RiftGateRenderer implements BlockEntityRenderer<RiftGateBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/rift_gate.json");
   /**
    * 2.170: the supersized gate's own model (tools/rift_gate_large_model.py): the same machine, nodes and clip names,
    * built at its own size with the detail that size wants, drawn at scale 1. Everything in the glow pass (the portal,
    * the field's bands, the gold arc, the wisps) is still drawn in the small model's space scaled 13/7, as before: the
    * large model's opening, ring and arms are the small model's times 13/7 exactly, so they line up. If the large
    * model cannot be read, the small one is drawn scaled, as in 2.166.
    */
   private static final java.util.Map<Long, long[]> LIT_HELD = new java.util.HashMap<>();
   public static final ResourceLocation MODEL_LARGE = RiftWalkMod.id("machine/rift_gate_large.json");
   private static final float[] VIOLET = {0.62F, 0.36F, 1.0F}, PALE = {0.84F, 0.72F, 1.0F}, WHITE = {1.0F, 1.0F, 1.0F}, GOLD = {1.0F, 0.84F, 0.36F},
      ORANGE = {1.0F, 0.56F, 0.16F}, HOT = {1.0F, 0.93F, 0.72F}, LAMP = {1.0F, 0.95F, 0.82F};

   public RiftGateRenderer(Context var1) {
   }

   /**
    * What the effects need to know of the model: the opening's right-hand edge from the deck up ({across, up} points),
    * the ring's axis, the index ring's radius and the depth of its outer face, where the vanes are (six a side; a
    * model with fewer leaves the rest null), the tip of each emitter arm in the arm's own space (gate.emit_tip) and
    * the opening as the portal wants it (the edge, and the emitter tips' hold places from gate.emit_hold). Read from
    * the model's "gate" block and its node tree; anything missing falls back to the reference's shape.
    */
   private record Shape(MachineModel.Aux model, float[][] edge, float[] ringAt, float ringR, float ringZ, float[][] vanes, int pumpAxis, float[][] tipLocal, GatePortal.Shape portal) {
   }

   private static final int VANES = 12, ARMS = 8;

   /** A list of points from the model's "gate" block: [[x, y, z], ...], or one [x, y, z] meant for every arm. */
   private static float[][] points(JsonObject g, String key, int n) {
      if (!g.has(key) || !g.get(key).isJsonArray()) {
         return null;
      }
      JsonArray a = g.getAsJsonArray(key);
      float[][] out = new float[n][];
      if (a.size() > 0 && a.get(0).isJsonPrimitive()) {
         float[] one = new float[a.size()];
         for (int i = 0; i < one.length; i++) {
            one[i] = a.get(i).getAsFloat();
         }
         if (one.length < 2) {
            return null;
         }
         java.util.Arrays.fill(out, one);
         return out;
      }
      for (int k = 0; k < n && k < a.size(); k++) {
         if (a.get(k).isJsonArray()) {
            JsonArray c = a.get(k).getAsJsonArray();
            if (c.size() >= 2) {
               out[k] = new float[c.size()];
               for (int i = 0; i < c.size(); i++) {
                  out[k][i] = c.get(i).getAsFloat();
               }
            }
         }
      }
      return out;
   }

   private static Shape shape;

   /**
    * 2.165 (owner: the gate keeps a track under it): in each column of the opening's bottom row with train track
    * running up to it (or that the gate was built over), a plain piece of that track is drawn in the opening, so the
    * line runs on through the gate. The cell itself is the gate's (its threshold, the train portal).
    */
   private static void drawPlaneRails(RiftGateBlockEntity be, BlockPos pos, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      net.minecraft.world.level.Level lv = be.getLevel();
      net.minecraft.core.Direction f = be.facing();
      int cols = be.shape().openHalf[0];
      for (int a = -cols; a <= cols; a++) {
         BlockState st = be.planeRails().get(a);
         if (st == null) {
            for (int side = -1; side <= 1 && st == null; side += 2) {
               st = com.riftwalk.compat.create.CreateHook.straightTrack(lv.getBlockState(pos.offset(com.riftwalk.machine.GateShape.turn(a, 1, side, f))), f);
            }
         } else {
            st = com.riftwalk.compat.create.CreateHook.straightTrack(st, f);
         }
         if (st == null) {
            continue;
         }
         BlockPos c = com.riftwalk.machine.GateShape.turn(a, 1, 0, f);
         ps.pushPose();
         ps.translate(c.getX(), c.getY(), c.getZ());
         Minecraft.getInstance().getBlockRenderer().renderSingleBlock(st, ps, buffers, net.minecraft.client.renderer.LevelRenderer.getLightColor(lv, pos.offset(c)), overlay);
         ps.popPose();
      }
   }

   /** 2.164: the opening's portal shape, for the corridor's mouths (CorridorMouthRenderer); null until the model is read. */
   @javax.annotation.Nullable
   public static GatePortal.Shape portalShape() {
      MachineModel.Aux model = MachineModel.aux(MODEL);
      return model == null ? null : shape(model).portal();
   }

   private static Shape shape(MachineModel.Aux model) {
      if (shape != null && shape.model() == model) {
         return shape;         // the model is read again after a resource reload, and this with it
      }
      float[][] edge = {{3.5F, 0.0F}, {3.5F, 4.0F}, {1.5F, 7.0F}, {0.0F, 7.0F}};
      float ringR = 5.2F, ringZ = 1.56F;
      int pumpAxis = 2;         // the pump shafts lie through the buttresses, front to back
      float[] centre = null;
      float[][] tipLocal = null, hold = null;
      try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(MODEL)) {
         JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
         if (o.has("gate")) {
            JsonObject g = o.getAsJsonObject("gate");
            if (g.has("opening")) {
               // the cells of the opening: upright as far as the bottom of the last full-width row, then a straight chamfer to the top row's width
               Map<Integer, Float> half = new HashMap<>();
               int rows = 0;
               for (JsonElement e : g.getAsJsonArray("opening")) {
                  JsonArray c = e.getAsJsonArray();
                  int row = Math.round(c.get(1).getAsFloat());
                  half.merge(row, Math.abs(c.get(0).getAsFloat()) + 0.5F, Float::max);
                  rows = Math.max(rows, row + 1);
               }
               if (rows > 1 && half.containsKey(0) && half.containsKey(rows - 1)) {
                  int full = 0;
                  for (int k = 0; k < rows; k++) {
                     if (half.getOrDefault(k, 0.0F) >= half.get(0)) {
                        full = k;
                     }
                  }
                  edge = new float[][]{{half.get(0), 0.0F}, {half.get(0), full}, {half.get(rows - 1), rows}, {0.0F, rows}};
               }
            }
            if (g.has("outline")) {
               // the opening's true outline, all the way round: its right-hand half, from the sill up, closed on the centre line
               java.util.List<float[]> pts = new java.util.ArrayList<>();
               for (JsonElement e : g.getAsJsonArray("outline")) {
                  JsonArray c = e.getAsJsonArray();
                  if (c.get(0).getAsFloat() > 0.0F) {
                     pts.add(new float[]{c.get(0).getAsFloat(), c.get(1).getAsFloat()});
                  }
               }
               pts.sort((p, q) -> p[1] != q[1] ? Float.compare(p[1], q[1]) : Float.compare(q[0], p[0]));
               if (pts.size() >= 2) {
                  pts.add(new float[]{0.0F, pts.get(pts.size() - 1)[1]});
                  edge = pts.toArray(new float[0][]);
               }
            }
            ringR = g.has("ring_r") ? g.get("ring_r").getAsFloat() : ringR;
            ringZ = g.has("ring_z") ? g.get("ring_z").getAsFloat() : ringZ;
            if (g.has("centre")) {
               JsonArray c = g.getAsJsonArray("centre");
               centre = new float[]{c.get(0).getAsFloat(), c.get(1).getAsFloat(), c.get(2).getAsFloat()};
            }
            if (g.has("pump_axis")) {
               String ax = g.get("pump_axis").getAsString();
               pumpAxis = ax.equals("x") ? 0 : (ax.equals("z") ? 2 : 1);
            }
            tipLocal = points(g, "emit_tip", ARMS);
            hold = points(g, "emit_hold", ARMS);
         }
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't read the Rift Gate's shape from its model ({}); using the reference's", t.toString());
      }
      Map<String, float[]> at = new HashMap<>();
      locate(model.root(), 0.0F, 0.0F, 0.0F, at);
      float[] ringAt = at.getOrDefault("index", new float[]{0.0F, 3.5F, 0.0F});
      if (centre != null) {
         ringAt = centre;
      }
      float[][] vanes = new float[VANES][];
      for (int k = 0; k < VANES; k++) {
         vanes[k] = at.get("vane_" + (k < VANES / 2 ? "l_" : "r_") + k % (VANES / 2));
      }
      shape = new Shape(model, edge, ringAt, ringR, ringZ, vanes, pumpAxis, tipLocal, GatePortal.shape(edge, ringAt[1], hold));
      return shape;
   }

   /** Where each named node's own origin is, in model space (the nodes the effects hang on are not under turned parents). */
   private static void locate(MachineModel.Node node, float x, float y, float z, Map<String, float[]> out) {
      x += node.px;
      y += node.py;
      z += node.pz;
      if (node.name != null) {
         out.putIfAbsent(node.name, new float[]{x, y, z});
      }
      for (MachineModel.Node child : node.children) {
         locate(child, x, y, z, out);
      }
   }

   /**
    * What the walk over the model's nodes needs. cap: the six capacitor rings (left 0..2, right 3..5); emit: the eight
    * emitter tips; tips: filled in by the walk with each arm's tip as it is posed (model space), for the beams.
    */
   private record Ctx(VertexConsumer vc, int light, int overlay, float base, float[] strip, float[] inset, float band, float safe, float dump, float[] dumpTint, float index,
                      float pump, int pumpAxis, float[] cap, float[] emit, float[] emitTint, float coil, float[] coilTint, float fan, Matrix4f toModel, float[][] tipLocal,
                      float[][] tips) {
   }

   /** A clip's named curve, or the sheet's own window for it (a smooth ramp between two frames) if the clip does not have it. */
   private static float cv(Clips.Clip clip, String name, float frame, float from, float to) {
      return Clips.curve(clip, name, frame, smooth((frame - from) / (to - from)));
   }

   /** The clip, if it is the length the contract gives; otherwise nothing, and its curves fall back to the sheet's frames. */
   private static Clips.Clip sized(Clips.Clip clip, int ticks) {
      return clip != null && clip.frames() == ticks + 1 ? clip : null;
   }

   private static float smooth(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   /** The clip by name if it is the length the contract gives, or null: its curves then fall back to the sheet's own frames. */
   public static Clips.Clip clip(String name, int ticks) {
      return sized(Clips.get(MODEL, name), ticks);
   }

   /** 2.170: the same, from the clips of the model this gate is drawn with (the supersized gate's own, if it has them). */
   public static Clips.Clip clip(RiftGateBlockEntity be, String name, int ticks) {
      return sized(Clips.get(clipsOf(be), name), ticks);
   }

   /** 2.170: whose clips a gate plays: the supersized gate its own model's, once that model is there. */
   private static ResourceLocation clipsOf(RiftGateBlockEntity be) {
      return be.shape().large && MachineModel.aux(MODEL_LARGE) != null ? MODEL_LARGE : MODEL;
   }

   private static float ramp(float f, float from, float to) {
      return smooth((f - from) / (to - from));
   }

   /** The link clip's curve turn, or the sheet's (0 to 0.6 over 4-56, back to 0.3 over 84-132, on to 1.0 over 160-212). */
   public static float turn(Clips.Clip link, float f) {
      return Clips.curve(link, "turn", f, 0.6F * ramp(f, 4.0F, 56.0F) - 0.3F * ramp(f, 84.0F, 132.0F) + 0.7F * ramp(f, 160.0F, 212.0F));
   }

   /** The power clip's curve fan (0 to 1 over 30-90), at this frame of the power clip. */
   public static float fanAt(float power) {
      return Mth.clamp(cv(clip("power", RiftGateBlockEntity.T_POWER), "fan", power, 30.0F, 90.0F), 0.0F, 1.0F);
   }

   /** 2.170: the same for this gate's own clips. */
   public static float fanAt(RiftGateBlockEntity be, float power) {
      return Mth.clamp(cv(clip(be, "power", RiftGateBlockEntity.T_POWER), "fan", power, 30.0F, 90.0F), 0.0F, 1.0F);
   }

   // one gate is drawn at a time, on the render thread
   private static final GatePortal.Look LOOK = new GatePortal.Look();

   @Override
   public void render(RiftGateBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      if (!InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (!be.formed() || be.getLevel() == null) {
         return;
      }
      MachineModel.Aux model = MachineModel.aux(MODEL);
      if (model == null) {
         return;
      }
      Shape sh = shape(model);
      // 2.170: the supersized gate's own model, its own clips, and its pace (a frame of its time-driven clips is SLOW ticks)
      MachineModel.Aux big = be.shape().large ? MachineModel.aux(MODEL_LARGE) : null;
      ResourceLocation clips = big != null ? MODEL_LARGE : MODEL;
      float pace = be.shape().large ? 1.0F / RiftGateBlockEntity.SLOW : 1.0F;
      BlockPos pos = be.getBlockPos();
      double camDist = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos));
      LOD_MIN = camDist > 80.0 ? 0.5F : (camDist > 40.0 ? 0.25F : 0.0F);
      drawPlaneRails(be, pos, ps, buffers, light, overlay);
      long now = be.getLevel().getGameTime();
      float time = (float)(now % 240000L) + pt;
      float a = Math.max(0.0F, (float)(now - be.stateAt()) + pt);
      float af = a * pace;           // 2.170: the same, in frames of the gate's time-driven clips
      State st = be.state();
      boolean broken = st == State.BROKEN, recovering = st == State.RECOVERING;

      // the clips as they are posed (a clip of another length is still played, clamped, so an older model keeps moving),
      // and the same clips for their curves only if they are the contract's length
      Clips.Clip cPower = Clips.get(clips, "power"), cLink = Clips.get(clips, "link"), cOpen = Clips.get(clips, "open"), cClear = Clips.get(clips, "clear"),
         cVent = Clips.get(clips, "vent"), cSafety = Clips.get(clips, "safety"), cBreak = Clips.get(clips, "break"), cRecover = Clips.get(clips, "recover");
      Clips.Clip kPower = sized(cPower, RiftGateBlockEntity.T_POWER), kLink = sized(cLink, RiftGateBlockEntity.T_LINK), kOpen = sized(cOpen, RiftGateBlockEntity.T_OPEN),
         kSafety = sized(cSafety, 10), kBreak = sized(cBreak, RiftGateBlockEntity.T_BREAK), kRecover = sized(cRecover, RiftGateBlockEntity.T_RECOVER);

      // ---- how far each movement has got. A wreck holds the pose the break clip was made on; recovery starts from the same pose and ends powered and at rest
      float power = be.power(pt), link = be.link(pt), open = be.open(pt), clear = be.clear(pt);
      float safe = Mth.lerp(pt, be.safeKO, be.safeK), ventK = Mth.lerp(pt, be.ventKO, be.ventK);
      float strain = Mth.lerp(pt, be.strainCO, be.strainC), field = Mth.lerp(pt, be.fieldCO, be.fieldC);
      float brk = broken ? Math.min(af, RiftGateBlockEntity.T_BREAK) : -1.0F, rec = recovering ? Math.min(af, RiftGateBlockEntity.T_RECOVER) : -1.0F;
      if (broken) {
         power = RiftGateBlockEntity.T_POWER;
         link = RiftGateBlockEntity.T_LINK;
         open = RiftGateBlockEntity.T_OPEN;
         clear = 0.0F;
         safe = 10.0F;
         ventK = 0.0F;
      } else if (recovering) {
         power = RiftGateBlockEntity.T_POWER;
         link = open = clear = safe = ventK = 0.0F;
      }
      // the vanes breathe with the strain while the sheet stands in the opening and they are free to (it comes in as
      // the sheet floods and goes as the locking bars slide across, so it never starts or stops in one frame)
      float breathe = broken || recovering ? 0.0F
         : ramp(open, 178.0F, 214.0F) * (1.0F - safe / 10.0F) * (1.5F + 5.0F * strain) * (0.5F + 0.5F * Mth.sin(time * 0.07F));
      float vent = Mth.clamp(ventK + breathe, 0.0F, 20.0F);

      // ---- light
      // a break puts the lamps out over a few ticks, not in one frame
      float out = broken ? Mth.clamp(1.0F - brk / 8.0F, 0.0F, 1.0F) : 1.0F;
      float strips = broken ? out : (recovering ? cv(kRecover, "strips", rec, 0.0F, RiftGateBlockEntity.T_RECOVER) : cv(kPower, "strips", power, 4.0F, 96.0F));
      float[] strip = new float[8];
      for (int k = 0; k < 8; k++) {
         // from the track outward along the plinth, then up the buttresses to the crown, one after another
         strip[k] = 0.9F * Mth.clamp(strips * 8.0F - k, 0.0F, 1.0F);
      }
      float[] inset = new float[6];
      for (int k = 0; k < 6; k++) {
         // (review B4) the insets are lamps like the rest: a dark gate with its link left made shows none. Each pair's
         // lights from its hit (72, 148, 228) over eight frames
         float hit = 72.0F + 76.0F * (k % 3);
         inset[k] = recovering ? 0.0F : 0.95F * out * Mth.clamp(power / 12.0F, 0.0F, 1.0F) * cv(kLink, "inset_" + k % 3, link, hit, hit + 8.0F);
      }
      if (broken) {
         // the shoe that let go: its inset gutters, slowly and unevenly, and is out when the wreck has cooled
         float cool = Mth.clamp(1.0F - a / RiftGateBlockEntity.T_COOL, 0.0F, 1.0F);
         inset[1] = Math.max(inset[1], (1.0F - out) * cool * (0.25F + 0.55F * Fx.hash(pos.asLong(), (int)(now / 7L))));
      }
      float bandRun = be.linkedAt == Long.MIN_VALUE ? 99.0F : ((float)(now - be.linkedAt) + pt) * pace;
      float band = Mth.lerp(pt, be.bandKO, be.bandK) * (0.3F + 0.6F * Mth.clamp(1.0F - (bandRun - 24.0F) / 20.0F, 0.0F, 1.0F) * (bandRun < 44.0F ? 1.0F : 0.0F));
      float safeGlow = recovering ? 0.0F : Clips.curve(kSafety, "lamp", safe, safe / 10.0F) * Mth.clamp(power, 0.0F, 1.0F)
         * (broken ? Math.max(out, 0.15F * Mth.clamp(1.0F - a / RiftGateBlockEntity.T_COOL, 0.0F, 1.0F)) : 1.0F);
      // the dump bars: dull orange while the vanes vent, yellow-white through the warning, and cooling back through orange
      // in the wreck. Their heat is eased by the gate (heatK), so it neither comes nor goes in one frame
      float dump = Mth.lerp(pt, be.heatKO, be.heatK);
      float[] dumpTint = Fx.mix(ORANGE, HOT, (dump - 0.55F) / 0.45F);
      float base = 0.03F + 0.55F * strips;

      // the capacitor rings: each lights as its stage seats (curve caps), then pulses slowly while the gate is powered;
      // out with the lamps in a wreck, climbing again with the recovery
      float caps = broken ? out : (recovering ? cv(kRecover, "caps", rec, 100.0F, 180.0F) : cv(kPower, "caps", power, 8.0F, 48.0F));
      float[] cap = new float[6];
      for (int k = 0; k < 6; k++) {
         cap[k] = 0.85F * Mth.clamp(caps * 3.0F - k % 3, 0.0F, 1.0F) * (0.85F + 0.15F * Mth.sin(time * 0.04F + k * 0.9F));
      }
      // the emitter tips: a glimmer as each arm unfolds, brightening with the charge, then breathing while they hold the
      // sheet; violet toward white as they charge, toward orange in a warning. Out with the lamps in a wreck
      float charge = cv(kOpen, "charge", open, 80.0F, 120.0F);
      float lobes = Mth.lerp(pt, be.lobeKO, be.lobeK);      // (review B5) eased on the block entity: in over three seconds and out again, never switched
      float[] emit = new float[ARMS];
      for (int k = 0; k < ARMS; k++) {
         float unfold = ramp(open, 10.0F + 8.0F * k, 24.0F + 8.0F * k);
         emit[k] = out * Mth.clamp(power / 12.0F, 0.0F, 1.0F) * Math.min(1.0F, 0.15F * unfold + 0.85F * charge * (0.82F + 0.18F * Mth.sin(time * 0.09F + k * 0.8F)));
      }
      float[] emitTint = Fx.mix(Fx.mix(VIOLET, PALE, charge), ORANGE, 0.7F * lobes);
      // the stator's coils: lit by the field (which goes with the power), toward orange past the mark
      float past = Mth.clamp(field - RiftGateBlockEntity.MARK, 0.0F, 1.0F);
      float coil = out * Mth.clamp(field / RiftGateBlockEntity.MARK, 0.0F, 1.0F) * (0.7F + 0.1F * Mth.sin(time * 0.05F) + 0.2F * past);
      float[] coilTint = Fx.mix(VIOLET, ORANGE, 0.6F * past);

      // ---- the index ring: turned to the other gate's bearing by the link (three stops, reversing between them), creeping
      // while open; a break slews it a third of a turn and jams it there; recovery rolls it back to its parked mark
      float bearing = be.bearing() + be.creep(pt);
      float index = turn(kLink, link) * bearing;
      if (broken) {
         index = bearing + Clips.curve(kBreak, "slew", brk, ramp(brk, 0.0F, 30.0F)) * Mth.TWO_PI / 3.0F;
      } else if (recovering) {
         // the recover clip carries both back: the angle is bearing x turn + a third of a turn x slew
         float back = 1.0F - ramp(rec, 78.0F, 166.0F);
         index = bearing * Clips.curve(kRecover, "turn", rec, back) + Mth.TWO_PI / 3.0F * Clips.curve(kRecover, "slew", rec, back);
      }

      // lit by the brightest of the air round it, so one block set against it does not darken the whole gate
      int lit = 0, sky = 0;
      for (BlockPos q : new BlockPos[]{pos.offset(0, 2, 0), pos.offset(4, 5, 4), pos.offset(-4, 5, -4), pos.offset(4, 5, -4), pos.offset(-4, 5, 4), pos.above(13)}) {
         int l = LevelRenderer.getLightColor(be.getLevel(), q);
         lit = Math.max(lit, l & 0xFFFF);
         sky = Math.max(sky, l >> 16 & 0xFFFF);
      }
      // 0.3.7.10 (owner: "the blinking that ... makes it look like the entire gate is being lit up and unlit"): a lamp
      // blinking beside the gate (its own lane lamp, a warning light on a buttress) changed the block light at these
      // points and the whole model went bright and dim with it. The block light now holds its brightest reading for
      // two seconds, so a blink no longer reaches the gate; a lamp put out for good still darkens it.
      long litKey = pos.asLong();
      long litNow = be.getLevel().getGameTime();
      long[] held = LIT_HELD.get(litKey);
      if (held == null || lit >= held[0] || litNow >= held[1] || litNow < held[1] - 40L) {
         held = new long[]{lit, litNow + 40L};
         LIT_HELD.put(litKey, held);
      }
      lit = (int)held[0];
      lit |= sky << 16;

      ps.pushPose();
      ps.translate(0.5, 1.0, 0.5);
      ps.mulPose(Axis.YP.rotationDegrees(-be.facing().toYRot()));
      // 2.166: the supersized gate is the same model drawn 13/7 the size, all but its desk (drawn at its own size at the
      // platform's front left corner, where its consoles stand)
      com.riftwalk.machine.GateShape gs = be.shape();
      float gk = gs.scale;
      if (gk != 1.0F) {
         ps.scale(gk, gk, gk);
      }
      // 2.170: the supersized gate's own model has its desk where it stands; the 2.166 fallback (the small model scaled) moves it there
      DESK_SCALE = big != null ? 1.0F : gk;
      DESK_DX = -(gs.halfAlong - 7);
      DESK_DZ = gs.halfDeep - 3;
      Matrix4f toModel = new Matrix4f(ps.last().pose()).invert();
      float[][] tips = new float[ARMS][];
      Clips.begin(cPower, power);
      Clips.add(cLink, link, 1.0F);
      Clips.add(cOpen, open, 1.0F);
      Clips.add(cClear, clear, 1.0F);
      Clips.add(cVent, vent, 1.0F);
      Clips.add(cSafety, safe, 1.0F);
      if (broken) {
         Clips.add(cBreak, brk, 1.0F);
      }
      if (recovering) {
         Clips.add(cRecover, rec, 1.0F);
      }
      if (big != null) {
         // drawn at its own size: the 13/7 the glow pass uses is undone for the mesh. toModel was taken before, so the
         // arms' tips come out in the small model's space, where the beams and the portal are drawn
         ps.pushPose();
         ps.scale(1.0F / gk, 1.0F / gk, 1.0F / gk);
      }
      drawNode(big != null ? big.root() : model.root(), ps, new Ctx(buffers.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS)), lit, overlay, base, strip, inset, band, safeGlow, dump, dumpTint,
         index, Mth.lerp(pt, be.pumpO, be.pump), sh.pumpAxis(), cap, emit, emitTint, coil, coilTint, Mth.lerp(pt, be.fanO, be.fan), toModel, big != null ? largeTips(sh.tipLocal(), gk) : sh.tipLocal(), tips), base, WHITE);
      if (big != null) {
         ps.popPose();
      }
      Clips.end();

      if (StartupFx.level() >= 1) {
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = ps.last().pose();
         // inside the turned pose the camera has to be turned back, or the strokes face the wrong way for an east or west gate
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5)
            .yRot(be.facing().toYRot() * Mth.DEG_TO_RAD).scale(1.0 / gk);
         float[][] edge = sh.edge();
         float sill = edge[0][1], top = edge[edge.length - 1][1];

         // ---- the field: two violet bands on the ring's inner face, from the sill up both sides, meeting at the crown at the mark
         if (field > 0.01F) {
            float total = 0.0F;
            for (int i = 1; i < edge.length; i++) {
               total += Mth.sqrt(Mth.square(edge[i][0] - edge[i - 1][0]) + Mth.square(edge[i][1] - edge[i - 1][1]));
            }
            float reach = total * Mth.clamp(field / RiftGateBlockEntity.MARK, 0.0F, 1.0F);
            float[] col = Fx.mix(VIOLET, ORANGE, 0.6F * past);
            float al = 0.6F + 0.1F * Mth.sin(time * 0.06F) + 0.25F * past;
            for (int side = -1; side <= 1; side += 2) {
               float done = 0.0F;
               for (int i = 1; i < edge.length && done < reach; i++) {
                  float len = Mth.sqrt(Mth.square(edge[i][0] - edge[i - 1][0]) + Mth.square(edge[i][1] - edge[i - 1][1]));
                  float f = Math.min(1.0F, (reach - done) / Math.max(1.0E-4F, len));
                  // a hair inside the ring's face, so the band lies on it
                  Vec3 p0 = new Vec3(side * Math.max(0.0F, edge[i - 1][0] - 0.07F), Math.min(edge[i - 1][1], top - 0.07F), 0.0);
                  Vec3 p1 = new Vec3(side * Math.max(0.0F, Mth.lerp(f, edge[i - 1][0], edge[i][0]) - 0.07F), Math.min(Mth.lerp(f, edge[i - 1][1], edge[i][1]), top - 0.07F), 0.0);
                  Fx.seg(g, m, cam, p0, p1, 0.5F, col, al * 0.75F);
                  Fx.seg(g, m, cam, p0, p1, 0.14F, PALE, al);
                  done += len;
               }
            }
         }

         // ---- the portal: everything in the opening, from the open clip's curves (GatePortal)
         GatePortal.Look p = LOOK;
         p.charge = charge * (1.0F - ramp(open, 120.0F, 128.0F));        // the gathering strokes at the tips, until the beams fire
         p.beam = Clips.curve(kOpen, "beam", open, ramp(open, 120.0F, 124.0F) * (1.0F - ramp(open, 150.0F, 165.0F)));
         p.beamRising = open <= 137.0F;
         p.spark = cv(kOpen, "spark", open, 122.0F, 134.0F);
         p.zip = cv(kOpen, "zip", open, 134.0F, 154.0F);
         p.rip = cv(kOpen, "rip", open, 154.0F, 184.0F);
         p.flood = cv(kOpen, "flood", open, 178.0F, 214.0F);
         p.billow = Clips.curve(kOpen, "billow", open, ramp(open, 178.0F, 188.0F) * (1.0F - ramp(open, 188.0F, 206.0F)));
         p.depth = cv(kOpen, "depth", open, 196.0F, 236.0F);
         p.veins = cv(kOpen, "veins", open, 206.0F, 236.0F);
         p.lobes = lobes;
         // the break: the sheet tears from the top and is gone (curve tear, 1 to 0)
         p.cut = broken ? Mth.clamp(Clips.curve(kBreak, "tear", brk, 1.0F - ramp(brk, 0.0F, 16.0F)), 0.0F, 1.0F) : 1.0F;
         p.strain = strain;
         p.move = Mth.lerp(pt, be.edgeKO, be.edgeK);
         p.time = time;
         p.cam = cam;
         p.tips = tips;
         for (int k = 0; k < 4; k++) {
            long at = be.rippleAt(k);
            p.rippleAge[k] = at == Long.MIN_VALUE ? -1.0F : Math.max(0.0F, (float)(now - at) + pt);
            p.rippleX[k] = be.rippleA(k) / be.shape().scale;
            p.rippleY[k] = Mth.clamp((be.rippleH(k) + 0.9F) / be.shape().scale, sill + 0.3F, top - 0.3F);
         }
         p.level = StartupFx.level();
         p.wx = pos.getX() + 0.5;
         p.wy = pos.getY() + 1.0;
         p.wz = pos.getZ() + 0.5;
         p.seed = pos.asLong();
         GatePortal.draw(sh.portal(), p, m);

         // ---- the gold band that runs once round the fixed ring when the sixth shoe latches (it then holds dim on the model)
         if (bandRun < 24.0F && !broken) {
            float ang = Mth.HALF_PI - Mth.TWO_PI * bandRun / 24.0F;
            // (review D5) the arc grows from nothing as it sets off and fades as it comes home
            float arcLen = 0.9F * Mth.clamp(bandRun / 5.0F, 0.0F, 1.0F), arcA = 0.8F * Mth.clamp((24.0F - bandRun) / 6.0F, 0.0F, 1.0F);
            Vec3 c = new Vec3(sh.ringAt()[0], sh.ringAt()[1], 0.0);
            for (int side = -1; side <= 1; side += 2) {
               Fx.ring(g, m, cam, c.add(0.0, 0.0, side * sh.ringZ()), new Vec3(1, 0, 0), new Vec3(0, 1, 0), sh.ringR(), 0.3F, GOLD, arcA, ang, arcLen);
            }
         }

         // ---- venting: wisps of violet along the vanes
         float wisp = Mth.clamp(ventK / 20.0F, 0.0F, 1.0F);
         if (wisp > 0.02F) {
            for (int k = 0; k < VANES; k++) {
               float[] v = sh.vanes()[k];
               if (v == null) {
                  continue;
               }
               float away = Math.signum(v[0]);
               int n = StartupFx.level() >= 2 ? 3 : 2;
               for (int i = 0; i < n; i++) {
                  float ph = (time * 0.035F + Fx.hash(k * 7L + i, 2)) % 1.0F;
                  float z = (Fx.hash(k * 11L + i, 5) - 0.5F) * 1.6F;
                  Vec3 p0 = new Vec3(v[0] + away * (0.1F + 0.5F * ph), v[1] + 0.1F + 0.5F * ph, v[2] + z);
                  Vec3 p1 = p0.add(away * 0.45F, 0.55F, 0.05F * Mth.sin(time * 0.05F + i));
                  Fx.taper(g, m, cam, p0, p1, 0.12F, 0.02F, VIOLET, 0.45F * wisp * Mth.sin(ph * Mth.PI));
               }
            }
         }
      }
      ps.popPose();
   }

   private static float[][] largeTips, largeTipsOf;

   /** 2.170: each arm's tip in the supersized model's arm space: the small model's, times the gate's scale (its arms are the small ones times 13/7). */
   private static float[][] largeTips(float[][] small, float k) {
      if (small == null) {
         return null;
      }
      if (largeTipsOf != small) {
         float[][] out = new float[small.length][];
         for (int i = 0; i < small.length; i++) {
            if (small[i] != null) {
               out[i] = new float[small[i].length];
               for (int j = 0; j < small[i].length; j++) {
                  out[i][j] = small[i][j] * k;
               }
            }
         }
         largeTips = out;
         largeTipsOf = small;
      }
      return largeTips;
   }

   /** The number at the end of a node's name (emit_3, capglow_r_1), or -1. */
   private static int last(String name) {
      char ch = name.charAt(name.length() - 1);
      return ch >= '0' && ch <= '9' ? ch - '0' : -1;
   }

   /**
    * 3.0 release sweep: detail too small to see from where the camera is is not drawn. Parts whose largest side is
    * under this many blocks (bolts, rivets, teeth, rungs) are skipped this frame; lit parts are always drawn.
    * 0 below 40 blocks, a quarter block to 80, half a block beyond.
    */
   private static float LOD_MIN = 0.0F;

   /** 2.166: how the desk is drawn this frame: the gate's scale undone, then moved to its own corner. */
   private static float DESK_SCALE = 1.0F, DESK_DX, DESK_DZ;

   private static void drawNode(MachineModel.Node node, PoseStack ps, Ctx c, float glow, float[] tint) {
      String name = node.name;
      if ("desk".equals(name) && DESK_SCALE != 1.0F) {
         ps.pushPose();
         ps.scale(1.0F / DESK_SCALE, 1.0F / DESK_SCALE, 1.0F / DESK_SCALE);
         ps.translate(DESK_DX, 0.0F, DESK_DZ);
         float keep = DESK_SCALE;
         DESK_SCALE = 1.0F;
         drawNode(node, ps, c, glow, tint);
         DESK_SCALE = keep;
         ps.popPose();
         return;
      }
      if (name != null) {
         if (name.startsWith("strip_")) {
            glow = c.strip()[Mth.clamp(name.charAt(6) - '0', 0, 7)];
            tint = LAMP;
         } else if (name.startsWith("inset_")) {
            glow = c.inset()[Mth.clamp(name.charAt(6) - '0', 0, 5)];
            tint = GOLD;
         } else if (name.equals("linkband")) {
            glow = c.band();
            tint = GOLD;
         } else if (name.equals("safeglow")) {
            glow = c.safe();
            tint = ORANGE;
         } else if (name.equals("dump_l") || name.equals("dump_r")) {
            glow = c.dump();
            tint = c.dumpTint();
         } else if (name.equals("lanelamp")) {
            glow = 0.0F;          // lit only when a rail lane is laid: stage 2
            tint = GOLD;
         } else if (name.startsWith("capglow_") && name.length() == 11 && last(name) >= 0) {
            // capglow_l_0 .. capglow_r_2: one ring on each capacitor stage
            glow = c.cap()[(name.charAt(8) == 'r' ? 3 : 0) + Math.min(2, last(name))];
            tint = VIOLET;
         } else if (name.startsWith("emitglow_") && last(name) >= 0) {
            glow = c.emit()[Math.min(ARMS - 1, last(name))];
            tint = c.emitTint();
         } else if (name.equals("coilglow")) {
            glow = c.coil();
            tint = c.coilTint();
         }
      }
      ps.pushPose();
      ps.translate(node.px, node.py, node.pz);
      if (node.rx != 0.0F || node.ry != 0.0F || node.rz != 0.0F) {
         ps.mulPose(new Quaternionf().rotationXYZ(node.rx, node.ry, node.rz));
      }
      Clips.apply(name, ps);
      if (name != null) {
         if ("index".equals(name)) {
            ps.mulPose(Axis.ZP.rotation(c.index()));
         } else if ("pump_l".equals(name) || "pump_r".equals(name)) {
            ps.mulPose((c.pumpAxis() == 0 ? Axis.XP : (c.pumpAxis() == 2 ? Axis.ZP : Axis.YP)).rotation("pump_l".equals(name) ? c.pump() : -c.pump()));
         } else if (name.startsWith("pinion_")) {
            // the drive pinions mesh with the index ring's teeth: six times its rate, the other way
            ps.mulPose(Axis.ZP.rotation(-6.0F * c.index()));
         } else if (name.startsWith("fan_") && last(name) >= 0) {
            // each fan a little out of step with the others, so the blades do not line up
            ps.mulPose(Axis.ZP.rotation(c.fan() + 0.7F * last(name)));
         } else if (name.startsWith("emit_") && last(name) >= 0 && last(name) < ARMS) {
            // the arm's tip as it is posed now, in model space, for the beams (gate.emit_tip, in the arm's own space)
            int k = last(name);
            if (c.tipLocal() != null && c.tipLocal()[k] != null && c.tipLocal()[k].length >= 3) {
               c.tips()[k] = tipOf(c, ps, c.tipLocal()[k][0], c.tipLocal()[k][1], c.tipLocal()[k][2]);
            }
         } else if (name.startsWith("emitglow_") && last(name) >= 0 && last(name) < ARMS && c.tips()[last(name)] == null) {
            // a model without gate.emit_tip: the glow node's own origin stands for the tip
            c.tips()[last(name)] = tipOf(c, ps, 0.0F, 0.0F, 0.0F);
         }
      }
      Pose pose = ps.last();
      float[] v = node.baked;
      int[] boxOf = node.quadBox;
      for (int q = 0; q < boxOf.length; q++) {
         MachineModel.Box box = node.boxes.get(boxOf[q]);
         int mat = box.mat();
         boolean glows = mat == 10 || mat == 11 || mat == 12 || mat == 14;
         if (LOD_MIN > 0.0F && !glows && Math.max(box.w(), Math.max(box.h(), box.d())) < LOD_MIN) {
            continue;
         }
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

   /** A point in the present node's own space, in the model's space (where the glow pass draws). */
   private static float[] tipOf(Ctx c, PoseStack ps, float x, float y, float z) {
      org.joml.Vector4f p = new org.joml.Vector4f(x, y, z, 1.0F);
      ps.last().pose().transform(p);
      c.toModel().transform(p);
      return new float[]{p.x, p.y, p.z};
   }

   @Override
   public boolean shouldRenderOffScreen(RiftGateBlockEntity be) {
      return true;
   }

   @Override
   public int getViewDistance() {
      return 192;
   }

   @Override
   public AABB getRenderBoundingBox(RiftGateBlockEntity be) {
      BlockPos p = be.getBlockPos();
      if (!be.formed()) {
         return new AABB(p);
      }
      int r = be.shape().halfAlong + 1;
      return new AABB(p.getX() - r, p.getY(), p.getZ() - r, p.getX() + r + 1, p.getY() + be.shape().height + 1, p.getZ() + r + 1);
   }
}
