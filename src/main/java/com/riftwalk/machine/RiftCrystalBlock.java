package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RiftCrystalBlock extends Block {
   public static final MapCodec<RiftCrystalBlock> CODEC = simpleCodec(RiftCrystalBlock::new);
   public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 2);
   private static final VoxelShape[] SHAPES = new VoxelShape[]{
      Block.box(5.0, 0.0, 5.0, 11.0, 5.0, 11.0), Block.box(4.0, 0.0, 4.0, 12.0, 9.0, 12.0), Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0)
   };

   public RiftCrystalBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(SIZE, 0));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{SIZE});
   }

   protected VoxelShape getShape(BlockState var1, BlockGetter var2, BlockPos var3, CollisionContext var4) {
      return SHAPES[var1.getValue(SIZE)];
   }

   protected boolean canSurvive(BlockState var1, LevelReader var2, BlockPos var3) {
      return var2.getBlockState(var3.below()).isFaceSturdy(var2, var3.below(), Direction.UP);
   }

   protected BlockState updateShape(BlockState var1, Direction var2, BlockState var3, LevelAccessor var4, BlockPos var5, BlockPos var6) {
      return var2 == Direction.DOWN && !this.canSurvive(var1, var4, var5)
         ? Blocks.AIR.defaultBlockState()
         : super.updateShape(var1, var2, var3, var4, var5, var6);
   }

   protected boolean isRandomlyTicking(BlockState var1) {
      return true;
   }

   protected void randomTick(BlockState var1, ServerLevel var2, BlockPos var3, RandomSource var4) {
      float var5 = SkyRifts.under(SkyRifts.server(var2), var3.getX() + 0.5, var3.getZ() + 0.5, null);
      if (var5 < 0.05F) {
         if (var4.nextFloat() < 0.5F) {
            shatter(var2, var3);
         }
      } else {
         int var6 = (Integer)var1.getValue(SIZE);
         if (var6 < 2 && var4.nextFloat() < 0.6F * var5) {
            var2.setBlock(var3, (BlockState)var1.setValue(SIZE, var6 + 1), 3);
            var2.playSound(null, var3, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 0.6F, 0.7F + 0.2F * var6);
         }
      }
   }

   public static void shatter(ServerLevel var0, BlockPos var1) {
      var0.playSound(null, var1, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.8F, 0.6F);
      var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var1.getX() + 0.5, var1.getY() + 0.4, var1.getZ() + 0.5, 14, 0.25, 0.25, 0.25, 0.05);
      var0.removeBlock(var1, false);
   }

   public void animateTick(BlockState var1, Level var2, BlockPos var3, RandomSource var4) {
      if (var4.nextInt(4) == 0) {
         double var5 = 0.3 + 0.3 * ((Integer)var1.getValue(SIZE)).intValue();
         var2.addParticle(
            var4.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL,
            var3.getX() + 0.3 + var4.nextDouble() * 0.4,
            var3.getY() + var5,
            var3.getZ() + 0.3 + var4.nextDouble() * 0.4,
            0.0,
            0.02,
            0.0
         );
      }
   }
}
