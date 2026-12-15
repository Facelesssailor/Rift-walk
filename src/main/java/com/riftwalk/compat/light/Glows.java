package com.riftwalk.compat.light;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class Glows {
   private static final Map<String, Glows.Seen> WANTED = new HashMap();
   private static Boolean on;

   private Glows() {
   }

   private static boolean on() {
      if (on == null) {
         on = ModList.get().isLoaded("veil");
      }

      return on;
   }

   public static void want(String var0, Glows.Glow var1) {
      if (on() && !(var1.brightness() <= 0.01F) && (Boolean)RiftConfig.get(RiftConfig.VEIL_LIGHTS)) {
         Minecraft var2 = Minecraft.getInstance();
         WANTED.put(var0, new Glows.Seen(var1, var2.level != null ? var2.level.getGameTime() : 0L));
      }
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      if (on()) {
         if (!(Boolean)RiftConfig.get(RiftConfig.VEIL_LIGHTS)) {
            WANTED.clear();
         }

         Minecraft var1 = Minecraft.getInstance();

         try {
            if (var1.level == null) {
               WANTED.clear();
               VeilLights.sync(Map.of());
               return;
            }

            long var2 = var1.level.getGameTime();
            WANTED.values().removeIf(var2x -> var2 - var2x.at() > 3L || var2 < var2x.at());
            HashMap var4 = new HashMap();
            WANTED.forEach((var1x, var2x) -> var4.put(var1x, var2x.glow()));
            VeilLights.sync(var4);
         } catch (Throwable var6) {
            on = false;
            WANTED.clear();
            RiftWalkMod.LOGGER.warn("Rift Walk: Veil lighting failed, switching it off ({})", var6.toString());

            try {
               VeilLights.sync(Map.of());
            } catch (Throwable var5) {
            }
         }
      }
   }

   public record Glow(double x, double y, double z, float radius, float r, float g, float b, float brightness) {
   }

   private record Seen(Glows.Glow glow, long at) {
   }
}
