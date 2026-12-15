package com.riftwalk.compat.create;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class RiftKineticPortBlockEntity extends KineticBlockEntity {
   private BlockPos controllerCache;
   private RiftDestabilizerBlockEntity destabilizer;
   private com.riftwalk.machine.RiftLoomBlockEntity loom;
   private RiftSpireBlockEntity spire;

   public RiftKineticPortBlockEntity(BlockEntityType<?> var1, BlockPos var2, BlockState var3) {
      super(var1, var2, var3);
   }

   private RiftProjectorBlockEntity controller() {
      if (this.level == null) {
         return null;
      }

      if (this.controllerCache != null && this.level.getBlockEntity(this.controllerCache) instanceof RiftProjectorBlockEntity var3) {
         return var3;
      }

      RiftProjectorBlockEntity var1 = RiftPowerPortBlock.controllerOf(this.level, this.worldPosition);
      this.controllerCache = var1 != null ? var1.getBlockPos() : null;
      return var1;
   }

   public int fePerTick() {
      return this.isOverStressed() ? 0 : (int)Math.round(Math.abs(this.getSpeed()) * (Double)RiftConfig.get(RiftConfig.KINETIC_FE_PER_RPM));
   }

   public boolean addToGoggleTooltip(List<Component> var1, boolean var2) {
      super.addToGoggleTooltip(var1, var2);
      String var3 = "    ";
      String var4 = "     ";
      var1.add(Component.literal(var3).append(Component.translatable("goggles.riftwalk.kinetic.header").withStyle(ChatFormatting.GRAY)));
      if (this.isOverStressed()) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.overstressed").withStyle(ChatFormatting.RED)));
      } else {
         var1.add(
            Component.literal(var4)
               .append(
                  Component.translatable("goggles.riftwalk.kinetic.output", new Object[]{String.format("%,d", new Object[]{this.fePerTick()})})
                     .withStyle(ChatFormatting.AQUA)
               )
         );
      }

      var1.add(
         Component.literal(var4)
            .append(
               Component.translatable(
                     "goggles.riftwalk.kinetic.rates",
                     new Object[]{fmt((Double)RiftConfig.get(RiftConfig.KINETIC_STRESS_PER_RPM)), fmt((Double)RiftConfig.get(RiftConfig.KINETIC_FE_PER_RPM))}
                  )
                  .withStyle(ChatFormatting.DARK_GRAY)
            )
      );
      RiftSpireBlockEntity var5 = this.level != null ? RiftSpireBlockEntity.onRing(this.level, this.worldPosition) : null;
      RiftProjectorBlockEntity var6 = var5 == null && (this.level == null || RiftDestabilizerBlockEntity.overFloor(this.level, this.worldPosition) == null)
         ? this.controller()
         : null;
      if (var5 != null) {
         var1.add(
            Component.literal(var4)
               .append(
                  Component.translatable("goggles.riftwalk.kinetic.spire", new Object[]{(int)(var5.energyFraction() * 100.0F)}).withStyle(ChatFormatting.GRAY)
               )
         );
      } else if (var6 != null) {
         var1.add(
            Component.literal(var4)
               .append(
                  Component.translatable(
                        "goggles.riftwalk.kinetic.stored",
                        new Object[]{String.format("%,d", new Object[]{var6.getEnergyK()}), String.format("%,d", new Object[]{var6.getCapacityK()})}
                     )
                     .withStyle(ChatFormatting.GRAY)
               )
         );
      } else if (this.level != null && com.riftwalk.machine.RiftLoomBlockEntity.overFloor(this.level, this.worldPosition) != null) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.loom").withStyle(ChatFormatting.GRAY)));
      } else if (this.level != null && com.riftwalk.machine.CourierTube.overFloor(this.level, this.worldPosition) != null) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.courier").withStyle(ChatFormatting.GRAY)));
      } else if (this.level != null && RiftDestabilizerBlockEntity.overFloor(this.level, this.worldPosition) != null) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.destabilizer").withStyle(ChatFormatting.GRAY)));
      } else if (this.level != null && com.riftwalk.machine.RiftGateBlockEntity.overFloor(this.level, this.worldPosition) != null) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.gate").withStyle(ChatFormatting.GRAY)));
      } else if (this.level != null && com.riftwalk.machine.WardConsoleBlockEntity.beside(this.level, this.worldPosition) != null) {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.ward").withStyle(ChatFormatting.GRAY)));
      } else {
         var1.add(Component.literal(var4).append(Component.translatable("goggles.riftwalk.kinetic.unlinked").withStyle(ChatFormatting.GOLD)));
      }

      return true;
   }

   private static String fmt(double var0) {
      return var0 == Math.rint(var0) ? String.valueOf((long)var0) : String.format("%.1f", new Object[]{var0});
   }

   public void tick() {
      super.tick();
      if (this.level != null && !this.level.isClientSide) {
         float var1 = Math.abs(this.getSpeed());
         if (!(var1 <= 0.0F) && !this.isOverStressed()) {
            if (this.spire == null || this.spire.isRemoved() || this.level.getGameTime() % 20L == 0L) {
               this.spire = RiftSpireBlockEntity.onRing(this.level, this.worldPosition);
            }

            if (this.spire != null) {
               this.spire.receiveKinetic(this.fePerTick());
            } else {
               if (this.destabilizer == null || this.destabilizer.isRemoved() || this.level.getGameTime() % 20L == 0L) {
                  this.destabilizer = RiftDestabilizerBlockEntity.overFloor(this.level, this.worldPosition);
               }

               if (this.destabilizer == null && (this.loom == null || this.loom.isRemoved() || this.level.getGameTime() % 20L == 0L)) {
                  this.loom = com.riftwalk.machine.RiftLoomBlockEntity.overFloor(this.level, this.worldPosition);
               }

               if (this.destabilizer != null) {
                  this.destabilizer.receiveKinetic(this.fePerTick());
               } else if (this.loom != null) {
                  this.loom.receiveKinetic(this.fePerTick());
               } else if (com.riftwalk.machine.CourierTube.overFloor(this.level, this.worldPosition) instanceof com.riftwalk.machine.RiftCourierBlockEntity bay) {
                  bay.tube.receiveKinetic(this.fePerTick());
               } else if (com.riftwalk.machine.RiftGateBlockEntity.overFloor(this.level, this.worldPosition) instanceof com.riftwalk.machine.RiftGateBlockEntity gate) {
                  // 2.161: a port anywhere in a Rift Gate's platform feeds the gate
                  gate.receiveKinetic(this.fePerTick());
               } else if (com.riftwalk.machine.WardConsoleBlockEntity.beside(this.level, this.worldPosition) instanceof com.riftwalk.machine.WardConsoleBlockEntity ward) {
                  // 2.155: the ward has no platform: a port touching its console's desk block feeds it
                  ward.receiveKinetic(this.fePerTick());
               } else {
                  RiftProjectorBlockEntity var2 = null;
                  if (this.controllerCache != null && this.level.getBlockEntity(this.controllerCache) instanceof RiftProjectorBlockEntity var3) {
                     var2 = var3;
                  }

                  if (var2 == null && this.level.getGameTime() % 20L == 0L) {
                     var2 = this.controller();
                  }

                  if (var2 != null) {
                     var2.receiveKinetic(this.fePerTick());
                  }
               }
            }
         }
      }
   }
}
