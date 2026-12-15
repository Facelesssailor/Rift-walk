package com.riftwalk.mixin.create;

import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A link whose frequencies are loaded onto a block that is already in the world (a Schematicannon prints the block,
 * which joins the network on the empty frequency, then applies its saved data) moves to its new network, as
 * {@code setFrequency} does. Without this it neither sends nor hears anything until the chunk reloads.
 */
@Mixin(value = LinkBehaviour.class, remap = false)
public abstract class LinkLoadMixin {
    @Unique
    private boolean riftwalk$rejoin;

    @Inject(method = "read", at = @At("HEAD"))
    private void riftwalk$leaveOld(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        riftwalk$rejoin = false;
        if (clientPacket) return;
        SmartBlockEntity be = ((LinkBehaviour) (Object) this).blockEntity;
        Level level = be == null ? null : be.getLevel();
        if (level == null || level.isClientSide || be.isRemoved()) return;
        Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(level, (IRedstoneLinkable) this);
        riftwalk$rejoin = true;
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void riftwalk$joinNew(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (!riftwalk$rejoin) return;
        riftwalk$rejoin = false;
        Level level = ((LinkBehaviour) (Object) this).blockEntity.getLevel();
        Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(level, (IRedstoneLinkable) this);
        Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(level, (IRedstoneLinkable) this);
    }
}
