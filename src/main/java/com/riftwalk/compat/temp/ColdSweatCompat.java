package com.riftwalk.compat.temp;

import com.momosoftworks.coldsweat.api.event.core.registry.TempModifierRegisterEvent;
import com.momosoftworks.coldsweat.api.util.Temperature;
import com.momosoftworks.coldsweat.api.util.Temperature.Trait;
import com.momosoftworks.coldsweat.api.util.placement.Matcher;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.HeatSources;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;

public final class ColdSweatCompat {
   private static boolean broken;

   private ColdSweatCompat() {
   }

   public static void init() {
      NeoForge.EVENT_BUS.addListener(ColdSweatCompat::onRegister);
      NeoForge.EVENT_BUS.addListener(ColdSweatCompat::onLevelTick);
   }

   private static void onRegister(TempModifierRegisterEvent var0) {
      try {
         var0.register(RiftWalkMod.id("rift_heat"), RiftHeatModifier::new);
      } catch (Throwable var2) {
         fail(var2);
      }
   }

   private static void onLevelTick(Post var0) {
      if (!broken && var0.getLevel() instanceof ServerLevel var1 && var1.getGameTime() % 20L == 7L) {
         try {
            for (ServerPlayer var3 : var1.players()) {
               boolean var4 = HeatSources.heatAt(var1, var3.getX(), var3.getY() + 0.9, var3.getZ()) > 0.005;
               boolean var5 = Temperature.hasModifier(var3, Trait.WORLD, RiftHeatModifier.class);
               if (var4 && !var5) {
                  Temperature.replaceOrAddModifier(var3, new RiftHeatModifier(), Trait.WORLD, Matcher.SAME_CLASS);
               } else if (!var4 && var5) {
                  Temperature.removeModifiers(var3, Trait.WORLD, RiftHeatModifier.class);
               }
            }
         } catch (Throwable var6) {
            fail(var6);
         }
      }
   }

   private static void fail(Throwable var0) {
      if (!broken) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: Cold Sweat's API isn't what this version expects; machine heat is switched off", var0);
      }
   }
}
