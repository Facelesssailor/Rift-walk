package com.riftwalk.compat;

import net.neoforged.fml.ModList;

import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.machine.LinkHost.Channel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;

public final class AddonControls {
   private AddonControls() {
   }

   public static boolean cc() {
      return ControllingConsoles.block() != null;
   }

   public static boolean lac() {
      return LightsControls.active();
   }

   public static boolean isAddon(BlockState var0) {
      return ControllingConsoles.isConsole(var0) || LightsControls.isControl(var0);
   }

   @Nullable
   public static AddonControls.Want lever(String var0, float var1, Direction var2, AttachFace var3, Direction var4, Channel var5) {
      if (cc()) {
         return AddonControls.Want.console(var0, var1, var2);
      } else {
         return lac() ? AddonControls.Want.lac(LightsControls.GEAR_SWITCH, var3, var4, var5) : null;
      }
   }

   @Nullable
   /** 2.170: Rift Walk's own console parts are in (Create Controlling with its parts added): consoles before Lights & Controls. */
   public static boolean ownConsoles() {
      return cc() && com.riftwalk.compat.controlling.PartsFlag.registered && ModList.get().isLoaded("create_controlling");
   }

   public static AddonControls.Want stop(String var0, float var1, Direction var2, Channel var3) {
      if (ownConsoles()) {
         return AddonControls.Want.console(var0 + "_stop", var1, var2);
      }
      if (lac()) {
         return AddonControls.Want.lac(LightsControls.EMERGENCY_BUTTON, AttachFace.FLOOR, var2, var3);
      } else {
         return cc() ? AddonControls.Want.console(var0 + "_stop", var1, var2) : null;
      }
   }

   public static boolean put(Level var0, BlockPos var1, @Nullable AddonControls.Want var2, BlockPos var3, String var4, @Nullable Block var5) {
      BlockState var6 = var0.getBlockState(var1);
      if (var2 == null) {
         if (isAddon(var6)) {
            var0.removeBlock(var1, false);
         }

         return false;
      } else if (var2.console() != null) {
         if (ControllingConsoles.isConsole(var6)) {
            if (var2.face() != AttachFace.FLOOR || ControllingConsoles.onFloor(var6)) {
               ControllingConsoles.keep(var0, var1, var2.facing(), var3, var2.console(), var2.angle());
               return true;
            }

            var0.removeBlock(var1, false);
         } else if (LightsControls.isControl(var6)) {
            var0.removeBlock(var1, false);
         }

         var6 = var0.getBlockState(var1);
         if (var6.isAir() || var6.canBeReplaced() || var5 != null && var6.is(var5)) {
            if (var5 != null && var6.is(var5)) {
               var0.removeBlock(var1, false);
            }

            boolean var7 = ControllingConsoles.place(var0, var1, var2.facing(), var3, var2.console(), var2.angle());
            return !var7 && var5 != null && var0.getBlockState(var1).isAir() ? false : var7;
         } else {
            return false;
         }
      } else {
         if (LightsControls.is(var6, var2.lac())) {
            LightsControls.place(var0, var1, var2.lac(), var2.face(), var2.facing(), var3, var4, var2.channel());
            return true;
         }

         if (isAddon(var6)) {
            var0.removeBlock(var1, false);
         }

         var6 = var0.getBlockState(var1);
         if (var6.isAir() || var6.canBeReplaced() || var5 != null && var6.is(var5)) {
            if (!LightsControls.canPlace(var0, var1, var2.lac(), var2.face(), var2.facing())) {
               return false;
            }

            if (var5 != null && var6.is(var5)) {
               var0.removeBlock(var1, false);
            }

            return LightsControls.place(var0, var1, var2.lac(), var2.face(), var2.facing(), var3, var4, var2.channel());
         } else {
            return false;
         }
      }
   }

   public record Want(@Nullable String console, float angle, AttachFace face, Direction facing, @Nullable ResourceLocation lac, @Nullable Channel channel) {
      public static AddonControls.Want console(String var0, float var1, Direction var2) {
         return new AddonControls.Want(var0, var1, AttachFace.FLOOR, var2, null, null);
      }

      public static AddonControls.Want lac(ResourceLocation var0, AttachFace var1, Direction var2, Channel var3) {
         return new AddonControls.Want(null, 0.0F, var1, var2, var0, var3);
      }
   }
}
