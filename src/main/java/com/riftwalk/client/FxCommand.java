package com.riftwalk.client;

import com.mojang.brigadier.Command;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * /rwfx spire (client only, 2.106): replays the strike of any open Rift Spire within 200 blocks, from the pillar
 * leaving the lens through the rings and the burst, without closing or re-firing the real spire. It only changes
 * what this client draws, so it is safe on servers.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class FxCommand {
   private FxCommand() {
   }

   @SubscribeEvent
   public static void register(RegisterClientCommandsEvent e) {
      e.getDispatcher().register(Commands.literal("rwfx").then(Commands.literal("spire").executes(c -> {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level == null || mc.player == null) {
            return 0;
         }
         SpireRadiance.replay((float)mc.level.getGameTime() + 2.0F, mc.player.blockPosition());
         c.getSource().sendSystemMessage(Component.literal("Replaying the strike on open spires nearby."));
         return Command.SINGLE_SUCCESS;
      })).then(Commands.literal("warp").executes(c -> {
         // 2.120: /rwfx warp: is the bubble's warp running, and if not, which part is not
         String[] lines = {
            BubbleLens.debug(), FieldWarp.debug(), ScreenLight.debug(),
            "Veil bloom: " + (com.riftwalk.compat.light.Bloom.available() ? "in use (set bloom = false in the config to rule it out)" : "not in use")
         };
         for (String line : lines) {
            com.riftwalk.RiftWalkMod.LOGGER.info("Rift Walk warp check: {}", line);
            c.getSource().sendSystemMessage(Component.literal(line));
         }
         return Command.SINGLE_SUCCESS;
      })).then(Commands.literal("perf").executes(c -> {
         // 2.118: /rwfx perf: what the machines cost to draw. Run it once to start a window, play, run it again
         String report = Perf.report();
         com.riftwalk.RiftWalkMod.LOGGER.info("Rift Walk render cost:\n{}", report);
         for (String line : report.split("\n")) {
            c.getSource().sendSystemMessage(Component.literal(line));
         }
         return Command.SINGLE_SUCCESS;
      })));
   }
}
