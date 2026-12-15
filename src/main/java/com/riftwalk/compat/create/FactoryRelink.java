package com.riftwalk.compat.create;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = "riftwalk")
public final class FactoryRelink {
   private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath("create", "factory_panel");
   private static final String[] SLOTS = new String[]{"top_left", "top_right", "bottom_left", "bottom_right"};
   private static final int REACH = 32;

   private FactoryRelink() {
   }

   @SubscribeEvent
   static void onCommands(RegisterCommandsEvent var0) {
      var0.getDispatcher().register((LiteralArgumentBuilder)Commands.literal("riftwalk").then(Commands.literal("relink").executes(FactoryRelink::relink)));
   }

   private static int relink(CommandContext<CommandSourceStack> var0) {
      CommandSourceStack var1 = (CommandSourceStack)var0.getSource();
      ServerLevel var2 = var1.getLevel();
      BlockPos var3 = BlockPos.containing(var1.getPosition());

      JsonArray var4;
      try {
         InputStream var5 = FactoryRelink.class.getResourceAsStream("/data/riftwalk/factory_recipes/logistics_factory.json");

         try {
            if (var5 == null) {
               throw new IllegalStateException("missing");
            }

            var4 = JsonParser.parseReader(new InputStreamReader(var5, StandardCharsets.UTF_8)).getAsJsonArray();
         } catch (Throwable var35) {
            if (var5 != null) {
               try {
                  var5.close();
               } catch (Throwable var34) {
                  var35.addSuppressed(var34);
               }
            }

            throw var35;
         }

         if (var5 != null) {
            var5.close();
         }
      } catch (Exception var36) {
         var1.sendFailure(Component.literal("Couldn't read the factory's recipes: " + var36.getMessage()));
         return 0;
      }

      LinkedHashMap var37 = new LinkedHashMap();
      LinkedHashMap var6 = new LinkedHashMap();
      ChunkPos var7 = new ChunkPos(var3.offset(-32, 0, -32));
      ChunkPos var8 = new ChunkPos(var3.offset(32, 0, 32));

      for (int var9 = var7.x; var9 <= var8.x; var9++) {
         for (int var10 = var7.z; var10 <= var8.z; var10++) {
            if (var2.hasChunk(var9, var10)) {
               LevelChunk var11 = var2.getChunk(var9, var10);

               for (BlockEntity var13 : var11.getBlockEntities().values()) {
                  if (PANEL.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(var13.getType())) && var13.getBlockPos().distManhattan(var3) <= 64) {
                     CompoundTag var14 = var13.saveWithoutMetadata(var2.registryAccess());
                     if (!var14.getBoolean("Restocker")) {
                        var6.put(var13, var14);

                        for (String var18 : SLOTS) {
                           if (var14.contains(var18, 10)) {
                              String var19 = var14.getCompound(var18).getCompound("Filter").getString("id");
                              if (!var19.isEmpty()) {
                                 ((List)var37.computeIfAbsent(var19, var0x -> new ArrayList())).add(new FactoryRelink.Panel(var13, var14, var18));
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      if (var6.isEmpty()) {
         var1.sendFailure(Component.literal("No factory gauges within 32 blocks. Stand by the production board."));
         return 0;
      }

      List var38 = List.of(SLOTS);
      Comparator<FactoryRelink.Panel> var39 = Comparator.<FactoryRelink.Panel>comparingInt(var0x -> -var0x.be().getBlockPos().getY())
         .thenComparingInt(var0x -> var0x.be().getBlockPos().getZ())
         .thenComparingInt(var0x -> var0x.be().getBlockPos().getX())
         .thenComparingInt(var1x -> var38.indexOf(var1x.slot()));

      for (List var42 : (java.lang.Iterable<List>)(Object)(var37.values())) {
         var42.sort(var39);
      }

      int var41 = 0;
      ArrayList var43 = new ArrayList();
      HashSet var44 = new HashSet();
      HashMap<String, Integer> var45 = new HashMap<>();

      for (JsonElement var49 : var4) {
         JsonObject var51 = var49.getAsJsonObject();
         String var53 = var51.get("output").getAsString();
         List var54 = (List)var37.get(var53);
         int var20 = (Integer)var45.merge(var53, 1, Integer::sum) - 1;
         if (var54 != null && var20 < var54.size()) {
            FactoryRelink.Panel var21 = (FactoryRelink.Panel)var54.get(var20);
            ListTag var22 = new ListTag();
            ArrayList var23 = new ArrayList();
            boolean var24 = true;

            for (JsonElement var26 : var51.getAsJsonArray("ingredients")) {
               JsonObject var27 = var26.getAsJsonObject();
               List var28 = (List)var37.get(var27.get("item").getAsString());
               if (var28 == null) {
                  var24 = false;
                  var43.add(var27.get("item").getAsString());
                  break;
               }

               FactoryRelink.Panel var29 = (FactoryRelink.Panel)var28.get(0);
               CompoundTag var30 = new CompoundTag();
               var30.put("position", var29.where());
               var30.putInt("amount", var27.get("amount").getAsInt());
               var30.putInt("arrow_bending", -1);
               var22.add(var30);
               var23.add(var29);
            }

            if (var24) {
               CompoundTag var55 = var21.data();
               var55.put("TargetedBy", var22);
               if (var55.getString("RecipeAddress").isEmpty()) {
                  var55.putString("RecipeAddress", var51.get("address").getAsString());
               }

               if (var55.getInt("RecipeOutput") <= 1) {
                  var55.putInt("RecipeOutput", var51.get("per_batch").getAsInt());
               }

               if (var55.getInt("FilterAmount") <= 0) {
                  var55.putInt("FilterAmount", var51.get("keep").getAsInt());
               }

               var44.add(var21.be());

               for (FactoryRelink.Panel var57 : (java.lang.Iterable<FactoryRelink.Panel>)(Object)(var23)) {
                  CompoundTag var58 = var57.data();
                  ListTag var59 = var58.getList("Targeting", 10);
                  CompoundTag var60 = var21.where();
                  boolean var31 = false;

                  for (Tag var33 : var59) {
                     var31 |= var33.equals(var60);
                  }

                  if (!var31) {
                     var59.add(var60);
                  }

                  var58.put("Targeting", var59);
                  var44.add(var57.be());
               }

               var41++;
            }
         } else {
            var43.add(var53 + (var20 > 0 ? " (a gauge for its " + (var20 + 1) + "nd recipe)" : ""));
         }
      }

      for (BlockEntity var50 : (java.lang.Iterable<BlockEntity>)(Object)(var44)) {
         var50.loadWithComponents((CompoundTag)var6.get(var50), var2.registryAccess());
         var50.setChanged();
         BlockState var52 = var50.getBlockState();
         var2.sendBlockUpdated(var50.getBlockPos(), var52, var52, 3);
      }

      int var48 = var41;
      var1.sendSuccess(() -> Component.literal("Linked " + var48 + " recipes across " + var44.size() + " gauges."), false);
      if (!var43.isEmpty()) {
         var1.sendSuccess(() -> Component.literal("No gauge nearby watches: " + String.join(", ", new LinkedHashSet(var43))), false);
      }

      return var41;
   }

   private record Panel(BlockEntity be, CompoundTag tag, String slot) {
      CompoundTag data() {
         return this.tag.getCompound(this.slot);
      }

      CompoundTag where() {
         CompoundTag var1 = new CompoundTag();
         BlockPos var2 = this.be.getBlockPos();
         var1.put("pos", new IntArrayTag(new int[]{var2.getX(), var2.getY(), var2.getZ()}));
         var1.putString("slot", this.slot);
         return var1;
      }
   }
}
