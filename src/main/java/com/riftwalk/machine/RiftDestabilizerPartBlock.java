package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftDestabilizerPartBlock extends Block {
   public static final EnumProperty<RiftDestabilizerPartBlock.Kind> KIND = EnumProperty.create("kind", RiftDestabilizerPartBlock.Kind.class);
   public static final IntegerProperty CORNER = IntegerProperty.create("corner", 0, 3);
   private static final VoxelShape SLAB = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
   private static final VoxelShape POST = Shapes.or(SLAB, Block.box(3.0, 8.0, 3.0, 13.0, 29.0, 13.0));
   private static final VoxelShape PEDESTAL = Shapes.or(SLAB, Block.box(4.0, 8.0, 4.0, 12.0, 16.0, 12.0));
   private static final VoxelShape PEDESTAL_UPPER = Shapes.block();
   // 2.108 overload desk: cabinet on the deck slab, and the sloped top that rises into the cell above (axis 0 = N/S)
   private static final VoxelShape[] PANEL = new VoxelShape[]{
      Shapes.or(SLAB, Block.box(1.0, 8.0, 4.0, 15.0, 16.0, 12.0)), Shapes.or(SLAB, Block.box(4.0, 8.0, 1.0, 12.0, 16.0, 15.0))
   };
   private static final VoxelShape[] PANEL_UPPER = new VoxelShape[]{Block.box(1.0, 0.0, 3.0, 15.0, 7.0, 13.0), Block.box(3.0, 0.0, 1.0, 13.0, 7.0, 15.0)};
   private static final VoxelShape[] COLUMNS = new VoxelShape[]{
      Block.box(2.0, 0.0, 2.0, 7.0, 16.0, 7.0),
      Block.box(9.0, 0.0, 2.0, 14.0, 16.0, 7.0),
      Block.box(2.0, 0.0, 9.0, 7.0, 16.0, 14.0),
      Block.box(9.0, 0.0, 9.0, 14.0, 16.0, 14.0)
   };

   public RiftDestabilizerPartBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(KIND, RiftDestabilizerPartBlock.Kind.TOWER)).setValue(CORNER, 0)
      );
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{KIND, CORNER});
   }

   @Nullable
   public static RiftDestabilizerBlockEntity controllerOf(BlockGetter var0, BlockPos var1) {
      for (int var2 = 0; var2 <= 6; var2++) {
         int var3 = var2 == 0 ? 2 : 0;

         for (int var4 = -var3; var4 <= var3; var4++) {
            for (int var5 = -var3; var5 <= var3; var5++) {
               BlockPos var6 = var1.offset(var4, -var2, var5);
               if (var0.getBlockState(var6).is((Block)ModBlocks.RIFT_DESTABILIZER.get())
                  && var0.getBlockEntity(var6) instanceof RiftDestabilizerBlockEntity var7) {
                  return var7;
               }
            }
         }
      }

      return null;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      // 0.3.7.9 (the hitbox pass on desks): the desk pedestal, its panel and the frame's legs are the shape the model
      // draws in their cell, where the model answers for it
      RiftDestabilizerPartBlock.Kind kind0 = var1.getValue(KIND);
      if (kind0 != RiftDestabilizerPartBlock.Kind.TOWER && kind0 != RiftDestabilizerPartBlock.Kind.DECK) {
         VoxelShape drawn = ModelBody.peek(var2, var3);
         if (drawn != null) {
            return drawn;
         }
      }
      return switch ((RiftDestabilizerPartBlock.Kind)var1.getValue(KIND)) {
         case TOWER -> Shapes.block();
         default -> POST;
         case FRAME -> COLUMNS[var1.getValue(CORNER)];
         case DECK -> SLAB;
         case PEDESTAL -> PEDESTAL;
         case PEDESTAL_UPPER -> PEDESTAL_UPPER;
         case PANEL -> PANEL[Math.min(1, var1.getValue(CORNER))];
         case PANEL_UPPER -> PANEL_UPPER[Math.min(1, var1.getValue(CORNER))];
      };
   }

   protected VoxelShape getBlockSupportShape(BlockState var1, BlockGetter var2, BlockPos var3) {
      RiftDestabilizerPartBlock.Kind var4 = (RiftDestabilizerPartBlock.Kind)var1.getValue(KIND);
      return var4 != RiftDestabilizerPartBlock.Kind.PEDESTAL && var4 != RiftDestabilizerPartBlock.Kind.PEDESTAL_UPPER
         ? super.getBlockSupportShape(var1, var2, var3)
         : Shapes.block();
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      RiftDestabilizerPartBlock.Kind var7 = (RiftDestabilizerPartBlock.Kind)var1.getValue(KIND);
      if (var7 == RiftDestabilizerPartBlock.Kind.PANEL || var7 == RiftDestabilizerPartBlock.Kind.PANEL_UPPER) {
         if (var2.isClientSide) {
            return InteractionResult.SUCCESS;
         }
         RiftDestabilizerBlockEntity var8 = controllerOf(var2, var7 == RiftDestabilizerPartBlock.Kind.PANEL_UPPER ? var3.below() : var3);
         if (var8 != null) {
            var8.panelClick(var4, var5.getLocation());
         }
         return InteractionResult.CONSUME;
      }
      if (var1.getValue(KIND) != RiftDestabilizerPartBlock.Kind.BREAKER && var1.getValue(KIND) != RiftDestabilizerPartBlock.Kind.ESTOP) {
         return InteractionResult.PASS;
      }

      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      RiftDestabilizerBlockEntity var6 = controllerOf(var2, var3);
      if (var6 != null) {
         if (var1.getValue(KIND) == RiftDestabilizerPartBlock.Kind.BREAKER) {
            var6.throwBreaker(var4);
         } else {
            var6.emergencyStop();
         }
      }

      return InteractionResult.CONSUME;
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

   public enum Kind implements StringRepresentable {
      TOWER,
      BREAKER,
      ESTOP,
      FRAME,
      DECK,
      PEDESTAL,
      PEDESTAL_UPPER,
      PANEL,
      PANEL_UPPER;

      public String getSerializedName() {
         return this.name().toLowerCase();
      }
   }
}
