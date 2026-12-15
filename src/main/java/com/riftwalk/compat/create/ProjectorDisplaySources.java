package com.riftwalk.compat.create;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.RiftPowerPortBlock;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;

public final class ProjectorDisplaySources {
   private ProjectorDisplaySources() {
   }

   private static RiftProjectorBlockEntity machine(DisplayLinkContext var0) {
      return RiftPowerPortBlock.controllerOf(var0.level(), var0.getSourcePos());
   }

   static void bind(Block var0, DisplaySource... var1) {
      for (DisplaySource var5 : var1) {
         DisplaySource.BY_BLOCK.add(var0, var5);
      }
   }

   public static class Energy extends SingleLineDisplaySource {
      protected MutableComponent provideLine(DisplayLinkContext var1, DisplayTargetStats var2) {
         RiftProjectorBlockEntity var3 = ProjectorDisplaySources.machine(var1);
         return var3 == null
            ? EMPTY_LINE
            : Component.translatable(
               "display.riftwalk.energy",
               new Object[]{String.format("%,d", new Object[]{var3.getEnergyK()}), String.format("%,d", new Object[]{var3.getCapacityK()})}
            );
      }

      protected String getTranslationKey() {
         return "projector_energy";
      }

      protected boolean allowsLabeling(DisplayLinkContext var1) {
         return true;
      }
   }

   public static class KineticInput extends SingleLineDisplaySource {
      protected MutableComponent provideLine(DisplayLinkContext var1, DisplayTargetStats var2) {
         if (var1.getSourceBlockEntity() instanceof RiftKineticPortBlockEntity var7) {
            float var8 = Math.abs(var7.getSpeed());
            double var5 = var8 * (Double)RiftConfig.get(RiftConfig.KINETIC_STRESS_PER_RPM);
            return Component.translatable(
               "display.riftwalk.kinetic_port",
               new Object[]{
                  String.format("%,d", new Object[]{var7.fePerTick()}),
                  String.format("%,d", new Object[]{Math.round(var8)}),
                  String.format("%,d", new Object[]{Math.round(var5)})
               }
            );
         } else {
            RiftProjectorBlockEntity var3 = ProjectorDisplaySources.machine(var1);
            return var3 == null
               ? EMPTY_LINE
               : Component.translatable("display.riftwalk.kinetic_total", new Object[]{String.format("%,d", new Object[]{var3.getKineticPerTick()})});
         }
      }

      protected String getTranslationKey() {
         return "projector_kinetic";
      }

      protected boolean allowsLabeling(DisplayLinkContext var1) {
         return true;
      }
   }

   public static class Status extends SingleLineDisplaySource {
      protected MutableComponent provideLine(DisplayLinkContext var1, DisplayTargetStats var2) {
         RiftProjectorBlockEntity var3 = ProjectorDisplaySources.machine(var1);
         if (var3 == null || !var3.isFormed()) {
            return Component.translatable("display.riftwalk.offline");
         } else if (var3.isOverloading()) {
            int var5 = Math.max(0, (RiftProjectorBlockEntity.overloadLimitTicks() - var3.getOverloadTicks()) / 20);
            return Component.translatable("display.riftwalk.overload", new Object[]{var5});
         } else if (var3.getState() == State.CHARGING) {
            int var4 = Mth.clamp(var3.getStateTicks() * 100 / 200, 0, 100);
            return Component.translatable("display.riftwalk.charging", new Object[]{var4});
         } else {
            return Component.translatable("ui.riftwalk.projector.state." + var3.getState().name().toLowerCase());
         }
      }

      protected String getTranslationKey() {
         return "projector_status";
      }

      protected boolean allowsLabeling(DisplayLinkContext var1) {
         return true;
      }
   }
}
