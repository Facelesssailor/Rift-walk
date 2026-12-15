package com.riftwalk.compat.create;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 2.172 (owner: LANE should "always open a lane"): a walkway through the rift corridor between two linked gates that
 * have no train line, made when the LANE button is pressed and taken away when the link goes. Kept apart from the
 * train lines (GateLines): its lanes are numbered from {@link #BASE}, far along the corridor from theirs.
 */
public final class WalkLanes extends SavedData {
   public static final int BASE = 10000;

   public record Lane(GlobalPos a, GlobalPos b, int lane, int length, boolean big) {
      boolean touches(GlobalPos g) {
         return this.a.equals(g) || this.b.equals(g);
      }
   }

   private final List<Lane> lanes = new ArrayList<>();

   public static WalkLanes get(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WalkLanes::new, WalkLanes::load, null), "riftwalk_walk_lanes");
   }

   @Nullable
   Lane byLane(int lane) {
      for (Lane l : this.lanes) {
         if (l.lane() == lane) {
            return l;
         }
      }
      return null;
   }

   @Nullable
   Lane forPair(GlobalPos x, GlobalPos y) {
      for (Lane l : this.lanes) {
         if (l.a().equals(x) && l.b().equals(y) || l.a().equals(y) && l.b().equals(x)) {
            return l;
         }
      }
      return null;
   }

   List<Lane> through(GlobalPos g) {
      List<Lane> out = new ArrayList<>();
      for (Lane l : this.lanes) {
         if (l.touches(g)) {
            out.add(l);
         }
      }
      return out;
   }

   int freeLane() {
      int lane = BASE;
      while (this.byLane(lane) != null) {
         lane++;
      }
      return lane;
   }

   void add(Lane l) {
      this.lanes.add(l);
      this.setDirty();
   }

   boolean remove(Lane l) {
      boolean r = this.lanes.remove(l);
      if (r) {
         this.setDirty();
      }
      return r;
   }

   private static CompoundTag pos(GlobalPos g) {
      CompoundTag t = new CompoundTag();
      t.putString("D", g.dimension().location().toString());
      t.putLong("P", g.pos().asLong());
      return t;
   }

   private static GlobalPos pos(CompoundTag t) {
      return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("D"))), BlockPos.of(t.getLong("P")));
   }

   @Override
   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      ListTag list = new ListTag();
      for (Lane l : this.lanes) {
         CompoundTag t = new CompoundTag();
         t.put("A", pos(l.a()));
         t.put("B", pos(l.b()));
         t.putInt("Lane", l.lane());
         t.putInt("Length", l.length());
         t.putBoolean("Big", l.big());
         list.add(t);
      }
      tag.put("Lanes", list);
      return tag;
   }

   private static WalkLanes load(CompoundTag tag, HolderLookup.Provider registries) {
      WalkLanes w = new WalkLanes();
      for (Tag e : tag.getList("Lanes", Tag.TAG_COMPOUND)) {
         CompoundTag t = (CompoundTag)e;
         w.lanes.add(new Lane(pos(t.getCompound("A")), pos(t.getCompound("B")), t.getInt("Lane"), t.getInt("Length"), t.getBoolean("Big")));
      }
      return w;
   }
}
