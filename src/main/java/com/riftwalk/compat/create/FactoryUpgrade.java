package com.riftwalk.compat.create;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicItem;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "riftwalk")
public final class FactoryUpgrade {
   private static final String FILE = "logistics_factory.nbt";
   private static final int REACH = 96;

   private FactoryUpgrade() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent var0) {
      if (ModList.get().isLoaded("create")) {
         var0.getDispatcher()
            .register(
               (LiteralArgumentBuilder)Commands.literal("riftwalk")
                  .then(
                     ((LiteralArgumentBuilder)Commands.literal("factory").then(Commands.literal("upgrade").executes(FactoryUpgrade::upgrade)))
                        .then(Commands.literal("fill").executes(FactoryUpgrade::fill))
                  )
            );
      }
   }

   private static String id(ServerLevel var0, BlockPos var1) {
      return BuiltInRegistries.BLOCK.getKey(var0.getBlockState(var1).getBlock()).toString();
   }

   private static boolean upToDate(ServerLevel var0, BlockPos var1, JsonArray var2) {
      if (var2.size() < 7) {
         return false;
      }

      BlockState var3 = var0.getBlockState(var1);
      if (!id(var0, var1).equals(var2.get(4).getAsString())) {
         return false;
      }

      JsonObject var4 = var2.get(5).getAsJsonObject();

      for (Property var6 : var3.getProperties()) {
         if (var4.has(var6.getName()) && !var4.get(var6.getName()).getAsString().equals(valueName(var3, var6))) {
            return false;
         }
      }

      JsonElement var10 = var2.get(6);
      if (!var10.isJsonObject()) {
         int var12 = var10.getAsInt();
         if (var12 == 0) {
            return true;
         }

         if (var12 < 0) {
            return false;
         }

         BlockEntity var13 = var0.getBlockEntity(var1);
         if (var13 == null) {
            return false;
         }

         CompoundTag var14 = var13.saveWithoutMetadata(var0.registryAccess());
         return var14.getCompound("Layout").getList("Elements", 10).size() == var12;
      } else {
         BlockEntity var11 = var0.getBlockEntity(var1);
         if (var11 == null) {
            return false;
         }

         CompoundTag var7 = var11.saveWithoutMetadata(var0.registryAccess());
         JsonObject var8 = var10.getAsJsonObject();
         String var9 = var8.get("tag").getAsString();
         return !var8.has("int")
            ? var7.getString(var9).equals(var8.get("str").getAsString())
            : var7.contains(var9) && var7.getInt(var9) == var8.get("int").getAsInt();
      }
   }

   private static <T extends Comparable<T>> String valueName(BlockState var0, Property<T> var1) {
      return var1.getName(var0.getValue(var1));
   }

   private static JsonObject plan() throws Exception {
      InputStream var0 = FactoryUpgrade.class.getResourceAsStream("/data/riftwalk/factory_upgrades/logistics_factory.json");

      JsonObject var1;
      try {
         if (var0 == null) {
            throw new IllegalStateException("missing from the jar");
         }

         var1 = JsonParser.parseReader(new InputStreamReader(var0, StandardCharsets.UTF_8)).getAsJsonObject();
      } catch (Throwable var4) {
         if (var0 != null) {
            try {
               var0.close();
            } catch (Throwable var3) {
               var4.addSuppressed(var3);
            }
         }

         throw var4;
      }

      if (var0 != null) {
         var0.close();
      }

      return var1;
   }

   private static BlockPos findOrigin(ServerLevel var0, ServerPlayer var1, JsonObject var2) {
      JsonArray var3 = var2.getAsJsonArray("probe");
      JsonArray var4 = var3.get(0).getAsJsonArray();
      BlockPos var5 = var1.blockPosition();
      ResourceLocation var6 = ResourceLocation.parse(var4.get(3).getAsString());
      ChunkPos var7 = new ChunkPos(var5.offset(-96, 0, -96));
      ChunkPos var8 = new ChunkPos(var5.offset(96, 0, 96));

      for (int var9 = var7.x; var9 <= var8.x; var9++) {
         for (int var10 = var7.z; var10 <= var8.z; var10++) {
            if (var0.hasChunk(var9, var10)) {
               for (BlockEntity var12 : var0.getChunk(var9, var10).getBlockEntities().values()) {
                  if (var6.equals(BuiltInRegistries.BLOCK.getKey(var12.getBlockState().getBlock()))) {
                     BlockPos var13 = var12.getBlockPos().offset(-var4.get(0).getAsInt(), -var4.get(1).getAsInt(), -var4.get(2).getAsInt());
                     boolean var14 = true;

                     for (JsonElement var16 : var3) {
                        JsonArray var17 = var16.getAsJsonArray();
                        var14 &= id(var0, var13.offset(var17.get(0).getAsInt(), var17.get(1).getAsInt(), var17.get(2).getAsInt()))
                           .equals(var17.get(3).getAsString());
                     }

                     if (var14) {
                        return var13;
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   private static int fill(CommandContext<CommandSourceStack> var0) {
      CommandSourceStack var1 = (CommandSourceStack)var0.getSource();
      ServerPlayer var2 = var1.getPlayer();
      if (var2 == null) {
         var1.sendFailure(Component.literal("Run this as a player standing in the factory."));
         return 0;
      }

      ServerLevel var3 = var1.getLevel();

      JsonObject var4;
      try {
         var4 = plan();
      } catch (Exception var18) {
         var1.sendFailure(Component.literal("Couldn't read the factory's cells: " + var18.getMessage()));
         return 0;
      }

      BlockPos var5 = findOrigin(var3, var2, var4);
      if (var5 == null) {
         var1.sendFailure(Component.literal("No logistics factory within 96 blocks (looked for its Stock Keeper)."));
         return 0;
      }

      boolean var6 = var2.getAbilities().instabuild;
      int var7 = 0;
      int var8 = 0;
      int var9 = 0;

      for (JsonElement var11 : var4.getAsJsonArray("fluids")) {
         JsonArray var12 = var11.getAsJsonArray();
         BlockPos var13 = var5.offset(var12.get(0).getAsInt(), var12.get(1).getAsInt(), var12.get(2).getAsInt());
         if (var3.isLoaded(var13) && var3.getBlockState(var13).isAir()) {
            boolean var14 = "lava".equals(var12.get(3).getAsString());
            Item var15 = var14 ? Items.LAVA_BUCKET : Items.WATER_BUCKET;
            if (!var6) {
               int var16 = -1;

               for (int var17 = 0; var17 < var2.getInventory().getContainerSize(); var17++) {
                  if (var2.getInventory().getItem(var17).is(var15)) {
                     var16 = var17;
                     break;
                  }
               }

               if (var16 < 0) {
                  if (var14) {
                     var9++;
                  } else {
                     var8++;
                  }
                  continue;
               }

               var2.getInventory().setItem(var16, new ItemStack(Items.BUCKET));
            }

            var3.setBlock(var13, (var14 ? Blocks.LAVA : Blocks.WATER).defaultBlockState(), 3);
            var7++;
         }
      }

      int var19 = var7;
      int var20 = var8;
      int var21 = var9;
      var1.sendSuccess(
         () -> Component.literal(
            "Filled "
               + var19
               + " cells."
               + (var20 + var21 == 0 ? " Every cell is full." : " Still empty: " + var20 + " water and " + var21 + " lava; bring the buckets and run it again.")
         ),
         false
      );
      return 1;
   }

   private static int upgrade(CommandContext<CommandSourceStack> var0) {
      CommandSourceStack var1 = (CommandSourceStack)var0.getSource();
      ServerPlayer var2 = var1.getPlayer();
      if (var2 == null) {
         var1.sendFailure(Component.literal("Run this as a player standing in the factory."));
         return 0;
      }

      ServerLevel var3 = var1.getLevel();

      JsonObject var4;
      byte[] var5;
      try {
         InputStream var6 = FactoryUpgrade.class.getResourceAsStream("/data/riftwalk/factory_upgrades/logistics_factory.json");

         try {
            InputStream var7 = FactoryUpgrade.class.getResourceAsStream("/data/riftwalk/schematics/logistics_factory.nbt");

            try {
               if (var6 == null || var7 == null) {
                  throw new IllegalStateException("missing from the jar");
               }

               var4 = JsonParser.parseReader(new InputStreamReader(var6, StandardCharsets.UTF_8)).getAsJsonObject();
               var5 = var7.readAllBytes();
            } catch (Throwable var16) {
               if (var7 != null) {
                  try {
                     var7.close();
                  } catch (Throwable var14) {
                     var16.addSuppressed(var14);
                  }
               }

               throw var16;
            }

            if (var7 != null) {
               var7.close();
            }
         } catch (Throwable var17) {
            if (var6 != null) {
               try {
                  var6.close();
               } catch (Throwable var13) {
                  var17.addSuppressed(var13);
               }
            }

            throw var17;
         }

         if (var6 != null) {
            var6.close();
         }
      } catch (Exception var18) {
         var1.sendFailure(Component.literal("Couldn't read the upgrade: " + var18.getMessage()));
         return 0;
      }

      BlockPos var19 = findOrigin(var3, var2, var4);
      if (var19 == null) {
         var1.sendFailure(Component.literal("No logistics factory within 96 blocks (looked for its Stock Keeper)."));
         return 0;
      }

      int var20 = 0;
      int var8 = 0;

      for (JsonElement var10 : var4.getAsJsonArray("clear")) {
         JsonArray var11 = var10.getAsJsonArray();
         BlockPos var12 = var19.offset(var11.get(0).getAsInt(), var11.get(1).getAsInt(), var11.get(2).getAsInt());
         if (!var3.isLoaded(var12)) {
            var8++;
         } else if (id(var3, var12).equals(var11.get(3).getAsString()) && !upToDate(var3, var12, var11)) {
            var3.destroyBlock(var12, true, var2);
            var20++;
         }
      }

      try {
         Path var21 = var3.getServer().getServerDirectory().resolve("schematics").resolve("uploaded").resolve(var2.getGameProfile().getName());
         Files.createDirectories(var21, new FileAttribute[0]);
         Files.write(var21.resolve("logistics_factory.nbt"), var5, new OpenOption[0]);
      } catch (Exception var15) {
         var1.sendFailure(Component.literal("Couldn't write the schematic: " + var15.getMessage()));
         return 0;
      }

      ItemStack var22 = FactoryUpgrade.Anchored.make(var3, var2.getGameProfile().getName(), var19);
      if (!var2.getInventory().add(var22)) {
         var2.drop(var22, false);
      }

      int var23 = var20;
      int var24 = var8;
      BlockPos var25 = var19;
      var1.sendSuccess(
         () -> Component.literal(
            "Factory at "
               + var25.toShortString()
               + ": cleared "
               + var23
               + " blocks the new layout changes"
               + (var24 > 0 ? " (" + var24 + " spots weren't loaded, come closer and run it again)" : "")
               + ". Put the Schematic you were given into your Schematicannon; it prints only what's missing."
         ),
         false
      );
      return 1;
   }

   private static final class Anchored {
      static ItemStack make(ServerLevel var0, String var1, BlockPos var2) {
         ItemStack var3 = SchematicItem.create(var0, "logistics_factory.nbt", var1);
         var3.set(AllDataComponents.SCHEMATIC_ANCHOR, var2);
         var3.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
         return var3;
      }
   }
}
