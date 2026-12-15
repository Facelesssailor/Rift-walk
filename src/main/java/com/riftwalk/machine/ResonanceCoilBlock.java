package com.riftwalk.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

public class ResonanceCoilBlock extends Block {
   public static final MapCodec<ResonanceCoilBlock> CODEC = simpleCodec(ResonanceCoilBlock::new);
   public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

   public ResonanceCoilBlock(Properties var1) {
      super(var1);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(ACTIVE, false));
   }

   protected MapCodec<? extends Block> codec() {
      return CODEC;
   }

   protected void createBlockStateDefinition(Builder<Block, BlockState> var1) {
      var1.add(new Property[]{ACTIVE});
   }

   protected float getDestroyProgress(BlockState var1, Player var2, BlockGetter var3, BlockPos var4) {
      return var3 instanceof Level var5 && RiftProjectorMultiblock.isMachineCoil(var5, var4) ? 0.0F : super.getDestroyProgress(var1, var2, var3, var4);
   }
}
