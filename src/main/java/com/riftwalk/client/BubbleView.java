package com.riftwalk.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.BubbleZones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;

/**
 * 2.143: looking out of a time field. For a viewer inside one (a core's bubble or a Chrono Loom's field), the world
 * beyond the field's wall is shown in inverted colours: the wall is drawn as a sphere that inverts whatever is behind
 * it. Things inside the field are nearer than the wall, so they keep their colours. Off at machineEffects 0.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class BubbleView {
   private static BufferSource source;
   private static boolean broken;

   private BubbleView() {
   }

   @SubscribeEvent
   public static void onStage(RenderLevelStageEvent ev) {
      if (ev.getStage() != Stage.AFTER_WEATHER || broken || StartupFx.level() < 1) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }
      Vec3 cam = ev.getCamera().getPosition();
      BubbleZones.Zone z = BubbleZones.at(cam, mc.level.getGameTime());
      if (z == null) {
         return;
      }
      try {
         if (source == null) {
            source = MultiBufferSource.immediate(new ByteBufferBuilder(8192));
         }
         // the wall, pulled in to just inside the far plane when the field is wider than the view distance
         double far = Math.max(48.0, mc.gameRenderer.getDepthFar() * 0.8);
         Vec3 c = z.centre().subtract(cam);
         float R = z.radius();
         VertexConsumer g = source.getBuffer(RiftRenderTypes.INVERT);
         int lon = 32, lat = 16;
         for (int i = 0; i < lat; i++) {
            float a0 = Mth.PI * i / lat - Mth.HALF_PI, a1 = Mth.PI * (i + 1) / lat - Mth.HALF_PI;
            for (int j = 0; j < lon; j++) {
               float b0 = Mth.TWO_PI * j / lon, b1 = Mth.TWO_PI * (j + 1) / lon;
               put(g, c, R, a0, b0, far);
               put(g, c, R, a0, b1, far);
               put(g, c, R, a1, b1, far);
               put(g, c, R, a1, b0, far);
            }
         }
         source.endBatch(RiftRenderTypes.INVERT);
      } catch (Throwable t) {
         broken = true;
         RiftWalkMod.LOGGER.warn("Rift Walk: the inverted view out of a time field failed and is switched off", t);
      }
   }

   private static void put(VertexConsumer g, Vec3 c, float R, float lat, float lon, double far) {
      double x = c.x + R * Mth.cos(lat) * Mth.cos(lon), y = c.y + R * Mth.sin(lat), z = c.z + R * Mth.cos(lat) * Mth.sin(lon);
      double d = Math.sqrt(x * x + y * y + z * z);
      if (d > far) {
         double k = far / d;
         x *= k;
         y *= k;
         z *= k;
      }
      g.addVertex((float)x, (float)y, (float)z).setColor(1.0F, 1.0F, 1.0F, 1.0F);
   }
}
