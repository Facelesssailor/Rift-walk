package com.riftwalk.compat.maps;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.client.RiftFavorites.Fav;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class MapMarkers {
   private static final Map<String, MapMarkers.Seen> SEEN = new ConcurrentHashMap();
   private static boolean xaeroBroken;
   private static boolean waystonesBroken;

   private MapMarkers() {
   }

   private static boolean xaero() {
      return !xaeroBroken && ModList.get().isLoaded("xaerominimap");
   }

   public static void report(MapMarkers.Marker var0) {
      if (xaero()) {
         Minecraft var1 = Minecraft.getInstance();
         SEEN.put(var0.id(), new MapMarkers.Seen(var0, var1.level != null ? var1.level.getGameTime() : 0L));
      }
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && xaero() && var1.level.getGameTime() % 40L == 0L) {
         long var2 = var1.level.getGameTime();
         SEEN.values().removeIf(var2x -> var2 - var2x.at() > 100L || var2 < var2x.at());
         ArrayList var4 = new ArrayList();

         for (MapMarkers.Seen var6 : SEEN.values()) {
            var4.add(var6.marker());
         }

         try {
            XaeroWaypoints.show(var4);
         } catch (Throwable var7) {
            xaeroBroken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: Xaero's map integration failed, switching it off ({})", var7.toString());
         }
      }
   }

   public static List<Fav> externalDestinations() {
      ArrayList var0 = new ArrayList();
      if (!waystonesBroken && ModList.get().isLoaded("waystones")) {
         try {
            WaystoneDestinations.addTo(var0);
         } catch (Throwable var3) {
            waystonesBroken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: Waystones integration failed, switching it off ({})", var3.toString());
         }
      }

      if (xaero()) {
         try {
            XaeroWaypoints.addTo(var0);
         } catch (Throwable var2) {
            xaeroBroken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: Xaero's waypoints couldn't be read, switching the integration off ({})", var2.toString());
         }
      }

      return var0;
   }

   public enum Kind {
      MACHINE,
      FIELD,
      RIFT_EXIT;
   }

   public record Marker(String id, MapMarkers.Kind kind, ResourceKey<Level> dim, int x, int y, int z, String name) {
   }

   private record Seen(MapMarkers.Marker marker, long at) {
   }
}
