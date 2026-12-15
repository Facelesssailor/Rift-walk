package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class RiftAnchorBlock extends BaseEntityBlock {
   public static final int RANGE = 64;
   public static final MapCodec<RiftAnchorBlock> CODEC = simpleCodec(RiftAnchorBlock::new);

   public RiftAnchorBlock(Properties var1) {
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
      return new RiftAnchorBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return createTickerHelper(
         var3, (BlockEntityType)ModBlockEntities.RIFT_ANCHOR.get(), var1.isClientSide ? RiftAnchorBlockEntity::clientTick : RiftAnchorBlockEntity::serverTick
      );
   }

   protected void onPlace(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      super.onPlace(var1, var2, var3, var4, var5);
      if (var2 instanceof ServerLevel var6 && !var4.is(this)) {
         RiftAnchors.add(var6, var3);
      }
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (var2 instanceof ServerLevel var6 && !var4.is(this)) {
         RiftAnchors.remove(var6, var3);
      }

      super.onRemove(var1, var2, var3, var4, var5);
   }

   public void animateTick(BlockState var1, Level var2, BlockPos var3, RandomSource var4) {
      if (var4.nextInt(3) == 0) {
         var2.addParticle(
            var4.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
            var3.getX() + 0.5 + (var4.nextDouble() - 0.5) * 0.5,
            var3.getY() + 1.05,
            var3.getZ() + 0.5 + (var4.nextDouble() - 0.5) * 0.5,
            0.0,
            0.03 + var4.nextDouble() * 0.03,
            0.0
         );
      }
   }
}
