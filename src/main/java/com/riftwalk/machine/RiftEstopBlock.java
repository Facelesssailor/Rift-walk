package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftEstopBlock extends RiftPanelBlock implements EntityBlock {
   public static final MapCodec<RiftEstopBlock> CODEC = simpleCodec(RiftEstopBlock::new);

   public RiftEstopBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected int depth() {
      return 16;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return StationShapes.turned(
         (Direction)var1.getValue(FACING),
         new double[]{1.0, 0.0, 2.0, 15.0, 1.0, 15.0, 2.0, 1.0, 4.0, 14.0, 13.0, 15.0, 1.0, 12.0, 2.0, 15.0, 17.5, 15.0, 0.0, 0.0, 15.0, 16.0, 24.0, 16.0}
      );
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      RiftProjectorBlockEntity var6 = controller(var2, var3);
      if (var6 != null && var6.isFormed() && RiftProjectorMultiblock.isStationPart(var2, var3)) {
         ServerLevel var7 = (ServerLevel)var2;
         long var8 = var7.getGameTime();
         boolean var10 = var6.isEstopped();
         if (var2.getBlockEntity(var3) instanceof RiftEstopBlockEntity var11) {
            var11.pressed(var8);
         }

         var2.playSound(null, var3, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.2F, 0.5F);
         if (!var10) {
            var6.emergencyStop();
            if (var2.getBlockEntity(var3) instanceof RiftEstopBlockEntity var13) {
               var13.lockedUntil(var6.getEstopUntil());
            }
         }

         long var14 = Math.max(0L, (var6.getEstopUntil() - var8 + 19L) / 20L);
         TimeBubble.bar(var4,
            Component.translatable(var10 ? "ui.riftwalk.estop.locked" : "ui.riftwalk.estop.pressed", new Object[]{var14}).withStyle(ChatFormatting.RED), true
         );
         return InteractionResult.CONSUME;
      } else {
         return InteractionResult.CONSUME;
      }
   }

   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftEstopBlockEntity(var1, var2);
   }

   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return !var1.isClientSide && var3 == ModBlockEntities.RIFT_ESTOP.get() ? (var0, var1x, var2x, var3x) -> ((RiftEstopBlockEntity)var3x).serverTick() : null;
   }
}
