package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 2.161: the Rift Gate's controller. It is the centre block of the gate's 15 x 7 Rift Frame platform, in the floor
 * layer (track and feet go over it: the opening stands on top of it), so it is drawn as a plain floor block and the
 * gate above it by its renderer. FACING is the way the gate's front face looks; the plane lies across it. It looks
 * the way whoever sets it down is looking.
 */
public class RiftGateBlock extends BaseEntityBlock {
   public static final MapCodec<RiftGateBlock> CODEC = simpleCodec(RiftGateBlock::new);
   public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

   public RiftGateBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
   }

   protected MapCodec<? extends BaseEntityBlock> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(FACING);
   }

   public BlockState getStateForPlacement(BlockPlaceContext var1) {
      return this.defaultBlockState().setValue(FACING, var1.getHorizontalDirection());
   }

   // a formed gate cannot be turned in place (its body, desk and consoles stand for one facing): a turned copy of the
   // block is another gate, which finds its own platform or says what is missing
   protected BlockState rotate(BlockState var1, Rotation var2) {
      return var1.setValue(FACING, var2.rotate(var1.getValue(FACING)));
   }

   protected BlockState mirror(BlockState var1, Mirror var2) {
      return var1.rotate(var2.getRotation(var1.getValue(FACING)));
   }

   protected RenderShape getRenderShape(BlockState var1) {
      return RenderShape.MODEL;
   }

   @Nullable
   public BlockEntity newBlockEntity(BlockPos var1, BlockState var2) {
      return new RiftGateBlockEntity(var1, var2);
   }

   @Nullable
   public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level var1, BlockState var2, BlockEntityType<T> var3) {
      return var1.isClientSide
         ? createTickerHelper(var3, ModBlockEntities.RIFT_GATE.get(), (l, p, st, be) -> be.clientTick())
         : createTickerHelper(var3, ModBlockEntities.RIFT_GATE.get(), RiftGateBlockEntity::serverTick);
   }

   public void setPlacedBy(Level var1, BlockPos var2, BlockState var3, @Nullable LivingEntity var4, ItemStack var5) {
      super.setPlacedBy(var1, var2, var3, var4, var5);
      if (var1 instanceof ServerLevel var6 && var1.getBlockEntity(var2) instanceof RiftGateBlockEntity var7) {
         Component var8 = var5.get(DataComponents.CUSTOM_NAME);
         var7.placed(var6, var8 != null ? var8.getString() : "", var4 instanceof ServerPlayer var9 ? var9 : null);
      }
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      if (!var2.isClientSide && var4 instanceof ServerPlayer var6 && var2.getBlockEntity(var3) instanceof RiftGateBlockEntity var7) {
         var7.tellStatus(var6);
      }
      return InteractionResult.sidedSuccess(var2.isClientSide);
   }

   protected void onRemove(BlockState var1, Level var2, BlockPos var3, BlockState var4, boolean var5) {
      if (!var4.is(this) && var2 instanceof ServerLevel var6 && var2.getBlockEntity(var3) instanceof RiftGateBlockEntity var7) {
         var7.dismantle(var6);
      }
      super.onRemove(var1, var2, var3, var4, var5);
   }
}
