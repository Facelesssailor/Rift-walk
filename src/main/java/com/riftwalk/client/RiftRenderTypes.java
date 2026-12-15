package com.riftwalk.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderType.CompositeState;

public final class RiftRenderTypes extends RenderType {
   public static final RenderType GLOW = create(
      "riftwalk_glow",
      DefaultVertexFormat.POSITION_COLOR,
      Mode.QUADS,
      1536,
      false,
      true,
      CompositeState.builder()
         .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
         .setWriteMaskState(COLOR_WRITE)
         // 2.107.1: double-sided. The glow was back-face culled, so any strip wound the other way round (the lab
         // beam, the Spire pillar, tapered strokes) vanished entirely depending on which side the camera was on.
         .setCullState(NO_CULL)
         .setTransparencyState(LIGHTNING_TRANSPARENCY)
         .createCompositeState(false)
   );
   /** 2.163: the same as GLOW, under its own name so it can be drawn after the Rift Gate's dark fill (LateGlow.over*). */
   public static final RenderType GLOW_OVER = create(
      "riftwalk_glow_over",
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
         .createCompositeState(false)
   );
   public static final RenderType SKY_FILL = create(
      "riftwalk_sky_fill",
      DefaultVertexFormat.POSITION_COLOR,
      Mode.QUADS,
      65536,
      false,
      true,
      CompositeState.builder()
         .setShaderState(POSITION_COLOR_SHADER)
         .setWriteMaskState(COLOR_WRITE)
         .setCullState(NO_CULL)
         .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
         .createCompositeState(false)
   );
   public static final RenderType SKY_GLOW = create(
      "riftwalk_sky_glow",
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
         .createCompositeState(false)
   );

   /**
    * 2.143: draws nothing of its own; it inverts the colours of whatever is already on screen behind it (white source,
    * blend ONE_MINUS_DST_COLOR / ZERO). Depth-tested, so only what lies beyond the surface is inverted.
    */
   public static final RenderType INVERT = create(
      "riftwalk_invert",
      DefaultVertexFormat.POSITION_COLOR,
      Mode.QUADS,
      8192,
      false,
      true,
      CompositeState.builder()
         .setShaderState(POSITION_COLOR_SHADER)
         .setWriteMaskState(COLOR_WRITE)
         .setCullState(NO_CULL)
         .setTransparencyState(new net.minecraft.client.renderer.RenderStateShard.TransparencyStateShard("riftwalk_invert", () -> {
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(
               com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
               com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO,
               com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ZERO,
               com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE
            );
         }, () -> {
            com.mojang.blaze3d.systems.RenderSystem.disableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
         }))
         .createCompositeState(false)
   );

   private RiftRenderTypes(String var1, VertexFormat var2, Mode var3, int var4, boolean var5, boolean var6, Runnable var7, Runnable var8) {
      super(var1, var2, var3, var4, var5, var6, var7, var8);
   }
}
