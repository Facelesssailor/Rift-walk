package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RiftDisplayBlockEntity extends BlockEntity {
   public static final int PAGES = 4;
   private int page;
   private BlockPos controllerCache;
   private long nextLookup;

   public RiftDisplayBlockEntity(BlockEntityType<?> var1, BlockPos var2, BlockState var3) {
      super(var1, var2, var3);
   }

   public int getPage() {
      return this.page;
   }

   public void flip(int var1) {
      this.page = Math.floorMod(this.page + var1, 4);
      this.setChanged();
      if (this.level != null) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   public RiftProjectorBlockEntity controller() {
      if (this.level == null) {
         return null;
      }

      if (this.controllerCache != null && this.level.getBlockEntity(this.controllerCache) instanceof RiftProjectorBlockEntity var4) {
         return var4;
      }

      long var1 = this.level.getGameTime();
      if (var1 < this.nextLookup) {
         return null;
      }

      this.nextLookup = var1 + 60L;
      RiftProjectorBlockEntity var3 = RiftPanelBlock.controller(this.level, this.worldPosition);
      this.controllerCache = var3 != null ? var3.getBlockPos() : null;
      return var3;
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putInt("Page", this.page);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.page = var1.getInt("Page");
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = new CompoundTag();
      var2.putInt("Page", this.page);
      return var2;
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }
}
