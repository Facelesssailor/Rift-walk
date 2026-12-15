package com.riftwalk.compat.light;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;

final class VeilBloomTypes extends RenderType {
   private static final OutputStateShard BLOOM = bloomShard();
   static final RenderType GLOW = create(
      "riftwalk_glow_bloom",
      DefaultVertexFormat.POSITION_COLOR,
      Mode.QUADS,
      1536,
      false,
      true,
      CompositeState.builder()
         .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
         .setWriteMaskState(COLOR_WRITE)
         .setCullState(NO_CULL)
         .setTransparencyState(LIGHTNING_TRANSPARENCY)
         .setOutputState(BLOOM)
         .createCompositeState(false)
   );
   static final RenderType SKY = create(
      "riftwalk_sky_bloom",
      DefaultVertexFormat.POSITION_COLOR,
      Mode.QUADS,
      65536,
      false,
      true,
      CompositeState.builder()
         .setShaderState(POSITION_COLOR_SHADER)
         .setWriteMaskState(COLOR_WRITE)
         .setCullState(NO_CULL)
         .setTransparencyState(LIGHTNING_TRANSPARENCY)
         .setOutputState(BLOOM)
         .createCompositeState(false)
   );

   private VeilBloomTypes(String var1, VertexFormat var2, Mode var3, int var4, boolean var5, boolean var6, Runnable var7, Runnable var8) {
      super(var1, var2, var3, var4, var5, var6, var7, var8);
   }

   private static OutputStateShard bloomShard() {
      try {
         return (OutputStateShard)Class.forName("foundry.veil.api.client.render.VeilRenderSystem").getField("BLOOM_SHARD").get(null);
      } catch (ReflectiveOperationException var1) {
         throw new IllegalStateException("Veil's bloom output isn't where Rift Walk expects it", var1);
      }
   }
}
