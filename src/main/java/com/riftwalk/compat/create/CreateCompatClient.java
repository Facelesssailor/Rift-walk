package com.riftwalk.compat.create;

import com.simibubi.create.content.kinetics.base.ShaftRenderer;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;

public final class CreateCompatClient {
   private CreateCompatClient() {
   }

   public static void registerRenderers(RegisterRenderers var0) {
      var0.registerBlockEntityRenderer((BlockEntityType)CreateCompat.KINETIC_PORT_BE.get(), ShaftRenderer::new);
      var0.registerBlockEntityRenderer(CreateCompat.MOUTH_BE.get(), CorridorMouthRenderer::new);
   }

   public static void registerVisuals() {
      SimpleBlockEntityVisualizer.builder(CreateCompat.KINETIC_PORT_BE.get())
         .factory(SingleAxisRotatingVisual::shaft)
         .skipVanillaRender(var0 -> false)
         .apply();
   }
}
