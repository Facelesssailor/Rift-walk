package com.riftwalk.machine;

import com.riftwalk.registry.ModMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** 2.148: the Rift Control Desk's screen. No slots; the desk only works out its lamps while a screen is open on it. */
public class RiftControlDeskMenu extends AbstractContainerMenu {
   private final BlockPos pos;
   @Nullable
   private final RiftControlDeskBlockEntity desk;

   public RiftControlDeskMenu(int var1, Inventory var2, RegistryFriendlyByteBuf var3) {
      this(var1, var2, var3.readBlockPos(), null);
   }

   public RiftControlDeskMenu(int var1, Inventory var2, BlockPos var3, @Nullable RiftControlDeskBlockEntity var4) {
      super((MenuType)ModMenus.RIFT_CONTROL_DESK.get(), var1);
      this.pos = var3;
      this.desk = var4;
      if (var4 != null) {
         var4.watchers++;
      }
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public void removed(Player var1) {
      super.removed(var1);
      if (this.desk != null) {
         this.desk.watchers = Math.max(0, this.desk.watchers - 1);
      }
   }

   public ItemStack quickMoveStack(Player var1, int var2) {
      return ItemStack.EMPTY;
   }

   public boolean stillValid(Player var1) {
      // 2.149 (review D3): the same desk, not just a desk: one re-stood by its machine has a new block entity that
      // nobody is watching, so the screen shuts and is opened again
      return var1.distanceToSqr(this.pos.getX() + 0.5, this.pos.getY() + 0.5, this.pos.getZ() + 0.5) < 64.0
         && var1.level().getBlockEntity(this.pos) instanceof RiftControlDeskBlockEntity var2 && (this.desk == null || var2 == this.desk);
   }
}
