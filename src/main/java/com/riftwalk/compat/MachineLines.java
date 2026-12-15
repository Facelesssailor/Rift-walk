package com.riftwalk.compat;

import com.riftwalk.machine.CourierTube;
import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftDestabilizerPartBlock;
import com.riftwalk.machine.RiftGateBlockEntity;
import com.riftwalk.machine.RiftLoomBlockEntity;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorMultiblock;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.network.MachineLinesPayload;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 2.167: every machine's status in plain lines (the same words its consoles show), kept by the machine's position.
 * Read by the Create Display Link sources (server) and the goggles readout (client, sent when it changes).
 */
public final class MachineLines {
   private static final Map<String, String[]> SERVER = new ConcurrentHashMap<>();
   /** 2.170: when each machine last reported (game time), for the network board's "no signal". */
   private static final Map<String, Long> SEEN = new ConcurrentHashMap<>();
   private static final Map<Long, String[]> CLIENT = new ConcurrentHashMap<>();

   private MachineLines() {
   }

   private static String key(Level level, BlockPos pos) {
      return level.dimension().location() + "@" + pos.asLong();
   }

   /** The machine's lines now: the first is its title. Sent on to nearby players only when they change. */
   public static void put(Level level, BlockPos pos, String... lines) {
      if (!(level instanceof ServerLevel sl)) {
         return;
      }
      SEEN.put(key(level, pos), level.getGameTime());
      String[] old = SERVER.put(key(level, pos), lines);
      if (!Arrays.equals(old, lines)) {
         try {
            PacketDistributor.sendToPlayersTrackingChunk(sl, new ChunkPos(pos), new MachineLinesPayload(pos.immutable(), List.of(lines)));
         } catch (Throwable ignored) {
         }
      }
   }

   public static String[] get(Level level, BlockPos pos) {
      if (level.isClientSide) {
         return CLIENT.getOrDefault(pos.asLong(), new String[0]);
      }
      return SERVER.getOrDefault(key(level, pos), new String[0]);
   }

   /**
    * 2.170: the whole network for a control room's big board: one line per machine that has reported (title and
    * state), sorted by title, a machine silent for half a minute marked NO SIGNAL; one gone ten minutes is dropped.
    */
   public static java.util.List<String> network(ServerLevel any) {
      long now = any.getServer().overworld().getGameTime();
      java.util.List<String> out = new java.util.ArrayList<>();
      for (Map.Entry<String, String[]> e : new java.util.ArrayList<>(SERVER.entrySet())) {
         long seen = SEEN.getOrDefault(e.getKey(), 0L);
         if (now - seen > 12000L) {
            SERVER.remove(e.getKey());
            SEEN.remove(e.getKey());
            continue;
         }
         String[] l = e.getValue();
         String title = l.length > 0 ? l[0] : "?";
         String state = now - seen > 600L ? "NO SIGNAL" : (l.length > 1 ? l[1] : "");
         out.add(title + ": " + state);
      }
      out.sort(String::compareTo);
      return out;
   }

   /** Client side: lines arrived from the server. */
   public static void received(MachineLinesPayload p) {
      CLIENT.put(p.pos().asLong(), p.lines().toArray(new String[0]));
   }

   /** The machine a block belongs to: its controller, or any part of its body, floor, ports or desk. */
   @Nullable
   public static LinkHost find(Level level, BlockPos pos) {
      try {
         BlockEntity be = level.getBlockEntity(pos);
         if (be instanceof LinkHost h) {
            return h;
         }
         if (be instanceof com.riftwalk.machine.RiftRelayBlockEntity relay) {
            // 2.170: a Rift Relay stands for the machine it is bound to (any distance, any dimension)
            return relay.host();
         }
         BlockEntity found = RiftGateBlockEntity.overFloor(level, pos);
         if (found == null) {
            found = RiftGateBlockEntity.at(level, pos);
         }
         if (found == null) {
            found = RiftLoomBlockEntity.overFloor(level, pos);
         }
         if (found == null) {
            found = CourierTube.overFloor(level, pos);
         }
         if (found == null) {
            found = RiftSpireBlockEntity.near(level, pos);
         }
         if (found == null) {
            found = RiftDestabilizerPartBlock.controllerOf(level, pos);
         }
         if (found == null) {
            found = RiftPowerPortBlock.controllerOf(level, pos);
         }
         if (found == null) {
            BlockPos c = RiftProjectorMultiblock.findController(level, pos);
            found = c != null ? level.getBlockEntity(c) : null;
         }
         return found instanceof LinkHost h ? h : null;
      } catch (Throwable t) {
         return null;
      }
   }

   /** A channel's reading (0 to 15) as a percentage, or -1 when the machine has no such channel. */
   public static int percent(LinkHost host, String channel) {
      for (LinkHost.Channel c : host.linkChannels()) {
         if (c.key().equals(channel) && !c.input()) {
            return Math.round(Math.max(0, Math.min(15, host.linkOutput(c))) * 100 / 15.0F);
         }
      }
      return -1;
   }
}
