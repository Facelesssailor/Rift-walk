package com.riftwalk.compat.create;

import com.riftwalk.RiftConfig;
import com.simibubi.create.content.kinetics.base.AbstractEncasedShaftBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;

public class RiftKineticPortBlock extends AbstractEncasedShaftBlock implements IBE<RiftKineticPortBlockEntity> {
   public RiftKineticPortBlock(Properties var1) {
      super(var1);
   }

   public void appendHoverText(ItemStack var1, TooltipContext var2, List<Component> var3, TooltipFlag var4) {
      double var5 = (Double)RiftConfig.get(RiftConfig.KINETIC_STRESS_PER_RPM);
      double var7 = (Double)RiftConfig.get(RiftConfig.KINETIC_FE_PER_RPM);
      var3.add(Component.translatable("tooltip.riftwalk.kinetic_port.rates", new Object[]{fmt(var5), fmt(var7)}).withStyle(ChatFormatting.GRAY));
      var3.add(
         Component.translatable(
               "tooltip.riftwalk.kinetic_port.example",
               new Object[]{
                  String.format("%,d", new Object[]{Math.round(64.0 * var5)}),
                  String.format("%,d", new Object[]{Math.round(64.0 * var7)}),
                  String.format("%,d", new Object[]{Math.round(256.0 * var5)}),
                  String.format("%,d", new Object[]{Math.round(256.0 * var7)})
               }
            )
            .withStyle(ChatFormatting.DARK_AQUA)
      );
   }

   private static String fmt(double var0) {
      return var0 == Math.rint(var0) ? String.valueOf((long)var0) : String.format("%.1f", new Object[]{var0});
   }

   public Class<RiftKineticPortBlockEntity> getBlockEntityClass() {
      return RiftKineticPortBlockEntity.class;
   }

   public BlockEntityType<? extends RiftKineticPortBlockEntity> getBlockEntityType() {
      return (BlockEntityType<? extends RiftKineticPortBlockEntity>)CreateCompat.KINETIC_PORT_BE.get();
   }
}
