package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.CourierTube;
import com.riftwalk.machine.CourierTube.Stage;
import com.riftwalk.machine.RiftCourierBlockEntity;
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
 * 2.150: the Courier Bay's launch tube. The model is tools/courier_tube_model.py (checked in Blender); its clips are
 * Blender keyframes baked by tools/clip_author.py. Everything here is worked out from the tube's stage and how long
 * that stage has lasted (CourierTube), so what is drawn cannot disagree with what the machine is doing:
 *   load     the door, the carriage and canister, the lock collar, the flag (run backward to unload and to make safe)
 *   petals   shut, armed, or wide for a catch
 *   recoil   the shot;  catch  an arrival seated and drawn out;  misfire  the break, and how the wreck stands
 * The collars' light, the lamps, the shot's line up to the tear, the muzzle's ring of vapour and the catch are drawn here.
 */
public class RiftCourierRenderer implements BlockEntityRenderer<RiftCourierBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/courier_tube.json");
   private static final float[] GOLD = {1.0F, 0.84F, 0.36F}, WHITE = {1.0F, 1.0F, 1.0F}, RED = {1.0F, 0.25F, 0.16F}, STEAM = {0.82F, 0.88F, 0.95F};
   private static final float MUZZLE = 12.3F;
   private static final float[] COIL_Y = {5.475F, 6.425F, 7.575F, 8.925F, 10.475F};
   /** When the canister passes each collar, in ticks from the shot: the gaps shorten as it gathers speed. */
   private static final float[] PASS_UP = {0.0F, 2.2F, 4.0F, 5.4F, 6.4F};
   /** And coming down, from the muzzle: the gaps lengthen as it is braked (top collar first). */
   private static final float[] PASS_DOWN = {12.8F, 7.6F, 4.0F, 1.6F, 0.0F};

   public RiftCourierRenderer(Context var1) {
   }

   private record Ctx(VertexConsumer vc, int light, int overlay, float[] coil, float acc, float lamp, float rim, float beacon, float floor, boolean canOut, boolean canIn,
                      boolean flagDown, boolean shutter, float address) {
   }

   @Override
   public void render(RiftCourierBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      if (!InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      CourierTube tube = be.tube;
      if (!tube.formed() || be.getLevel() == null) {
         return;
      }
      MachineModel.Aux model = MachineModel.aux(MODEL);
      if (model == null) {
         return;
      }
      BlockPos pos = be.getBlockPos();
      long now = be.getLevel().getGameTime();
      float a = Math.max(0.0F, (float)(now - tube.stageAt()) + pt);
      float blink = (float)(now % 20L) + pt;
      Stage st = tube.stage();
      boolean on = tube.powered();

      // ---- how far each movement has got
      float load = switch (st) {
         case LOADING -> Math.min(100.0F, a);
         case LOADED, CHARGING, CHARGED, ARMING, ARMED, HOLD, DISARMING, DRAINING, HANGWAIT, FLIGHT, MISFIRE, WRECK -> 100.0F;
         case UNLOADING -> Math.max(0.0F, 100.0F - a);
         case SAFING -> Math.max(0.0F, 100.0F * (1.0F - a / CourierTube.T_SAFE));
         case RESETTING -> Math.max(0.0F, 100.0F * (1.0F - a / CourierTube.T_RESET));
         default -> 0.0F;
      };
      float petals = switch (st) {
         case ARMING -> a < 30.0F ? 0.0F : Math.min(0.5F, 0.5F * (a - 30.0F) / 30.0F);
         case ARMED, HOLD, FLIGHT, MISFIRE, WRECK -> 0.5F;
         case SAFING, DISARMING -> Math.max(0.0F, 0.5F * (1.0F - a / 30.0F));
         case RESETTING -> Math.max(0.0F, 0.5F * (1.0F - a / CourierTube.T_RESET));
         case CATCH_OPEN -> a < 20.0F ? 0.0F : Math.min(1.0F, (a - 20.0F) / 30.0F);
         case CATCH_FALL, CATCH_SEAT -> 1.0F;
         case CATCH_OUT -> Math.max(0.0F, 1.0F - a / 30.0F);
         default -> 0.0F;
      };
      boolean gone = st == Stage.FLIGHT || st == Stage.SAFING || st == Stage.WRECK || st == Stage.RESETTING || st == Stage.MISFIRE && a >= CourierTube.T_BREAK;
      boolean inChamber = load > 0.0F && !gone;
      boolean canOut = inChamber || st == Stage.UNLOADING || (st == Stage.OFF || st == Stage.IDLE || st.ordinal() >= Stage.CATCH_OPEN.ordinal() && st.ordinal() <= Stage.CATCH_OUT.ordinal()) && tube.hasOut();
      boolean catching = st == Stage.CATCH_SEAT || st == Stage.CATCH_OUT;
      // from the bell the IN carriage goes into the chamber empty (the canister it had stood there is stowed), and comes out with the arrival
      boolean inbound = catching || st == Stage.CATCH_OPEN || st == Stage.CATCH_FALL;
      float catchAt = st == Stage.CATCH_OPEN ? a : (st == Stage.CATCH_FALL ? CourierTube.T_OPEN + a : (st == Stage.CATCH_SEAT ? CourierTube.T_OPEN + CourierTube.T_FALL + a
         : CourierTube.T_OPEN + CourierTube.T_FALL + CourierTube.T_SEAT + a));
      boolean canIn = catching || !inbound && tube.hasIn();
      float charge = tube.charge(a);

      Clips.Clip cLoad = Clips.get(MODEL, "load"), cPetals = Clips.get(MODEL, "petals"), cRecoil = Clips.get(MODEL, "recoil"), cCatch = Clips.get(MODEL, "catch"),
         cMis = Clips.get(MODEL, "misfire");

      // ---- light
      float[] coil = new float[5];
      for (int k = 0; k < 5; k++) {
         float c = Mth.clamp(charge - k, 0.0F, 1.0F);
         if (st == Stage.HOLD) {
            c = 1.0F;
         } else if (st == Stage.FLIGHT) {
            // each collar flashes as the canister passes it, then is spent
            float d = a - PASS_UP[k];
            c = d < 0.0F ? 1.0F : (float)Math.exp(-d / 5.0F) * 1.6F;
         } else if (st == Stage.CATCH_FALL) {
            float d = a - (CourierTube.T_FALL - 20.0F) - PASS_DOWN[k];      // in step with the catch sound's five thumps
            c = 0.25F + (d < 0.0F ? 0.0F : (float)Math.exp(-d / 5.0F) * 1.2F);
         } else if (st == Stage.CATCH_OPEN) {
            c = 0.25F * Mth.clamp((a - 4.0F * (4 - k)) / 10.0F, 0.0F, 1.0F);
         } else if (st == Stage.MISFIRE) {
            // out of order, and after the break the fourth is dead
            c = a < CourierTube.T_BREAK ? (Fx.hash(k * 31L + (long)(a / 2.0F), 7) > 0.45F ? 1.0F : 0.1F) : (k == 3 ? 0.0F : Math.max(0.0F, 1.0F - (a - CourierTube.T_BREAK) / 15.0F));
         }
         coil[k] = Math.max(on && st != Stage.WRECK ? 0.07F : 0.0F, Math.min(1.0F, c));
      }
      float lamp = inChamber ? Clips.curve(cLoad, "lamp", load, 0.0F) : (catching ? Clips.curve(cCatch, "lamp", catchAt, 0.0F) : 0.0F);
      // (review D4) only for the two seconds after POWER is thrown, not after every cycle
      boolean lampTest = on && tube.powerAt() != Long.MIN_VALUE && now - tube.powerAt() < 40L && now >= tube.powerAt();
      float rim = switch (st) {
         case ARMING -> a < 30.0F ? (blink % 10.0F < 5.0F ? 1.0F : 0.15F) : 1.0F;
         case ARMED, HOLD, FLIGHT -> 1.0F;
         case MISFIRE -> blink % 4.0F < 2.0F ? 1.0F : 0.1F;
         default -> 0.0F;
      };
      if (tube.override()) {
         rim = Math.max(rim, 0.45F);                           // OVERRIDE shows: the rim lamps stay at half
      }
      float beacon = switch (st) {
         case IDLE -> lampTest ? (blink % 10.0F < 5.0F ? 1.0F : 0.0F) : 0.0F;       // lamp test on power-up
         case ARMING, ARMED, HOLD, FLIGHT -> 1.0F;
         case CATCH_OPEN, CATCH_FALL, CATCH_SEAT, CATCH_OUT -> blink % 10.0F < 5.0F ? 1.0F : 0.1F;
         case HANGWAIT -> blink < 3.0F ? 1.0F : 0.0F;
         default -> tube.hang() ? (blink < 10.0F ? 1.0F : 0.0F) : 0.0F;
      };
      float floor = on ? (lampTest ? (blink % 10.0F < 5.0F ? 1.0F : 0.3F) : 0.8F) : 0.0F;

      int lit = LevelRenderer.getLightColor(be.getLevel(), pos.offset(2, 3, 0));
      ps.pushPose();
      ps.translate(0.5, 0.0, 0.5);
      ps.pushPose();
      ps.mulPose(Axis.YP.rotationDegrees(-tube.deskSide().toYRot()));
      Clips.begin(cLoad, load);
      Clips.add(cPetals, petals * 100.0F, 1.0F);
      if (st == Stage.FLIGHT || st == Stage.SAFING) {
         Clips.add(cRecoil, st == Stage.FLIGHT ? a : CourierTube.T_FLIGHT + a, 1.0F);
      }
      if (inbound) {
         Clips.add(cCatch, catchAt, 1.0F);
      }
      if (st == Stage.MISFIRE || st == Stage.WRECK || st == Stage.RESETTING) {
         Clips.add(cMis, st == Stage.MISFIRE ? a : 60.0F, st == Stage.RESETTING ? Math.max(0.0F, 1.0F - a / CourierTube.T_RESET) : 1.0F);
      }
      drawNode(model.root(), ps, new Ctx(buffers.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS)), lit, overlay, coil, charge / 5.0F, lamp, rim, beacon, floor,
         canOut, canIn, !inChamber || st == Stage.HANGWAIT && blink < 10.0F, tube.override(), (be.destName().hashCode() & 7) * Mth.PI / 4.0F), on ? 0.6F : 0.02F);
      Clips.end();

      if (StartupFx.level() >= 1) {
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = ps.last().pose();
         // (review D2) inside the turned pose the camera has to be turned back, or the bands face the wrong way for an east or west desk
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)
            .yRot(tube.deskSide().toYRot() * Mth.DEG_TO_RAD);
         Vec3 x = new Vec3(1, 0, 0), z = new Vec3(0, 0, 1);
         // a soft band of light round each lit collar (the box glow alone reads flat from a distance)
         for (int k = 0; k < 5; k++) {
            if (coil[k] > 0.12F) {
               Fx.ring(g, m, cam, new Vec3(0.0, COIL_Y[k] + recoilNow(st, a, cRecoil), 0.0), x, z, 1.34F, 0.22F, Fx.mix(GOLD, WHITE, Math.min(1.0F, coil[k] - 0.4F)), 0.35F * coil[k], 0.0F, Mth.TWO_PI);
            }
         }
         if (st == Stage.MISFIRE) {
            // a streak along the outside of the barrel, from the fourth collar down to the breech (on the part, not through it)
            float k = Clips.curve(cMis, "streak", a, 0.0F);
            if (k > 0.01F) {
               Fx.taper(g, m, cam, new Vec3(0.0, COIL_Y[3], 1.36), new Vec3(0.0, COIL_Y[3] - (COIL_Y[3] - 3.6F) * Math.min(1.0F, (a - 39.0F) / 4.0F), 1.36), 0.22F, 0.05F, WHITE, k);
            }
         }
      }
      ps.popPose();

      // ---- the shot and the catch: drawn unturned (the tube stands on the axis), out to the Spire's tear
      if (StartupFx.level() >= 1 && (st == Stage.FLIGHT || st == Stage.CATCH_FALL)) {
         VertexConsumer g = LateGlow.glow();
         Matrix4f m = ps.last().pose();
         Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         Vec3 muzzle = new Vec3(0.0, MUZZLE, 0.0);
         Vec3 tear = tube.tear().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         if (tear.y < MUZZLE + 8.0) {
            tear = new Vec3(tear.x, MUZZLE + 60.0, tear.z);
         }
         // it leaves straight up the barrel's line and leans over into the tear
         Vec3 over = new Vec3(0.0, tear.y * 0.85, 0.0);
         int n = 28;
         if (st == Stage.FLIGHT) {
            float line = Clips.curve(cRecoil, "line", a, 0.0F), flash = Clips.curve(cRecoil, "flash", a, 0.0F), ring = Clips.curve(cRecoil, "ring", a, 1.0F);
            float head = Math.min(1.0F, a / 6.0F), tail = Mth.clamp((a - 12.0F) / 32.0F, 0.0F, 1.0F);       // it fades from the bottom up
            if (line > 0.01F) {
               Vec3 last = null;
               for (int i = 0; i <= n; i++) {
                  float u = Mth.lerp(i / (float)n, tail, head);
                  Vec3 p = bez(muzzle, over, tear, u);
                  if (last != null) {
                     Fx.seg(g, m, cam, last, p, 0.34F, GOLD, 0.5F * line);
                     Fx.seg(g, m, cam, last, p, 0.1F, WHITE, 0.9F * line);
                  }
                  last = p;
               }
               if (head >= 1.0F && a < 14.0F) {
                  Fx.flare(g, m, cam, tear, 3.0F, GOLD, 0.7F * (1.0F - (a - 6.0F) / 8.0F));                // a short bright stroke where it goes in
               }
            }
            if (flash > 0.01F) {
               Fx.flare(g, m, cam, muzzle.add(0.0, 0.4, 0.0), 2.6F, Fx.mix(GOLD, WHITE, 0.6F), flash);
            }
            if (a < 34.0F) {
               // one flat ring of vapour spreads from the muzzle and thins
               Fx.ring(g, m, cam, muzzle.add(0.0, 0.2 + 0.4 * ring, 0.0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 1.2F + 4.2F * ring, 0.5F + 0.5F * ring, STEAM, 0.42F * (1.0F - ring), 0.0F, Mth.TWO_PI);
            }
         } else {
            // coming down: a bright head with a short tail, from the tear to the muzzle over the first two seconds
            float u = Mth.clamp(a / 44.0F, 0.0F, 1.0F);
            if (u < 1.0F) {
               float h = 1.0F - u * u, t = Math.min(1.0F, h + 0.18F);
               Vec3 last = null;
               for (int i = 0; i <= 10; i++) {
                  Vec3 p = bez(muzzle, over, tear, Mth.lerp(i / 10.0F, h, t));
                  if (last != null) {
                     Fx.taper(g, m, cam, last, p, 0.3F * (1.0F - i / 11.0F), 0.3F * (1.0F - (i + 1) / 11.0F), GOLD, 0.6F);
                  }
                  last = p;
               }
               Fx.flare(g, m, cam, bez(muzzle, over, tear, h), 0.8F, WHITE, 0.8F);
            }
         }
      }
      ps.popPose();
   }

   /** How far the barrel sits down in its sleeve now (the same curve as the recoil clip's track), so the collars' light moves with it. */
   private static float recoilNow(Stage st, float a, Clips.Clip recoil) {
      if (st != Stage.FLIGHT && st != Stage.SAFING) {
         return 0.0F;
      }
      float f = st == Stage.FLIGHT ? a : CourierTube.T_FLIGHT + a;
      if (f < 2.0F) {
         return -0.4F * f / 2.0F;
      }
      float k = Mth.clamp((f - 2.0F) / 68.0F, 0.0F, 1.0F);
      return -0.4F * (0.5F + 0.5F * Mth.cos(k * Mth.PI));
   }

   private static Vec3 bez(Vec3 a, Vec3 b, Vec3 c, float u) {
      float v = 1.0F - u;
      return a.scale(v * v).add(b.scale(2.0F * v * u)).add(c.scale(u * u));
   }

   private static void drawNode(MachineModel.Node node, PoseStack ps, Ctx c, float glow) {
      String name = node.name;
      if (name != null) {
         if (name.equals("can_out") && !c.canOut() || name.equals("can_in") && !c.canIn() || name.equals("shutter") && !c.shutter()) {
            return;
         }
         if (name.startsWith("coilglow_")) {
            glow = c.coil()[name.charAt(9) - '0'];
         } else if (name.equals("accglow")) {
            glow = c.acc();
         } else if (name.equals("chamberlamp")) {
            glow = c.lamp();
         } else if (name.equals("rimlamp")) {
            glow = c.rim();
         } else if (name.equals("beacon")) {
            glow = c.beacon();
         } else if (name.equals("floorstrip")) {
            glow = c.floor();
         }
      }
      ps.pushPose();
      ps.translate(node.px, node.py, node.pz);
      if (node.rx != 0.0F || node.ry != 0.0F || node.rz != 0.0F) {
         ps.mulPose(new Quaternionf().rotationXYZ(node.rx, node.ry, node.rz));
      }
      if ("flag".equals(name) && c.flagDown()) {
         // down in its socket whenever the chamber is empty, whatever the clip says
      } else {
         Clips.apply(name, ps);
      }
      if ("address".equals(name)) {
         ps.mulPose(Axis.XP.rotation(c.address()));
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
   public boolean shouldRenderOffScreen(RiftCourierBlockEntity be) {
      return true;
   }

   @Override
   public int getViewDistance() {
      return 256;
   }

   @Override
   public AABB getRenderBoundingBox(RiftCourierBlockEntity be) {
      BlockPos p = be.getBlockPos();
      if (!be.tube.formed()) {
         return new AABB(p);
      }
      CourierTube.Stage st = be.tube.stage();
      double r = st == Stage.FLIGHT || st == Stage.CATCH_FALL ? 160.0 : 5.0;
      return new AABB(p.getX() - r, p.getY() - 1, p.getZ() - r, p.getX() + 1 + r, p.getY() + (r > 5.0 ? 260.0 : 16.0), p.getZ() + 1 + r);
   }
}
