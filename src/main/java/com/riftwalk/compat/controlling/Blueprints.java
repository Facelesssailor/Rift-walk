package com.riftwalk.compat.controlling;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.InputStream;
import java.util.Map;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "riftwalk")
public final class Blueprints {
   private static final Map<String, String> SETS = Map.of("steam_works", "Steam works", "create_factory", "Factory", "logistics_factory", "Logistics factory");

   private Blueprints() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent var0) {
      var0.getDispatcher()
         .register(
            (LiteralArgumentBuilder)Commands.literal("riftwalk")
               .then(
                  ((LiteralArgumentBuilder)Commands.literal("blueprints").executes(var0x -> give(var0x, "steam_works")))
                     .then(
                        Commands.argument("schematic", StringArgumentType.word())
                           .suggests((var0x, var1) -> SharedSuggestionProvider.suggest(SETS.keySet(), var1))
                           .executes(var0x -> give(var0x, StringArgumentType.getString(var0x, "schematic")))
                     )
               )
         );
   }

   private static int give(CommandContext<CommandSourceStack> var0, String var1) {
      CommandSourceStack var2 = (CommandSourceStack)var0.getSource();
      ServerPlayer var3 = var2.getPlayer();
      if (var3 == null) {
         var2.sendFailure(Component.literal("Only a player can be given blueprints."));
         return 0;
      }

      Item var4 = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create_controlling", "panel_blueprint"));
      if (var4 == Items.AIR) {
         var2.sendFailure(Component.literal("Create Controlling isn't installed."));
         return 0;
      }

      if (!SETS.containsKey(var1)) {
         var2.sendFailure(Component.literal("No blueprints for '" + var1 + "'. Try: " + String.join(", ", SETS.keySet())));
         return 0;
      }

      ListTag var5;
      try {
         InputStream var6 = Blueprints.class.getResourceAsStream("/data/riftwalk/blueprints/" + var1 + ".nbt");

         try {
            if (var6 == null) {
               throw new IllegalStateException("missing");
            }

            var5 = NbtIo.readCompressed(var6, NbtAccounter.unlimitedHeap()).getList("Blueprints", 10);
         } catch (Throwable var12) {
            if (var6 != null) {
               try {
                  var6.close();
               } catch (Throwable var11) {
                  var12.addSuppressed(var11);
               }
            }

            throw var12;
         }

         if (var6 != null) {
            var6.close();
         }
      } catch (Exception var13) {
         var2.sendFailure(Component.literal("Couldn't read the blueprints: " + var13.getMessage()));
         return 0;
      }

      for (int var14 = 0; var14 < var5.size(); var14++) {
         CompoundTag var7 = var5.getCompound(var14);
         CompoundTag var8 = var7.getCompound("Layout");
         CompoundTag var9 = new CompoundTag();
         var9.put("Layout", var8);
         var9.putInt("ElementCount", var8.getList("Elements", 10).size());
         ItemStack var10 = new ItemStack(var4);
         var10.set(DataComponents.CUSTOM_DATA, CustomData.of(var9));
         var10.set(DataComponents.CUSTOM_NAME, Component.literal((String)SETS.get(var1) + ": " + var7.getString("Name")));
         if (!var3.getInventory().add(var10)) {
            var3.drop(var10, false);
         }
      }

      int var15 = var5.size();
      var2.sendSuccess(
         () -> Component.literal(
            var15 + " Console Blueprints for the " + ((String)SETS.get(var1)).toLowerCase() + " desk. Sneak-click each onto its console, left to right."
         ),
         false
      );
      return var15;
   }
}
