package com.riftwalk.machine;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;

public class RiftShardItem extends Item {
   public RiftShardItem(Properties var1) {
      super(var1);
   }

   public void appendHoverText(ItemStack var1, TooltipContext var2, List<Component> var3, TooltipFlag var4) {
      BlockPos var5 = RiftChannels.tunedTo(var1);
      if (var5 == null) {
         var3.add(Component.translatable("item.riftwalk.rift_shard.untuned").withStyle(ChatFormatting.GRAY));
      } else {
         String var6 = RiftChannels.kindOf(var1);
         var3.add(
            Component.translatable("item.riftwalk.rift_shard.tuned." + var6, new Object[]{var5.getX(), var5.getY(), var5.getZ()})
               .withStyle(ChatFormatting.LIGHT_PURPLE)
         );
         if (!var4.isAdvanced() && !Screen.hasShiftDown()) {
            var3.add(Component.translatable("item.riftwalk.rift_shard.more").withStyle(ChatFormatting.DARK_GRAY));
         } else {
            var3.add(Component.translatable("item.riftwalk.rift_shard.how").withStyle(ChatFormatting.GRAY));

            for (LinkHost.Channel var8 : RiftChannels.of(var6)) {
               var3.add(
                  Component.literal(" ")
                     .append(var8.item().getDescription())
                     .append(": ")
                     .append(Component.translatable("item.riftwalk.rift_shard.channel." + var6 + "." + var8.key()))
                     .withStyle(var8.input() ? ChatFormatting.GOLD : ChatFormatting.AQUA)
               );
            }
         }
      }
   }
}
