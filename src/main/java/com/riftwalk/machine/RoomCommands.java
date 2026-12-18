package com.riftwalk.machine;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 3.6.4 (owner: "update command for ctrl room"; answer: both): /riftwalk room update (then update confirm) puts the
 * nearest control room up again to the newest design, links kept; /riftwalk room relink makes its free stations look
 * for their machines now. The nearest room within 64 blocks of where the command is run.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class RoomCommands {
   static final int REACH = 64;

   private RoomCommands() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent e) {
      e.getDispatcher().register(Commands.literal("riftwalk").then(Commands.literal("room")
         .then(Commands.literal("update").executes(c -> update(c, false)).then(Commands.literal("confirm").executes(c -> update(c, true))))
         // 0.3.7.14 (owner: "a command to refresh the control room ... while at the same time keeping the connections"):
         // the same as update, under the name he looked for
         .then(Commands.literal("refresh").executes(c -> update(c, false)).then(Commands.literal("confirm").executes(c -> update(c, true))))
         .then(Commands.literal("relink").executes(RoomCommands::relink))));
   }

   private static ControlRoomCoreBlockEntity room(CommandContext<CommandSourceStack> c) {
      CommandSourceStack s = c.getSource();
      ControlRoomCoreBlockEntity be = ControlRoomCoreBlockEntity.nearest(s.getLevel(), BlockPos.containing(s.getPosition()), REACH);
      if (be == null) {
         tell(s, Component.translatable("ui.riftwalk.room.none_near", REACH));
      }
      return be;
   }

   private static int update(CommandContext<CommandSourceStack> c, boolean confirm) {
      ControlRoomCoreBlockEntity be = room(c);
      if (be == null) {
         return 0;
      }
      tell(c.getSource(), be.update((ServerLevel)be.getLevel(), confirm));
      return 1;
   }

   private static int relink(CommandContext<CommandSourceStack> c) {
      ControlRoomCoreBlockEntity be = room(c);
      if (be == null) {
         return 0;
      }
      tell(c.getSource(), be.relink((ServerLevel)be.getLevel()));
      return 1;
   }

   /** A player sees it on the action bar; the server console gets it as command output. */
   private static void tell(CommandSourceStack s, Component m) {
      if (s.getEntity() instanceof ServerPlayer p) {
         TimeBubble.bar(p, m);
      } else {
         s.sendSuccess(() -> m, false);
      }
      com.riftwalk.RiftWalkMod.LOGGER.info("Rift Walk room command: {}", m.getString());
   }
}
