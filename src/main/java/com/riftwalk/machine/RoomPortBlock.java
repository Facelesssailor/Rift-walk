package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 3.2: a Control Room Port, in a control room's back wall (one in each bay's, one by the entrance; the back wall never
 * moves, so cable laid behind the room is never in a new bay's way). Rift Cable from any port to a machine gives the
 * machine a bay. Use it to see its bay's machine; sneak-use it twice to take the machine out. A tuned shard used on it
 * is the same as on the core. Lit while its bay's machine answers.
 */
public class RoomPortBlock extends Block {
   public static final BooleanProperty LIT = BooleanProperty.create("lit");

   public RoomPortBlock(Properties p) {
      super(p);
      this.registerDefaultState(this.stateDefinition.any().setValue(LIT, false));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
      b.add(LIT);
   }

   @Override
   protected ItemInteractionResult useItemOn(ItemStack held, BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult hit) {
      if (!held.is(ModBlocks.RIFT_SHARD.get()) || RiftChannels.tunedTo(held) == null) {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      }
      if (!l.isClientSide && pl instanceof ServerPlayer sp) {
         ControlRoomCoreBlockEntity be = ControlRoomCoreBlockEntity.forPort(l, p);
         if (be != null) {
            be.useShard(sp, held);
         } else {
            TimeBubble.bar(sp, Component.translatable("ui.riftwalk.room.no_core"));
         }
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
   }

   @Override
   protected InteractionResult useWithoutItem(BlockState s, Level l, BlockPos p, Player pl, BlockHitResult hit) {
      if (!l.isClientSide && pl instanceof ServerPlayer sp) {
         ControlRoomCoreBlockEntity be = ControlRoomCoreBlockEntity.forPort(l, p);
         if (be != null) {
            be.usePort(sp, p, sp.isShiftKeyDown());
         } else {
            TimeBubble.bar(sp, Component.translatable("ui.riftwalk.room.no_core"));
         }
      }
      return InteractionResult.sidedSuccess(l.isClientSide);
   }
}
