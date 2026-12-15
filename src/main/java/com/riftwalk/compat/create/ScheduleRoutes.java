package com.riftwalk.compat.create;

import com.riftwalk.machine.GateNetwork;
import com.riftwalk.machine.GateShape;
import com.riftwalk.machine.RiftGateBlockEntity;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.graph.EdgePointType;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackGraphHelper;
import com.simibubi.create.content.trains.graph.TrackGraphLocation;
import com.simibubi.create.content.trains.schedule.Schedule;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.schedule.destination.DestinationInstruction;
import com.simibubi.create.content.trains.station.GlobalStation;
import com.simibubi.create.content.trains.track.TrackBlock;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * 3.1 (owner: "when the gate system is on auto, integrate it with the schedule so a gate can open and auto destination
 * to the station that it needs"): a gate on AUTO with no link reads the Create schedules of the trains on its side.
 * A train whose next stop is a station it has no way to (no track joins them) asks for the gate nearest that station;
 * the gate links to it, the track line through the pair joins the two networks, the train finds its way and drives
 * through (AUTO opens for it as before). Once the train is through and nothing else is heading that way, the link the
 * gate made itself is let go, so the gate is free for the next train's stop.
 */
final class ScheduleRoutes {
   private ScheduleRoutes() {
   }

   /** The Create track networks that reach this gate's tracks (any column, either side, a few blocks out). */
   static Set<UUID> graphsAt(ServerLevel level, RiftGateBlockEntity gate) {
      Set<UUID> out = new HashSet<>();
      Direction f = gate.gateFacing();
      int cols = gate.shape().openHalf[0];
      BlockPos d = GateShape.turn(0, 0, 1, f);
      Vec3 axis = new Vec3(Math.abs(d.getX()), 0, Math.abs(d.getZ()));
      for (int a = -cols; a <= cols; a++) {
         for (int side = -1; side <= 1; side += 2) {
            for (int k = 1; k <= 4; k++) {
               BlockPos t = gate.getBlockPos().offset(GateShape.turn(a, 1, side * k, f));
               if (!(level.getBlockState(t).getBlock() instanceof TrackBlock)) {
                  continue;
               }
               try {
                  TrackGraphLocation loc = TrackGraphHelper.getGraphLocationAt(level, t, Direction.AxisDirection.POSITIVE, axis);
                  if (loc != null && loc.graph != null) {
                     out.add(loc.graph.id);
                     break;
                  }
               } catch (RuntimeException e) {
                  // a track Create has not joined up yet: looked at again next time
               }
            }
         }
      }
      return out;
   }

   /** The gate standing nearest a station (not this one), in the station's dimension, or null. */
   @Nullable
   static GlobalPos gateNear(ServerLevel level, @Nullable GlobalPos me, GlobalStation st) {
      if (st.blockEntityDimension == null || st.blockEntityPos == null) {
         return null;
      }
      GlobalPos best = null;
      double bd = Double.MAX_VALUE;
      for (GateNetwork.Gate g : GateNetwork.of(level.getServer()).gates()) {
         if (g.at().equals(me) || g.at().dimension() != st.blockEntityDimension) {
            continue;
         }
         double dd = g.at().pos().distSqr(st.blockEntityPos);
         if (dd < bd) {
            bd = dd;
            best = g.at();
         }
      }
      return best;
   }

   private static boolean matches(String name, String regex) {
      try {
         return name != null && name.matches(regex);
      } catch (RuntimeException e) {
         return false;
      }
   }

   @Nullable
   private static DestinationInstruction nextStop(Train t) {
      ScheduleRuntime r = t.runtime;
      if (r == null || r.paused || r.completed) {
         return null;
      }
      Schedule s = r.getSchedule();
      if (s == null || r.currentEntry < 0 || r.currentEntry >= s.entries.size()) {
         return null;
      }
      return s.entries.get(r.currentEntry).instruction instanceof DestinationInstruction di ? di : null;
   }

   /**
    * The gate a scheduled train on this gate's side needs this gate linked to: a train waiting to set off whose next
    * stop is a station on a track network this gate's tracks do not reach. Null if no train needs one.
    */
   @Nullable
   static GlobalPos wanted(ServerLevel level, RiftGateBlockEntity gate) {
      Set<UUID> mine = graphsAt(level, gate);
      if (mine.isEmpty()) {
         return null;
      }
      for (Train t : Create.RAILWAYS.trains.values()) {
         if (t.graph == null || t.invalid || t.derailed || !mine.contains(t.graph.id) || t.navigation.destination != null
            || t.runtime == null || t.runtime.state != ScheduleRuntime.State.PRE_TRANSIT) {
            continue;
         }
         DestinationInstruction di = nextStop(t);
         String regex = di == null ? "" : di.getFilterForRegex();
         if (regex.isBlank()) {
            continue;
         }
         for (TrackGraph g : Create.RAILWAYS.trackNetworks.values()) {
            if (mine.contains(g.id)) {
               continue;      // a station it can reach without the gate
            }
            for (GlobalStation st : g.getPoints(EdgePointType.STATION)) {
               if (matches(st.name, regex)) {
                  GlobalPos far = gateNear(level, gate.gatePos(), st);
                  if (far != null) {
                     return far;
                  }
               }
            }
         }
      }
      return null;
   }

   /**
    * Is a train still heading through this gate to the gate it is linked to? A train on this gate's networks with its
    * way set to a station whose nearest gate is that one.
    */
   static boolean headingThrough(ServerLevel level, RiftGateBlockEntity gate, GlobalPos partner) {
      Set<UUID> mine = graphsAt(level, gate);
      for (Train t : Create.RAILWAYS.trains.values()) {
         if (t.graph == null || t.invalid || !mine.contains(t.graph.id) || t.navigation.destination == null) {
            continue;
         }
         if (partner.equals(gateNear(level, gate.gatePos(), t.navigation.destination))) {
            return true;
         }
      }
      return false;
   }

   /** Start-up test: how many track networks this gate's tracks reach. */
   static int testGraphs(ServerLevel level, RiftGateBlockEntity gate) {
      return graphsAt(level, gate).size();
   }
}
