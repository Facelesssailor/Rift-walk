package com.riftwalk.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.riftwalk.RiftWalkMod;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

public final class RiftFavorites {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Map<String, List<RiftFavorites.Fav>> all;

   private RiftFavorites() {
   }

   private static Path file() {
      return FMLPaths.CONFIGDIR.get().resolve("riftwalk-favorites.json");
   }

   public static String worldKey() {
      Minecraft var0 = Minecraft.getInstance();
      if (var0.getSingleplayerServer() != null) {
         return "sp:" + var0.getSingleplayerServer().getWorldData().getLevelName();
      } else {
         return var0.getCurrentServer() != null ? "mp:" + var0.getCurrentServer().ip : "default";
      }
   }

   private static Map<String, List<RiftFavorites.Fav>> load() {
      if (all != null) {
         return all;
      }

      all = new LinkedHashMap();
      Path var0 = file();
      if (Files.exists(var0, new LinkOption[0])) {
         try {
            BufferedReader var1 = Files.newBufferedReader(var0, StandardCharsets.UTF_8);

            try {
               Map<String, List<RiftFavorites.Fav>> var2 = GSON.fromJson(var1, (new TypeToken<Map<String, List<RiftFavorites.Fav>>>() {}).getType());
               if (var2 != null) {
                  var2.forEach((var0x, var1x) -> all.put(var0x, new ArrayList(var1x)));
               }
            } catch (Throwable var5) {
               if (var1 != null) {
                  try {
                     var1.close();
                  } catch (Throwable var4) {
                     var5.addSuppressed(var4);
                  }
               }

               throw var5;
            }

            if (var1 != null) {
               var1.close();
            }
         } catch (Exception var6) {
            RiftWalkMod.LOGGER.warn("Couldn't read {}: {}", var0, var6.toString());
         }
      }

      return all;
   }

   private static void save() {
      Path var0 = file();

      try {
         Files.createDirectories(var0.getParent(), new FileAttribute[0]);
         BufferedWriter var1 = Files.newBufferedWriter(var0, StandardCharsets.UTF_8, new OpenOption[0]);

         try {
            GSON.toJson(all, var1);
         } catch (Throwable var5) {
            if (var1 != null) {
               try {
                  var1.close();
               } catch (Throwable var4) {
                  var5.addSuppressed(var4);
               }
            }

            throw var5;
         }

         if (var1 != null) {
            var1.close();
         }
      } catch (Exception var6) {
         RiftWalkMod.LOGGER.warn("Couldn't save {}: {}", var0, var6.toString());
      }
   }

   public static List<RiftFavorites.Fav> list() {
      return (List<RiftFavorites.Fav>)load().computeIfAbsent(worldKey(), var0 -> new ArrayList());
   }

   public static void add(RiftFavorites.Fav var0) {
      List<RiftFavorites.Fav> var1 = list();
      var1.removeIf(var1x -> var1x.name().equalsIgnoreCase(var0.name()));
      var1.add(var0);
      save();
   }

   public static void remove(RiftFavorites.Fav var0) {
      if (list().remove(var0)) {
         save();
      }
   }

   public static void move(RiftFavorites.Fav var0, int var1) {
      List var2 = list();
      int var3 = var2.indexOf(var0);
      int var4 = var3 + var1;
      if (var3 >= 0 && var4 >= 0 && var4 < var2.size()) {
         var2.remove(var3);
         var2.add(var4, var0);
         save();
      }
   }

   public record Fav(String name, String dim, int x, int y, int z) {
   }
}
