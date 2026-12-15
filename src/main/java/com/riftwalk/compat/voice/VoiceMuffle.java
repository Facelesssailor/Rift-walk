package com.riftwalk.compat.voice;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.Bubbles;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class VoiceMuffle {
   private static volatile VoiceMuffle.Snapshot snap;
   private static final Map<UUID, float[]> STATE = new ConcurrentHashMap();
   private static final float ALPHA = 0.087F;
   private static final float GAIN = 0.5F;

   private VoiceMuffle() {
   }

   @SubscribeEvent
   public static void onTick(Post var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null && ModList.get().isLoaded("voicechat") && (Boolean)RiftConfig.get(RiftConfig.DESTABILIZER_MUFFLE)) {
         List var2 = Bubbles.active(var1.level);
         if (var2.isEmpty()) {
            snap = null;
         } else {
            Vec3 var3 = var1.gameRenderer.getMainCamera().getPosition();
            HashSet var4 = new HashSet();

            for (Player var6 : var1.level.players()) {
               Vec3 var7 = var6.getEyePosition();
               if (split(var2, var3, var7.x, var7.y, var7.z)) {
                  var4.add(var6.getUUID());
               }
            }

            snap = new VoiceMuffle.Snapshot(var3, List.copyOf(var2), var4);
         }
      } else {
         snap = null;
      }
   }

   private static boolean split(List<Bubbles.Bubble> var0, Vec3 var1, double var2, double var4, double var6) {
      for (Bubbles.Bubble var9 : var0) {
         if (var9.inside(var1.x, var1.y, var1.z) != var9.inside(var2, var4, var6)) {
            return true;
         }
      }

      return false;
   }

   static short[] entity(UUID var0, UUID var1, short[] var2) {
      VoiceMuffle.Snapshot var3 = snap;
      return var3 != null && var3.across().contains(var1) ? muffle(var0, var2) : pass(var0, var2);
   }

   static short[] at(UUID var0, double var1, double var3, double var5, short[] var7) {
      VoiceMuffle.Snapshot var8 = snap;
      return var8 != null && split(var8.bubbles(), var8.ear(), var1, var3, var5) ? muffle(var0, var7) : pass(var0, var7);
   }

   private static short[] pass(UUID var0, short[] var1) {
      STATE.remove(var0);
      return var1;
   }

   private static short[] muffle(UUID var0, short[] var1) {
      if (var1 != null && var1.length != 0) {
         float[] var2 = (float[])STATE.computeIfAbsent(var0, var0x -> new float[2]);
         short[] var3 = new short[var1.length];
         float var4 = var2[0];
         float var5 = var2[1];

         for (int var6 = 0; var6 < var1.length; var6++) {
            var4 += 0.087F * (var1[var6] - var4);
            var5 += 0.087F * (var4 - var5);
            int var7 = Math.round(var5 * 0.5F);
            var3[var6] = (short)Math.max(-32768, Math.min(32767, var7));
         }

         var2[0] = var4;
         var2[1] = var5;
         return var3;
      } else {
         STATE.remove(var0);
         return var1;
      }
   }

   private record Snapshot(Vec3 ear, List<Bubbles.Bubble> bubbles, Set<UUID> across) {
   }
}
