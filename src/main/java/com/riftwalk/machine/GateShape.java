package com.riftwalk.machine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * 2.161: the Rift Gate's shape, in the gate's own cells (a, y, d): a along the plane (to the right of somebody
 * looking at the front face), y up from the controller (which is in the floor, at y = 0: the deck is y = 1), d out of
 * the front face. turn() puts a cell into the world for a facing; the model is authored the same way round
 * (+x = a, +z = d), so a gate that faces south stands in the world exactly as the model was made.
 *
 * The cells are written from docs/references/rift_gate.md section 5 and checked against the model's boxes
 * (docs/rift_gate_build_notes.md says how): solid parts solid, the opening open.
 */
public final class GateShape {
   /**
    * 2.166 (owner: a supersized gate that pairs with supersized and small gates): two sizes. SMALL is the gate as it
    * was; LARGE is the same gate 13/7 the size (an opening 13 wide and 13 high on a 27 x 13 platform, 26 high), its
    * desk at its own size at the platform's front left corner, its solid cells from the scaled model (GateShapeLarge).
    */
   // SMALL and LARGE are made at the end of the class, after the small gate's tables they are built from
   /** The small gate's platform: 15 along the plane, 7 deep, the controller its centre block. The space over it: 14 high. */
   private static final int S_HALF_ALONG = 7, S_HALF_DEEP = 3, S_HEIGHT = 14;
   /** The small opening, row by row up from the sill: how many cells each side of the centre column are open (7, 7, 7, 7, 7, 5, 3 wide: 43 cells). */
   private static final int[] OPEN_HALF = {3, 3, 3, 3, 3, 2, 1};

   public final boolean large;
   /** How much larger than the model as authored it is drawn (1 or 13/7). */
   public final float scale;
   public final int halfAlong, halfDeep, height;
   /** The opening, row by row up from the sill: how many cells each side of the centre column are open. */
   public final int[] openHalf;
   private final List<BlockPos> bodyCells, deskCells, openCells;
   private final Set<BlockPos> solidSet = new HashSet<>(), openSet = new HashSet<>();

   private GateShape(boolean large) {
      this.large = large;
      this.scale = large ? 13.0F / 7.0F : 1.0F;
      this.halfAlong = large ? 13 : S_HALF_ALONG;
      this.halfDeep = large ? 6 : S_HALF_DEEP;
      this.height = large ? 26 : S_HEIGHT;
      this.openHalf = large ? GateShapeLarge.OPEN_HALF : OPEN_HALF;
      List<BlockPos> o = new ArrayList<>();
      for (int row = 0; row < this.openHalf.length; row++) {
         for (int a = -this.openHalf[row]; a <= this.openHalf[row]; a++) {
            o.add(new BlockPos(a, 1 + row, 0));
         }
      }
      this.openCells = List.copyOf(o);
      if (large) {
         List<BlockPos> b = new ArrayList<>();
         for (int[] c : GateShapeLarge.BODY) {
            b.add(new BlockPos(c[0], c[1], c[2]));
         }
         this.bodyCells = List.copyOf(b);
      } else {
         this.bodyCells = List.copyOf(smallBody());
      }
      int dx = this.halfAlong;
      this.deskCells = List.of(new BlockPos(-dx, 1, this.halfDeep), new BlockPos(-dx + 1, 1, this.halfDeep), new BlockPos(-dx + 2, 1, this.halfDeep));
      this.solidSet.addAll(this.bodyCells);
      this.solidSet.addAll(this.deskCells);
      this.openSet.addAll(this.openCells);
   }

   public static GateShape of(boolean large) {
      return large ? LARGE : SMALL;
   }

   /** The middle of the opening, above the sill (3.5 small). */
   public float midHeight() {
      return 3.5F * this.scale;
   }

   /** Half the opening's width at its widest (3.5 small). */
   public float openHalfWidth() {
      return 3.5F * this.scale;
   }

   /** The opening's height (7 small). */
   public float openHeight() {
      return 7.0F * this.scale;
   }
   /**
    * The fixed ring's outer edge, row by row up from the sill: an octagon 11 wide whose top is two rows above the
    * opening's. (The eighth row is 9 wide, not 7: the index ring and the yoke arms fill the cells beside the chamfer.)
    */
   private static final int[] RING_HALF = {5, 5, 5, 5, 5, 5, 4, 4, 2};
   /**
    * Cells the model fills that the three plain shapes miss, each one mirrored left and right and front and back
    * ({a, y, d}): the caps the buttresses grip the ring's shoulders with, the crown housing's hood, the boom posts
    * (2.161: the barriers' kerb blocks), the trunnions at the ring's widest point. 2.163 (the rebuilt model, 3,834
    * boxes, tools/gate_cells.py): the outer ring's cast segments at its shoulders (5, 7) and over the chamfer
    * (5, 9) and (3, 9), and the crown housing's hood the whole depth of the ring (2, 10, 1).
    */
   private static final int[][] EXTRA = {{5, 8, 0}, {2, 10, 0}, {4, 1, 2}, {5, 4, 2}, {5, 7, 0}, {5, 7, 1}, {5, 9, 0}, {5, 9, 1}, {3, 9, 0}, {3, 9, 1}, {2, 10, 1}};
   /** 2.163: cells mirrored left and right only ({a, y, d}): the rebuilt model's back corner plinths (nothing stands at the front corners: the desk is at one of them). */
   private static final int[][] EXTRA_LR = {{5, 1, -3}};


