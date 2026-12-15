package com.riftwalk.compat.light;

import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;

final class VeilLights {
   private static final Map<String, LightRenderHandle<PointLightData>> LIVE = new HashMap();

   private VeilLights() {
   }

   static void sync(Map<String, Glows.Glow> var0) {
      Iterator var1 = LIVE.entrySet().iterator();

      while (var1.hasNext()) {
         Entry var2 = (Entry)var1.next();
         if (!var0.containsKey(var2.getKey()) || !((LightRenderHandle)var2.getValue()).isValid()) {
            if (((LightRenderHandle)var2.getValue()).isValid()) {
               ((LightRenderHandle)var2.getValue()).free();
            }

            var1.remove();
         }
      }

      for (Entry var6 : var0.entrySet()) {
         Glows.Glow var3 = (Glows.Glow)var6.getValue();
         LightRenderHandle var4 = (LightRenderHandle)LIVE.get(var6.getKey());
         if (var4 == null) {
            var4 = VeilRenderSystem.renderer().getLightRenderer().addLight(new PointLightData());
            LIVE.put((String)var6.getKey(), var4);
         }

         ((PointLightData)var4.getLightData())
            .setPosition(var3.x(), var3.y(), var3.z())
            .setRadius(var3.radius())
            .setColor(var3.r(), var3.g(), var3.b())
            .setBrightness(var3.brightness());
         var4.markDirty();
      }
   }
}
