package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.machine.ControlRoomCoreBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 3.2: the drawn cables of a control room (owner: cables "both" laid and drawn). For each bay linked by a tuned shard,
 * a cable leaves the bay's port: hung in a sagging curve to the machine when it is in this dimension and within 160
 * blocks, otherwise up the back wall to a short uplink mast on the roof with a warm light at its tip (dim while the
 * machine does not answer). Bays linked by laid Rift Cable need nothing drawn.
 */
public class ControlRoomCoreRenderer implements BlockEntityRenderer<ControlRoomCoreBlockEntity> {
   private static final ResourceLocation METAL = ResourceLocation.fromNamespaceAndPath("riftwalk", "textures/block/rift_metal.png");
   private static final ResourceLocation AMBER = ResourceLocation.fromNamespaceAndPath("riftwalk", "textures/block/lance_amber.png");

   public ControlRoomCoreRenderer(Context c) {
   }

   @Override
   public void render(ControlRoomCoreBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
      if (!InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      if (be.designed() && be.getLevel() != null) {
         this.overviewWall(be, ps, buf, be.getLevel().getGameTime() + pt);
      }
      var list = be.drawn();
      if (list.isEmpty()) {
         return;
      }
      BlockPos o = be.getBlockPos();
      Direction f = be.facing();
      VertexConsumer metal = buf.getBuffer(RenderType.entitySolid(METAL));
      for (ControlRoomCoreBlockEntity.Drawn d : list) {
         // out of the port's outside face (the back wall faces the way the room faces)
         Vec3 a = Vec3.atCenterOf(d.port()).add(d.out().getStepX() * 0.55, 0.0, d.out().getStepZ() * 0.55).subtract(o.getX(), o.getY(), o.getZ());
         int lt = LightTexture.pack(8, 15);
         if (d.target() != null) {
            Vec3 b = Vec3.atCenterOf(d.target()).subtract(o.getX(), o.getY(), o.getZ());
            double len = a.distanceTo(b);
            double sag = Math.min(8.0, 0.06 * len + 0.5);
            int n = Math.max(8, Math.min(64, (int)(len / 2.0)));
            Vec3 prev = a;
            for (int i = 1; i <= n; i++) {
               double t = (double)i / n;
               Vec3 p = a.lerp(b, t).add(0.0, -sag * 4.0 * t * (1.0 - t), 0.0);
               tube(ps, metal, prev, p, 0.07, lt);
               prev = p;
            }
         } else {
            // up the back wall to the roof, then a mast
            Vec3 top = a.add(0.0, 5.0, 0.0);
            Vec3 tip = top.add(0.0, 3.0, 0.0);
            tube(ps, metal, a, top, 0.07, lt);
            tube(ps, metal, top, tip, 0.12, lt);
            VertexConsumer glow = buf.getBuffer(RenderType.entitySolid(AMBER));
            tube(ps, glow, tip, tip.add(0.0, 0.35, 0.0), 0.16, d.live() ? LightTexture.FULL_BRIGHT : lt);
         }
      }
   }

   // ---- 3.6: the overview wall of a designed room (owner: "base it off of like QSERF with like a big status screen"):
   // drawn on the inside face of the screen blocks in the room's front wall. Along the top, one tile per station (red and
   // flashing in alarm, green online, amber with no signal, dark when free); the title and the number of alarms; then a
   // card per station with its machine's name, two status lines and a state bar.
   private static final int FULL = 15728880;
   private static final int BG = 0xFF06121A, CARD = 0xFF0D2430, TEAL = 0xFF7FE3DD, TXT = 0xFFE4F3F4, DIM = 0xFF9FB4BB;
   private static final int RED = 0xFFE05555, RED_HI = 0xFFFF8080, GREEN = 0xFF3FB86B, AMBER_C = 0xFFF2A93B, IDLE = 0xFF2A333C, BLUE = 0xFF4FB3FF;

   private void overviewWall(ControlRoomCoreBlockEntity be, PoseStack ps, MultiBufferSource buf, float time) {
      var bays = be.wallBays();
      int w = be.roomWidth(), rows = be.roomRows();
      if (bays.isEmpty() || rows <= 0) {
         return;
      }
      Direction f = be.facing(), r = f.getClockWise();
      float W = w - 2, H = 3 + rows;
      int front = 6 + 4 * rows;
      // the screen's top-left corner, seen from inside: x 2's left edge, the top of y 3, just in front of the wall
      Vec3 o = new Vec3(0.5, 0.5, 0.5).add(r.getStepX() * -1.5, 2.5, r.getStepZ() * -1.5).add(f.getStepX() * (front - 2.52), 0.0, f.getStepZ() * (front - 2.52));
      ps.pushPose();
      ps.translate(o.x, o.y, o.z);
      org.joml.Matrix4f basis = new org.joml.Matrix4f(r.getStepX(), 0, r.getStepZ(), 0, 0, -1, 0, 0, -f.getStepX(), 0, -f.getStepZ(), 0, 0, 0, 0, 1);
      ps.last().pose().mul(basis);
      VertexConsumer q = buf.getBuffer(RenderType.textBackground());
      org.joml.Matrix4f m = ps.last().pose();
      rect(q, m, 0, 0, W, H, 0.002F, BG);
      boolean flash = ((int)(time / 10.0F)) % 2 == 0;
      int alarms = 0;
      // the tile band
      int n = bays.size();
      float tw = (W - 0.3F) / n;
      for (int i = 0; i < n; i++) {
         var b = bays.get(i);
         alarms += b.alarm() ? 1 : 0;
         int c = tone(b, flash, time);
         rect(q, m, 0.15F + i * tw + 0.05F, 0.15F, 0.15F + (i + 1) * tw - 0.05F, 0.85F, 0.004F, c);
      }
      // the cards
      int cardRows = H - 2.0F >= 3.4F ? 2 : 1;
      int cols = (n + cardRows - 1) / cardRows;
      float cw = (W - 0.3F) / cols, ch = (H - 2.0F) / cardRows;
      for (int i = 0; i < n; i++) {
         var b = bays.get(i);
         float x0 = 0.15F + (i % cols) * cw + 0.08F, y0 = 1.85F + (i / cols) * ch + 0.08F, x1 = x0 + cw - 0.16F, y1 = y0 + ch - 0.16F;
         int c = tone(b, flash, time);
         rect(q, m, x0, y0, x1, y1, 0.004F, c);
         rect(q, m, x0 + 0.06F, y0 + 0.06F, x1 - 0.06F, y1 - 0.06F, 0.006F, CARD);
         rect(q, m, x0 + 0.12F, y1 - 0.42F, x1 - 0.12F, y1 - 0.12F, 0.008F, c);
         if (b.running() && !b.alarm()) {
            // a bright block runs along the state bar of a machine at work
            float bw = x1 - x0 - 0.24F, seg = Math.min(0.5F, bw * 0.25F), at = (time * 0.035F + i * 0.37F) % 1.0F * (bw - seg);
            rect(q, m, x0 + 0.12F + at, y1 - 0.42F, x0 + 0.12F + at + seg, y1 - 0.12F, 0.009F, 0xFFD8FFE2);
         }
      }
      // the words (after the quads, drawn a little nearer)
      net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
      text(font, ps, buf, "RIFT NETWORK \u00b7 OVERVIEW", 0.35F, 1.15F, 0.42F, TEAL, W * 0.6F);
      String al = alarms == 0 ? "ALL CLEAR" : alarms + (alarms == 1 ? " ALARM" : " ALARMS");
      text(font, ps, buf, al, W - 0.35F - font.width(al) * 0.42F / 9.0F, 1.15F, 0.42F, alarms == 0 ? 0xFF64D36B : AMBER_C, W * 0.4F);
      for (int i = 0; i < n; i++) {
         var b = bays.get(i);
         String k = b.kind().isEmpty() ? "SPARE" : b.kind().toUpperCase(java.util.Locale.ROOT);
         text(font, ps, buf, k, 0.15F + i * tw + 0.12F, 0.38F, 0.26F, b.free() && !b.alarm() ? DIM : 0xFF101418, tw - 0.2F);
         float x0 = 0.15F + (i % cols) * cw + 0.08F, y0 = 1.85F + (i / cols) * ch + 0.08F, x1 = x0 + cw - 0.16F, y1 = y0 + ch - 0.16F;
         float tw2 = x1 - x0 - 0.36F;
         String title = b.free() ? k : (b.title().isEmpty() ? k : b.title());
         text(font, ps, buf, title, x0 + 0.18F, y0 + 0.18F, 0.32F, TXT, tw2);
         if (!b.free()) {
            text(font, ps, buf, b.line0(), x0 + 0.18F, y0 + 0.62F, 0.26F, DIM, tw2);
            text(font, ps, buf, b.line1(), x0 + 0.18F, y0 + 0.98F, 0.26F, DIM, tw2);
         }
         String state = b.alarm() ? "ALARM" : (b.free() ? (b.hold() ? "UNLINKED" : "FREE") : (b.live() ? (b.running() ? "RUNNING" : "STANDBY") : "NO SIGNAL"));
         text(font, ps, buf, state, (x0 + x1) / 2.0F - font.width(state) * 0.24F / 18.0F, y1 - 0.37F, 0.24F, 0xFF081014, tw2);
      }
      ps.popPose();
   }

   // 0.3.7.14 (owner: "a more obvious way to show things are online. Or like running"): linked and idle is a quiet
   // blue STANDBY; green is kept for a machine at work, and it breathes. Amber is still no signal, red an alarm
   private static final int STANDBY = 0xFF3A6E96, RUN_LO = 0xFF2FA85C, RUN_HI = 0xFF7CFF9E;

   private static int tone(ControlRoomCoreBlockEntity.WallBay b, boolean flash, float time) {
      if (b.alarm()) {
         return flash ? RED_HI : RED;
      }
      if (b.free()) {
         return IDLE;
      }
      if (!b.live()) {
         return AMBER_C;
      }
      if (!b.running()) {
         return STANDBY;
      }
      float k = 0.5F + 0.5F * net.minecraft.util.Mth.sin(time * 0.16F);
      int r = (int)net.minecraft.util.Mth.lerp(k, RUN_LO >> 16 & 255, RUN_HI >> 16 & 255), g = (int)net.minecraft.util.Mth.lerp(k, RUN_LO >> 8 & 255, RUN_HI >> 8 & 255),
         bl = (int)net.minecraft.util.Mth.lerp(k, RUN_LO & 255, RUN_HI & 255);
      return 0xFF000000 | r << 16 | g << 8 | bl;
   }

   private static void rect(VertexConsumer q, org.joml.Matrix4f m, float x0, float y0, float x1, float y1, float z, int argb) {
      // both windings, so the face shows whichever way it is wound
      q.addVertex(m, x0, y0, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x0, y1, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x1, y1, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x1, y0, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x1, y0, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x1, y1, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x0, y1, z).setColor(argb).setLight(FULL);
      q.addVertex(m, x0, y0, z).setColor(argb).setLight(FULL);
   }

   /** Text at (x, y) on the wall (its top-left), size = the height of a capital in blocks, cut to fit maxW. */
   private static void text(net.minecraft.client.gui.Font font, PoseStack ps, MultiBufferSource buf, String s, float x, float y, float size, int argb, float maxW) {
      if (s == null || s.isEmpty()) {
         return;
      }
      float k = size / 9.0F;
      String fit = font.plainSubstrByWidth(s, (int)(maxW / k));
      ps.pushPose();
      ps.translate(x, y, 0.012F);
      ps.scale(k, k, k);
      font.drawInBatch(fit, 0.0F, 0.0F, argb, false, ps.last().pose(), buf, net.minecraft.client.gui.Font.DisplayMode.POLYGON_OFFSET, 0, FULL);
      ps.popPose();
   }

   /** A square tube from p to q, half-width w. */
   private static void tube(PoseStack ps, VertexConsumer vc, Vec3 p, Vec3 q, double w, int light) {
      Vec3 dir = q.subtract(p);
      if (dir.lengthSqr() < 1.0E-6) {
         return;
      }
      dir = dir.normalize();
      Vec3 up = Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
      Vec3 s1 = dir.cross(up).normalize().scale(w);
      Vec3 s2 = dir.cross(s1).normalize().scale(w);
      Vec3[] c = {s1.add(s2), s1.subtract(s2), s1.scale(-1).subtract(s2), s1.scale(-1).add(s2)};
      PoseStack.Pose pose = ps.last();
      for (int i = 0; i < 4; i++) {
         Vec3 c0 = c[i], c1 = c[(i + 1) % 4];
         Vec3 nrm = c0.add(c1).normalize();
         quad(pose, vc, p.add(c0), p.add(c1), q.add(c1), q.add(c0), nrm, light);
      }
   }

   private static void quad(PoseStack.Pose pose, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 n, int light) {
      v(pose, vc, a, 0.0F, 0.0F, n, light);
      v(pose, vc, b, 0.25F, 0.0F, n, light);
      v(pose, vc, c, 0.25F, 1.0F, n, light);
      v(pose, vc, d, 0.0F, 1.0F, n, light);
   }

   private static void v(PoseStack.Pose pose, VertexConsumer vc, Vec3 p, float u, float vv, Vec3 n, int light) {
      vc.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(255, 255, 255, 255).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY)
         .setLight(light).setNormal(pose, (float)n.x, (float)n.y, (float)n.z);
   }

   @Override
   public boolean shouldRenderOffScreen(ControlRoomCoreBlockEntity be) {
      return true;
   }

   @Override
   public int getViewDistance() {
      return 256;
   }

   @Override
   public AABB getRenderBoundingBox(ControlRoomCoreBlockEntity be) {
      return AABB.INFINITE;
   }
}
