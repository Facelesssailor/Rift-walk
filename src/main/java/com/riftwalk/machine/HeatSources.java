package com.riftwalk.machine;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

public final class HeatSources {
   private static final Map<Level, Map<Long, HeatSources.Source>> BY_LEVEL = new WeakHashMap();

   private HeatSources() {
   }

   public static synchronized void report(Level var0, long var1, double var3, double var5, double var7, double var9, double var11, double var13) {
      if (!(var13 <= 0.001)) {
         ((Map)BY_LEVEL.computeIfAbsent(var0, var0x -> new HashMap()))
            .put(var1, new HeatSources.Source(var3, var5, var7, var9, var11, var13, var0.getGameTime()));
      }
   }

   public static synchronized double heatAt(Level var0, double var1, double var3, double var5) {
      Map var7 = (Map)BY_LEVEL.get(var0);
      if (var7 != null && !var7.isEmpty()) {
         long var8 = var0.getGameTime();
         double var10 = 0.0;
         Iterator var12 = var7.values().iterator();

         while (var12.hasNext()) {
            HeatSources.Source var13 = (HeatSources.Source)var12.next();
            if (var8 - var13.at() <= 40L && var8 >= var13.at()) {
               double var14 = var1 - var13.x();
               double var16 = var5 - var13.z();
               double var18 = var3 < var13.y0() ? var13.y0() - var3 : (var3 > var13.y1() ? var3 - var13.y1() : 0.0);
               double var20 = Math.sqrt(var14 * var14 + var16 * var16 + var18 * var18);
               double var22 = Mth.clamp(1.0 - var20 / var13.reach(), 0.0, 1.0);
               var10 += var13.heat() * var22 * var22;
            } else {
               var12.remove();
            }
         }

         return var10;
      } else {
         return 0.0;
      }
   }

   private record Source(double x, double z, double y0, double y1, double reach, double heat, long at) {
   }
}
