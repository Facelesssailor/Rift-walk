package com.riftwalk.compat.create;

import com.riftwalk.compat.MachineLines;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

/** 2.167: the goggles readout for a machine (client side, from the lines the server sent). */
public final class MachineGoggles {
   private MachineGoggles() {
   }

   public static boolean add(BlockEntity be, List<Component> tooltip) {
      if (be.getLevel() == null) {
         return false;
      }
      String[] lines = MachineLines.get(be.getLevel(), be.getBlockPos());
      if (lines.length == 0) {
         return false;
      }
      tooltip.add(Component.literal("    " + lines[0]).withStyle(ChatFormatting.GOLD));
      for (int i = 1; i < lines.length; i++) {
         if (!lines[i].isEmpty()) {
            tooltip.add(Component.literal("     " + lines[i]).withStyle(ChatFormatting.GRAY));
         }
      }
      return true;
   }
}
