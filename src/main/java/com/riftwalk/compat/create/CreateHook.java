package com.riftwalk.compat.create;

import com.riftwalk.machine.LinkHost;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;

public final class CreateHook {
   private CreateHook() {
   }

   public static boolean present() {
      return ModList.get().isLoaded("create");
   }

   public static void register(IEventBus var0) {
      if (present()) {
         CreateCompat.register(var0);
      }
   }

   public static void links(ServerLevel var0, LinkHost var1, String var2) {
      // 3.6.3: every machine that runs is noted in the world's machine registry (for control room stations)
      if (var0.getGameTime() % 100L == 13L && var1.linkAlive()) {
         com.riftwalk.machine.RiftLinkEvents.Machine m = com.riftwalk.machine.RiftLinkEvents.machineAt(var0, var1.linkPos());
         if (m != null) {
            com.riftwalk.machine.MachineRegistry.seen(var0, m.pos(), var2);
         }
      }
      if (present()) {
         if (var1.linkAlive()) {
            RiftLinks.tick(var0, var1, var2);
         } else {
            RiftLinks.remove(var0, var1.linkPos());
         }
      }
   }

   /** 2.170: a Rift Relay's tick: the machine's channels stood on the network round the relay. */
   public static void relay(ServerLevel relayLevel, BlockPos relayPos, ServerLevel machineLevel, LinkHost host, String kind) {
      if (present()) {
         RiftLinks.relay(relayLevel, relayPos, machineLevel, host, kind);
      }
   }

   public static void unrelay(ServerLevel relayLevel, BlockPos relayPos) {
      if (present()) {
         RiftLinks.unrelay(relayLevel, relayPos);
      }
   }

   /** 3.5: the machines loaded on the link network in a level. */
   public static java.util.List<com.riftwalk.machine.LinkHost> loadedMachines(ServerLevel var0) {
      return present() ? RiftLinks.loaded(var0) : java.util.List.of();
   }

   /** 3.4: silence a machine's alarm horn. */
   public static void silence(com.riftwalk.machine.LinkHost var0) {
      if (present()) {
         RiftLinks.silence(var0);
      }
   }

   public static void dropLinks(ServerLevel var0, BlockPos var1) {
      if (present()) {
         RiftLinks.remove(var0, var1);
      }
   }

   // ---- 2.164: trains through the Rift Gate (RiftGateTracks). Each does nothing without Create.
   public static boolean isTrain(net.minecraft.world.entity.Entity var0) {
      return present() && RiftGateTracks.isTrain(var0);
   }

   public static void gateLines(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      if (present()) {
         RiftGateTracks.checkGate(var0, var1);
      }
   }

   public static void gateGone(ServerLevel var0, net.minecraft.core.GlobalPos var1) {
      if (present()) {
         RiftGateTracks.gateGone(var0, var1);
      }
   }

   public static boolean trainInPlane(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.trainInPlane(var0, var1);
   }

   /** A straight track's way along, as a gate's facing (the given one if it lies along the track). Null if not straight track. */
   public static net.minecraft.core.Direction trackFacing(net.minecraft.world.level.block.state.BlockState var0, net.minecraft.core.Direction var1) {
      return present() ? RiftGateTracks.trackFacing(var0, var1) : null;
   }

   /** The plain straight track a gate draws in its opening, of the kind next to it; null if none. Client and server. */
   public static net.minecraft.world.level.block.state.BlockState straightTrack(net.minecraft.world.level.block.state.BlockState var0, net.minecraft.core.Direction var1) {
      return present() ? RiftGateTracks.straightTrack(var0, var1) : null;
   }

   public static boolean isTrack(net.minecraft.world.level.block.state.BlockState var0) {
      return present() && RiftGateTracks.isTrack(var0);
   }

   public static boolean hasTransmitter(ServerLevel var0, com.riftwalk.machine.LinkHost var1, com.riftwalk.machine.LinkHost.Channel var2) {
      return present() && RiftLinks.hasTransmitter(var0, var1, var2);
   }

   public static boolean trainWaiting(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.trainWaiting(var1);
   }

   /** 3.1: the gate a scheduled train on this gate's side needs it linked to (see ScheduleRoutes), or null. */
   @javax.annotation.Nullable
   public static net.minecraft.core.GlobalPos scheduledGate(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() ? ScheduleRoutes.wanted(var0, var1) : null;
   }

   /** 3.1: is a train still on its way through this gate to the one it is linked to? */
   public static boolean headingThrough(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1, net.minecraft.core.GlobalPos var2) {
      return present() && ScheduleRoutes.headingThrough(var0, var1, var2);
   }

   public static int testGraphs(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() ? ScheduleRoutes.testGraphs(var0, var1) : -1;
   }

   /** 3.1: is a train in the corridor lane of a line through this gate? */
   public static boolean trainInLane(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.trainInLane(var1);
   }

   /** 0.3.7.9: is a player on foot in a corridor lane (train lane or walkway) through this gate? */
   public static boolean playerInLane(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.playerInLane(var0.getServer(), var1.gatePos());
   }

   public static boolean trainNear(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.trainNear(var1);
   }

   public static boolean hasLine(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() && RiftGateTracks.hasLine(var0, var1);
   }

   /** The gate's LANE button: its operator into a corridor lane through it. Null if done, else the refusal's key. */
   public static String gateLane(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1, net.minecraft.server.level.ServerPlayer var2) {
      return present() ? RiftGateTracks.enterLane(var0, var1, var2) : "ui.riftwalk.gate.lane_none";
   }

   /** Start-up test (0.3.7.0): the walkway's side rift (how many train lanes it leads to, or -1). */
   public static int testSide(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() ? RiftGateTracks.testSide(var0, var1) : -1;
   }

   /** Start-up test: the gate's walkway opened without a player (its lane, or -1). */
   public static int testWalkway(ServerLevel var0, com.riftwalk.machine.RiftGateBlockEntity var1) {
      return present() ? RiftGateTracks.testWalkway(var0, var1) : -1;
   }

   public static ItemStack kineticPort() {
      return present() ? CreateCompat.kineticPortStack() : ItemStack.EMPTY;
   }
}
