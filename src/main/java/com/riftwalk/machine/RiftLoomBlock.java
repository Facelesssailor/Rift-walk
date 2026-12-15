package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** 2.142: the Chrono Loom (stage 1: a single block; the full-size machine comes in stage 2). */
public class RiftLoomBlock extends BaseEntityBlock {
   public static final MapCodec<RiftLoomBlock> CODEC = simpleCodec(RiftLoomBlock::new);

   public RiftLoomBlock(Properties var1) {
      super(var1);
   }

   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.MODEL;
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftLoomBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return createTickerHelper(var3, (BlockEntityType)ModBlockEntities.RIFT_LOOM.get(), var1.isClientSide ? RiftLoomBlockEntity::clientTick : RiftLoomBlockEntity::serverTick);
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (var1 instanceof ServerLevel var6 && var1.getBlockEntity(var2) instanceof RiftLoomBlockEntity var7) {
         if (var4 instanceof ServerPlayer var8) {
            var7.allow(var8.getUUID(), var8.getGameProfile().getName(), true);
         }
         var7.placeConsoles(var6, var4 != null ? var4.getDirection().getOpposite() : null);
      }
   }

   protected ItemInteractionResult useItemOn(ItemStack var1, BlockState var2, Level var3, BlockPos var4, Player var5, InteractionHand var6, BlockHitResult var7) {
      if (var1.is(ModBlocks.TEMPORAL_CORE.get())) {
         if (!var3.isClientSide && var3.getBlockEntity(var4) instanceof RiftLoomBlockEntity var8 && var5 instanceof ServerPlayer var9) {
            if (var8.seatCore(var9) && !var5.getAbilities().instabuild) {
               var1.shrink(1);
            }
         }
         return ItemInteractionResult.sidedSuccess(var3.isClientSide);
      }
      return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (!var2.isClientSide && var2.getBlockEntity(var3) instanceof RiftLoomBlockEntity var6 && var4 instanceof ServerPlayer var7) {
         var7.openMenu(var6, var3);
      }
      return InteractionResult.sidedSuccess(var2.isClientSide);
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this) && var2 instanceof ServerLevel var6 && var2.getBlockEntity(var3) instanceof RiftLoomBlockEntity var7) {
         var7.dismantle(var6);
      }
      super.onRemove(var1, var2, var3, var4, var5);
   }
}
