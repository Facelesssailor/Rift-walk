package com.riftwalk.entity;

import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftLinks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;

@EventBusSubscriber(modid = "riftwalk")
public final class RiftCleanup {
   private static final Set<RiftEntity> LIVE = Collections.newSetFromMap(new WeakHashMap());

   private RiftCleanup() {
   }

   static void track(RiftEntity var0) {
      LIVE.add(var0);
   }

   @SubscribeEvent
   public static void onJoin(EntityJoinLevelEvent var0) {
      if (var0.getLevel() instanceof ServerLevel var1) {
         if (!(var0.getEntity() instanceof StableRiftEntity var4 && (var4.getLinkId() == null || !RiftLinks.get(var1.getServer()).isOpen(var4.getLinkId())))) {
            if (var0.getEntity() instanceof RiftEntity var5) {
               track(var5);
            }

            if (var0.getEntity() instanceof ItemEntity var6 && var0.loadedFromDisk() && var6.getPersistentData().getBoolean("riftwalk_adrift")) {
               RiftDestabilizerBlockEntity.settle(var6);
            }
         } else {
            var0.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public static void onServerTick(Post var0) {
      if (var0.getServer().getTickCount() % 5 == 0 && !LIVE.isEmpty()) {
         for (RiftEntity var2 : (java.lang.Iterable<RiftEntity>)(Object)(new ArrayList(LIVE))) {
            if (var2.isRemoved()) {
               LIVE.remove(var2);
            } else if (var2.level() instanceof ServerLevel var3
               && !var3.isPositionEntityTicking(var2.blockPosition())
               && (var2.isClosing() || var2.isExpired(var3.getGameTime()))) {
               var2.discard();
               LIVE.remove(var2);
            }
         }
      }
   }
}
