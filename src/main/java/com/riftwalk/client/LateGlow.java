package com.riftwalk.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.riftwalk.compat.light.Bloom;
import java.util.LinkedHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class LateGlow {
   private static BufferSource source;
   private static boolean bloom;

   private LateGlow() {
   }

   private static BufferSource source() {
      if (source == null) {
         LinkedHashMap var0 = new LinkedHashMap();
         // 2.163: every other glow first; then the translucent black inside the Rift Gate's tear, darkening it (and any
         // glow behind the gate, review 2.163 C2); then the gate's own portal light, laid over the black
         var0.put(RiftRenderTypes.GLOW, new ByteBufferBuilder(1048576));
         var0.put(RiftRenderTypes.SKY_FILL, new ByteBufferBuilder(262144));
         var0.put(RiftRenderTypes.GLOW_OVER, new ByteBufferBuilder(524288));

         try {
            if (Bloom.available()) {
               var0.put(Bloom.glowType(), new ByteBufferBuilder(1048576));
               bloom = true;
            }
         } catch (Throwable var2) {
            Bloom.fail(var2);
         }

         source = MultiBufferSource.immediateWithBuffers(var0, new ByteBufferBuilder(4096));
      }

      return source;
   }

   @Nullable
   public static VertexConsumer bloomOnly() {
      BufferSource var0 = source();
      return bloom && Bloom.active() ? Bloom.dim(var0.getBuffer(Bloom.glowType()), 0.55F) : null;
   }

   /** The glow buffer alone, never the bloom pass: for wide faint surfaces (the ward's veil) that would flood the bloom. */
   public static VertexConsumer plain() {
      return source().getBuffer(RiftRenderTypes.GLOW);
   }

   /**
    * 2.163: a translucent fill drawn just before the glow (colour only, no depth written, depth-tested): black at some
    * alpha darkens what lies behind it, and everything in the glow buffers still shows on top of it.
    */
   public static VertexConsumer fill() {
      return source().getBuffer(RiftRenderTypes.SKY_FILL);
   }

   /** 2.163: the portal's own light, drawn after the dark fill: like plain() and glow(). */
   public static VertexConsumer overPlain() {
      return source().getBuffer(RiftRenderTypes.GLOW_OVER);
   }

   public static VertexConsumer overGlow() {
      BufferSource var0 = source();
      VertexConsumer var1 = var0.getBuffer(RiftRenderTypes.GLOW_OVER);
      return bloom && Bloom.active() ? VertexMultiConsumer.create(var1, Bloom.dim(var0.getBuffer(Bloom.glowType()), 0.7F)) : var1;
   }

   public static VertexConsumer glow() {
      BufferSource var0 = source();
      VertexConsumer var1 = var0.getBuffer(RiftRenderTypes.GLOW);
      return bloom && Bloom.active() ? VertexMultiConsumer.create(var1, Bloom.dim(var0.getBuffer(Bloom.glowType()), 0.7F)) : var1;
   }

   @SubscribeEvent
   public static void onStage(RenderLevelStageEvent var0) {
      if (var0.getStage() == Stage.AFTER_WEATHER || var0.getStage() == Stage.AFTER_LEVEL) {
         if (source == null) {
            return;
         }

         try {
            source.endBatch();
         } catch (Throwable var2) {
            if (!bloom) {
               throw var2;
            }

            bloom = false;
            Bloom.fail(var2);
         }
      }
   }
}