   public static BlockPos turn(int a, int y, int d, Direction facing) {
      return switch (facing) {
         case WEST -> new BlockPos(-d, y, a);
         case NORTH -> new BlockPos(-a, y, -d);
         case EAST -> new BlockPos(d, y, -a);
         default -> new BlockPos(a, y, d);
      };
   }

   /** A world offset from the controller back into the gate's own cells: {a, y, d}. */
   public static int[] local(BlockPos off, Direction facing) {
      return switch (facing) {
         case WEST -> new int[]{off.getZ(), off.getY(), -off.getX()};
         case NORTH -> new int[]{-off.getX(), off.getY(), -off.getZ()};
         case EAST -> new int[]{-off.getZ(), off.getY(), off.getX()};
         default -> new int[]{off.getX(), off.getY(), off.getZ()};
      };
   }

   public boolean inOpening(int a, int row) {
      return row >= 0 && row < this.openHalf.length && Math.abs(a) <= this.openHalf[row];
   }

   private static boolean inSmallOpening(int a, int row) {
      return row >= 0 && row < OPEN_HALF.length && Math.abs(a) <= OPEN_HALF[row];
   }

   /** The opening's cells (one block thick, in the plane), bottom row first. */
   public List<BlockPos> opening() {
      return this.openCells;
   }

   /** The unseen solid cells of the body. */
   public List<BlockPos> body() {
      return this.bodyCells;
   }

   /** The small gate's body: the fixed ring, the two buttresses and the crown housing. */
   private static List<BlockPos> smallBody() {
      List<BlockPos> out = new ArrayList<>();
      // the ring: 3 deep, 2 thick round the opening. Its lowest part is sunk in the plinth, under the deck
      for (int d = -1; d <= 1; d++) {
         for (int row = 0; row < RING_HALF.length; row++) {
            for (int a = -RING_HALF[row]; a <= RING_HALF[row]; a++) {
               if (!inSmallOpening(a, row)) {
                  out.add(new BlockPos(a, 1 + row, d));
               }
            }
         }
      }
      // the buttresses: 2 wide, 5 deep, 8 high, one each side, gripping the ring at its widest
      for (int side = -1; side <= 1; side += 2) {
         for (int a = 6; a <= 7; a++) {
            for (int d = -2; d <= 2; d++) {
               for (int y = 1; y <= 8; y++) {
                  out.add(new BlockPos(side * a, y, d));
               }
            }
         }
      }
      // the crown housing on top of the ring: 3 wide, 2 high
      for (int a = -1; a <= 1; a++) {
         for (int d = -1; d <= 1; d++) {
            out.add(new BlockPos(a, 10, d));
            out.add(new BlockPos(a, 11, d));
         }
      }
      for (int[] e : EXTRA) {
         for (int sa = -1; sa <= 1; sa += 2) {
            for (int sd = -1; sd <= 1; sd += 2) {
               BlockPos cell = new BlockPos(sa * e[0], e[1], sd * e[2]);
               if (!out.contains(cell)) {
                  out.add(cell);
               }
            }
         }
      }
      for (int[] e : EXTRA_LR) {
         for (int sa = -1; sa <= 1; sa += 2) {
            BlockPos cell = new BlockPos(sa * e[0], e[1], e[2]);
            if (!out.contains(cell)) {
               out.add(cell);
            }
         }
      }
      return out;
   }

   /**
    * The desk: three cells on the deck in the front row, at the end to the operator's left as he faces the gate's
    * front (clear of the way through). The consoles stand on the two outer ones, a block off the floor.
    */
   public List<BlockPos> desk() {
      return this.deskCells;
   }

   /** Where console 0 (CONTROL, left) and 1 (ROUTE, right) stand. */
   public BlockPos console(int which) {
      // 2.165: a third console, TRAINS, in the middle of the desk
      int dx = this.halfAlong;
      return new BlockPos(which == 0 ? -dx : (which == 1 ? -dx + 2 : -dx + 1), 2, this.halfDeep);
   }

   /** Is this cell one the gate stands an unseen solid block in (body or desk)? */
   public boolean solid(BlockPos cell) {
      return this.solidSet.contains(cell);
   }

   public boolean threshold(BlockPos cell) {
      return this.openSet.contains(cell);
   }

   /** Inside the gate's own space: over its platform, up to the top of the space it needs. */
   public boolean inSpace(int a, int y, int d) {
      return y >= 1 && y <= this.height && Math.abs(a) <= this.halfAlong && Math.abs(d) <= this.halfDeep;
   }

   public static final GateShape SMALL = new GateShape(false), LARGE = new GateShape(true);
}
