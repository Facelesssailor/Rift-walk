package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

public class RiftProjectorBlock extends BaseEntityBlock {
   public static final MapCodec<RiftProjectorBlock> CODEC = simpleCodec(RiftProjectorBlock::new);
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
   public static final BooleanProperty FORMED = BooleanProperty.create("formed");

   public RiftProjectorBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH)).setValue(FORMED, false));
   }

   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING, FORMED});
   }

   @Nullable
   public BlockState getStateForPlacement(BlockPlaceContext var1) {
      return (BlockState)this.defaultBlockState().setValue(FACING, var1.getHorizontalDirection());
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (!var1.isClientSide && var4 instanceof Player var6 && var1.getBlockEntity(var2) instanceof RiftProjectorBlockEntity var7) {
         var7.setOwner(var6.getUUID());
      }
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.MODEL;
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftProjectorBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return createTickerHelper(
         var3,
         (BlockEntityType)ModBlockEntities.RIFT_PROJECTOR.get(),
         var1.isClientSide ? RiftProjectorBlockEntity::clientTick : RiftProjectorBlockEntity::serverTick
      );
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      if (var2.getBlockEntity(var3) instanceof RiftProjectorBlockEntity var6 && var4 instanceof ServerPlayer var7) {
         var6.openMenu(var7);
      }

      return InteractionResult.CONSUME;
   }

   protected void neighborChanged(BlockState var1, Level var2, BlockPos var3, Block var4, BlockPos var5, boolean var6) {
      super.neighborChanged(var1, var2, var3, var4, var5, var6);
      if (var2 instanceof ServerLevel var7 && var2.getBlockEntity(var3) instanceof RiftProjectorBlockEntity var8) {
         var8.onNeighborChanged(var7);
      }
   }

   protected boolean hasAnalogOutputSignal(BlockState var1) {
      return true;
   }

   protected int getAnalogOutputSignal(BlockState var1, Level var2, BlockPos var3) {
      return var2.getBlockEntity(var3) instanceof RiftProjectorBlockEntity var4 ? var4.getComparatorSignal() : 0;
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var1.is(var4.getBlock()) && var2.getBlockEntity(var3) instanceof RiftProjectorBlockEntity var6) {
         var6.shutdownNow();
         Containers.dropItemStack(var2, var3.getX(), var3.getY(), var3.getZ(), var6.getFuel().getStackInSlot(0));
         Containers.dropItemStack(var2, var3.getX(), var3.getY(), var3.getZ(), var6.takeCoreForDrop());
      }

      super.onRemove(var1, var2, var3, var4, var5);
   }
}
