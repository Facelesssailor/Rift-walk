package com.riftwalk.compat.create;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftProjectorMultiblock;
import com.riftwalk.registry.ModBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.stress.BlockStressValues;
import java.util.List;
import java.util.function.DoubleSupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityType.Builder;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class CreateCompat {
   private static final Blocks BLOCKS = DeferredRegister.createBlocks("riftwalk");
   private static final Items ITEMS = DeferredRegister.createItems("riftwalk");
   private static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "riftwalk");
   private static final DeferredRegister<DisplaySource> SOURCES = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, "riftwalk");
   public static final DeferredHolder<DisplaySource, ProjectorDisplaySources.Status> STATUS_SOURCE = SOURCES.register(
      "projector_status", ProjectorDisplaySources.Status::new
   );
   public static final DeferredHolder<DisplaySource, ProjectorDisplaySources.Energy> ENERGY_SOURCE = SOURCES.register(
      "projector_energy", ProjectorDisplaySources.Energy::new
   );
   public static final DeferredHolder<DisplaySource, ProjectorDisplaySources.KineticInput> KINETIC_SOURCE = SOURCES.register(
      "projector_kinetic", ProjectorDisplaySources.KineticInput::new
   );
   // 2.167: every machine, read by a Display Link from any part of it
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.Status> MACHINE_STATUS = SOURCES.register(
      "machine_status", MachineDisplaySources.Status::new
   );
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.Reading> MACHINE_POWER = SOURCES.register(
      "machine_power", () -> new MachineDisplaySources.Reading("energy", "machine_power")
   );
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.Reading> MACHINE_STRAIN = SOURCES.register(
      "machine_strain", () -> new MachineDisplaySources.Reading("strain", "machine_strain")
   );
   // 2.170: the control room: more readings for Nixie Tubes and signs, and the whole network for a big board
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.Reading> MACHINE_FIELD = SOURCES.register(
      "machine_field", () -> new MachineDisplaySources.Reading("field", "machine_field")
   );
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.State> MACHINE_STATE = SOURCES.register(
      "machine_state", MachineDisplaySources.State::new
   );
   public static final DeferredHolder<DisplaySource, MachineDisplaySources.Network> NETWORK = SOURCES.register(
      "network", MachineDisplaySources.Network::new
   );
   public static final DeferredBlock<RiftKineticPortBlock> KINETIC_PORT = BLOCKS.register(
      "rift_kinetic_port",
      () -> new RiftKineticPortBlock(
         Properties.of().mapColor(MapColor.COLOR_GRAY).strength(5.0F, 1200.0F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK).noOcclusion()
      )
   );
   public static final DeferredItem<BlockItem> KINETIC_PORT_ITEM = ITEMS.registerSimpleBlockItem(KINETIC_PORT);
   /** 2.164: each end of a lane in the rift corridor: a portal for train track (RiftGateTracks), not broken; its block entity draws the rift. */
   public static final DeferredBlock<Block> CORRIDOR_MOUTH = BLOCKS.register(
      "rift_corridor_mouth",
      () -> new CorridorMouthBlock(Properties.of().mapColor(MapColor.NONE).strength(-1.0F, 3600000.0F).noLootTable().noOcclusion().noCollission().lightLevel(s -> 9))
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CorridorMouthBlockEntity>> MOUTH_BE = BES.register(
      "rift_corridor_mouth", () -> Builder.of(CorridorMouthBlockEntity::new, new Block[]{(Block)CORRIDOR_MOUTH.get()}).build(null)
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RiftKineticPortBlockEntity>> KINETIC_PORT_BE = BES.register(
      "rift_kinetic_port",
      () -> Builder.of(
            (var0, var1) -> new RiftKineticPortBlockEntity((BlockEntityType<?>)CreateCompat.KINETIC_PORT_BE.get(), var0, var1), new Block[]{(Block)KINETIC_PORT.get()}
         )
         .build(null)
   );

   private CreateCompat() {
   }

   static void register(IEventBus var0) {
      BLOCKS.register(var0);
      ITEMS.register(var0);
      BES.register(var0);
      SOURCES.register(var0);
      var0.addListener(CreateCompat::setup);
      RiftWalkMod.LOGGER.info("Rift Walk: Create found, adding the Rift Kinetic Port");
   }

   private static void setup(FMLCommonSetupEvent var0) {
      var0.enqueueWork(
         () -> {
            BlockStressValues.IMPACTS.register((Block)KINETIC_PORT.get(), (DoubleSupplier)() -> (Double)RiftConfig.get(RiftConfig.KINETIC_STRESS_PER_RPM));
            RiftProjectorMultiblock.EXTRA_PLATFORM_BLOCKS.add((Block)KINETIC_PORT.get());
            RiftGateTracks.register();

            for (Block var1 : List.of(
               (Block)ModBlocks.RIFT_POWER_PORT.get(),
               (Block)ModBlocks.RIFT_SIGNAL_PORT.get(),
               (Block)ModBlocks.RIFT_PROJECTOR.get(),
               (Block)KINETIC_PORT.get()
            )) {
               ProjectorDisplaySources.bind(var1, (DisplaySource)STATUS_SOURCE.get(), (DisplaySource)ENERGY_SOURCE.get(), (DisplaySource)KINETIC_SOURCE.get());
            }
            for (Block var2 : List.of(
               (Block)ModBlocks.RIFT_STRUCTURE.get(), (Block)ModBlocks.RIFT_FRAME.get(), (Block)ModBlocks.RIFT_POWER_PORT.get(), (Block)ModBlocks.RIFT_SIGNAL_PORT.get(),
               (Block)ModBlocks.RIFT_PROJECTOR.get(), (Block)ModBlocks.RIFT_DESTABILIZER.get(), (Block)ModBlocks.RIFT_DESTABILIZER_PART.get(), (Block)ModBlocks.RIFT_SPIRE.get(),
               (Block)ModBlocks.RIFT_LANCE.get(), (Block)ModBlocks.CHRONO_LOOM.get(), (Block)ModBlocks.RIFT_COURIER.get(), (Block)ModBlocks.WARD_CONSOLE.get(),
               (Block)ModBlocks.RIFT_GATE.get(), (Block)ModBlocks.RIFT_GATE_LARGE.get(), (Block)KINETIC_PORT.get(), (Block)ModBlocks.RIFT_RELAY.get()
            )) {
               ProjectorDisplaySources.bind(var2, (DisplaySource)MACHINE_STATUS.get(), (DisplaySource)MACHINE_STATE.get(), (DisplaySource)MACHINE_POWER.get(),
                  (DisplaySource)MACHINE_STRAIN.get(), (DisplaySource)MACHINE_FIELD.get());
            }
            ProjectorDisplaySources.bind((Block)ModBlocks.RIFT_RELAY.get(), (DisplaySource)NETWORK.get());
         }
      );
   }

   static ItemStack kineticPortStack() {
      return new ItemStack((ItemLike)KINETIC_PORT_ITEM.get());
   }
}
