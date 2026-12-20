package com.riftwalk.machine;

import com.riftwalk.compat.AddonControls;
import com.riftwalk.compat.AddonControls.Want;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.machine.RiftStructureBlock.Kind;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

public final class RiftProjectorMultiblock {
   public static final int HALF_X = 4;
   public static final int HALF_Z = 6;
   public static final int PLATFORM = 6;
   public static final int GANGWAY_START = 7;
   public static final int GANGWAY_END = 14;
   public static final int RIFT_FORWARD = 15;
   public static final int DECK = 3;
   public static final int STAIR_Z0 = -2;
   public static final int CONSOLE_X = 0;
   public static final int CONSOLE_Z = 4;
   public static final int COIL_X = 3;
   public static final int COIL_Z = 4;
   public static final Set<Block> EXTRA_PLATFORM_BLOCKS = new HashSet();
   public static final int ESTOP_X = -3;
   public static final int ESTOP_Z = 6;
   public static final int BREAKER_X = 2;
   public static final List<RiftProjectorMultiblock.StationPart> STATION = List.of(
      new RiftProjectorMultiblock.StationPart(-1, 1, -6, ModBlocks.RIFT_DISPLAY),
      new RiftProjectorMultiblock.StationPart(0, 1, -6, ModBlocks.RIFT_SCANNER),
      new RiftProjectorMultiblock.StationPart(1, 1, -6, ModBlocks.RIFT_GAUGE),
      new RiftProjectorMultiblock.StationPart(2, 1, -6, ModBlocks.RIFT_BREAKER),
      // 3.6.5: back on the platform's edge (3.5.1 had moved it a block in, see DESK)
      new RiftProjectorMultiblock.StationPart(-2, 0, -6, ModBlocks.RIFT_CONSOLE),
      new RiftProjectorMultiblock.StationPart(-3, 4, 6, ModBlocks.RIFT_ESTOP, true)
   );
   private static final List<RiftProjectorMultiblock.StationPart> RETIRED = List.of(
      new RiftProjectorMultiblock.StationPart(-2, 4, 5, ModBlocks.RIFT_ESTOP),
      new RiftProjectorMultiblock.StationPart(0, 4, 6, ModBlocks.RIFT_ESTOP),
      new RiftProjectorMultiblock.StationPart(-2, 4, -5, ModBlocks.RIFT_VIEWER),
      new RiftProjectorMultiblock.StationPart(2, 4, -5, ModBlocks.RIFT_VIEWER),
      new RiftProjectorMultiblock.StationPart(-3, 4, -3, ModBlocks.RIFT_BENCH),
      new RiftProjectorMultiblock.StationPart(3, 4, -3, ModBlocks.RIFT_BENCH)
   );
   public static final int LANCE_X = 3;
   public static final int DESK_STATUS_X = -3;
   private static final int RIFT_CONSOLE_X = -2;
   // 3.4 (owner: "remove console for the Lance"): the Lance's console (put back at (4, -6) in 3.2) is gone again; the
   // Lance is worked from its own screen (and from a control room, where its designs can still be stamped)
   // 3.6.5 (owner: "direction of left side riff generator consoles has been flipped and moved one block inwards. Fix
   // that", "some of them are floating over invisible blocks"): the desk back where it stood before 3.5.1, on the
   // platform's edge (z -6) facing as it did, over the model's desk body. The 3.5.1 spots a block in (z -5) are cleared
   // (OLD_DESK_Z) and given back what the platform had there.
   private static final Object[][] DESK = new Object[][]{{-2, -6, "generator_control"}, {-3, -6, "generator_status"}, {-4, -6, "generator_start"}};
   public static final int DESK_Z = -6;
   private static final int OLD_DESK_Z = -5;
   // 2.143: the CORE BAY console stands upstairs on the deck, beside the emergency stop (it was at the end of the desk)
   // 3.5.1: a block along the deck, turned to face the Generator's top (it faced away, at (-2, 5, 6))
   public static final int[] CORE_CONSOLE = {-2, 5, 5};
   // 3.5.1: with Rift Walk's console parts, the deck's emergency stop stands beside the core console on the walkway,
   // facing the Generator's top like it (at (-3, 4, 6), in the deck's railing, its operator stood off the deck). The
   // old spots of both (in the railing) get their railing back.
   public static final int[] DECK_STOP = {-2, 5, 4};
   private static final int[] OLD_DECK_STOP = {-3, 4, 6};
   private static final int[] OLD_CORE_CONSOLE = {-2, 5, 6};

   private static void railBack(Level l, BlockPos ctrl, Direction f, BlockPos p) {
      if (!ModelBody.air(l.getBlockState(p))) {
         return;
      }
      for (RiftProjectorMultiblock.Ghost g : ghosts(ctrl, f)) {
         if (g.pos().equals(p)) {
            l.setBlock(p, g.state(), 3);
            return;
         }
      }
   }
   public static final List<RiftProjectorMultiblock.LightPoint> LIGHTS = buildLights();
   private static final Map<Level, Map<Long, Long>> CONTROLLER_CACHE = new WeakHashMap();

   private RiftProjectorMultiblock() {
   }

