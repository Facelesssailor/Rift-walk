package com.riftwalk.machine;

import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "riftwalk")
public final class RiftLinkEvents {
   /** 3.2: a machine: its controller (what a tuned shard names) and its kind. */
   public record Machine(BlockPos pos, String kind) {
   }

   /**
    * 3.2: the machine a block belongs to (its controller, or any part of it), as a tuned shard finds it, or null. Used by
    * the shard and by the control room's cables.
    */
   @javax.annotation.Nullable
   public static Machine machineAt(Level var2, BlockPos at) {
      BlockPos var3 = RiftProjectorMultiblock.findController(var2, at);
      BlockState var5 = var2.getBlockState(at);
      if (var5.is((Block)ModBlocks.RIFT_LANCE.get())) {
         return new Machine(var5.getValue(RiftLanceBlock.HALF) == DoubleBlockHalf.UPPER ? at.below() : at, "lance");
      }
      // 3.6.5 (owner: "destabilizer still isn't showing up"): a machine's own controller block is that machine. The
      // Generator is looked for 16 blocks round, so a Destabilizer or Spire standing near a Generator was taken for it
      // (the owner's Destabilizer, 9 blocks from their Generator, never reached its control room station)
      if (var2.getBlockEntity(at) instanceof RiftDestabilizerBlockEntity own && own.isFormed()) {
         return new Machine(at.immutable(), "destabilizer");
      }
      if (var2.getBlockEntity(at) instanceof RiftSpireBlockEntity own && own.isFormed()) {
         return new Machine(at.immutable(), "spire");
      }
      if (var5.getBlock() instanceof RiftDestabilizerPartBlock) {
         RiftDestabilizerBlockEntity dp = RiftDestabilizerPartBlock.controllerOf(var2, at);
         if (dp != null && dp.isFormed()) {
            return new Machine(dp.getBlockPos(), "destabilizer");
         }
      }
      if (var3 != null && var2.getBlockEntity(var3) instanceof RiftProjectorBlockEntity var6 && var6.isFormed()) {
         return new Machine(var3, "generator");
      }
      RiftSpireBlockEntity var12 = var2.getBlockEntity(at) instanceof RiftSpireBlockEntity var8 ? var8 : RiftSpireBlockEntity.near(var2, at);
      if (var12 != null && var12.isFormed()) {
         return new Machine(var12.getBlockPos(), "spire");
      }
      RiftDestabilizerBlockEntity var14 = var2.getBlockEntity(at) instanceof RiftDestabilizerBlockEntity var16 ? var16 : RiftDestabilizerPartBlock.controllerOf(var2, at);
      if (var14 != null && var14.isFormed()) {
         return new Machine(var14.getBlockPos(), "destabilizer");
      }
      // 2.170: the other machines too (a Rift Gate, a Chrono Loom, a Courier bay, a Ward Console)
      LinkHost var17 = com.riftwalk.compat.MachineLines.find(var2, at);
      if (var17 == null) {
         return null;
      }
      String var18 = var17 instanceof RiftGateBlockEntity ? "gate"
         : (var17 instanceof RiftLoomBlockEntity ? "loom" : (var17 instanceof RiftCourierBlockEntity ? "courier" : (var17 instanceof WardConsoleBlockEntity ? "ward" : null)));
      return var18 == null ? null : new Machine(var17.linkPos(), var18);
   }

   private RiftLinkEvents() {
   }

   @SubscribeEvent
   public static void onBreak(BreakEvent var0) {
      if (var0.getLevel() instanceof Level var1 && var0.getPlayer() != null && !var0.getPlayer().isCreative()) {
         BlockState var4 = var0.getState();
         BlockPos var3 = var0.getPos();
         if (ControllingConsoles.isConsole(var4) || LightsControls.isControl(var4)) {
            // 2.149 (review B16): the Loom's and the Courier's consoles too (they could be mined and were gone for good)
            if (RiftProjectorMultiblock.isStationPart(var1, var3)
               || RiftSpireBlockEntity.isConsoleSpot(var1, var3)
               || RiftDestabilizerBlockEntity.isControlSpot(var1, var3)
               || RiftLoomBlockEntity.isConsoleSpot(var1, var3)
               || RiftCourierBlockEntity.isConsoleSpot(var1, var3)
               || WardConsoleBlockEntity.isConsoleSpot(var1, var3)
               || RiftGateBlockEntity.isConsoleSpot(var1, var3)
               || com.riftwalk.compat.controlling.AlarmBoards.isBoard(var1, var3)) {
               var0.setCanceled(true);
            }
         } else if (com.riftwalk.registry.ModBlocks.isPedestal(var4) || com.riftwalk.registry.ModBlocks.isThreshold(var4)) {
            // 2.149 (review A1): the block a console stands on belongs to its machine. 2.161: so does what fills a Rift Gate's opening
            var0.setCanceled(true);
         }
      }
   }

