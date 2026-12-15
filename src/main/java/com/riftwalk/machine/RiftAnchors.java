package com.riftwalk.machine;

import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

public final class RiftAnchors extends SavedData {
   private static final String NAME = "riftwalk_anchors";
   private final Set<BlockPos> anchors = new HashSet();

   private static RiftAnchors of(ServerLevel var0) {
      return (RiftAnchors)var0.getDataStorage().computeIfAbsent(new Factory<RiftAnchors>(RiftAnchors::new, RiftAnchors::load, null), "riftwalk_anchors");
   }

   private static RiftAnchors load(CompoundTag var0, Provider var1) {
      RiftAnchors var2 = new RiftAnchors();

      for (long var6 : var0.getLongArray("Anchors")) {
         var2.anchors.add(BlockPos.of(var6));
      }

      return var2;
   }

   public CompoundTag save(CompoundTag var1, Provider var2) {
      var1.putLongArray("Anchors", this.anchors.stream().mapToLong(BlockPos::asLong).toArray());
      return var1;
   }

   public static void add(ServerLevel var0, BlockPos var1) {
      RiftAnchors var2 = of(var0);
      if (var2.anchors.add(var1.immutable())) {
         var2.setDirty();
      }
   }

   public static void remove(ServerLevel var0, BlockPos var1) {
      RiftAnchors var2 = of(var0);
      if (var2.anchors.remove(var1)) {
         var2.setDirty();
      }
   }

   @Nullable
   public static BlockPos nearest(ServerLevel var0, int var1, int var2, int var3) {
      BlockPos var4 = null;
      double var5 = (double)var3 * var3;

      for (BlockPos var8 : of(var0).anchors) {
         double var9 = var8.getX() - var1;
         double var11 = var8.getZ() - var2;
         double var13 = var9 * var9 + var11 * var11;
         if (var13 <= var5) {
            var5 = var13;
            var4 = var8;
         }
      }

      return var4;
   }
}
