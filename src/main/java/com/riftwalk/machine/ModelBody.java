package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * 0.3.7.9 (owner, from his test videos: "You need to refine collision. I'm just walking through beams and things"): the
 * whole of a machine can be touched, not only its floors, rails and core.
 *
 * tools/gen_body_shapes.py reads each machine's model and writes, for every block cell that standing geometry passes
 * through, the boxes it fills there (riftwalk_shapes/&lt;model&gt;_body.txt, one list for each way the model is turned). A
 * formed machine stands an unseen block (riftwalk:rift_body) in each of those cells that is otherwise empty, and the
 * block takes its shape from here by position, on the server and on the client. Cells a machine already keeps a block
 * in (its floors, rails, desks, ladders, core) keep that block; its desks and full blocks take their shape from here too.
 * What must stay open (the room over a walkway, a gate's way through) is cut from the shapes when they are generated.
 *
 * A machine's block entity calls {@link #track} when it loads (both sides) and {@link #ensure} from its server tick.
 * Nothing is asked of it when it is taken apart: body blocks with no machine left to answer for them are cleared here.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class ModelBody {
   /** Where a machine's model stands: the block its origin is in, the model, and the angle its renderer turns it by about Y. */
   public record Spec(BlockPos origin, String model, int pose) {
      public Spec {
         pose = Math.floorMod(pose, 360);
      }
   }

   private record Cell(int dx, int dy, int dz, VoxelShape shape) {
   }

   private static final Map<String, Map<Integer, List<Cell>>> DATA = new ConcurrentHashMap<>();
   private static final Map<String, VoxelShape> INTERN = new ConcurrentHashMap<>();
   private static final Object CLIENT = new Object();

   /** One side of one level: the machines known there and the shapes they have given out. */
   private static final class Side {
      final Map<BlockEntity, Supplier<Spec>> machines = new WeakHashMap<>();
      final Map<BlockEntity, Spec> given = new WeakHashMap<>();
      final ConcurrentHashMap<Long, VoxelShape> shapes = new ConcurrentHashMap<>();
      final Map<BlockEntity, Spec> placed = new WeakHashMap<>();
      final Map<Spec, net.minecraft.world.level.levelgen.structure.BoundingBox> bounds = new ConcurrentHashMap<>();
      final Map<BlockEntity, Long> placedAt = new WeakHashMap<>();
      final Set<Long> orphans = ConcurrentHashMap.newKeySet();
      volatile long refreshed;
   }

   private static final Map<Object, Side> SIDES = new ConcurrentHashMap<>();

   private ModelBody() {
   }

   private static Side side(Level l) {
      return SIDES.computeIfAbsent(l.isClientSide ? CLIENT : l.dimension(), k -> new Side());
   }

   private static List<Cell> cells(String model, int pose) {
      return DATA.computeIfAbsent(model, ModelBody::read).getOrDefault(pose, List.of());
   }

   private static Map<Integer, List<Cell>> read(String model) {
      Map<Integer, List<Cell>> out = new HashMap<>();
      try (InputStream in = ModelBody.class.getResourceAsStream("/riftwalk_shapes/" + model + "_body.txt")) {
         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
         List<Cell> cur = null;
         for (String line = r.readLine(); line != null; line = r.readLine()) {
            if (line.startsWith("#")) {
               cur = new ArrayList<>();
               out.put(Integer.parseInt(line.substring(1).trim()), cur);
            } else if (!line.isEmpty() && cur != null) {
               int a = line.indexOf(' '), b = line.indexOf(' ', a + 1), c = line.indexOf(' ', b + 1);
               cur.add(new Cell(Integer.parseInt(line.substring(0, a)), Integer.parseInt(line.substring(a + 1, b)), Integer.parseInt(line.substring(b + 1, c)),
                  INTERN.computeIfAbsent(line.substring(c + 1), ModelBody::shape)));
            }
         }
      } catch (Exception ex) {
         com.riftwalk.RiftWalkMod.LOGGER.error("Rift Walk: could not read the body shapes of {}; that machine keeps only its floors and rails", model, ex);
         out.clear();
      }
      return out;
   }

   private static VoxelShape shape(String boxes) {
      VoxelShape v = Shapes.empty();
      for (String b : boxes.split(" ")) {
         v = Shapes.or(v, Block.box((b.charAt(0) - '0') * 2.0, (b.charAt(1) - '0') * 2.0, (b.charAt(2) - '0') * 2.0, (b.charAt(3) - '0') * 2.0, (b.charAt(4) - '0') * 2.0,
            (b.charAt(5) - '0') * 2.0));
      }
      return v.optimize();
   }

   /** A machine's block entity has loaded (either side): where its model stands is asked for when a shape is wanted. Null from the supplier: not formed. */
   public static void track(BlockEntity be, Supplier<Spec> spec) {
      if (be.getLevel() != null) {
         Side s = side(be.getLevel());
         synchronized (s) {
            s.machines.put(be, spec);
            s.refreshed = 0L;
         }
      }
   }

   private static void refresh(Side s) {
      synchronized (s) {
         s.refreshed = System.nanoTime();
         for (Map.Entry<BlockEntity, Supplier<Spec>> e : new ArrayList<>(s.machines.entrySet())) {
            BlockEntity be = e.getKey();
            if (be == null || be.isRemoved()) {
               continue;
            }
            Spec now;
            try {
               now = e.getValue().get();
            } catch (RuntimeException ex) {
               now = null;
            }
            Spec was = s.given.get(be);
            if (now == null ? was != null : !now.equals(was)) {
               if (was != null) {
                  take(s, was);
                  s.given.remove(be);
               }
               if (now != null) {
                  give(s, now);
                  s.given.put(be, now);
               }
            }
         }
      }
   }

   private static void give(Side s, Spec spec) {
      BlockPos o = spec.origin();
      int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
      for (Cell c : cells(spec.model(), spec.pose())) {
         s.shapes.put(BlockPos.asLong(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz()), c.shape());
         x0 = Math.min(x0, c.dx()); y0 = Math.min(y0, c.dy()); z0 = Math.min(z0, c.dz());
         x1 = Math.max(x1, c.dx()); y1 = Math.max(y1, c.dy()); z1 = Math.max(z1, c.dz());
      }
      if (x0 <= x1) {
         s.bounds.put(spec, new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX() + x0, o.getY() + y0, o.getZ() + z0, o.getX() + x1, o.getY() + y1, o.getZ() + z1));
      }
   }

   private static void take(Side s, Spec spec) {
      BlockPos o = spec.origin();
      for (Cell c : cells(spec.model(), spec.pose())) {
         s.shapes.remove(BlockPos.asLong(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz()));
      }
      s.bounds.remove(spec);
   }

   /**
    * 0.3.7.10 (owner: "Random invisible block"): for a full block a machine stands for itself (kind SOLID). Where the
    * model draws something in the cell, that shape. Where it draws nothing and the cell is open to the air on some
    * side, nothing at all: there is nothing there to touch. Otherwise (no model answers, or the cell is buried inside
    * the machine) null: the block stays the full block it was.
    */
   @javax.annotation.Nullable
   public static VoxelShape solid(BlockGetter g, BlockPos p) {
      VoxelShape v = peek(g, p);
      if (v != null) {
         return v;
      }
      boolean inside = false;
      for (Side s : SIDES.values()) {
         if (g instanceof Level l && s != side(l)) {
            continue;
         }
         for (net.minecraft.world.level.levelgen.structure.BoundingBox b : s.bounds.values()) {
            if (b.isInside(p)) {
               inside = true;
               break;
            }
         }
      }
      if (!inside) {
         return null;
      }
      // 0.3.7.16 (CurseForge issue 3: "Many parts of the chrono loom still have incorrect hitboxes"): nothing drawn,
      // nothing to touch, wherever the cell is. A cell with other machine cells on every side used to stay a full
      // unseen block (the Loom's mast between its rings)
      return Shapes.empty();
   }

   /** Air, or a body block: a cell a machine may put something of its own in (a light, a rail). */
   public static boolean air(BlockState st) {
      return st.isAir() || isBody(st);
   }

   /**
    * 0.3.7.9 (the hitbox pass on desks): what a machine's model fills of the cell here, for a block the machine keeps
    * there itself (a desk, a panel, a pedestal), or null when no model answers for the cell or it draws nothing in it.
    * Such a block takes this shape in place of the plain box it used to have.
    */
   @javax.annotation.Nullable
   public static VoxelShape peek(BlockGetter g, BlockPos p) {
      long k = p.asLong();
      VoxelShape v = null;
      if (g instanceof Level l) {
         Side s = side(l);
         v = s.shapes.get(k);
         if (v == null && System.nanoTime() - s.refreshed > 250_000_000L) {
            refresh(s);
            v = s.shapes.get(k);
         }
      } else {
         for (Side s : SIDES.values()) {
            v = s.shapes.get(k);
            if (v != null) {
               break;
            }
         }
      }
      return v == null || v.isEmpty() ? null : v;
   }

   /** The model name for a machine whose model is drawn differently when the console add-ons stand its consoles. */
   public static String variant(String model) {
      return com.riftwalk.compat.AddonControls.cc() ? model + "_addon" : model;
   }

   /** The shape of a BODY block here; nothing (it can be walked through) when no machine answers for it. */
   public static VoxelShape at(BlockGetter g, BlockPos p) {
      long k = p.asLong();
      if (g instanceof Level l) {
         Side s = side(l);
         VoxelShape v = s.shapes.get(k);
         if (v == null && System.nanoTime() - s.refreshed > 250_000_000L) {
            refresh(s);
            v = s.shapes.get(k);
         }
         if (v == null && !l.isClientSide) {
            s.orphans.add(k);
         }
         return v == null ? Shapes.empty() : v;
      }
      for (Side s : SIDES.values()) {              // a render or pathfinding region: no level to ask
         VoxelShape v = s.shapes.get(k);
         if (v != null) {
            return v;
         }
      }
      return Shapes.empty();
   }

   private static BlockState body() {
      return ModBlocks.RIFT_BODY.get().defaultBlockState();
   }

   private static boolean isBody(BlockState st) {
      return st.is(ModBlocks.RIFT_BODY.get());
   }

   /**
    * From a machine's server tick. Formed: its BODY blocks are stood when it forms or loads (cells the machine
    * or the world already uses are left alone; {@code skip} takes offsets from the origin that must stay open). No
    * longer formed: they are taken away.
    */
   public static void ensure(BlockEntity be, Spec spec, Predicate<BlockPos> skip) {
      if (!(be.getLevel() instanceof ServerLevel l)) {
         return;
      }
      Side s = side(l);
      Spec had = s.placed.get(be);
      long now = l.getGameTime();
      // stood again every half minute: cells whose chunk was not loaded the first time, or that something has since left
      if (spec == null ? had == null : spec.equals(had) && now - s.placedAt.getOrDefault(be, 0L) < 600L) {
         return;
      }
      s.placedAt.put(be, now);
      if (had != null && !had.equals(spec)) {
         if (spec != null && spec.origin().equals(had.origin())) {
            // the same machine drawn another way (a gate powered up): only the cells the new shape does not use go
            java.util.Set<Long> keep = new java.util.HashSet<>();
            for (Cell c : cells(spec.model(), spec.pose())) {
               keep.add(BlockPos.asLong(c.dx(), c.dy(), c.dz()));
            }
            BlockPos ho = had.origin();
            BlockPos.MutableBlockPos hm = new BlockPos.MutableBlockPos();
            for (Cell c : cells(had.model(), had.pose())) {
               if (!keep.contains(BlockPos.asLong(c.dx(), c.dy(), c.dz())) && l.isLoaded(hm.set(ho.getX() + c.dx(), ho.getY() + c.dy(), ho.getZ() + c.dz()))
                  && isBody(l.getBlockState(hm))) {
                  l.setBlock(hm, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
               }
            }
            synchronized (s) {
               take(s, had);
               s.given.remove(be);
            }
         } else {
            clear(l, had);
         }
         s.placed.remove(be);
      }
      if (spec != null) {
         synchronized (s) {
            give(s, spec);
            s.given.put(be, spec);
            s.machines.putIfAbsent(be, () -> null);
         }
         BlockPos o = spec.origin();
         BlockState body = body();
         BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(), off = new BlockPos.MutableBlockPos();
         int n = 0;
         for (Cell c : cells(spec.model(), spec.pose())) {
            m.set(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz());
            if (!l.isLoaded(m) || !l.getBlockState(m).isAir() || skip != null && skip.test(off.set(c.dx(), c.dy(), c.dz()))) {
               continue;
            }
            l.setBlock(m, body, 18);
            n++;
         }
         s.placed.put(be, spec);
         if (n > 0) {
            com.riftwalk.RiftWalkMod.LOGGER.debug("Rift Walk: {} body cells stood for {} at {}", n, spec.model(), o);
         }
      }
   }

   private static void clear(ServerLevel l, Spec spec) {
      Side s = side(l);
      BlockPos o = spec.origin();
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      for (Cell c : cells(spec.model(), spec.pose())) {
         m.set(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz());
         s.shapes.remove(m.asLong());
         if (l.isLoaded(m) && isBody(l.getBlockState(m))) {
            l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
         }
      }
      s.bounds.remove(spec);
      synchronized (s) {
         s.given.values().removeIf(spec::equals);
         s.refreshed = 0L;
      }
   }

   /**
    * /riftwalk body fits x y z (development and the start-up test): can a player stand in this cell? True if a box
    * 0.6 wide and 1.8 tall, set anywhere on a 3 x 3 grid in the cell and with its feet up to a block above the cell's
    * floor, touches nothing.
    */
   public static boolean fits(ServerLevel l, BlockPos p) {
      for (double fy = 0.0; fy <= 1.0; fy += 0.125) {
         for (double fx = 0.3; fx <= 0.7; fx += 0.2) {
            for (double fz = 0.3; fz <= 0.7; fz += 0.2) {
               double x = p.getX() + fx, y = p.getY() + fy + 0.001, z = p.getZ() + fz;
               if (l.noCollision(new net.minecraft.world.phys.AABB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3))) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   /**
    * /riftwalk body: every formed machine within 96 blocks, one line each: its model and turn, how many cells its body
    * has, how many hold a body block, how many of those can be touched, and, for each of the four turns, how many of that turn's cells the machine's own
    * blocks already fill (the turn in use should fill the most: the body lies where the machine's floors are).
    */
   public static List<String> report(ServerLevel l, BlockPos near) {
      Side s = side(l);
      List<String> out = new ArrayList<>();
      List<BlockEntity> all;
      synchronized (s) {
         all = new ArrayList<>(s.machines.keySet());
      }
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      all.removeIf(be -> be == null);
      all.sort(java.util.Comparator.comparingInt(be -> be.getBlockPos().distManhattan(near)));      // the nearest first
      for (BlockEntity be : all) {
         Spec spec = be == null || be.isRemoved() ? null : s.placed.get(be);
         if (spec == null || be.getBlockPos().distManhattan(near) > 96) {
            continue;
         }
         BlockPos o = spec.origin();
         int solid = 0;
         for (Cell c : cells(spec.model(), spec.pose())) {
            BlockState st = l.getBlockState(m.set(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz()));
            if (isBody(st) && !st.getCollisionShape(l, m).isEmpty()) {
               solid++;      // a body block that can be touched: its shape was found by where it stands
            }
         }
         StringBuilder sb = new StringBuilder(spec.model() + " pose=" + spec.pose() + " cells=" + cells(spec.model(), spec.pose()).size() + " body=" + count(l, spec)
            + " solid=" + solid + " own=");
         for (int pose = 0; pose < 360; pose += 90) {
            int own = 0;
            for (Cell c : cells(spec.model(), pose)) {
               BlockState st = l.getBlockState(m.set(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz()));
               if (!st.isAir() && !isBody(st)) {
                  own++;
               }
            }
            sb.append(pose).append(':').append(own).append(pose < 270 ? "," : "");
         }
         out.add(sb.toString());
      }
      return out;
   }

   /**
    * /riftwalk body dump (development): for every formed machine within 96 blocks, every block that is not air in the
    * box its model fills (and two cells round it), as offsets from the model's origin, written to
    * riftwalk-dump/&lt;model&gt;@&lt;x&gt;_&lt;y&gt;_&lt;z&gt;.json in the server's folder. tools/gen_body_shapes.py reads these (copied to
    * tools/walkcells) to know where a machine's own floors, steps and ladders are.
    */
   public static int dump(ServerLevel l, BlockPos near) {
      Side s = side(l);
      List<BlockEntity> all;
      synchronized (s) {
         all = new ArrayList<>(s.machines.keySet());
      }
      int n = 0;
      for (BlockEntity be : all) {
         Spec spec = be == null || be.isRemoved() ? null : s.placed.get(be);
         if (spec == null || be.getBlockPos().distManhattan(near) > 96) {
            continue;
         }
         int x0 = 999, y0 = 999, z0 = 999, x1 = -999, y1 = -999, z1 = -999;
         for (Cell c : cells(spec.model(), spec.pose())) {
            x0 = Math.min(x0, c.dx()); y0 = Math.min(y0, c.dy()); z0 = Math.min(z0, c.dz());
            x1 = Math.max(x1, c.dx()); y1 = Math.max(y1, c.dy()); z1 = Math.max(z1, c.dz());
         }
         StringBuilder sb = new StringBuilder("{\"model\":\"" + spec.model() + "\",\"pose\":" + spec.pose() + ",\"blocks\":[");
         BlockPos o = spec.origin();
         BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
         boolean first = true;
         for (int x = x0 - 2; x <= x1 + 2; x++) {
            for (int y = y0 - 2; y <= y1 + 2; y++) {
               for (int z = z0 - 2; z <= z1 + 2; z++) {
                  BlockState st = l.getBlockState(m.set(o.getX() + x, o.getY() + y, o.getZ() + z));
                  if (st.isAir()) {
                     continue;
                  }
                  String props = st.toString();
                  int b = props.indexOf('[');
                  sb.append(first ? "" : ",").append("[").append(x).append(",").append(y).append(",").append(z).append(",\"")
                     .append(BuiltInRegistries.BLOCK.getKey(st.getBlock())).append("\",\"").append(b < 0 ? "" : props.substring(b)).append("\"]");
                  first = false;
               }
            }
         }
         sb.append("]}");
         try {
            java.nio.file.Path dir = java.nio.file.Path.of("riftwalk-dump");
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.writeString(dir.resolve(spec.model() + "@" + o.getX() + "_" + o.getY() + "_" + o.getZ() + ".json"), sb.toString());
            n++;
         } catch (java.io.IOException ex) {
            com.riftwalk.RiftWalkMod.LOGGER.error("Rift Walk: could not write a body dump", ex);
         }
      }
      return n;
   }

   /** The formed machine nearest a place, within reach blocks (its controller), or null. */
   public static BlockEntity nearest(ServerLevel l, BlockPos near, int reach) {
      Side s = side(l);
      BlockEntity best = null;
      double bd = (double)reach * reach;
      synchronized (s) {
         for (BlockEntity be : s.machines.keySet()) {
            if (be != null && !be.isRemoved() && s.placed.get(be) != null && be.getBlockPos().distSqr(near) <= bd) {
               bd = be.getBlockPos().distSqr(near);
               best = be;
            }
         }
      }
      return best;
   }

   /** Start-up test: how many BODY blocks a spec's cells hold in the world now. */
   public static int count(ServerLevel l, Spec spec) {
      int n = 0;
      BlockPos o = spec.origin();
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      for (Cell c : cells(spec.model(), spec.pose())) {
         if (isBody(l.getBlockState(m.set(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz())))) {
            n++;
         }
      }
      return n;
   }

   /**
    * BODY blocks nobody answers for (their machine was taken apart or broken): cleared a few hundred a tick, spreading
    * to their neighbours, once every machine that could own them is known to be gone (the chunks round them are loaded
    * and no machine there claims the cell).
    */
   @SubscribeEvent
   public static void onLevelTick(LevelTickEvent.Post e) {
      if (!(e.getLevel() instanceof ServerLevel l)) {
         return;
      }
      Side s = SIDES.get(l.dimension());
      if (s == null) {
         return;
      }
      if (l.getGameTime() % 20L == 7L) {
         gone(l, s);
      }
      if (s.orphans.isEmpty()) {
         return;
      }
      refresh(s);
      int budget = 512;
      BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
      for (Long k : new ArrayList<>(s.orphans)) {
         s.orphans.remove(k);
         m.set(k);
         if (s.shapes.containsKey(k) || !l.isLoaded(m) || !isBody(l.getBlockState(m)) || !alone(l, s, m)) {
            continue;
         }
         l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
         BlockPos at = m.immutable();
         for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            BlockPos n = at.relative(d);
            if (l.isLoaded(n) && isBody(l.getBlockState(n)) && !s.shapes.containsKey(n.asLong())) {
               s.orphans.add(n.asLong());
            }
         }
         if (--budget <= 0) {
            break;
         }
      }
   }

   /**
    * Machines whose block entity is gone. Its shapes are forgotten either way; if its chunk is still loaded the machine
    * itself was broken or replaced (not merely unloaded), and its body blocks are taken away with it.
    */
   private static void gone(ServerLevel l, Side s) {
      List<Map.Entry<BlockEntity, Spec>> dead = new ArrayList<>();
      synchronized (s) {
         for (Map.Entry<BlockEntity, Spec> e : s.given.entrySet()) {
            if (e.getKey() != null && e.getKey().isRemoved()) {
               dead.add(Map.entry(e.getKey(), e.getValue()));
            }
         }
         for (Map.Entry<BlockEntity, Spec> e : dead) {
            s.given.remove(e.getKey());
            s.machines.remove(e.getKey());
            s.placed.remove(e.getKey());
            s.placedAt.remove(e.getKey());
         }
      }
      for (Map.Entry<BlockEntity, Spec> e : dead) {
         BlockPos at = e.getKey().getBlockPos();
         if (l.isLoaded(at) && l.getBlockEntity(at) != e.getKey()) {
            clear(l, e.getValue());
         } else {
            BlockPos o = e.getValue().origin();
            for (Cell c : cells(e.getValue().model(), e.getValue().pose())) {
               s.shapes.remove(BlockPos.asLong(o.getX() + c.dx(), o.getY() + c.dy(), o.getZ() + c.dz()));
            }
         }
      }
      if (!dead.isEmpty()) {
         s.refreshed = 0L;      // a neighbour whose cells overlapped gives its shapes again
         synchronized (s) {
            s.given.clear();
         }
      }
   }

   /** No machine that could own this cell is waiting to load: every chunk within two of it is loaded, and no known machine is near. */
   private static boolean alone(ServerLevel l, Side s, BlockPos p) {
      int cx = p.getX() >> 4, cz = p.getZ() >> 4;
      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            if (!l.hasChunk(cx + dx, cz + dz)) {
               return false;
            }
         }
      }
      synchronized (s) {
         for (BlockEntity be : s.machines.keySet()) {
            if (be != null && !be.isRemoved() && Math.abs(be.getBlockPos().getX() - p.getX()) <= 40 && Math.abs(be.getBlockPos().getZ() - p.getZ()) <= 40
               && s.placed.get(be) == null && s.given.get(be) == null) {
               return false;      // a machine stands here that has not said yet whether it is formed
            }
         }
      }
      return true;
   }

   @SubscribeEvent
   public static void onUnload(LevelEvent.Unload e) {
      if (e.getLevel() instanceof Level l) {
         SIDES.remove(l.isClientSide ? CLIENT : l.dimension());
      }
   }
}
