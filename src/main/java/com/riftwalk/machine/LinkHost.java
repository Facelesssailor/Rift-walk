package com.riftwalk.machine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public interface LinkHost {
   Level linkLevel();

   BlockPos linkPos();

   boolean linkAlive();

   List<LinkHost.Channel> linkChannels();

   int linkOutput(LinkHost.Channel var1);

   void linkInput(LinkHost.Channel var1, int var2, int var3, long var4);

   /** Where this input really stands on the machine (0..15), or -1 if the machine does not say. Used by the Rift Control Desk. */
   default int linkSwitch(LinkHost.Channel var1) {
      return -1;
   }

   record Channel(String key, boolean input, Item item) {
   }
}
