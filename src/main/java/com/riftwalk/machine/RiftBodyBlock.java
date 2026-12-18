package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 0.3.7.9: one cell of a machine's drawn body. Unseen; what can be touched in it is read off the machine's model
 * ({@link ModelBody}). It is its own block, apart from rift_structure, so nothing a machine does with its own floors,
 * rails and desks ever mistakes it for one of them. It can be built over: a block placed in its cell takes the cell
 * (so a machine can be walled in or panelled close), and a machine's own parts do the same.
 */
public class RiftBodyBlock extends Block {
   public RiftBodyBlock(Properties p) {
      super(p);
   }

   @Override
   protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
      // 0.3.7.12 (owner: "Interactable panels are not able to be accessed because the collision box is surrounding
      // it"): the body stops a walker, not the crosshair. With an outline it was what a click landed on, in front of
      // the desk, lever or panel behind it. It has none now, so a click goes through to the part that is drawn there
      return net.minecraft.world.phys.shapes.Shapes.empty();
   }

   @Override
   protected VoxelShape getCollisionShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
      return ModelBody.at(g, p);
   }

   @Override
   protected RenderShape getRenderShape(BlockState s) {
      return RenderShape.INVISIBLE;
   }

   @Override
   protected int getLightBlock(BlockState s, BlockGetter g, BlockPos p) {
      return 0;
   }

   @Override
   protected boolean propagatesSkylightDown(BlockState s, BlockGetter g, BlockPos p) {
      return true;
   }

   @Override
   protected float getShadeBrightness(BlockState s, BlockGetter g, BlockPos p) {
      return 1.0F;
   }
}
