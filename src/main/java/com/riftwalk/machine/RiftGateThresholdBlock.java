package com.riftwalk.machine;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 2.161: what fills a Rift Gate's opening, one block thick, in its plane: nothing you can see, touch or stand on. It
 * is there whenever the gate is formed, open or sealed, and a sealed gate is walked through like air: the crossing is
 * done by the gate's controller, which watches which side of the plane things are on (RiftGateBlockEntity).
 *
 * It exists as a block so that stage 2 can give it to Create as a portal for train track
 * (PortalTrackProvider.REGISTRY takes a block, not a state: docs/references/rift_gate.md 1.7). For that it must stay
 * put when the gate seals, sit at the track's own height in the opening's bottom row, and never be swapped for
 * another block while the gate stands: Create turns a portal track to air the moment its neighbour stops being one.
 *
 * Nothing takes its place: not a placed block, not a fluid (it says it is a liquid container that takes none, which
 * is what stops flowing water washing it out), not a piston. It cannot be picked or broken by hand.
 */
public class RiftGateThresholdBlock extends Block implements LiquidBlockContainer {
   public RiftGateThresholdBlock(Properties var1) {
      super(var1);
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.INVISIBLE;
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return Shapes.empty();
   }

   protected boolean canBeReplaced(BlockState var1, BlockPlaceContext var2) {
      return false;
   }

   protected boolean canBeReplaced(BlockState var1, Fluid var2) {
      return false;
   }

   public boolean canPlaceLiquid(@Nullable Player var1, BlockGetter var2, BlockPos var3, BlockState var4, Fluid var5) {
      return false;
   }

   public boolean placeLiquid(LevelAccessor var1, BlockPos var2, BlockState var3, FluidState var4) {
      return false;
   }

   protected boolean propagatesSkylightDown(BlockState var1, BlockGetter var2, BlockPos var3) {
      return true;
   }

   protected float getShadeBrightness(BlockState var1, BlockGetter var2, BlockPos var3) {
      return 1.0F;
   }

   public ItemStack getCloneItemStack(LevelReader var1, BlockPos var2, BlockState var3) {
      return ItemStack.EMPTY;
   }
}