   public static BlockPos at(BlockPos var0, Direction var1, int var2, int var3, int var4) {
      Direction var5 = var1.getClockWise();
      return var0.relative(var5, var2).above(var3).relative(var1, -var4);
   }

   public static boolean isPlatformBlock(BlockState var0) {
      return var0.is((Block)ModBlocks.RIFT_FRAME.get())
         || var0.is((Block)ModBlocks.RIFT_POWER_PORT.get())
         || var0.is((Block)ModBlocks.RIFT_SIGNAL_PORT.get())
         || EXTRA_PLATFORM_BLOCKS.contains(var0.getBlock());
   }

   public static boolean isFormed(Level var0, BlockPos var1, Direction var2) {
      for (int var3 = -4; var3 <= 4; var3++) {
         for (int var4 = -6; var4 <= 6; var4++) {
            if (!isPlatformBlock(var0.getBlockState(at(var1, var2, var3, -1, var4)))) {
               return false;
            }
         }
      }

      return true;
   }

   public static List<BlockPos> platform(BlockPos var0, Direction var1) {
      ArrayList var2 = new ArrayList();

      for (int var3 = -4; var3 <= 4; var3++) {
         for (int var4 = -6; var4 <= 6; var4++) {
            var2.add(at(var0, var1, var3, -1, var4));
         }
      }

      return var2;
   }

   public static List<BlockPos> coils(BlockPos var0, Direction var1) {
      ArrayList var2 = new ArrayList();

      for (int var3 = -1; var3 <= 1; var3 += 2) {
         for (int var4 = -1; var4 <= 1; var4 += 2) {
            var2.add(at(var0, var1, var3 * 3, 0, var4 * 4));
         }
      }

      return var2;
   }

   public static void setCoilsActive(Level var0, BlockPos var1, Direction var2, boolean var3) {
      for (BlockPos var5 : coils(var1, var2)) {
         BlockState var6 = var0.getBlockState(var5);
         if (var6.is((Block)ModBlocks.RESONANCE_COIL.get()) && (Boolean)var6.getValue(ResonanceCoilBlock.ACTIVE) != var3) {
            var0.setBlock(var5, (BlockState)var6.setValue(ResonanceCoilBlock.ACTIVE, var3), 3);
         }
      }
   }

   public static int placeCoils(Level var0, BlockPos var1, Direction var2, boolean var3) {
      int var4 = 0;
      BlockState var5 = (BlockState)((ResonanceCoilBlock)ModBlocks.RESONANCE_COIL.get()).defaultBlockState().setValue(ResonanceCoilBlock.ACTIVE, var3);

      for (BlockPos var7 : coils(var1, var2)) {
         BlockState var8 = var0.getBlockState(var7);
         if (!var8.is((Block)ModBlocks.RESONANCE_COIL.get())) {
            if (!var8.isAir() && !var8.canBeReplaced() && !isGhost(var8)) {
               var4++;
            } else {
               var0.setBlock(var7, var5, 3);
            }
         }
      }

      return var4;
   }

   public static boolean coilsWhole(Level var0, BlockPos var1, Direction var2) {
      for (BlockPos var4 : coils(var1, var2)) {
         if (!var0.getBlockState(var4).is((Block)ModBlocks.RESONANCE_COIL.get())) {
            return false;
         }
      }

      return true;
   }

   public static void removeCoils(Level var0, BlockPos var1, Direction var2) {
      for (BlockPos var4 : coils(var1, var2)) {
         if (var0.getBlockState(var4).is((Block)ModBlocks.RESONANCE_COIL.get())) {
            var0.removeBlock(var4, false);
         }
      }
   }

   public static boolean isMachineCoil(Level var0, BlockPos var1) {
      BlockPos var2 = findController(var0, var1);
      if (var2 == null) {
         return false;
      }

      BlockState var3 = var0.getBlockState(var2);
      return var3.is((Block)ModBlocks.RIFT_PROJECTOR.get()) && var3.getValue(RiftProjectorBlock.FORMED)
         ? coils(var2, (Direction)var3.getValue(RiftProjectorBlock.FACING)).contains(var1)
         : false;
   }

   public static void alignConsole(Level var0, BlockPos var1, Direction var2) {
   }

   private static List<RiftProjectorMultiblock.Ghost> ghosts(BlockPos var0, Direction var1) {
      ArrayList var2 = new ArrayList();
      Direction var3 = var1.getClockWise();
      Direction var4 = var3.getOpposite();
      Direction var5 = var1.getOpposite();
      BlockState var6 = ((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState();
      BlockState var7 = (BlockState)var6.setValue(RiftStructureBlock.KIND, Kind.FLOOR);
      BlockState var8 = (BlockState)var6.setValue(RiftStructureBlock.KIND, Kind.RAIL);
      BlockState var9 = (BlockState)((BlockState)var6.setValue(RiftStructureBlock.KIND, Kind.STEP)).setValue(RiftStructureBlock.rail(var5), true);

      for (int var10 = -1; var10 <= 1; var10++) {
         for (int var11 = -3; var11 <= 3; var11++) {
            for (int var12 = 0; var12 <= 2; var12++) {
               if (var10 != 0 || var11 != 0 || var12 != 0) {
                  var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var10, var12, var11), var6));
               }
            }
         }
      }

