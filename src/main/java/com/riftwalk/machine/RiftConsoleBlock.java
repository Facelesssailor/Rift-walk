package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftConsoleBlock extends Block {
   public static final MapCodec<RiftConsoleBlock> CODEC = simpleCodec(RiftConsoleBlock::new);
   public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
   public static final BooleanProperty COVER_OPEN = BooleanProperty.create("cover_open");
   private static final VoxelShape SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0), Block.box(2.0, 11.0, 11.0, 14.0, 19.0, 13.0));

   public RiftConsoleBlock(Properties var1) {
      super(var1);
      this.registerDefaultState(
         (BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH)).setValue(COVER_OPEN, false)
      );
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{FACING, COVER_OPEN});
   }

   public BlockState getStateForPlacement(BlockPlaceContext var1) {
      return (BlockState)this.defaultBlockState().setValue(FACING, var1.getHorizontalDirection().getOpposite());
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return SHAPE;
   }

   private static Vec3 modelSpace(BlockState var0, BlockPos var1, Vec3 var2) {
      double var3 = var2.x - var1.getX();
      double var5 = var2.y - var1.getY();
      double var7 = var2.z - var1.getZ();

      return switch ((Direction)var0.getValue(FACING)) {
         case EAST -> new Vec3(var7, var5, 1.0 - var3);
         case SOUTH -> new Vec3(1.0 - var3, var5, 1.0 - var7);
         case WEST -> new Vec3(1.0 - var7, var5, var3);
         default -> new Vec3(var3, var5, var7);
      };
   }

   private static boolean onButton(BlockState var0, BlockPos var1, Vec3 var2) {
      Vec3 var3 = modelSpace(var0, var1, var2);
      return var3.y > 0.6 && var3.x > 0.0625 && var3.x < 0.5625 && var3.z < 0.59375;
   }

   protected InteractionResult useWithoutItem(BlockState var1, Level var2, BlockPos var3, Player var4, BlockHitResult var5) {
      boolean var6 = onButton(var1, var3, var5.getLocation());
      if (var2.isClientSide) {
         return InteractionResult.SUCCESS;
      }

      boolean var7 = (Boolean)var1.getValue(COVER_OPEN);
      if (var4.isShiftKeyDown()) {
         if (var7) {
            var2.setBlock(var3, (BlockState)var1.setValue(COVER_OPEN, false), 3);
            var2.playSound(null, var3, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 1.4F);
         }

         return InteractionResult.CONSUME;
      } else {
         if (!var6) {
            return RiftStructureBlock.openController(var2, var3, var4);
         }

         if (!var7) {
            var2.setBlock(var3, (BlockState)var1.setValue(COVER_OPEN, true), 3);
            var2.playSound(null, var3, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8F, 1.4F);
            TimeBubble.bar(var4, Component.translatable("ui.riftwalk.console.armed").withStyle(ChatFormatting.GOLD));
            return InteractionResult.CONSUME;
         }

         var2.playSound(null, var3, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.6F);
         BlockPos var8 = RiftProjectorMultiblock.findController(var2, var3);
         if (var8 != null && var2.getBlockEntity(var8) instanceof RiftProjectorBlockEntity var9 && var4 instanceof ServerPlayer var10) {
            if (var9.getState() == RiftProjectorBlockEntity.State.IDLE) {
               if (var9.tryOpen(var10)) {
                  var2.playSound(null, var3, (SoundEvent)SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
                  TimeBubble.bar(var10, Component.translatable("ui.riftwalk.console.launch").withStyle(ChatFormatting.AQUA));
               }
            } else {
               var9.beginClose();
               TimeBubble.bar(var10, Component.translatable("ui.riftwalk.console.shutdown").withStyle(ChatFormatting.GOLD));
            }
         }

         return InteractionResult.CONSUME;
      }
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isStationPart(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }
}
