package com.riftwalk.compat.maps;

import com.riftwalk.client.RiftFavorites.Fav;
import java.util.List;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.minecraft.client.Minecraft;

final class WaystoneDestinations {
   private WaystoneDestinations() {
   }

   static void addTo(List<Fav> var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null) {
         for (Waystone var3 : WaystonesAPI.getActivatedWaystones(var1.player)) {
            if (var3.isValid()) {
               String var4 = var3.hasName() ? var3.getName().getString() : "Waystone";
               var0.add(new Fav("◆ " + var4, var3.getDimension().location().toString(), var3.getPos().getX() + 1, var3.getPos().getY(), var3.getPos().getZ()));
            }
         }
      }
   }
}
