package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class Bubbles {
   private static final Map<BlockPos, Bubbles.Seen> CLIENT = new ConcurrentHashMap();

   private Bubbles() {
   }

   public static void clientFeed(Level var0, BlockPos var1, Bubbles.Bubble var2) {
      CLIENT.put(var1.immutable(), new Bubbles.Seen(var0, var2, var0.getGameTime()));
   }

   public static void clientForget(BlockPos var0) {
      CLIENT.remove(var0);
   }

   public static List<Bubbles.Bubble> active(Level var0) {
      if (!var0.isClientSide) {
         return RiftDestabilizerBlockEntity.serverBubbles(var0);
      }

      if (CLIENT.isEmpty()) {
         return List.of();
      }

      long var1 = var0.getGameTime();
      ArrayList var3 = new ArrayList(2);

      for (Bubbles.Seen var5 : CLIENT.values()) {
         if (var5.level() == var0 && var1 - var5.at() <= 5L && var1 >= var5.at()) {
            var3.add(var5.bubble());
         }
      }

      return var3;
   }

   public static boolean covered(Level var0, double var1, double var3, double var5) {
      for (Bubbles.Bubble var8 : active(var0)) {
         if (var8.inside(var1, var3, var5)) {
            return true;
         }
      }

      return false;
   }

   public static double skinTop(Level var0, double var1, double var3) {
      double var5 = Double.NaN;

      for (Bubbles.Bubble var8 : active(var0)) {
         double var9 = var8.top(var1, var3);
         if (!Double.isNaN(var9) && (Double.isNaN(var5) || var9 > var5)) {
            var5 = var9;
         }
      }

      return var5;
   }

   public record Bubble(double x, double y, double z, double r) {
      public boolean inside(double var1, double var3, double var5) {
         double var7 = var1 - this.x;
         double var9 = var3 - this.y;
         double var11 = var5 - this.z;
         return var7 * var7 + var9 * var9 + var11 * var11 < this.r * this.r;
      }

      public double top(double var1, double var3) {
         double var5 = var1 - this.x;
         double var7 = var3 - this.z;
         double var9 = var5 * var5 + var7 * var7;
         return var9 >= this.r * this.r ? Double.NaN : this.y + Math.sqrt(this.r * this.r - var9);
      }
   }

   private record Seen(Level level, Bubbles.Bubble bubble, long at) {
   }
}
