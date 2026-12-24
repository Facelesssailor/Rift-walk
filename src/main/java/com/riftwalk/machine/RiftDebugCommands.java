package com.riftwalk.machine;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * 2.152: debug commands, for an operator or any player in creative.
 *   /riftwalk loom off     every Chrono Loom loaded in this dimension runs down (the ordinary shut-down)
 *   /riftwalk loom reset   the same, and a resting or failed Loom and its bubble are cleared at once
 * Asked for after creative players stopped being exempt from the Loom's hold: a way out when you are held by your own Loom.
 * 2.158:
 *   /riftwalk sweep        takes away every unseen solid machine cell within 48 blocks that no machine standing there
 *                          claims: what a machine removed before 2.158 left behind (the Loom did). Machines are untouched
 */
@EventBusSubscriber(modid = "riftwalk")
public final class RiftDebugCommands {
   private RiftDebugCommands() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent var0) {
      var0.getDispatcher()
         .register(
            (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("riftwalk")
               .then(
                  Commands.literal("loom")
                     .requires(var0x -> var0x.hasPermission(2) || var0x.getEntity() instanceof ServerPlayer var1 && var1.isCreative())
                     .then(Commands.literal("off").executes(var0x -> loom(var0x, false)))
                     .then(Commands.literal("reset").executes(var0x -> loom(var0x, true)))
               )
               .then(Commands.literal("plain").executes(var0x -> {
                  // 0.3.7.9: any player, standing by a machine: its exterior lights off (or back on)
                  CommandSourceStack src = var0x.getSource();
                  net.minecraft.world.level.block.entity.BlockEntity be = ModelBody.nearest(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), 24);
                  if (be == null) {
                     src.sendFailure(net.minecraft.network.chat.Component.translatable("ui.riftwalk.plain.none"));
                     return 0;
                  }
                  boolean on = PlainExterior.toggle(src.getLevel(), be.getBlockPos());
                  net.minecraft.network.chat.Component msg = net.minecraft.network.chat.Component.translatable(on ? "ui.riftwalk.plain.on" : "ui.riftwalk.plain.off", be.getBlockState().getBlock().getName());
                  if (src.getEntity() instanceof ServerPlayer sp) {
                     TimeBubble.bar(sp, msg);
                  } else {
                     src.sendSuccess(() -> msg, false);
                  }
                  return 1;
               }))
               .then(
                  // 0.3.7.18: work a machine's controls from a command, as its desks would: the machine at pos, an input
                  // by its key, a value 0 to 15. With no key, lists the machine's inputs and outputs. For tests and for
                  // setting up screenshots; operators only, like the rest of these
                  Commands.literal("link").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                     .executes(c -> {
                        net.minecraft.server.level.ServerLevel lv = c.getSource().getLevel();
                        if (!(lv.getBlockEntity(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos")) instanceof LinkHost h)) {
                           c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("LINK no machine"), false);
                           return 0;
                        }
                        StringBuilder sb = new StringBuilder("LINK");
                        for (LinkHost.Channel ch : h.linkChannels()) {
                           sb.append(' ').append(ch.input() ? "in:" : "out:").append(ch.key()).append('=').append(ch.input() ? h.linkSwitch(ch) : h.linkOutput(ch));
                        }
                        c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(sb.toString()), false);
                        return 1;
                     })
                     .then(Commands.argument("key", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .then(Commands.argument("value", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0, 15)).executes(c -> {
                           net.minecraft.server.level.ServerLevel lv = c.getSource().getLevel();
                           String key = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "key");
                           int v = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "value");
                           if (lv.getBlockEntity(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c, "pos")) instanceof LinkHost h) {
                              for (LinkHost.Channel ch : h.linkChannels()) {
                                 if (ch.input() && ch.key().equals(key)) {
                                    h.linkInput(ch, v > 0 ? 0 : 15, v, v > 0 ? 0L : 100L);
                                    c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("LINK " + key + " <- " + v), false);
                                    return 1;
                                 }
                              }
                           }
                           c.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("LINK no such input"), false);
                           return 0;
                        }))))
               )
               .then(
                  Commands.literal("body")
                     .requires(var0x -> var0x.hasPermission(2))
                     // 0.3.7.16: the checks a machine makes of the world before it will work, asked of the machine at pos,
                     // so a test can see that a machine's own body is not what fails them
                     .then(Commands.literal("way").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(var0x -> {
                        net.minecraft.server.level.ServerLevel lv = var0x.getSource().getLevel();
                        net.minecraft.world.level.block.entity.BlockEntity be = lv.getBlockEntity(net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(var0x, "pos"));
                        String out = be instanceof RiftProjectorBlockEntity g ? "rift point " + (g.lanceEntrance(lv) != null ? "clear" : "blocked") : "no machine with a way check";
                        var0x.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("WAY " + out), false);
                        return 1;
                     })))
                     .then(Commands.literal("fits").then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(var0x -> {
                        boolean ok = ModelBody.fits(var0x.getSource().getLevel(), net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(var0x, "pos"));
                        var0x.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal(ok ? "BODY fits" : "BODY blocked"), false);
                        return ok ? 1 : 0;
                     })))
                     .then(Commands.literal("dump").executes(var0x -> {
                        int n = ModelBody.dump(var0x.getSource().getLevel(), net.minecraft.core.BlockPos.containing(var0x.getSource().getPosition()));
                        var0x.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BODY dumped " + n), false);
                        return n;
                     }))
                     .executes(var0x -> {
                        java.util.List<String> lines = ModelBody.report(var0x.getSource().getLevel(), net.minecraft.core.BlockPos.containing(var0x.getSource().getPosition()));
                        for (String line : lines) {
                           var0x.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BODY " + line), false);
                        }
                        if (lines.isEmpty()) {
                           var0x.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.literal("BODY none"), false);
                        }
                        return lines.size();
                     })
               )
               .then(
                  Commands.literal("sweep")
                     .requires(var0x -> var0x.hasPermission(2) || var0x.getEntity() instanceof ServerPlayer var1 && var1.isCreative())
                     .executes(RiftDebugCommands::sweep)
               )
         );
   }

   public static final int SWEEP = 48;

   private static int sweep(CommandContext<CommandSourceStack> var0) {
      CommandSourceStack var1 = var0.getSource();
      net.minecraft.server.level.ServerLevel var2 = var1.getLevel();
      net.minecraft.core.BlockPos var3 = net.minecraft.core.BlockPos.containing(var1.getPosition());
      net.minecraft.core.BlockPos.MutableBlockPos var4 = new net.minecraft.core.BlockPos.MutableBlockPos();
      java.util.List<net.minecraft.core.BlockPos> var5 = new java.util.ArrayList<>();
      int var6 = Math.max(var2.getMinBuildHeight(), var3.getY() - SWEEP), var7 = Math.min(var2.getMaxBuildHeight() - 1, var3.getY() + SWEEP);
      for (int var8 = var3.getX() - SWEEP; var8 <= var3.getX() + SWEEP; var8++) {
         for (int var9 = var3.getZ() - SWEEP; var9 <= var3.getZ() + SWEEP; var9++) {
            if (!var2.isLoaded(var4.set(var8, var3.getY(), var9))) {
               continue;
            }
            for (int var10 = var6; var10 <= var7; var10++) {
               net.minecraft.world.level.block.state.BlockState var11 = var2.getBlockState(var4.set(var8, var10, var9));
               if (var11.is(com.riftwalk.registry.ModBlocks.RIFT_STRUCTURE.get()) && !claimed(var2, var4)) {
                  var5.add(var4.immutable());
               } else if (com.riftwalk.registry.ModBlocks.isThreshold(var11) && RiftGateBlockEntity.at(var2, var4) == null) {
                  // (review 2.161 C8) a gate's opening cell that has lost its gate: unseen, and nothing else clears it
                  var5.add(var4.immutable());
               }
            }
         }
      }
      for (net.minecraft.core.BlockPos var12 : var5) {
         var2.setBlock(var12, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
      }
      int var13 = var5.size();
      var1.sendSuccess(() -> Component.translatable("commands.riftwalk.sweep", var13, SWEEP), true);
      return var13;
   }

   /**
    * Does a machine standing here own this unseen solid cell? Erring toward yes: anything near a formed Spire or a
    * Rift Generator counts as theirs, whether or not it really is.
    */
   private static boolean claimed(net.minecraft.server.level.ServerLevel var0, net.minecraft.core.BlockPos var1) {
      return RiftGateBlockEntity.at(var0, var1) != null || claimedNotGate(var0, var1);
   }

   /** The same question with the Rift Gate left out: the gate asks it before it tidies its own space (review 2.161 C7). */
   public static boolean claimedNotGate(net.minecraft.server.level.ServerLevel var0, net.minecraft.core.BlockPos var1) {
      if (RiftLoomBlockEntity.at(var0, var1) != null || CourierTube.bayAt(var0, var1) != null
         || RiftSpireBlockEntity.near(var0, var1) != null) {
         return true;
      }
      // a Ward Pylon's tower and foot: the pylon keeps the list
      for (int var2 = 0; var2 < WardPylonBlock.HEIGHT; var2++) {
         for (int var3 = -1; var3 <= 1; var3++) {
            for (int var4 = -1; var4 <= 1; var4++) {
               if (var0.getBlockEntity(var1.offset(var3, -var2, var4)) instanceof WardPylonBlockEntity var5 && var5.body.contains(var1)) {
                  return true;
               }
            }
         }
      }
      return RiftProjectorMultiblock.findController(var0, var1) != null;
   }

   private static int loom(CommandContext<CommandSourceStack> var0, boolean var1) {
      CommandSourceStack var2 = var0.getSource();
      int var3 = RiftLoomBlockEntity.debugShutdown(var2.getLevel(), var1);
      var2.sendSuccess(() -> Component.translatable(var1 ? "commands.riftwalk.loom.reset" : "commands.riftwalk.loom.off", var3), true);
      return var3;
   }
}
