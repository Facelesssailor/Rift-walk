package com.riftwalk.compat.create;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.GateShape;
import com.riftwalk.machine.RiftGateBlockEntity;
import com.riftwalk.machine.TimeBubble;
import com.riftwalk.registry.ModBlocks;
import com.simibubi.create.Create;
import com.simibubi.create.api.contraption.train.PortalTrackProvider;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.entity.TravellingPoint;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackShape;
import com.simibubi.create.infrastructure.config.AllConfigs;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.createmod.catnip.math.BlockFace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * 2.164, Rift Gate stage 2: Create trains through a pair of gates.
 *
 * The gate's threshold block (the opening, one block thick in the plane) is given to Create as a portal for train
 * track. A straight track laid square into the bottom row of a linked gate's opening is joined by Create to a track
 * just outside the other gate: same place across the opening, out of the other face ("straight through": in at one
 * gate's front, out of the other's back). Create carries the train itself.
 *
 * Create only carries a train between two different dimensions (docs/references/rift_gate.md 1.4). For a pair in one
 * dimension the line runs through the rift corridor, a private dimension: from gate A into the west end of a straight
 * lane laid by the gate, along it, and out of its east end at gate B. Each hop is a real change of dimension.
 *
 * The gate holds trains: while it is not open, a train coming at it stops short of the plane (Create's own "stalled",
 * so it carries on at the same speed when the gate opens), and SEAL waits while a train is part-way through. Lines are
 * taken up when the gates of a pair are no longer linked to each other, and when a gate is taken down.
 */
