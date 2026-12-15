package com.riftwalk.compat.controlling;

import com.riftwalk.compat.MachineLines;
import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.machine.RiftRelayBlockEntity;
import com.riftwalk.machine.TimeBubble;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * 2.170: consoles copied into a control room. A Rift Shard tuned to a machine, used on a console (Create
 * Controlling's, or a Rift Control Desk), stamps the next of that machine's console designs on it (sneak: the one
 * before), including a status screen made for the control room. The copy's parts are on the machine's own channels;
 * with a Rift Relay bound to the machine nearby it works from any distance or dimension. The machine keeps every copy's
 * switches and text in step with itself, as it does its own consoles. Kept in the world's saved data.
 */
public final class RemoteConsoles extends SavedData {
   public record Copy(ResourceKey<Level> at, BlockPos pos, ResourceKey<Level> machineDim, BlockPos machine, String kind, String design) {
   }

   private final List<Copy> copies = new ArrayList<>();

   public static RemoteConsoles of(MinecraftServer s) {
      return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RemoteConsoles::new, RemoteConsoles::load, null), "riftwalk_remote_consoles");
   }

   /** Every design a machine of this kind has, in order, then its control-room status screen. */
   public static List<String> designs(String kind) {
      List<String> out = new ArrayList<>(switch (kind) {
         case "generator" -> List.of("generator_control", "generator_status", "generator_start", "generator_core", "generator_breaker", "generator_stop");
         case "spire" -> List.of("spire_desk", "spire_control", "spire_status", "spire_breaker", "spire_stop");
         case "destabilizer" -> List.of("destabilizer_control_l", "destabilizer_control", "destabilizer_control_r", "destabilizer_overload_l", "destabilizer_overload", "destabilizer_overload_r", "destabilizer_stop");
         case "lance" -> List.of("lance_control");
         case "loom" -> List.of("loom_control", "loom_status");
         case "courier" -> List.of("courier_bay", "courier_dispatch", "courier_traffic");
         case "ward" -> List.of("ward_console", "ward_layers");
         case "gate" -> List.of("gate_control", "gate_route", "gate_trains");
         default -> List.of();
      });
      if (!out.isEmpty()) {
         out.add(kind + "_screens");
         // 3.3: the boards (the Lance's SAFETY board, every other machine's ALARMS board)
         out.add(kind.equals("lance") ? "lance_safety" : kind + "_alarms");
      }
      return out;
   }

   // ---- 3.5.2: the control room's master key at LOCAL: a copy's controls are cut off (each sending part's frequency
   // set to a barrier), so they reach nothing; its lamps, meters and screens still show. Given back, a part's frequency
   // is the copy's machine's tuned shard again (Create Controlling keeps no extra keys on a part, so nothing is stored)
   private static final java.util.Map<String, Boolean> LOCKED = new java.util.concurrent.ConcurrentHashMap<>();
   private static final String LOCK_ITEM = "minecraft:barrier";

   private static String lk(ServerLevel l, BlockPos p) {
      return l.dimension().location() + "@" + p.asLong();
   }

   public static void forgetLock(ServerLevel l, BlockPos p) {
      LOCKED.remove(lk(l, p));
   }

   /** Is this copy's set of controls cut off? */
   public static boolean locked(ServerLevel l, BlockPos p) {
      Boolean b = LOCKED.get(lk(l, p));
      if (b != null) {
         return b;
      }
      boolean v = false;
      net.minecraft.world.level.block.entity.BlockEntity be = l.getBlockEntity(p);
      if (be != null && ControllingConsoles.isConsole(l.getBlockState(p))) {
         ListTag els = be.saveWithoutMetadata(l.registryAccess()).getCompound("Layout").getList("Elements", 10);
         for (int i = 0; i < els.size() && !v; i++) {
            v = LOCK_ITEM.equals(els.getCompound(i).getCompound("Frequency").getCompound("Second").getString("id"));
         }
      }
      LOCKED.put(lk(l, p), v);
      return v;
   }

   /** Cut a copy's controls off (lock) or give them back. Only for consoles that are copies. */
   public static void setLock(ServerLevel l, BlockPos p, boolean lock) {
      Copy cp = of(l.getServer()).at(l, p);
      if (cp == null || locked(l, p) == lock) {
         return;
      }
      ServerLevel ml = l.getServer().getLevel(cp.machineDim);
      if (ml == null) {
         return;
      }
      net.minecraft.world.level.block.entity.BlockEntity be = l.getBlockEntity(p);
      if (be == null) {
         return;
      }
      try {
         java.util.Set<java.util.UUID> send = lock ? ConsoleSync.senders(l, p) : java.util.Set.of();
         CompoundTag t = be.saveWithoutMetadata(l.registryAccess());
         ListTag els = t.getCompound("Layout").getList("Elements", 10);
         for (int i = 0; i < els.size(); i++) {
            CompoundTag e = els.getCompound(i);
            if (!e.contains("Frequency")) {
               continue;
            }
            CompoundTag f = e.getCompound("Frequency");
            boolean barred = LOCK_ITEM.equals(f.getCompound("Second").getString("id"));
            if (lock && !barred && e.hasUUID("Id") && send.contains(e.getUUID("Id"))) {
               CompoundTag bar = new CompoundTag();
               bar.putString("id", LOCK_ITEM);
               bar.putInt("count", 1);
               f.put("Second", bar);
            } else if (!lock && barred) {
               f.put("Second", RiftChannels.tunedShard(ml, cp.machine, cp.kind, 1).save(l.registryAccess()));
            }
         }
         CompoundTag lay = t.getCompound("Layout");
         lay.put("Elements", els);
         t.put("Layout", lay);
         be.loadWithComponents(t, l.registryAccess());
         be.setChanged();
         l.sendBlockUpdated(p, l.getBlockState(p), l.getBlockState(p), 3);
         LOCKED.put(lk(l, p), lock);
         if (com.riftwalk.RiftConfig.logActivity()) {
            com.riftwalk.RiftWalkMod.LOGGER.info("Rift Walk: console copy at {} {}", p.toShortString(), lock ? "locked (LOCAL)" : "unlocked (REMOTE)");
         }
      } catch (Throwable t) {
         com.riftwalk.RiftWalkMod.LOGGER.warn("Rift Walk: couldn't change a control room console's lock", t);
      }
   }

   /** Run something for every copy of one machine's console design (each where it stands, if loaded). */
   public static void copies(ServerLevel machineLevel, BlockPos machine, String design, BiConsumer<ServerLevel, BlockPos> what) {
      RemoteConsoles rc = of(machineLevel.getServer());
      List<Copy> gone = null;
      for (Copy c : new ArrayList<>(rc.copies)) {
         if (!c.design.equals(design) || !c.machine.equals(machine) || !c.machineDim.equals(machineLevel.dimension())) {
            continue;
         }
         ServerLevel cl = machineLevel.getServer().getLevel(c.at);
         if (cl == null || !cl.isLoaded(c.pos)) {
            continue;
         }
         if (!ControllingConsoles.isConsole(cl.getBlockState(c.pos))) {
            (gone == null ? gone = new ArrayList<>() : gone).add(c);
            continue;
         }
         what.accept(cl, c.pos);
      }
      if (gone != null) {
         rc.copies.removeAll(gone);
         rc.setDirty();
      }
   }

   @Nullable
   private Copy at(ServerLevel l, BlockPos p) {
      for (Copy c : this.copies) {
         if (c.at.equals(l.dimension()) && c.pos.equals(p)) {
            return c;
         }
      }
      return null;
   }

   /** A tuned shard used on a console: the next (or, sneaking, the previous) of the machine's designs stamped on it. */
   public static boolean stampWithShard(ServerLevel l, BlockPos p, ServerPlayer player, net.minecraft.world.item.ItemStack shard, boolean back) {
      net.minecraft.world.item.component.CustomData cd = shard.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
      if (cd == null || !cd.copyTag().contains("RiftMachine")) {
         return false;
      }
      CompoundTag t = cd.copyTag();
      ResourceKey<Level> md = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("RiftDim")));
      BlockPos mp = BlockPos.of(t.getLong("RiftMachine"));
      String kind = t.getString("RiftKind");
      List<String> ds = designs(kind);
      if (ds.isEmpty()) {
         return false;
      }
      Copy now = of(l.getServer()).at(l, p);
      int i = now != null && now.machine.equals(mp) && now.machineDim.equals(md) ? ds.indexOf(now.design) : -1;
      String next = ds.get(i < 0 ? (back ? ds.size() - 1 : 0) : Math.floorMod(i + (back ? -1 : 1), ds.size()));
      if (stamp(l, p, md, mp, kind, next)) {
         l.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.8F, 1.3F);
         TimeBubble.bar(player, Component.translatable("ui.riftwalk.console.stamped", ControllingConsoles.title(l.getServer().getLevel(md) != null ? l.getServer().getLevel(md) : l, mp, next)));
         return true;
      }
      return false;
   }

   /** The start-up test's hook through a relay: stamp a design of the relay's machine on the console at p. */
   public static void stamp(ServerLevel l, BlockPos p, RiftRelayBlockEntity relay, String design) {
      if (relay.machinePos() != null && relay.machineDim() != null) {
         stamp(l, p, relay.machineDim(), relay.machinePos(), relay.kind(), design);
      }
   }

   public static boolean stamp(ServerLevel l, BlockPos p, ResourceKey<Level> md, BlockPos mp, String kind, String design) {
      ServerLevel ml = l.getServer().getLevel(md);
      if (ml == null || !ControllingConsoles.stampOn(l, p, ml, mp, design)) {
         return false;
      }
      RemoteConsoles rc = of(l.getServer());
      Copy old = rc.at(l, p);
      if (old != null) {
         rc.copies.remove(old);
      }
      rc.copies.add(new Copy(l.dimension(), p.immutable(), md, mp.immutable(), kind, design));
      rc.setDirty();
      return true;
   }

   // ---- the status screens: kept from the machine's own lines, twice a second
   @EventBusSubscriber(modid = "riftwalk")
   public static final class Ticker {
      private static final java.util.Set<String> FRESH = java.util.concurrent.ConcurrentHashMap.newKeySet();

      @SubscribeEvent
      public static void tick(ServerTickEvent.Post e) {
         MinecraftServer s = e.getServer();
         if (s.getTickCount() % 10 != 3) {
            return;
         }
         RemoteConsoles rc = of(s);
         for (Copy c : new ArrayList<>(rc.copies)) {
            if (c.design.endsWith("_alarms")) {
               // 3.5.1 (owner: "remove first out"): a copy of an ALARMS board is stamped again once a session, so one
               // made with the first-out readout loses it
               ServerLevel acl = s.getLevel(c.at), aml = s.getLevel(c.machineDim);
               if (acl != null && aml != null && acl.isLoaded(c.pos) && FRESH.add(c.at.location() + "@" + c.pos.asLong())) {
                  ControllingConsoles.stampOn(acl, c.pos, aml, c.machine, c.design);
               }
               continue;
            }
            if (!c.design.endsWith("_screens")) {
               continue;
            }
            ServerLevel cl = s.getLevel(c.at), ml = s.getLevel(c.machineDim);
            if (cl == null || ml == null || !cl.isLoaded(c.pos)) {
               continue;
            }
            String[] lines = MachineLines.get(ml, c.machine);
            String power = "", strain = "";
            if (ml.isLoaded(c.machine) && ml.getBlockEntity(c.machine) instanceof LinkHost h) {
               int pw = MachineLines.percent(h, RiftChannels.ENERGY.key()), st = MachineLines.percent(h, RiftChannels.STRAIN.key());
               power = pw < 0 ? "" : pw + "%";
               strain = st < 0 ? "" : st + "%";
            }
            String[] show = {at(lines, 0), at(lines, 1).isEmpty() ? "NO SIGNAL" : at(lines, 1), at(lines, 2), at(lines, 3), power, strain};
            ConsoleSync.sync(cl, c.pos, c.design, java.util.Map.of(), show);
         }
      }

      private static String at(String[] a, int i) {
         return i < a.length ? a[i] : "";
      }
   }

   // ---- saving
   private static RemoteConsoles load(CompoundTag t, Provider r) {
      RemoteConsoles rc = new RemoteConsoles();
      for (net.minecraft.nbt.Tag e : t.getList("Copies", 10)) {
         CompoundTag c = (CompoundTag)e;
         rc.copies.add(new Copy(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("At"))), BlockPos.of(c.getLong("Pos")),
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(c.getString("MachineDim"))), BlockPos.of(c.getLong("Machine")), c.getString("Kind"), c.getString("Design")));
      }
      return rc;
   }

   @Override
   public CompoundTag save(CompoundTag t, Provider r) {
      ListTag l = new ListTag();
      for (Copy c : this.copies) {
         CompoundTag e = new CompoundTag();
         e.putString("At", c.at.location().toString());
         e.putLong("Pos", c.pos.asLong());
         e.putString("MachineDim", c.machineDim.location().toString());
         e.putLong("Machine", c.machine.asLong());
         e.putString("Kind", c.kind);
         e.putString("Design", c.design);
         l.add(e);
      }
      t.put("Copies", l);
      return t;
   }
}
