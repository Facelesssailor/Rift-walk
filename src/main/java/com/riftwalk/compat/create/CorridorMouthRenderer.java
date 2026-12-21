package com.riftwalk.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.riftwalk.client.GatePortal;
import com.riftwalk.client.RiftGateRenderer;
import com.riftwalk.client.StartupFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 2.164: the rift at each end of a corridor lane, drawn by GatePortal with the Rift Gate's own opening, standing in the
 * plane between the mouth and the lane's end track (where Create carries a train out of or into the corridor). Open: the
 * torn rift, the dark tunnel, the sheet and its veins, like an open gate. Closed: a seam, struck the length of it.
 */
public class CorridorMouthRenderer implements BlockEntityRenderer<CorridorMouthBlockEntity> {
   private static final GatePortal.Look LOOK = new GatePortal.Look();

   public CorridorMouthRenderer(BlockEntityRendererProvider.Context ctx) {
   }

   private static float smooth(float x) {
      x = Mth.clamp(x, 0.0F, 1.0F);
      return x * x * (3.0F - 2.0F * x);
   }

   @Override
   public void render(CorridorMouthBlockEntity be, float pt, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
      if (!com.riftwalk.client.InWorld.is(be)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      GatePortal.Shape shape = RiftGateRenderer.portalShape();
      if (shape == null || be.getLevel() == null || StartupFx.level() < 1) {
         return;
      }
      BlockPos pos = be.getBlockPos();
      boolean west = be.west(), side = be.side();
      // the plane: the face of the mouth block toward its lane, at the bottom of the track block, centred on the track
      // (0.3.7.0: a walkway's side rift: the block's face toward the walk, centred on the block)
      double ox = side ? pos.getX() + 0.5 : pos.getX() + (west ? 1.0 : 0.0), oy = pos.getY(), oz = side ? pos.getZ() : pos.getZ() + 0.5;
      // as the gate's renderer turns its model: the gate's front (model +z) faces into the lane
      float yRot = (side ? net.minecraft.core.Direction.NORTH : west ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST).toYRot();
      ps.pushPose();
      ps.translate(ox - pos.getX(), 0.0, oz - pos.getZ());
      ps.mulPose(Axis.YP.rotationDegrees(-yRot));
      // 2.166: a lane between two supersized gates; 0.3.7.0: the side rift, three blocks high
      float gk = side ? 3.0F / 7.0F : be.big ? 13.0F / 7.0F : 1.0F;
      ps.scale(gk, gk, gk);
      Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(ox, oy, oz).yRot(yRot * Mth.DEG_TO_RAD).scale(1.0 / gk);
      long now = be.getLevel().getGameTime();
      float u = Mth.lerp(pt, be.openKO, be.openK);
      GatePortal.Look p = LOOK;
      p.charge = 0.0F;
      p.beam = 0.0F;
      p.beamRising = false;
      p.spark = 0.0F;
      // closed, it is a seam struck the whole height; opening, it tears, fills, deepens and the veins come, in that order
      p.zip = 1.0F;
      p.rip = smooth(u / 0.35F);
      p.flood = smooth((u - 0.25F) / 0.35F);
      p.billow = 0.0F;
      p.depth = smooth((u - 0.45F) / 0.4F);
      p.veins = smooth((u - 0.6F) / 0.4F);
      p.lobes = 0.0F;
      p.cut = 1.0F;
      p.strain = 0.0F;
      p.move = Mth.lerp(pt, be.moveKO, be.moveK);
      p.time = (float)(now % 240000L) + pt;
      p.cam = cam;
      p.tips = null;
      for (int k = 0; k < 4; k++) {
         p.rippleAge[k] = -1.0F;
      }
      p.level = StartupFx.level();
      p.wx = ox;
      p.wy = oy;
      p.wz = oz;
      p.seed = pos.asLong();
      GatePortal.draw(shape, p, ps.last().pose());
      ps.popPose();
   }

   @Override
   public AABB getRenderBoundingBox(CorridorMouthBlockEntity be) {
      BlockPos p = be.getBlockPos();
      return new AABB(p.getX() - 4, p.getY() - 1, p.getZ() - 9, p.getX() + 5, p.getY() + 15, p.getZ() + 10);
   }

   @Override
   public int getViewDistance() {
      return 192;
   }

   @Override
   public boolean shouldRenderOffScreen(CorridorMouthBlockEntity be) {
      return true;
   }
}