public final class RiftGateTracks {
   public static final ResourceKey<Level> CORRIDOR = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("riftwalk", "rift_corridor"));
   /** The corridor's lanes: at this height, each lane 32 blocks from the next along z, running along x. */
   static final int LANE_Y = 64, LANE_GAP = 32;
   private static final TicketType<ChunkPos> LANE = TicketType.create("riftwalk_lane", Comparator.comparingLong(ChunkPos::toLong), 300);
   /** How far short of a closed plane a train is held, and how far from it one is looked for. */
   private static final double HOLD_FROM = 0.45, HOLD_TO = 8.0;
   /** Carriages this mod stalled last tick: let go again when they are no longer held. */
   private static Set<Carriage> held = Collections.newSetFromMap(new IdentityHashMap<>());
   /** 2.165: gates (both of a pair) with a train held at one of their line's planes, and with a train near one (24 blocks), as of the last tick. */
   private static Set<GlobalPos> waiting = Set.of(), near = Set.of(), inLane = Set.of();
   private static final double NEAR = 24.0;

   private RiftGateTracks() {
   }

   static void register() {
      // 2.165: only the opening's bottom row while a line may run (RIFT_GATE_RAIL), so track up to a gate with TRACK
      // off, or not linked, is left alone instead of being popped by Create
      PortalTrackProvider.REGISTRY.register(ModBlocks.RIFT_GATE_RAIL.get(), RiftGateTracks::findExit);
      PortalTrackProvider.REGISTRY.register(CreateCompat.CORRIDOR_MOUTH.get(), RiftGateTracks::findExit);
      // before Create's own handler on the same event: Create moves every train in the overworld's end-of-tick
      NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, RiftGateTracks::onLevelTick);
      RiftWalkMod.LOGGER.info("Rift Walk: Rift Gate registered as a portal for Create train track");
   }

   static boolean isTrain(Entity var0) {
      return var0 instanceof CarriageContraptionEntity;
   }

   // ---- the line: where a track laid into an opening comes out

   /** Create asks this when a straight track is laid against a threshold (or a corridor mouth). Null refuses. */
   @Nullable
   static PortalTrackProvider.Exit findExit(ServerLevel level, BlockFace face) {
      try {
         return level.dimension() == CORRIDOR ? fromCorridor(level, face) : fromGate(level, face);
      } catch (RuntimeException e) {
         RiftWalkMod.LOGGER.error("Rift Walk: a train line through a Rift Gate could not be made", e);
         return null;
      }
   }

   @Nullable
   private static PortalTrackProvider.Exit fromGate(ServerLevel level, BlockFace face) {
      BlockPos track = face.getPos();
      RiftGateBlockEntity gate = RiftGateBlockEntity.at(level, face.getConnectedPos());
      if (gate == null || !gate.formed()) {
         return null;
      }
      BlockPos at = gate.getBlockPos();
      int[] loc = GateShape.local(track.subtract(at), gate.gateFacing());
      int a = loc[0], side = loc[2];
      if (loc[1] != 1 || Math.abs(side) != 1) {
         tell(level, track, "ui.riftwalk.gate.track_row");
         return null;
      }
      RiftGateBlockEntity far = gate.trackPartner(level);
      if (far == null) {
         tell(level, track, "ui.riftwalk.gate.track_link");
         return null;
      }
      if (!gate.trackMode() || !far.trackMode()) {
         tell(level, track, "ui.riftwalk.gate.track_mode");
         return null;
      }
      if (Math.abs(a) > far.shape().openHalf[0]) {
         // 2.166: a supersized gate paired with a small one: only the small opening's columns run through
         tell(level, track, "ui.riftwalk.gate.track_narrow");
         return null;
      }
      ServerLevel farLevel = (ServerLevel)far.getLevel();
      BlockPos out = farEnd(far, a, side);
      makeRoom(farLevel, out, far.gateFacing());
      if (!farLevel.getBlockState(out).canBeReplaced()) {
         tell(level, track, "ui.riftwalk.gate.track_blocked");
         return null;
      }
      GateLines lines = GateLines.get(level.getServer());
      // a line that already ended at either of these two places is half gone (its track there was taken away): take it up first
      lines.releaseAt(level.getServer(), gate.gatePos(), a, side);
      lines.releaseAt(level.getServer(), far.gatePos(), a, side);
      // 2.172: out of the far gate's same face (front in, front out); the face given is the one towards the gate
      Direction into = Direction.getNearest(GateShape.turn(0, 0, -side, far.gateFacing()).getX(), 0, GateShape.turn(0, 0, -side, far.gateFacing()).getZ());
      if (farLevel != level) {
         lines.add(new GateLines.Line(gate.gatePos(), a, side, track, far.gatePos(), GlobalPos.of(farLevel.dimension(), out), -1, 0, false));
         return new PortalTrackProvider.Exit(farLevel, new BlockFace(out, into));
      }
      // one dimension: through the corridor
      ServerLevel corridor = level.getServer().getLevel(CORRIDOR);
      if (corridor == null) {
         tell(level, track, "ui.riftwalk.gate.track_corridor");
         return null;
      }
      int length = laneLength();
      // 3.1: the pair's own lanes in the corridor (the same each time these two gates are linked)
      int lane = lines.freeLaneIn(LaneBook.get(level.getServer()).trainBand(gate.gatePos(), far.gatePos()), LaneBook.TRACKS);
      // 2.166: the lane's rifts and arches are the size of the smaller gate of the pair (what fits through both)
      boolean big = gate.shape().large && far.shape().large;
      lines.add(new GateLines.Line(gate.gatePos(), a, side, track, far.gatePos(), GlobalPos.of(farLevel.dimension(), out), lane, length, big));
      if (com.riftwalk.RiftConfig.logActivity()) {
         RiftWalkMod.LOGGER.info("Rift Walk: train line {} -> {} column {} side {}: corridor lane {}", gate.gatePos().pos(), far.gatePos().pos(), a, side, lane);
      }
      BlockState rail = level.getBlockState(track);
      layLane(corridor, lane, length, rail, big);
      return new PortalTrackProvider.Exit(corridor, new BlockFace(laneStart(lane), Direction.WEST));
   }

   /** The lane's east end, when its last track is laid against the mouth: out at gate B. */
   @Nullable
   private static PortalTrackProvider.Exit fromCorridor(ServerLevel corridor, BlockFace face) {
      GateLines.Line line = GateLines.get(corridor.getServer()).byLane(laneOf(face.getConnectedPos()));
      if (line == null || face.getFace() != Direction.EAST) {
         return null;
      }
      ServerLevel farLevel = corridor.getServer().getLevel(line.bEnd().dimension());
      RiftGateBlockEntity far = farLevel == null ? null : RiftGateBlockEntity.loadedAt(farLevel, line.b());
      if (far == null) {
         return null;
      }
      BlockPos out = line.bEnd().pos();
      makeRoom(farLevel, out, far.gateFacing());
      if (!farLevel.getBlockState(out).canBeReplaced()) {
         return null;
      }
      BlockPos dir = GateShape.turn(0, 0, -line.side(), far.gateFacing());
      return new PortalTrackProvider.Exit(farLevel, new BlockFace(out, Direction.getNearest(dir.getX(), 0, dir.getZ())));
   }

   /**
    * 2.165 (owner: track laid straight through both gates is turned into the line): plain straight track standing
    * where the line comes out, square to the gate, is taken away so Create can put its bound track there: the same
    * kind of track, in the same place.
    */
   private static void makeRoom(ServerLevel level, BlockPos out, Direction facing) {
      BlockState st = level.getBlockState(out);
      if (st.getBlock() instanceof TrackBlock && st.getValue(TrackBlock.SHAPE) == straight(facing)) {
         level.removeBlockEntity(out);
         level.setBlock(out, Blocks.AIR.defaultBlockState(), 3);
      }
   }

   /** Straight track running square into a gate that faces this way. */
   static TrackShape straight(Direction facing) {
      return facing.getAxis() == Direction.Axis.X ? TrackShape.XO : TrackShape.ZO;
   }

   /** Where a line comes out at gate B: the same place across the opening, outside B's same face (2.172: front to front). */
   static BlockPos farEnd(RiftGateBlockEntity far, int a, int side) {
      return far.getBlockPos().offset(GateShape.turn(a, 1, side, far.gateFacing()));
   }

   static int laneLength() {
      // longer than the longest train Create will assemble, so no carriage is ever in two portals at once
      return Math.max(64, AllConfigs.server().trains.maxAssemblyLength.get() + 32);
   }

   static BlockPos laneStart(int lane) {
      return new BlockPos(1, LANE_Y, LANE_GAP * lane + LANE_GAP / 2);
   }

   static int laneOf(BlockPos pos) {
      return Math.floorDiv(pos.getZ(), LANE_GAP);
   }

   /**
    * Lay a lane: a mouth at each end, straight track between (the first block is left for Create, which places it
    * bound to gate A), a dark walk under it. The track blocks are the same kind as the one laid at the gate. Its
    * chunks are held ticking for a while, so the track joins up and the far end reaches gate B at once.
    */
   private static void layLane(ServerLevel corridor, int lane, int length, BlockState rail, boolean big) {
      BlockPos start = laneStart(lane);
      BlockState straight = rail.getBlock() instanceof TrackBlock ? rail.setValue(TrackBlock.SHAPE, TrackShape.XO).setValue(TrackBlock.HAS_BE, false) : rail;
      if (straight.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)) {
         straight = straight.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, false);
      }
      for (int x = 0; x <= length + 16; x += 16) {
         ChunkPos c = new ChunkPos(start.offset(x, 0, 0));
         corridor.getChunkSource().addRegionTicket(LANE, c, 2, c);
      }
      BlockState walk = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
      for (int x = 0; x <= length; x++) {
         BlockPos p = start.offset(x - 1, 0, 0);
         for (int z = -1; z <= 1; z++) {
            corridor.setBlock(p.offset(0, -1, z), walk, 3);
         }
      }
      // a light in the walk each side of the track every eight blocks
      for (int x = 4; x < length - 2; x += 8) {
         corridor.setBlock(start.offset(x, -1, -1), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), 3);
         corridor.setBlock(start.offset(x, -1, 1), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), 3);
      }
      corridor.setBlock(start.west(), CreateCompat.CORRIDOR_MOUTH.get().defaultBlockState(), 3);
      corridor.setBlock(start.offset(length - 1, 0, 0), CreateCompat.CORRIDOR_MOUTH.get().defaultBlockState(), 3);
      // 2.164 (owner: a visual of the opening and the exit): an arch round each end, the shape of a Rift Gate's opening
      arch(corridor, start.west(), false, big);
      arch(corridor, start.offset(length - 1, 0, 0), false, big);
      for (int x = 1; x < length - 1; x++) {
         corridor.setBlock(start.offset(x, 0, 0), straight, 3);
      }
   }

   /** Half the Rift Gate's opening at a height above the sill (3.5 up to 4, closing to 1.5 at 7), as GateShape and the model have it. */
   private static double openHalf(double y, double k) {
      y /= k;
      return k * (y <= 4.0 ? 3.5 : 3.5 - 2.0 * (y - 4.0) / 3.0);
   }

   private static boolean inOpening(double z, double y, double grow, double k) {
      return y >= -grow && y <= 7.0 * k + grow && Math.abs(z) <= openHalf(Math.min(y, 7.0 * k), k) + grow;
   }

   /** The arch in a mouth's plane: blackstone round the opening, gold at its crown. Or (clear) take it away. */
   private static void arch(ServerLevel corridor, BlockPos mouth, boolean clear, boolean big) {
      double k = big ? 13.0 / 7.0 : 1.0;
      for (int z = -10; z <= 10; z++) {
         for (int y = 0; y <= 16; y++) {
            double zc = z, yc = y + 0.5;
            if (!inOpening(zc, yc, 1.45, k) || inOpening(zc, yc, 0.0, k)) {
               continue;
            }
            BlockPos p = mouth.offset(0, y, z);
            BlockState st = clear ? Blocks.AIR.defaultBlockState()
               : (z == 0 && y >= 7.0 * k ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : (y == (int)(4 * k) || y == (int)(4 * k) + 1) && Math.abs(z) >= (int)(4 * k) ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
                  : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            corridor.setBlock(p, st, 3);
         }
      }
   }

   private static void clearLane(ServerLevel corridor, int lane, int length) {
      BlockPos start = laneStart(lane);
      arch(corridor, start.west(), true, true);         // the larger arch's cells cover the smaller's
      arch(corridor, start.offset(length - 1, 0, 0), true, true);
      for (int x = 0; x <= length; x++) {
         ChunkPos c = new ChunkPos(start.offset(x - 1, 0, 0));
         if (x % 16 == 0) {
            corridor.getChunkSource().addRegionTicket(LANE, c, 1, c);
         }
         BlockPos p = start.offset(x - 1, 0, 0);
         corridor.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
         for (int z = -1; z <= 1; z++) {
            corridor.setBlock(p.offset(0, -1, z), Blocks.AIR.defaultBlockState(), 3);
         }
      }
   }

   private static void tell(ServerLevel level, BlockPos pos, String key) {
      Player p = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12.0, false);
      if (p != null) {
         TimeBubble.bar(p, Component.translatable(key));
      }
   }

   // ---- lines that no longer go anywhere

   /**
    * Every 20 ticks from each gate. A line through it whose far gate it is no longer linked to (or with TRACK off) is
    * let go. The bottom row of its opening is a train portal (RIFT_GATE_RAIL) exactly while the pair is linked with
    * TRACK on at both gates; while it is, plain straight track laid square up to it is joined through at once (Create
    * links a track to a portal when the track is ticked).
    */
   static void checkGate(ServerLevel level, RiftGateBlockEntity gate) {
      if (!gate.formed()) {
         return;
      }
      MinecraftServer server = level.getServer();
      GateLines lines = GateLines.get(server);
      // 2.172: a line from before front-to-front comes out of the far gate's back: let it go (its track stays as plain
      // track); with TRACK still on it is laid again at once, out of the far gate's front
      for (GateLines.Line line : lines.takeStale()) {
         lines.release(server, line);
      }
      for (WalkLanes.Lane walk : WalkLanes.get(server).through(gate.gatePos())) {
         if (!gate.lineHolds(walk.a().equals(gate.gatePos()) ? walk.b() : walk.a())) {
            releaseWalk(server, walk);
         }
      }
      for (GateLines.Line line : lines.through(gate.gatePos())) {
         GlobalPos other = line.a().equals(gate.gatePos()) ? line.b() : line.a();
         // the link is asked, not whether the other gate is loaded: after a restart its chunk may not be in yet
         if (!gate.lineHolds(other) || !gate.trackMode()) {
            lines.release(server, line);
         }
      }
      GlobalPos partner = gate.partnerPos();
      RiftGateBlockEntity far = gate.trackPartner(level);
      if (far == null && partner != null && gate.lineHolds(partner)) {
         return;            // linked (or linking) but the other gate is not loaded or not ready: leave everything as it is
      }
      boolean want = far != null && gate.trackMode() && far.trackMode();
      Direction facing = gate.gateFacing();
      int cols = gate.shape().openHalf[0];
      // 2.166: a supersized gate paired with a small one takes trains only in the columns the small opening has
      int through = far == null ? 0 : Math.min(cols, far.shape().openHalf[0]);
      for (int a = -cols; a <= cols; a++) {
         boolean here = want && Math.abs(a) <= through;
         Block rail = (here ? ModBlocks.RIFT_GATE_RAIL : ModBlocks.RIFT_GATE_THRESHOLD).get();
         BlockPos cell = gate.getBlockPos().offset(GateShape.turn(a, 1, 0, facing));
         BlockState now = level.getBlockState(cell);
         if (!ModBlocks.isThreshold(now)) {
            continue;
         }
         if (!now.is(rail)) {
            level.setBlock(cell, rail.defaultBlockState(), 2);
         }
         if (!here) {
            continue;
         }
         for (int side = -1; side <= 1; side += 2) {
            BlockPos t = gate.getBlockPos().offset(GateShape.turn(a, 1, side, facing));
            BlockState ts = level.getBlockState(t);
            if (ts.getBlock() instanceof TrackBlock && ts.getValue(TrackBlock.SHAPE) == straight(facing) && !level.getBlockTicks().hasScheduledTick(t, ts.getBlock())) {
               level.scheduleTick(t, ts.getBlock(), 1);
            }
         }
      }
   }

   static void gateGone(ServerLevel level, GlobalPos gate) {
      LaneBook.get(level.getServer()).forget(gate);
      for (WalkLanes.Lane walk : WalkLanes.get(level.getServer()).through(gate)) {
         releaseWalk(level.getServer(), walk);
      }
      GateLines lines = GateLines.get(level.getServer());
      for (GateLines.Line line : lines.through(gate)) {
         lines.release(level.getServer(), line);
      }
   }

   /**
    * Let a line go (2.165: its track is kept). The two tracks at the gates are let go of each other and of the
    * corridor and turned back into plain straight track where they stand; the lane in the corridor goes.
    */
   static void release(MinecraftServer server, GateLines.Line line) {
      if (com.riftwalk.RiftConfig.logActivity()) {
         RiftWalkMod.LOGGER.info("Rift Walk: train line column {} side {} let go (corridor lane {})", line.col(), line.side(), line.lane());
      }
      List<GlobalPos> ends = List.of(GlobalPos.of(line.a().dimension(), line.aEnd()), line.bEnd());
      for (GlobalPos end : ends) {
         ServerLevel l = server.getLevel(end.dimension());
         if (l == null || !(l.getBlockEntity(end.pos()) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity tbe)) {
            continue;
         }
         // unbind both sides first: a bound track that goes takes the one it is bound to with it
         if (tbe.boundLocation != null) {
            ServerLevel o = server.getLevel(tbe.boundLocation.getFirst());
            // its chunk is loaded to do it (the corridor's lane is usually not): left bound, it would take this track with it when it goes
            if (o != null && o.getChunkAt(tbe.boundLocation.getSecond()) != null && o.getBlockEntity(tbe.boundLocation.getSecond()) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity other) {
               other.boundLocation = null;
            }
            tbe.boundLocation = null;
         }
      }
      for (GlobalPos end : ends) {
         ServerLevel l = server.getLevel(end.dimension());
         if (l == null) {
            continue;
         }
         BlockState st = l.getBlockState(end.pos());
         if (st.getBlock() instanceof TrackBlock && st.getValue(TrackBlock.SHAPE).isPortal()) {
            TrackShape sh = st.getValue(TrackBlock.SHAPE);
            boolean alongX = sh == TrackShape.asPortal(Direction.EAST) || sh == TrackShape.asPortal(Direction.WEST);
            l.setBlock(end.pos(), st.setValue(TrackBlock.SHAPE, alongX ? TrackShape.XO : TrackShape.ZO).setValue(TrackBlock.HAS_BE, false), 3);
         }
      }
      if (line.lane() >= 0) {
         ServerLevel corridor = server.getLevel(CORRIDOR);
         if (corridor != null) {
            BlockPos s = laneStart(line.lane());
            for (BlockPos p : List.of(s, s.offset(line.length() - 2, 0, 0))) {
               if (corridor.getChunkAt(p) != null && corridor.getBlockEntity(p) instanceof com.simibubi.create.content.trains.track.TrackBlockEntity tbe) {
                  tbe.boundLocation = null;
               }
            }
            clearLane(corridor, line.lane(), line.length());
         }
      }
   }

   // ---- holding trains at a gate that is not open

   /**
    * 3.1 (owner: "supersized gate auto ... opened with no train"): a gate's plane is watched only along its own line's
    * track (off: how far along the opening that track is; side: which face it comes in at, 0 for either). The whole
    * width of a supersized opening, and both its faces, used to count: a train passing beside or behind it opened it.
    */
   private record Plane(ResourceKey<Level> dim, Vec3 origin, Vec3 normal, Vec3 along, double off, double half, double low, double high, boolean closed, List<GlobalPos> gates, int side) {
      /** Signed distance of a point from the plane, or NaN if it is not within the opening's reach. */
      double depth(Vec3 p) {
         Vec3 r = p.subtract(this.origin);
         if (Math.abs(r.dot(this.along) - this.off) > this.half || r.y < this.low || r.y > this.high) {
            return Double.NaN;
         }
         return r.dot(this.normal);
      }

      /** Is a point at this depth on the face the line's track comes in at? */
      boolean onSide(double d) {
         return this.side == 0 || d * this.side > 0.0;
      }
   }

   /** 3.1: a gate's plane, watched along the line's track at that gate (where it is laid against the opening). */
   private static Plane gatePlane(GlobalPos g, RiftGateBlockEntity gate, BlockPos end, boolean open, List<GlobalPos> gates) {
      Direction f = gate.gateFacing();
      Vec3 o = new Vec3(g.pos().getX() + 0.5, g.pos().getY() + 1.0, g.pos().getZ() + 0.5);
      Vec3 normal = new Vec3(f.getStepX(), 0, f.getStepZ());
      Vec3 along = new Vec3(Math.abs(f.getStepZ()), 0, Math.abs(f.getStepX()));
      Vec3 r = Vec3.atCenterOf(end).subtract(o);
      double depth = r.dot(normal);
      double off = r.dot(along);
      if (Math.abs(off) > gate.shape().openHalfWidth() + 0.5) {
         // a track end that is not at this opening (should not be): the old, whole-width watch
         return new Plane(g.dimension(), o, normal, along, 0.0, gate.shape().openHalfWidth() + 0.1, -1.0, 3.0, !open, gates, 0);
      }
      return new Plane(g.dimension(), o, normal, along, Math.round(off), 0.9, -1.0, 3.0, !open, gates, depth > 0.25 ? 1 : (depth < -0.25 ? -1 : 0));
   }

   /** Every plane a train line passes through: each gate's opening, and each corridor lane's two ends. */
   private static List<Plane> planes(MinecraftServer server) {
      List<Plane> out = new ArrayList<>();
      for (GateLines.Line line : GateLines.get(server).all()) {
         boolean open = isOpen(server, line.a()) && isOpen(server, line.b());
         for (GlobalPos g : List.of(line.a(), line.b())) {
            ServerLevel l = server.getLevel(g.dimension());
            RiftGateBlockEntity gate = l == null ? null : RiftGateBlockEntity.loadedAt(l, g);
            if (gate == null) {
               continue;
            }
            BlockPos end = g.equals(line.a()) ? line.aEnd() : line.bEnd().pos();
            out.add(gatePlane(g, gate, end, open, List.of(line.a(), line.b())));
         }
         if (line.lane() >= 0) {
            BlockPos s = laneStart(line.lane());
            Vec3 along = new Vec3(0, 0, 1);
            out.add(new Plane(CORRIDOR, new Vec3(s.getX(), s.getY(), s.getZ() + 0.5), new Vec3(-1, 0, 0), along, 0.0, 0.6, -1.0, 3.0, !open, List.of(line.a(), line.b()), 0));
            out.add(new Plane(CORRIDOR, new Vec3(s.getX() + line.length() - 1, s.getY(), s.getZ() + 0.5), new Vec3(1, 0, 0), along, 0.0, 0.6, -1.0, 3.0, !open,
               List.of(line.a(), line.b()), 0));
         }
      }
      return out;
   }

   static boolean lineOpen(MinecraftServer server, GateLines.Line line) {
      return isOpen(server, line.a()) && isOpen(server, line.b());
   }

   private static boolean isOpen(MinecraftServer server, GlobalPos g) {
      ServerLevel l = server.getLevel(g.dimension());
      RiftGateBlockEntity gate = l == null ? null : RiftGateBlockEntity.loadedAt(l, g);
      return gate != null && gate.letsTrainsThrough();
   }

   /** A carriage's two ends, where they are now. */
   private record Ends(ResourceKey<Level> d1, Vec3 p1, ResourceKey<Level> d2, Vec3 p2) {
   }

   @Nullable
   private static Ends ends(Train train, Carriage c) {
      TravellingPoint lead = c.getLeadingPoint(), trail = c.getTrailingPoint();
      if (lead == null || trail == null || lead.node1 == null || trail.node1 == null || lead.edge == null || trail.edge == null) {
         return null;
      }
      return new Ends(lead.node1.getLocation().dimension, lead.getPosition(train.graph), trail.node1.getLocation().dimension, trail.getPosition(train.graph));
   }

   /** Is any carriage part-way through this plane (its ends either side of it, or one end already in another dimension)? */
   private static boolean straddles(Ends e, Plane p) {
      boolean in1 = e.d1() == p.dim(), in2 = e.d2() == p.dim();
      if (in1 && in2) {
         double a = p.depth(e.p1()), b = p.depth(e.p2());
         return !Double.isNaN(a) && !Double.isNaN(b) && (a > 0) != (b > 0);
      }
      if (in1 != in2) {
         double a = in1 ? p.depth(e.p1()) : p.depth(e.p2());
         return !Double.isNaN(a) && Math.abs(a) < HOLD_TO;
      }
      return false;
   }

   private static void onLevelTick(LevelTickEvent.Post event) {
      if (!(event.getLevel() instanceof ServerLevel level)) {
         return;
      }
      if (level.dimension() == CORRIDOR) {
         ejectWalkers(level);
         return;
      }
      if (level.dimension() != Level.OVERWORLD) {
         return;
      }
      MinecraftServer server = level.getServer();
      List<Plane> planes = planes(server);
      Set<Carriage> now = Collections.newSetFromMap(new IdentityHashMap<>());
      Set<GlobalPos> waitNow = new java.util.HashSet<>(), nearNow = new java.util.HashSet<>(), laneNow = new java.util.HashSet<>();
      if (!planes.isEmpty()) {
         for (Train train : Create.RAILWAYS.trains.values()) {
            if (train.graph == null || train.derailed) {
               continue;
            }
            double v = train.speedBeforeStall != null ? train.speedBeforeStall : (train.speed != 0.0 ? train.speed : train.targetSpeed);
            List<Ends> all = new ArrayList<>();
            for (Carriage c : train.carriages) {
               Ends e = ends(train, c);
               if (e != null) {
                  all.add(e);
                  // 3.1 (owner: "keep lane path gates open if a train's in the other dimension"): any part of a train in
                  // a corridor lane, moving or stopped, keeps both gates of that lane's line open
                  for (int k = 0; k < 2; k++) {
                     if ((k == 0 ? e.d1() : e.d2()) == CORRIDOR) {
                        GateLines.Line line = GateLines.get(server).byLane(laneOf(BlockPos.containing(k == 0 ? e.p1() : e.p2())));
                        if (line != null) {
                           laneNow.add(line.a());
                           laneNow.add(line.b());
                        }
                     }
                  }
               }
            }
            if (v == 0.0) {
               continue;
            }
            boolean hold = false, crossing = false;
            for (Plane p : planes) {
               for (Ends e : all) {
                  if (straddles(e, p)) {
                     crossing = true;
                     nearNow.addAll(p.gates());
                  }
                  for (int k = 0; k < 2; k++) {
                     if ((k == 0 ? e.d1() : e.d2()) == p.dim()) {
                        double d = p.depth(k == 0 ? e.p1() : e.p2());
                        if (!Double.isNaN(d) && Math.abs(d) < NEAR && p.onSide(d)) {
                           nearNow.addAll(p.gates());
                        }
                     }
                  }
               }
            }
            if (!crossing) {
               search:
               for (Plane p : planes) {
                  if (!p.closed()) {
                     continue;
                  }
                  for (Ends e : all) {
                     if (e.d1() != p.dim() || e.d2() != p.dim()) {
                        continue;
                     }
                     // the way it is going: from trailing to leading end, or back if it runs backward
                     Vec3 heading = e.p1().subtract(e.p2()).scale(v > 0 ? 1.0 : -1.0);
                     Vec3 front = v > 0 ? e.p1() : e.p2();
                     double d = p.depth(front);
                     if (Double.isNaN(d) || Math.abs(d) < HOLD_FROM || Math.abs(d) > HOLD_TO || !p.onSide(d)) {
                        continue;
                     }
                     if (heading.dot(p.normal()) * d < 0.0) {
                        hold = true;
                        waitNow.addAll(p.gates());
                        break search;
                     }
                  }
               }
            }
            if (hold) {
               for (Carriage c : train.carriages) {
                  c.stalled = true;
                  now.add(c);
               }
            }
         }
      }
      for (Carriage c : held) {
         if (!now.contains(c)) {
            c.stalled = false;
         }
      }
      held = now;
      waiting = waitNow;
      nearNow.addAll(laneNow);
      near = nearNow;
      inLane = laneNow;
   }

   static boolean trainWaiting(RiftGateBlockEntity gate) {
      return waiting.contains(gate.gatePos());
   }

   static boolean trainNear(RiftGateBlockEntity gate) {
      return near.contains(gate.gatePos());
   }

   /** 3.1: is a train (any part of it) in the corridor lane of a line through this gate? */
   static boolean trainInLane(RiftGateBlockEntity gate) {
      return inLane.contains(gate.gatePos());
   }

   /** 0.3.7.9 (owner: "gates close when trains and people are in lane"): is a player on foot in a train lane or a walkway through this gate? */
   static boolean playerInLane(MinecraftServer server, GlobalPos gate) {
      ServerLevel corridor = server.getLevel(CORRIDOR);
      if (corridor == null) {
         return false;
      }
      for (ServerPlayer p : corridor.players()) {
         if (p.isSpectator() || !p.isAlive()) {
            continue;
         }
         int lane = laneOf(p.blockPosition());
         GateLines.Line line = GateLines.get(server).byLane(lane);
         if (line != null && (line.a().equals(gate) || line.b().equals(gate))) {
            return true;
         }
         WalkLanes.Lane walk = line == null ? WalkLanes.get(server).byLane(lane) : null;
         if (walk != null && (walk.a().equals(gate) || walk.b().equals(gate))) {
            return true;
         }
      }
      return false;
   }

   static boolean hasLine(ServerLevel level, RiftGateBlockEntity gate) {
      return GateLines.get(level.getServer()).touches(gate.gatePos());
   }

   @Nullable
   static Direction trackFacing(BlockState state, Direction look) {
      if (!(state.getBlock() instanceof TrackBlock)) {
         return null;
      }
      TrackShape sh = state.getValue(TrackBlock.SHAPE);
      Direction.Axis ax = sh == TrackShape.XO ? Direction.Axis.X : (sh == TrackShape.ZO ? Direction.Axis.Z : null);
      if (ax == null) {
         return null;
      }
      return look.getAxis() == ax ? look : Direction.fromAxisAndDirection(ax, Direction.AxisDirection.POSITIVE);
   }

   /** Plain straight track of this kind running square into a gate that faces this way, or null if the state is no track. */
   @Nullable
   static BlockState straightTrack(BlockState state, Direction facing) {
      if (!(state.getBlock() instanceof TrackBlock)) {
         return null;
      }
      return state.setValue(TrackBlock.SHAPE, straight(facing)).setValue(TrackBlock.HAS_BE, false);
   }

   static boolean isTrack(BlockState state) {
      return state.getBlock() instanceof TrackBlock;
   }

   /** Is a train part-way through this gate's plane? */
   static boolean trainInPlane(ServerLevel level, RiftGateBlockEntity gate) {
      GateLines lines = GateLines.get(level.getServer());
      if (!lines.touches(gate.gatePos())) {
         return false;
      }
      BlockPos g = gate.getBlockPos();
      Direction f = gate.gateFacing();
      Plane p = new Plane(level.dimension(), new Vec3(g.getX() + 0.5, g.getY() + 1.0, g.getZ() + 0.5), new Vec3(f.getStepX(), 0, f.getStepZ()),
         new Vec3(Math.abs(f.getStepZ()), 0, Math.abs(f.getStepX())), 0.0, gate.shape().openHalfWidth() + 0.1, -1.0, 3.0, true, List.of(), 0);
      for (Train train : Create.RAILWAYS.trains.values()) {
         if (train.graph == null) {
            continue;
         }
         for (Carriage c : train.carriages) {
            Ends e = ends(train, c);
            if (e != null && straddles(e, p)) {
               return true;
            }
         }
      }
      return false;
   }

   /**
    * Someone on foot in the corridor (got off a train, or came in with the gate's LANE button to see to a train stuck
    * there) walks out through either end's rift to that end's gate; one who falls off the walk is put out at the
    * nearer gate; one in no lane at all goes to the world's spawn.
    */
   private static void ejectWalkers(ServerLevel corridor) {
      MinecraftServer server = corridor.getServer();
      for (ServerPlayer player : List.copyOf(corridor.players())) {
         if (player.isSpectator() || player.getRootVehicle() instanceof CarriageContraptionEntity) {
            continue;
         }
         GateLines.Line line = GateLines.get(server).byLane(laneOf(player.blockPosition()));
         WalkLanes.Lane walk = line == null ? WalkLanes.get(server).byLane(laneOf(player.blockPosition())) : null;
         if (walk != null) {
            player.getPersistentData().remove("riftwalk_corridor_lost");
            double wx = player.getX();
            // 0.3.7.0: into the side rift
            BlockPos sp = sidePos(walk.lane(), walk.length());
            if (player.getZ() >= sp.getZ() - 0.4 && Math.abs(wx - (sp.getX() + 0.5)) <= 1.6 && player.getY() > LANE_Y - 2) {
               throughSide(server, corridor, player, walk);
               continue;
            }
            boolean wWest = wx < 1.15, wEast = wx > walk.length() - 0.15, wFell = player.getY() < LANE_Y - 8;
            if (wWest || wEast || wFell) {
               putOutAt(server, player, (wFell ? wx < walk.length() / 2.0 : wWest) ? walk.a() : walk.b());
            }
            continue;
         }
         if (line == null) {
            int lost = player.getPersistentData().getInt("riftwalk_corridor_lost") + 1;
            player.getPersistentData().putInt("riftwalk_corridor_lost", lost);
            if (lost >= 40) {
               player.getPersistentData().remove("riftwalk_corridor_lost");
               ServerLevel ow = server.overworld();
               BlockPos sp = ow.getSharedSpawnPos();
               player.teleportTo(ow, sp.getX() + 0.5, ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sp.getX(), sp.getZ()), sp.getZ() + 0.5, Set.of(),
                  player.getYRot(), player.getXRot());
            }
            continue;
         }
         player.getPersistentData().remove("riftwalk_corridor_lost");
         double x = player.getX();
         boolean westOut = x < 1.15, eastOut = x > line.length() - 0.15, fell = player.getY() < LANE_Y - 8;
         if (westOut || eastOut || fell) {
            putOut(server, player, line, fell ? x < line.length() / 2.0 : westOut);
         }
      }
   }

   /** Out at gate A (the lane's west end) or B, beside the line's track on the deck, facing away from the gate. */
   private static void putOut(MinecraftServer server, ServerPlayer player, GateLines.Line line, boolean atA) {
      GlobalPos g = atA ? line.a() : line.b();
      ServerLevel l = server.getLevel(g.dimension());
      RiftGateBlockEntity gate = l == null ? null : RiftGateBlockEntity.loadedAt(l, g);
      if (gate == null && l != null) {
         l.getChunk(g.pos());
         gate = RiftGateBlockEntity.loadedAt(l, g);
      }
      if (gate == null) {
         return;
      }
      int side = line.side();
      int col = line.col() >= 2 ? line.col() - 2 : line.col() + 2;
      BlockPos stand = g.pos().offset(GateShape.turn(col, 1, 3 * side, gate.gateFacing()));
      BlockPos look = GateShape.turn(0, 0, side, gate.gateFacing());
      float yaw = (float)(Math.atan2(-look.getX(), look.getZ()) * 180.0 / Math.PI);
      player.teleportTo(l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, Set.of(), yaw, 0.0F);
      player.fallDistance = 0.0F;
   }

   /**
    * 2.164 (owner: "there needs to be some way for the player to get back to the train dimension if a train is stuck in
    * there"): the gate's LANE button puts its operator on the walk at this gate's end of a lane through it. With more
    * than one lane, a lane with a train in it is taken first; pressing again takes the next. Returns a refusal's key, or null.
    */
   static String enterLane(ServerLevel level, RiftGateBlockEntity gate, ServerPlayer player) {
      MinecraftServer server = level.getServer();
      ServerLevel corridor = server.getLevel(CORRIDOR);
      List<GateLines.Line> lanes = new ArrayList<>();
      for (GateLines.Line l : GateLines.get(server).through(gate.gatePos())) {
         if (l.lane() >= 0) {
            lanes.add(l);
         }
      }
      if (corridor == null) {
         return "ui.riftwalk.gate.lane_none";
      }
      if (lanes.isEmpty()) {
         return enterWalk(level, corridor, gate, player);
      }
      // lanes with a train in them first, then the rest, in lane order; each press goes on from the last
      lanes.sort(Comparator.comparingInt((GateLines.Line l) -> trainInLane(l) ? 0 : 1).thenComparingInt(GateLines.Line::lane));
      int pick = Math.floorMod(player.getPersistentData().getInt("riftwalk_lane_pick"), lanes.size());
      player.getPersistentData().putInt("riftwalk_lane_pick", pick + 1);
      GateLines.Line line = lanes.get(pick);
      boolean atA = line.a().equals(gate.gatePos());
      BlockPos s = laneStart(line.lane());
      double x = atA ? s.getX() + 2.5 : s.getX() + line.length() - 3.5;
      player.teleportTo(corridor, x, LANE_Y, s.getZ() + 1.5, Set.of(), atA ? -90.0F : 90.0F, 0.0F);
      player.fallDistance = 0.0F;
      // 2.170 (owner: "the gate teleported me to almost the origin"): say where this is
      // 3.1: which gate the lane goes to, and which of the pair's tracks it is
      GlobalPos other = atA ? line.b() : line.a();
      com.riftwalk.machine.GateNetwork.Gate og = com.riftwalk.machine.GateNetwork.of(server).gate(other);
      int track = LaneBook.trackOf(line.lane());
      com.riftwalk.machine.TimeBubble.bar(player, net.minecraft.network.chat.Component.translatable("ui.riftwalk.gate.lane_in",
         og != null ? og.name() : "?", track > 0 ? track : line.lane() + 1));
      return null;
   }

   /** How long a walkway is: a short walk, the rift at each end in sight of the other. */
   static final int WALK_LENGTH = 40;

   /**
    * 2.172 (owner: LANE should "always open a lane"): a linked gate with no train line through it opens a walkway in
    * the corridor to the gate it is linked to (made the first time, kept while the link stands): the operator is put on
    * it at this gate's end, and walks out through either rift, at that end's gate.
    */
   private static String enterWalk(ServerLevel level, ServerLevel corridor, RiftGateBlockEntity gate, ServerPlayer player) {
      WalkLanes.Lane lane = walkway(level, corridor, gate);
      if (lane == null) {
         return "ui.riftwalk.gate.lane_link";
      }
      boolean atA = lane.a().equals(gate.gatePos());
      BlockPos s = laneStart(lane.lane());
      double x = atA ? s.getX() + 2.5 : s.getX() + lane.length() - 3.5;
      player.teleportTo(corridor, x, LANE_Y, s.getZ() + 0.5, Set.of(), atA ? -90.0F : 90.0F, 0.0F);
      player.fallDistance = 0.0F;
      com.riftwalk.machine.GateNetwork.Gate og = com.riftwalk.machine.GateNetwork.of(level.getServer()).gate(atA ? lane.b() : lane.a());
      com.riftwalk.machine.TimeBubble.bar(player, net.minecraft.network.chat.Component.translatable("ui.riftwalk.gate.lane_walk", og != null ? og.name() : "?"));
      return null;
   }

   /** The walkway between this gate and the one it is linked to (made if there is none yet), or null if not linked. */
   @Nullable
   static WalkLanes.Lane walkway(ServerLevel level, ServerLevel corridor, RiftGateBlockEntity gate) {
      RiftGateBlockEntity far = gate.trackPartner(level);
      if (far == null) {
         return null;
      }
      WalkLanes walks = WalkLanes.get(level.getServer());
      WalkLanes.Lane lane = walks.forPair(gate.gatePos(), far.gatePos());
      if (lane == null) {
         boolean big = gate.shape().large && far.shape().large;
         // 3.1: the pair's own walkway lane (the same each time these two gates are linked)
         int n = LaneBook.get(level.getServer()).walkLane(gate.gatePos(), far.gatePos());
         lane = new WalkLanes.Lane(gate.gatePos(), far.gatePos(), walks.byLane(n) == null ? n : walks.freeLane(), WALK_LENGTH, big);
         walks.add(lane);
         layLane(corridor, lane.lane(), lane.length(), Blocks.AIR.defaultBlockState(), big);
         laySide(corridor, lane.lane(), lane.length(), false);
      } else {
         // 0.3.7.0: a walkway from before the side rift gets one
         laySide(corridor, lane.lane(), lane.length(), false);
         // its chunks held for a moment, so the walk is there when the operator arrives
         BlockPos s = laneStart(lane.lane());
         for (int x = 0; x <= lane.length() + 16; x += 16) {
            ChunkPos c = new ChunkPos(s.offset(x, 0, 0));
            corridor.getChunkSource().addRegionTicket(LANE, c, 2, c);
         }
      }
      return lane;
   }

   /** Start-up test: open the walkway as LANE would, without a player. Its lane number, or -1. */
   static int testWalkway(ServerLevel level, RiftGateBlockEntity gate) {
      ServerLevel corridor = level.getServer().getLevel(CORRIDOR);
      WalkLanes.Lane lane = corridor == null ? null : walkway(level, corridor, gate);
      return lane == null ? -1 : lane.lane();
   }

   /** Take a walkway away: anyone on it is put out at gate A first. */
   static void releaseWalk(MinecraftServer server, WalkLanes.Lane lane) {
      if (!WalkLanes.get(server).remove(lane)) {
         return;
      }
      ServerLevel corridor = server.getLevel(CORRIDOR);
      if (corridor == null) {
         return;
      }
      for (ServerPlayer p : List.copyOf(corridor.players())) {
         if (laneOf(p.blockPosition()) == lane.lane()) {
            putOutAt(server, p, lane.a());
         }
      }
      clearLane(corridor, lane.lane(), lane.length());
      laySide(corridor, lane.lane(), lane.length(), true);
   }

   // ---- 0.3.7.0 (owner: "Lane walkway needs to be able to access the train cart area of the gates if it has one. That
   // way, you're not just in a random hole and can access trains if problems arise"; chosen: a side rift in the walkway)
   /** The side rift's block: halfway along a walkway, three blocks to the side of its middle (its plane faces the walk). */
   static final int SIDE_DZ = 3;

   static BlockPos sidePos(int lane, int length) {
      return laneStart(lane).offset(length / 2, 0, SIDE_DZ);
   }

   /**
    * The side rift in a walkway's wall: a step off the walk, a frame of blackstone round a three-wide, three-high
    * opening (gold at its crown) with a wall behind, and the rift's own block. Or (clear) all of it taken away.
    */
   static void laySide(ServerLevel corridor, int lane, int length, boolean clear) {
      BlockPos m = sidePos(lane, length);
      BlockState air = Blocks.AIR.defaultBlockState();
      if (!clear && corridor.getBlockState(m).is(CreateCompat.CORRIDOR_MOUTH.get())) {
         return;
      }
      BlockState brick = clear ? air : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
      for (int dx = -2; dx <= 2; dx++) {
         // the step from the walk to the rift, and the floor under the rift
         corridor.setBlock(m.offset(dx, -1, -1), Math.abs(dx) <= 1 ? brick : air, 3);
         corridor.setBlock(m.offset(dx, -1, 0), Math.abs(dx) <= 1 ? brick : air, 3);
         for (int y = 0; y <= 3; y++) {
            boolean frame = Math.abs(dx) == 2 || y == 3;
            if (frame) {
               corridor.setBlock(m.offset(dx, y, 0), clear ? air : (dx == 0 ? Blocks.GILDED_BLACKSTONE.defaultBlockState() : brick), 3);
            } else {
               corridor.setBlock(m.offset(dx, y, 1), brick, 3);
               if (dx != 0 || y != 0) {
                  corridor.setBlock(m.offset(dx, y, 0), air, 3);
               }
            }
         }
      }
      corridor.setBlock(m.offset(0, -1, 1), brick, 3);
      if (!clear) {
         corridor.setBlock(m.offset(-1, -1, -1), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), 3);
         corridor.setBlock(m.offset(1, -1, -1), Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), 3);
      }
      corridor.setBlock(m, clear ? air : CreateCompat.CORRIDOR_MOUTH.get().defaultBlockState(), 3);
   }

   /** The train lines in the corridor through either gate of a walkway's pair, a lane with a train in it first. */
   static List<GateLines.Line> sideLines(MinecraftServer server, WalkLanes.Lane walk) {
      List<GateLines.Line> out = new ArrayList<>();
      for (GlobalPos g : List.of(walk.a(), walk.b())) {
         for (GateLines.Line l : GateLines.get(server).through(g)) {
            if (l.lane() >= 0 && !out.contains(l)) {
               out.add(l);
            }
         }
      }
      out.sort(Comparator.comparingInt((GateLines.Line l) -> trainInLane(l) ? 0 : 1).thenComparingInt(GateLines.Line::lane));
      return out;
   }

   /** Through the side rift: into a train lane of the pair's gates, at the end of the gate the walkway's west end goes to when it has one. */
   private static void throughSide(MinecraftServer server, ServerLevel corridor, ServerPlayer player, WalkLanes.Lane walk) {
      List<GateLines.Line> lines = sideLines(server, walk);
      if (lines.isEmpty()) {
         long now = corridor.getGameTime();
         if (now - player.getPersistentData().getLong("riftwalk_side_told") > 60L) {
            player.getPersistentData().putLong("riftwalk_side_told", now);
            com.riftwalk.machine.TimeBubble.bar(player, net.minecraft.network.chat.Component.translatable("ui.riftwalk.gate.lane_side_none"));
         }
         return;
      }
      int pick = Math.floorMod(player.getPersistentData().getInt("riftwalk_lane_pick"), lines.size());
      player.getPersistentData().putInt("riftwalk_lane_pick", pick + 1);
      GateLines.Line line = lines.get(pick);
      boolean atA = line.a().equals(walk.a()) || line.a().equals(walk.b());
      BlockPos s = laneStart(line.lane());
      double x = atA ? s.getX() + 2.5 : s.getX() + line.length() - 3.5;
      player.teleportTo(corridor, x, LANE_Y, s.getZ() + 1.5, Set.of(), atA ? -90.0F : 90.0F, 0.0F);
      player.fallDistance = 0.0F;
      GlobalPos other = atA ? line.b() : line.a();
      com.riftwalk.machine.GateNetwork.Gate og = com.riftwalk.machine.GateNetwork.of(server).gate(other);
      int track = LaneBook.trackOf(line.lane());
      com.riftwalk.machine.TimeBubble.bar(player, net.minecraft.network.chat.Component.translatable("ui.riftwalk.gate.lane_in",
         og != null ? og.name() : "?", track > 0 ? track : line.lane() + 1));
      RiftWalkMod.LOGGER.info("Rift Walk: {} went through a walkway's side rift into train lane {}", player.getName().getString(), line.lane());
   }

   /** Start-up test: the walkway's side rift is there, and how many train lanes it leads to (-1: no rift). */
   static int testSide(ServerLevel level, RiftGateBlockEntity gate) {
      ServerLevel corridor = level.getServer().getLevel(CORRIDOR);
      WalkLanes.Lane lane = corridor == null ? null : walkway(level, corridor, gate);
      if (lane == null || !corridor.getBlockState(sidePos(lane.lane(), lane.length())).is(CreateCompat.CORRIDOR_MOUTH.get())) {
         return -1;
      }
      return sideLines(level.getServer(), lane).size();
   }

   /** Out in front of a gate (its console side), facing away from it. */
   private static void putOutAt(MinecraftServer server, ServerPlayer player, GlobalPos g) {
      ServerLevel l = server.getLevel(g.dimension());
      RiftGateBlockEntity gate = l == null ? null : RiftGateBlockEntity.loadedAt(l, g);
      if (gate == null && l != null) {
         l.getChunk(g.pos());
         gate = RiftGateBlockEntity.loadedAt(l, g);
      }
      if (gate == null) {
         ServerLevel ow = server.overworld();
         BlockPos sp = ow.getSharedSpawnPos();
         player.teleportTo(ow, sp.getX() + 0.5, ow.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, sp.getX(), sp.getZ()), sp.getZ() + 0.5, Set.of(),
            player.getYRot(), player.getXRot());
         return;
      }
      BlockPos stand = g.pos().offset(GateShape.turn(0, 1, 3, gate.gateFacing()));
      BlockPos look = GateShape.turn(0, 0, 1, gate.gateFacing());
      float yaw = (float)(Math.atan2(-look.getX(), look.getZ()) * 180.0 / Math.PI);
      player.teleportTo(l, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, Set.of(), yaw, 0.0F);
      player.fallDistance = 0.0F;
   }

   private static boolean trainInLane(GateLines.Line line) {
      int lane = line.lane();
      for (Train train : Create.RAILWAYS.trains.values()) {
         if (train.graph == null) {
            continue;
         }
         for (Carriage c : train.carriages) {
            Ends e = ends(train, c);
            if (e != null && (e.d1() == CORRIDOR && laneOf(BlockPos.containing(e.p1())) == lane || e.d2() == CORRIDOR && laneOf(BlockPos.containing(e.p2())) == lane)) {
               return true;
            }
         }
      }
      return false;
   }

   /** Mouths and threshold cells: the blocks Create is told are portals. */
   static boolean isPortalBlock(Block b) {
      return b == ModBlocks.RIFT_GATE_RAIL.get() || b == CreateCompat.CORRIDOR_MOUTH.get();
   }
}
