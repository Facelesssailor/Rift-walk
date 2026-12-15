package com.riftwalk.mixin.create;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class PanelRefreshMixin {
   @Shadow
   public boolean active;

   @Shadow
   protected abstract void notifyRedstoneOutputs();

   @Inject(method = "lazyTick", at = @At("TAIL"))
   private void riftwalk$remindLinks(CallbackInfo var1) {
      if (this.active) {
         Level var2 = ((FactoryPanelBehaviour)(Object)this).getWorld();
         if (var2 != null && !var2.isClientSide) {
            this.notifyRedstoneOutputs();
         }
      }
   }
}
