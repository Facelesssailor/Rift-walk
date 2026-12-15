package com.riftwalk.machine;

import com.riftwalk.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RiftEstopBlockEntity extends BlockEntity {
   private long pressedAt = -4611686018427387904L;
   private long lockUntil = -4611686018427387904L;
   private boolean live;

   public boolean isLive() {
      return this.live;
   }

   public void serverTick() {
      if (this.level != null && this.level.getGameTime() % 10L == 0L) {
         RiftProjectorBlockEntity var1 = RiftPanelBlock.controller(this.level, this.worldPosition);
         boolean var2 = var1 != null && var1.isFormed() && !var1.isBreakerOpen();
         long var3 = var1 != null ? var1.getEstopUntil() : this.lockUntil;
         if (var2 != this.live || var3 != this.lockUntil) {
            this.live = var2;
            this.lockUntil = var3;
            this.sync();
         }
      }
   }

   public RiftEstopBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_ESTOP.get(), var1, var2);
   }

   public long getPressedAt() {
      return this.pressedAt;
   }

   public long getLockUntil() {
      return this.lockUntil;
   }

   void pressed(long var1) {
      this.pressedAt = var1;
      this.sync();
   }

   void lockedUntil(long var1) {
      this.lockUntil = var1;
      this.sync();
   }

   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putLong("Pressed", this.pressedAt);
      var1.putLong("Lock", this.lockUntil);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      if (var1.contains("Pressed")) {
         this.pressedAt = var1.getLong("Pressed");
      }

      if (var1.contains("Lock")) {
         this.lockUntil = var1.getLong("Lock");
      }

      this.live = var1.getBoolean("Live");
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = new CompoundTag();
      var2.putLong("Pressed", this.pressedAt);
      var2.putLong("Lock", this.lockUntil);
      var2.putBoolean("Live", this.live);
      return var2;
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }
}
