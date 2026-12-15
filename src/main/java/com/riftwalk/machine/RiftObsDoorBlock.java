package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftObsDoorBlock extends Block {
   public static final MapCodec<RiftObsDoorBlock> CODEC = simpleCodec(RiftObsDoorBlock::new);
   public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
   public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
   public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
   public static final BooleanProperty MIRROR = BooleanProperty.create("mirror");

   public RiftObsDoorBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH))
                  .setValue(HALF, DoubleBlockHalf.LOWER))
               .setValue(OPEN, false))
            .setValue(MIRROR, false)
      );
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING, HALF, OPEN, MIRROR});
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      Direction var5 = (Direction)var1.getValue(FACING);
      VoxelShape var6 = var1.getValue(OPEN)
         ? StationShapes.turned(var5, new double[]{0.0, 0.0, 2.5, 1.5, 16.0, 5.5, 14.5, 0.0, 2.5, 16.0, 16.0, 5.5})
         : StationShapes.turned(var5, new double[]{0.0, 0.0, 2.5, 16.0, 16.0, 5.5});
      return var1.getValue(HALF) == DoubleBlockHalf.UPPER ? Shapes.or(var6, RiftObsGlassBlock.ROOF_SHAPE) : var6;
   }

   protected void onPlace(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var2.isClientSide && var1.getValue(HALF) == DoubleBlockHalf.LOWER) {
         var2.scheduleTick(var3, this, 4);
      }
   }

   protected void tick(BlockState var1, ServerLevel var2, BlockPos var3, RandomSource var4) {
      if (var1.getValue(HALF) == DoubleBlockHalf.LOWER) {
         boolean var5 = !var2.getEntitiesOfClass(Player.class, new AABB(var3).inflate(1.6, 0.5, 1.6), var0 -> !var0.isSpectator()).isEmpty();
         if (var5 != (Boolean)var1.getValue(OPEN)) {
            var2.setBlock(var3, (BlockState)var1.setValue(OPEN, var5), 18);
            BlockState var6 = var2.getBlockState(var3.above());
            if (var6.is(this)) {
               var2.setBlock(var3.above(), (BlockState)var6.setValue(OPEN, var5), 18);
            }

            var2.playSound(null, var3, var5 ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1.5F);
         }

         var2.scheduleTick(var3, this, 4);
      }
   }

   protected boolean propagatesSkylightDown(BlockState var1, BlockGetter var2, BlockPos var3) {
      return true;
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }
}
