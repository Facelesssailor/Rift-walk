package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

/**
 * 3.6.3 (owner: the Destabilizer's station in a control room stayed empty, "It's the stabilizer"): every Rift Walk
 * machine that has been seen (its chunk loaded, or it ran), by dimension, position and kind, kept with the world. A
 * control room's stations look here, so they find a machine of their kind anywhere in the dimension, near or far,
 * ticking or not (before, only machines ticking on the link network at that moment were found, so a machine outside the
 * simulation distance of a room was never seen). An entry whose chunk is loaded and has no such machine is dropped.
 */
public final class MachineRegistry extends SavedData {
   public record Entry(String dim, BlockPos pos, String kind) {
   }

   private final Map<String, Map<Long, String>> machines = new HashMap<>();

   public static MachineRegistry of(MinecraftServer s) {
      return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(MachineRegistry::new, MachineRegistry::load, null), "riftwalk_machines");
   }

   public static void seen(ServerLevel l, BlockPos pos, String kind) {
      MachineRegistry r = of(l.getServer());
      String was = r.machines.computeIfAbsent(l.dimension().location().toString(), k -> new HashMap<>()).put(pos.asLong(), kind);
      if (!kind.equals(was)) {
         r.setDirty();
      }
   }

   public static void gone(ServerLevel l, BlockPos pos) {
      MachineRegistry r = of(l.getServer());
      Map<Long, String> m = r.machines.get(l.dimension().location().toString());
      if (m != null && m.remove(pos.asLong()) != null) {
         r.setDirty();
      }
   }

   /** The machines of a kind known in a level (the caller checks loaded ones with RiftLinkEvents.machineAt). */
   public static List<BlockPos> of(ServerLevel l, String kind) {
      List<BlockPos> out = new ArrayList<>();
      Map<Long, String> m = of(l.getServer()).machines.get(l.dimension().location().toString());
      if (m != null) {
         for (Map.Entry<Long, String> e : m.entrySet()) {
            if (kind.equals(e.getValue())) {
               out.add(BlockPos.of(e.getKey()));
            }
         }
      }
      return out;
   }

   private static MachineRegistry load(CompoundTag t, Provider r) {
      MachineRegistry mr = new MachineRegistry();
      for (Tag e0 : t.getList("Machines", 10)) {
         CompoundTag e = (CompoundTag)e0;
         mr.machines.computeIfAbsent(e.getString("Dim"), k -> new HashMap<>()).put(e.getLong("Pos"), e.getString("Kind"));
      }
      return mr;
   }

   @Override
   public CompoundTag save(CompoundTag t, Provider r) {
      ListTag l = new ListTag();
      for (Map.Entry<String, Map<Long, String>> d : this.machines.entrySet()) {
         for (Map.Entry<Long, String> e : d.getValue().entrySet()) {
            CompoundTag c = new CompoundTag();
            c.putString("Dim", d.getKey());
            c.putLong("Pos", e.getKey());
            c.putString("Kind", e.getValue());
            l.add(c);
         }
      }
      t.put("Machines", l);
      return t;
   }

   /** A chunk loaded: the machines in it are noted (whether or not they will tick). */
   @EventBusSubscriber(modid = "riftwalk")
   public static final class Events {
      @SubscribeEvent
      public static void chunkLoad(ChunkEvent.Load e) {
         if (!(e.getLevel() instanceof ServerLevel l) || !(e.getChunk() instanceof LevelChunk c)) {
            return;
         }
         for (BlockEntity be : c.getBlockEntities().values()) {
            String kind = be instanceof RiftProjectorBlockEntity ? "generator" : be instanceof RiftSpireBlockEntity ? "spire"
               : be instanceof RiftDestabilizerBlockEntity ? "destabilizer" : be instanceof RiftLoomBlockEntity ? "loom"
               : be instanceof RiftCourierBlockEntity ? "courier" : be instanceof RiftGateBlockEntity ? "gate"
               : be instanceof WardConsoleBlockEntity ? "ward" : be instanceof RiftLanceBlockEntity ? "lance" : null;
            if (kind != null) {
               seen(l, be.getBlockPos(), kind);
            }
         }
      }
   }
}
