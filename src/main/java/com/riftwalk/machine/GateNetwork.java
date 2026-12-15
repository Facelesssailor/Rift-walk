package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;

/**
 * 2.161: every formed Rift Gate in the world, by dimension and position, with its name and the way its front looks.
 * Saved with the overworld (the shape of CourierNetwork). A gate enrols itself when it forms and every ten seconds
 * after, and resigns when it unforms or is taken away; the DESTINATION buttons step through this list.
 */
public final class GateNetwork extends SavedData {
   public record Gate(GlobalPos at, String name, Direction facing) {
   }

   private final List<Gate> gates = new ArrayList<>();
   /**
    * 3.1 (owner: "a system to update gate link checks... if they're not in loading distance it mistakes it for busy"):
    * who let go of whom. When a gate releases its link while the other gate is out of loading range, the other gate
    * cannot be told; it is noted here (the far gate -> the gate that let go), and the far gate lets go of its old link
    * as soon as it is loaded or asked to link. Cleared when the far gate lets go or links again.
    */
   private final java.util.Map<GlobalPos, GlobalPos> letGo = new java.util.HashMap<>();

   public static GateNetwork of(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(GateNetwork::new, GateNetwork::load, null), "riftwalk_gates");
   }

   private static GateNetwork load(CompoundTag tag, Provider reg) {
      GateNetwork n = new GateNetwork();
      ListTag gl = tag.getList("Gates", 10);
      for (int i = 0; i < gl.size(); i++) {
         CompoundTag t = gl.getCompound(i);
         GlobalPos at = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("Dim"))), BlockPos.of(t.getLong("Pos")));
         n.gates.add(new Gate(at, t.getString("Name"), Direction.from2DDataValue(t.getInt("Facing"))));
      }
      ListTag lg = tag.getList("LetGo", 10);
      for (int i = 0; i < lg.size(); i++) {
         CompoundTag t = lg.getCompound(i);
         n.letGo.put(pos(t, "Far"), pos(t, "By"));
      }
      return n;
   }

   private static GlobalPos pos(CompoundTag t, String k) {
      return GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString(k + "Dim"))), BlockPos.of(t.getLong(k + "Pos")));
   }

   private static void put(CompoundTag t, String k, GlobalPos p) {
      t.putString(k + "Dim", p.dimension().location().toString());
      t.putLong(k + "Pos", p.pos().asLong());
   }

   /** 3.1: the gate "by" let go of its link with "far" while "far" could not be told. */
   public void letGo(GlobalPos far, GlobalPos by) {
      if (!by.equals(this.letGo.put(far, by))) {
         this.setDirty();
      }
   }

   /** 3.1: has the gate this one still thinks it is linked to let go of it? */
   public boolean wasLetGo(GlobalPos gate, @Nullable GlobalPos partner) {
      return partner != null && partner.equals(this.letGo.get(gate));
   }

   public void clearLetGo(GlobalPos gate) {
      if (this.letGo.remove(gate) != null) {
         this.setDirty();
      }
   }

   @Override
   public CompoundTag save(CompoundTag tag, Provider reg) {
      ListTag gl = new ListTag();
      for (Gate g : this.gates) {
         CompoundTag t = new CompoundTag();
         t.putString("Dim", g.at.dimension().location().toString());
         t.putLong("Pos", g.at.pos().asLong());
         t.putString("Name", g.name);
         t.putInt("Facing", g.facing.get2DDataValue());
         gl.add(t);
      }
      tag.put("Gates", gl);
      ListTag lg = new ListTag();
      for (java.util.Map.Entry<GlobalPos, GlobalPos> e : this.letGo.entrySet()) {
         CompoundTag t = new CompoundTag();
         put(t, "Far", e.getKey());
         put(t, "By", e.getValue());
         lg.add(t);
      }
      tag.put("LetGo", lg);
      return tag;
   }

   public void register(GlobalPos at, String name, Direction facing) {
      for (int i = 0; i < this.gates.size(); i++) {
         Gate g = this.gates.get(i);
         if (g.at.equals(at)) {
            if (!g.name.equals(name) || g.facing != facing) {
               this.gates.set(i, new Gate(at, name, facing));
               this.setDirty();
            }
            return;
         }
      }
      this.gates.add(new Gate(at, name, facing));
      this.setDirty();
   }

   public void unregister(GlobalPos at) {
      boolean was = this.letGo.remove(at) != null;
      if (this.gates.removeIf(g -> g.at.equals(at)) | was) {
         this.setDirty();
      }
   }

   public List<Gate> gates() {
      return this.gates;
   }

   @Nullable
   public Gate gate(GlobalPos at) {
      for (Gate g : this.gates) {
         if (g.at.equals(at)) {
            return g;
         }
      }
      return null;
   }

   /** A name no other gate has: the name itself, or the name with the first free number after it ("Gate", "Gate 2", "Gate 3"). */
   public String freeName(GlobalPos at, String want) {
      String name = want;
      for (int n = 2; n < 1000; n++) {
         boolean taken = false;
         for (Gate g : this.gates) {
            taken |= !g.at.equals(at) && g.name.equalsIgnoreCase(name);
         }
         if (!taken) {
            break;
         }
         name = want + " " + n;
      }
      return name;
   }
}
