package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftDecorBlock extends RiftPanelBlock {
   public static final MapCodec<RiftDecorBlock> CODEC = simpleCodec(var0 -> new RiftDecorBlock(var0, new double[]{0.0, 0.0, 0.0, 16.0, 16.0, 16.0}));
   private final double[] boxes;
   public static final double[] BENCH = new double[]{0.5, 0.0, 3.5, 15.5, 7.0, 12.5, 0.5, 7.0, 11.0, 15.5, 15.0, 13.0};
   public static final double[] VIEWER = new double[]{4.0, 0.0, 4.0, 12.0, 1.0, 12.0, 6.5, 1.0, 6.5, 9.5, 9.0, 9.5, 4.0, 9.0, 3.0, 12.0, 13.5, 13.5};

   public RiftDecorBlock(Properties var1, double[] var2) {
      super(var1);
      this.boxes = var2;
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected int depth() {
      return 16;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return StationShapes.turned((Direction)var1.getValue(FACING), this.boxes);
   }
}
