package com.riftwalk.mixin.create;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LinkBehaviour.class, remap = false)
public abstract class LinkLoadMixin {
   @Unique
   private boolean riftwalk$rejoin;

   @Inject(method = "read", at = @At("HEAD"))
   private void riftwalk$leaveOld(CompoundTag var1, Provider var2, boolean var3, CallbackInfo var4) {
      this.riftwalk$rejoin = false;
      if (!var3) {
         SmartBlockEntity var5 = ((LinkBehaviour)(Object)this).blockEntity;
         Level var6 = var5 == null ? null : var5.getLevel();
         if (var6 != null && !var6.isClientSide && !var5.isRemoved()) {
            Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(var6, (IRedstoneLinkable)this);
            this.riftwalk$rejoin = true;
         }
      }
   }

   @Inject(method = "read", at = @At("TAIL"))
   private void riftwalk$joinNew(CompoundTag var1, Provider var2, boolean var3, CallbackInfo var4) {
      if (this.riftwalk$rejoin) {
         this.riftwalk$rejoin = false;
         Level var5 = ((LinkBehaviour)(Object)this).blockEntity.getLevel();
         Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(var5, (IRedstoneLinkable)this);
         Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(var5, (IRedstoneLinkable)this);
      }
   }
}
