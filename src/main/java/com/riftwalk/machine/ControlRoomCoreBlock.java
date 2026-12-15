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

/** 3.2: the Control Room Core (see ControlRoomCoreBlockEntity). Lit while any bay's machine answers. */
public class ControlRoomCoreBlock extends BaseEntityBlock {
   public static final MapCodec<ControlRoomCoreBlock> CODEC = simpleCodec(ControlRoomCoreBlock::new);
   public static final BooleanProperty LIT = BooleanProperty.create("lit");
   private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0), Block.box(3.0, 4.0, 3.0, 13.0, 11.0, 13.0), Block.box(6.0, 11.0, 6.0, 10.0, 16.0, 10.0));

   public ControlRoomCoreBlock(Properties p) {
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
      return new ControlRoomCoreBlockEntity(p, s);
   }

   @Nullable
   @Override
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
      return l.isClientSide ? null : createTickerHelper(t, ModBlockEntities.CONTROL_ROOM_CORE.get(), ControlRoomCoreBlockEntity::serverTick);
   }

   @Override
   protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
      if (!held.is(ModBlocks.RIFT_SHARD.get()) || RiftChannels.tunedTo(held) == null) {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      }
      if (!l.isClientSide && l.getBlockEntity(p) instanceof ControlRoomCoreBlockEntity be && pl instanceof ServerPlayer sp) {
         be.useShard(sp, held);
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
   }

   @Override
   protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
      if (!l.isClientSide && l.getBlockEntity(p) instanceof ControlRoomCoreBlockEntity be && pl instanceof ServerPlayer sp) {
         // 0.3.7.1: a core with no room yet builds it (after something was in the way, or after a sneak-place)
         if (!be.isBuilt() && !sp.isShiftKeyDown() && l instanceof ServerLevel sl) {
            be.placeRoom(sl, sp);
            return InteractionResult.SUCCESS;
         }
         // 3.4: sneaking, it silences every machine's horn (the supervisor's SILENCE)
         if (sp.isShiftKeyDown()) {
            be.silenceAll(sp);
         } else {
            be.tell(sp);
         }
      }
      return InteractionResult.sidedSuccess(l.isClientSide);
   }

   /**
    * 0.3.7.1 (owner: survival players could craft a core but only the creative Builder Stick built a room; "Sure as
    * that"): placed by a player, the core builds its room round itself, facing the way they look, as the Builder Stick's
    * Control room mode does. Sneak-placed, it stays a bare core until it is right-clicked.
    */
   @Override
   public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
      super.setPlacedBy(l, p, s, placer, stack);
      if (l instanceof ServerLevel sl && placer instanceof ServerPlayer sp && l.getBlockEntity(p) instanceof ControlRoomCoreBlockEntity be) {
         be.setPlacedFacing(sp.getDirection());
         if (!sp.isShiftKeyDown()) {
            be.placeRoom(sl, sp);
         }
      }
   }

   @Override
   protected void onRemove(BlockState s, Level l, BlockPos p, BlockState now, boolean moving) {
      if (!s.is(now.getBlock()) && l instanceof ServerLevel sl && l.getBlockEntity(p) instanceof ControlRoomCoreBlockEntity be) {
         be.releaseAll(sl);
      }
      super.onRemove(s, l, p, now, moving);
   }
}
