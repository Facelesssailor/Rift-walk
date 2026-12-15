package com.riftwalk.registry;

import com.riftwalk.machine.RiftAnchorBlockEntity;
import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftDisplayBlockEntity;
import com.riftwalk.machine.RiftEstopBlockEntity;
import com.riftwalk.machine.RiftGaugeBlockEntity;
import com.riftwalk.machine.RiftLanceBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
   private static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "riftwalk");
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftProjectorBlockEntity>> RIFT_PROJECTOR = BES.register(
      "rift_projector", () -> Builder.of(RiftProjectorBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_PROJECTOR.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftDisplayBlockEntity>> RIFT_DISPLAY = BES.register(
      "rift_display",
      () -> Builder.of(
            (var0, var1) -> new RiftDisplayBlockEntity((BlockEntityType)ModBlockEntities.RIFT_DISPLAY.get(), var0, var1), new Block[]{(Block)ModBlocks.RIFT_DISPLAY.get()}
         )
         .build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftGaugeBlockEntity>> RIFT_GAUGE = BES.register(
      "rift_gauge",
      () -> Builder.of((var0, var1) -> new RiftGaugeBlockEntity((BlockEntityType)ModBlockEntities.RIFT_GAUGE.get(), var0, var1), new Block[]{(Block)ModBlocks.RIFT_GAUGE.get()})
         .build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftDisplayBlockEntity>> RIFT_SCANNER = BES.register(
      "rift_scanner",
      () -> Builder.of(
            (var0, var1) -> new RiftDisplayBlockEntity((BlockEntityType)ModBlockEntities.RIFT_SCANNER.get(), var0, var1), new Block[]{(Block)ModBlocks.RIFT_SCANNER.get()}
         )
         .build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftEstopBlockEntity>> RIFT_ESTOP = BES.register(
      "rift_estop", () -> Builder.of(RiftEstopBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_ESTOP.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftLanceBlockEntity>> RIFT_LANCE = BES.register(
      "rift_lance", () -> Builder.of(RiftLanceBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_LANCE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftSpireBlockEntity>> RIFT_SPIRE = BES.register(
      "rift_spire", () -> Builder.of(RiftSpireBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_SPIRE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.RiftLoomBlockEntity>> RIFT_LOOM = BES.register(
      "chrono_loom", () -> Builder.of(com.riftwalk.machine.RiftLoomBlockEntity::new, new Block[]{(Block)ModBlocks.CHRONO_LOOM.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.WardPylonBlockEntity>> WARD_PYLON = BES.register(
      "ward_pylon", () -> Builder.of(com.riftwalk.machine.WardPylonBlockEntity::new, new Block[]{(Block)ModBlocks.WARD_PYLON.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.WardConsoleBlockEntity>> WARD_CONSOLE = BES.register(
      "ward_console", () -> Builder.of(com.riftwalk.machine.WardConsoleBlockEntity::new, new Block[]{(Block)ModBlocks.WARD_CONSOLE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.RiftGateBlockEntity>> RIFT_GATE = BES.register(
      "rift_gate", () -> Builder.of(com.riftwalk.machine.RiftGateBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_GATE.get(), (Block)ModBlocks.RIFT_GATE_LARGE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.RiftCourierBlockEntity>> RIFT_COURIER = BES.register(
      "rift_courier", () -> Builder.of(com.riftwalk.machine.RiftCourierBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_COURIER.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.RiftControlDeskBlockEntity>> RIFT_CONTROL_DESK = BES.register(
      "rift_control_desk", () -> Builder.of(com.riftwalk.machine.RiftControlDeskBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_CONTROL_DESK.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.ControlRoomCoreBlockEntity>> CONTROL_ROOM_CORE = BES.register(
      "control_room_core", () -> Builder.of(com.riftwalk.machine.ControlRoomCoreBlockEntity::new, new Block[]{(Block)ModBlocks.CONTROL_ROOM_CORE.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.riftwalk.machine.RiftRelayBlockEntity>> RIFT_RELAY = BES.register(
      "rift_relay", () -> Builder.of(com.riftwalk.machine.RiftRelayBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_RELAY.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftAnchorBlockEntity>> RIFT_ANCHOR = BES.register(
      "rift_anchor", () -> Builder.of(RiftAnchorBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_ANCHOR.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftDestabilizerBlockEntity>> RIFT_DESTABILIZER = BES.register(
      "rift_destabilizer", () -> Builder.of(RiftDestabilizerBlockEntity::new, new Block[]{(Block)ModBlocks.RIFT_DESTABILIZER.get()}).build(null)
   );

   public static void register(IEventBus var0) {
      BES.register(var0);
   }
}
