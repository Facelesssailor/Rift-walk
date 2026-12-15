package com.riftwalk.registry;

import com.riftwalk.compat.create.CreateHook;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModTabs {
   private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "riftwalk");
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> RIFT_WALK = TABS.register(
      "rift_walk",
      () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.riftwalk"))
         .icon(() -> new ItemStack((ItemLike)ModBlocks.RIFT_PROJECTOR_ITEM.get()))
         .displayItems((var0, var1) -> {
            var1.accept((ItemLike)ModBlocks.RIFT_PROJECTOR_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_FRAME_ITEM.get());
            var1.accept((ItemLike)ModBlocks.TEMPORAL_CORE.get());
            var1.accept((ItemLike)ModBlocks.RIFT_COURIER_ITEM.get());
            var1.accept((ItemLike)ModBlocks.CHRONO_LOOM_ITEM.get());
            var1.accept((ItemLike)ModBlocks.WARD_PYLON_ITEM.get());
            var1.accept((ItemLike)ModBlocks.WARD_CONSOLE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_GATE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_GATE_LARGE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.CONTROL_ROOM_CORE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_CABLE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_RELAY_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_CONTROL_DESK_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_POWER_PORT_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_SIGNAL_PORT_ITEM.get());
            ItemStack var2 = CreateHook.kineticPort();
            if (!var2.isEmpty()) {
               var1.accept(var2);
            }

            var1.accept((ItemLike)ModBlocks.RIFT_DESTABILIZER_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_SPIRE_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_ANCHOR_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_CRYSTAL_ITEM.get());
            var1.accept((ItemLike)ModBlocks.RIFT_SHARD.get());
            var1.accept((ItemLike)ModBlocks.RIFT_BUILDER.get());
            var1.accept((ItemLike)ModBlocks.RIFT_DEBUG_STICK.get());
         })
         .build()
   );

   private ModTabs() {
   }

   public static void register(IEventBus var0) {
      TABS.register(var0);
   }
}
