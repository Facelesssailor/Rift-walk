package com.riftwalk.registry;

import com.riftwalk.machine.ResonanceCoilBlock;
import com.riftwalk.machine.RiftAnchorBlock;
import com.riftwalk.machine.RiftBreakerBlock;
import com.riftwalk.machine.RiftBuilderItem;
import com.riftwalk.machine.RiftConsoleBlock;
import com.riftwalk.machine.RiftCrystalBlock;
import com.riftwalk.machine.RiftDebugStickItem;
import com.riftwalk.machine.RiftDecorBlock;
import com.riftwalk.machine.RiftDestabilizerBlock;
import com.riftwalk.machine.RiftDestabilizerPartBlock;
import com.riftwalk.machine.RiftDisplayBlock;
import com.riftwalk.machine.RiftEstopBlock;
import com.riftwalk.machine.RiftGaugeBlock;
import com.riftwalk.machine.RiftLadderBlock;
import com.riftwalk.machine.RiftLanceBlock;
import com.riftwalk.machine.RiftLightBlock;
import com.riftwalk.machine.RiftObsDoorBlock;
import com.riftwalk.machine.RiftObsFloorBlock;
import com.riftwalk.machine.RiftObsGlassBlock;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorBlock;
import com.riftwalk.machine.RiftScannerBlock;
import com.riftwalk.machine.RiftShardItem;
import com.riftwalk.machine.RiftSignalPortBlock;
import com.riftwalk.machine.RiftSpireBlock;
import com.riftwalk.machine.RiftStructureBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public class ModBlocks {
   private static final Blocks BLOCKS = DeferredRegister.createBlocks("riftwalk");
   private static final Items ITEMS = DeferredRegister.createItems("riftwalk");
   public static final DeferredBlock<Block> RIFT_FRAME = BLOCKS.register("rift_frame", () -> new Block(machine()));
   public static final DeferredBlock<ResonanceCoilBlock> RESONANCE_COIL = BLOCKS.register(
      "resonance_coil",
      () -> new ResonanceCoilBlock(
         machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> var0.getValue(ResonanceCoilBlock.ACTIVE) ? 10 : 0)
      )
   );
   public static final DeferredBlock<RiftProjectorBlock> RIFT_PROJECTOR = BLOCKS.register(
      "rift_projector", () -> new RiftProjectorBlock(machine().noOcclusion().lightLevel(var0 -> var0.getValue(RiftProjectorBlock.FORMED) ? 7 : 0))
   );
   public static final DeferredBlock<RiftConsoleBlock> RIFT_CONSOLE = BLOCKS.register(
      "rift_console", () -> new RiftConsoleBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> 4))
   );
   public static final DeferredBlock<RiftPowerPortBlock> RIFT_POWER_PORT = BLOCKS.register("rift_power_port", () -> new RiftPowerPortBlock(machine()));
   public static final DeferredBlock<RiftSignalPortBlock> RIFT_SIGNAL_PORT = BLOCKS.register(
      "rift_signal_port", () -> new RiftSignalPortBlock(machine().lightLevel(var0 -> var0.getValue(RiftSignalPortBlock.POWER) > 0 ? 6 : 0))
   );
   public static final DeferredBlock<RiftDisplayBlock> RIFT_DISPLAY = BLOCKS.register(
      "rift_display", () -> new RiftDisplayBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> 6))
   );
   public static final DeferredBlock<RiftScannerBlock> RIFT_SCANNER = BLOCKS.register(
      "rift_scanner", () -> new RiftScannerBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> 6))
   );
   public static final DeferredBlock<RiftBreakerBlock> RIFT_BREAKER = BLOCKS.register(
      "rift_breaker", () -> new RiftBreakerBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> 3))
   );
   public static final DeferredBlock<RiftEstopBlock> RIFT_ESTOP = BLOCKS.register(
      "rift_estop", () -> new RiftEstopBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion())
   );
   public static final DeferredBlock<RiftDecorBlock> RIFT_BENCH = BLOCKS.register(
      "rift_bench", () -> new RiftDecorBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion(), RiftDecorBlock.BENCH)
   );
   public static final DeferredBlock<RiftDecorBlock> RIFT_VIEWER = BLOCKS.register(
      "rift_viewer", () -> new RiftDecorBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion(), RiftDecorBlock.VIEWER)
   );
   public static final DeferredBlock<RiftObsGlassBlock> RIFT_OBS_GLASS = BLOCKS.register(
      "rift_obs_glass",
      () -> new RiftObsGlassBlock(
         machine()
            .sound(SoundType.GLASS)
            .pushReaction(PushReaction.BLOCK)
            .noOcclusion()
            .isViewBlocking((var0, var1, var2) -> false)
            .isSuffocating((var0, var1, var2) -> false)
      )
   );
   public static final DeferredBlock<RiftObsDoorBlock> RIFT_OBS_DOOR = BLOCKS.register(
      "rift_obs_door",
      () -> new RiftObsDoorBlock(
         machine()
            .sound(SoundType.GLASS)
            .pushReaction(PushReaction.BLOCK)
            .noOcclusion()
            .isViewBlocking((var0, var1, var2) -> false)
            .isSuffocating((var0, var1, var2) -> false)
      )
   );
   public static final DeferredBlock<RiftObsFloorBlock> RIFT_OBS_FLOOR = BLOCKS.register(
      "rift_obs_floor", () -> new RiftObsFloorBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion())
   );
   public static final DeferredBlock<RiftGaugeBlock> RIFT_GAUGE = BLOCKS.register(
      "rift_gauge", () -> new RiftGaugeBlock(machine().pushReaction(PushReaction.BLOCK).noOcclusion().lightLevel(var0 -> 4))
   );
   public static final DeferredBlock<RiftStructureBlock> RIFT_STRUCTURE = BLOCKS.register("rift_structure", () -> new RiftStructureBlock(ghost().dynamicShape().forceSolidOn()));
   public static final DeferredBlock<com.riftwalk.machine.RiftBodyBlock> RIFT_BODY = BLOCKS.register("rift_body",
      () -> new com.riftwalk.machine.RiftBodyBlock(ghost().replaceable().dynamicShape().forceSolidOn()));
   public static final DeferredBlock<RiftLadderBlock> RIFT_LADDER = BLOCKS.register("rift_ladder", () -> new RiftLadderBlock(ghost()));
   public static final DeferredBlock<RiftLightBlock> RIFT_LIGHT = BLOCKS.register(
      "rift_light",
      () -> new RiftLightBlock(
         Properties.of()
            .replaceable()
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .strength(-1.0F, 3600000.0F)
            .pushReaction(PushReaction.DESTROY)
            .isValidSpawn((var0, var1, var2, var3) -> false)
            .lightLevel(var0 -> (Integer)var0.getValue(RiftLightBlock.LEVEL))
      )
   );
   public static final DeferredBlock<RiftDestabilizerBlock> RIFT_DESTABILIZER = BLOCKS.register(
      "rift_destabilizer",
      () -> new RiftDestabilizerBlock(
         machine().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(var0 -> var0.getValue(RiftDestabilizerBlock.FORMED) ? 6 : 0)
      )
   );
   public static final DeferredBlock<RiftDestabilizerPartBlock> RIFT_DESTABILIZER_PART = BLOCKS.register(
      "rift_destabilizer_part", () -> new RiftDestabilizerPartBlock(ghost().dynamicShape().forceSolidOn())
   );
   public static final DeferredItem<BlockItem> RIFT_DESTABILIZER_ITEM = ITEMS.register(
      "rift_destabilizer", () -> new BlockItem((Block)RIFT_DESTABILIZER.get(), new net.minecraft.world.item.Item.Properties().rarity(Rarity.EPIC))
   );
   public static final DeferredBlock<RiftSpireBlock> RIFT_SPIRE = BLOCKS.register(
      "rift_spire",
      () -> new RiftSpireBlock(machine().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(var0 -> var0.getValue(RiftSpireBlock.FORMED) ? 8 : 0))
   );
   public static final DeferredItem<BlockItem> RIFT_SPIRE_ITEM = ITEMS.register(
      "rift_spire", () -> new BlockItem((Block)RIFT_SPIRE.get(), new net.minecraft.world.item.Item.Properties().rarity(Rarity.EPIC))
   );
   public static final DeferredBlock<RiftLanceBlock> RIFT_LANCE = BLOCKS.register(
      "rift_lance", () -> new RiftLanceBlock(machine().noOcclusion().pushReaction(PushReaction.BLOCK).lightLevel(var0 -> 5))
   );
   public static final DeferredItem<BlockItem> RIFT_LANCE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_LANCE);
   public static final DeferredBlock<RiftAnchorBlock> RIFT_ANCHOR = BLOCKS.register("rift_anchor", () -> new RiftAnchorBlock(machine().lightLevel(var0 -> 10)));
   public static final DeferredItem<BlockItem> RIFT_ANCHOR_ITEM = ITEMS.registerSimpleBlockItem(RIFT_ANCHOR);
   // 2.148: Rift Walk's own console, stood by the machines when Create Controlling is absent. Not an item
   // 2.170: an item now too, for a control room without Create Controlling (stamp it with a tuned shard)
   public static final DeferredBlock<com.riftwalk.machine.RiftControlDeskBlock> RIFT_CONTROL_DESK = BLOCKS.register(
      "rift_control_desk", () -> new com.riftwalk.machine.RiftControlDeskBlock(machine().noOcclusion())
   );
   public static final DeferredItem<BlockItem> RIFT_CONTROL_DESK_ITEM = ITEMS.registerSimpleBlockItem(RIFT_CONTROL_DESK);
   /** 2.170: the Rift Relay, a control room's link to one machine at any distance or in any dimension. */
   public static final DeferredBlock<com.riftwalk.machine.RiftRelayBlock> RIFT_RELAY = BLOCKS.register(
      "rift_relay", () -> new com.riftwalk.machine.RiftRelayBlock(machine().noOcclusion().lightLevel(s -> s.getValue(com.riftwalk.machine.RiftRelayBlock.LIT) ? 7 : 0))
   );
   public static final DeferredItem<BlockItem> RIFT_RELAY_ITEM = ITEMS.registerSimpleBlockItem(RIFT_RELAY);
   /** 3.2: the Control Room Core, the room it builds, its ports, and Rift Cable. */
   public static final DeferredBlock<com.riftwalk.machine.ControlRoomCoreBlock> CONTROL_ROOM_CORE = BLOCKS.register(
      "control_room_core", () -> new com.riftwalk.machine.ControlRoomCoreBlock(machine().noOcclusion().lightLevel(s -> s.getValue(com.riftwalk.machine.ControlRoomCoreBlock.LIT) ? 9 : 0))
   );
   public static final DeferredItem<BlockItem> CONTROL_ROOM_CORE_ITEM = ITEMS.registerSimpleBlockItem(CONTROL_ROOM_CORE);
   public static final DeferredBlock<com.riftwalk.machine.RoomPortBlock> ROOM_PORT = BLOCKS.register(
      "room_port", () -> new com.riftwalk.machine.RoomPortBlock(machine().lightLevel(s -> s.getValue(com.riftwalk.machine.RoomPortBlock.LIT) ? 6 : 0))
   );
   public static final DeferredItem<BlockItem> ROOM_PORT_ITEM = ITEMS.registerSimpleBlockItem(ROOM_PORT);
   /** 3.4: the light over a control room bay (warm, red in alarm). Built by the room; not an item. */
   public static final DeferredBlock<com.riftwalk.machine.BayLightBlock> BAY_LIGHT = BLOCKS.register(
      "bay_light", () -> new com.riftwalk.machine.BayLightBlock(machine().lightLevel(s -> 13).noLootTable())
   );
   public static final DeferredBlock<com.riftwalk.machine.RiftCableBlock> RIFT_CABLE = BLOCKS.register(
      "rift_cable", () -> new com.riftwalk.machine.RiftCableBlock(machine().noOcclusion().strength(0.8F))
   );
   public static final DeferredItem<BlockItem> RIFT_CABLE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_CABLE);
   // 2.149 (review A1): the block a console stands on. It was a real Rift Frame, which dropped itself and was put back
   // by its machine: free frames for ever. This one looks the same, drops nothing and cannot be pushed. Not an item
   // 3.6: the designed control room's own blocks (built by the room; no items, no drops)
   private static Properties room() {
      return machine().pushReaction(PushReaction.BLOCK).noLootTable();
   }
   public static final DeferredBlock<Block> ROOM_WALL = BLOCKS.register("room_wall", () -> new Block(room()));
   public static final DeferredBlock<Block> ROOM_WALL_TRIM = BLOCKS.register("room_wall_trim", () -> new Block(room()));
   public static final DeferredBlock<Block> ROOM_PILLAR = BLOCKS.register("room_pillar", () -> new Block(room()));
   public static final DeferredBlock<Block> ROOM_FLOOR = BLOCKS.register("room_floor", () -> new Block(room()));
   public static final DeferredBlock<Block> ROOM_CEILING = BLOCKS.register("room_ceiling", () -> new Block(room()));
   public static final DeferredBlock<Block> ROOM_SCREEN = BLOCKS.register("room_screen", () -> new Block(room().lightLevel(s -> 3)));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Lamp> ROOM_LIGHT = BLOCKS.register(
      "room_light", () -> new com.riftwalk.machine.RoomBlocks.Lamp(room().lightLevel(s -> s.getValue(com.riftwalk.machine.RoomBlocks.Lamp.ALARM) ? 9 : 14)));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Lamp> ROOM_BEACON = BLOCKS.register(
      "room_beacon", () -> new com.riftwalk.machine.RoomBlocks.Lamp(room().lightLevel(s -> s.getValue(com.riftwalk.machine.RoomBlocks.Lamp.ALARM) ? 12 : 0)));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Faced> ROOM_CAMERA = BLOCKS.register(
      "room_camera", () -> new com.riftwalk.machine.RoomBlocks.Faced(room().lightLevel(s -> 5)));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Faced> ROOM_SHIFT = BLOCKS.register(
      "room_shift", () -> new com.riftwalk.machine.RoomBlocks.Faced(room().lightLevel(s -> 4)));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Step> ROOM_STEP = BLOCKS.register(
      "room_step", () -> new com.riftwalk.machine.RoomBlocks.Step(room().noOcclusion()));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Rail> ROOM_RAIL = BLOCKS.register(
      "room_rail", () -> new com.riftwalk.machine.RoomBlocks.Rail(room().noOcclusion()));
   public static final DeferredBlock<com.riftwalk.machine.RoomBlocks.Glass> ROOM_GLASS = BLOCKS.register(
      "room_glass", () -> new com.riftwalk.machine.RoomBlocks.Glass(room().noOcclusion().isViewBlocking((s, g, p) -> false).isSuffocating((s, g, p) -> false)
         .isRedstoneConductor((s, g, p) -> false).sound(net.minecraft.world.level.block.SoundType.GLASS)));

   public static final DeferredBlock<Block> RIFT_PEDESTAL = BLOCKS.register(
      "rift_pedestal", () -> new Block(machine().pushReaction(PushReaction.BLOCK).noLootTable())
   );

   public static boolean isPedestal(net.minecraft.world.level.block.state.BlockState var0) {
      return var0.is((Block)RIFT_PEDESTAL.get());
   }

   // 2.142: Chrono Loom (stage 1: single block)
   public static final DeferredBlock<com.riftwalk.machine.RiftLoomBlock> CHRONO_LOOM = BLOCKS.register(
      "chrono_loom", () -> new com.riftwalk.machine.RiftLoomBlock(machine())
   );
   public static final DeferredItem<BlockItem> CHRONO_LOOM_ITEM = ITEMS.registerSimpleBlockItem(CHRONO_LOOM);
   // 2.140: Rift Spire add-on
   public static final DeferredBlock<com.riftwalk.machine.RiftCourierBlock> RIFT_COURIER = BLOCKS.register(
      "rift_courier", () -> new com.riftwalk.machine.RiftCourierBlock(machine().noOcclusion())
   );
   public static final DeferredItem<BlockItem> RIFT_COURIER_ITEM = ITEMS.registerSimpleBlockItem(RIFT_COURIER);
   // 2.153: the Ward Pylon and the Ward Console's desk
   public static final DeferredBlock<com.riftwalk.machine.WardPylonBlock> WARD_PYLON = BLOCKS.register(
      "ward_pylon", () -> new com.riftwalk.machine.WardPylonBlock(machine().noOcclusion().pushReaction(PushReaction.BLOCK).dynamicShape().forceSolidOn())
   );
   public static final DeferredItem<BlockItem> WARD_PYLON_ITEM = ITEMS.registerSimpleBlockItem(WARD_PYLON);
   public static final DeferredBlock<com.riftwalk.machine.WardConsoleBlock> WARD_CONSOLE = BLOCKS.register(
      "ward_console", () -> new com.riftwalk.machine.WardConsoleBlock(machine().pushReaction(PushReaction.BLOCK))
   );
   public static final DeferredItem<BlockItem> WARD_CONSOLE_ITEM = ITEMS.registerSimpleBlockItem(WARD_CONSOLE);
   // 2.161: the Rift Gate: its controller (the centre block of its platform, in the floor) and what fills its opening
   public static final DeferredBlock<com.riftwalk.machine.RiftGateBlock> RIFT_GATE = BLOCKS.register(
      "rift_gate", () -> new com.riftwalk.machine.RiftGateBlock(machine().pushReaction(PushReaction.BLOCK))
   );
   public static final DeferredItem<BlockItem> RIFT_GATE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_GATE);
   /** 2.166: the supersized Rift Gate (an opening 13 wide and high on a 27 x 13 platform): the same machine at another size. */
   public static final DeferredBlock<com.riftwalk.machine.RiftGateBlock> RIFT_GATE_LARGE = BLOCKS.register(
      "rift_gate_large", () -> new com.riftwalk.machine.RiftGateBlock(machine().pushReaction(PushReaction.BLOCK))
   );
   public static final DeferredItem<BlockItem> RIFT_GATE_LARGE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_GATE_LARGE);

   public static boolean isGate(net.minecraft.world.level.block.state.BlockState var0) {
      return var0.is(RIFT_GATE.get()) || var0.is(RIFT_GATE_LARGE.get());
   }
   public static final DeferredBlock<com.riftwalk.machine.RiftGateThresholdBlock> RIFT_GATE_THRESHOLD = BLOCKS.register(
      "rift_gate_threshold",
      () -> new com.riftwalk.machine.RiftGateThresholdBlock(
         Properties.of()
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .strength(-1.0F, 3600000.0F)
            .pushReaction(PushReaction.BLOCK)
            .isValidSpawn((var0, var1, var2, var3) -> false)
            .isSuffocating((var0, var1, var2) -> false)
            .isViewBlocking((var0, var1, var2) -> false)
      )
   );
   /**
    * 2.165: the bottom row of a Rift Gate's opening while a train line may run through it (TRACK on, the pair linked).
    * The same as the threshold in every way, but given to Create as a portal for track: a different block, because
    * Create asks by block and turns its portal track to air when its neighbour stops being one.
    */
   public static final DeferredBlock<com.riftwalk.machine.RiftGateThresholdBlock> RIFT_GATE_RAIL = BLOCKS.register(
      "rift_gate_threshold_rail",
      () -> new com.riftwalk.machine.RiftGateThresholdBlock(
         Properties.of()
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .strength(-1.0F, 3600000.0F)
            .pushReaction(PushReaction.BLOCK)
            .isValidSpawn((var0, var1, var2, var3) -> false)
            .isSuffocating((var0, var1, var2) -> false)
            .isViewBlocking((var0, var1, var2) -> false)
      )
   );

   public static boolean isThreshold(net.minecraft.world.level.block.state.BlockState var0) {
      return var0.is(RIFT_GATE_THRESHOLD.get()) || var0.is(RIFT_GATE_RAIL.get());
   }
   // 2.139: goes in the Rift Generator's core bay; detonated from the CORE console
   public static final DeferredItem<net.minecraft.world.item.Item> TEMPORAL_CORE = ITEMS.registerSimpleItem(
      "temporal_core", new net.minecraft.world.item.Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant()
   );
   public static final DeferredBlock<RiftCrystalBlock> RIFT_CRYSTAL = BLOCKS.register(
      "rift_crystal",
      () -> new RiftCrystalBlock(
         Properties.of()
            .mapColor(MapColor.COLOR_PURPLE)
            .strength(1.5F)
            .requiresCorrectToolForDrops()
            .sound(SoundType.AMETHYST_CLUSTER)
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY)
            .lightLevel(var0 -> 5 + 2 * (Integer)var0.getValue(RiftCrystalBlock.SIZE))
      )
   );
   public static final DeferredItem<BlockItem> RIFT_CRYSTAL_ITEM = ITEMS.registerSimpleBlockItem(RIFT_CRYSTAL);
   public static final DeferredItem<RiftShardItem> RIFT_SHARD = ITEMS.registerItem("rift_shard", RiftShardItem::new);
   public static final DeferredItem<BlockItem> RIFT_FRAME_ITEM = ITEMS.registerSimpleBlockItem(RIFT_FRAME);
   public static final DeferredItem<BlockItem> RESONANCE_COIL_ITEM = ITEMS.registerSimpleBlockItem(RESONANCE_COIL);
   public static final DeferredItem<BlockItem> RIFT_CONSOLE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_CONSOLE);
   public static final DeferredItem<BlockItem> RIFT_POWER_PORT_ITEM = ITEMS.registerSimpleBlockItem(RIFT_POWER_PORT);
   public static final DeferredItem<BlockItem> RIFT_SIGNAL_PORT_ITEM = ITEMS.registerSimpleBlockItem(RIFT_SIGNAL_PORT);
   public static final DeferredItem<BlockItem> RIFT_DISPLAY_ITEM = ITEMS.registerSimpleBlockItem(RIFT_DISPLAY);
   public static final DeferredItem<BlockItem> RIFT_BREAKER_ITEM = ITEMS.registerSimpleBlockItem(RIFT_BREAKER);
   public static final DeferredItem<BlockItem> RIFT_GAUGE_ITEM = ITEMS.registerSimpleBlockItem(RIFT_GAUGE);
   public static final DeferredItem<BlockItem> RIFT_ESTOP_ITEM = ITEMS.registerSimpleBlockItem(RIFT_ESTOP);
   public static final DeferredItem<BlockItem> RIFT_BENCH_ITEM = ITEMS.registerSimpleBlockItem(RIFT_BENCH);
   public static final DeferredItem<BlockItem> RIFT_VIEWER_ITEM = ITEMS.registerSimpleBlockItem(RIFT_VIEWER);
   public static final DeferredItem<BlockItem> RIFT_OBS_GLASS_ITEM = ITEMS.registerSimpleBlockItem(RIFT_OBS_GLASS);
   public static final DeferredItem<BlockItem> RIFT_OBS_DOOR_ITEM = ITEMS.registerSimpleBlockItem(RIFT_OBS_DOOR);
   public static final DeferredItem<BlockItem> RIFT_OBS_FLOOR_ITEM = ITEMS.registerSimpleBlockItem(RIFT_OBS_FLOOR);
   public static final DeferredItem<BlockItem> RIFT_SCANNER_ITEM = ITEMS.registerSimpleBlockItem(RIFT_SCANNER);
   public static final DeferredItem<BlockItem> RIFT_PROJECTOR_ITEM = ITEMS.register(
      "rift_projector", () -> new BlockItem((Block)RIFT_PROJECTOR.get(), new net.minecraft.world.item.Item.Properties().rarity(Rarity.EPIC))
   );
   public static final DeferredItem<Item> RIFT_DEBUG_STICK = ITEMS.register(
      "rift_debug_stick", () -> new RiftDebugStickItem(new net.minecraft.world.item.Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
   );
   public static final DeferredItem<Item> RIFT_BUILDER = ITEMS.register(
      "rift_builder", () -> new RiftBuilderItem(new net.minecraft.world.item.Item.Properties().stacksTo(1).rarity(Rarity.EPIC))
   );

   private static Properties machine() {
      return Properties.of().mapColor(MapColor.COLOR_GRAY).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK);
   }

   private static Properties ghost() {
      return Properties.of()
         .strength(-1.0F, 3600000.0F)
         .noLootTable()
         .noOcclusion()
         .isValidSpawn((var0, var1, var2, var3) -> false)
         .isSuffocating((var0, var1, var2) -> false)
         .isViewBlocking((var0, var1, var2) -> false)
         .pushReaction(PushReaction.BLOCK)
         .sound(SoundType.METAL);
   }

   public static void register(IEventBus var0) {
      BLOCKS.register(var0);
      ITEMS.register(var0);
   }
}
