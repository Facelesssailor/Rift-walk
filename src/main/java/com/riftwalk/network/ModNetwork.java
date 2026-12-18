package com.riftwalk.network;

import com.riftwalk.RiftConfig;
import com.riftwalk.client.ClientHooks;
import com.riftwalk.client.SpireClient;
import com.riftwalk.machine.RiftLanceBlockEntity;
import com.riftwalk.machine.RiftLanceMenu;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.travel.RiftTravelManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "riftwalk", bus = Bus.MOD)
public class ModNetwork {
   @SubscribeEvent
   public static void register(RegisterPayloadHandlersEvent var0) {
      PayloadRegistrar var1 = var0.registrar("riftwalk").versioned("1");
      var1.playToClient(
         OpenRiftScreenPayload.TYPE, OpenRiftScreenPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> ClientHooks.openRiftScreen(var0x))
      );
      var1.playToClient(PlainExteriorPayload.TYPE, PlainExteriorPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> com.riftwalk.machine.PlainExterior.received(var0x)));
      var1.playToClient(MachineLinesPayload.TYPE, MachineLinesPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> com.riftwalk.compat.MachineLines.received(var0x)));
      var1.playToServer(ProjectorActionPayload.TYPE, ProjectorActionPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2) {
            handleProjector(var2, var0x);
         }
      }));
      var1.playToServer(DeskActionPayload.TYPE, DeskActionPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var0x.part() == DeskActionPayload.OPEN) {
            // 0.3.7.9: a tab in the desk screen: the screen of a desk in the same run, for a player who has one of them open
            if (var1x.player() instanceof ServerPlayer var2x && var2x.containerMenu instanceof com.riftwalk.machine.RiftControlDeskMenu var3x && var3x.stillValid(var2x)
               && var0x.pos().distManhattan(var3x.getPos()) <= 8 && var2x.distanceToSqr(var0x.pos().getX() + 0.5, var0x.pos().getY() + 0.5, var0x.pos().getZ() + 0.5) < 64.0
               && var2x.level().getBlockEntity(var0x.pos()) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity var4x) {
               var4x.refresh();
               var2x.openMenu(var4x, var0x.pos());
            }
            return;
         }
         if (var1x.player() instanceof ServerPlayer var2x && var2x.containerMenu instanceof com.riftwalk.machine.RiftControlDeskMenu var3x && var3x.getPos().equals(var0x.pos())
            && var3x.stillValid(var2x) && var2x.level().getBlockEntity(var0x.pos()) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity var4x) {
            var4x.press(var0x.part(), var0x.value());
         }
      }));
      var1.playToServer(CourierActionPayload.TYPE, CourierActionPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2x && var2x.containerMenu instanceof com.riftwalk.machine.RiftCourierMenu var3x && var3x.getPos().equals(var0x.pos())
            && var3x.stillValid(var2x) && var2x.level() instanceof net.minecraft.server.level.ServerLevel var5x
            && var5x.getBlockEntity(var0x.pos()) instanceof com.riftwalk.machine.RiftCourierBlockEntity var4x) {
            switch (var0x.action()) {
               case CourierActionPayload.SEND -> var4x.dispatch(var5x, var2x, false);
               case CourierActionPayload.REQUEST -> var4x.request(var5x, var2x);
               case CourierActionPayload.AUTO -> var4x.setAuto(var0x.arg() != 0L);
               case CourierActionPayload.DEST -> {
                  net.minecraft.resources.ResourceLocation var6x = net.minecraft.resources.ResourceLocation.tryParse(var0x.text());
                  if (var6x != null) {
                     var4x.setDestination(var5x, net.minecraft.core.GlobalPos.of(
                        net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, var6x), net.minecraft.core.BlockPos.of(var0x.arg())));
                  }
               }
               case CourierActionPayload.RENAME -> var4x.rename(var5x, var0x.text());
               default -> {
               }
            }
         }
      }));
      var1.playToServer(LoomActionPayload.TYPE, LoomActionPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2x && var2x.containerMenu instanceof com.riftwalk.machine.RiftLoomMenu var3x && var3x.getPos().equals(var0x.pos())
            && var2x.level().getBlockEntity(var0x.pos()) instanceof com.riftwalk.machine.RiftLoomBlockEntity var4x) {
            if (var0x.action() == LoomActionPayload.TOGGLE_ALLOW) {
               String var5x = var0x.name().length() > 32 ? var0x.name().substring(0, 32) : var0x.name();
               var4x.toggleAllow(var0x.who(), var5x);
            } else if (var0x.action() == LoomActionPayload.EJECT_CORE) {
               var4x.ejectCore(var2x);
            }
         }
      }));
      var1.playToServer(LanceActionPayload.TYPE, LanceActionPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2) {
            handleLance(var2, var0x);
         }
      }));
      var1.playToClient(LanceStatePayload.TYPE, LanceStatePayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> ClientHooks.lanceState(var0x)));
      var1.playToClient(
         SkyRiftSyncPayload.TYPE,
         SkyRiftSyncPayload.STREAM_CODEC,
         (var0x, var1x) -> var1x.enqueueWork(() -> SkyRifts.clientSet(ResourceKey.create(Registries.DIMENSION, var0x.dimension()), var0x.rifts()))
      );
      var1.playToClient(SpirePayloads.Open.TYPE, SpirePayloads.Open.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> SpireClient.open(var0x)));
      var1.playToServer(SpirePayloads.Action.TYPE, SpirePayloads.Action.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2 && var2.level().getBlockEntity(var0x.pos()) instanceof RiftSpireBlockEntity var3) {
            var3.handle(var2, var0x);
         }
      }));
      var1.playToServer(RiftDestinationPayload.TYPE, RiftDestinationPayload.STREAM_CODEC, (var0x, var1x) -> var1x.enqueueWork(() -> {
         if (var1x.player() instanceof ServerPlayer var2) {
            RiftTravelManager.handleDestination(var2, var0x);
         }
      }));
   }

   private static void handleLance(ServerPlayer var0, LanceActionPayload var1) {
      if (var0.containerMenu instanceof RiftLanceMenu var2 && var2.getPos().equals(var1.pos())) {
         if (var0.level().getBlockEntity(var1.pos()) instanceof RiftLanceBlockEntity var5) {
            if ((Boolean)RiftConfig.get(RiftConfig.LANCE_ENABLED)) {
               switch (var1.action()) {
                  case 0:
                     var5.select(var0, var1.target());
                     break;
                  case 1:
                     var5.seek(var0);
                     break;
                  case 2:
                     var5.toggleArm(var0);
                     break;
                  case 3:
                     var5.fire(var0);
                     break;
                  case 5:
                     var5.fireAll(var0);
               }
            }
         }
      }
   }

   private static void handleProjector(ServerPlayer var0, ProjectorActionPayload var1) {
      if (!(var0.distanceToSqr(Vec3.atCenterOf(var1.pos())) > 576.0)) {
         if (var0.level().getBlockEntity(var1.pos()) instanceof RiftProjectorBlockEntity var2) {
            Vec3 var4 = new Vec3(var1.x(), var1.y(), var1.z());
            switch (var1.action()) {
               case 0:
                  var2.setTarget(var0, var1.dimension(), var4);
                  break;
               case 1:
                  var2.setTarget(var0, var1.dimension(), var4);
                  break;
               case 2:
                  var2.beginClose();
                  break;
               case 3:
                  var2.cycleRedstoneMode();
            }
         }
      }
   }
}
