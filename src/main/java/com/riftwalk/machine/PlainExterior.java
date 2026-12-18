package com.riftwalk.machine;

import com.riftwalk.network.PlainExteriorPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 0.3.7.9 (a user: the machines "don't fit every style and its very difficult to mask them ... lights are the main
 * offender"; owner: a plain exterior option, yes): a machine can be set plain. A plain machine draws none of the light
 * that reaches out of it: no floodlight cones, no beacon sweeps, no lamp halos, no obstruction lights. It works as
 * before. Set with /riftwalk plain, standing by the machine; kept with the world and sent to every player.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class PlainExterior extends SavedData {
   private final Set<GlobalPos> plain = new HashSet<>();
   /** What the server last sent (client side). */
   public static volatile Set<GlobalPos> CLIENT = Set.of();
   private static boolean now;

   public static PlainExterior get(MinecraftServer server) {
      return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(PlainExterior::new, PlainExterior::load, null), "riftwalk_plain_exterior");
   }

   /** Client, from a machine's renderer before it draws: is this machine plain? Read back with {@link #on}. */
   public static void frame(Level l, BlockPos pos) {
      now = l != null && !CLIENT.isEmpty() && CLIENT.contains(GlobalPos.of(l.dimension(), pos));
   }

   public static boolean on() {
      return now;
   }

   public boolean is(ServerLevel l, BlockPos pos) {
      return this.plain.contains(GlobalPos.of(l.dimension(), pos));
   }

   /** Switch a machine between plain and lit; the new setting. */
   public static boolean toggle(ServerLevel l, BlockPos pos) {
      PlainExterior p = get(l.getServer());
      GlobalPos g = GlobalPos.of(l.dimension(), pos.immutable());
      boolean on = !p.plain.remove(g);
      if (on) {
         p.plain.add(g);
      }
      p.setDirty();
      PacketDistributor.sendToAllPlayers(new PlainExteriorPayload(new ArrayList<>(p.plain)));
      return on;
   }

   @SubscribeEvent
   public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
      if (e.getEntity() instanceof ServerPlayer sp && sp.getServer() != null) {
         PacketDistributor.sendToPlayer(sp, new PlainExteriorPayload(new ArrayList<>(get(sp.getServer()).plain)));
      }
   }

   public static void received(PlainExteriorPayload p) {
      CLIENT = Set.copyOf(p.machines());
   }

   @Override
   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      ListTag list = new ListTag();
      for (GlobalPos g : this.plain) {
         CompoundTag t = new CompoundTag();
         t.putString("Dim", g.dimension().location().toString());
         t.putLong("Pos", g.pos().asLong());
         list.add(t);
      }
      tag.put("Plain", list);
      return tag;
   }

   private static PlainExterior load(CompoundTag tag, HolderLookup.Provider registries) {
      PlainExterior p = new PlainExterior();
      ListTag list = tag.getList("Plain", 10);
      for (int i = 0; i < list.size(); i++) {
         CompoundTag t = list.getCompound(i);
         ResourceLocation dim = ResourceLocation.tryParse(t.getString("Dim"));
         if (dim != null) {
            p.plain.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(t.getLong("Pos"))));
         }
      }
      return p;
   }
}