   /** 2.170: is this a console a machine stands for itself (not one to stamp a copy on)? */
   private static boolean machineConsole(Level var1, BlockPos var3) {
      return RiftProjectorMultiblock.isStationPart(var1, var3)
         || RiftSpireBlockEntity.isConsoleSpot(var1, var3)
         || RiftDestabilizerBlockEntity.isControlSpot(var1, var3)
         || RiftLoomBlockEntity.isConsoleSpot(var1, var3)
         || RiftCourierBlockEntity.isConsoleSpot(var1, var3)
         || WardConsoleBlockEntity.isConsoleSpot(var1, var3)
         || RiftGateBlockEntity.isConsoleSpot(var1, var3)
         || com.riftwalk.compat.controlling.AlarmBoards.isBoard(var1, var3);
   }

   @SubscribeEvent
   public static void onUse(RightClickBlock var0) {
      ItemStack var1 = var0.getItemStack();
      if (var1.is(net.minecraft.world.item.Items.NAME_TAG) && var1.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
         // 3.1 (owner: "rename gates"): a renamed name tag used on any part of a Rift Gate (the gate, its platform, its
         // desk or its consoles) renames it; the tag is used up, as on a mob
         net.minecraft.world.level.block.entity.BlockEntity var30 = RiftGateBlockEntity.overFloor(var0.getLevel(), var0.getPos());
         if (var30 == null) {
            var30 = RiftGateBlockEntity.at(var0.getLevel(), var0.getPos());
         }
         if (var30 == null && var0.getLevel().getBlockEntity(var0.getPos()) instanceof RiftGateBlockEntity var31) {
            var30 = var31;
         }
         if (var30 instanceof RiftGateBlockEntity var32) {
            var0.setCanceled(true);
            var0.setCancellationResult(InteractionResult.sidedSuccess(var0.getLevel().isClientSide));
            if (var0.getLevel() instanceof ServerLevel var33 && var0.getEntity() instanceof net.minecraft.server.level.ServerPlayer var34
               && var32.rename(var33, var1.getHoverName().getString(), var34) && !var34.getAbilities().instabuild) {
               var1.shrink(1);
            }
            return;
         }
      }
      if (var1.is((Item)ModBlocks.RIFT_SHARD.get()) && RiftChannels.tunedTo(var1) != null
         && ControllingConsoles.isConsole(var0.getLevel().getBlockState(var0.getPos())) && !machineConsole(var0.getLevel(), var0.getPos())) {
         // 2.170: a tuned shard on a console of your own: stamp the machine's next console design on it (sneak: the one before)
         var0.setCanceled(true);
         var0.setCancellationResult(InteractionResult.sidedSuccess(var0.getLevel().isClientSide));
         if (var0.getLevel() instanceof ServerLevel var20 && var0.getEntity() instanceof net.minecraft.server.level.ServerPlayer var21) {
            com.riftwalk.compat.controlling.RemoteConsoles.stampWithShard(var20, var0.getPos(), var21, var1, var21.isShiftKeyDown());
         }
         return;
      }
      if (var1.is((Item)ModBlocks.RIFT_SHARD.get()) && var0.getEntity().isShiftKeyDown()) {
         Level var2 = var0.getLevel();
         Machine var19 = machineAt(var2, var0.getPos());
         if (var19 == null) {
            return;
         }
         BlockPos var3 = var19.pos();
         String var4 = var19.kind();

         var0.setCanceled(true);
         var0.setCancellationResult(InteractionResult.sidedSuccess(var2.isClientSide));
         if (var2 instanceof ServerLevel var11) {
            RiftChannels.tune(var1, var2, var3, var4);
            int var13 = RiftChannels.colour(var2, var3);
            var11.playSound(null, var0.getPos(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.3F);
            Vec3 var15 = var0.getHitVec().getLocation();
            var11.sendParticles(
               new DustParticleOptions(new Vector3f((var13 >> 16 & 0xFF) / 255.0F, (var13 >> 8 & 0xFF) / 255.0F, (var13 & 0xFF) / 255.0F), 1.2F),
               var15.x,
               var15.y,
               var15.z,
               14,
               0.25,
               0.25,
               0.25,
               0.0
            );
         }
      }
   }
}
