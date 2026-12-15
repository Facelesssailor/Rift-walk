package com.riftwalk.client;

import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 2.109, overload effect 4: the sky comes loose. While the camera is inside an overloading Destabilizer's field the
 * client's clock is pushed ahead, faster as the countdown runs out, so the sun and moon race across the sky; during the
 * frozen blast it stops dead; once out of it, the sky swings back to the real time over about a second. Only this
 * client's sky is touched: the server's time, and everyone else's, never change.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class OverloadClient {
   private static double applied;
   private static long lastSet = Long.MIN_VALUE;
   private static long base;
   private static float want;
   private static boolean frozen;

   private OverloadClient() {
   }

   /** Called by each Destabilizer every client tick. */
   public static void note(RiftDestabilizerBlockEntity be) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }
      Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
      Vec3 c = be.hasField() ? be.getFieldCentre() : Vec3.atBottomCenterOf(be.getBlockPos()).add(0.0, 4.5, 0.0);
      double r = be.hasField() ? Math.max(8.0, be.getFieldRadius()) : 14.0;
      if (cam.distanceToSqr(c) > r * r) {
         return;
      }
      long now = mc.level.getGameTime();
      long since = now - be.getRuptureAt();
      if (since >= RiftDestabilizerBlockEntity.BLAST_LEAD && since < RiftDestabilizerBlockEntity.BLAST_LEAD + RiftDestabilizerBlockEntity.FREEZE_TICKS) {
         frozen = true;
      } else if (be.getOverloadTicks() > 0) {
         float frac = 1.0F - be.getOverloadTicks() / (float)RiftDestabilizerBlockEntity.OVERLOAD_TICKS;
         want = Math.max(want, 30.0F + 260.0F * frac * frac);
      }
   }

   @SubscribeEvent
   public static void tick(ClientTickEvent.Post e) {
      ClientLevel lv = Minecraft.getInstance().level;
      if (lv == null) {
         applied = 0.0;
         lastSet = Long.MIN_VALUE;
         return;
      }
      long cur = lv.getDayTime();
      if (lastSet != Long.MIN_VALUE && (cur == lastSet || cur == lastSet + 1L)) {
         base += cur - lastSet;
      } else {
         base = cur;
      }
      if (frozen) {
         applied -= cur - (lastSet == Long.MIN_VALUE ? cur : lastSet);
      } else if (want > 0.0F) {
         applied += want;
      } else if (applied != 0.0) {
         applied *= 0.82;
         if (Math.abs(applied) < 2.0) {
            applied = 0.0;
         }
      }
      want = 0.0F;
      frozen = false;
      if (applied == 0.0 && lastSet == Long.MIN_VALUE) {
         lastSet = cur;
         return;
      }
      long set = base + (long)applied;
      if (set != cur) {
         lv.setDayTime(set);
      }
      lastSet = set;
   }
}
