package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftLanceBlock extends HorizontalDirectionalBlock implements EntityBlock {
   public static final MapCodec<RiftLanceBlock> CODEC = simpleCodec(RiftLanceBlock::new);
   public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
   public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
   private static final VoxelShape SHAPE = Block.box(0.5, 0.0, 0.5, 15.5, 16.0, 15.5);
   public static final int ZONE_NONE = 0;
   public static final int ZONE_KEY = 1;
   public static final int ZONE_BUTTON = 2;
   private static final double PIVOT_Y = 11.0;
   private static final double PIVOT_Z = 0.5;
   private static final double TILT = Math.toRadians(22.5);

   public RiftLanceBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH))
               .setValue(HALF, DoubleBlockHalf.LOWER))
            .setValue(POWERED, false)
      );
   }

   protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING, HALF, POWERED});
   }

   @Nullable
   public BlockState getStateForPlacement(BlockPlaceContext var1) {
      BlockPos var2 = var1.getClickedPos();
      Level var3 = var1.getLevel();
      return var2.getY() < var3.getMaxBuildHeight() - 1 && var3.getBlockState(var2.above()).canBeReplaced(var1)
         ? (BlockState)((BlockState)this.defaultBlockState().setValue(FACING, var1.getHorizontalDirection().getOpposite()))
            .setValue(HALF, DoubleBlockHalf.LOWER)
         : null;
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      var1.setBlock(var2.above(), (BlockState)var3.setValue(HALF, DoubleBlockHalf.UPPER), 3);
   }

   protected BlockState updateShape(BlockState var1, Direction var2, BlockState var3, LevelAccessor var4, BlockPos var5, BlockPos var6) {
      DoubleBlockHalf var7 = (DoubleBlockHalf)var1.getValue(HALF);
      if (var2.getAxis() == Axis.Y && var7 == DoubleBlockHalf.LOWER == (var2 == Direction.UP)) {
         return var3.is(this) && var3.getValue(HALF) != var7 ? var1 : Blocks.AIR.defaultBlockState();
      } else {
         return super.updateShape(var1, var2, var3, var4, var5, var6);
      }
   }

   protected boolean canSurvive(BlockState var1, LevelReader var2, BlockPos var3) {
      if (var1.getValue(HALF) == DoubleBlockHalf.LOWER) {
         return true;
      }

      BlockState var4 = var2.getBlockState(var3.below());
      return var4.is(this) && var4.getValue(HALF) == DoubleBlockHalf.LOWER;
   }

   public BlockState playerWillDestroy(Level var1, BlockPos var2, BlockState var3, Player var4) {
      if (!var1.isClientSide && var4.isCreative() && var3.getValue(HALF) == DoubleBlockHalf.UPPER) {
         BlockPos var5 = var2.below();
         BlockState var6 = var1.getBlockState(var5);
         if (var6.is(this) && var6.getValue(HALF) == DoubleBlockHalf.LOWER) {
            var1.setBlock(var5, Blocks.AIR.defaultBlockState(), 35);
            var1.levelEvent(var4, 2001, var5, Block.getId(var6));
         }
      }

      return super.playerWillDestroy(var1, var2, var3, var4);
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return SHAPE;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      BlockPos var6 = var1.getValue(HALF) == DoubleBlockHalf.LOWER ? var3 : var3.below();
      if (var2.getBlockEntity(var6) instanceof RiftLanceBlockEntity var7 && var4 instanceof ServerPlayer var8) {
         int var10 = deskZone(var2.getBlockState(var6), var6, var4.getEyePosition(), var5.getLocation());
         if (var10 == 1) {
            var7.toggleArm(var8);
         } else if (var10 == 2) {
            var7.pressButton(var8);
            if (var7.statusIsProblem()) {
               TimeBubble.bar(var8, var7.statusLine());
            }
         } else {
            var7.openFor(var8);
         }

         return InteractionResult.CONSUME;
      } else {
         return InteractionResult.CONSUME;
      }
   }

   private static Vec3 modelPx(BlockState var0, BlockPos var1, Vec3 var2) {
      double var3 = var2.x - var1.getX();
      double var5 = var2.y - var1.getY();
      double var7 = var2.z - var1.getZ();

      Vec3 var9 = switch ((Direction)var0.getValue(FACING)) {
         case EAST -> new Vec3(var7, var5, 1.0 - var3);
         case SOUTH -> new Vec3(1.0 - var3, var5, 1.0 - var7);
         case WEST -> new Vec3(1.0 - var7, var5, var3);
         default -> new Vec3(var3, var5, var7);
      };
      return var9.scale(16.0);
   }

   private static Vec3 deskFrame(Vec3 var0) {
      double var1 = var0.y - 11.0;
      double var3 = var0.z - 0.5;
      double var5 = Math.cos(TILT);
      double var7 = Math.sin(TILT);
      return new Vec3(var0.x, var1 * var5 - var3 * var7 + 11.0, var1 * var7 + var3 * var5 + 0.5);
   }

   public static int deskZone(BlockState var0, BlockPos var1, Vec3 var2, Vec3 var3) {
      if (!var0.hasProperty(FACING)) {
         return 0;
      } else {
         Vec3 var4 = deskFrame(modelPx(var0, var1, var2));
         Vec3 var5 = deskFrame(modelPx(var0, var1, var3));
         Vec3 var6 = var5.subtract(var4);
         if (var6.y > -1.0E-4) {
            return 0;
         } else {
            double var7 = (12.8 - var4.y) / var6.y;
            if (var7 <= 0.0) {
               return 0;
            } else {
               Vec3 var9 = var4.add(var6.scale(var7));
               if (var9.x >= 10.2 && var9.x <= 14.8 && var9.z >= 3.6 && var9.z <= 9.4) {
                  return 1;
               } else {
                  return var9.x >= 0.4 && var9.x <= 5.2 && var9.z >= 2.3 && var9.z <= 8.3 ? 2 : 0;
               }
            }
         }
      }
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return var2.getValue(HALF) == DoubleBlockHalf.LOWER ? new RiftLanceBlockEntity(var1, var2) : null;
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      if (var2.getValue(HALF) == DoubleBlockHalf.LOWER && var3 == ModBlockEntities.RIFT_LANCE.get()) {
         return var1.isClientSide
            ? (var0, var1x, var2x, var3x) -> ((RiftLanceBlockEntity)var3x).clientTick()
            : (var0, var1x, var2x, var3x) -> ((RiftLanceBlockEntity)var3x).serverTick();
      } else {
         return null;
      }
   }
}
