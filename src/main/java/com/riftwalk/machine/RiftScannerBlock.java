package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class RiftScannerBlock extends RiftPanelBlock implements EntityBlock {
   public static final MapCodec<RiftScannerBlock> CODEC = simpleCodec(RiftScannerBlock::new);

   public RiftScannerBlock(Properties var1) {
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
      return new RiftDisplayBlockEntity((BlockEntityType<?>)ModBlockEntities.RIFT_SCANNER.get(), var1, var2);
   }
}
