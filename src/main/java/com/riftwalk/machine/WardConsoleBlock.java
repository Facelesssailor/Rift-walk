package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2.153: the Ward Console's desk. Place it inside the ring of pylons: it stands its two consoles (WARD and LAYERS) a
 * block off the floor, takes power on any side, and runs every Ward Pylon within 48 blocks.
 */
public class WardConsoleBlock extends BaseEntityBlock {
   public static final MapCodec<WardConsoleBlock> CODEC = simpleCodec(WardConsoleBlock::new);

   public WardConsoleBlock(Properties var1) {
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
      return new WardConsoleBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return var1.isClientSide ? null : createTickerHelper(var3, (BlockEntityType)ModBlockEntities.WARD_CONSOLE.get(), WardConsoleBlockEntity::serverTick);
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (var1 instanceof ServerLevel var6 && var1.getBlockEntity(var2) instanceof WardConsoleBlockEntity var7) {
         var7.face(var6, var4 != null ? var4.getDirection() : Direction.NORTH);
      }
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this) && var2 instanceof ServerLevel var6 && var2.getBlockEntity(var3) instanceof WardConsoleBlockEntity var7) {
         var7.dismantle(var6);
      }
      super.onRemove(var1, var2, var3, var4, var5);
   }
}
