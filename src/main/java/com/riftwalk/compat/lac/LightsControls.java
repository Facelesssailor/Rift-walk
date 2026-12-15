package com.riftwalk.compat.lac;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftChannels;
import com.riftwalk.machine.LinkHost.Channel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.fml.ModList;

public final class LightsControls {
   public static final ResourceLocation GEAR_SWITCH = ResourceLocation.fromNamespaceAndPath("create_lac", "industrial_gear_switch");
   public static final ResourceLocation EMERGENCY_BUTTON = ResourceLocation.fromNamespaceAndPath("create_lac", "emergency_button");
   private static boolean broken;

   private LightsControls() {
   }

   public static boolean active() {
      return !broken
         && ModList.get().isLoaded("create_lac")
         && (Boolean)RiftConfig.get(RiftConfig.ADDON_CONTROLS)
         && block(GEAR_SWITCH) != null
         && block(EMERGENCY_BUTTON) != null;
   }

   private static Block block(ResourceLocation var0) {
      Block var1 = (Block)BuiltInRegistries.BLOCK.get(var0);
      return var1 == Blocks.AIR ? null : var1;
   }

   public static boolean is(BlockState var0, ResourceLocation var1) {
      Block var2 = block(var1);
      return var2 != null && var0.is(var2);
   }

   public static ResourceLocation lamp(String var0) {
      return ResourceLocation.fromNamespaceAndPath("create_lac", "caged_light_" + var0);
   }

   public static boolean isControl(BlockState var0) {
      if (!is(var0, GEAR_SWITCH) && !is(var0, EMERGENCY_BUTTON)) {
         ResourceLocation var1 = BuiltInRegistries.BLOCK.getKey(var0.getBlock());
         return var1.getNamespace().equals("create_lac") && var1.getPath().startsWith("caged_light_");
      } else {
         return true;
      }
   }

   public static boolean placeLamp(Level var0, BlockPos var1, ResourceLocation var2, Direction var3, BlockPos var4, String var5, Channel var6) {
      return place(var0, var1, var2, AttachFace.FLOOR, var3, var4, var5, var6);
   }

   public static boolean place(Level var0, BlockPos var1, ResourceLocation var2, AttachFace var3, Direction var4, BlockPos var5, String var6, Channel var7) {
      Block var8 = block(var2);
      if (var8 == null) {
         return false;
      }

      try {
         BlockState var9 = var0.getBlockState(var1);
         BlockState var10 = orient(var9.is(var8) ? var9 : var8.defaultBlockState(), var3, var4);
         if (var9.is(var8)) {
            if (var9 != var10) {
               var0.setBlock(var1, var10, 3);
            }

            return true;
         } else if (!var10.canSurvive(var0, var1)) {
            return false;
         } else {
            var0.setBlock(var1, var10, 3);
            BlockEntity var11 = var0.getBlockEntity(var1);
            if (var11 != null && wire(var11, var7, RiftChannels.tunedShard(var0, var5, var6, 1))) {
               var11.setChanged();
               var0.sendBlockUpdated(var1, var10, var10, 3);
               return true;
            } else {
               var0.removeBlock(var1, false);
               return false;
            }
         }
      } catch (Throwable var12) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't set up a Lights & Controls control; the machines keep their own", var12);
         if (var0.getBlockState(var1).is(var8)) {
            var0.removeBlock(var1, false);
         }

         return false;
      }
   }

   public static boolean canPlace(Level var0, BlockPos var1, ResourceLocation var2, AttachFace var3, Direction var4) {
      Block var5 = block(var2);

      try {
         return var5 != null && orient(var5.defaultBlockState(), var3, var4).canSurvive(var0, var1);
      } catch (Throwable var7) {
         return false;
      }
   }

   private static BlockState orient(BlockState var0, AttachFace var1, Direction var2) {
      var0 = set(var0, BlockStateProperties.ATTACH_FACE, var1);
      if (var2.getAxis().isHorizontal()) {
         var0 = set(var0, BlockStateProperties.HORIZONTAL_FACING, var2);
      }

      for (Property var4 : var0.getProperties()) {
         if (var4.getName().equals("face") && var4.getValueClass() == AttachFace.class) {
            var0 = setAny(var0, var4, var1);
         } else if (var4.getName().equals("facing") && var4.getValueClass() == Direction.class) {
            var0 = setAny(var0, var4, var2);
         }
      }

      return var0;
   }

   private static <T extends Comparable<T>> BlockState set(BlockState var0, Property<T> var1, T var2) {
      return var0.hasProperty(var1) ? (BlockState)var0.setValue(var1, var2) : var0;
   }

   private static BlockState setAny(BlockState var0, Property var1, Object var2) {
      return var1.getPossibleValues().contains(var2) ? (BlockState)var0.setValue(var1, (Comparable)var2) : var0;
   }

   private static boolean wire(BlockEntity var0, Channel var1, ItemStack var2) throws ReflectiveOperationException {
      for (String var6 : new String[]{"freqContainer", "frequencySlots"}) {
         try {
            if (var0.getClass().getField(var6).get(var0) instanceof Container var8 && var8.getContainerSize() >= 2) {
               var8.setItem(0, new ItemStack(var1.item()));
               var8.setItem(1, var2.copy());
               var8.setChanged();
               return true;
            }
         } catch (NoSuchFieldException var9) {
         }
      }

      return false;
   }

   public static void remove(Level var0, BlockPos var1) {
      if (isControl(var0.getBlockState(var1))) {
         var0.removeBlock(var1, false);
      }
   }
}
