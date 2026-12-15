package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class FieldWarp {
   private static float fed;
   private static float shown;
   private static float prevShown;

   private FieldWarp() {
   }

   /** 2.120: for /rwfx warp. */
   public static String debug() {
      return String.format("inside-the-bubble cast: %.2f", shown);
   }

   public static void feed(float var0) {
      fed = Math.max(fed, var0);
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      prevShown = shown;
      float var1 = RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_SCREEN_WARP) ? fed : 0.0F;
      shown = shown + Mth.clamp(var1 - shown, -0.025F, 0.025F);
      fed = 0.0F;
   }

   private static float time(double var0) {
      Minecraft var2 = Minecraft.getInstance();
      return var2.level == null ? 0.0F : (float)(var2.level.getGameTime() % 100000L + var0);
   }

   @SubscribeEvent
   public static void onFog(ComputeFogColor var0) {
      float var1 = Mth.lerp((float)var0.getPartialTick(), prevShown, shown) * 0.2F;
      if (!(var1 <= 0.001F)) {
         var0.setRed(Mth.lerp(var1, var0.getRed(), 0.55F));
         var0.setGreen(Mth.lerp(var1, var0.getGreen(), 0.3F));
         var0.setBlue(Mth.lerp(var1, var0.getBlue(), 0.85F));
      }
   }
}
