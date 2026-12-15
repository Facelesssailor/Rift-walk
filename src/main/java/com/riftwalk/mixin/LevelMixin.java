package com.riftwalk.mixin;

import com.riftwalk.machine.Bubbles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelMixin {
   @Inject(method = "isRainingAt", at = @At("HEAD"), cancellable = true, require = 0)
   private void riftwalk$dryUnderBubble(BlockPos var1, CallbackInfoReturnable<Boolean> var2) {
      Level var3 = (Level)(Object)this;
      if (var3.isRaining() && Bubbles.covered(var3, var1.getX() + 0.5, var1.getY() + 0.5, var1.getZ() + 0.5)) {
         var2.setReturnValue(false);
      }
   }
}
