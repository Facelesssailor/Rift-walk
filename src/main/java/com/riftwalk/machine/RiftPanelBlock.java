package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class RiftPanelBlock extends Block {
   public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

   protected RiftPanelBlock(Properties var1) {
      super(var1);
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING});
   }

   public BlockState getStateForPlacement(BlockPlaceContext var1) {
      return (BlockState)this.defaultBlockState().setValue(FACING, var1.getHorizontalDirection().getOpposite());
   }

   protected abstract int depth();

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      int var5 = this.depth();

      return switch ((Direction)var1.getValue(FACING)) {
         case NORTH -> Block.box(0.0, 0.0, 16 - var5, 16.0, 16.0, 16.0);
         case SOUTH -> Block.box(0.0, 0.0, 0.0, 16.0, 16.0, var5);
         case WEST -> Block.box(16 - var5, 0.0, 0.0, 16.0, 16.0, 16.0);
         default -> Block.box(0.0, 0.0, 0.0, var5, 16.0, 16.0);
      };
   }

   public static RiftProjectorBlockEntity controller(Level var0, BlockPos var1) {
      return RiftPowerPortBlock.controllerOf(var0, var1);
   }

   public static Direction facing(BlockState var0) {
      return (Direction)var0.getValue(FACING);
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }
}
