package com.riftwalk.mixin.create;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBlockEntity", remap = false)
public abstract class FactoryPanelLinksMixin {
   private static final String[] SLOTS = new String[]{"top_left", "top_right", "bottom_left", "bottom_right"};

   @Inject(method = "read", at = @At("HEAD"), require = 0)
   private void riftwalk$placeRelativeLinks(CompoundTag var1, Provider var2, boolean var3, CallbackInfo var4) {
      if (var1.getBoolean("RiftRelative")) {
         BlockPos var5 = ((BlockEntity)(Object)this).getBlockPos();

         for (String var9 : SLOTS) {
            if (var1.contains(var9, 10)) {
               CompoundTag var10 = var1.getCompound(var9);
               ListTag var11 = var10.getList("Targeting", 10);

               for (int var12 = 0; var12 < var11.size(); var12++) {
                  shift(var11.getCompound(var12), var5);
               }

               ListTag var16 = var10.getList("TargetedBy", 10);

               for (int var13 = 0; var13 < var16.size(); var13++) {
                  CompoundTag var14 = var16.getCompound(var13);
                  if (var14.contains("position", 10)) {
                     shift(var14.getCompound("position"), var5);
                  } else {
                     shift(var14, var5);
                  }
               }

               ListTag var17 = var10.getList("TargetedByLinks", 10);

               for (int var18 = 0; var18 < var17.size(); var18++) {
                  CompoundTag var15 = var17.getCompound(var18);
                  if (var15.contains("position", 10)) {
                     shift(var15.getCompound("position"), var5);
                  }
               }
            }
         }

         var1.remove("RiftRelative");
      }
   }

   private static void shift(CompoundTag var0, BlockPos var1) {
      if (var0.contains("pos", 11)) {
         int[] var2 = var0.getIntArray("pos");
         if (var2.length == 3) {
            var0.put("pos", new IntArrayTag(new int[]{var2[0] + var1.getX(), var2[1] + var1.getY(), var2[2] + var1.getZ()}));
         }
      } else if (var0.contains("X")) {
         var0.putInt("X", var0.getInt("X") + var1.getX());
         var0.putInt("Y", var0.getInt("Y") + var1.getY());
         var0.putInt("Z", var0.getInt("Z") + var1.getZ());
      }
   }
}
