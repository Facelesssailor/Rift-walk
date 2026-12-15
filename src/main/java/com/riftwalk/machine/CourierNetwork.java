package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

/** 2.140: every Courier Bay in the world, and the parcels in flight between them. Saved with the overworld. */
public final class CourierNetwork extends SavedData {
   public record Bay(GlobalPos at, String name) {
   }

   public record Parcel(GlobalPos to, List<ItemStack> items, long arriveAt, boolean scatter) {
   }

   private final List<Bay> bays = new ArrayList<>();
   private final List<Parcel> parcels = new ArrayList<>();

   public static CourierNetwork of(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(CourierNetwork::new, CourierNetwork::load, null), "riftwalk_courier");
   }

   private static GlobalPos readPos(CompoundTag t) {
      return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("Dim"))), BlockPos.of(t.getLong("Pos")));
   }

   private static void writePos(CompoundTag t, GlobalPos p) {
      t.putString("Dim", p.dimension().location().toString());
      t.putLong("Pos", p.pos().asLong());
   }

   private static CourierNetwork load(CompoundTag tag, Provider reg) {
      CourierNetwork n = new CourierNetwork();
      ListTag bl = tag.getList("Bays", 10);
      for (int i = 0; i < bl.size(); i++) {
         CompoundTag t = bl.getCompound(i);
         n.bays.add(new Bay(readPos(t), t.getString("Name")));
      }
      ListTag pl = tag.getList("Parcels", 10);
      for (int i = 0; i < pl.size(); i++) {
         CompoundTag t = pl.getCompound(i);
         List<ItemStack> items = new ArrayList<>();
         ListTag il = t.getList("Items", 10);
         for (int j = 0; j < il.size(); j++) {
            ItemStack.parse(reg, il.getCompound(j)).ifPresent(items::add);
         }
         n.parcels.add(new Parcel(readPos(t), items, t.getLong("ArriveAt"), t.getBoolean("Scatter")));
      }
      return n;
   }

   @Override
   public CompoundTag save(CompoundTag tag, Provider reg) {
      ListTag bl = new ListTag();
      for (Bay b : this.bays) {
         CompoundTag t = new CompoundTag();
         writePos(t, b.at);
         t.putString("Name", b.name);
         bl.add(t);
      }
      tag.put("Bays", bl);
      ListTag pl = new ListTag();
      for (Parcel p : this.parcels) {
         CompoundTag t = new CompoundTag();
         writePos(t, p.to);
         t.putLong("ArriveAt", p.arriveAt);
         t.putBoolean("Scatter", p.scatter);
         ListTag il = new ListTag();
         for (ItemStack s : p.items) {
            if (!s.isEmpty()) {
               il.add(s.save(reg));
            }
         }
         t.put("Items", il);
         pl.add(t);
      }
      tag.put("Parcels", pl);
      return tag;
   }

   public void register(GlobalPos at, String name) {
      for (int i = 0; i < this.bays.size(); i++) {
         if (this.bays.get(i).at.equals(at)) {
            if (!this.bays.get(i).name.equals(name)) {
               this.bays.set(i, new Bay(at, name));
               this.setDirty();
            }
            return;
         }
      }
      this.bays.add(new Bay(at, name));
      this.setDirty();
   }

   /**
    * 2.149 (review A3): everything still in flight to a bay, taken out of the network. Called when the bay is broken:
    * the parcels used to stay in the save for ever and their items were gone.
    */
   public List<ItemStack> takeParcels(GlobalPos at) {
      List<ItemStack> out = new ArrayList<>();
      java.util.Iterator<Parcel> it = this.parcels.iterator();
      while (it.hasNext()) {
         Parcel p = it.next();
         if (p.to.equals(at)) {
            for (ItemStack s : p.items) {
               if (!s.isEmpty()) {
                  out.add(s);
               }
            }
            it.remove();
         }
      }
      if (!out.isEmpty()) {
         this.setDirty();
      }
      return out;
   }

   /** The first parcel due for a bay, left where it is (so the bay can see whether it has room), or null. */
   @Nullable
   public Parcel peekOne(GlobalPos at, long now) {
      for (Parcel p : this.parcels) {
         if (p.to.equals(at) && p.arriveAt <= now) {
            return p;
         }
      }
      return null;
   }

   /** 2.150: the first parcel due for a bay, taken out of the network (the tube catches one at a time), or null. */
   @Nullable
   public Parcel takeOne(GlobalPos at, long now) {
      for (int i = 0; i < this.parcels.size(); i++) {
         Parcel p = this.parcels.get(i);
         if (p.to.equals(at) && p.arriveAt <= now) {
            this.parcels.remove(i);
            this.setDirty();
            return p;
         }
      }
      return null;
   }

   public void unregister(GlobalPos at) {
      if (this.bays.removeIf(b -> b.at.equals(at))) {
         this.setDirty();
      }
   }

   public List<Bay> bays() {
      return this.bays;
   }

   @Nullable
   public Bay bay(GlobalPos at) {
      for (Bay b : this.bays) {
         if (b.at.equals(at)) {
            return b;
         }
      }
      return null;
   }

   public void send(Parcel p) {
      this.parcels.add(p);
      this.setDirty();
   }

   /** How long until the next parcel for this bay lands (ticks), or -1 if none is on its way. */
   public long nextFor(GlobalPos at, long now) {
      long best = -1L;
      for (Parcel p : this.parcels) {
         if (p.to.equals(at)) {
            long left = Math.max(0L, p.arriveAt - now);
            best = best < 0L ? left : Math.min(best, left);
         }
      }
      return best;
   }

   /** The parcels for this bay that are due, removed from the network. */
   public List<Parcel> take(GlobalPos at, long now) {
      List<Parcel> due = new ArrayList<>();
      for (Iterator<Parcel> it = this.parcels.iterator(); it.hasNext(); ) {
         Parcel p = it.next();
         if (p.to.equals(at) && now >= p.arriveAt) {
            it.remove();
            due.add(p);
         }
      }
      if (!due.isEmpty()) {
         this.setDirty();
      }
      return due;
   }
}
