package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftObsGlassBlock extends Block {
   public static final MapCodec<RiftObsGlassBlock> CODEC = simpleCodec(RiftObsGlassBlock::new);
   public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
   public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
   public static final BooleanProperty EAST = BlockStateProperties.EAST;
   public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
   public static final BooleanProperty WEST = BlockStateProperties.WEST;
   public static final BooleanProperty ROOF = BooleanProperty.create("roof");
   public static final EnumProperty<RiftObsGlassBlock.Lean> LEAN = EnumProperty.create("lean", RiftObsGlassBlock.Lean.class);
   static final VoxelShape ROOF_SHAPE = Block.box(0.0, 15.5, 0.0, 16.0, 16.0, 16.0);

   public RiftObsGlassBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any())
                              .setValue(HALF, DoubleBlockHalf.LOWER))
                           .setValue(NORTH, false))
                        .setValue(EAST, false))
                     .setValue(SOUTH, false))
                  .setValue(WEST, false))
               .setValue(ROOF, false))
            .setValue(LEAN, RiftObsGlassBlock.Lean.NONE)
      );
   }

   public static BooleanProperty side(Direction var0) {
      return switch (var0) {
         case EAST -> EAST;
         case SOUTH -> SOUTH;
         case WEST -> WEST;
         default -> NORTH;
      };
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{HALF, NORTH, EAST, SOUTH, WEST, ROOF, LEAN});
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      VoxelShape var5 = Shapes.empty();

      for (Direction var7 : Plane.HORIZONTAL) {
         if ((Boolean)var1.getValue(side(var7))) {
            var5 = Shapes.or(var5, StationShapes.turned(var7, 0.0, 0.0, 2.5, 16.0, 16.0, 5.5));
         }
      }

      if ((Boolean)var1.getValue(ROOF)) {
         var5 = Shapes.or(var5, ROOF_SHAPE);
      }

      return var5.isEmpty() ? Shapes.block() : var5;
   }

   protected boolean propagatesSkylightDown(BlockState var1, BlockGetter var2, BlockPos var3) {
      return true;
   }

   protected float getShadeBrightness(BlockState var1, BlockGetter var2, BlockPos var3) {
      return 1.0F;
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }

   public enum Lean implements StringRepresentable {
      NONE,
      NORTH,
      EAST,
      SOUTH,
      WEST;

      public static RiftObsGlassBlock.Lean of(Direction var0) {
         return switch (var0) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NONE;
         };
      }

      public String getSerializedName() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }
}
