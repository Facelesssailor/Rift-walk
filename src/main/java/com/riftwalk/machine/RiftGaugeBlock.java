package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class RiftGaugeBlock extends RiftPanelBlock implements EntityBlock {
   public static final MapCodec<RiftGaugeBlock> CODEC = simpleCodec(RiftGaugeBlock::new);

   public RiftGaugeBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected int depth() {
      return 4;
   }

   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftGaugeBlockEntity((BlockEntityType)ModBlockEntities.RIFT_GAUGE.get(), var1, var2);
   }

   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return !var1.isClientSide && var3 == ModBlockEntities.RIFT_GAUGE.get() ? (var0, var1x, var2x, var3x) -> ((RiftGaugeBlockEntity)var3x).serverTick() : null;
   }

   protected boolean hasAnalogOutputSignal(BlockState var1) {
      return true;
   }

   protected int getAnalogOutputSignal(BlockState var1, Level var2, BlockPos var3) {
      return var2.getBlockEntity(var3) instanceof RiftGaugeBlockEntity var4 ? var4.signal() : 0;
   }
}
