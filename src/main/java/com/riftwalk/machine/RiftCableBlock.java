package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 3.2: Rift Cable. Laid from a Control Room Port to any block of a machine, it gives the machine a bay in that control
 * room (and keeps it linked while it stays connected). It joins other cable, ports, and any block with a block entity
 * (machines, consoles); the room follows it up to 2048 lengths.
 */
public class RiftCableBlock extends Block implements SimpleWaterloggedBlock {
   public static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;
   private static final VoxelShape CORE = Block.box(5.5, 5.5, 5.5, 10.5, 10.5, 10.5);
   private static final Map<Direction, VoxelShape> ARM = new EnumMap<>(Direction.class);
   private static final VoxelShape[] SHAPES = new VoxelShape[64];

   static {
      ARM.put(Direction.DOWN, Block.box(6.0, 0.0, 6.0, 10.0, 5.5, 10.0));
      ARM.put(Direction.UP, Block.box(6.0, 10.5, 6.0, 10.0, 16.0, 10.0));
      ARM.put(Direction.NORTH, Block.box(6.0, 6.0, 0.0, 10.0, 10.0, 5.5));
      ARM.put(Direction.SOUTH, Block.box(6.0, 6.0, 10.5, 10.0, 10.0, 16.0));
      ARM.put(Direction.WEST, Block.box(0.0, 6.0, 6.0, 5.5, 10.0, 10.0));
      ARM.put(Direction.EAST, Block.box(10.5, 6.0, 6.0, 16.0, 10.0, 10.0));
      for (int i = 0; i < 64; i++) {
         VoxelShape v = CORE;
         for (Direction d : Direction.values()) {
            if ((i & (1 << d.ordinal())) != 0) {
               v = Shapes.or(v, ARM.get(d));
            }
         }
         SHAPES[i] = v;
      }
   }

   public RiftCableBlock(Properties p) {
      super(p);
      BlockState s = this.stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, false);
      for (BooleanProperty b : SIDES.values()) {
         s = s.setValue(b, false);
      }
      this.registerDefaultState(s);
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
      b.add(SIDES.values().toArray(new BooleanProperty[0]));
      b.add(BlockStateProperties.WATERLOGGED);
   }

   private static boolean joins(BlockGetter g, BlockPos p) {
      BlockState s = g.getBlockState(p);
      return s.is(ModBlocks.RIFT_CABLE.get()) || s.is(ModBlocks.ROOM_PORT.get()) || s.hasBlockEntity();
   }

   private BlockState connect(BlockState s, BlockGetter g, BlockPos p) {
      for (Direction d : Direction.values()) {
         s = s.setValue(SIDES.get(d), joins(g, p.relative(d)));
      }
      return s;
   }

   @Override
   public BlockState getStateForPlacement(BlockPlaceContext c) {
      return this.connect(this.defaultBlockState(), c.getLevel(), c.getClickedPos())
         .setValue(BlockStateProperties.WATERLOGGED, c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER);
   }

   @Override
   protected BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
      if (s.getValue(BlockStateProperties.WATERLOGGED)) {
         l.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(l));
      }
      return s.setValue(SIDES.get(d), joins(l, np));
   }

   @Override
   protected FluidState getFluidState(BlockState s) {
      return s.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
   }

   @Override
   protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
      int i = 0;
      for (Direction d : Direction.values()) {
         if (s.getValue(SIDES.get(d))) {
            i |= 1 << d.ordinal();
         }
      }
      return SHAPES[i];
   }
}
