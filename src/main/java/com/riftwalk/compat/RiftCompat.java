package com.riftwalk.compat;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

public final class RiftCompat {
   private static List<RiftCompat.Provider> providers;
   private static boolean warned;

   private RiftCompat() {
   }

   private static List<RiftCompat.Provider> providers() {
      if (providers == null) {
         ArrayList var0 = new ArrayList();
         ModList var1 = ModList.get();
         if (var1.isLoaded("openpartiesandclaims")) {
            var0.add(new OpacProvider());
         }

         if (var1.isLoaded("ftbchunks")) {
            var0.add(new FtbChunksProvider());
         }

         if (var1.isLoaded("ftbteams")) {
            var0.add(new FtbTeamsProvider());
         }

         for (RiftCompat.Provider var3 : (java.lang.Iterable<RiftCompat.Provider>)(Object)(var0)) {
            RiftWalkMod.LOGGER.info("Rift Walk: {} compatibility enabled", var3.name());
         }

         providers = var0;
      }

      return providers;
   }

   private static void warn(RiftCompat.Provider var0, Throwable var1) {
      if (!warned) {
         warned = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: {} integration failed, ignoring it from now on", var0.name(), var1);
      }
   }

   public static boolean canEnter(ServerPlayer var0, ServerLevel var1, BlockPos var2) {
      return canEnter(var0, var1, var2, true, true);
   }

   private static boolean canEnter(ServerPlayer var0, ServerLevel var1, BlockPos var2, boolean var3, boolean var4) {
      if (!(Boolean)RiftConfig.get(RiftConfig.RESPECT_CLAIMS)) {
         return true;
      }

      if (var3 && var0.hasPermissions(2) && (Boolean)RiftConfig.get(RiftConfig.OPS_BYPASS_CLAIMS)) {
         return true;
      }

      for (RiftCompat.Provider var6 : providers()) {
         try {
            if (!var6.canEnter(var0, var1, var2, var4)) {
               return false;
            }
         } catch (Throwable var8) {
            warn(var6, var8);
         }
      }

      return true;
   }

   public static boolean isAlly(ServerPlayer var0, Entity var1) {
      if (var1 == var0) {
         return true;
      } else if (var1.isAlliedTo(var0)) {
         return true;
      } else if (var1 instanceof OwnableEntity var2 && var2.getOwnerUUID() != null) {
         UUID var3 = var2.getOwnerUUID();
         return var3.equals(var0.getUUID()) || arePlayersAllied(var0, var3);
      } else {
         return var1 instanceof Player var4 ? arePlayersAllied(var0, var4.getUUID()) : false;
      }
   }

   public static boolean hasPartySystem() {
      return !providers().isEmpty();
   }

   public static boolean ownersAllied(MinecraftServer var0, UUID var1, UUID var2) {
      if (var1.equals(var2)) {
         return true;
      } else {
         ServerPlayer var3 = var0.getPlayerList().getPlayer(var1);
         ServerPlayer var4 = var0.getPlayerList().getPlayer(var2);
         if (var3 != null && var4 != null && var3.isAlliedTo(var4)) {
            return true;
         } else if (var3 != null) {
            return arePlayersAllied(var3, var2);
         } else {
            return var4 != null ? arePlayersAllied(var4, var1) : false;
         }
      }
   }

   public static boolean arePlayersAllied(ServerPlayer var0, UUID var1) {
      if (var0.getUUID().equals(var1)) {
         return true;
      }

      for (RiftCompat.Provider var3 : providers()) {
         try {
            if (var3.areAllies(var0, var1)) {
               return true;
            }
         } catch (Throwable var5) {
            warn(var3, var5);
         }
      }

      return false;
   }

   public static boolean canStrikeAt(ServerPlayer var0, Entity var1) {
      return !(var1.level() instanceof ServerLevel var2 && !canEnter(var0, var2, var1.blockPosition(), false, false));
   }

   public static boolean isFriendlyPet(ServerPlayer var0, Entity var1) {
      return var1 instanceof OwnableEntity var2 && var2.getOwnerUUID() != null
         ? var2.getOwnerUUID().equals(var0.getUUID()) || arePlayersAllied(var0, var2.getOwnerUUID())
         : false;
   }

   public static void underOwnRules(Entity var0, Runnable var1) {
      MinecraftServer var2 = var0.getServer();
      ArrayList var3 = new ArrayList();
      if (var2 != null) {
         for (RiftCompat.Provider var5 : providers()) {
            try {
               var5.givePass(var2, var0.getUUID());
               var3.add(var5);
            } catch (Throwable var16) {
               warn(var5, var16);
            }
         }
      }

      try {
         var1.run();
      } finally {
         for (RiftCompat.Provider var9 : (java.lang.Iterable<RiftCompat.Provider>)(Object)(var3)) {
            try {
               var9.removePass(var2, var0.getUUID());
            } catch (Throwable var15) {
               warn(var9, var15);
            }
         }
      }
   }

   public static boolean canAffect(ServerPlayer var0, Entity var1) {
      return isAlly(var0, var1) ? false : !(var1.level() instanceof ServerLevel var2 && !canEnter(var0, var2, var1.blockPosition()));
   }

   interface Provider {
      String name();

      default boolean canEnter(ServerPlayer var1, ServerLevel var2, BlockPos var3, boolean var4) {
         return true;
      }

      default boolean areAllies(ServerPlayer var1, UUID var2) {
         return false;
      }

      default void givePass(MinecraftServer var1, UUID var2) {
      }

      default void removePass(MinecraftServer var1, UUID var2) {
      }
   }
}
