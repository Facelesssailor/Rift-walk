package com.riftwalk.registry;

import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftDestabilizerPartBlock;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.RiftDestabilizerPartBlock.Kind;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage;
import net.neoforged.neoforge.capabilities.Capabilities.ItemHandler;

@EventBusSubscriber(modid = "riftwalk", bus = Bus.MOD)
public class ModSetup {
   @SubscribeEvent
   public static void capabilities(RegisterCapabilitiesEvent var0) {
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_PROJECTOR.get(), (var0x, var1) -> var0x.getEnergy());
      var0.registerBlockEntity(ItemHandler.BLOCK, ModBlockEntities.RIFT_PROJECTOR.get(), (var0x, var1) -> var0x.getFuel());
      var0.registerBlockEntity(ItemHandler.BLOCK, ModBlockEntities.RIFT_COURIER.get(), (var0x, var1) -> var0x.handler());
      var0.registerBlock(EnergyStorage.BLOCK, (var0x, var1, var2, var3, var4) -> {
         RiftSpireBlockEntity var5 = RiftSpireBlockEntity.onRing(var0x, var1);
         if (var5 != null) {
            return var5.getEnergy();
         }

         RiftDestabilizerBlockEntity var6 = RiftDestabilizerBlockEntity.overFloor(var0x, var1);
         if (var6 != null) {
            return var6.getEnergy();
         }

         com.riftwalk.machine.RiftLoomBlockEntity loom = com.riftwalk.machine.RiftLoomBlockEntity.overFloor(var0x, var1);
         if (loom != null) {
            return loom.getEnergy();
         }

         com.riftwalk.machine.RiftCourierBlockEntity bay = com.riftwalk.machine.CourierTube.overFloor(var0x, var1);
         if (bay != null) {
            return bay.tube.energy();
         }

         // 2.161: a Power Port anywhere in a Rift Gate's platform
         com.riftwalk.machine.RiftGateBlockEntity gate = com.riftwalk.machine.RiftGateBlockEntity.overFloor(var0x, var1);
         if (gate != null) {
            return gate.energy();
         }

         // 2.155: a Power Port touching a Ward Console's desk block (the ward has no platform to set one in)
         com.riftwalk.machine.WardConsoleBlockEntity ward = com.riftwalk.machine.WardConsoleBlockEntity.beside(var0x, var1);
         if (ward != null) {
            return ward.energy();
         }

         RiftProjectorBlockEntity var7 = RiftPowerPortBlock.controllerOf(var0x, var1);
         return var7 != null ? var7.getEnergy() : null;
      }, new Block[]{(Block)ModBlocks.RIFT_POWER_PORT.get()});
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_SPIRE.get(), (var0x, var1) -> var0x.getEnergy());
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_LOOM.get(), (var0x, var1) -> var0x.getEnergy());
      // 2.150: the Courier launch tube: power through the bay itself or a Power Port in its platform; items in and out
      // through any block of its body (the bay block is shut inside the breech)
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_COURIER.get(), (var0x, var1) -> var0x.tube.energy());
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.WARD_CONSOLE.get(), (var0x, var1) -> var0x.energy());
      // 2.161: the Rift Gate: FE straight into the controller block (it is part of its own floor), or through a port in the platform
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_GATE.get(), (var0x, var1) -> var0x.energy());
      var0.registerBlock(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, (var0x, var1, var2, var3, var4) -> {
         com.riftwalk.machine.RiftCourierBlockEntity bay = com.riftwalk.machine.CourierTube.bayAt(var0x, var1);
         return bay != null ? bay.handler() : null;
      }, new Block[]{(Block)ModBlocks.RIFT_STRUCTURE.get()});
      var0.registerBlockEntity(EnergyStorage.BLOCK, ModBlockEntities.RIFT_DESTABILIZER.get(), (var0x, var1) -> var0x.getEnergy());
      var0.registerBlock(EnergyStorage.BLOCK, (var0x, var1, var2, var3, var4) -> {
         if (var2.getValue(RiftDestabilizerPartBlock.KIND) == Kind.FRAME) {
            return null;
         }

         RiftDestabilizerBlockEntity var5 = RiftDestabilizerPartBlock.controllerOf(var0x, var1);
         return var5 != null ? var5.getEnergy() : null;
      }, new Block[]{(Block)ModBlocks.RIFT_DESTABILIZER_PART.get()});
      var0.registerBlock(ItemHandler.BLOCK, (var0x, var1, var2, var3, var4) -> {
         RiftProjectorBlockEntity var5 = RiftPowerPortBlock.controllerOf(var0x, var1);
         return var5 != null ? var5.getFuel() : null;
      }, new Block[]{(Block)ModBlocks.RIFT_POWER_PORT.get()});
   }
}
