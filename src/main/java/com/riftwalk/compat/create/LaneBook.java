package com.riftwalk.compat.create;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 3.1 (owner: "each lane should be its own individual lane for an assigned gate destination. So gate 4 to gate 3 is
 * its own lane, and gate 1 to 2 is its own lane"): every pair of gates is given its own place in the rift corridor the
 * first time it is linked, and keeps it: the same walkway lane, and the same band of train lanes, each time those two
 * gates are linked again, never handed to another pair. A pair's place is struck off only when one of its gates goes.
 */
public final class LaneBook extends SavedData {
   /** Train lanes: each pair has a band of this many (one per track through the pair), from TRAIN_BASE. */
   static final int TRAIN_BASE = 20000, TRACKS = 16;

   private final Map<String, Integer> pairs = new HashMap<>();
   private int next;

   public static LaneBook get(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(LaneBook::new, LaneBook::load, null), "riftwalk_lane_book");
   }

   private static String str(GlobalPos g) {
      return g.dimension().location() + "@" + g.pos().asLong();
   }

   static String key(GlobalPos a, GlobalPos b) {
      String x = str(a), y = str(b);
      return x.compareTo(y) <= 0 ? x + "|" + y : y + "|" + x;
   }

   /** The pair's number, given the first time it is asked for. */
   int pair(GlobalPos a, GlobalPos b) {
      String k = key(a, b);
      Integer n = this.pairs.get(k);
      if (n == null) {
         n = this.next++;
         this.pairs.put(k, n);
         this.setDirty();
      }
      return n;
   }

   /** The pair's walkway lane. */
   int walkLane(GlobalPos a, GlobalPos b) {
      return WalkLanes.BASE + this.pair(a, b);
   }

   /** The first of the pair's train lanes. */
   int trainBand(GlobalPos a, GlobalPos b) {
      return TRAIN_BASE + TRACKS * this.pair(a, b);
   }

   /** Which track of its pair a train lane is (1 up), or 0 for a lane from before 3.1. */
   static int trackOf(int lane) {
      return lane >= TRAIN_BASE ? (lane - TRAIN_BASE) % TRACKS + 1 : 0;
   }

   /** A gate has gone: its pairs' places are struck off (their numbers are not given out again). */
   void forget(GlobalPos gate) {
      String s = str(gate);
      if (this.pairs.keySet().removeIf(k -> k.startsWith(s + "|") || k.endsWith("|" + s))) {
         this.setDirty();
      }
   }

   @Override
   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      CompoundTag p = new CompoundTag();
      for (Map.Entry<String, Integer> e : this.pairs.entrySet()) {
         p.putInt(e.getKey(), e.getValue());
      }
      tag.put("Pairs", p);
      tag.putInt("Next", this.next);
      return tag;
   }

   private static LaneBook load(CompoundTag tag, HolderLookup.Provider registries) {
      LaneBook b = new LaneBook();
      CompoundTag p = tag.getCompound("Pairs");
      for (String k : p.getAllKeys()) {
         b.pairs.put(k, p.getInt(k));
      }
      b.next = tag.getInt("Next");
      return b;
   }
}
