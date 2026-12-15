package com.riftwalk.machine;

import com.riftwalk.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 2.149: the Courier Bay's own screen (it used to borrow the two-row chest screen). Top row the outbox, second row
 * the inbox (take only), and beside them the network: this bay's name, every other bay by name, SEND, REQUEST, AUTO.
 */
public class RiftCourierMenu extends AbstractContainerMenu {
   /** One line of the destination list, as sent to the client when the screen opens. */
   public record Entry(String name, String far, GlobalPos at) {
   }

   public static final int SLOT_X = 8, OUT_Y = 30, IN_Y = 62, INV_Y = 96;
   private final Container bay;
   private final BlockPos pos;
   private final List<Entry> entries;

   public RiftCourierMenu(int var1, Inventory var2, RegistryFriendlyByteBuf var3) {
      this(var1, var2, new SimpleContainer(18), var3.readBlockPos(), read(var3));
   }

   public RiftCourierMenu(int var1, Inventory var2, Container var3, BlockPos var4, List<Entry> var5) {
      super((MenuType)ModMenus.RIFT_COURIER.get(), var1);
      this.bay = var3;
      this.pos = var4;
      this.entries = var5;
      var3.startOpen(var2.player);
      for (int var6 = 0; var6 < 9; var6++) {
         this.addSlot(new Slot(var3, var6, SLOT_X + var6 * 18, OUT_Y) {
            public boolean mayPlace(ItemStack var1x) {
               return !(var3 instanceof RiftCourierBlockEntity var2x) || var2x.outboxOpen();
            }
         });
      }
      for (int var7 = 0; var7 < 9; var7++) {
         this.addSlot(new Slot(var3, 9 + var7, SLOT_X + var7 * 18, IN_Y) {
            public boolean mayPlace(ItemStack var1x) {
               return false;         // the inbox is filled by arriving parcels only
            }
         });
      }
      for (int var8 = 0; var8 < 3; var8++) {
         for (int var9 = 0; var9 < 9; var9++) {
            this.addSlot(new Slot(var2, 9 + var8 * 9 + var9, SLOT_X + var9 * 18, INV_Y + var8 * 18));
         }
      }
      for (int var10 = 0; var10 < 9; var10++) {
         this.addSlot(new Slot(var2, var10, SLOT_X + var10 * 18, INV_Y + 58));
      }
   }

   /** What the server writes when it opens the screen: where the bay is, and the other bays. */
   public static void write(RegistryFriendlyByteBuf var0, RiftCourierBlockEntity var1, ServerLevel var2) {
      var0.writeBlockPos(var1.getBlockPos());
      List<CourierNetwork.Bay> var3 = var1.others(var2);
      int var4 = Math.min(var3.size(), 200);
      var0.writeVarInt(var4);
      for (int var5 = 0; var5 < var4; var5++) {
         CourierNetwork.Bay var6 = var3.get(var5);
         var0.writeUtf(var6.name(), 64);
         var0.writeUtf(var1.farTo(var6.at()), 64);
         var0.writeResourceLocation(var6.at().dimension().location());
         var0.writeBlockPos(var6.at().pos());
      }
   }

   private static List<Entry> read(RegistryFriendlyByteBuf var0) {
      List<Entry> var1 = new ArrayList<>();
      int var2 = var0.readVarInt();
      for (int var3 = 0; var3 < var2; var3++) {
         String var4 = var0.readUtf(64), var5 = var0.readUtf(64);
         ResourceLocation var6 = var0.readResourceLocation();
         var1.add(new Entry(var4, var5, GlobalPos.of(ResourceKey.create(Registries.DIMENSION, var6), var0.readBlockPos())));
      }
      return var1;
   }

   public BlockPos getPos() {
      return this.pos;
   }

   public List<Entry> entries() {
      return this.entries;
   }

   public ItemStack quickMoveStack(Player var1, int var2) {
      ItemStack var3 = ItemStack.EMPTY;
      Slot var4 = this.slots.get(var2);
      if (var4.hasItem()) {
         ItemStack var5 = var4.getItem();
         var3 = var5.copy();
         if (var2 < 18) {
            if (!this.moveItemStackTo(var5, 18, this.slots.size(), true)) {
               return ItemStack.EMPTY;
            }
         } else if (!this.moveItemStackTo(var5, 0, 9, false)) {       // from the player: into the outbox only
            return ItemStack.EMPTY;
         }
         if (var5.isEmpty()) {
            var4.setByPlayer(ItemStack.EMPTY);
         } else {
            var4.setChanged();
         }
      }
      return var3;
   }

   public boolean stillValid(Player var1) {
      return this.bay.stillValid(var1);
   }

   public void removed(Player var1) {
      super.removed(var1);
      this.bay.stopOpen(var1);
   }
}
