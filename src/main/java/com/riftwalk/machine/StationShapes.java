package com.riftwalk.machine;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class StationShapes {
   private StationShapes() {
   }

   static VoxelShape turned(Direction var0, double... var1) {
      VoxelShape var2 = Shapes.empty();

      for (int var3 = 0; var3 + 5 < var1.length; var3 += 6) {
         double var4 = var1[var3];
         double var6 = var1[var3 + 1];
         double var8 = var1[var3 + 2];
         double var10 = var1[var3 + 3];
         double var12 = var1[var3 + 4];
         double var14 = var1[var3 + 5];

         VoxelShape var16 = switch (var0) {
            case EAST -> Block.box(16.0 - var14, var6, var4, 16.0 - var8, var12, var10);
            case SOUTH -> Block.box(16.0 - var10, var6, 16.0 - var14, 16.0 - var4, var12, 16.0 - var8);
            case WEST -> Block.box(var8, var6, 16.0 - var10, var14, var12, 16.0 - var4);
            default -> Block.box(var4, var6, var8, var10, var12, var14);
         };
         var2 = Shapes.or(var2, var16);
      }

      return var2;
   }
}
