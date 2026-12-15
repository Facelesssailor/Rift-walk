package com.riftwalk.compat.light;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import java.lang.reflect.Field;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.fml.ModList;

public final class Bloom {
   private static Boolean available;
   private static boolean broken;
   @Nullable
   private static Field enabledField;

   private Bloom() {
   }

   public static boolean available() {
      if (available == null) {
         ModList var0 = ModList.get();
         available = var0.isLoaded("veil") && !var0.isLoaded("iris") && !var0.isLoaded("oculus");
         if (available) {
            try {
               Class var1 = Class.forName("foundry.veil.impl.client.render.pipeline.VeilBloomRenderer");
               enabledField = var1.getDeclaredField("enabled");
               enabledField.setAccessible(true);
            } catch (Throwable var2) {
               enabledField = null;
            }
         }
      }

      return available && !broken;
   }

   public static boolean active() {
      if (available() && (Boolean)RiftConfig.get(RiftConfig.BLOOM)) {
         try {
            return enabledField == null || enabledField.getBoolean(null);
         } catch (Throwable var1) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static RenderType glowType() {
      return VeilBloomTypes.GLOW;
   }

   public static RenderType skyType() {
      return VeilBloomTypes.SKY;
   }

   public static void fail(Throwable var0) {
      broken = true;
      RiftWalkMod.LOGGER.warn("Rift Walk: Veil bloom failed, switching it off ({})", var0.toString());
   }

   public static VertexConsumer dim(final VertexConsumer var0, final float var1) {
      return new VertexConsumer() {
         public VertexConsumer addVertex(float var1x, float var2, float var3) {
            var0.addVertex(var1x, var2, var3);
            return this;
         }

         public VertexConsumer setColor(int var1x, int var2, int var3, int var4) {
            var0.setColor(var1x, var2, var3, (int)(var4 * var1));
            return this;
         }

         public VertexConsumer setUv(float var1x, float var2) {
            var0.setUv(var1x, var2);
            return this;
         }

         public VertexConsumer setUv1(int var1x, int var2) {
            var0.setUv1(var1x, var2);
            return this;
         }

         public VertexConsumer setUv2(int var1x, int var2) {
            var0.setUv2(var1x, var2);
            return this;
         }

         public VertexConsumer setNormal(float var1x, float var2, float var3) {
            var0.setNormal(var1x, var2, var3);
            return this;
         }
      };
   }
}
