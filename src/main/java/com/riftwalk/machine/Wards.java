package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 2.153: the wards standing in each dimension. A ward is the shape inside a closed ring of Ward Pylons (a polygon on
 * the ground, from a little below the lowest pylon to well above the highest), with up to four layers switched on.
 * The other machines ask here before they act on a place: a ward with the right layer on says no, and the asking
 * loads the ward (the two pylons nearest the place take it). Server side only; a ward is re-declared every tick by
 * its console and forgotten two seconds after the console stops.
 */
public final class Wards {
   public static final int RIFTS = 1, TIME = 2, FIELDS = 4, INTRUDERS = 8;

   public static final class Ward {
      final WardConsoleBlockEntity console;
      final double[] xs, zs;
      final double yMin, yMax;
      final int layers;
      long seen;

      Ward(WardConsoleBlockEntity console, double[] xs, double[] zs, double yMin, double yMax, int layers, long seen) {
         this.console = console;
         this.xs = xs;
         this.zs = zs;
         this.yMin = yMin;
         this.yMax = yMax;
         this.layers = layers;
         this.seen = seen;
      }

      public boolean contains(double x, double y, double z) {
         if (y < this.yMin || y > this.yMax) {
            return false;
         }
         boolean in = false;
         for (int i = 0, j = this.xs.length - 1; i < this.xs.length; j = i++) {
            if (this.zs[i] > z != this.zs[j] > z && x < (this.xs[j] - this.xs[i]) * (z - this.zs[i]) / (this.zs[j] - this.zs[i]) + this.xs[i]) {
               in = !in;
            }
         }
         return in;
      }
   }

   private static final Map<ResourceKey<Level>, Map<BlockPos, Ward>> ACTIVE = new ConcurrentHashMap<>();

   private Wards() {
   }

   /** How far above its pylons a ward reaches, and how tall its wall is drawn. */
   public static final double HEIGHT = 160.0;

   static void declare(Level lv, WardConsoleBlockEntity console, List<Vec3> ring, int layers) {
      double[] xs = new double[ring.size()], zs = new double[ring.size()];
      double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
      for (int i = 0; i < xs.length; i++) {
         xs[i] = ring.get(i).x;
         zs[i] = ring.get(i).z;
         lo = Math.min(lo, ring.get(i).y);
         hi = Math.max(hi, ring.get(i).y);
      }
      ACTIVE.computeIfAbsent(lv.dimension(), k -> new ConcurrentHashMap<>())
         .put(console.getBlockPos().immutable(), new Ward(console, xs, zs, lo - 8.0, hi + HEIGHT, layers, lv.getGameTime()));
   }

   static void drop(Level lv, BlockPos console) {
      Map<BlockPos, Ward> m = ACTIVE.get(lv.dimension());
      if (m != null) {
         m.remove(console);
      }
   }

   public static void forgetAll() {
      ACTIVE.clear();
   }

   private static List<Ward> live(Level lv) {
      Map<BlockPos, Ward> m = ACTIVE.get(lv.dimension());
      if (m == null || m.isEmpty()) {
         return List.of();
      }
      long now = lv.getGameTime();
      List<Ward> out = new ArrayList<>(m.size());
      for (Ward w : m.values()) {
         if (now - w.seen <= 40L && now >= w.seen && !w.console.isRemoved()) {
            out.add(w);
         }
      }
      return out;
   }

   /** Is this place inside a ward with this layer on? Asking does not load the ward. */
   public static boolean covers(Level lv, Vec3 p, int layer) {
      if (lv.isClientSide) {
         return false;
      }
      for (Ward w : live(lv)) {
         if ((w.layers & layer) != 0 && w.contains(p.x, p.y, p.z)) {
            return true;
         }
      }
      return false;
   }

   /** As covers, and the ward that says no takes the load at the pylons nearest the place. */
   public static boolean blocks(Level lv, Vec3 p, int layer, float load) {
      if (lv.isClientSide) {
         return false;
      }
      for (Ward w : live(lv)) {
         if ((w.layers & layer) != 0 && w.contains(p.x, p.y, p.z)) {
            w.console.hit(p, load);
            return true;
         }
      }
      return false;
   }

   static List<Ward> all(Level lv) {
      return live(lv);
   }
}
