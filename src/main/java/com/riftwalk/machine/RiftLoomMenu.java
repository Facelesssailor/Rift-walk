package com.riftwalk.machine;

import com.riftwalk.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** 2.142: the Chrono Loom's screen (status and the allow list). No slots: the core is seated by hand at the machine. */
public class RiftLoomMenu extends AbstractContainerMenu {
   private final BlockPos pos;

   public RiftLoomMenu(int var1, Inventory var2, RegistryFriendlyByteBuf var3) {
      this(var1, var2, var3.readBlockPos());
   }

   public RiftLoomMenu(int var1, Inventory var2, BlockPos var3) {
      super((MenuType)ModMenus.RIFT_LOOM.get(), var1);
      this.pos = var3;
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public ItemStack quickMoveStack(Player var1, int var2) {
      return ItemStack.EMPTY;
   }

   public boolean stillValid(Player var1) {
      // 2.149 (review B14): the body reaches 8.5 blocks from the centre; 8 shut the screen for anyone at a corner
      return var1.distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5) < 14.0 * 14.0
         && var1.level().getBlockEntity(this.pos) instanceof RiftLoomBlockEntity;
   }
}
