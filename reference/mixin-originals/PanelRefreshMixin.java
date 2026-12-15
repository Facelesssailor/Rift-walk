package com.riftwalk.mixin.create;

import com.simibubi.create.content.logistics.factoryBoard.FactoryPanelBehaviour;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A factory gauge only tells its redstone links when it changes between stocked and not. A link that wasn't listening
 * at that moment (printed, or in a chunk that loaded later) then shows the wrong state until the next change; so each
 * gauge reminds its links on every lazy tick.
 */
@Mixin(value = FactoryPanelBehaviour.class, remap = false)
public abstract class PanelRefreshMixin {
    @Shadow
    public boolean active;

    @Shadow
    protected abstract void notifyRedstoneOutputs();

    @Inject(method = "lazyTick", at = @At("TAIL"))
    private void riftwalk$remindLinks(CallbackInfo ci) {
        if (!active) return;
        Level level = ((FactoryPanelBehaviour) (Object) this).getWorld();
        if (level == null || level.isClientSide) return;
        notifyRedstoneOutputs();
    }
}
