package com.riftwalk.machine;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * 0.3.7.7 (users: "inconsistent hitboxes", "almost every rail on every machine"): walkway plates and guardrails whose
 * shape is read off the machine's model, so what you bump into is what you see.
 *
 * The Rift Spire's three catwalks are drawn as octagons with a rail round the outside. Their blocks used to be a
 * stair-stepped guess: the rail you hit sat up to half a block from the rail you saw. tools/gen_rail_shapes.py now
 * writes, for every cell a plate or a top rail passes through, the boxes that match it
 * (riftwalk_shapes/rift_spire.json, one list per facing). A standing Spire registers them here by position, on the
 * server and on the client, and {@link RiftStructureBlock} asks here before it falls back to its own kind's shape.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class RailShapes {
   /** One cell, relative to the controller. {@code rail} cells sit a block above the plate they guard. */
   public record Cell(int dx, int dy, int dz, boolean rail, VoxelShape outline, VoxelShape collision) {
   }

   private static final Map<Direction, List<Cell>> SPIRE = new EnumMap<>(Direction.class);
   private static boolean loaded;
   private static final Object CLIENT = new Object();
   /** dimension (or CLIENT) -> block position -> {outline, collision} */
   private static final Map<Object, ConcurrentHashMap<Long, VoxelShape[]>> LIVE = new ConcurrentHashMap<>();

   private RailShapes() {
   }

   public static synchronized List<Cell> spire(Direction facing) {
      if (!loaded) {
         loaded = true;
         try (InputStream in = RailShapes.class.getResourceAsStream("/riftwalk_shapes/rift_spire.json")) {
            JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (Direction d : Direction.Plane.HORIZONTAL) {
               List<Cell> cells = new ArrayList<>();
               for (var e : o.getAsJsonArray(d.getName())) {
                  JsonArray c = e.getAsJsonArray();
                  cells.add(new Cell(c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt(), "rail".equals(c.get(3).getAsString()),
                     shape(c.get(4).getAsJsonArray()), shape(c.get(5).getAsJsonArray())));
               }
               SPIRE.put(d, List.copyOf(cells));
            }
         } catch (Exception ex) {
            com.riftwalk.RiftWalkMod.LOGGER.error("Rift Walk: could not read the Spire's rail shapes; its catwalks fall back to plain plates", ex);
            SPIRE.clear();
         }
      }
      return SPIRE.getOrDefault(facing, List.of());
   }

   private static VoxelShape shape(JsonArray boxes) {
      VoxelShape v = Shapes.empty();
      for (var e : boxes) {
         JsonArray b = e.getAsJsonArray();
         v = Shapes.or(v, Block.box(b.get(0).getAsDouble(), b.get(1).getAsDouble(), b.get(2).getAsDouble(), b.get(3).getAsDouble(), b.get(4).getAsDouble(), b.get(5).getAsDouble()));
      }
      return v.optimize();
   }

   private static Object key(Level l) {
      return l.isClientSide ? CLIENT : l.dimension();
   }

   /** A Spire has loaded or formed here: its catwalk cells take their shapes from the model. */
   public static void register(Level l, BlockPos ctrl, Direction facing) {
      ConcurrentHashMap<Long, VoxelShape[]> m = LIVE.computeIfAbsent(key(l), k -> new ConcurrentHashMap<>());
      for (Cell c : spire(facing)) {
         m.put(BlockPos.asLong(ctrl.getX() + c.dx(), ctrl.getY() + c.dy(), ctrl.getZ() + c.dz()), new VoxelShape[]{c.outline(), c.collision()});
      }
   }

   public static void unregister(Level l, BlockPos ctrl, Direction facing) {
      ConcurrentHashMap<Long, VoxelShape[]> m = LIVE.get(key(l));
      if (m != null) {
         for (Cell c : spire(facing)) {
            m.remove(BlockPos.asLong(ctrl.getX() + c.dx(), ctrl.getY() + c.dy(), ctrl.getZ() + c.dz()));
         }
      }
   }

   /** {outline, collision} for a structure block here, or null when its kind decides. */
   public static VoxelShape[] at(BlockGetter g, BlockPos p) {
      if (LIVE.isEmpty()) {
         return null;
      }
      long k = p.asLong();
      if (g instanceof Level l) {
         ConcurrentHashMap<Long, VoxelShape[]> m = LIVE.get(key(l));
         return m == null ? null : m.get(k);
      }
      for (ConcurrentHashMap<Long, VoxelShape[]> m : LIVE.values()) {      // a render or pathfinding region: no dimension to ask
         VoxelShape[] v = m.get(k);
         if (v != null) {
            return v;
         }
      }
      return null;
   }

   @SubscribeEvent
   public static void onUnload(LevelEvent.Unload e) {
      if (e.getLevel() instanceof Level l) {
         LIVE.remove(key(l));
      }
   }
}
