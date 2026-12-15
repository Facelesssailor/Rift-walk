package com.riftwalk.travel;

import com.riftwalk.RiftConfig;
import com.riftwalk.network.OpenRiftScreenPayload.DimOption;
import com.riftwalk.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;

@EventBusSubscriber(modid = "riftwalk")
public class VisitedDimensions {
   public static void markVisited(ServerPlayer var0, ResourceKey<Level> var1) {
      HashSet var2 = (HashSet)var0.getData(ModAttachments.VISITED_DIMENSIONS);
      if (var2.add(var1.location())) {
         var0.setData(ModAttachments.VISITED_DIMENSIONS, var2);
      }
   }

   public static boolean hasVisited(ServerPlayer var0, ResourceKey<Level> var1) {
      return var0.level().dimension() == var1 || ((HashSet)var0.getData(ModAttachments.VISITED_DIMENSIONS)).contains(var1.location());
   }

   public static boolean isAllowedDestination(ServerPlayer var0, ResourceKey<Level> var1) {
      if (var1 == var0.level().dimension()) {
         return true;
      } else if (!(Boolean)RiftConfig.get(RiftConfig.ALLOW_CROSS_DIMENSION)) {
         return false;
      } else {
         return ((List)RiftConfig.get(RiftConfig.DIMENSION_BLACKLIST)).contains(var1.location().toString())
            ? false
            : !(Boolean)RiftConfig.get(RiftConfig.REQUIRE_VISITED) || hasVisited(var0, var1);
      }
   }

   public static List<DimOption> destinationsFor(ServerPlayer var0) {
      MinecraftServer var1 = var0.getServer();
      ArrayList var2 = new ArrayList();
      if (var1 == null) {
         return var2;
      }

      ArrayList<ServerLevel> var3 = new ArrayList<>();
      var1.getAllLevels().forEach(var3::add);
      var3.sort(Comparator.comparingInt((ServerLevel var0x) -> order(var0x.dimension())).thenComparing((ServerLevel var0x) -> var0x.dimension().location().toString()));

      for (ServerLevel var5 : (java.lang.Iterable<ServerLevel>)(Object)(var3)) {
         if (isAllowedDestination(var0, var5.dimension())) {
            var2.add(new DimOption(var5.dimension().location(), var5.dimensionType().coordinateScale()));
         }
      }

      return var2;
   }

   private static int order(ResourceKey<Level> var0) {
      if (var0 == Level.OVERWORLD) {
         return 0;
      } else if (var0 == Level.NETHER) {
         return 1;
      } else {
         return var0 == Level.END ? 2 : 3;
      }
   }

   private static boolean hasAdvancement(ServerPlayer var0, String var1) {
      MinecraftServer var2 = var0.getServer();
      if (var2 == null) {
         return false;
      }

      AdvancementHolder var3 = var2.getAdvancements().get(ResourceLocation.parse(var1));
      return var3 != null && var0.getAdvancements().getOrStartProgress(var3).isDone();
   }

   @SubscribeEvent
   public static void onLogin(PlayerLoggedInEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         markVisited(var1, var1.level().dimension());
         markVisited(var1, Level.OVERWORLD);
         if (hasAdvancement(var1, "minecraft:story/enter_the_nether")) {
            markVisited(var1, Level.NETHER);
         }

         if (hasAdvancement(var1, "minecraft:story/enter_the_end")) {
            markVisited(var1, Level.END);
         }
      }
   }

   @SubscribeEvent
   public static void onChangeDimension(PlayerChangedDimensionEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         markVisited(var1, var0.getTo());
      }
   }

   @SubscribeEvent
   public static void onRespawn(PlayerRespawnEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         markVisited(var1, var1.level().dimension());
      }
   }
}
