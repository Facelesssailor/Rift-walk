package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 3.6 (owner: "Should we switch to the control room being a custom model? i mean the building being custom with
 * create control inside", then "do it"): the designed control room's own blocks. Wall panels, a gold band, pillars,
 * tread-plate floor, acoustic ceiling, ceiling lights (red in an alarm), the overview wall's screen glass, side-wall
 * camera screens and the shift board, steps, the platform rail, tinted windows and the alarm beacons. Built by the
 * room; no items, no drops.
 */
public final class RoomBlocks {
   private RoomBlocks() {
   }

   /** A ceiling light or a beacon: ALARM switches it to its alarm look (and light). */
   public static class Lamp extends Block {
      public static final BooleanProperty ALARM = BooleanProperty.create("alarm");

      public Lamp(Properties p) {
         super(p);
         this.registerDefaultState(this.stateDefinition.any().setValue(ALARM, false));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
         b.add(ALARM);
      }
   }

   /** A wall tile with something on one face (a camera screen, the shift board). FACING is the way that face looks. */
   public static class Faced extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

      public Faced(Properties p) {
         super(p);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
         b.add(FACING);
      }
   }

   /** A step: a half-height tread with the upper half at the back. FACING is the way you walk up it. */
   public static class Step extends Faced {
      private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 8, 16);

      public Step(Properties p) {
         super(p);
      }

      @Override
      protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
         return switch (s.getValue(FACING)) {
            case NORTH -> Shapes.or(BASE, Block.box(0, 8, 0, 16, 16, 8));
            case SOUTH -> Shapes.or(BASE, Block.box(0, 8, 8, 16, 16, 16));
            case WEST -> Shapes.or(BASE, Block.box(0, 8, 0, 8, 16, 16));
            default -> Shapes.or(BASE, Block.box(8, 8, 0, 16, 16, 16));
         };
      }

      @Override
      protected boolean useShapeForLightOcclusion(BlockState s) {
         return true;
      }
   }

   /** The platform's rail: posts and a gold top bar along the block's FACING edge; a 1.5-block barrier there. */
   public static class Rail extends Faced {
      public Rail(Properties p) {
         super(p);
      }

      @Override
      protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
         return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(0, 0, 0, 16, 16, 3);
            case SOUTH -> Block.box(0, 0, 13, 16, 16, 16);
            case WEST -> Block.box(0, 0, 0, 3, 16, 16);
            default -> Block.box(13, 0, 0, 16, 16, 16);
         };
      }

      @Override
      protected VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
         return switch (s.getValue(FACING)) {
            case NORTH -> Block.box(0, 0, 0, 16, 24, 3);
            case SOUTH -> Block.box(0, 0, 13, 16, 24, 16);
            case WEST -> Block.box(0, 0, 0, 3, 24, 16);
            default -> Block.box(13, 0, 0, 16, 24, 16);
         };
      }

      @Override
      protected boolean propagatesSkylightDown(BlockState s, BlockGetter g, BlockPos p) {
         return true;
      }
   }

   /** Tinted window glass. */
   public static class Glass extends TransparentBlock {
      public Glass(Properties p) {
         super(p);
      }
   }
}
