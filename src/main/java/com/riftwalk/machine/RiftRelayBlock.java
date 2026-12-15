package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 2.170: the Rift Relay, the heart of a control room. Use a Rift Shard tuned to a machine on it to bind it: from then
 * on the machine's every channel is on the Redstone Link network round the relay, at any distance and from any
 * dimension, and the machine's chunk is kept loaded while the relay is. Consoles stamped with that machine's designs
 * (a tuned shard used on a console) work it from here; Display Links on the relay read it, and the whole network.
 */
public class RiftRelayBlock extends BaseEntityBlock {
   public static final MapCodec<RiftRelayBlock> CODEC = simpleCodec(RiftRelayBlock::new);
   public static final BooleanProperty LIT = BooleanProperty.create("lit");
   private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0), Block.box(3.0, 4.0, 3.0, 13.0, 11.0, 13.0), Block.box(6.0, 11.0, 6.0, 10.0, 16.0, 10.0));

   public RiftRelayBlock(Properties p) {
      super(p);
      this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
   }

   @Override
   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
      b.add(LIT);
   }

   @Override
   protected RenderShape getRenderShape(BlockState s) {
      return RenderShape.MODEL;
   }

   @Override
   protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
      return SHAPE;
   }

   @Nullable
   @Override
   public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
      return new RiftRelayBlockEntity(p, s);
   }

   @Nullable
   @Override
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
      return l.isClientSide ? null : createTickerHelper(t, ModBlockEntities.RIFT_RELAY.get(), RiftRelayBlockEntity::serverTick);
   }

   @Override
   protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
      if (!held.is(ModBlocks.RIFT_SHARD.get()) || RiftChannels.tunedTo(held) == null) {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      }
      if (!l.isClientSide && l.getBlockEntity(p) instanceof RiftRelayBlockEntity be && pl instanceof ServerPlayer sp) {
         be.bind(sp, held);
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
   }

   @Override
   protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
      if (!l.isClientSide && l.getBlockEntity(p) instanceof RiftRelayBlockEntity be && pl instanceof ServerPlayer sp) {
         be.tell(sp);
      }
      return InteractionResult.sidedSuccess(l.isClientSide);
   }

   @Override
   protected void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moving) {
      if (!s.is(now.getBlock()) && l instanceof ServerLevel sl && l.getBlockEntity(p) instanceof RiftRelayBlockEntity be) {
         be.release(sl);
      }
      super.onRemove(s, l, p, now, moving);
   }
}
