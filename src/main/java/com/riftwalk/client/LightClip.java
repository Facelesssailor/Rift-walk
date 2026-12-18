package com.riftwalk.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/**
 * 0.3.7.9 (a user: machines are "very difficult to mask ... with normal block since they have alot of elements that
 * stick out (lights are the main offender)"; owner: "Can we edit the light so they don't go through blocks?"): light
 * that is drawn as a shape in the air (a floodlight's cone, a beacon's sweep, a lamp's halo) now ends where a block
 * is. A cone or sweep is cut at the first thing it meets (a wall built round the machine, or the machine's own
 * gantry); a halo is no wider than the room it has.
 *
 * A renderer calls {@link #frame} once it has turned its pose to the machine's facing, then asks in model space.
 * Answers are kept for half a second.
 */
public final class LightClip {
   private static Level level;
   private static double ox, oy, oz;
   private static float sin, cos;
   private static long posKey, tick;
   private static final Map<Long, float[]> KEPT = new HashMap<>();

   private LightClip() {
   }

   /** The machine being drawn: its level, its controller, and the angle its renderer turns the model by about Y (Axis.YP). */
   public static void frame(Level l, BlockPos pos, float yawDeg, double liftY) {
      level = l;
      ox = pos.getX() + 0.5;
      oy = pos.getY() + liftY;
      oz = pos.getZ() + 0.5;
      sin = Mth.sin(yawDeg * Mth.DEG_TO_RAD);
      cos = Mth.cos(yawDeg * Mth.DEG_TO_RAD);
      posKey = pos.asLong();
      tick = l == null ? 0L : l.getGameTime();
      if (KEPT.size() > 4096) {
         KEPT.clear();
      }
   }

   private static Vec3 world(Vec3 m) {
      return new Vec3(ox + m.x * cos + m.z * sin, oy + m.y, oz - m.x * sin + m.z * cos);
   }

   private static Vec3 turn(Vec3 m) {
      return new Vec3(m.x * cos + m.z * sin, m.y, -m.x * sin + m.z * cos);
   }

   private static double ray(Vec3 from, Vec3 to, double max) {
      BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
      return hit.getType() == HitResult.Type.MISS ? max : Math.min(max, hit.getLocation().distanceTo(from));
   }

   /**
    * How far light from a point gets along a direction (both in model space, the direction a unit vector), up to max.
    * It starts half a block out, clear of its own lamp. {@code slot} names the light within its machine (answers are
    * kept by machine and slot); a negative slot is asked afresh each time, for light that sweeps.
    */
   public static float reach(Vec3 from, Vec3 dir, float max, int slot) {
      if (level == null) {
         return max;
      }
      long key = posKey * 31L + slot;
      float[] kept = slot < 0 ? null : KEPT.get(key);
      if (kept != null && tick - (long)kept[1] < 10L && tick >= (long)kept[1]) {
         return kept[0];
      }
      Vec3 d = turn(dir);
      double start = Math.min(0.5, max * 0.5);
      Vec3 a = world(from).add(d.scale(start));
      float got = (float)(start + ray(a, a.add(d.scale(max - start)), max - start));
      if (slot >= 0) {
         KEPT.put(key, new float[]{got, tick});
      }
      return got;
   }

   /**
    * How much room a lamp's halo has: the distance from a point (model space) to the nearest full block that is not
    * part of a machine, looked for out to max. A lamp with a wall beside it glows as far as the wall.
    */
   public static float room(Vec3 at, float max, int slot) {
      if (level == null) {
         return max;
      }
      long key = posKey * 31L + 100000L + slot;
      float[] kept = KEPT.get(key);
      if (kept != null && tick - (long)kept[1] < 10L && tick >= (long)kept[1]) {
         return kept[0];
      }
      Vec3 w = world(at);
      int r = Mth.ceil(max);
      BlockPos c = BlockPos.containing(w);
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      double best = max;
      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -r; dy <= r; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
               if (!wall(level, m)) {
                  continue;
               }
               double ex = Math.max(0.0, Math.max(m.getX() - w.x, w.x - (m.getX() + 1)));
               double ey = Math.max(0.0, Math.max(m.getY() - w.y, w.y - (m.getY() + 1)));
               double ez = Math.max(0.0, Math.max(m.getZ() - w.z, w.z - (m.getZ() + 1)));
               best = Math.min(best, Math.sqrt(ex * ex + ey * ey + ez * ez));
            }
         }
      }
      float got = (float)best;
      KEPT.put(key, new float[]{got, tick});
      return got;
   }

   /**
    * How high a beam that goes straight up from a point (model space) gets before a built block is over it: the model
    * height of that block's underside, or top if nothing is in the way. The machine's own parts do not stop it.
    */
   public static float up(Vec3 from, float top, int slot) {
      if (level == null) {
         return top;
      }
      long key = posKey * 31L + 200000L + slot;
      float[] kept = KEPT.get(key);
      if (kept != null && tick - (long)kept[1] < 10L && tick >= (long)kept[1] && Math.abs(kept[2] - top) < 0.01F) {
         return kept[0];
      }
      Vec3 w = world(from);
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      int x = Mth.floor(w.x), z = Mth.floor(w.z), y1 = Math.min(level.getMaxBuildHeight() - 1, Mth.floor(oy + top));
      float got = top;
      for (int y = Mth.floor(w.y) + 1; y <= y1; y++) {
         if (wall(level, m.set(x, y, z))) {
            got = (float)(y - oy);
            break;
         }
      }
      KEPT.put(key, new float[]{got, tick, top});
      return got;
   }

   /** A full block somebody built: not air, not a machine's own unseen blocks. */
   private static boolean wall(BlockGetter g, BlockPos p) {
      BlockState st = g.getBlockState(p);
      // 0.3.7.10 (owner: the Destabilizer's beam "doesn't show up ... it thinks it's going through a solid block"): none of
      // Rift Walk's own blocks count, seen or unseen. The Destabilizer stands full unseen blocks over its own core.
      if (st.isAir() || "riftwalk".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace())) {
         return false;
      }
      return st.isCollisionShapeFullBlock(g, p);
   }
}
