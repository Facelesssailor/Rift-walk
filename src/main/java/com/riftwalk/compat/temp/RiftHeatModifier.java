package com.riftwalk.compat.temp;

import com.momosoftworks.coldsweat.api.temperature.modifier.TempModifier;
import com.momosoftworks.coldsweat.api.util.Temperature.Trait;
import com.riftwalk.machine.HeatSources;
import java.util.function.Function;
import net.minecraft.world.entity.LivingEntity;

public class RiftHeatModifier extends TempModifier {
   protected Function<Double, Double> calculate(LivingEntity var1, Trait var2) {
      double var3 = HeatSources.heatAt(var1.level(), var1.getX(), var1.getY() + var1.getBbHeight() * 0.5, var1.getZ());
      return var2x -> var2x + var3;
   }
}
