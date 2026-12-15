package com.riftwalk.compat.create;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.machine.LinkHost.Channel;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class RiftLinks {
   private static final Map<ServerLevel, Map<Long, RiftLinks.Machine>> MACHINES = new WeakHashMap();
   private static boolean broken;

   private RiftLinks() {
   }

   // ---- 3.3: HORN and SILENCE, on every machine with a FAULT channel (kept here, not in each machine)
   private static final Map<String, Boolean> SILENCED = new java.util.concurrent.ConcurrentHashMap<>();

   private static String hornKey(LinkHost h) {
      return h.linkLevel().dimension().location() + "@" + h.linkPos().asLong();
   }

   /** A machine's channels, with HORN and SILENCE if it has a FAULT channel. */
   static List<Channel> channels(LinkHost h) {
      List<Channel> c = h.linkChannels();
      if (!c.contains(RiftChannels.FAULT) || c.contains(RiftChannels.HORN)) {
         return c;
      }
      List<Channel> out = new java.util.ArrayList<>(c);
      out.add(RiftChannels.HORN);
      out.add(RiftChannels.SILENCE);
      return out;
   }

   /** What a machine sends on a channel (HORN: its fault, unless silenced since the fault came on). */
   static int output(LinkHost h, Channel c) {
      if (c == RiftChannels.HORN) {
         boolean fault = h.linkOutput(RiftChannels.FAULT) > 0;
         String k = hornKey(h);
         if (!fault) {
            SILENCED.remove(k);
            return 0;
         }
         return SILENCED.getOrDefault(k, false) ? 0 : 15;
      }
      return h.linkOutput(c);
   }

   /** What a machine is sent (SILENCE pressed: the horn stops until the next fault; anything else, to the machine). */
   static void input(LinkHost h, Channel c, int was, int now, long held) {
      if (c == RiftChannels.SILENCE) {
         if (was == 0 && now > 0 && h.linkOutput(RiftChannels.FAULT) > 0) {
            SILENCED.put(hornKey(h), true);
         }
         return;
      }
      h.linkInput(c, was, now, held);
   }

   /** 3.5: the machines on the link network in a level (loaded and whole), for a control room looking for its own. */
   public static java.util.List<LinkHost> loaded(ServerLevel l) {
      java.util.List<LinkHost> out = new java.util.ArrayList<>();
      Map<Long, RiftLinks.Machine> m = MACHINES.get(l);
      if (m == null) {
         return out;
      }
      for (RiftLinks.Machine mc : m.values()) {
         BlockPos p = mc.host.linkPos();
         if (l.isLoaded(p) && l.getBlockEntity(p) == mc.host && mc.host.linkAlive()) {
            out.add(mc.host);
         }
      }
      return out;
   }

   /** 3.4: silence a machine's horn (the control room's supervisor). */
   public static void silence(LinkHost h) {
      if (h.linkOutput(RiftChannels.FAULT) > 0) {
         SILENCED.put(hornKey(h), true);
      }
   }

   /** Start-up test: is this machine's horn silenced? */
   public static boolean silenced(LinkHost h) {
      return SILENCED.getOrDefault(hornKey(h), false);
   }

   public static void tick(ServerLevel var0, LinkHost var1, String var2) {
      if (!broken) {
         try {
            RedstoneLinkNetworkHandler var3 = Create.REDSTONE_LINK_NETWORK_HANDLER;
            Map var4 = (Map)MACHINES.computeIfAbsent(var0, var0x -> new HashMap());
            long var5 = var1.linkPos().asLong();
            RiftLinks.Machine var7 = (RiftLinks.Machine)var4.get(var5);
            if (var7 != null && var7.host != var1) {
               drop(var0, var7);
               var7 = null;
            }

            if (var7 == null) {
               var7 = new RiftLinks.Machine(var1);
               ItemStack var8 = RiftChannels.tunedShard(var0, var1.linkPos(), var2, 1);

               for (Channel var10 : channels(var1)) {
                  RiftLinks.Link var11 = new RiftLinks.Link(var10, var8, var1);
                  var7.links.put(var10, var11);
                  var3.addToNetwork(var0, var11);
                  if (var10.input()) {
                     var11.received = strongest(var0, var3, var11);
                     var7.heard.put(var10, var11.received);
                     if (var11.received > 0) {
                        var7.onSince.put(var10, var0.getGameTime() - 1000L);
                     }
                  }
               }

               var4.put(var5, var7);
            }

            for (RiftLinks.Link var18 : var7.links.values()) {
               if (!var18.channel.input()) {
                  int var19 = Math.max(0, Math.min(15, output(var1, var18.channel)));
                  if (var19 != var18.sending) {
                     var18.sending = var19;
                     var3.updateNetworkOf(var0, var18);
                  }
               }
            }

            long var17 = var0.getGameTime();
            if (var17 % 10L == (var5 & 7L)) {
               for (RiftLinks.Link var22 : var7.links.values()) {
                  if (!var3.getNetworkOf(var0, var22).contains(var22)) {
                     var3.addToNetwork(var0, var22);
                     if (!var22.channel.input()) {
                        var3.updateNetworkOf(var0, var22);
                     }
                  }
               }
            }

            for (RiftLinks.Link var23 : var7.links.values()) {
               if (var23.channel.input()) {
                  var23.received = Math.max(0, Math.min(15, strongest(var0, var3, var23)));
                  int var12 = (Integer)var7.heard.getOrDefault(var23.channel, 0);
                  if (var12 != var23.received) {
                     var7.heard.put(var23.channel, var23.received);
                     long var13 = 0L;
                     if (var12 == 0) {
                        var7.onSince.put(var23.channel, var17);
                     } else if (var23.received == 0) {
                        var13 = var17 - (Long)var7.onSince.getOrDefault(var23.channel, var17);
                     }

                     input(var1, var23.channel, var12, var23.received, var13);
                  }
               }
            }
         } catch (Throwable var15) {
            broken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: the machines' Redstone Link channels are switched off", var15);
         }
      }
   }

   // ---- 2.170: the Rift Relay. A relay bound to a machine stands the machine's channels on the Redstone Link network
   // round the relay, in whatever dimension and at whatever distance: what is sent to the relay on an input channel
   // reaches the machine; the machine's outputs are sent from the relay. Inputs go to the machine as changes (a switch
   // thrown at the relay is thrown at the machine), so a switch held on at the machine's own desk does not hide one
   // thrown off in the control room; the machine then puts every console's switch where it now stands.
   private static final Map<String, int[]> RELAYED = new java.util.concurrent.ConcurrentHashMap<>();
   private static final Map<ServerLevel, Map<Long, RiftLinks.Relay>> RELAYS = new WeakHashMap<>();

   private static String inKey(ServerLevel var0, LinkHost var1, Channel var2) {
      return var0.dimension().location() + "@" + var1.linkPos().asLong() + "/" + var2.key();
   }

   private static int relayed(ServerLevel var0, LinkHost var1, Channel var2, long var3) {
      int[] var5 = RELAYED.get(inKey(var0, var1, var2));
      return var5 != null && var3 - var5[1] <= 10L ? var5[0] : 0;
   }

   /** One tick of a relay at relayPos (in relayLevel) for a machine (in machineLevel). */
   public static void relay(ServerLevel relayLevel, BlockPos relayPos, ServerLevel machineLevel, LinkHost host, String kind) {
      if (broken) {
         return;
      }
      try {
         RedstoneLinkNetworkHandler net = Create.REDSTONE_LINK_NETWORK_HANDLER;
         Map<Long, RiftLinks.Relay> map = RELAYS.computeIfAbsent(relayLevel, k -> new HashMap<>());
         RiftLinks.Relay r = map.get(relayPos.asLong());
         if (r != null && (r.host != host)) {
            dropRelay(relayLevel, r);
            r = null;
         }
         if (r == null) {
            r = new RiftLinks.Relay(host);
            ItemStack shard = RiftChannels.tunedShard(machineLevel, host.linkPos(), kind, 1);
            for (Channel c : channels(host)) {
               RiftLinks.RelayLink l = new RiftLinks.RelayLink(c, shard, relayPos);
               r.links.put(c, l);
               net.addToNetwork(relayLevel, l);
            }
            map.put(relayPos.asLong(), r);
         }
         long now = machineLevel.getGameTime();
         for (RiftLinks.RelayLink l : r.links.values()) {
            l.alive = true;
            if (l.channel.input()) {
               int got = 0;
               for (IRedstoneLinkable o : net.getNetworkOf(relayLevel, l)) {
                  if (o != l && !(o instanceof RiftLinks.RelayLink) && !o.isListening() && o.isAlive() && RedstoneLinkNetworkHandler.withinRange(l, o)) {
                     got = Math.max(got, o.getTransmittedStrength());
                  }
               }
               if (l.fresh) {
                  l.fresh = false;              // first tick: take what is there as it stands, as the machine does
                  l.heard = got;
                  l.onSince = got > 0 ? now - 1000L : now;
               } else if (got != l.heard) {
                  int was = l.heard;
                  l.heard = got;
                  long held = 0L;
                  if (was == 0) {
                     l.onSince = now;
                  } else if (got == 0) {
                     held = now - l.onSince;
                  }
                  input(host, l.channel, was, got, held);
               }
            } else {
               int v = Math.max(0, Math.min(15, output(host, l.channel)));
               if (v != l.sending) {
                  l.sending = v;
                  net.updateNetworkOf(relayLevel, l);
               }
            }
         }
      } catch (Throwable t) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: the Rift Relays are switched off", t);
      }
   }

   /** The relay is gone or unbound: take its links off the network. */
   public static void unrelay(ServerLevel relayLevel, BlockPos relayPos) {
      Map<Long, RiftLinks.Relay> map = RELAYS.get(relayLevel);
      RiftLinks.Relay r = map == null ? null : map.remove(relayPos.asLong());
      if (r != null) {
         dropRelay(relayLevel, r);
      }
   }

   private static void dropRelay(ServerLevel relayLevel, RiftLinks.Relay r) {
      try {
         for (RiftLinks.RelayLink l : r.links.values()) {
            l.alive = false;
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(relayLevel, l);
         }
      } catch (Throwable ignored) {
      }
   }

   private static final class Relay {
      final LinkHost host;
      final Map<Channel, RiftLinks.RelayLink> links = new LinkedHashMap<>();

      Relay(LinkHost host) {
         this.host = host;
      }
   }

   private static final class RelayLink implements IRedstoneLinkable {
      final Channel channel;
      final Couple<Frequency> key;
      final BlockPos at;
      int sending;
      boolean alive = true;
      boolean fresh = true;
      int heard;
      long onSince;

      RelayLink(Channel c, ItemStack shard, BlockPos at) {
         this.channel = c;
         this.key = Couple.create(Frequency.of(new ItemStack(c.item())), Frequency.of(shard));
         this.at = at;
      }

      public int getTransmittedStrength() {
         return this.channel.input() ? 0 : this.sending;
      }

      public void setReceivedStrength(int v) {
      }

      public boolean isListening() {
         return this.channel.input();
      }

      public boolean isAlive() {
         return this.alive;
      }

      public Couple<Frequency> getNetworkKey() {
         return this.key;
      }

      public BlockPos getLocation() {
         return this.at;
      }
   }

   /** 2.167: is anything (a card reader, a link, a button) sending on this machine's channel, loaded and in range? */
   public static boolean hasTransmitter(ServerLevel var0, LinkHost var1, Channel var2) {
      if (broken) {
         return false;
      }
      try {
         Map<Long, RiftLinks.Machine> var3 = MACHINES.get(var0);
         RiftLinks.Machine var4 = var3 == null ? null : var3.get(var1.linkPos().asLong());
         RiftLinks.Link var5 = var4 == null ? null : var4.links.get(var2);
         if (var5 == null) {
            return false;
         }
         for (IRedstoneLinkable var7 : Create.REDSTONE_LINK_NETWORK_HANDLER.getNetworkOf(var0, var5)) {
            if (var7 != var5 && !(var7 instanceof RiftLinks.RelayLink) && !var7.isListening() && var7.isAlive() && RedstoneLinkNetworkHandler.withinRange(var5, var7)) {
               return true;
            }
         }
      } catch (Throwable var8) {
      }
      return false;
   }

   private static int strongest(ServerLevel var0, RedstoneLinkNetworkHandler var1, RiftLinks.Link var2) {
      int var3 = 0;

      for (IRedstoneLinkable var5 : var1.getNetworkOf(var0, var2)) {
         if (var5 != var2 && !var5.isListening() && var5.isAlive() && RedstoneLinkNetworkHandler.withinRange(var2, var5)) {
            var3 = Math.max(var3, var5.getTransmittedStrength());
         }
      }

      return var3;
   }

   public static void remove(ServerLevel var0, BlockPos var1) {
      if (!broken) {
         Map var2 = (Map)MACHINES.get(var0);
         if (var2 != null) {
            RiftLinks.Machine var3 = (RiftLinks.Machine)var2.remove(var1.asLong());
            if (var3 != null) {
               drop(var0, var3);
            }
         }
      }
   }

   private static void drop(ServerLevel var0, RiftLinks.Machine var1) {
      try {
         for (RiftLinks.Link var3 : var1.links.values()) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(var0, var3);
         }
      } catch (Throwable var4) {
      }
   }

   private static final class Link implements IRedstoneLinkable {
      final Channel channel;
      final Couple<Frequency> key;
      final BlockPos at;
      final LinkHost host;
      int sending;
      int received;

      Link(Channel var1, ItemStack var2, LinkHost var3) {
         this.channel = var1;
         this.key = Couple.create(Frequency.of(new ItemStack(var1.item())), Frequency.of(var2));
         this.at = var3.linkPos();
         this.host = var3;
      }

      public int getTransmittedStrength() {
         return this.channel.input() ? 0 : this.sending;
      }

      public void setReceivedStrength(int var1) {
         if (this.channel.input()) {
            this.received = var1;
         }
      }

      public boolean isListening() {
         return this.channel.input();
      }

      public boolean isAlive() {
         return this.host.linkAlive();
      }

      public Couple<Frequency> getNetworkKey() {
         return this.key;
      }

      public BlockPos getLocation() {
         return this.at;
      }
   }

   private static final class Machine {
      final LinkHost host;
      final Map<Channel, RiftLinks.Link> links = new LinkedHashMap();
      final Map<Channel, Integer> heard = new HashMap();
      final Map<Channel, Long> onSince = new HashMap();

      Machine(LinkHost var1) {
         this.host = var1;
      }
   }
}
