package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.BlockHitResult;

public class RiftDisplayBlock extends RiftPanelBlock implements EntityBlock {
   public static final MapCodec<RiftDisplayBlock> CODEC = simpleCodec(RiftDisplayBlock::new);

   public RiftDisplayBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected int depth() {
      return 4;
   }

   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftDisplayBlockEntity((BlockEntityType<?>)ModBlockEntities.RIFT_DISPLAY.get(), var1, var2);
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (!var2.isClientSide && var2.getBlockEntity(var3) instanceof RiftDisplayBlockEntity var6) {
         var6.flip(var4.isShiftKeyDown() ? -1 : 1);
         var2.playSound(null, var3, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 1.6F);
      }

      return InteractionResult.sidedSuccess(var2.isClientSide);
   }
}
