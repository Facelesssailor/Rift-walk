package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

public class RiftSignalPortBlock extends Block {
   public static final IntegerProperty POWER = BlockStateProperties.POWER;

   public RiftSignalPortBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(POWER, 0));
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{POWER});
   }

   protected boolean isSignalSource(BlockState var1) {
      return true;
   }

   protected int getSignal(BlockState var1, BlockGetter var2, BlockPos var3, Direction var4) {
      int var5 = (Integer)var1.getValue(POWER);
      if (var5 == 0) {
         return 0;
      }

      BlockState var6 = var2.getBlockState(var3.relative(var4.getOpposite()));
      return isMachinePart(var6) ? 0 : var5;
   }

   private static boolean isMachinePart(BlockState var0) {
      return RiftProjectorMultiblock.isPlatformBlock(var0)
         || var0.is((Block)ModBlocks.RIFT_PROJECTOR.get())
         || var0.is((Block)ModBlocks.RESONANCE_COIL.get())
         || var0.is((Block)ModBlocks.RIFT_CONSOLE.get())
         || RiftProjectorMultiblock.isGhost(var0);
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      return RiftStructureBlock.openController(var2, var3, var4);
   }

   public void appendHoverText(ItemStack var1, TooltipContext var2, List<Component> var3, TooltipFlag var4) {
      var3.add(Component.translatable("block.riftwalk.rift_signal_port.desc").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("block.riftwalk.rift_signal_port.levels").withStyle(ChatFormatting.DARK_AQUA));
   }
}
