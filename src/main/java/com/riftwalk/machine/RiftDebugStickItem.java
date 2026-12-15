package com.riftwalk.machine;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;

public class RiftDebugStickItem extends Item {
   public RiftDebugStickItem(Properties var1) {
      super(var1);
   }

   public InteractionResult useOn(UseOnContext var1) {
      if (var1.getPlayer() instanceof ServerPlayer var2) {
         if (!var2.isCreative()) {
            var2.displayClientMessage(Component.translatable("item.riftwalk.rift_debug_stick.creative").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
         } else {
            BlockPos var6 = RiftProjectorMultiblock.findController(var1.getLevel(), var1.getClickedPos());
            if (!(var6 != null && var1.getLevel().getBlockEntity(var6) instanceof RiftProjectorBlockEntity var4)) {
               var2.displayClientMessage(Component.translatable("item.riftwalk.rift_debug_stick.no_machine").withStyle(ChatFormatting.GRAY), true);
               return InteractionResult.FAIL;
            } else if (var1.getHand() != InteractionHand.OFF_HAND) {
               var4.debugCascade(var2, var2.isShiftKeyDown());
               return InteractionResult.SUCCESS;
            } else {
               return var4.debugPowerLoss(var2, var2.isShiftKeyDown()) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
         }
      } else {
         return InteractionResult.sidedSuccess(var1.getLevel().isClientSide);
      }
   }

   public void appendHoverText(ItemStack var1, TooltipContext var2, List<Component> var3, TooltipFlag var4) {
      var3.add(Component.translatable("item.riftwalk.rift_debug_stick.tip1").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_debug_stick.tip2").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_debug_stick.tip_power").withStyle(ChatFormatting.GRAY));
      var3.add(Component.translatable("item.riftwalk.rift_debug_stick.tip3").withStyle(ChatFormatting.DARK_GRAY));
   }

   public boolean isFoil(ItemStack var1) {
      return true;
   }
}
