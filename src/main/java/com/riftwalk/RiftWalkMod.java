package com.riftwalk;

import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.compat.temp.ColdSweatCompat;
import com.riftwalk.registry.ModAttachments;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModEntities;
import com.riftwalk.registry.ModMenus;
import com.riftwalk.registry.ModParticles;
import com.riftwalk.registry.ModSounds;
import com.riftwalk.registry.ModSpells;
import com.riftwalk.registry.ModTabs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod("riftwalk")
public class RiftWalkMod {
   public static final String MODID = "riftwalk";
   public static final Logger LOGGER = LoggerFactory.getLogger("riftwalk");

   public RiftWalkMod(IEventBus var1, ModContainer var2) {
      ModSpells.register(var1);
      ModEntities.register(var1);
      ModAttachments.register(var1);
      ModBlocks.register(var1);
      ModBlockEntities.register(var1);
      ModMenus.register(var1);
      ModTabs.register(var1);
      ModSounds.register(var1);
      ModParticles.register(var1);
      if (ModList.get().isLoaded("cold_sweat")) {
         try {
            ColdSweatCompat.init();
         } catch (Throwable var4) {
            LOGGER.warn("Rift Walk: couldn't hook into Cold Sweat; machine heat is switched off", var4);
         }
      }

      CreateHook.register(var1);
      if (ModList.get().isLoaded("create_controlling")) {
         // 2.169: Rift Walk's own console parts, before any console loads
         try {
            com.riftwalk.compat.controlling.parts.RiftParts.register();
         } catch (Throwable var5) {
            LOGGER.warn("Rift Walk: couldn't add its console parts to Create Controlling", var5);
         }
         if (ModList.get().isLoaded("create_control_extras")) {
            // 3.1: the code-lock keypad
            try {
               com.riftwalk.compat.controlling.parts.RiftKeypad.register();
               com.riftwalk.compat.controlling.PartsFlag.keypad = true;
            } catch (Throwable var6) {
               LOGGER.warn("Rift Walk: couldn't add its keypad", var6);
            }
         }
      }
      var2.registerConfig(Type.SERVER, RiftConfig.SPEC);
      var1.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading var0) -> RiftConfig.migrate(var0.getConfig()));
   }

   public static ResourceLocation id(String var0) {
      return ResourceLocation.fromNamespaceAndPath("riftwalk", var0);
   }
}
