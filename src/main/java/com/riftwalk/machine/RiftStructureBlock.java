package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftStructureBlock extends Block {
   public static final EnumProperty<RiftStructureBlock.Kind> KIND = EnumProperty.create("kind", RiftStructureBlock.Kind.class);
   public static final BooleanProperty RAIL_N = BooleanProperty.create("rail_north");
   public static final BooleanProperty RAIL_E = BooleanProperty.create("rail_east");
   public static final BooleanProperty RAIL_S = BooleanProperty.create("rail_south");
   public static final BooleanProperty RAIL_W = BooleanProperty.create("rail_west");
   private static final VoxelShape PLATE = Block.box(0.0, 14.0, 0.0, 16.0, 16.0, 16.0);
   private static final VoxelShape R_N = Block.box(0.0, 8.0, 0.0, 16.0, 24.0, 1.0);
   private static final VoxelShape R_S = Block.box(0.0, 8.0, 15.0, 16.0, 24.0, 16.0);
   private static final VoxelShape R_W = Block.box(0.0, 8.0, 0.0, 1.0, 24.0, 16.0);
   private static final VoxelShape R_E = Block.box(15.0, 8.0, 0.0, 16.0, 24.0, 16.0);
   private static final VoxelShape U_N = Block.box(0.0, 0.0, 0.0, 16.0, 17.0, 2.0);
   private static final VoxelShape U_S = Block.box(0.0, 0.0, 14.0, 16.0, 17.0, 16.0);
   private static final VoxelShape U_W = Block.box(0.0, 0.0, 0.0, 2.0, 17.0, 16.0);
   private static final VoxelShape U_E = Block.box(14.0, 0.0, 0.0, 16.0, 17.0, 16.0);
   private static final VoxelShape STEP_BASE = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
   private static final VoxelShape STEP_N = Block.box(0.0, 8.0, 0.0, 16.0, 16.0, 8.0);
   private static final VoxelShape STEP_S = Block.box(0.0, 8.0, 8.0, 16.0, 16.0, 16.0);
   private static final VoxelShape STEP_W = Block.box(0.0, 8.0, 0.0, 8.0, 16.0, 16.0);
   private static final VoxelShape STEP_E = Block.box(8.0, 8.0, 0.0, 16.0, 16.0, 16.0);
   private static final VoxelShape DECK_SLAB = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
   private static final VoxelShape DESK_BODY = Block.box(0.0, 0.0, 0.0, 16.0, 13.0, 16.0);
   private static final VoxelShape LEVER_POST = Block.box(5.0, 0.0, 5.0, 11.0, 16.0, 11.0);

   public RiftStructureBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(KIND, RiftStructureBlock.Kind.SOLID))
                     .setValue(RAIL_N, false))
                  .setValue(RAIL_E, false))
               .setValue(RAIL_S, false))
            .setValue(RAIL_W, false)
      );
   }

   public static BooleanProperty rail(Direction var0) {
      return switch (var0) {
         case NORTH -> RAIL_N;
         case EAST -> RAIL_E;
         case SOUTH -> RAIL_S;
         default -> RAIL_W;
      };
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{KIND, RAIL_N, RAIL_E, RAIL_S, RAIL_W});
   }

   private static VoxelShape panel(BlockState var0, double var1) {
      if ((Boolean)var0.getValue(RAIL_N)) {
         return Block.box(0.0, 0.0, 0.0, 16.0, var1, 3.0);
      } else if ((Boolean)var0.getValue(RAIL_S)) {
         return Block.box(0.0, 0.0, 13.0, 16.0, var1, 16.0);
      } else {
         return var0.getValue(RAIL_W) ? Block.box(0.0, 0.0, 0.0, 3.0, var1, 16.0) : Block.box(13.0, 0.0, 0.0, 16.0, var1, 16.0);
      }
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      VoxelShape[] custom = RailShapes.at(var2, var3);
      if (custom != null) {
         return custom[0];
      }

      // 0.3.7.9 (the hitbox pass on desks): a desk, panel, lever post or board is the shape the machine's model draws
      // in its cell, where a model answers for it; the plain boxes below are what is left when none does
      RiftStructureBlock.Kind kind0 = var1.getValue(KIND);
      if (kind0 == RiftStructureBlock.Kind.SOLID) {
         VoxelShape drawn = ModelBody.solid(var2, var3);       // 0.3.7.10: a full block is what is drawn in it
         if (drawn != null) {
            return drawn;
         }
      }
      if (kind0 == RiftStructureBlock.Kind.DESK || kind0 == RiftStructureBlock.Kind.PANEL || kind0 == RiftStructureBlock.Kind.LEVER || kind0 == RiftStructureBlock.Kind.BOARD) {
         VoxelShape drawn = ModelBody.peek(var2, var3);
         if (drawn != null) {
            return drawn;
         }
      }

      switch ((RiftStructureBlock.Kind)var1.getValue(KIND)) {
         case DECK:
            return Shapes.or(DECK_SLAB, tallRails(var1, 8.0, 25.0));
         case DESK:
            return Shapes.or(DESK_BODY, panel(var1, 16.0));
         case PANEL:
            return panel(var1, 16.0);
         case LEVER:
            return Shapes.or(LEVER_POST, panel(var1, 16.0));
         case BOARD:
            return panel(var1, 13.0);
         default:
            if (var1.getValue(KIND) == RiftStructureBlock.Kind.SOLID) {
               return Shapes.block();
            } else if (var1.getValue(KIND) == RiftStructureBlock.Kind.STEP) {
               VoxelShape var7 = var1.getValue(RAIL_N) ? STEP_N : (var1.getValue(RAIL_S) ? STEP_S : (var1.getValue(RAIL_W) ? STEP_W : STEP_E));
               return Shapes.or(STEP_BASE, var7);
            } else if (var1.getValue(KIND) == RiftStructureBlock.Kind.RAIL) {
               VoxelShape var6 = Shapes.empty();
               if ((Boolean)var1.getValue(RAIL_N)) {
                  var6 = Shapes.or(var6, U_N);
               }

               if ((Boolean)var1.getValue(RAIL_S)) {
                  var6 = Shapes.or(var6, U_S);
               }

               if ((Boolean)var1.getValue(RAIL_W)) {
                  var6 = Shapes.or(var6, U_W);
               }

               if ((Boolean)var1.getValue(RAIL_E)) {
                  var6 = Shapes.or(var6, U_E);
               }

               return var6;
            } else {
               VoxelShape var5 = PLATE;
               if ((Boolean)var1.getValue(RAIL_N)) {
                  var5 = Shapes.or(var5, R_N);
               }

               if ((Boolean)var1.getValue(RAIL_S)) {
                  var5 = Shapes.or(var5, R_S);
               }

               if ((Boolean)var1.getValue(RAIL_W)) {
                  var5 = Shapes.or(var5, R_W);
               }

               if ((Boolean)var1.getValue(RAIL_E)) {
                  var5 = Shapes.or(var5, R_E);
               }

               return var5;
            }
      }
   }

   // 0.3.7.6 / 0.3.7.7: one rule for every guardrail, the one vanilla fences follow. The OUTLINE (getShape) is as tall as
   // the rail that is drawn, about a block, and two pixels thick; the COLLISION goes a block and a half above the
   // surface, so it cannot be jumped. Before, the outline was a sheet a block and a half tall and one pixel thick, and a
   // walkway plate's own rail stopped half a block up. Cells a machine has registered with RailShapes (the Spire's
   // catwalks) take both shapes from its model instead.
   private static VoxelShape tallRails(BlockState s, double y0, double y1) {
      VoxelShape v = Shapes.empty();
      if (s.getValue(RAIL_N)) v = Shapes.or(v, Block.box(0.0, y0, 0.0, 16.0, y1, 2.0));
      if (s.getValue(RAIL_S)) v = Shapes.or(v, Block.box(0.0, y0, 14.0, 16.0, y1, 16.0));
      if (s.getValue(RAIL_W)) v = Shapes.or(v, Block.box(0.0, y0, 0.0, 2.0, y1, 16.0));
      if (s.getValue(RAIL_E)) v = Shapes.or(v, Block.box(14.0, y0, 0.0, 16.0, y1, 16.0));
      return v;
   }

   @Override
   protected VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
      VoxelShape[] custom = RailShapes.at(g, p);
      if (custom != null) {
         return custom[1];
      }
      return switch (s.getValue(KIND)) {
         case FLOOR -> Shapes.or(PLATE, tallRails(s, 8.0, 32.0));
         case DECK -> Shapes.or(DECK_SLAB, tallRails(s, 0.0, 32.0));
         case RAIL -> tallRails(s, 0.0, 24.0);
         default -> this.getShape(s, g, p, c);
      };
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this) && var2 instanceof ServerLevel) {
         RiftSpireBlockEntity var6 = RiftSpireBlockEntity.near(var2, var3);
         if (var6 != null) {
            var6.structureStale();
         }
      }

      super.onRemove(var1, var2, var3, var4, var5);
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.INVISIBLE;
   }

   protected int getLightBlock(BlockState var1, BlockGetter var2, BlockPos var3) {
      return 0;
   }

   protected boolean propagatesSkylightDown(BlockState var1, BlockGetter var2, BlockPos var3) {
      return true;
   }

   protected float getShadeBrightness(BlockState var1, BlockGetter var2, BlockPos var3) {
      return 1.0F;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (var1.getValue(KIND) == RiftStructureBlock.Kind.DECK) {
         return InteractionResult.PASS;
      }

      // 2.145: the Chrono Loom's body: seat a core with one in hand, otherwise open its screen
      RiftLoomBlockEntity loom = RiftLoomBlockEntity.at(var2, var3);
      if (loom != null) {
         if (!var2.isClientSide && var4 instanceof ServerPlayer sp) {
            net.minecraft.world.item.ItemStack held = var4.getMainHandItem();
            if (held.is(ModBlocks.TEMPORAL_CORE.get())) {
               if (loom.seatCore(sp) && !var4.getAbilities().instabuild) {
                  held.shrink(1);
               }
            } else {
               sp.openMenu(loom, loom.getBlockPos());
            }
         }
         return InteractionResult.sidedSuccess(var2.isClientSide);
      }

      // 2.150: the Courier launch tube's body opens the bay's screen
      RiftCourierBlockEntity bay = CourierTube.bayAt(var2, var3);
      if (bay != null) {
         if (!var2.isClientSide && var4 instanceof ServerPlayer sp) {
            bay.enrol((net.minecraft.server.level.ServerLevel)var2);
            sp.openMenu(bay, buf -> RiftCourierMenu.write(buf, bay, (net.minecraft.server.level.ServerLevel)var2));
         }
         return InteractionResult.sidedSuccess(var2.isClientSide);
      }

      // 2.161: a Rift Gate's body says what the gate is doing (it has no screen)
      RiftGateBlockEntity gate = RiftGateBlockEntity.at(var2, var3);
      if (gate != null) {
         if (!var2.isClientSide && var4 instanceof ServerPlayer sp) {
            gate.tellStatus(sp);
         }
         return InteractionResult.sidedSuccess(var2.isClientSide);
      }

      RiftSpireBlockEntity var6 = RiftSpireBlockEntity.near(var2, var3);
      if (var6 != null) {
         if (!var6.clickable(var5.getLocation())) {
            return InteractionResult.PASS;          // 0.3.7.15: not a console, panel or screen: nothing to press here
         }
         if (!var2.isClientSide && var4 instanceof ServerPlayer var7) {
            var6.click(var7, var5.getLocation());
         }

         return InteractionResult.sidedSuccess(var2.isClientSide);
      } else {
         return openController(var2, var3, var4);
      }
   }

   static InteractionResult openController(Level var0, BlockPos var1, Player var2) {
      if (var0.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      RiftLoomBlockEntity loom = RiftLoomBlockEntity.overFloor(var0, var1);
      if (loom != null) {
         if (var2 instanceof ServerPlayer sp) {
            sp.openMenu(loom, loom.getBlockPos());
         }
         return InteractionResult.CONSUME;
      }
      RiftCourierBlockEntity bay = CourierTube.overFloor(var0, var1);
      if (bay != null) {
         if (var2 instanceof ServerPlayer sp) {
            bay.enrol((net.minecraft.server.level.ServerLevel)var0);
            sp.openMenu(bay, buf -> RiftCourierMenu.write(buf, bay, (net.minecraft.server.level.ServerLevel)var0));
         }
         return InteractionResult.CONSUME;
      }
      // 2.161: a Rift Gate has no screen: a port in its platform (or any part of its body) tells what it is doing
      RiftGateBlockEntity gate = RiftGateBlockEntity.overFloor(var0, var1);
      if (gate == null) {
         gate = RiftGateBlockEntity.at(var0, var1);
      }
      if (gate != null) {
         if (var2 instanceof ServerPlayer sp) {
            gate.tellStatus(sp);
         }
         return InteractionResult.CONSUME;
      }
      RiftSpireBlockEntity var3 = RiftSpireBlockEntity.near(var0, var1);
      if (var3 != null) {
         // 0.3.7.15: the Spire's screen opens at its outside console and the screens inside only
         if (var2 instanceof ServerPlayer var8 && var3.clickable(net.minecraft.world.phys.Vec3.atCenterOf(var1))) {
            var3.openScreen(var8);
         }

         return InteractionResult.CONSUME;
      } else {
         BlockPos var4 = RiftProjectorMultiblock.findController(var0, var1);
         if (var4 != null && var2 instanceof ServerPlayer var5 && var0.getBlockEntity(var4) instanceof RiftProjectorBlockEntity var6) {
            var6.openMenu(var5);
         }

         return InteractionResult.CONSUME;
      }
   }

   static boolean isOurs(BlockState var0) {
      return var0.is((Block)ModBlocks.RIFT_STRUCTURE.get());
   }

   public enum Kind implements StringRepresentable {
      SOLID,
      FLOOR,
      RAIL,
      STEP,
      DECK,
      DESK,
      PANEL,
      LEVER,
      BOARD;

      public String getSerializedName() {
         return this.name().toLowerCase();
      }
   }
}
