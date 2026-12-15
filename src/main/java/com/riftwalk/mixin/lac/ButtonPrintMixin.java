package com.riftwalk.mixin.lac;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.mouba.create_lac.block.EmergencyButtonBlockEntity", remap = false)
public abstract class ButtonPrintMixin {
   @Inject(method = "read", at = @At("TAIL"), require = 0)
   private void riftwalk$joinWhenGivenFrequency(CompoundTag var1, Provider var2, boolean var3, CallbackInfo var4) {
      if (!var3 && var1.contains("FrequencySlots")) {
         BlockEntity var5 = (BlockEntity)(Object)this;
         Level var6 = var5.getLevel();
         if (var6 != null && !var6.isClientSide && !var5.isRemoved()) {
            IRedstoneLinkable var7 = (IRedstoneLinkable)this;
            Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(var6, var7);
            Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(var6, var7);
         }
      }
   }
}
