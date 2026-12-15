package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

public class RiftBreakerBlock extends RiftPanelBlock {
   public static final MapCodec<RiftBreakerBlock> CODEC = simpleCodec(RiftBreakerBlock::new);
   public static final BooleanProperty ON = BooleanProperty.create("on");

   public RiftBreakerBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH)).setValue(ON, true));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING, ON});
   }

   @Override
   protected int depth() {
      return 7;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      boolean var6 = !(Boolean)var1.getValue(ON);
      var2.setBlock(var3, (BlockState)var1.setValue(ON, var6), 3);
      var2.playSound(null, var3, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, var6 ? 0.7F : 0.5F);
      var2.playSound(null, var3, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, var6 ? 0.6F : 0.45F);
      TimeBubble.bar(var4,
         Component.translatable(var6 ? "ui.riftwalk.breaker.on" : "ui.riftwalk.breaker.off").withStyle(var6 ? ChatFormatting.GREEN : ChatFormatting.RED), true
      );
      RiftProjectorBlockEntity var7 = controller(var2, var3);
      if (var7 != null && var2 instanceof ServerLevel) {
         var7.refreshBreakers();
      }

      return InteractionResult.CONSUME;
   }
}
