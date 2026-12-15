package com.riftwalk.client;

import com.riftwalk.machine.BubbleZones;
import com.riftwalk.machine.TimeBubble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 2.139: the sky inside a time bubble, and only inside it. A visual trick on this client only: the real world clock is never touched.
 * While time races the sun, moon and stars wheel overhead (a whole day every five seconds); while time is frozen the
 * sky stops dead; between the two it runs on to the right time of day and carries on as normal.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class BubbleSky {
   private static long offset;          // true day time minus game time, measured while we are not touching the sky
   private static boolean haveOffset;
   private static long spin;            // how far ahead of the true time the sky is being shown
   private static long frozenAt = -1L;  // the day time the sky is stopped at
   private static ClientLevel last;

   private BubbleSky() {
   }

   @SubscribeEvent
   public static void onTick(ClientTickEvent.Post ev) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel lv = mc.level;
      if (lv == null || mc.player == null || mc.isPaused()) {
         return;
      }
      if (lv != last) {
         last = lv;
         haveOffset = false;
         spin = 0L;
         frozenAt = -1L;
      }
      long now = lv.getGameTime();
      boolean touching = spin != 0L || frozenAt >= 0L;
      if (!touching || !haveOffset) {
         offset = lv.getDayTime() - now;
         haveOffset = true;
      }
      long truth = now + offset;
      BubbleZones.Zone z = BubbleZones.at(mc.player.position(), now);
      // 2.152: only inside a bubble (owner). 2.151 had shown it to the whole dimension; that is taken out again. The
      // camera decides, not the player's feet, and stepping out of the bubble puts the sky back at once
      z = BubbleZones.at(mc.gameRenderer.getMainCamera().getPosition(), now);
      int phase = z == null ? 2 : z.phase(now);
      if (phase == TimeBubble.SLOW) {
         phase = 0;   // the sky stops for a slowed field too
      }
      if (phase == 0) {
         if (frozenAt < 0L) {
            frozenAt = truth + spin;
         }
         spin = frozenAt - truth;
         lv.setDayTime(frozenAt);
         return;
      }
      frozenAt = -1L;
      if (phase == 1) {
         spin += 240L;
      } else if (spin != 0L) {
         // 2.152: out of the bubble (or the race is over): the true sky, now. It used to wheel on for up to two and a
         // half seconds to come round to the right time, which showed the racing sky to someone standing outside
         if (z != null) {
            // still inside, the race has only ended: run on round to the true time, as before
            long rest = Math.floorMod(spin, 24000L);
            if (rest >= 480L && rest <= 24000L - 480L) {
               spin += 480L;
               lv.setDayTime(truth + spin);
               return;
            }
         }
         spin = 0L;
         lv.setDayTime(truth);
         return;
      } else {
         return;
      }
      lv.setDayTime(truth + spin);
   }
}
