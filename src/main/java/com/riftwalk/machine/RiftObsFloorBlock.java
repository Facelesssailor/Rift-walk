package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftObsFloorBlock extends Block {
   public static final MapCodec<RiftObsFloorBlock> CODEC = simpleCodec(RiftObsFloorBlock::new);
   private static final VoxelShape PLATE = Block.box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0);

   public RiftObsFloorBlock(Properties var1) {
      super(var1);
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return PLATE;
   }

   protected boolean propagatesSkylightDown(BlockState var1, BlockGetter var2, BlockPos var3) {
      return true;
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }
}
