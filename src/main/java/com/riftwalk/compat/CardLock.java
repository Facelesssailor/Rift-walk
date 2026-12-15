package com.riftwalk.compat;

import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.machine.TimeBubble;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * 2.167: the keycard, a second safety on the worst actions (DETONATE, SAFE OFF, the Lance's KEY). It is there only
 * while a card reader (Lights & Controls) is tuned to the machine's CARD channel; then the action is refused unless a
 * card was swiped in the last ten seconds. Take the reader away and the machine works as before.
 */
public final class CardLock {
   public static final long WINDOW = 200L;
   private static final Map<String, Long> SWIPED = new ConcurrentHashMap<>();

   private CardLock() {
   }

   private static String key(ServerLevel level, LinkHost host) {
      return level.dimension().location() + "@" + host.linkPos().asLong();
   }

   /** The CARD channel came on: a card was swiped at a reader tuned to this machine. */
   public static void swiped(ServerLevel level, LinkHost host) {
      SWIPED.put(key(level, host), level.getGameTime());
      level.playSound(null, host.linkPos(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
   }

   /** Is a reader tuned to this machine (so the card is needed)? */
   public static boolean fitted(ServerLevel level, LinkHost host) {
      return CreateHook.hasTransmitter(level, host, RiftChannels.CARD);
   }

   /** May the worst action go ahead: no reader fitted, or a card swiped within the last ten seconds. */
   public static boolean ok(ServerLevel level, LinkHost host) {
      if (!fitted(level, host)) {
         return true;
      }
      long at = SWIPED.getOrDefault(key(level, host), Long.MIN_VALUE / 2);
      return level.getGameTime() - at <= WINDOW;
   }

   /** Refused for want of a card: a short line on the action bar for whoever is near, and the fail click. */
   public static void refuse(ServerLevel level, LinkHost host) {
      level.playSound(null, host.linkPos(), SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
      for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, new AABB(host.linkPos()).inflate(24.0))) {
         TimeBubble.bar(p, Component.translatable("ui.riftwalk.card.swipe"));
      }
   }
}
