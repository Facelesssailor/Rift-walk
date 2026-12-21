package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2.153: a Ward Pylon. One block to place; it stands a tower seven blocks tall above itself (drawn by its renderer,
 * with an invisible solid column for the body). It does nothing by itself: a Ward Console within 48 blocks wakes it,
 * links it into a ring with its neighbours and tells it what to show.
 */
public class WardPylonBlock extends BaseEntityBlock {
   public static final MapCodec<WardPylonBlock> CODEC = simpleCodec(WardPylonBlock::new);
   public static final int HEIGHT = 7;

   public WardPylonBlock(Properties var1) {
      super(var1);
   }

   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.ENTITYBLOCK_ANIMATED;
   }

   // 0.3.7.15: the pylon's own block is the shape of what is drawn in its cell (its foot), not a full cube
   protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s, net.minecraft.world.level.BlockGetter g, BlockPos p, net.minecraft.world.phys.shapes.CollisionContext c) {
      net.minecraft.world.phys.shapes.VoxelShape v = ModelBody.peek(g, p);
      return v != null ? v : net.minecraft.world.phys.shapes.Shapes.block();
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new WardPylonBlockEntity(var1, var2);
   }

   /**
    * The body: unseen solid cells for the tower above the block and the foot round it (the model is three wide at
    * the ground), wherever there is room. The pylon remembers which cells it stood and takes only those away again.
    */
   public static void standBody(Level var0, BlockPos var1) {
      if (!(var0.getBlockEntity(var1) instanceof WardPylonBlockEntity var2)) {
         return;
      }
      BlockState var3 = ModBlocks.RIFT_STRUCTURE.get().defaultBlockState();
      java.util.List<BlockPos> var4 = new java.util.ArrayList<>();
      for (int var5 = 1; var5 < HEIGHT; var5++) {
         var4.add(var1.above(var5));
      }
      for (int var6 = -1; var6 <= 1; var6++) {
         for (int var7 = -1; var7 <= 1; var7++) {
            if (var6 != 0 || var7 != 0) {
               var4.add(var1.offset(var6, 0, var7));
            }
         }
      }
      boolean var8 = true;
      for (BlockPos var10 : var4) {
         boolean var11 = var10.getX() == var1.getX() && var10.getZ() == var1.getZ();
         if (var2.body.contains(var10) || var11 && !var8) {
            continue;
         }
         BlockState var12 = var0.getBlockState(var10);
         if (!var12.canBeReplaced() || var12.is(ModBlocks.RIFT_STRUCTURE.get())) {
            var8 &= !var11;          // the tower stops at the first thing in its way
            continue;
         }
         var0.setBlock(var10, var3, 3);
         var2.body.add(var10.immutable());
      }
      var2.setChanged();
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (var1 instanceof ServerLevel) {
         standBody(var1, var2);
      }
   }

   protected void onPlace(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      super.onPlace(var1, var2, var3, var4, var5);
      if (!var2.isClientSide && !var4.is(this)) {
         standBody(var2, var3);
      }
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this) && !var2.isClientSide && var2.getBlockEntity(var3) instanceof WardPylonBlockEntity var6) {
         for (BlockPos var8 : var6.body) {
            if (var2.getBlockState(var8).is(ModBlocks.RIFT_STRUCTURE.get())) {
               var2.setBlock(var8, Blocks.AIR.defaultBlockState(), 3);
            }
         }
      }
      super.onRemove(var1, var2, var3, var4, var5);
   }

   @Nullable
   public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level var1, BlockState var2, net.minecraft.world.level.block.entity.BlockEntityType<T> var3) {
      return var1.isClientSide ? createTickerHelper(var3, com.riftwalk.registry.ModBlockEntities.WARD_PYLON.get(), (l, p, st, be) -> be.clientTick())
         : createTickerHelper(var3, com.riftwalk.registry.ModBlockEntities.WARD_PYLON.get(), (l, p, st, be) -> be.serverTick());
   }
}
