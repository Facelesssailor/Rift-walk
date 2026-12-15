package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 2.140: the Courier Bay, a Rift Spire add-on. Right-click to open, sneak + right-click to pick the destination, a redstone pulse (or SEND on the Spire desk) to dispatch. */
public class RiftCourierBlock extends BaseEntityBlock {
   public static final MapCodec<RiftCourierBlock> CODEC = simpleCodec(RiftCourierBlock::new);
   private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 10, 16), Block.box(3, 10, 3, 13, 16, 13));

   public RiftCourierBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(this.stateDefinition.any().setValue(FORMED, false));
   }

   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   public static final net.minecraft.world.level.block.state.properties.BooleanProperty FORMED = net.minecraft.world.level.block.state.properties.BooleanProperty.create("formed");

   protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> var1) {
      var1.add(FORMED);
   }

   protected RenderShape getRenderShape(BlockState var1) {
      // 2.150: formed, the bay is drawn as the launch tube by its renderer
      return var1.getValue(FORMED) ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.MODEL;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return var1.getValue(FORMED) ? net.minecraft.world.phys.shapes.Shapes.block() : SHAPE;
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftCourierBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return var1.isClientSide ? null : createTickerHelper(var3, (BlockEntityType)ModBlockEntities.RIFT_COURIER.get(), RiftCourierBlockEntity::serverTick);
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (var1 instanceof ServerLevel var6 && var1.getBlockEntity(var2) instanceof RiftCourierBlockEntity var7) {
         var7.enrol(var6);
         var7.placeConsole(var6, var4 != null ? var4.getDirection().getOpposite() : null);
      }
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }
      if (var2.getBlockEntity(var3) instanceof RiftCourierBlockEntity var6 && var4 instanceof ServerPlayer var7) {
         if (var7.isShiftKeyDown()) {
            var6.cycleDestination(var7);
         } else {
            var6.enrol((ServerLevel)var2);
            var7.openMenu(var6, var0x -> RiftCourierMenu.write(var0x, var6, (ServerLevel)var2));
         }
      }
      return InteractionResult.CONSUME;
   }

   protected void neighborChanged(BlockState var1, Level var2, BlockPos var3, Block var4, BlockPos var5, boolean var6) {
      super.neighborChanged(var1, var2, var3, var4, var5, var6);
      if (var2 instanceof ServerLevel var7 && var2.getBlockEntity(var3) instanceof RiftCourierBlockEntity var8) {
         var8.redstone(var7, var2.hasNeighborSignal(var3));
      }
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this)) {
         if (var2 instanceof ServerLevel var6 && var2.getBlockEntity(var3) instanceof RiftCourierBlockEntity var7) {
            var7.resign(var6);
            Containers.dropContents(var2, var3, var7);
         }
      }
      super.onRemove(var1, var2, var3, var4, var5);
   }
}
