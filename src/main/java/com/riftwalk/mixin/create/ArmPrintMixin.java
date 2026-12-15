package com.riftwalk.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity", remap = false)
public abstract class ArmPrintMixin {
   @Shadow
   ListTag interactionPointTag;
   @Shadow
   boolean updateInteractionPoints;

   @Inject(method = "initInteractionPoints", at = @At("HEAD"), cancellable = true, require = 0)
   private void riftwalk$waitForPrintedPoints(CallbackInfo var1) {
      if (this.updateInteractionPoints && this.interactionPointTag != null) {
         BlockEntity var2 = (BlockEntity)(Object)this;
         Level var3 = var2.getLevel();
         if (var3 != null) {
            for (Tag var5 : this.interactionPointTag) {
               if (var5 instanceof CompoundTag var6 && var6.getBoolean("RiftPrint")) {
                  int[] var7 = var6.getIntArray("Pos");
                  if (var7.length == 3) {
                     BlockPos var8 = var2.getBlockPos().offset(var7[0], var7[1], var7[2]);
                     if (var3.isLoaded(var8) && var3.getBlockState(var8).isAir()) {
                        var1.cancel();
                        return;
                     }
                  }
               }
            }
         }
      }
   }
}
