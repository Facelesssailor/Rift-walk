package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.BlockHitResult;

public class RiftPowerPortBlock extends Block {
   public RiftPowerPortBlock(Properties var1) {
      super(var1);
   }

   public static RiftProjectorBlockEntity controllerOf(Level var0, BlockPos var1) {
      BlockPos var2 = RiftProjectorMultiblock.findController(var0, var1);
      return var2 != null && var0.getBlockEntity(var2) instanceof RiftProjectorBlockEntity var3 ? var3 : null;
   }

   protected void neighborChanged(BlockState var1, Level var2, BlockPos var3, Block var4, BlockPos var5, boolean var6) {
      super.neighborChanged(var1, var2, var3, var4, var5, var6);
      if (var2 instanceof ServerLevel var7) {
         RiftProjectorBlockEntity var8 = controllerOf(var2, var3);
         if (var8 != null) {
            var8.onNeighborChanged(var7);
         }
      }
   }

   protected boolean hasAnalogOutputSignal(BlockState var1) {
      return true;
   }

   protected int getAnalogOutputSignal(BlockState var1, Level var2, BlockPos var3) {
      RiftProjectorBlockEntity var4 = controllerOf(var2, var3);
      if (var4 == null) {
         RiftLoomBlockEntity loom = RiftLoomBlockEntity.overFloor(var2, var3);
         if (loom != null) {
            return loom.comparator();
         }
         RiftCourierBlockEntity bay = CourierTube.overFloor(var2, var3);
         if (bay != null) {
            return bay.tube.comparator();
         }
         RiftGateBlockEntity gate = RiftGateBlockEntity.overFloor(var2, var3);
         if (gate != null) {
            return gate.comparator();
         }
         WardConsoleBlockEntity ward = WardConsoleBlockEntity.beside(var2, var3);
         if (ward != null) {
            return ward.comparator();
         }
      }
      return var4 != null ? var4.getComparatorSignal() : 0;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      return RiftStructureBlock.openController(var2, var3, var4);
   }
}
