package com.riftwalk.mixin.create;

import com.riftwalk.compat.create.MachineGoggles;
import com.riftwalk.machine.RiftCourierBlockEntity;
import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftGateBlockEntity;
import com.riftwalk.machine.RiftLanceBlockEntity;
import com.riftwalk.machine.RiftLoomBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.WardConsoleBlockEntity;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 2.167: with Create, Engineer's Goggles read every Rift Walk machine: its status in the words its consoles use.
 * (A mixin, so the machines themselves need nothing from Create when it is not installed.)
 */
@Mixin(value = {
   RiftGateBlockEntity.class, RiftLoomBlockEntity.class, RiftCourierBlockEntity.class, RiftSpireBlockEntity.class, RiftDestabilizerBlockEntity.class,
   RiftProjectorBlockEntity.class, WardConsoleBlockEntity.class, RiftLanceBlockEntity.class
}, remap = false)
public abstract class MachineGogglesMixin implements IHaveGoggleInformation {
   @Override
   public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
      return MachineGoggles.add((BlockEntity)(Object)this, tooltip);
   }
}
