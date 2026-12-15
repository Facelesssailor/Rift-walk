package com.riftwalk.machine;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

public class RiftLinks extends SavedData {
   private static final String NAME = "riftwalk_links";
   private final Set<UUID> open = new HashSet();

   public static RiftLinks get(MinecraftServer var0) {
      return (RiftLinks)var0.overworld().getDataStorage().computeIfAbsent(new Factory<RiftLinks>(RiftLinks::new, RiftLinks::load, null), "riftwalk_links");
   }

   private static RiftLinks load(CompoundTag var0, Provider var1) {
      RiftLinks var2 = new RiftLinks();

      for (Tag var4 : var0.getList("open", 8)) {
         try {
            var2.open.add(UUID.fromString(var4.getAsString()));
         } catch (IllegalArgumentException var6) {
         }
      }

      return var2;
   }

   public CompoundTag save(CompoundTag var1, Provider var2) {
      ListTag var3 = new ListTag();

      for (UUID var5 : this.open) {
         var3.add(StringTag.valueOf(var5.toString()));
      }

      var1.put("open", var3);
      return var1;
   }

   public void add(UUID var1) {
      if (this.open.add(var1)) {
         this.setDirty();
      }
   }

   public void remove(UUID var1) {
      if (this.open.remove(var1)) {
         this.setDirty();
      }
   }

   public boolean isOpen(UUID var1) {
      return this.open.contains(var1);
   }
}
