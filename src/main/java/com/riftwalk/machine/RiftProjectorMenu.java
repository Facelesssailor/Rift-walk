package com.riftwalk.machine;

import com.riftwalk.network.OpenRiftScreenPayload;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class RiftProjectorMenu extends AbstractContainerMenu {
   public static final int FUEL_X = 9;
   public static final int FUEL_Y = 110;
   public static final int INV_X = 44;
   public static final int INV_Y = 140;
   @Nullable
   private final RiftProjectorBlockEntity be;
   private final BlockPos pos;
   private final ContainerData data;
   private final ContainerLevelAccess access;
   private final List<OpenRiftScreenPayload.DimOption> dims;

   public RiftProjectorMenu(int var1, Inventory var2, RegistryFriendlyByteBuf var3) {
      this(var1, var2, readPos(var3, var2), new SimpleContainerData(3), readDims(var3));
   }

   public RiftProjectorMenu(int var1, Inventory var2, RiftProjectorBlockEntity var3, ContainerData var4) {
      this(var1, var2, var3, var4, List.of());
   }

   private RiftProjectorMenu(int var1, Inventory var2, @Nullable RiftProjectorBlockEntity var3, ContainerData var4, List<OpenRiftScreenPayload.DimOption> var5) {
      super((MenuType)ModMenus.RIFT_PROJECTOR.get(), var1);
      this.be = var3;
      this.pos = var3 != null ? var3.getBlockPos() : BlockPos.ZERO;
      this.data = var4;
      this.dims = var5;
      this.access = var3 != null && var3.getLevel() != null ? ContainerLevelAccess.create(var3.getLevel(), var3.getBlockPos()) : ContainerLevelAccess.NULL;
      ItemStackHandler var6 = var3 != null ? var3.getFuel() : new ItemStackHandler(1);
      this.addSlot(new SlotItemHandler(var6, 0, 9, 110));

      for (int var7 = 0; var7 < 3; var7++) {
         for (int var8 = 0; var8 < 9; var8++) {
            this.addSlot(new Slot(var2, var8 + var7 * 9 + 9, 44 + var8 * 18, 140 + var7 * 18));
         }
      }

      for (int var9 = 0; var9 < 9; var9++) {
         this.addSlot(new Slot(var2, var9, 44 + var9 * 18, 198));
      }

      this.addDataSlots(var4);
   }

   private static RiftProjectorBlockEntity readPos(RegistryFriendlyByteBuf var0, Inventory var1) {
      BlockPos var2 = var0.readBlockPos();
      return var1.player.level().getBlockEntity(var2) instanceof RiftProjectorBlockEntity var3 ? var3 : null;
   }

   private static List<OpenRiftScreenPayload.DimOption> readDims(RegistryFriendlyByteBuf var0) {
      int var1 = var0.readVarInt();
      ArrayList var2 = new ArrayList(var1);

      for (int var3 = 0; var3 < var1; var3++) {
         var2.add((OpenRiftScreenPayload.DimOption)OpenRiftScreenPayload.DimOption.STREAM_CODEC.decode(var0));
      }

      return var2;
   }

   @Nullable
   public RiftProjectorBlockEntity getBlockEntity() {
      return this.be;
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public List<OpenRiftScreenPayload.DimOption> getDims() {
      return this.dims;
   }

   public int energyK() {
      return this.data.get(0);
   }

   public int capacityK() {
      return Math.max(1, this.data.get(1));
   }

   public int openCostK() {
      return this.data.get(2);
   }

   public boolean stillValid(Player var1) {
      return stillValid(this.access, var1, (Block)ModBlocks.RIFT_PROJECTOR.get());
   }

   public ItemStack quickMoveStack(Player var1, int var2) {
      Slot var3 = (Slot)this.slots.get(var2);
      if (!var3.hasItem()) {
         return ItemStack.EMPTY;
      }

      ItemStack var4 = var3.getItem();
      ItemStack var5 = var4.copy();
      if (var2 == 0) {
         if (!this.moveItemStackTo(var4, 1, 37, true)) {
            return ItemStack.EMPTY;
         }
      } else {
         if (RiftProjectorBlockEntity.fuelValue(var4) <= 0) {
            return ItemStack.EMPTY;
         }

         if (!this.moveItemStackTo(var4, 0, 1, false)) {
            return ItemStack.EMPTY;
         }
      }

      if (var4.isEmpty()) {
         var3.setByPlayer(ItemStack.EMPTY);
      } else {
         var3.setChanged();
      }

      return var5;
   }
}
