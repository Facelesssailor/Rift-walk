package com.riftwalk.compat.create;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** 2.164: each end of a lane in the rift corridor: a portal for train track, unseen itself; its block entity draws the rift. */
public class CorridorMouthBlock extends Block implements EntityBlock {
   public CorridorMouthBlock(Properties p) {
      super(p);
   }

   @Override
   protected RenderShape getRenderShape(BlockState state) {
      return RenderShape.INVISIBLE;
   }

   @Nullable
   @Override
   public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new CorridorMouthBlockEntity(pos, state);
   }

   @Nullable
   @Override
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
      if (type != CreateCompat.MOUTH_BE.get()) {
         return null;
      }
      return level.isClientSide ? (l, p, s, be) -> ((CorridorMouthBlockEntity)be).clientTick() : (l, p, s, be) -> ((CorridorMouthBlockEntity)be).serverTick();
   }
}
