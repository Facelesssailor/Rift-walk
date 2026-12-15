package com.riftwalk.registry;

import com.riftwalk.machine.RiftLanceMenu;
import com.riftwalk.machine.RiftProjectorMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenus {
   private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "riftwalk");
   public static final DeferredHolder<MenuType<?>, MenuType<RiftProjectorMenu>> RIFT_PROJECTOR = MENUS.register(
      "rift_projector", () -> IMenuTypeExtension.create(RiftProjectorMenu::new)
   );
   public static final DeferredHolder<MenuType<?>, MenuType<RiftLanceMenu>> RIFT_LANCE = MENUS.register(
      "rift_lance", () -> IMenuTypeExtension.create(RiftLanceMenu::new)
   );

   public static final DeferredHolder<MenuType<?>, MenuType<com.riftwalk.machine.RiftControlDeskMenu>> RIFT_CONTROL_DESK = MENUS.register(
      "rift_control_desk", () -> IMenuTypeExtension.create(com.riftwalk.machine.RiftControlDeskMenu::new)
   );
   public static final DeferredHolder<MenuType<?>, MenuType<com.riftwalk.machine.RiftCourierMenu>> RIFT_COURIER = MENUS.register(
      "rift_courier", () -> IMenuTypeExtension.create(com.riftwalk.machine.RiftCourierMenu::new)
   );
   public static final DeferredHolder<MenuType<?>, MenuType<com.riftwalk.machine.RiftLoomMenu>> RIFT_LOOM = MENUS.register(
      "chrono_loom", () -> IMenuTypeExtension.create(com.riftwalk.machine.RiftLoomMenu::new)
   );

   public static void register(IEventBus var0) {
      MENUS.register(var0);
   }
}
