package com.riftwalk.compat.lac;

import com.mouba.create_lac.block.BoardTextHolder;
import com.riftwalk.machine.GateShape;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

/**
 * 2.167: Lights & Controls on the Rift Gate. A lit board on the ring over the opening, front and back, names the gate
 * and where it leads (its bulb lights while the way is open), and a caged light stands on each buttress: amber while
 * linked, green while open. Only with Lights & Controls; the gate puts them up and takes them down itself.
 * (Only loaded when Lights & Controls is: it uses its board text directly.)
 */
public final class GateSigns {
   public static final ResourceLocation LIT_BOARD = ResourceLocation.fromNamespaceAndPath("create_lac", "lit_board");
   private static final Map<String, String> SHOWN = new ConcurrentHashMap<>();

   private GateSigns() {
   }

   /** Does the gate's model fill a good part of this cell (a third or more)? Trim that only crosses a corner of it does not count. */
   private static boolean drawn(ServerLevel level, BlockPos at) {
      net.minecraft.world.phys.shapes.VoxelShape v = com.riftwalk.machine.ModelBody.peek(level, at);
      if (v == null) {
         return false;
      }
      double vol = 0.0;
      for (net.minecraft.world.phys.AABB b : v.toAabbs()) {
         vol += b.getXsize() * b.getYsize() * b.getZsize();
      }
      return vol >= 0.34;
   }

   /** Where the boards go: the lowest cell over the opening, front (+1) and back (-1), with the ring solid behind it. */
   public static List<BlockPos> boardCells(ServerLevel level, BlockPos gate, Direction facing, GateShape shape) {
      List<BlockPos> out = new ArrayList<>();
      for (int side : new int[]{1, -1}) {
         // the first free cell out from the ring's face, on the lowest row over the opening that has one
         search:
         for (int y = (int)Math.ceil(shape.openHeight()) + 1; y <= shape.height; y++) {
            for (int k = 1; k <= shape.halfDeep; k++) {
               BlockPos behind = gate.offset(GateShape.turn(0, y, side * (k - 1), facing));
               BlockPos at = gate.offset(GateShape.turn(0, y, side * k, facing));
               BlockState here = level.getBlockState(at);
               // 0.3.7.10 (owner: the sign "is halfway embedded in the supersized gate"): a cell the gate's model is drawn in
               // counts as the gate, whether or not a structure block stands there, so the board goes on the drawn face
               boolean drawnHere = drawn(level, at);
               if (here.is(ModBlocks.RIFT_STRUCTURE.get()) || drawnHere) {
                  continue;
               }
               if ((level.getBlockState(behind).is(ModBlocks.RIFT_STRUCTURE.get()) || drawn(level, behind))
                  && (here.canBeReplaced() || LightsControls.is(here, LIT_BOARD))) {
                  out.add(at);
                  break search;
               }
               break;
            }
         }
      }
      return out;
   }

   /** Where the lights go: on top of each buttress (the end cells of the body along the plane). */
   public static List<BlockPos> lightCells(ServerLevel level, BlockPos gate, Direction facing, GateShape shape) {
      List<BlockPos> out = new ArrayList<>();
      for (int sign : new int[]{-1, 1}) {
         // the outermost column of the body on the plane, and the top of it there
         BlockPos found = null;
         for (int a = shape.halfAlong; a > 0 && found == null; a--) {
            int top = -1;
            for (int y = 1; y <= shape.height; y++) {
               if (shape.solid(new BlockPos(sign * a, y, 0))) {
                  top = y;
               }
            }
            if (top > 0) {
               found = gate.offset(GateShape.turn(sign * a, top + 1, 0, facing));
            }
         }
         out.add(found);
      }
      return out;
   }

   /** Put up (or keep) the boards and lights, and write the boards' three lines. */
   public static void tend(ServerLevel level, BlockPos gate, Direction facing, GateShape shape, String l1, String l2, String l3) {
      if (!LightsControls.active()) {
         return;
      }
      List<BlockPos> boards = boardCells(level, gate, facing, shape);
      for (int i = 0; i < boards.size(); i++) {
         BlockPos at = boards.get(i);
         Direction out = GateShape.local(at.subtract(gate), facing)[2] > 0 ? facing : facing.getOpposite();
         if (LightsControls.place(level, at, LIT_BOARD, AttachFace.WALL, out, gate, "gate", RiftChannels.GATE_PASS)) {
            write(level, at, l1, l2, l3);
         }
      }
      List<BlockPos> lights = lightCells(level, gate, facing, shape);
      String[] colours = {"orange", "lime"};
      for (int i = 0; i < lights.size(); i++) {
         BlockPos at = lights.get(i);
         if (at != null && level.getBlockState(at.below()).is(ModBlocks.RIFT_STRUCTURE.get())) {
            LightsControls.placeLamp(level, at, LightsControls.lamp(colours[i]), Direction.UP, gate, "gate", i == 0 ? RiftChannels.GATE_LINKED : RiftChannels.GATE_PASS);
         }
      }
   }

   private static void write(ServerLevel level, BlockPos at, String... lines) {
      String key = level.dimension().location() + "@" + at.asLong();
      String all = String.join("\n", lines);
      if (all.equals(SHOWN.get(key))) {
         return;
      }
      BlockEntity be = level.getBlockEntity(at);
      if (be instanceof BoardTextHolder holder) {
         for (int i = 0; i < 3; i++) {
            holder.setLine(i, i < lines.length ? lines[i] : "");
         }
         holder.setGlowing(true);
         be.setChanged();
         level.sendBlockUpdated(at, be.getBlockState(), be.getBlockState(), 3);
         SHOWN.put(key, all);
      }
   }

   /** Take them all down (the gate came apart). */
   public static void clear(ServerLevel level, BlockPos gate, Direction facing, GateShape shape) {
      for (int side = -shape.halfDeep; side <= shape.halfDeep; side++) {
         for (int y = 1; y <= shape.height; y++) {
            BlockPos at = gate.offset(GateShape.turn(0, y, side, facing));
            if (LightsControls.is(level.getBlockState(at), LIT_BOARD)) {
               level.removeBlock(at, false);
               SHOWN.remove(level.dimension().location() + "@" + at.asLong());
            }
         }
      }
      for (int a = -shape.halfAlong; a <= shape.halfAlong; a++) {
         for (int y = 1; y <= shape.height + 1; y++) {
            BlockPos at = gate.offset(GateShape.turn(a, y, 0, facing));
            if (LightsControls.isControl(level.getBlockState(at))) {
               level.removeBlock(at, false);
            }
         }
      }
   }
}
