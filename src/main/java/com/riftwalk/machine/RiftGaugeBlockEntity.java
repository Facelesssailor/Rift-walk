package com.riftwalk.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RiftGaugeBlockEntity extends BlockEntity {
   private BlockPos controllerCache;
   private long nextLookup;
   private int lastSignal;
   public float shown;
   public float shownPrev;

   public RiftGaugeBlockEntity(BlockEntityType<?> var1, BlockPos var2, BlockState var3) {
      super(var1, var2, var3);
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

   public float intensity() {
      RiftProjectorBlockEntity var1 = this.controller();
      return var1 == null ? 0.0F : var1.fieldIntensity();
   }

   public int signal() {
      return Mth.clamp(Math.round(this.intensity() / 1.2F * 15.0F), 0, 15);
   }

   void serverTick() {
      if (this.level != null && this.level.getGameTime() % 5L == 0L) {
         int var1 = this.signal();
         if (var1 != this.lastSignal) {
            this.lastSignal = var1;
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
         }
      }
   }
}
