package com.riftwalk.client;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.light.Bloom;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.machine.SkyRifts.Rift;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class SkyRiftRenderer {
   private static BufferSource source;
   private static boolean bloomFixed;
   private static final int N = 192;
   private static boolean broken;
   private static boolean bloomBroken;
   private static final Map<Long, Float> FACE = new HashMap();
   private static float faceNow = 1.0F;
   private static Vec3 cam;
   private static double dmax;
   private static final Vec3[] A = new Vec3[193];
   private static final Vec3[] S = new Vec3[193];
   private static final Vec3[] V = new Vec3[193];
   private static final Vec3[] W = new Vec3[193];
   private static final double[] HW = new double[193];
   private static final double[] K = new double[193];

   private SkyRiftRenderer() {
   }

   private static BufferSource source() {
      if (source == null) {
         LinkedHashMap var0 = new LinkedHashMap();
         var0.put(RiftRenderTypes.SKY_FILL, new ByteBufferBuilder(262144));
         var0.put(RiftRenderTypes.SKY_GLOW, new ByteBufferBuilder(1048576));

         try {
            if (Bloom.available()) {
               var0.put(Bloom.skyType(), new ByteBufferBuilder(1048576));
               bloomFixed = true;
            }
         } catch (Throwable var2) {
            Bloom.fail(var2);
         }

         source = MultiBufferSource.immediateWithBuffers(var0, new ByteBufferBuilder(4096));
      }

      return source;
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void onStage(RenderLevelStageEvent var0) {
      if (var0.getStage() == Stage.AFTER_WEATHER && !broken) {
         Minecraft var1 = Minecraft.getInstance();
         if (var1.level != null) {
            List var2 = SkyRiftClient.visible(var0.getPartialTick().getGameTimeDeltaPartialTick(false));
            if (!var2.isEmpty()) {
               try {
                  cam = var0.getCamera().getPosition();
                  dmax = Math.max(64.0, var1.gameRenderer.getDepthFar() * 0.85);
                  float var3 = (float)var1.level.getGameTime() + var0.getPartialTick().getGameTimeDeltaPartialTick(false);
                  List var4 = var2;
                  ArrayList var5 = new ArrayList();

                  for (Rift var7 : (java.lang.Iterable<Rift>)(Object)(var2)) {
                     float var8 = SkyRifts.facing(var7, cam);
                     if (var8 > 0.003F) {
                        var5.add(
                           new Rift(var7.id(), var7.x(), var7.y(), var7.z(), var7.yaw(), var7.length(), var7.width(), var7.open(), var7.age(), var7.exit())
                        );
                     }

                     FACE.put(var7.id(), var8);
                  }

                  ArrayList var16 = var5;
                  BufferSource var17 = source();
                  VertexConsumer var18 = var17.getBuffer(RiftRenderTypes.SKY_FILL);
                  faceNow = 1.0F;
                  boolean var19 = (Boolean)RiftConfig.get(RiftConfig.SKY_ATMOSPHERE);
                  if (var19) {
                     for (Rift var10 : (java.lang.Iterable<Rift>)(Object)(var4)) {
                        storm(var18, var10, var3, false);
                     }
                  }

                  for (Rift var22 : (java.lang.Iterable<Rift>)(Object)(var16)) {
                     sample(var22);
                     faceNow = (Float)FACE.getOrDefault(var22.id(), 1.0F);
                     drawFill(var18, var22);
                  }

                  var17.endBatch(RiftRenderTypes.SKY_FILL);
                  VertexConsumer var21 = var17.getBuffer(RiftRenderTypes.SKY_GLOW);
                  boolean var23 = bloomFixed && !bloomBroken && Bloom.active();
                  if (var23) {
                     var21 = VertexMultiConsumer.create(var21, Bloom.dim(var17.getBuffer(Bloom.skyType()), 0.8F));
                  }

                  faceNow = 1.0F;
                  boolean var11 = var1.level.getRainLevel(1.0F) > 0.2F;

                  for (Rift var13 : (java.lang.Iterable<Rift>)(Object)(var19 ? var4 : List.of())) {
                     if (var11) {
                        storm(var21, var13, var3, true);
                     }

                     aurora(var21, var13, var3);
                     starStream(var21, var13, var3);
                  }

                  for (Rift var25 : (java.lang.Iterable<Rift>)(Object)(var16)) {
                     sample(var25);
                     faceNow = (Float)FACE.getOrDefault(var25.id(), 1.0F);
                     drawGlow(var21, var25, var3);
                     strands(var21, var25, var3);
                     if (var19) {
                        halo(var21, var25, var3);
                     }
                  }

                  var17.endBatch(RiftRenderTypes.SKY_GLOW);
                  if (var23) {
                     try {
                        var17.endBatch(Bloom.skyType());
                     } catch (Throwable var14) {
                        bloomBroken = true;
                        Bloom.fail(var14);
                     }
                  }
               } catch (Throwable var15) {
                  broken = true;
                  RiftWalkMod.LOGGER.error("Rift Walk: couldn't draw the sky rift; leaving it out", var15);
               }
            }
         }
      }
   }

   private static void sample(Rift var0) {
      for (int var1 = 0; var1 <= 192; var1++) {
         double var2 = var1 / 192.0;
         A[var1] = SkyRifts.axis(var0, var2);
         HW[var1] = SkyRifts.halfWidth(var0, var2);
      }

      for (int var7 = 0; var7 <= 192; var7++) {
         Vec3 var8 = A[Math.min(192, var7 + 1)].subtract(A[Math.max(0, var7 - 1)]).normalize();
         Vec3 var3 = A[var7].subtract(cam);
         double var4 = var3.length();
         V[var7] = var3.scale(1.0 / Math.max(var4, 0.001));
         S[var7] = SkyRifts.across(var0, var8);
         Vec3 var6 = var8.cross(V[var7]);
         W[var7] = var6.lengthSqr() < 1.0E-9 ? S[var7] : var6.normalize();
         K[var7] = Math.max(0.12, var4 * 0.0022);
      }
   }

   private static void drawFill(VertexConsumer var0, Rift var1) {
      float var2 = Math.min(1.0F, var1.open() * 3.0F);
      float[] var3 = var1.exit() ? new float[]{0.01F, 0.03F, 0.06F} : new float[]{0.02F, 0.01F, 0.06F};
      float[] var4 = var1.exit() ? new float[]{0.05F, 0.18F, 0.28F} : new float[]{0.16F, 0.06F, 0.3F};

      for (int var5 = 0; var5 < 192; var5++) {
         if (!(HW[var5] < 0.01) || !(HW[var5 + 1] < 0.01)) {
            for (int var6 = -1; var6 <= 1; var6 += 2) {
               Vec3 var7 = A[var5].add(S[var5].scale(var6 * HW[var5]));
               Vec3 var8 = A[var5 + 1].add(S[var5 + 1].scale(var6 * HW[var5 + 1]));
               Vec3 var9 = A[var5].add(S[var5].scale(var6 * HW[var5] * 0.7));
               Vec3 var10 = A[var5 + 1].add(S[var5 + 1].scale(var6 * HW[var5 + 1] * 0.7));
               quad(var0, A[var5], A[var5 + 1], var10, var9, var3, var2, var3, var2, var3, var2, var3, var2);
               quad(var0, var9, var10, var8, var7, var3, var2, var3, var2, var4, var2, var4, var2);
            }
         }
      }
   }

   private static final float[] STRAND_HOT = {1.0F, 0.96F, 0.8F};
   private static final float[] STRAND_GOLD = {1.0F, 0.74F, 0.26F};
   private static final float[] STRAND_DEEP = {1.0F, 0.45F, 0.1F};

   /**
    * 2.136: fine gold strands on the sky rift (moved here from the machine rifts). Each leaves the middle of the tear,
    * runs along the tear's line, fans sideways and waves like hair in a current;
    * white-hot where it leaves, gold along its length, amber and nearly gone at its end. Call after sample().
    */
   private static void strands(VertexConsumer g, Rift rift, float t) {
      float open = rift.open();
      // 2.147: the exit tear has them too (it had none)
      if (open <= 0.05F || StartupFx.level() < 1) {
         return;
      }
      // 2.138: a mix of the two placements the user picked. (a) A fringe: short strands all along both edges of the
      // tear, like frayed cloth. (b) Hanging strands: from the middle stretch of the tear they fall and draw together
      // toward the point below its centre, where the Spire's beam comes up.
      boolean rich = StartupFx.level() >= 2;
      int fringe = rich ? 84 : 36, steps = 8;
      Vec3 face = W[96];
      for (int i = 0; i < fringe; i++) {
         float h0 = SkyRifts.hash(rift.id() + 900L, i), h1 = SkyRifts.hash(rift.id() + 901L, i), h2 = SkyRifts.hash(rift.id() + 902L, i), h3 = SkyRifts.hash(rift.id() + 903L, i);
         int idx = 6 + (int)(h0 * 180.0F);
         double side = (i & 1) == 0 ? 1.0 : -1.0;
         Vec3 across = S[idx];
         Vec3 along = A[Math.min(192, idx + 1)].subtract(A[Math.max(0, idx - 1)]).normalize();
         // 2.151: sequenced. They used to be there, all of them, the moment the tear was a twentieth open. Each strand now
         // has its own moment in the opening (later ones as the tear widens), pushes out from the edge over a fifth of
         // it, and is drawn back in the same order reversed as the tear closes, before the tear itself seals
         float grow = Mth.clamp((open - (0.2F + 0.45F * h2)) / 0.2F, 0.0F, 1.0F);
         if (grow <= 0.0F) {
            continue;
         }
         grow = grow * grow * (3.0F - 2.0F * grow);
         double len = rift.width() * (0.5 + 1.3 * h1) * grow * (0.85 + 0.15 * Math.sin(t * 0.05 + h2 * 6.283));
         double wave = len * (0.08 + 0.1 * h3), speed = 0.07 + 0.06 * h1, freq = 3.0 + 4.0 * h2;
         double w0 = Math.max(K[idx] * 1.2, rift.width() * 0.02);
         Vec3 start = A[idx].add(across.scale(side * HW[idx])), prev = start;
         for (int q = 1; q <= steps; q++) {
            double f = q / (double)steps, pf = (q - 1) / (double)steps;
            Vec3 p = start.add(across.scale(side * len * f))
               .add(along.scale(wave * f * Math.sin(f * freq - t * speed + h0 * 6.283)))
               .add(0.0, -0.35 * len * f * f, 0.0);
            float[] col = f < 0.25 ? STRAND_HOT : (f < 0.7 ? STRAND_GOLD : STRAND_DEEP);
            float flow = (float)(0.55 + 0.45 * Math.sin(f * 7.0 - t * 0.2 + h3 * 6.283));
            line(g, prev, p, W[idx], W[idx], w0 * (1.0 - 0.75 * pf), w0 * (1.0 - 0.75 * f), col, grow * (float)(1.0 - pf) * flow, grow * (float)(1.0 - f) * flow);
            prev = p;
         }
      }
      int hang = rich ? 30 : 12;
      steps = 16;
      double drop = Math.max(40.0, rift.width() * 3.0);
      Vec3 gather = A[96].add(0.0, -drop, 0.0);
      for (int i = 0; i < hang; i++) {
         float h0 = SkyRifts.hash(rift.id() + 910L, i), h1 = SkyRifts.hash(rift.id() + 911L, i), h2 = SkyRifts.hash(rift.id() + 912L, i), h3 = SkyRifts.hash(rift.id() + 913L, i);
         int idx = 56 + (int)(h0 * 80.0F);
         double side = (i & 1) == 0 ? 1.0 : -1.0;
         Vec3 start = A[idx].add(S[idx].scale(side * HW[idx] * (0.4 + 0.6 * h1)));
         // the hanging strands come last and fall slowly: each lets itself down from the tear in its own time
         float fall = Mth.clamp((open - (0.35F + 0.3F * h1)) / 0.2F, 0.0F, 1.0F);
         if (fall <= 0.0F) {
            continue;
         }
         fall = fall * fall * (3.0F - 2.0F * fall);
         double reach = (0.55 + 0.45 * h2) * fall;
         Vec3 belly = start.add(0.0, -drop * 0.55, 0.0).add(S[idx].scale(side * rift.width() * (0.6 + 1.2 * h3)));
         double wave = drop * (0.015 + 0.02 * h3), speed = 0.05 + 0.05 * h1;
         double w0 = Math.max(K[idx] * 1.4, rift.width() * 0.025);
         Vec3 prev = start;
         for (int q = 1; q <= steps; q++) {
            double f = q / (double)steps * reach, pf = (q - 1) / (double)steps * reach;
            double o = 1.0 - f;
            Vec3 p = start.scale(o * o).add(belly.scale(2.0 * o * f)).add(gather.scale(f * f))
               .add(S[idx].scale(wave * Math.sin(f * 9.0 - t * speed + h0 * 6.283) * f))
               .add(face.scale(0.5 * wave * Math.cos(f * 7.0 - t * speed * 0.8 + h1 * 6.283) * f));
            float[] col = f < 0.2 ? STRAND_HOT : (f < 0.6 ? STRAND_GOLD : STRAND_DEEP);
            float flow = (float)(0.6 + 0.4 * Math.sin(f * 10.0 - t * 0.15 + h3 * 6.283));
            float a0 = fall * (float)(1.0 - pf / reach * 0.85) * flow, a1 = fall * (float)(1.0 - f / reach * 0.85) * flow;
            line(g, prev, p, face, face, w0 * (1.0 - 0.6 * pf), w0 * (1.0 - 0.6 * f), col, a0 * (q == 1 ? 0.0F : 1.0F), a1);
            prev = p;
         }
      }
   }

   private static void drawGlow(VertexConsumer var0, Rift var1, float var2) {
      float var3 = var1.open();
      boolean var4 = var1.exit();
      float[] var5 = var4 ? new float[]{0.2F, 0.65F, 0.9F} : new float[]{0.55F, 0.28F, 1.0F};
      float[] var6 = new float[]{0.35F, 0.85F, 1.0F};
      float[] var7 = new float[]{1.0F, 0.45F, 0.95F};
      float[] var8 = new float[]{1.0F, 1.0F, 1.0F};
      float[] var9 = new float[]{0.0F, 0.0F, 0.0F};

      for (int var10 = 0; var10 < 192; var10++) {
         for (int var11 = -1; var11 <= 1; var11 += 2) {
            double var12 = var1.width() * 0.45 * var3 + K[var10] * 8.0;
            double var14 = var1.width() * 0.45 * var3 + K[var10 + 1] * 8.0;
            Vec3 var16 = A[var10].add(S[var10].scale(var11 * HW[var10]));
            Vec3 var17 = A[var10 + 1].add(S[var10 + 1].scale(var11 * HW[var10 + 1]));
            Vec3 var18 = A[var10].add(S[var10].scale(var11 * (HW[var10] + var12)));
            Vec3 var19 = A[var10 + 1].add(S[var10 + 1].scale(var11 * (HW[var10 + 1] + var14)));
            quad(var0, var16, var17, var19, var18, var5, 0.32F * var3, var5, 0.32F * var3, var9, 0.0F, var9, 0.0F);
            Vec3 var20 = A[var10].add(S[var10].scale(var11 * (HW[var10] + var1.width() * 1.6 * var3)));
            Vec3 var21 = A[var10 + 1].add(S[var10 + 1].scale(var11 * (HW[var10 + 1] + var1.width() * 1.6 * var3)));
            quad(var0, var16, var17, var21, var20, var5, 0.07F * var3, var5, 0.07F * var3, var9, 0.0F, var9, 0.0F);
         }
      }

      Vec3 var46 = new Vec3(0.0, 1.0, 0.0);

      for (int var47 = 4; var47 < 188; var47 += 6) {
         if (!(HW[var47] < 1.0)) {
            float var49 = 0.6F + 0.4F * Mth.sin(var2 * 0.05F + var47);
            Vec3 var13 = A[var47];
            Vec3 var52 = var13.add(0.0, -(70.0F + 50.0F * SkyRifts.hash(var1.id() + 3L, var47)), 0.0);
            Vec3 var15 = var46.cross(V[var47]);
            var15 = var15.lengthSqr() < 1.0E-6 ? S[var47] : var15.normalize();
            double var55 = HW[var47] * 0.8;
            quad(
               var0,
               var13.add(var15.scale(-var55)),
               var13.add(var15.scale(var55)),
               var52.add(var15.scale(var55 * 1.6)),
               var52.add(var15.scale(-var55 * 1.6)),
               var5,
               0.05F * var3 * var49,
               var5,
               0.05F * var3 * var49,
               var9,
               0.0F,
               var9,
               0.0F
            );
         }
      }

      Vec3 var48 = cam.subtract(var1.centre());
      Vec3 var50 = var1.dir();
      Vec3 var51 = new Vec3(-var50.z, 0.0, var50.x);
      double var53 = var48.dot(var50) / var1.length() * 0.22;
      double var56 = var48.dot(var51) / var1.length() * 0.9 + (cam.y - var1.y()) / var1.length() * 0.5;

      for (int var57 = 0; var57 < 9; var57++) {
         float var60 = 0.12F + 0.76F * SkyRifts.hash(var1.id() + 101L, var57);
         float var64 = (SkyRifts.hash(var1.id() + 102L, var57) - 0.5F) * 0.9F;
         double var70 = var60 + var53 * 0.35;
         double var23 = var64 + var56 * 0.35;
         if (!(var70 < 0.05) && !(var70 > 0.95)) {
            int var25 = (int)Math.round(var70 * 192.0);
            double var26 = HW[var25];
            double var28 = var26 * (0.95 - Math.abs(var23)) * 1.1;
            if (!(var28 < 0.5)) {
               float[] var30 = SkyRifts.hash(var1.id() + 103L, var57) < 0.5 ? new float[]{0.45F, 0.2F, 0.9F} : new float[]{0.1F, 0.6F, 0.75F};
               Vec3 var31 = A[var25].add(S[var25].scale(var23 * var26));
               soft(var0, var31, S[var25], S[var25].cross(V[var25]), var28, var30, (0.22F + 0.12F * SkyRifts.hash(var1.id() + 104L, var57)) * var3);
            }
         }
      }

      for (int var58 = 0; var58 < 420; var58++) {
         float var61 = 0.3F + 1.2F * SkyRifts.hash(var1.id() + 7L, var58);
         double var65 = Mth.frac(SkyRifts.hash(var1.id() + 5L, var58) + var53 * var61);
         double var22 = SkyRifts.hash(var1.id() + 6L, var58) * 2.0F - 1.0F + var56 * var61;
         if (!(var65 < 0.03) && !(var65 > 0.97)) {
            int var24 = (int)Math.round(var65 * 192.0);
            if (!(Math.abs(var22) > 0.88) && !(HW[var24] < 0.6)) {
               Vec3 var83 = A[var24].add(S[var24].scale(var22 * HW[var24]));
               float var87 = 0.55F + 0.45F * Mth.sin(var2 * 0.15F + var58 * 2.3F);
               double var27 = K[var24] * (1.2 + 2.2 * SkyRifts.hash(var1.id() + 8L, var58));
               float[] var29 = var58 % 7 == 0 ? new float[]{0.7F, 0.85F, 1.0F} : var8;
               star(var0, var83, S[var24], S[var24].cross(V[var24]), var27, var29, var87 * var3);
            }
         }
      }

      float var59 = var3 > 0.13F && var3 < 0.55F ? Mth.sin((float) Math.PI * (var3 - 0.13F) / 0.42F) : 0.0F;
      if (var59 > 0.01F) {
         Vec3 var62 = SkyRifts.normal(var1);
         double var66 = var1.width() / 120.0;

         for (int var75 = 3; var75 < 189; var75 += 3) {
            if (!(HW[var75] < 2.0)) {
               long var78 = var1.id() * 7L + var75 * 13;
               double var84 = (SkyRifts.hash(var78, 1) - 0.5) * 1.2;
               double var89 = Math.sin(Math.PI * var75 / 192.0);
               double var92 = var59 * (30.0F + 50.0F * SkyRifts.hash(var78, 2)) * var89 * var66;
               double var94 = (6.0F + 8.0F * SkyRifts.hash(var78, 3)) * var66;
               double var33 = (SkyRifts.hash(var78, 4) - 0.5) * 2.0 + Math.sin(var2 * 0.04 + var75 * 0.2) * 0.5;
               Vec3 var35 = A[var75].add(S[var75].scale(var84 * HW[var75]));

               for (int var36 = 1; var36 <= 6; var36++) {
                  double var37 = var36 / 6.0;
                  Vec3 var39 = A[var75].add(S[var75].scale(var84 * HW[var75] + var33 * var92 * 0.35 * var37 * var37)).add(var62.scale(var92 * var37));
                  float var40 = (float)(1.0 - (var37 - 0.16666667F));
                  float var41 = (float)(1.0 - var37);
                  double var42 = var94 * (1.0 - (var37 - 0.16666667F) * 0.8);
                  double var44 = var94 * (1.0 - var37 * 0.8);
                  line(var0, var35, var39, W[var75], W[var75], var42 * 1.8, var44 * 1.8, var5, 0.12F * var59 * var40, 0.12F * var59 * var41);
                  line(var0, var35, var39, W[var75], W[var75], var42 * 0.35, var44 * 0.35, var8, 0.3F * var59 * var40 * var40, 0.3F * var59 * var41 * var41);
                  if (var36 == 3 || var36 == 5) {
                     soft(var0, var39, S[var75], S[var75].cross(V[var75]).normalize(), var94 * (var36 == 3 ? 2.2 : 3.0), var5, 0.12F * var59 * var41);
                  }

                  var35 = var39;
               }
            }
         }
      }

      float[] var63 = var4 ? new float[]{0.3F, 0.75F, 1.0F} : new float[]{0.7F, 0.4F, 1.0F};

      for (int var67 = 0; var67 < 4; var67++) {
         double var71 = var2 * (0.0035 + 0.0012 * var67) + var67 * 1.7;
         double var79 = 0.35 + 0.15 * var67;
         Vec3 var85 = null;
         float var88 = 0.0F;

         for (int var90 = 2; var90 <= 190; var90++) {
            if (HW[var90] < 1.5) {
               var85 = null;
            } else {
               double var91 = var90 / 192.0;
               double var93 = Math.sin(var91 * Math.PI * (3 + var67) + var71) * var79 + 0.15 * Math.sin(var91 * 23.0 + var71 * 2.3);
               Vec3 var32 = A[var90].add(S[var90].scale(var93 * HW[var90]));
               float var95 = (float)(0.13 * var3 * Math.sin(var91 * Math.PI) * (0.6 + 0.4 * Math.sin(var91 * 40.0 - var2 * 0.05 + var67)));
               if (var85 != null) {
                  line(var0, var85, var32, W[var90 - 1], W[var90], K[var90 - 1] * 10.0, K[var90] * 10.0, var63, var88, var95);
               }

               var85 = var32;
               var88 = var95;
            }
         }
      }

      for (int var68 = 0; var68 < 192; var68++) {
         if (!(HW[var68] < 0.01) || !(HW[var68 + 1] < 0.01)) {
            float var72 = flicker(var2, var68);
            float var76 = flicker(var2, var68 + 1);

            for (int var80 = -1; var80 <= 1; var80 += 2) {
               Vec3 var82 = A[var68].add(S[var68].scale(var80 * HW[var68]));
               Vec3 var86 = A[var68 + 1].add(S[var68 + 1].scale(var80 * HW[var68 + 1]));
               line(
                  var0,
                  var82,
                  var86,
                  W[var68],
                  W[var68 + 1],
                  K[var68] * 7.0,
                  K[var68 + 1] * 7.0,
                  var4 ? var6 : var7,
                  0.35F * var3 * var72,
                  0.35F * var3 * var76
               );
               line(
                  var0, var82, var86, W[var68], W[var68 + 1], K[var68] * 3.0, K[var68 + 1] * 3.0, var4 ? var8 : var6, 0.7F * var3 * var72, 0.7F * var3 * var76
               );
               line(var0, var82, var86, W[var68], W[var68 + 1], K[var68] * 1.2, K[var68 + 1] * 1.2, var8, 0.95F * var3, 0.95F * var3);
            }
         }
      }

      float var69 = Mth.clamp(var3 * 6.0F, 0.0F, 1.0F) * Mth.clamp(0.35F + var1.age() / 1800.0F + var3 * 0.3F, 0.0F, 1.0F);

      for (int var73 = 0; var73 < 44; var73++) {
         crack(var0, var1, var73, var69, var2, var4 ? var6 : var7, 0);
      }

      if (var3 < 0.3F) {
         float var74 = (var3 < 0.12F ? var3 / 0.12F : 1.0F - (var3 - 0.12F) / 0.18F) * 0.9F;

         for (int var77 = 0; var77 < 192; var77++) {
            double var81 = Mth.clamp(var3 * 8.0F - Math.abs(var77 / 192.0 - 0.5) * 2.5, 0.0, 1.0);
            if (!(var81 <= 0.0)) {
               line(
                  var0,
                  A[var77],
                  A[var77 + 1],
                  S[var77],
                  S[var77 + 1],
                  K[var77] * 4.0,
                  K[var77 + 1] * 4.0,
                  var8,
                  (float)(var74 * var81),
                  (float)(var74 * var81)
               );
            }
         }
      }
   }

   private static void storm(VertexConsumer var0, Rift var1, float var2, boolean var3) {
      float var4 = var1.open();
      if (!(var4 < 0.02F)) {
         Vec3 var5 = var1.centre();
         int var6 = 70;

         for (int var7 = 0; var7 < var6; var7++) {
            float var8 = SkyRifts.hash(var1.id() + 201L, var7);
            float var9 = SkyRifts.hash(var1.id() + 202L, var7);
            float var10 = SkyRifts.hash(var1.id() + 203L, var7);
            double var11 = var1.length() * (0.25 + 0.6 * var8);
            double var13 = var9 * Math.PI * 2.0 + var2 * 6.0E-4 * (200.0 / var11);
            double var15 = var5.y + (var10 - 0.6) * var1.width() * 0.6;
            Vec3 var17 = new Vec3(var5.x + Math.cos(var13) * var11, var15, var5.z + Math.sin(var13) * var11);
            Vec3 var18 = var17.subtract(cam);
            double var19 = var18.length();
            if (!(var19 < 1.0)) {
               var18 = var18.scale(1.0 / var19);
               Vec3 var21 = var18.cross(new Vec3(0.0, 1.0, 0.0));
               var21 = var21.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var21.normalize();
               Vec3 var22 = var21.cross(var18).normalize();
               double var23 = var1.width() * (0.8 + 1.2 * SkyRifts.hash(var1.id() + 204L, var7)) * Math.min(1.0, var4 * 1.5);
               if (!var3) {
                  float var25 = 0.05F + 0.05F * var10;
                  soft(var0, var17, var21, var22.scale(0.55), var23, new float[]{var25 * 1.1F, var25, var25 * 1.6F}, 0.55F * Math.min(1.0F, var4 * 2.0F));
               } else {
                  long var30 = (long)(var2 / 4.0F);
                  if (SkyRifts.hash(var1.id() + var30 * 7L, var7) > 0.985F) {
                     float var27 = 0.6F + 0.4F * SkyRifts.hash(var1.id() + var30, var7 + 5);
                     soft(var0, var17, var21, var22.scale(0.6), var23 * 0.8, new float[]{0.7F, 0.55F, 1.0F}, 0.35F * var27 * var4);
                     soft(var0, var17, var21, var22, var23 * 0.25, new float[]{1.0F, 1.0F, 1.0F}, 0.5F * var27 * var4);
                  }
               }
            }
         }
      }
   }

   private static void aurora(VertexConsumer var0, Rift var1, float var2) {
      float var3 = var1.open();
      if (!(var3 < 0.3F)) {
         float var4 = SkyRiftClient.night() * ((Integer)RiftConfig.get(RiftConfig.SKY_NIGHT_GLOW)).intValue() / 100.0F;
         float var5 = (var3 - 0.3F) / 0.7F * (1.0F + 1.6F * var4);
         Vec3 var6 = var1.centre();
         float[] var7 = var1.exit() ? new float[]{0.3F, 0.9F, 1.0F} : new float[]{0.25F, 1.0F, 0.6F};
         float[] var8 = new float[]{0.6F, 0.3F, 1.0F};
         float[] var9 = new float[]{0.0F, 0.0F, 0.0F};
         int var10 = 64;
         if (var4 > 0.05F) {
            for (int var11 = 0; var11 < 2; var11++) {
               double var12 = var1.length() * (0.17 + 0.07 * var11);
               double var14 = SkyRifts.hash(var1.id() + 311L, var11) * Math.PI * 2.0 + var2 * 7.0E-4 * (var11 % 2 == 0 ? -1 : 1);
               double var16 = 2.2 + 0.9 * SkyRifts.hash(var1.id() + 312L, var11);
               Vec3 var18 = null;
               Vec3 var19 = null;
               Vec3 var20 = null;
               float var21 = 0.0F;

               for (int var22 = 0; var22 <= var10; var22++) {
                  double var23 = (double)var22 / var10;
                  double var25 = var14 + var16 * var23;
                  double var27 = var12 * (1.0 + 0.08 * Math.sin(var25 * 4.0 + var2 * 0.015 + var11));
                  double var29 = var6.x + Math.cos(var25) * var27;
                  double var31 = var6.z + Math.sin(var25) * var27;
                  double var33 = var6.y - 70.0 + 10.0 * Math.sin(var25 * 6.0 + var2 * 0.025);
                  double var35 = var6.y + 20.0 + 10.0 * Math.sin(var25 * 3.0 - var2 * 0.02 + var11);
                  Vec3 var37 = new Vec3(var29, var33, var31);
                  Vec3 var38 = new Vec3(var29, var33 + (var35 - var33) * 0.3, var31);
                  Vec3 var39 = new Vec3(var29, var35, var31);
                  float var40 = (float)Math.sin(Math.PI * var23);
                  float var41 = 0.5F + 0.5F * Mth.sin((float)(var25 * 18.0 + var2 * 0.12 + var11 * 3));
                  float var42 = var5 * var4 * var40 * var41 * 0.8F;
                  if (var18 != null) {
                     quad(var0, var18, var37, var38, var19, var7, 0.3F * var21, var7, 0.3F * var42, var8, 0.22F * var42, var8, 0.22F * var21);
                     quad(var0, var19, var38, var39, var20, var8, 0.22F * var21, var8, 0.22F * var42, var9, 0.0F, var9, 0.0F);
                  }

                  var18 = var37;
                  var19 = var38;
                  var20 = var39;
                  var21 = var42;
               }
            }
         }

         for (int var43 = 0; var43 < 3; var43++) {
            double var44 = var1.length() * (0.36 + 0.13 * var43);
            double var45 = SkyRifts.hash(var1.id() + 301L, var43) * Math.PI * 2.0 + var2 * 4.0E-4 * (var43 % 2 == 0 ? 1 : -1);
            double var46 = 1.6 + 0.8 * SkyRifts.hash(var1.id() + 302L, var43);
            Vec3 var47 = null;
            Vec3 var48 = null;
            Vec3 var49 = null;
            float var50 = 0.0F;

            for (int var51 = 0; var51 <= var10; var51++) {
               double var52 = (double)var51 / var10;
               double var53 = var45 + var46 * var52;
               double var54 = var44 * (1.0 + 0.06 * Math.sin(var53 * 3.0 + var2 * 0.012 + var43));
               double var55 = var6.x + Math.cos(var53) * var54;
               double var56 = var6.z + Math.sin(var53) * var54;
               double var57 = var6.y - 15.0 + 6.0 * Math.sin(var53 * 5.0 + var2 * 0.02);
               double var58 = var6.y + 45.0 + 12.0 * Math.sin(var53 * 4.0 - var2 * 0.015 + var43);
               Vec3 var59 = new Vec3(var55, var57, var56);
               Vec3 var60 = new Vec3(var55, var57 + (var58 - var57) * 0.35, var56);
               Vec3 var61 = new Vec3(var55, var58, var56);
               float var62 = (float)Math.sin(Math.PI * var52);
               float var63 = 0.55F + 0.45F * Mth.sin((float)(var53 * 14.0 + var2 * 0.09 + var43 * 2));
               float var64 = var5 * var62 * var63;
               if (var47 != null) {
                  quad(var0, var47, var59, var60, var48, var7, 0.28F * var50, var7, 0.28F * var64, var8, 0.14F * var64, var8, 0.14F * var50);
                  quad(var0, var48, var60, var61, var49, var8, 0.14F * var50, var8, 0.14F * var64, var9, 0.0F, var9, 0.0F);
               }

               var47 = var59;
               var48 = var60;
               var49 = var61;
               var50 = var64;
            }
         }
      }
   }

   private static void halo(VertexConsumer var0, Rift var1, float var2) {
      float var3 = SkyRiftClient.night() * ((Integer)RiftConfig.get(RiftConfig.SKY_NIGHT_GLOW)).intValue() / 100.0F;
      float var4 = var1.open();
      if (!(var3 < 0.05F) && !(var4 < 0.2F)) {
         float[] var5 = new float[]{0.55F, 0.3F, 1.0F};
         float var6 = 0.85F + 0.15F * Mth.sin(var2 * 0.02F);
         double var7 = 0.0;

         for (int var9 = 0; var9 <= 192; var9++) {
            var7 = Math.max(var7, HW[var9]);
         }

         double var16 = Math.max(var1.length() * 0.16, var7 * 2.4 + 20.0);
         int var11 = Math.max(3, (int)Math.ceil(var1.length() / (var16 * 0.9)));

         for (int var12 = 0; var12 < var11; var12++) {
            int var13 = (int)Math.round((0.12 + 0.76 * (var11 == 1 ? 0.5 : (double)var12 / (var11 - 1))) * 192.0);
            Vec3 var14 = S[var13];
            Vec3 var15 = S[var13].cross(V[var13]).normalize();
            soft(var0, A[var13], var14, var15, var16 * (0.7 + 0.3 * Math.sin(Math.PI * var13 / 192.0)), var5, 0.2F * var3 * var4 * faceNow * var6);
         }
      }
   }

   private static void starStream(VertexConsumer var0, Rift var1, float var2) {
      float var3 = var1.open();
      if (!(var3 < 0.25F)) {
         Vec3 var4 = var1.centre();
         float[] var5 = new float[]{0.9F, 0.95F, 1.0F};

         for (int var6 = 0; var6 < 170; var6++) {
            float var7 = SkyRifts.hash(var1.id() + 401L, var6);
            float var8 = SkyRifts.hash(var1.id() + 402L, var6);
            float var9 = SkyRifts.hash(var1.id() + 403L, var6);
            double var10 = 900.0F + 900.0F * var8;
            double var12 = Mth.frac(var2 / var10 + var7);
            Vec3 var14 = spiral(var1, var4, var6, var7, var9, var12);
            Vec3 var15 = spiral(var1, var4, var6, var7, var9, Math.max(0.0, var12 - 0.025));
            float var16 = (float)(Math.min(1.0, var12 * 6.0) * Math.min(1.0, (1.0 - var12) * 5.0)) * var3 * 0.8F;
            if (!(var16 < 0.01F)) {
               Vec3 var17 = var14.subtract(cam).normalize();
               Vec3 var18 = var14.subtract(var15).cross(var17);
               var18 = var18.lengthSqr() < 1.0E-9 ? new Vec3(0.0, 1.0, 0.0) : var18.normalize();
               double var19 = Math.max(0.15, var14.distanceTo(cam) * 0.0022) * (1.2 + 1.5 * var9);
               line(var0, var15, var14, var18, var18, var19 * 0.2, var19, var5, 0.0F, var16);
            }
         }
      }
   }

   private static Vec3 spiral(Rift var0, Vec3 var1, int var2, float var3, float var4, double var5) {
      double var7 = var0.length() * (0.9 + 0.7 * var4);
      double var9 = var7 * Math.pow(1.0 - var5, 1.4) + 2.0;
      double var11 = var3 * Math.PI * 2.0 + var5 * 3.2;
      double var13 = var1.y + (var4 - 0.5) * var0.width() * 2.0 * (1.0 - var5) + 30.0 * (1.0 - var5) * Math.sin(var2);
      return new Vec3(var1.x + Math.cos(var11) * var9, var13, var1.z + Math.sin(var11) * var9);
   }

   private static float flicker(float var0, int var1) {
      return 0.75F + 0.25F * Mth.sin(var0 * 0.6F + var1 * 1.7F) * Mth.sin(var0 * 0.37F + var1 * 0.9F);
   }

   private static void crack(VertexConsumer var0, Rift var1, int var2, float var3, float var4, float[] var5, int var6) {
      long var7 = var1.id() * 13L + var2 * 7919L + var6 * 104729L;
      double var9 = 0.06 + 0.88 * SkyRifts.hash(var7, 0);
      int var11 = SkyRifts.hash(var7, 1) < 0.5 ? -1 : 1;
      int var12 = Mth.clamp((int)Math.round(var9 * 192.0), 1, 191);
      if (!(HW[var12] < 1.0)) {
         double var13 = var1.width() / 34.0 * 1.45;
         int var15 = (int)(8.0F + 14.0F * SkyRifts.hash(var7, 2));
         int var16 = (int)Math.ceil(var15 * var3);
         double var17 = 0.0;
         double var19 = var9;
         double var21 = (SkyRifts.hash(var7, 3) - 0.5) * 1.2;
         Vec3 var23 = A[var12].add(S[var12].scale(var11 * HW[var12]));
         float var24 = 0.6F + 0.4F * Mth.sin(var4 * 0.3F + var2 * 3.1F);

         for (int var25 = 0; var25 < var16; var25++) {
            var21 += (SkyRifts.hash(var7, 10 + var25) - 0.5) * 0.35;
            double var26 = (1.6 + 2.2 * SkyRifts.hash(var7, 30 + var25)) * var13;
            var17 += var26 * Math.cos(var21);
            var19 += var26 * Math.sin(var21) / var1.length();
            if (var19 < 0.02 || var19 > 0.98) {
               break;
            }

            int var28 = Mth.clamp((int)Math.round(var19 * 192.0), 0, 192);
            Vec3 var29 = A[var28].add(S[var28].scale(var11 * (HW[var28] + Math.max(0.5, var17))));
            float var30 = 1.0F - (float)var25 / var15;
            Vec3 var31 = var29.subtract(var23);
            Vec3 var32 = var31.cross(V[var28]);
            var32 = var32.lengthSqr() < 1.0E-9 ? S[var28] : var32.normalize();
            line(
               var0, var23, var29, var32, var32, K[var28] * 3.2 * var30, K[var28] * 3.2 * var30, var5, 0.4F * var30 * var24 * var3, 0.4F * var30 * var24 * var3
            );
            line(
               var0,
               var23,
               var29,
               var32,
               var32,
               K[var28] * 1.1 * var30,
               K[var28] * 1.1 * var30,
               new float[]{1.0F, 1.0F, 1.0F},
               0.7F * var30 * var24 * var3,
               0.7F * var30 * var24 * var3
            );
            if (var6 == 0 && (var25 == 4 || var25 == 10)) {
               crack(var0, var1, var2 + 100 + var25, var3 * 0.8F, var4, var5, 1);
            }

            var23 = var29;
         }
      }
   }

   private static void v(VertexConsumer var0, Vec3 var1, float[] var2, float var3) {
      double var4 = var1.x - cam.x;
      double var6 = var1.y - cam.y;
      double var8 = var1.z - cam.z;
      double var10 = Math.sqrt(var4 * var4 + var6 * var6 + var8 * var8);
      if (var10 > dmax) {
         double var12 = dmax / var10;
         var4 *= var12;
         var6 *= var12;
         var8 *= var12;
      }

      var0.addVertex((float)var4, (float)var6, (float)var8).setColor(var2[0], var2[1], var2[2], Mth.clamp(var3 * faceNow, 0.0F, 1.0F));
   }

   private static void quad(
      VertexConsumer var0,
      Vec3 var1,
      Vec3 var2,
      Vec3 var3,
      Vec3 var4,
      float[] var5,
      float var6,
      float[] var7,
      float var8,
      float[] var9,
      float var10,
      float[] var11,
      float var12
   ) {
      v(var0, var1, var5, var6);
      v(var0, var2, var7, var8);
      v(var0, var3, var9, var10);
      v(var0, var4, var11, var12);
   }

   private static void line(VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, Vec3 var4, double var5, double var7, float[] var9, float var10, float var11) {
      quad(
         var0,
         var1.add(var3.scale(-var5 / 2.0)),
         var2.add(var4.scale(-var7 / 2.0)),
         var2.add(var4.scale(var7 / 2.0)),
         var1.add(var3.scale(var5 / 2.0)),
         var9,
         var10,
         var9,
         var11,
         var9,
         var11,
         var9,
         var10
      );
   }

   private static void soft(VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, double var4, float[] var6, float var7) {
      float[] var8 = new float[]{0.0F, 0.0F, 0.0F};
      Vec3[] var9 = new Vec3[]{var2.scale(var4), var3.scale(var4), var2.scale(-var4), var3.scale(-var4)};

      for (int var10 = 0; var10 < 4; var10++) {
         Vec3 var11 = var9[var10].add(var9[(var10 + 1) % 4]).scale(0.5);
         quad(var0, var1, var1.add(var9[var10]), var1.add(var11), var1.add(var9[(var10 + 1) % 4]), var6, var7, var8, 0.0F, var8, 0.0F, var8, 0.0F);
      }
   }

   private static void disc(VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, double var4, float[] var6, float var7) {
      int var8 = 24;

      for (int var9 = 0; var9 < var8; var9 += 2) {
         Vec3 var10 = dirOn(var2, var3, var9, var8).scale(var4);
         Vec3 var11 = dirOn(var2, var3, var9 + 1, var8).scale(var4);
         Vec3 var12 = dirOn(var2, var3, var9 + 2, var8).scale(var4);
         float[] var13 = new float[]{var6[0] * 1.6F, var6[1] * 1.6F, var6[2] * 1.6F};
         quad(
            var0,
            var1,
            var1.add(var10),
            var1.add(var11),
            var1.add(var12),
            var6,
            var7,
            var9 < var8 / 2 ? var13 : var6,
            var7,
            var9 < var8 / 2 ? var13 : var6,
            var7,
            var9 < var8 / 2 ? var13 : var6,
            var7
         );
      }
   }

   private static Vec3 dirOn(Vec3 var0, Vec3 var1, int var2, int var3) {
      double var4 = var2 * Math.PI * 2.0 / var3;
      return var0.scale(Math.cos(var4)).add(var1.scale(Math.sin(var4)));
   }

   private static void star(VertexConsumer var0, Vec3 var1, Vec3 var2, Vec3 var3, double var4, float[] var6, float var7) {
      quad(
         var0,
         var1.add(var2.scale(-var4)),
         var1.add(var3.scale(-var4)),
         var1.add(var2.scale(var4)),
         var1.add(var3.scale(var4)),
         var6,
         var7,
         var6,
         var7,
         var6,
         var7,
         var6,
         var7
      );
   }
}
