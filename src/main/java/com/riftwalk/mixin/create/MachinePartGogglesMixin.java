package com.riftwalk.mixin.create;

import com.riftwalk.compat.MachineLines;
import com.riftwalk.machine.LinkHost;
import com.riftwalk.machine.RiftDestabilizerPartBlock;
import com.riftwalk.machine.RiftStructureBlock;
import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** 2.167: looking at any part of a machine's body with goggles reads the machine itself. */
@Mixin(value = {RiftStructureBlock.class, RiftDestabilizerPartBlock.class}, remap = false)
public abstract class MachinePartGogglesMixin implements IProxyHoveringInformation {
   @Override
   public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
      LinkHost h = MachineLines.find(level, pos);
      return h != null ? h.linkPos() : pos;
   }
}
