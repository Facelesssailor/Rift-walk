package com.riftwalk.mixin.create;

import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.simibubi.create.content.logistics.factoryBoard.FactoryPanelSupportBehaviour", remap = false)
public abstract class PanelSupportLinksMixin {
   @Inject(method = "read", at = @At("HEAD"), require = 0)
   private void riftwalk$placeRelativeGauges(CompoundTag var1, Provider var2, boolean var3, CallbackInfo var4) {
      if (var1.getBoolean("RiftRelative")) {
         BlockPos var5 = ((BlockEntityBehaviour)(Object)this).getPos();
         ListTag var6 = var1.getList("LinkedGauges", 10);

         for (int var7 = 0; var7 < var6.size(); var7++) {
            CompoundTag var8 = var6.getCompound(var7);
            if (var8.contains("pos", 11)) {
               int[] var9 = var8.getIntArray("pos");
               if (var9.length == 3) {
                  var8.put("pos", new IntArrayTag(new int[]{var9[0] + var5.getX(), var9[1] + var5.getY(), var9[2] + var5.getZ()}));
               }
            }
         }

         var1.remove("RiftRelative");
      }
   }
}
