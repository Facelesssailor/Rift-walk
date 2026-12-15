package com.riftwalk.client;

import com.riftwalk.compat.create.CreateCompatClient;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.compat.ponder.RiftPonderPlugin;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModEntities;
import com.riftwalk.registry.ModMenus;
import com.riftwalk.registry.ModParticles;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item;

@EventBusSubscriber(modid = "riftwalk", bus = Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
   @SubscribeEvent
   public static void itemColours(Item var0) {
      var0.register((var0x, var1) -> {
         DyedItemColor var2 = (DyedItemColor)var0x.get(DataComponents.DYED_COLOR);
         if (var2 != null && var1 == 0) {
            int var3 = var2.rgb();
            int var4 = 128 + (var3 >> 16 & 0xFF) / 2;
            int var5 = 128 + (var3 >> 8 & 0xFF) / 2;
            int var6 = 128 + (var3 & 0xFF) / 2;
            return 0xFF000000 | var4 << 16 | var5 << 8 | var6;
         } else {
            return -1;
         }
      }, new ItemLike[]{(ItemLike)ModBlocks.RIFT_SHARD.get()});
   }

   @SubscribeEvent
   public static void registerParticles(RegisterParticleProvidersEvent var0) {
      var0.registerSpriteSet((ParticleType)ModParticles.TEAR_LEAF.get(), var0x -> TearParticle.provider(var0x, TearParticle.Kind.LEAF));
      var0.registerSpriteSet((ParticleType)ModParticles.TEAR_BLADE.get(), var0x -> TearParticle.provider(var0x, TearParticle.Kind.BLADE));
      var0.registerSpriteSet((ParticleType)ModParticles.TEAR_RAIN.get(), var0x -> TearParticle.provider(var0x, TearParticle.Kind.RAIN));
   }

   @SubscribeEvent
   public static void registerRenderers(RegisterRenderers var0) {
      var0.registerEntityRenderer((EntityType)ModEntities.RIFT.get(), RiftRenderer::new);
      var0.registerEntityRenderer((EntityType)ModEntities.STABLE_RIFT.get(), RiftRenderer::new);
      var0.registerEntityRenderer((EntityType)ModEntities.LANCE_TEAR.get(), LanceTearRenderer::new);
      var0.registerEntityRenderer((EntityType)ModEntities.RIFT_RUPTURE.get(), RiftRuptureRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_PROJECTOR.get(), RiftProjectorRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.CONTROL_ROOM_CORE.get(), ControlRoomCoreRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_DISPLAY.get(), RiftDisplayRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_GAUGE.get(), RiftGaugeRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_SCANNER.get(), RiftScannerRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_LANCE.get(), RiftLanceRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_ESTOP.get(), RiftEstopRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_DESTABILIZER.get(), RiftDestabilizerRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_SPIRE.get(), RiftSpireRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_LOOM.get(), RiftLoomRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_COURIER.get(), RiftCourierRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.WARD_PYLON.get(), WardPylonRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_GATE.get(), RiftGateRenderer::new);
      var0.registerBlockEntityRenderer((BlockEntityType)ModBlockEntities.RIFT_ANCHOR.get(), RiftAnchorRenderer::new);
      if (CreateHook.present()) {
         CreateCompatClient.registerRenderers(var0);
      }
   }

   @SubscribeEvent
   public static void clientSetup(FMLClientSetupEvent var0) {
      if (CreateHook.present()) {
         var0.enqueueWork(CreateCompatClient::registerVisuals);
      }

      var0.enqueueWork(BubbleSenses::registerInstruments);
      if (ModList.get().isLoaded("create_controlling")) {
         var0.enqueueWork(() -> {
            try {
               com.riftwalk.client.parts.RiftPartRenderers.register();
               if (com.riftwalk.compat.controlling.PartsFlag.keypad) {
                  com.riftwalk.client.parts.RiftKeypadRenderer.register();
               }
            } catch (Throwable t) {
               com.riftwalk.RiftWalkMod.LOGGER.warn("Rift Walk: couldn't draw its console parts", t);
            }
         });
      }
      if (ModList.get().isLoaded("ponder")) {
         var0.enqueueWork(RiftPonderPlugin::register);
      }
   }

   @SubscribeEvent
   public static void reloadListeners(RegisterClientReloadListenersEvent var0) {
      var0.registerReloadListener(MachineModel.RELOADER);
   }

   @SubscribeEvent
   public static void registerScreens(RegisterMenuScreensEvent var0) {
      var0.register((MenuType)ModMenus.RIFT_PROJECTOR.get(), RiftProjectorScreen::new);
      var0.register((MenuType)ModMenus.RIFT_LANCE.get(), RiftLanceScreen::new);
      var0.register((MenuType)ModMenus.RIFT_LOOM.get(), RiftLoomScreen::new);
      var0.register((MenuType)ModMenus.RIFT_CONTROL_DESK.get(), RiftControlDeskScreen::new);
      var0.register((MenuType)ModMenus.RIFT_COURIER.get(), RiftCourierScreen::new);
   }
}
