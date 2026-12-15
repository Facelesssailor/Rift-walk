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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 2.164: every train line through a pair of Rift Gates, kept with the world (in the overworld's data). A line runs
 * from gate A's opening (column {@code col} across it, on face {@code side}) to gate B's (same column, other face),
 * through corridor lane {@code lane} when the two are in one dimension (-1 when they are not).
 */
public final class GateLines extends SavedData {
   /** big: both gates supersized (the corridor's rifts and arches are drawn that size). */
   public record Line(GlobalPos a, int col, int side, BlockPos aEnd, GlobalPos b, GlobalPos bEnd, int lane, int length, boolean big) {
      boolean endsAt(GlobalPos g, int c, int s) {
         return this.col == c && (this.a.equals(g) && this.side == s || this.b.equals(g) && this.side == s);
      }
   }

   private final List<Line> lines = new ArrayList<>();
   /** 2.172: lines saved before front-to-front (they come out of the far gate's back): let go and laid again. */
   private final List<Line> stale = new ArrayList<>();

   /** Take the lines that still come out of the far gate's back (each once). */
   List<Line> takeStale() {
      List<Line> out = List.copyOf(this.stale);
      this.stale.clear();
      return out;
   }

   public static GateLines get(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(GateLines::new, GateLines::load, null), "riftwalk_gate_lines");
   }

   List<Line> all() {
      return this.lines;
   }

   boolean touches(GlobalPos g) {
      for (Line l : this.lines) {
         if (l.a().equals(g) || l.b().equals(g)) {
            return true;
         }
      }
      return false;
   }

   List<Line> through(GlobalPos g) {
      List<Line> out = new ArrayList<>();
      for (Line l : this.lines) {
         if (l.a().equals(g) || l.b().equals(g)) {
            out.add(l);
         }
      }
      return out;
   }

   @Nullable
   Line byLane(int lane) {
      for (Line l : this.lines) {
         if (l.lane() == lane && lane >= 0) {
            return l;
         }
      }
      return null;
   }

   /** 3.1: the first free lane of a pair's band (LaneBook), or past every lane if the band is full. */
   int freeLaneIn(int band, int size) {
      for (int lane = band; lane < band + size; lane++) {
         if (this.byLane(lane) == null) {
            return lane;
         }
      }
      int lane = band + size;
      while (this.byLane(lane) != null) {
         lane++;
      }
      return lane;
   }

   int freeLane() {
      int lane = 0;
      while (this.byLane(lane) != null) {
         lane++;
      }
      return lane;
   }

   void add(Line line) {
      this.lines.add(line);
      this.setDirty();
   }

   void release(MinecraftServer server, Line line) {
      if (this.lines.remove(line)) {
         this.setDirty();
         RiftGateTracks.release(server, line);
      }
   }

   void releaseAt(MinecraftServer server, GlobalPos g, int col, int side) {
      for (Line l : List.copyOf(this.lines)) {
         if (l.endsAt(g, col, side)) {
            this.release(server, l);
         }
      }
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
      for (Line l : this.lines) {
         CompoundTag t = new CompoundTag();
         t.put("A", pos(l.a()));
         t.putInt("Col", l.col());
         t.putInt("Side", l.side());
         t.putLong("AEnd", l.aEnd().asLong());
         t.put("B", pos(l.b()));
         t.put("BEnd", pos(l.bEnd()));
         t.putInt("Lane", l.lane());
         t.putInt("Length", l.length());
         t.putBoolean("Big", l.big());
         t.putBoolean("FrontToFront", true);
         list.add(t);
      }
      tag.put("Lines", list);
      return tag;
   }

   private static GateLines load(CompoundTag tag, HolderLookup.Provider registries) {
      GateLines g = new GateLines();
      for (Tag e : tag.getList("Lines", Tag.TAG_COMPOUND)) {
         CompoundTag t = (CompoundTag)e;
         Line l = new Line(pos(t.getCompound("A")), t.getInt("Col"), t.getInt("Side"), BlockPos.of(t.getLong("AEnd")), pos(t.getCompound("B")), pos(t.getCompound("BEnd")),
            t.getInt("Lane"), t.getInt("Length"), t.getBoolean("Big"));
         g.lines.add(l);
         if (!t.getBoolean("FrontToFront")) {
            g.stale.add(l);
         }
      }
      return g;
   }
}