      for (int var17 = -1; var17 <= 2; var17++) {
         var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var17, 0, -6), var6));
      }

      for (int var18 = -1; var18 <= 1; var18 += 2) {
         for (int var22 = -1; var22 <= 1; var22 += 2) {
            for (int var26 = 1; var26 <= 2; var26++) {
               var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var18 * 3, var26, var22 * 4), var6));
            }
         }
      }

      for (int var19 = -1; var19 <= 1; var19 += 2) {
         for (int var23 = 0; var23 <= 3; var23++) {
            int var27 = -2 + var23;

            for (int var13 = 0; var13 < var23; var13++) {
               var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var19 * 4, var13, var27), var6));
            }

            var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var19 * 4, var23, var27), var9));
         }
      }

      for (int var20 = -4; var20 <= 4; var20++) {
         for (int var24 = -6; var24 <= 6; var24++) {
            boolean var28 = Math.abs(var20) == 4 && var24 >= -2 && var24 <= 1;
            if (!var28) {
               if (Math.abs(var20) <= 1 && var24 >= -5 && var24 <= 5) {
                  for (int var31 = 3; var31 <= 6; var31++) {
                     var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var20, var31, var24), var6));
                  }
               } else {
                  BlockState var29 = var7;
                  BlockState var14 = var8;
                  boolean var15 = false;
                  if (var20 == 4) {
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var3), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var3), true);
                     var15 = true;
                  }

                  if (var20 == -4) {
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var4), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var4), true);
                     var15 = true;
                  }

                  if (var24 == 6) {
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var5), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var5), true);
                     var15 = true;
                  }

                  if (var24 == -6 && var20 != 0) {
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var1), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var1), true);
                     var15 = true;
                  }

                  if (Math.abs(var20) == 3 && var24 >= -2 && var24 <= 1) {
                     Direction var16 = var20 > 0 ? var3 : var4;
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var16), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var16), true);
                     var15 = true;
                  }

                  if (Math.abs(var20) == 4 && var24 == -3) {
                     var29 = (BlockState)var29.setValue(RiftStructureBlock.rail(var5), true);
                     var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var5), true);
                     var15 = true;
                  }

                  var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var20, 3, var24), var7));
                  if (var15) {
                     var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, var20, 4, var24), var14));
                  }
               }
            }
         }
      }

      BlockState var21 = (BlockState)((BlockState)var8.setValue(RiftStructureBlock.rail(var4), true)).setValue(RiftStructureBlock.rail(var3), true);

      for (int var25 = 7; var25 <= 14; var25++) {
         var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, 0, 3, -var25), var7));
         var2.add(new RiftProjectorMultiblock.Ghost(at(var0, var1, 0, 4, -var25), var21));
      }

      return var2;
   }

   public static void dropDeck(Level var0, BlockPos var1, Direction var2) {
      // 2.143: the core console stands on the deck; it goes with it (and is stood again when the deck is rebuilt)
      BlockPos core = at(var1, var2, CORE_CONSOLE[0], CORE_CONSOLE[1], CORE_CONSOLE[2]);
      if (ControllingConsoles.isConsole(var0.getBlockState(core))) {
         var0.removeBlock(core, false);
      }
      if (ModBlocks.isPedestal(var0.getBlockState(core.below())) || var0.getBlockState(core.below()).is((Block)ModBlocks.RIFT_FRAME.get()) || ControllingConsoles.isConsole(var0.getBlockState(core.below()))) {
         var0.removeBlock(core.below(), false);
      }
      BlockPos var3 = at(var1, var2, -3, 4, 6);
      if (AddonControls.isAddon(var0.getBlockState(var3))) {
         var0.removeBlock(var3, false);
      }
      BlockPos ds = at(var1, var2, DECK_STOP[0], DECK_STOP[1], DECK_STOP[2]);
      if (AddonControls.isAddon(var0.getBlockState(ds))) {
         var0.removeBlock(ds, false);
      }
      if (ModBlocks.isPedestal(var0.getBlockState(ds.below()))) {
         var0.removeBlock(ds.below(), false);
      }

      for (RiftProjectorMultiblock.Ghost var5 : ghosts(var1, var2)) {
         Kind var6 = (Kind)var5.state().getValue(RiftStructureBlock.KIND);
         if ((var6 == Kind.FLOOR || var6 == Kind.RAIL) && isGhost(var0.getBlockState(var5.pos()))) {
            var0.removeBlock(var5.pos(), false);
         }
      }

      BlockPos var7 = at(var1, var2, -3, 4, 6);
      if (var0.getBlockState(var7).is((Block)ModBlocks.RIFT_ESTOP.get())) {
         var0.removeBlock(var7, false);
      }
   }

   public static int placeGhosts(Level var0, BlockPos var1, Direction var2) {
      int var3 = 0;

      for (RiftProjectorMultiblock.Ghost var5 : ghosts(var1, var2)) {
         BlockState var6 = var0.getBlockState(var5.pos());
         if (!var6.isAir() && !var6.canBeReplaced() && !isGhost(var6)) {
            var3++;
         } else if (var6 != var5.state()) {
            var0.setBlock(var5.pos(), var5.state(), 3);
         }
      }

      return var3;
   }

   private static boolean retireOldBooths(Level var0, BlockPos var1, Direction var2) {
      boolean var3 = false;
      BlockState var4 = Blocks.AIR.defaultBlockState();

      for (int var5 = -1; var5 <= 1; var5 += 2) {
         for (int var6 = 1; var6 <= 4; var6++) {
            for (int var7 = -8; var7 <= -4; var7++) {
               for (int var8 = 0; var8 <= 2; var8++) {
                  BlockPos var9 = at(var1, var2, var5 * var6, 3 + var8, var7);
                  BlockState var10 = var0.getBlockState(var9);
                  if (var10.is((Block)ModBlocks.RIFT_OBS_GLASS.get())
                     || var10.is((Block)ModBlocks.RIFT_OBS_DOOR.get())
                     || var10.is((Block)ModBlocks.RIFT_OBS_FLOOR.get())) {
                     var0.setBlock(var9, var4, 18);
                     var3 = true;
                  }
               }
            }
         }

         BlockPos var11 = at(var1, var2, var5 * 2, 4, -5);
         if (var0.getBlockState(var11).is((Block)ModBlocks.RIFT_DISPLAY.get())) {
            var0.setBlock(var11, var4, 3);
            var3 = true;
         }

         for (int var12 = 1; var12 <= 3; var12++) {
            BlockPos var13 = at(var1, var2, var5 * var12, 4, -6);
            if (ModelBody.air(var0.getBlockState(var13)) && isGhost(var0.getBlockState(var13.below()))) {
               var3 = true;
            }
         }
      }

      return var3;
   }

   public static BlockPos lancePos(BlockPos var0, Direction var1) {
      return at(var0, var1, 3, 0, -6);
   }

   private static int placeLance(Level var0, BlockPos var1, Direction var2, Direction var3) {
      BlockPos var4 = lancePos(var1, var2);
      BlockPos var5 = var4.above();
      Block var6 = (Block)ModBlocks.RIFT_LANCE.get();
      BlockState var7 = var0.getBlockState(var4);
      BlockState var8 = var0.getBlockState(var5);
      BlockState var9 = (BlockState)((BlockState)var6.defaultBlockState().setValue(RiftLanceBlock.FACING, var3))
         .setValue(RiftLanceBlock.HALF, DoubleBlockHalf.LOWER);
      BlockState var10 = (BlockState)var9.setValue(RiftLanceBlock.HALF, DoubleBlockHalf.UPPER);
      boolean var11 = var7.is(var6) && var7.getValue(RiftLanceBlock.HALF) == DoubleBlockHalf.LOWER;
      boolean var12 = var8.is(var6) && var8.getValue(RiftLanceBlock.HALF) == DoubleBlockHalf.UPPER;
      if (var11 && var12) {
         if (var7.getValue(RiftLanceBlock.FACING) != var3) {
            var0.setBlock(var4, (BlockState)var7.setValue(RiftLanceBlock.FACING, var3), 18);
            var0.setBlock(var5, (BlockState)var8.setValue(RiftLanceBlock.FACING, var3), 18);
         }

         return 0;
      } else {
         boolean var13 = var11 || var7.isAir() || var7.canBeReplaced() || isGhost(var7);
         boolean var14 = var12 || var8.isAir() || var8.canBeReplaced() || isGhost(var8);
         if (var13 && var14) {
            if (!var11) {
               var0.setBlock(var4, var9, 18);
            }

            var0.setBlock(var5, var10, 3);
            return 0;
         } else {
            return 1;
         }
      }
   }

   public static int placeStation(Level var0, BlockPos var1, Direction var2) {
      boolean var3 = false;

      for (RiftProjectorMultiblock.StationPart var5 : RETIRED) {
         if (var5.x() != -3 || var5.y() != 4 || var5.z() != 6) {
            BlockPos var6 = at(var1, var2, var5.x(), var5.y(), var5.z());
            if (var0.getBlockState(var6).is((Block)var5.block().get())) {
               var0.setBlock(var6, Blocks.AIR.defaultBlockState(), 3);
               var3 = true;
            }
         }
      }

      if (retireOldBooths(var0, var1, var2)) {
         var3 = true;
      }

      if (var3) {
         placeGhosts(var0, var1, var2);
      }

      int var11 = placeLance(var0, var1, var2, var2.getOpposite());
      // 2.143: the core console. The old desk spot (x=-5) is cleared once; the new one stands beside the deck e-stop
      BlockPos oldCore = at(var1, var2, -5, 1, -6);
      if (ControllingConsoles.isConsole(var0.getBlockState(oldCore))) {
         var0.removeBlock(oldCore, false);
         if (var0.getBlockState(oldCore.below()).is((Block)ModBlocks.RIFT_CONSOLE.get())) {
            var0.removeBlock(oldCore.below(), false);
         }
      }
      // 2.147: the core console stands a block off the deck on a Rift Frame pedestal (it stood on the deck floor, where
      // a rail post was). A console left on the deck by an older version becomes the pedestal's place
      BlockPos core = at(var1, var2, CORE_CONSOLE[0], CORE_CONSOLE[1], CORE_CONSOLE[2]);
      BlockPos corePed = core.below();
      BlockState pedState = var0.getBlockState(corePed);
      if (AddonControls.cc()) {
         // 3.5.1: the core console's old spot in the deck's railing (it faced away from the Generator) is cleared
         BlockPos oc = at(var1, var2, OLD_CORE_CONSOLE[0], OLD_CORE_CONSOLE[1], OLD_CORE_CONSOLE[2]);
         if (AddonControls.isAddon(var0.getBlockState(oc))) {
            var0.removeBlock(oc, false);
         }
         if (ModBlocks.isPedestal(var0.getBlockState(oc.below()))) {
            var0.removeBlock(oc.below(), false);
         }
         railBack(var0, var1, var2, oc.below());
         // 2.149 (review A1): a Rift Pedestal, not a Rift Frame (a frame left here by 2.147/2.148 is swapped)
         if (!ModBlocks.isPedestal(pedState) && (pedState.isAir() || pedState.canBeReplaced() || isGhost(pedState) || ControllingConsoles.isConsole(pedState) || pedState.is((Block)ModBlocks.RIFT_FRAME.get()))) {
            var0.removeBlock(corePed, false);
            var0.setBlock(corePed, ((Block)ModBlocks.RIFT_PEDESTAL.get()).defaultBlockState(), 3);
         }
         BlockState coreState = var0.getBlockState(core);
         if (ModBlocks.isPedestal(var0.getBlockState(corePed)) && (coreState.isAir() || coreState.canBeReplaced() || isGhost(coreState) || ControllingConsoles.isConsole(coreState))) {
            if (isGhost(coreState)) {
               var0.removeBlock(core, false);
            }
            boolean stood = AddonControls.put(var0, core, AddonControls.Want.console("generator_core", 30.0F, var2.getClockWise()), var1, "generator", null);
            if (!stood) {
               com.riftwalk.RiftWalkMod.LOGGER.info("Rift Walk: the core bay console could not stand at {} (was {}, below {})", core, coreState, var0.getBlockState(corePed));
            }
         }
      }

      for (RiftProjectorMultiblock.StationPart var13 : STATION) {
         Direction var7 = var13.forward() ? var2 : var2.getOpposite();
         BlockPos var8 = at(var1, var2, var13.x(), var13.y(), var13.z());
         BlockState var9 = var0.getBlockState(var8);
         Block var10 = (Block)var13.block().get();
         if (var10 == ModBlocks.RIFT_ESTOP.get() && AddonControls.ownConsoles()) {
            BlockPos stop = at(var1, var2, DECK_STOP[0], DECK_STOP[1], DECK_STOP[2]);
            BlockPos old = at(var1, var2, OLD_DECK_STOP[0], OLD_DECK_STOP[1], OLD_DECK_STOP[2]);
            if (AddonControls.isAddon(var0.getBlockState(old)) || var0.getBlockState(old).is(var10)) {
               var0.removeBlock(old, false);
            }
            railBack(var0, var1, var2, old);
            BlockState ped = var0.getBlockState(stop.below());
            if (!ModBlocks.isPedestal(ped) && (ped.isAir() || ped.canBeReplaced() || isGhost(ped))) {
               var0.setBlock(stop.below(), ((Block)ModBlocks.RIFT_PEDESTAL.get()).defaultBlockState(), 3);
            }
            if (ModBlocks.isPedestal(var0.getBlockState(stop.below()))) {
               AddonControls.put(var0, stop, Want.console("generator_stop", 30.0F, var2.getClockWise()), var1, "generator", var10);
            }
            continue;
         }
         if (var10 == ModBlocks.RIFT_BREAKER.get() || var10 == ModBlocks.RIFT_ESTOP.get()) {
            if (placeLabControl(var0, var1, var2, var8, var9, var10 == ModBlocks.RIFT_ESTOP.get())) {
               continue;
            }

            var9 = var0.getBlockState(var8);
         }

         if (var10 == ModBlocks.RIFT_CONSOLE.get()) {
            if (placeDesk(var0, var1, var2, var8, var9)) {
               continue;
            }

            var9 = var0.getBlockState(var8);
         }

         if (var9.is(var10)) {
            if (var9.getValue(HorizontalDirectionalBlock.FACING) != var7) {
               var0.setBlock(var8, (BlockState)var9.setValue(HorizontalDirectionalBlock.FACING, var7), 3);
            }
         } else if (!var9.isAir() && !var9.canBeReplaced() && !isGhost(var9)) {
            var11++;
         } else {
            var0.setBlock(var8, (BlockState)var10.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, var7), 3);
         }
      }

      return var11;
   }

   private static boolean placeLabControl(Level var0, BlockPos var1, Direction var2, BlockPos var3, BlockState var4, boolean var5) {
      AttachFace var6 = AttachFace.FLOOR;
      Block var7 = var5 ? (Block)ModBlocks.RIFT_ESTOP.get() : (Block)ModBlocks.RIFT_BREAKER.get();
      // 2.170: with Rift Walk's own console parts in, the mushroom stop and the breaker handle stand here as consoles
      Want var8 = var5
         ? (AddonControls.ownConsoles() ? Want.console("generator_stop", 30.0F, var2)
            : (AddonControls.lac() ? Want.lac(LightsControls.EMERGENCY_BUTTON, var6, var2, RiftChannels.ESTOP) : null))
         : (
            AddonControls.lac() && !AddonControls.ownConsoles()
               ? Want.lac(LightsControls.GEAR_SWITCH, var6, var2, RiftChannels.TRIP)
               : AddonControls.lever("generator_breaker", 30.0F, var2, var6, var2, RiftChannels.TRIP)
         );
      boolean var9 = AddonControls.put(var0, var3, var8, var1, "generator", var7);
      if (var9 && !var4.equals(var0.getBlockState(var3)) && var0.getBlockEntity(var1) instanceof RiftProjectorBlockEntity var10) {
         var10.refreshBreakers();
      }

      return var9;
   }

   private static List<BlockPos> oldLanceSpots(BlockPos var0, Direction var1) {
      // 2.116: (-4, -6) was in this list, and it is where the START-UP console now stands: every desk refresh deleted
      // that console and built a new one with its switches off, which switched the pumps and coil charge off with it
      // 3.4: and (4, -6), where 3.2 and 3.3 stood it (its SAFETY board above goes with it)
      return List.of(at(var0, var1, 4, 0, -5), at(var0, var1, 4, 0, -6));
   }

   private static boolean placeDesk(Level var0, BlockPos var1, Direction var2, BlockPos var3, BlockState var4) {
      boolean var5 = AddonControls.cc();
      BlockState var6 = ((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState();
      boolean var7 = false;

      for (BlockPos var9 : oldLanceSpots(var1, var2)) {
         if (AddonControls.isAddon(var0.getBlockState(var9.above()))) {
            var0.removeBlock(var9.above(), false);
         }

         if (var0.getBlockState(var9).equals(var6)) {
            var0.removeBlock(var9, false);
         }
      }

      // 3.6.5: the 3.5.1 desk spots a block in (console and the block under it) are cleared, the platform's own block
      // put back if it had one there
      for (Object[] od : DESK) {
         BlockPos op = at(var1, var2, (Integer)od[0], 0, OLD_DESK_Z);
         if (AddonControls.isAddon(var0.getBlockState(op.above())) || var0.getBlockState(op.above()).is((Block)ModBlocks.RIFT_CONSOLE.get())) {
            var0.removeBlock(op.above(), false);
         }
         if (var0.getBlockState(op).equals(var6) || var0.getBlockState(op).is((Block)ModBlocks.RIFT_CONSOLE.get())) {
            var0.removeBlock(op, false);
         }
         railBack(var0, var1, var2, op);
      }

      for (Object[] var11 : DESK) {
         BlockPos var12 = at(var1, var2, (Integer)var11[0], 0, (Integer)var11[1]);
         BlockPos var13 = var12.above();
         BlockState var14 = var0.getBlockState(var12);
         if (ControllingConsoles.isConsole(var14) || var5 && var14.is((Block)ModBlocks.RIFT_CONSOLE.get())) {
            var0.removeBlock(var12, false);
         }

         var14 = var0.getBlockState(var12);
         if (!var5) {
            AddonControls.put(var0, var13, null, var1, "generator", null);
            if (var14.equals(var6)) {
               var0.removeBlock(var12, false);
            }
         } else {
            if (!var14.equals(var6)) {
               if (!var14.isAir() && !var14.canBeReplaced() && !isGhost(var14)) {
                  continue;
               }

               var0.setBlock(var12, var6, 3);
            }

            boolean var15 = var11[2].equals("lance_control");
            BlockPos var16 = var15 ? lancePos(var1, var2) : var1;
            AddonControls.put(var0, var13, Want.console((String)var11[2], 30.0F, var2), var16, var15 ? "lance" : "generator", null);
            if (var12.equals(var3)) {
               var7 = true;
            }
         }
      }

      return var7;
   }

   private static List<BlockPos> addonSpots(BlockPos var0, Direction var1) {
      ArrayList var2 = new ArrayList();

      for (Object[] var6 : DESK) {
         BlockPos var7 = at(var0, var1, (Integer)var6[0], 0, (Integer)var6[1]);
         var2.add(var7);
         var2.add(var7.above());
      }

      for (BlockPos var9 : oldLanceSpots(var0, var1)) {
         var2.add(var9.above());
      }

      return var2;
   }

   public static void removeOldConsole(Level var0, BlockPos var1, Direction var2) {
      BlockPos var3 = at(var1, var2, 0, 0, -5);
      if (var0.getBlockState(var3).is((Block)ModBlocks.RIFT_CONSOLE.get())) {
         var0.removeBlock(var3, false);
      }
   }

   public static void removeStation(Level var0, BlockPos var1, Direction var2) {
      for (RiftProjectorMultiblock.StationPart var4 : STATION) {
         BlockPos var5 = at(var1, var2, var4.x(), var4.y(), var4.z());
         BlockState var6 = var0.getBlockState(var5);
         if (var6.is((Block)var4.block().get())
            || var4.block().get() == ModBlocks.RIFT_CONSOLE.get() && ControllingConsoles.isConsole(var6)
            || AddonControls.isAddon(var6)) {
            var0.removeBlock(var5, false);
         }
      }

      for (BlockPos var11 : addonSpots(var1, var2)) {
         if (AddonControls.isAddon(var0.getBlockState(var11))) {
            var0.removeBlock(var11, false);
         }
      }

      for (Object[] var14 : DESK) {
         BlockPos var7 = at(var1, var2, (Integer)var14[0], 0, (Integer)var14[1]);
         if (var0.getBlockState(var7).equals(((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState())) {
            var0.removeBlock(var7, false);
         }
      }

      // 2.149 (review B2): the core console and its pedestal were left floating when the machine unformed
      BlockPos core = at(var1, var2, CORE_CONSOLE[0], CORE_CONSOLE[1], CORE_CONSOLE[2]);
      if (ControllingConsoles.isConsole(var0.getBlockState(core))) {
         var0.removeBlock(core, false);
      }
      if (ModBlocks.isPedestal(var0.getBlockState(core.below())) || var0.getBlockState(core.below()).is((Block)ModBlocks.RIFT_FRAME.get()) || ControllingConsoles.isConsole(var0.getBlockState(core.below()))) {
         var0.removeBlock(core.below(), false);
      }
      BlockPos ds = at(var1, var2, DECK_STOP[0], DECK_STOP[1], DECK_STOP[2]);
      if (AddonControls.isAddon(var0.getBlockState(ds))) {
         var0.removeBlock(ds, false);
      }
      if (ModBlocks.isPedestal(var0.getBlockState(ds.below()))) {
         var0.removeBlock(ds.below(), false);
      }
      retireOldBooths(var0, var1, var2);
      BlockPos var10 = lancePos(var1, var2);
      if (var0.getBlockState(var10.above()).is((Block)ModBlocks.RIFT_LANCE.get())) {
         var0.setBlock(var10.above(), Blocks.AIR.defaultBlockState(), 18);
      }

      if (var0.getBlockState(var10).is((Block)ModBlocks.RIFT_LANCE.get())) {
         var0.setBlock(var10, Blocks.AIR.defaultBlockState(), 3);
      }
   }

   public static boolean isStationPart(Level var0, BlockPos var1) {
      BlockPos var2 = findController(var0, var1);
      if (var2 == null) {
         return false;
      }

      BlockState var3 = var0.getBlockState(var2);
      if (var3.is((Block)ModBlocks.RIFT_PROJECTOR.get()) && (Boolean)var3.getValue(RiftProjectorBlock.FORMED)) {
         Direction var4 = (Direction)var3.getValue(RiftProjectorBlock.FACING);

         for (RiftProjectorMultiblock.StationPart var6 : STATION) {
            if (at(var2, var4, var6.x(), var6.y(), var6.z()).equals(var1)) {
               return true;
            }
         }

         if (addonSpots(var2, var4).contains(var1)) {
            return true;
         }
         BlockPos core = at(var2, var4, CORE_CONSOLE[0], CORE_CONSOLE[1], CORE_CONSOLE[2]);
         if (var1.equals(core) || var1.equals(core.below())) {
            return true;
         }
         BlockPos ds = at(var2, var4, DECK_STOP[0], DECK_STOP[1], DECK_STOP[2]);
         if (var1.equals(ds) || var1.equals(ds.below())) {
            return true;
         }

         BlockPos var7 = lancePos(var2, var4);
         return var1.equals(var7) || var1.equals(var7.above());
      } else {
         return false;
      }
   }

   public static void removeGhosts(Level var0, BlockPos var1, Direction var2) {
      for (RiftProjectorMultiblock.Ghost var4 : ghosts(var1, var2)) {
         if (isGhost(var0.getBlockState(var4.pos()))) {
            var0.removeBlock(var4.pos(), false);
         }
      }

      removeLights(var0, var1, var2);
   }

   public static int sweepGhosts(Level var0, BlockPos var1) {
      int var2 = 0;

      for (BlockPos var4 : BlockPos.betweenClosed(var1.offset(-16, -1, -16), var1.offset(16, 7, 16))) {
         BlockState var5 = var0.getBlockState(var4);
         if (isGhost(var5) || var5.is((Block)ModBlocks.RIFT_LIGHT.get())) {
            var0.removeBlock(var4, false);
            var2++;
         }
      }

      return var2;
   }

   private static List<RiftProjectorMultiblock.LightPoint> buildLights() {
      ArrayList var0 = new ArrayList();

      for (int var1 = -1; var1 <= 1; var1 += 2) {
         for (int var2 = -5; var2 <= 5; var2 += 2) {
            var0.add(new RiftProjectorMultiblock.LightPoint(var1 * 2, 2, var2, RiftProjectorMultiblock.LightGroup.WORK));
         }
      }

      var0.add(new RiftProjectorMultiblock.LightPoint(0, 2, -5, RiftProjectorMultiblock.LightGroup.STATION));

      for (int var4 : new int[]{-8, -11}) {
         var0.add(new RiftProjectorMultiblock.LightPoint(0, 5, var4, RiftProjectorMultiblock.LightGroup.GANGWAY));
         var0.add(new RiftProjectorMultiblock.LightPoint(0, 0, var4 - 1, RiftProjectorMultiblock.LightGroup.UNDER_GANGWAY));
      }

      for (int var7 = -1; var7 <= 1; var7 += 2) {
         for (int var10 = -1; var10 <= 1; var10 += 2) {
            var0.add(new RiftProjectorMultiblock.LightPoint(var7 * 3, 4, var10 * 5, RiftProjectorMultiblock.LightGroup.FLOOD));
         }
      }

      for (int var8 = -1; var8 <= 1; var8 += 2) {
         for (int var5 : new int[]{-4, 3}) {
            var0.add(new RiftProjectorMultiblock.LightPoint(var8 * 2, 4, var5, RiftProjectorMultiblock.LightGroup.BAY));
         }
      }

      return List.copyOf(var0);
   }

   public static void applyLights(Level var0, BlockPos var1, Direction var2, ToIntFunction<RiftProjectorMultiblock.LightGroup> var3) {
      BlockState var4 = ((RiftLightBlock)ModBlocks.RIFT_LIGHT.get()).defaultBlockState();

      for (RiftProjectorMultiblock.LightPoint var6 : LIGHTS) {
         BlockPos var7 = at(var1, var2, var6.x(), var6.y(), var6.z());
         if (var0.isLoaded(var7)) {
            BlockState var8 = var0.getBlockState(var7);
            int var9 = Math.min(15, var3.applyAsInt(var6.group()));
            boolean var10 = var8.is((Block)ModBlocks.RIFT_LIGHT.get());
            if (var9 <= 0) {
               if (var10) {
                  var0.setBlock(var7, Blocks.AIR.defaultBlockState(), 2);
               }
            } else if (var10) {
               if ((Integer)var8.getValue(RiftLightBlock.LEVEL) != var9) {
                  var0.setBlock(var7, (BlockState)var8.setValue(RiftLightBlock.LEVEL, var9), 2);
               }
            } else if (ModelBody.air(var8)) {             // 0.3.7.16: a light takes its cell from a body block
               var0.setBlock(var7, (BlockState)var4.setValue(RiftLightBlock.LEVEL, var9), 2);
            }
         }
      }
   }

   public static void removeLights(Level var0, BlockPos var1, Direction var2) {
      applyLights(var0, var1, var2, var0x -> 0);
   }

   public static boolean isGhost(BlockState var0) {
      // 0.3.7.16 (CurseForge issue 2: "Rift cannot generate due to requirement for open air in front being blocked by its
      // own hitbox"): the body blocks that make a machine solid where it is drawn are the machine's own too. They were
      // left out here, so the Generator took its own gangway rail for something standing in the rift's way
      return var0.is((Block)ModBlocks.RIFT_STRUCTURE.get()) || var0.is((Block)ModBlocks.RIFT_LADDER.get()) || var0.is((Block)ModBlocks.RIFT_BODY.get());
   }

   public static BlockPos findController(Level var0, BlockPos var1) {
      Map var2;
      synchronized (CONTROLLER_CACHE) {
         var2 = (Map)CONTROLLER_CACHE.computeIfAbsent(var0, var0x -> new ConcurrentHashMap());
      }

      Long var6 = (Long)var2.get(var1.asLong());
      if (var6 != null) {
         BlockPos var4 = BlockPos.of(var6);
         if (var0.isLoaded(var4) && var0.getBlockState(var4).is((Block)ModBlocks.RIFT_PROJECTOR.get())) {
            return var4;
         }

         var2.remove(var1.asLong());
      }

      BlockPos var7 = searchController(var0, var1);
      if (var7 != null) {
         if (var2.size() > 4096) {
            var2.clear();
         }

         var2.put(var1.asLong(), var7.asLong());
      }

      return var7;
   }

   private static BlockPos searchController(Level var0, BlockPos var1) {
      MutableBlockPos var2 = new MutableBlockPos();

      for (int var3 = 0; var3 >= -6; var3--) {
         for (int var4 = -16; var4 <= 16; var4++) {
            for (int var5 = -16; var5 <= 16; var5++) {
               var2.set(var1.getX() + var4, var1.getY() + var3, var1.getZ() + var5);
               if (var0.getBlockState(var2).is((Block)ModBlocks.RIFT_PROJECTOR.get())) {
                  return var2.immutable();
               }
            }
         }
      }

      for (int var6 = -16; var6 <= 16; var6++) {
         for (int var7 = -16; var7 <= 16; var7++) {
            for (int var8 = 1; var8 <= 2; var8++) {
               var2.set(var1.getX() + var6, var1.getY() + var8, var1.getZ() + var7);
               if (var0.getBlockState(var2).is((Block)ModBlocks.RIFT_PROJECTOR.get())) {
                  return var2.immutable();
               }
            }
         }
      }

      return null;
   }

   private record Ghost(BlockPos pos, BlockState state) {
   }

   public enum LightGroup {
      WORK,
      STATION,
      GANGWAY,
      UNDER_GANGWAY,
      FLOOD,
      BAY;
   }

   public record LightPoint(int x, int y, int z, RiftProjectorMultiblock.LightGroup group) {
   }

   public record StationPart(int x, int y, int z, Supplier<? extends Block> block, boolean forward) {
      public StationPart(int var1, int var2, int var3, Supplier<? extends Block> var4) {
         this(var1, var2, var3, var4, false);
      }
   }
}
