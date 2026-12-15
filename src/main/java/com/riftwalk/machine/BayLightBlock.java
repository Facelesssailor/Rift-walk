package com.riftwalk.machine;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** 3.4: the light over a control room bay: warm while all is well, red while the bay's machine has an alarm on. */
public class BayLightBlock extends Block {
   public static final BooleanProperty ALARM = BooleanProperty.create("alarm");

   public BayLightBlock(Properties p) {
      super(p);
      this.registerDefaultState(this.stateDefinition.any().setValue(ALARM, false));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> b) {
      b.add(ALARM);
   }
}
