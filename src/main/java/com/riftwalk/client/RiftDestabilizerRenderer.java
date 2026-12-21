package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftDestabilizerBlock;
import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftDestabilizerPartBlock;
import com.riftwalk.machine.RiftProjectorBlock;
import com.riftwalk.machine.RiftDestabilizerPartBlock.Kind;
import com.riftwalk.registry.ModBlocks;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RiftDestabilizerRenderer implements BlockEntityRenderer<RiftDestabilizerBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/rift_destabilizer.json");
   private static final int STEEL = 0;
   private static final int RUBBER = 8;
   private static final int AMBER = 12;
   private static final int SCREEN = 13;
   private static final int GLOW_RED = 14;
   private static final int GLASS = 15;
   private static final float[] HOT = new float[]{0.88F, 0.78F, 1.0F};
   private static final float[] DEEP = new float[]{0.52F, 0.16F, 0.96F};
   private static final int CRACKS = 80;
   private static boolean previewFailed;
   private static final float BOARD_Y = 1.7F;
   private static final float[] WHITE = new float[]{1.0F, 1.0F, 1.0F};
   private static final float[] SHEATH = new float[]{0.66F, 0.42F, 1.0F};
   private static final Map<Long, Integer> GROUND = new HashMap();
   private static long groundAt = Long.MIN_VALUE;

   public RiftDestabilizerRenderer(Context var1) {
   }

   static Set<String> addons(Level var0, RiftDestabilizerBlockEntity var1) {
      BlockState var2 = var0.getBlockState(RiftDestabilizerBlockEntity.at(var1.getBlockPos(), var1.getFacing(), 0, 0, 2));
      // 2.108: besides the add-on pedestal, the overload desk's live state rides in the same key set (lamps, lever,
      // key, covers, cage, strain bar), so its model nodes switch with show / hide keys
      return var2.is((Block)ModBlocks.RIFT_DESTABILIZER_PART.get()) && var2.getValue(RiftDestabilizerPartBlock.KIND) == Kind.PEDESTAL
         ? Set.of("pedestal")
         : var1.panelKeys(0.0F);
   }

   public void render(RiftDestabilizerBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      long perf0 = System.nanoTime();
      try {
         this.render0(var1, var2, var3, var4, var5, var6);
      } finally {
         Perf.add(2, System.nanoTime() - perf0);
      }
   }

   private void render0(RiftDestabilizerBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (var1.getLevel() instanceof ClientLevel) {
         this.renderInWorld(var1, var2, var3, var4, var5, var6);
      } else if (!previewFailed) {
         try {
            this.renderInWorld(var1, var2, var3, var4, var5, var6);
         } catch (Throwable var8) {
            previewFailed = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: couldn't draw the machine outside the world ({}); leaving it out", var8.toString());
         }
      }
   }

   private void renderInWorld(RiftDestabilizerBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      Level var7 = var1.getLevel();
      if (var7 != null && (Boolean)var1.getBlockState().getValue(RiftDestabilizerBlock.FORMED)) {
         MachineModel.Aux var8 = MachineModel.aux(MODEL);
         if (var8 != null) {
            BlockPos var9 = var1.getBlockPos();
            float var10 = (float)var7.getGameTime() + var2;
            float var11 = var1.shownStrength(var2);
            float var12 = 0.9F + 0.1F * Mth.sin(var10 * 1.7F) * Mth.sin(var10 * 0.61F + 1.0F);
            float var13 = -var1.getFacing().toYRot();
            boolean var14 = var1.isEstopped();
            float var15 = var14 ? 1.0F : Mth.clamp(1.0F - (var10 - (float)var1.getPressedAt()) / 8.0F, 0.0F, 1.0F);
            VertexConsumer var16 = var4.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS));
            Vec3 var17 = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(var9.getX() + 0.5, var9.getY(), var9.getZ() + 0.5);
            int var18 = (int)var9.asLong() * 31 + (int)(var9.asLong() >> 32);
            VertexConsumer var19 = LateGlow.glow();
            var3.pushPose();
            var3.translate(0.5, 0.0, 0.5);
            RiftDestabilizerRenderer.Cable var20 = cable(var1, var7, var9);
            if (var20 != null) {
               drawCable(var3.last(), var16, var19, var20, var17, var6, var11, var10);
            }

            float var21 = var8.core()[1];
            float var22 = var21 + 30.0F;
            boolean var23 = false;
            if (var1.hasField()) {
               Vec3 var24 = var1.getFieldCentre().subtract(var9.getX() + 0.5, var9.getY(), var9.getZ() + 0.5);
               double var25 = var1.getFieldRadius();
               double var27 = var24.x * var24.x + var24.z * var24.z;
               if (var27 < var25 * var25 * 0.98) {
                  float var29 = (float)(var24.y + Math.sqrt(var25 * var25 - var27));
                  if (var29 > var21 + 2.0F) {
                     var22 = var29;
                     var23 = true;
                  }
               } else {
                  var22 = var21 + 44.0F;
               }
            }

            int var49 = var1.getDownCause();
            float var50 = var10 - (float)var1.getDownAt();
            boolean var26 = var1.getRival() != null && var11 > 0.01F;
            Vec3 var51 = new Vec3(0.0, var8.core()[1], 0.0);
            if (var1.hasField()) {
               Vec3 var28 = var1.getFieldCentre().subtract(var9.getX() + 0.5, var9.getY(), var9.getZ() + 0.5);
               float var53 = var1.getFieldRadius();
               Matrix4f var30 = var3.last().pose();
               if (var49 == 2 && var50 >= 0.0F && var50 < 16.0F) {
                  float var31 = var50 / 16.0F;
                  shell(var30, var19, var17, var28, var53 * (1.0F + 0.35F * var31), 0.9F * (1.0F - var31) * (1.0F - var31), var10, var18);
               }

               if (var49 == 4 && var50 >= 0.0F && var50 < 70.0F) {
                  collapse(var30, var19, var17, var7, var9, var28, var51, var53, var50, var10, var18);
               }
            }

            if (var26) {
               interference(var3.last().pose(), var19, var17, var9, var1.getRival(), var51, var11, var10);
            }

            float var52 = var1.bloomAmount(var2);
            float var54 = var1.seedAmount(var2);
            float var55 = var1.beamAmount(var2);
            float var56 = var1.openAmount(var2);
            float var32 = 0.2F * var56;
            Vec3 var33 = new Vec3(0.0, var21 + var32, 0.0);
            Vec3 var34 = new Vec3(0.0, var33.y + (var22 - var33.y) * var55, 0.0);
            var1.cascadeState = null;
            if (var11 > 0.01F && var52 > 0.001F && var1.hasField()) {
               Vec3 var35 = var1.getFieldCentre().subtract(var9.getX() + 0.5, var9.getY(), var9.getZ() + 0.5);
               float var36 = var1.getFieldRadius();
               float var37 = var11;
               if (var26) {
                  var36 *= 1.0F + 0.012F * Mth.sin(var10 * 2.3F) + 0.008F * Mth.sin(var10 * 5.1F);
                  var37 *= hash1(var18 + (int)(var10 / 2.0F)) > 0.3F ? 1.0F : 0.25F;
               } else if (var49 == 3 && !var1.isPowered()) {
                  var37 *= hash1(var18 * 3 + (int)(var10 / 1.5F)) > 0.45F ? 1.0F : 0.1F;
               }

               double var38 = var35.y - 4.0;
               Vec3 var40 = var23 ? var34.subtract(var35).normalize() : new Vec3(0.0, 1.0, 0.0);
               Cascade var41 = new Cascade(var40, var36, var35.y - var38, var52, var18);
               boolean var42 = var52 < 0.999F;
               if (var42) {
                  var1.cascadeState = new double[]{var40.x, var40.y, var40.z, var52};
               }

               float var43 = var1.fieldSettled(var2);
               Matrix4f var44 = var3.last().pose();
               film(
                  var44,
                  var19,
                  var17,
                  var35,
                  var36,
                  var38,
                  var42 ? var41 : null,
                  var37 * (0.012F + 0.03F * (1.0F - var43)),
                  var37 * (0.16F + 0.4F * (1.0F - var43)),
                  var10
               );
               if (var42) {
                  pourEdge(var44, var19, var17, var35, var36, var38, var41, var37, var10);
                  streams(var44, var19, var17, var35, var36, var38, var41, var37, var10, var18);
               }

               float var45 = smooth(Mth.clamp((var52 - 0.85F) / 0.15F, 0.0F, 1.0F));
               if (var45 > 0.01F) {
                  shell(var44, var19, var17, var35, var36, var37 * var45, var10, var18);
               }

               float var46 = (float)Mth.clamp((var36 - var17.distanceTo(var35)) / 3.0, 0.0, 1.0) * var43;
               if (var46 > 0.01F && RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_SCREEN_WARP)) {
                  starDome(var44, var19, var17, var35, var36, var38, var46 * var11, var10, var18);
               }

               if (!var42) {
                  for (float[] var48 : var1.crossRipples) {
                     crossRipple(var44, var19, var17, var35, var36, new Vec3(var48[0], var48[1], var48[2]), var10 - var48[3], var11);
                  }
               }

               if (var23 && var55 > 0.999F) {
                  strike(var44, var19, var17, var35, var36, var34, var11 * Math.max(0.4F, var54), var10);
               }

               groundLine(var44, var19, var17, var7, var9, var35, var36, var38, var42 ? var41 : null, var11, var10);
               tears(var44, var19, var17, var9, var35, var36, var11 * var43, var10, var18);
            }

            if (var54 > 0.01F && var55 > 0.01F) {
               seed(var3.last().pose(), var19, var17, var34, var54, var52, var10);
            }

            var3.mulPose(Axis.YP.rotationDegrees(var13));
            RiftDestabilizerRenderer.Ctx var57 = new RiftDestabilizerRenderer.Ctx(
               var16,
               LevelRenderer.getLightColor(var7, var9.above(3)),
               var6,
               var8.glowFrom(),
               var10,
               var1.spinAngle(var2),
               var11,
               0.1F + 0.9F * var11 * var12,
               var1.isOn(),
               var1.isPowered(),
               var14,
               var1.energyFraction(),
               var1.leverPosition(var2),
               var15,
               new float[]{var1.ringAngle(0, var2), var1.ringAngle(1, var2), var1.ringAngle(2, var2), var1.ringAngle(3, var2)},
               var1.openAmount(var2),
               var1.runAmount(var2),
               // 2.112: the rings shake themselves off-axis through the last fifteen seconds of an overload
               Math.max(var1.joltAmount(var2), var1.getOverloadTicks() > 0 && var1.getOverloadTicks() <= 300 ? 1.6F * (1.0F - var1.getOverloadTicks() / 300.0F) : 0.0F),
               addons(var7, var1)
            );
            // 2.109: the Blender-authored start-up clip, driven by the shown strength (plays backward on shut-down)
            Clips.Clip var301 = Clips.get(MODEL, "startup");
            float var302 = var301 == null ? 0.0F : var11 * (var301.frames() - 1);
            // 2.110: a consequence (stall, slam, drop) plays its own clip from the moment it happened, 20 frames a second
            int var303 = var1.getEventKind();
            float var304 = var10 - (float)var1.getEventAt();
            Clips.Clip var305 = var303 <= 0 ? null : Clips.get(MODEL, var303 == 1 ? "stall" : (var303 == 2 ? "slam" : (var303 == 4 ? "vent" : "drop")));
            if (var305 != null && var304 >= 0.0F && var304 < var305.frames() - 1) {
               var301 = var305;
               var302 = var304;
            }
            Clips.begin(var301, var302);
            // 2.114: through an overload everything works loose: a looping rattle clip, heavier as the countdown runs out
            if (var1.getOverloadTicks() > 0) {
               float var323 = 1.0F - var1.getOverloadTicks() / (float)RiftDestabilizerBlockEntity.OVERLOAD_TICKS;
               Clips.loop(Clips.get(MODEL, "rattle"), var10, 0.15F + 1.6F * var323 * var323);
            }
            TowerLights.begin();
            drawNode(var8.root(), var3, var57);
            Clips.end();
            if (!var57.addons().contains("pedestal")) {
               readout(var1, var3, var4);
            }

            float var58 = var1.chargeAmount(var2);
            if (var58 > 0.01F) {
               Vec3 var59 = var17.yRot(-var13 * (float) (Math.PI / 180.0));
               Vec3 var60 = vec(var8.core()).add(0.0, var32 + 0.06 * Mth.sin(var10 * 0.07F) * var11, 0.0);
               coreEffects(
                  var3.last().pose(), var19, var59, vec(var8.lens()), var60, var8.tips(), var8.ring(), Math.max(0.55F * var58, var56), var12, var10, var18
               );
               // 0.3.7.9: the beam stops under a roof built over the machine (it used to go straight through)
               LightClip.frame(var1.getLevel(), var9, var13, 0.0);
               float beamTop = LightClip.up(var60, (float)var60.y + (var22 - (float)var60.y) * var55, 900);
               DestabRadiance.draw(
                  var19, var3.last().pose(), var59, var9, var60, beamTop, var55, var23 && var55 > 0.999F, var58, var10
               );
               if (var55 > 0.01F) {
                  float var39 = beamTop;
                  // 2.113: through the last fifteen seconds of an overload the beam gutters
                  float var322 = var1.getOverloadTicks() > 0 && var1.getOverloadTicks() <= 300 ? 0.3F + 0.7F * Fx.hash((long)(var10 / 2.0F), 5) : 1.0F;
                  beam(var3.last().pose(), var19, var59, var60, var39, var23 && var55 > 0.999F, Math.max(0.4F, var55) * Math.max(0.5F, var11) * var322, var10);
               }
            }

            // 2.110: each capacitor drum's terminal glows as it charges, one after another
            // 2.112: the glow sits on the drums themselves (it was drawn on the ring tips by the core), and at
            // ignition each drum dumps into the core in turn: a jagged arc from the drum top to the core
            float var306 = var1.getCapCharge() * 4.0F;
            float[][] var307 = {{1.85F, 3.12F, -1.82F}, {1.85F, 3.12F, 1.82F}, {-1.85F, 3.12F, 1.82F}, {-1.85F, 3.12F, -1.82F}};
            Vec3 var311 = var17.yRot(-var13 * (float) (Math.PI / 180.0));
            Vec3 var313 = vec(var8.core());
            float var314 = var11 * 100.0F;
            for (int var308 = 0; var308 < 4; var308++) {
               Vec3 var310 = new Vec3(var307[var308][0], var307[var308][1], var307[var308][2]);
               float var309 = Mth.clamp(var306 - var308, 0.0F, 1.0F);
               if (var309 > 0.01F) {
                  float var312 = var309 * (0.8F + 0.2F * Mth.sin(var10 * 0.3F + var308));
                  flare(var3.last().pose(), var19, var311, var310, 0.9F, new float[]{0.45F, 0.85F, 1.0F}, 0.45F * var312);
                  flare(var3.last().pose(), var19, var311, var310, 0.3F, new float[]{1.0F, 1.0F, 1.0F}, 0.8F * var312);
               }
               if (var309 > 0.01F && var309 < 1.0F) {
                  // the band of light that climbs the drum as it fills
                  Fx.ringBand(var19, var3.last().pose(), var311, new Vec3(var307[var308][0], 1.2F + 1.8F * var309, var307[var308][2]), new Vec3(1, 0, 0), new Vec3(0, 0, 1), 0.78F, 0.22F, new float[]{0.45F, 0.85F, 1.0F}, new float[]{1.0F, 1.0F, 1.0F}, 0.7F, var10 * 0.05F);
               }
               float var315 = (var314 - (2.0F + 4.0F * var308)) / 5.0F;
               if (var315 > 0.0F && var315 < 1.0F && var1.getOverloadTicks() <= 0) {
                  float var316 = 1.0F - var315;
                  Vec3 var317 = var310;
                  for (int var318 = 1; var318 <= 6; var318++) {
                     float var319 = var318 / 6.0F;
                     long var320 = (long)(var10 / 2.0F) * 31L + var308 * 7L;
                     Vec3 var321 = var318 == 6 ? var313 : var310.lerp(var313, var319).add((Fx.hash(var320, var318) - 0.5) * 0.7, (Fx.hash(var320, var318 + 9) - 0.5) * 0.7, (Fx.hash(var320, var318 + 18) - 0.5) * 0.7);
                     Fx.seg(var19, var3.last().pose(), var311, var317, var321, 0.16F, new float[]{0.45F, 0.85F, 1.0F}, 0.9F * var316);
                     Fx.seg(var19, var3.last().pose(), var311, var317, var321, 0.05F, new float[]{1.0F, 1.0F, 1.0F}, var316);
                     var317 = var321;
                  }
                  flare(var3.last().pose(), var19, var311, var310, 1.6F, new float[]{0.45F, 0.85F, 1.0F}, 0.8F * var316);
               }
            }
            LightClip.frame(var1.getLevel(), var9, var13, 0.0);
            com.riftwalk.machine.PlainExterior.frame(var1.getLevel(), var9);
            TowerLights.draw(var19, var3.last().pose(), var17.yRot(-var13 * (float) (Math.PI / 180.0)), TowerLights.take(var3.last().pose()), var10, var9.asLong());
            // 2.109: overload arcs and draw-in, and the frozen detonation, whether or not the machine is still charged
            if (var1.getOverloadTicks() > 0 || var1.getRuptureAt() > 0L && var10 - (float)var1.getRuptureAt() < 700.0F) {
               DestabRadiance.overload(var19, var3.last().pose(), var17.yRot(-var13 * (float) (Math.PI / 180.0)), var1, vec(var8.core()), var8.tips(), var10);
            }

            var3.popPose();
         }
      }
   }

   private static Vec3 vec(float[] var0) {
      return new Vec3(var0[0], var0[1], var0[2]);
   }

   private static void drawNode(MachineModel.Node var0, PoseStack var1, RiftDestabilizerRenderer.Ctx var2) {
      if (var0.shownWith(var2.addons())) {
         var1.pushPose();
         float var3 = 0.0F;
         if (var0.anim == MachineModel.Anim.BURST) {
            var3 = Mth.frac(Mth.sin(var0.px * 12.9898F + var0.py * 78.233F + var0.pz * 37.719F) * 43758.547F);
            float var4 = Mth.sqrt(var0.px * var0.px + var0.py * var0.py + var0.pz * var0.pz);
            float var5 = var0.lift * var2.open + var2.run * 0.07F * Mth.sin(var2.time * 0.08F + var3 * 6.283F);
            float var6 = var4 < 1.0E-4F ? 0.0F : var5 / var4;
            var1.translate(var0.px * (1.0F + var6), var0.py * (1.0F + var6), var0.pz * (1.0F + var6));
         } else {
            var1.translate(var0.px, var0.py, var0.pz);
         }

         if (var0.rx != 0.0F || var0.ry != 0.0F || var0.rz != 0.0F) {
            var1.mulPose(new Quaternionf().rotationXYZ(var0.rx, var0.ry, var0.rz));
         }
         Clips.apply(var0.name, var1);

         switch (var0.anim) {
            case SPIN:
               if (var0.stage >= 0 && var0.stage < 3) {
                  float var14 = var2.run * 0.06F + var2.jolt * 0.05F;
                  if (var14 > 5.0E-4F) {
                     var1.mulPose(Axis.XP.rotation(var14 * Mth.sin(var2.time * 0.11F + var0.stage * 2.1F)));
                     var1.mulPose(Axis.ZP.rotation(var14 * Mth.cos(var2.time * 0.093F + var0.stage * 1.3F)));
                  }

                  if (var0.stage == 0 && var2.jolt > 0.01F) {
                     var1.translate(
                        var2.jolt * 0.04F * Mth.sin(var2.time * 9.1F),
                        var2.jolt * 0.03F * Mth.sin(var2.time * 7.3F),
                        var2.jolt * 0.04F * Mth.sin(var2.time * 8.2F)
                     );
                  }
               }

               float var15 = var0.stage >= 0 ? var2.rings[Math.min(3, var0.stage)] : var2.spin * var0.spinSpeed;
               var1.mulPose((var0.spinAxis == 0 ? Axis.XP : (var0.spinAxis == 1 ? Axis.YP : Axis.ZP)).rotation(var15));
               break;
            case LIFT:
               var1.translate(0.0F, 0.2F * var2.open + var0.lift * Mth.sin(var2.time * 0.07F) * var2.s + var2.run * 0.03F * Mth.sin(var2.time * 0.023F), 0.0F);
               break;
            case LEVER:
               var1.mulPose(Axis.XP.rotation(var0.lift * (0.5F - var2.lever)));
               break;
            case PRESS:
               var1.translate(0.0F, -var0.lift * var2.press, 0.0F);
         }

         if (var0.anim == MachineModel.Anim.BURST && var2.run > 0.01F) {
            var1.mulPose(Axis.XP.rotation(var2.run * 0.35F * Mth.sin(var2.time * 0.05F + var3 * 9.0F)));
            var1.mulPose(Axis.ZP.rotation(var2.run * 0.35F * Mth.cos(var2.time * 0.043F + var3 * 5.0F)));
         }

         Pose var16 = var1.last();
         float[] var17 = var0.baked;
         VertexConsumer var18 = LateGlow.bloomOnly();

         for (int var7 = 0; var7 < var0.quadBox.length; var7++) {
            MachineModel.Box var8 = (MachineModel.Box)var0.boxes.get(var0.quadBox[var7]);
            float var9 = shade(var8, var2);
            int var10 = -1;
            int var11 = var2.light;
            if (var9 >= 0.0F) {
               int var12 = Mth.clamp((int)(var9 * 255.0F), 20, 255);
               boolean var13 = var8.mat() != 12 && var8.mat() != 14 && var8.mat() != 13;
               var10 = (byte)(var13
                  ? 0xFF000000 | (int)(var12 * 0.86F) << 16 | (int)(var12 * 0.52F) << 8 | var12
                  : 0xFF000000 | var12 << 16 | var12 << 8 | var12);
               var11 = 15728880;
            }

            if (var18 != null && var9 > 0.15F && var8.mat() != 15) {
               for (int var21 = 0; var21 < 4; var21++) {
                  int var23 = var7 * 32 + var21 * 8;
                  var18.addVertex(var16.pose(), var17[var23], var17[var23 + 1], var17[var23 + 2]).setColor(var10);
               }
            }

            for (int var22 = 0; var22 < 4; var22++) {
               int var24 = var7 * 32 + var22 * 8;
               var2.vc
                  .addVertex(var16, var17[var24], var17[var24 + 1], var17[var24 + 2])
                  .setColor(var10)
                  .setUv(var17[var24 + 3], var17[var24 + 4])
                  .setOverlay(var2.overlay)
                  .setLight(var11)
                  .setNormal(var16, var17[var24 + 5], var17[var24 + 6], var17[var24 + 7]);
            }
         }

         if (var0.lights != null) {
            TowerLights.mark(var1.last().pose(), var0.lights);
         }

         for (MachineModel.Node var20 : var0.children) {
            drawNode(var20, var1, var2);
         }

         var1.popPose();
      }
   }

   private static float shade(MachineModel.Box var0, RiftDestabilizerRenderer.Ctx var1) {
      int var2 = var0.mat();
      if (var2 >= var1.glowFrom && var2 != 15) {
         boolean var3 = (int)(var1.time / 6.0F) % 2 == 0;

         return switch (var2) {
            case 12 -> var1.powered ? (var1.s < 0.999F ? (var3 ? 1.0F : 0.3F) : 1.0F) : 0.12F;
            case 13 -> var1.energy > var0.wy() - 0.19F ? 0.95F : 0.14F;
            case 14 -> var1.estopped || var1.on && !var1.powered ? (var3 ? 1.0F : 0.2F) : 0.1F;
            default -> var1.glow;
         };
      } else {
         return -1.0F;
      }
   }

   private static void readout(RiftDestabilizerBlockEntity var0, PoseStack var1, MultiBufferSource var2) {
      Font var3 = Minecraft.getInstance().font;
      Component var4 = var0.readout();
      float var5 = Math.max(1, var3.width(var4));
      float var6 = Math.min(0.02F, 1.12F / var5);
      int var7 = var0.readoutFault() ? -44976 : -6297345;

      for (int var8 = 0; var8 < 2; var8++) {
         var1.pushPose();
         var1.translate(0.0, 2.13F, 2.0); // 2.108: the header board was raised 0.35 over the overload desk
         if (var8 == 1) {
            var1.mulPose(Axis.YP.rotationDegrees(180.0F));
         }

         var1.translate(0.0, 4.0F * var6, 0.072);
         var1.scale(var6, -var6, var6);
         var3.drawInBatch(var4, -var5 / 2.0F, 0.0F, var7, false, var1.last().pose(), var2, DisplayMode.NORMAL, 0, 15728880);
         var1.popPose();
      }
   }

   private static void seed(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, float var5, float var6) {
      float var7 = 0.85F + 0.15F * Mth.sin(var6 * (0.35F + 0.25F * (1.0F - var5)));
      float var8 = (0.5F + 0.9F * var4) * (1.15F - 0.35F * var5);
      flare(var0, var1, var2, var3, 0.7F * var8 * var7, WHITE, 0.95F * var4);
      flare(var0, var1, var2, var3, 1.4F * var8 * var7, HOT, 0.75F * var4);
      flare(var0, var1, var2, var3, 3.2F * var8, DEEP, 0.45F * var4);
      double[][] var9 = new double[][]{{1.0, 0.0, 0.0}, {0.5, 0.7, 0.5}, {-0.6, 0.4, 0.7}};

      for (int var10 = 0; var10 < 3; var10++) {
         Vec3 var11 = new Vec3(var9[var10][0], var9[var10][1], var9[var10][2]).normalize();
         Vec3 var12 = var11.cross(new Vec3(0.0, 1.0, 0.0));
         if (var12.lengthSqr() < 1.0E-4) {
            var12 = var11.cross(new Vec3(1.0, 0.0, 0.0));
         }

         var12 = var12.normalize();
         Vec3 var13 = var11.cross(var12);
         double var14 = var8 * (0.9 + 0.25 * var10);
         double var16 = var6 * (0.09 + 0.05 * var10) * (var10 % 2 == 0 ? 1 : -1);
         Vec3 var18 = null;

         for (int var19 = 0; var19 <= 24; var19++) {
            double var20 = var16 + var19 * Math.PI * 2.0 / 24.0;
            Vec3 var22 = var3.add(var12.scale(Math.cos(var20) * var14)).add(var13.scale(Math.sin(var20) * var14));
            if (var18 != null) {
               hard(var0, var1, var18, var22, var2, 0.025F, HOT, 0.8F * var4 * (0.4F + 0.6F * (float)Math.abs(Math.sin(var20 * 1.5))));
            }

            var18 = var22;
         }
      }
   }

   private static void crossRipple(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, Vec3 var5, float var6, float var7) {
      if (!(var6 < 0.0F) && !(var6 > 40.0F)) {
         Vec3 var8 = var5.cross(Math.abs(var5.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
         Vec3 var9 = var5.cross(var8);
         float var10 = Mth.clamp(var4 / 20.0F, 1.0F, 2.6F);
         if (var6 < 8.0F) {
            flare(var0, var1, var2, var3.add(var5.scale(var4)), 1.6F * var10, HOT, 0.8F * var7 * (1.0F - var6 / 8.0F));
         }

         for (int var11 = 0; var11 < 3; var11++) {
            float var12 = var6 / 40.0F - var11 * 0.14F;
            if (!(var12 <= 0.0F) && !(var12 >= 1.0F)) {
               double var13 = var12 * 6.0 / var4;
               float var15 = var7 * (1.0F - var12) * (1.0F - var12) * (0.9F - var11 * 0.25F);
               Vec3 var16 = null;

               for (int var17 = 0; var17 <= 32; var17++) {
                  double var18 = var17 * Math.PI * 2.0 / 32.0;
                  Vec3 var20 = var8.scale(Math.cos(var18)).add(var9.scale(Math.sin(var18)));
                  Vec3 var21 = var3.add(var5.scale(Math.cos(var13) * var4)).add(var20.scale(Math.sin(var13) * var4));
                  if (var16 != null) {
                     soft(var0, var1, var16, var21, var2, 0.25F * var10, SHEATH, var15 * 0.6F);
                     hard(var0, var1, var16, var21, var2, 0.035F * var10, HOT, var15);
                  }

                  var16 = var21;
               }
            }
         }
      }
   }

   private static float hash1(int var0) {
      var0 = var0 ^ 61 ^ var0 >>> 16;
      var0 *= 9;
      var0 ^= var0 >>> 4;
      var0 *= 668265261;
      var0 ^= var0 >>> 15;
      return (var0 & 16777215) / 1.6777216E7F;
   }

   private static void collapse(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Level var3, BlockPos var4, Vec3 var5, Vec3 var6, float var7, float var8, float var9, int var10
   ) {
      float var11 = Mth.clamp(var8 / 22.0F, 0.0F, 1.0F);
      if (var11 < 1.0F) {
         Vec3 var12 = var5.lerp(var6, var11 * var11);
         shell(var0, var1, var2, var12, Math.max(0.6F, var7 * (1.0F - 0.97F * var11 * var11)), 0.7F + 0.3F * var11, var9, var10);
      }

      if (var8 > 18.0F && var8 < 34.0F) {
         float var14 = 1.0F - Math.abs(var8 - 22.0F) / 12.0F;
         flare(var0, var1, var2, var6, 2.5F + 5.0F * var14, HOT, Math.max(0.0F, var14));
         flare(var0, var1, var2, var6, 7.0F + 6.0F * var14, DEEP, 0.6F * Math.max(0.0F, var14));
      }

      if (var8 > 22.0F) {
         float var15 = (var8 - 22.0F) / 48.0F;
         float var13 = 2.0F + var15 * (var7 * 1.1F);
         groundLine(var0, var1, var2, var3, var4, new Vec3(0.0, 0.0, 0.0), var13, 0.0, (1.0F - var15) * (1.0F - var15) * 1.6F, var9);
      }
   }

   private static void interference(Matrix4f var0, VertexConsumer var1, Vec3 var2, BlockPos var3, BlockPos var4, Vec3 var5, float var6, float var7) {
      if (var3.asLong() <= var4.asLong()) {
         Vec3 var8 = new Vec3(var4.getX() - var3.getX(), var4.getY() - var3.getY(), var4.getZ() - var3.getZ()).add(var5);
         long var9 = var3.asLong() * 31L + (long)(var7 / 3.0F);
         float var11 = hash1((int)var9) > 0.25F ? 1.0F : 0.3F;
         int var12 = Mth.clamp((int)Math.round(Math.log(var5.distanceTo(var8) / 0.4) / Math.log(2.0)), 3, 7);
         Vec3[] var13 = RiftProjectorRenderer.boltPath(var5, var8, var9, var12, 0.12, 0.35);

         for (int var14 = 0; var14 + 1 < var13.length; var14++) {
            soft(var0, var1, var13[var14], var13[var14 + 1], var2, 0.5F, DEEP, 0.45F * var6 * var11);
            hard(var0, var1, var13[var14], var13[var14 + 1], var2, 0.06F, HOT, 0.95F * var6 * var11);
         }

         flare(var0, var1, var2, var5, 1.4F, HOT, 0.6F * var6 * var11);
         flare(var0, var1, var2, var8, 1.4F, HOT, 0.6F * var6 * var11);
      }
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private static void coreEffects(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float[][] var5, float var6, float var7, float var8, float var9, int var10
   ) {
      soft(var0, var1, var3, var4, var2, 0.2F, DEEP, 0.3F * var7 * var8);
      soft(var0, var1, var3, var4, var2, 0.06F, HOT, 0.75F * var7 * var8);
      int var11 = (int)(var9 / 2.0F);
      int var12 = 3 + (int)(8.0F * var7);

      for (int var13 = 0; var13 < var12; var13++) {
         Vec3 var14 = var4;
         int var15 = var10 + var11 * 131 + var13 * 17;
         Vec3 var16 = new Vec3(RiftCrack.hash(var15, 1) - 0.5, RiftCrack.hash(var15, 2) - 0.5, RiftCrack.hash(var15, 3) - 0.5).normalize();

         for (int var17 = 0; var17 < 5; var17++) {
            var16 = var16.add(
                  (RiftCrack.hash(var15, 10 + var17) - 0.5) * 1.2,
                  (RiftCrack.hash(var15, 20 + var17) - 0.5) * 1.2,
                  (RiftCrack.hash(var15, 30 + var17) - 0.5) * 1.2
               )
               .normalize();
            Vec3 var18 = var14.add(var16.scale(0.16 + 0.22 * RiftCrack.hash(var15, 40 + var17)));
            hard(var0, var1, var14, var18, var2, 0.02F, HOT, 0.9F * var7 * (1.0F - var17 / 6.0F));
            var14 = var18;
         }
      }

      for (int var23 = 0; var23 < var5.length; var23++) {
         int var24 = (int)(var9 / 3.0F) + var23 * 7;
         if (!(RiftCrack.hash(var10 + var24, 77 + var23) > 0.1F + 0.5F * var7)) {
            Vec3 var25 = vec(var5[var23]);
            Vec3 var26 = var4.add(var25.subtract(var4).normalize().scale(var6 + 0.05));
            Vec3 var27 = var26.subtract(var25);
            Vec3 var28 = var25;

            for (int var19 = 1; var19 <= 6; var19++) {
               float var20 = var19 / 6.0F;
               float var21 = (float)Math.sin(Math.PI * var20) * 0.2F;
               Vec3 var22 = var25.add(var27.scale(var20))
                  .add(
                     (RiftCrack.hash(var10 + var24, var19 * 3 + var23) - 0.5) * var21 * 2.0,
                     (RiftCrack.hash(var10 + var24, var19 * 5 + var23) - 0.5) * var21 * 2.0,
                     (RiftCrack.hash(var10 + var24, var19 * 7 + var23) - 0.5) * var21 * 2.0
                  );
               soft(var0, var1, var28, var22, var2, 0.08F, DEEP, 0.4F * var7);
               hard(var0, var1, var28, var22, var2, 0.024F, HOT, 0.95F * var7);
               var28 = var22;
            }
         }
      }
   }

   private static void beam(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, boolean var5, float var6, float var7) {
      float var8 = var4 - (float)var3.y;
      if (!(var8 < 1.0F)) {
         float var9 = 0.24F * (0.35F + 0.65F * var6);
         int var10 = Math.max(10, (int)(var8 / 1.5F));

         for (int var11 = 0; var11 < var10; var11++) {
            float var12 = (float)var11 / var10;
            float var13 = (float)(var11 + 1) / var10;
            Vec3 var14 = new Vec3(var3.x, var3.y + var8 * var12, var3.z);
            Vec3 var15 = new Vec3(var3.x, var3.y + var8 * var13, var3.z);
            float var16 = var8 * (var12 + var13) * 0.5F;
            float var17 = 0.9F + 0.05F * Mth.sin(var16 * 1.3F - var7 * 0.6F) + 0.05F * Mth.sin(var16 * 0.5F - var7 * 0.37F + 1.7F);
            float var18 = var5 ? 1.0F : Mth.clamp((var8 - var16) / (var8 * 0.45F), 0.0F, 1.0F);
            float var19 = var6 * var17 * var18;
            soft(var0, var1, var14, var15, var2, var9 * 3.4F, DEEP, 0.2F * var19);
            soft(var0, var1, var14, var15, var2, var9 * 1.6F, SHEATH, 0.5F * var19);
            soft(var0, var1, var14, var15, var2, var9 * 0.8F, HOT, 0.75F * var19);
            hard(var0, var1, var14, var15, var2, var9 * 0.2F, WHITE, 0.95F * var6 * var18);
         }

         flare(var0, var1, var2, var3, 0.9F * var9 / 0.24F, HOT, 0.55F * var6);
         flare(var0, var1, var2, var3, 1.9F * var9 / 0.24F, DEEP, 0.3F * var6);
      }
   }

   private static void flare(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, float[] var5, float var6) {
      if (!(var6 <= 0.004F)) {
         Vec3 var7 = var2.subtract(var3);
         if (!(var7.lengthSqr() < 1.0E-8)) {
            var7 = var7.normalize();
            Vec3 var8 = var7.cross(Math.abs(var7.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize().scale(var4);
            Vec3 var9 = var8.cross(var7).normalize().scale(var4);

            for (int var10 = 0; var10 < 16; var10++) {
               double var11 = var10 * Math.PI / 8.0;
               double var13 = (var10 + 1) * Math.PI / 8.0;
               quad(
                  var0,
                  var1,
                  var3,
                  var3,
                  var3.add(var8.scale(Math.cos(var13))).add(var9.scale(Math.sin(var13))),
                  var3.add(var8.scale(Math.cos(var11))).add(var9.scale(Math.sin(var11))),
                  var5,
                  var6,
                  var6,
                  0.0F,
                  0.0F
               );
            }
         }
      }
   }

   private static void strike(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, Vec3 var5, float var6, float var7) {
      Vec3 var8 = var5.subtract(var3).normalize();
      Vec3 var9 = var8.cross(Math.abs(var8.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
      Vec3 var10 = var8.cross(var9);
      float var11 = Mth.clamp(var4 / 20.0F, 1.0F, 2.6F);
      flare(var0, var1, var2, var5, 1.6F * var11, WHITE, 0.6F * var6);
      flare(var0, var1, var2, var5, 4.5F * var11, SHEATH, 0.35F * var6);

      for (int var12 = 0; var12 < 5; var12++) {
         float var13 = (var7 * 0.012F + var12 / 5.0F) % 1.0F;
         double var14 = 0.02 + var13 * 0.5;
         float var16 = var6 * (1.0F - var13) * (1.0F - var13) * 0.7F;
         Vec3 var17 = null;

         for (int var18 = 0; var18 <= 48; var18++) {
            double var19 = var18 * Math.PI / 24.0;
            Vec3 var21 = var3.add(
               var8.scale(Math.cos(var14)).add(var9.scale(Math.cos(var19) * Math.sin(var14))).add(var10.scale(Math.sin(var19) * Math.sin(var14))).scale(var4)
            );
            if (var17 != null) {
               soft(var0, var1, var17, var21, var2, 0.3F * var11, SHEATH, var16 * 0.6F);
               hard(var0, var1, var17, var21, var2, 0.04F * var11, HOT, var16);
            }

            var17 = var21;
         }
      }
   }

   private static void shell(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, float var5, float var6, int var7) {
      float var8 = 1.0F / var4;
      float var9 = Mth.clamp(var4 / 20.0F, 1.0F, 2.6F);

      for (int var10 = 0; var10 < 80; var10++) {
         float var11 = 150.0F + 130.0F * RiftCrack.hash(var7, var10 * 5 + 1);
         float var12 = var6 + var11 * RiftCrack.hash(var7, var10 * 5 + 2);
         int var13 = (int)Math.floor(var12 / var11);
         float var14 = var12 / var11 - var13;
         float var15 = var14 < 0.7F ? 1.0F : (1.0F - var14) / 0.3F;
         float var16 = Mth.clamp(var14 / 0.22F, 0.0F, 1.0F);
         int var17 = var7 * 7 + var10 * 1009 + var13 * 7919;
         double var18 = -0.12 + 1.12 * RiftCrack.hash(var17, 1);
         double var20 = RiftCrack.hash(var17, 2) * Math.PI * 2.0;
         double var22 = Math.sqrt(Math.max(0.0, 1.0 - var18 * var18));
         Vec3 var24 = new Vec3(var22 * Math.cos(var20), var18, var22 * Math.sin(var20));
         Vec3 var25 = var24.cross(new Vec3(RiftCrack.hash(var17, 3) - 0.5, RiftCrack.hash(var17, 4) - 0.5, RiftCrack.hash(var17, 5) - 0.5));
         if (!(var25.lengthSqr() < 1.0E-6)) {
            var25 = var25.normalize();
            int var26 = 5 + (int)(RiftCrack.hash(var17, 6) * 4.0F);
            float var27 = var5 * var15 * (0.55F + 0.45F * Mth.sin(var6 * 0.9F + var10));
            run(var0, var1, var2, var3, var4, var24, var25, var26, var16, var8 * var9, var17, var27, var9);
            if (RiftCrack.hash(var17, 7) < 0.6F && var16 > 0.4F) {
               Vec3 var28 = step(var24, var25, var8 * var9, var17, 0);
               Vec3 var29 = turn(var28, var25, 0.9F * (RiftCrack.hash(var17, 8) < 0.5F ? 1 : -1));
               run(var0, var1, var2, var3, var4, var28, var29, 3, (var16 - 0.4F) / 0.6F, var8 * var9 * 0.8F, var17 + 31, var27 * 0.8F, var9 * 0.7F);
            }
         }
      }

      for (int var35 = 0; var35 < 6; var35++) {
         float var37 = 110.0F + 90.0F * RiftCrack.hash(var7, 900 + var35);
         float var38 = var6 + var37 * RiftCrack.hash(var7, 910 + var35);
         int var42 = (int)Math.floor(var38 / var37);
         float var46 = var38 / var37 - var42;
         int var48 = var7 * 13 + var35 * 733 + var42 * 4099;
         double var52 = -0.05 + 1.05 * RiftCrack.hash(var48, 1);
         double var58 = RiftCrack.hash(var48, 2) * Math.PI * 2.0;
         double var61 = Math.sqrt(Math.max(0.0, 1.0 - var52 * var52));
         Vec3 var64 = new Vec3(var61 * Math.cos(var58), var52, var61 * Math.sin(var58));
         Vec3 var23 = var64.cross(Math.abs(var64.y) > 0.9 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize();
         Vec3 var65 = var64.cross(var23);

         for (int var67 = 0; var67 < 3; var67++) {
            float var68 = var46 - var67 * 0.12F;
            if (!(var68 <= 0.0F)) {
               double var69 = var68 * 0.55;
               float var70 = var5 * (1.0F - var46) * 0.4F * (1.0F - var67 * 0.3F);
               Vec3 var30 = null;

               for (int var31 = 0; var31 <= 40; var31++) {
                  double var32 = var31 * Math.PI * 2.0 / 40.0;
                  Vec3 var34 = var3.add(
                     var64.scale(Math.cos(var69))
                        .add(var23.scale(Math.cos(var32) * Math.sin(var69)))
                        .add(var65.scale(Math.sin(var32) * Math.sin(var69)))
                        .scale(var4)
                  );
                  if (var30 != null) {
                     soft(var0, var1, var30, var34, var2, 0.16F * var9, HOT, var70);
                  }

                  var30 = var34;
               }
            }
         }
      }

      double var36 = 1.7592919F;

      for (int var39 = 0; var39 < 12; var39++) {
         Vec3 var43 = null;

         for (int var47 = 0; var47 <= 20; var47++) {
            double var49 = 0.09424778F + (var36 - 0.09424778F) * var47 / 20.0;
            double var55 = var39 * Math.PI / 6.0 + var6 * 0.0016 + 0.07 * Math.sin(var49 * 5.0 + var6 * 0.021 + var39 * 1.7);
            double var19 = var4 * (1.0 + 0.012 * Math.sin(var49 * 7.0 + var6 * 0.03 + var39));
            Vec3 var21 = var3.add(var19 * Math.sin(var49) * Math.cos(var55), var19 * Math.cos(var49), var19 * Math.sin(var49) * Math.sin(var55));
            if (var43 != null) {
               soft(var0, var1, var43, var21, var2, 0.1F * var9, DEEP, 0.085F * var5 * (0.55F + 0.45F * Mth.sin((float)(var49 * 6.0 - var6 * 0.05 + var39))));
            }

            var43 = var21;
         }
      }

      for (int var40 = 0; var40 < 4; var40++) {
         double var44 = (0.13 + 0.125 * var40) * Math.PI;
         Vec3 var50 = null;

         for (int var53 = 0; var53 <= 64; var53++) {
            double var56 = var53 * Math.PI * 2.0 / 64.0;
            double var60 = var44 + 0.022 * Math.sin(var56 * 6.0 + var6 * 0.025 + var40 * 2);
            Vec3 var63 = var3.add(var4 * Math.sin(var60) * Math.cos(var56), var4 * Math.cos(var60), var4 * Math.sin(var60) * Math.sin(var56));
            if (var50 != null) {
               soft(var0, var1, var50, var63, var2, 0.1F * var9, DEEP, 0.07F * var5 * (0.55F + 0.45F * Mth.sin((float)(var56 * 3.0 + var6 * 0.04 + var40))));
            }

            var50 = var63;
         }
      }

      float var41 = var6 % 240.0F / 240.0F;
      double var45 = var41 * var36;
      float var51 = 0.3F * var5 * (float)Math.sin(Math.PI * var41);
      if (var51 > 0.01F) {
         Vec3 var54 = null;

         for (int var57 = 0; var57 <= 96; var57++) {
            double var59 = var57 * Math.PI * 2.0 / 96.0;
            Vec3 var62 = var3.add(Math.cos(var59) * var4 * Math.sin(var45), var4 * Math.cos(var45), Math.sin(var59) * var4 * Math.sin(var45));
            if (var54 != null) {
               soft(var0, var1, var54, var62, var2, 0.14F * var9, DEEP, var51 * (0.7F + 0.3F * Mth.sin(var57 * 0.7F + var6 * 0.3F)));
            }

            var54 = var62;
         }
      }
   }

   private static void run(
      Matrix4f var0,
      VertexConsumer var1,
      Vec3 var2,
      Vec3 var3,
      float var4,
      Vec3 var5,
      Vec3 var6,
      int var7,
      float var8,
      float var9,
      int var10,
      float var11,
      float var12
   ) {
      float var13 = var8 * var7;

      for (int var14 = 0; var14 < var7 && var14 < var13; var14++) {
         Vec3 var15 = step(var5, var6, var9, var10, var14);
         float var16 = Math.min(1.0F, var13 - var14);
         float var17 = 1.0F - 0.6F * var14 / var7;
         Vec3 var18 = var3.add(var5.scale(var4));
         Vec3 var19 = var3.add(var5.lerp(var15, var16).normalize().scale(var4));
         soft(var0, var1, var18, var19, var2, 0.22F * var12 * var17, DEEP, 0.32F * var11);
         hard(var0, var1, var18, var19, var2, 0.035F * var12 * var17, HOT, 0.9F * var11);
         var6 = turn(var15, var6.subtract(var15.scale(var6.dot(var15))).normalize(), (RiftCrack.hash(var10, 50 + var14) - 0.5F) * 1.9F);
         var5 = var15;
      }
   }

   private static Vec3 step(Vec3 var0, Vec3 var1, float var2, int var3, int var4) {
      double var5 = (0.8 + 0.9 * RiftCrack.hash(var3, 60 + var4)) * var2;
      return var0.add(var1.scale(var5)).normalize();
   }

   private static Vec3 turn(Vec3 var0, Vec3 var1, float var2) {
      return var1.scale(Math.cos(var2)).add(var0.cross(var1).scale(Math.sin(var2))).normalize();
   }

   private static void groundLine(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Level var3, BlockPos var4, Vec3 var5, float var6, double var7, float var9, float var10
   ) {
      groundLine(var0, var1, var2, var3, var4, var5, var6, var7, null, var9, var10);
   }

   private static void groundLine(
      Matrix4f var0,
      VertexConsumer var1,
      Vec3 var2,
      Level var3,
      BlockPos var4,
      Vec3 var5,
      float var6,
      double var7,
      @Nullable Cascade var9,
      float var10,
      float var11
   ) {
      if (!(var10 <= 0.004F)) {
         double var12 = Math.sqrt(Math.max(0.25, var6 * var6 - (var5.y - var7) * (var5.y - var7)));
         int var14 = Mth.clamp((int)(var12 * Math.PI * 2.0 / 0.33), 48, 1400);
         Vec3 var15 = null;

         for (int var16 = 0; var16 <= var14; var16++) {
            double var17 = var16 * Math.PI * 2.0 / var14;
            double var19 = Math.cos(var17);
            double var21 = Math.sin(var17);
            double var23 = var12;
            double var25 = var7;

            for (int var27 = 0; var27 < 3; var27++) {
               int var28 = Mth.floor(var5.x + var19 * var23 + var4.getX() + 0.5);
               int var29 = Mth.floor(var5.z + var21 * var23 + var4.getZ() + 0.5);
               if (!var3.hasChunk(var28 >> 4, var29 >> 4)) {
                  break;
               }

               double var30 = trueGround(var3, var28, var29) - var4.getY();
               if (Math.abs(var30 - var7) > 14.0 || Math.abs(var5.y - var30) >= var6) {
                  break;
               }

               var25 = var30;
               var23 = Math.sqrt(var6 * var6 - (var5.y - var30) * (var5.y - var30));
            }

            Vec3 var32 = new Vec3(var5.x + var19 * var23, var25 + 0.06, var5.z + var21 * var23);
            float var33 = 1.0F;
            if (var9 != null) {
               double[] var34 = var9.polar(var32.subtract(var5).normalize());
               double var36 = var9.front(var34[1]) - var34[0];
               if (var36 < 0.0) {
                  var15 = null;
                  continue;
               }

               var33 = 1.0F + 2.5F * (float)Math.exp(-var36 / 0.04);
            }

            if (var15 != null && Math.abs(var32.y - var15.y) < 3.0) {
               float var35 = 0.55F + 0.45F * Mth.sin((float)(var17 * var12 * 1.2) - var11 * 0.12F);
               soft(var0, var1, var15, var32, var2, 0.5F, DEEP, Math.min(1.0F, 0.34F * var10 * var33));
               hard(var0, var1, var15, var32, var2, 0.05F, HOT, Math.min(1.0F, 0.75F * var10 * var35 * var33));
            }

            var15 = var32;
         }
      }
   }

   private static void film(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, double var5, @Nullable Cascade var7, float var8, float var9, float var10
   ) {
      if (var7 == null) {
         membrane(var0, var1, var2, var3, var4, var5, var8, var9, var10);
      } else {
         boolean var11 = var2.distanceTo(var3) > var4 * 1.8 + 24.0;
         int var12 = var11 ? 56 : 96;
         int var13 = var11 ? 112 : 192;
         float[] var14 = new float[3];
         double[] var15 = new double[var13 + 1];

         for (int var16 = 0; var16 <= var13; var16++) {
            var15[var16] = var7.front((Math.PI * 2) * var16 / var13);
         }

         Vec3[] var36 = new Vec3[var13 + 1];
         Vec3[] var17 = new Vec3[var13 + 1];
         float[] var18 = new float[var13 + 1];
         float[] var19 = new float[var13 + 1];

         for (int var20 = 0; var20 <= var12; var20++) {
            double var21 = Math.PI * var20 / var12;

            for (int var23 = 0; var23 <= var13; var23++) {
               double var24 = (Math.PI * 2) * var23 / var13;
               Vec3 var26 = var7.point(var3, var4, var21, var24);
               Vec3 var27 = var26.subtract(var3).scale(1.0 / var4);
               Vec3 var28 = var2.subtract(var26);
               double var29 = var28.length();
               float var31 = var29 < 1.0E-4 ? 1.0F : (float)(1.0 - Math.abs(var27.dot(var28) / var29));
               double var32 = var15[var23] - var21;
               float var34 = (float)Math.max(0.0, Math.min(1.0, var32 / 0.025));
               float var35 = var32 < 0.0 ? 0.0F : (float)Math.exp(-(var32 / 0.07) * (var32 / 0.07));
               var17[var23] = var26;
               var19[var23] = var34 * (var8 * 2.0F + var9 * var31 * var31 * var31) + 0.55F * var35;
            }

            if (var20 > 0) {
               for (int var37 = 0; var37 < var13; var37++) {
                  if ((!(var36[var37].y < var5 - 1.0) || !(var17[var37].y < var5 - 1.0))
                     && !(var18[var37] + var19[var37] + var18[var37 + 1] + var19[var37 + 1] < 0.002F)) {
                     float var39 = 0.5F + 0.5F * Mth.sin(var20 * 0.3F + var37 * 0.07F + var10 * 0.03F);
                     var14[0] = Mth.lerp(var39, 0.45F, 0.95F);
                     var14[1] = Mth.lerp(var39, 0.55F, 0.35F);
                     var14[2] = 1.0F;
                     quad(
                        var0,
                        var1,
                        var36[var37],
                        var17[var37],
                        var17[var37 + 1],
                        var36[var37 + 1],
                        var14,
                        var18[var37],
                        var19[var37],
                        var19[var37 + 1],
                        var18[var37 + 1]
                     );
                  }
               }
            }

            Vec3[] var38 = var36;
            var36 = var17;
            var17 = var38;
            float[] var40 = var18;
            var18 = var19;
            var19 = var40;
         }
      }
   }

   private static void pourEdge(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, double var5, Cascade var7, float var8, float var9) {
      float var10 = Mth.clamp(var4 / 20.0F, 1.0F, 2.6F);
      int var11 = 600;
      Vec3 var12 = null;
      double var13 = 0.0;
      double var15 = 0.0;

      for (int var17 = 0; var17 <= var11; var17++) {
         double var18 = (Math.PI * 2) * var17 / var11;
         double var20 = var7.front(var18);
         Vec3 var22 = var7.point(var3, var4, var20, var18);
         boolean var23 = var22.y < var5;
         if (var12 != null && !var23) {
            soft(var0, var1, var12, var22, var2, 0.45F * var10, DEEP, 0.5F * var8);
            hard(var0, var1, var12, var22, var2, 0.05F * var10, HOT, 0.95F * var8);
         }

         double var24 = var7.lead(var18);
         if (var17 > 1 && var13 > var24 && var13 > var15 && var13 > 0.06 && var12 != null && var12.y > var5) {
            float var26 = 0.8F + 0.2F * Mth.sin(var9 * 0.5F + var17);
            flare(var0, var1, var2, var12, 0.5F * var10 * var26, HOT, 0.8F * var8);
            flare(var0, var1, var2, var12, 1.3F * var10, DEEP, 0.35F * var8);
         }

         var15 = var13;
         var13 = var24;
         var12 = var23 ? null : var22;
      }
   }

   private static void streams(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, double var5, Cascade var7, float var8, float var9, int var10
   ) {
      float var11 = Mth.clamp(var4 / 20.0F, 1.0F, 2.6F);

      for (int var12 = 0; var12 < 90; var12++) {
         double var13 = hash1(var10 * 13 + var12) * Math.PI * 2.0;
         double var15 = var7.front(var13);
         if (!(var15 < 0.05)) {
            float var17 = 0.012F + 0.018F * hash1(var10 * 17 + var12);
            float var18 = Mth.frac(var9 * var17 + hash1(var10 * 19 + var12));
            double var19 = var15 * Math.sqrt(var18);
            double var21 = Math.min(0.12, var15 * 0.25);
            double var23 = Math.max(0.0, var19 - var21);
            float var25 = var8 * (0.35F + 0.65F * var18) * (1.0F - var18 * var18 * var18);
            Vec3 var26 = null;

            for (int var27 = 0; var27 <= 8; var27++) {
               Vec3 var28 = var7.point(var3, var4 * 1.002F, var23 + (var19 - var23) * var27 / 8.0, var13);
               if (var28.y < var5) {
                  break;
               }

               if (var26 != null) {
                  soft(var0, var1, var26, var28, var2, 0.18F * var11, SHEATH, 0.35F * var25 * var27 / 8.0F);
                  hard(var0, var1, var26, var28, var2, 0.025F * var11, HOT, 0.8F * var25 * var27 / 8.0F);
               }

               var26 = var28;
            }
         }
      }
   }

   private static void membrane(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, double var5, float var7, float var8, float var9) {
      if (!(var8 <= 0.004F)) {
         boolean var10 = var2.distanceTo(var3) > var4 * 1.8 + 24.0;
         int var11 = var10 ? 32 : 56;
         int var12 = var10 ? 64 : 112;
         float[] var13 = new float[3];
         Vec3[] var14 = new Vec3[var12 + 1];
         Vec3[] var15 = new Vec3[var12 + 1];
         float[] var16 = new float[var12 + 1];
         float[] var17 = new float[var12 + 1];

         for (int var18 = 0; var18 <= var11; var18++) {
            double var19 = Math.PI * var18 / var11;

            for (int var21 = 0; var21 <= var12; var21++) {
               double var22 = (Math.PI * 2) * var21 / var12;
               Vec3 var24 = new Vec3(Math.sin(var19) * Math.cos(var22), Math.cos(var19), Math.sin(var19) * Math.sin(var22));
               Vec3 var25 = var3.add(var24.scale(var4));
               Vec3 var26 = var2.subtract(var25);
               double var27 = var26.length();
               float var29 = var27 < 1.0E-4 ? 1.0F : (float)(1.0 - Math.abs(var24.dot(var26) / var27));
               var15[var21] = var25;
               var17[var21] = var7 + var8 * var29 * var29 * var29;
            }

            if (var18 > 0) {
               for (int var30 = 0; var30 < var12; var30++) {
                  if (!(var14[var30].y < var5 - 1.0) || !(var15[var30].y < var5 - 1.0)) {
                     float var32 = 0.5F + 0.5F * Mth.sin(var18 * 0.45F + var30 * 0.11F + var9 * 0.03F);
                     var13[0] = Mth.lerp(var32, 0.45F, 0.95F);
                     var13[1] = Mth.lerp(var32, 0.55F, 0.35F);
                     var13[2] = 1.0F;
                     quad(
                        var0,
                        var1,
                        var14[var30],
                        var15[var30],
                        var15[var30 + 1],
                        var14[var30 + 1],
                        var13,
                        var16[var30],
                        var17[var30],
                        var17[var30 + 1],
                        var16[var30 + 1]
                     );
                  }
               }
            }

            Vec3[] var31 = var14;
            var14 = var15;
            var15 = var31;
            float[] var33 = var16;
            var16 = var17;
            var17 = var33;
         }
      }
   }

   private static void starDome(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, double var5, float var7, float var8, int var9) {
      double var10 = Mth.clamp((var5 - var3.y) / var4, -1.0, 1.0);
      int var12 = 1100;
      float[] var13 = new float[3];

      for (int var14 = 0; var14 < var12; var14++) {
         float var15 = hash1(var9 * 31 + var14 * 3);
         float var16 = hash1(var9 * 31 + var14 * 3 + 1);
         float var17 = hash1(var9 * 31 + var14 * 3 + 2);
         double var18 = 1.0 - var15 * (1.0 - var10);
         double var20 = Math.sqrt(Math.max(0.0, 1.0 - var18 * var18));
         double var22 = var16 * Math.PI * 2.0;
         Vec3 var24 = new Vec3(var20 * Math.cos(var22), var18, var20 * Math.sin(var22));
         Vec3 var25 = var3.add(var24.scale(var4 * 0.99));
         float var26 = var17 * var17 * var17;
         float var27 = 0.6F + 0.4F * Mth.sin(var8 * (0.04F + 0.12F * var16) + var15 * 40.0F);
         float var28 = var7 * (0.45F + 0.55F * var26) * var27;
         float var29 = var4 * (0.0022F + 0.006F * var26);
         if (var17 > 0.93F) {
            var13[0] = 0.75F;
            var13[1] = 0.85F;
            var13[2] = 1.0F;
         } else if (var17 > 0.86F) {
            var13[0] = 1.0F;
            var13[1] = 0.82F;
            var13[2] = 0.6F;
         } else {
            var13[0] = 0.92F;
            var13[1] = 0.92F;
            var13[2] = 1.0F;
         }

         Vec3 var30 = var2.subtract(var25).normalize();
         Vec3 var31 = var30.cross(Math.abs(var30.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0)).normalize().scale(var29);
         Vec3 var32 = var31.cross(var30).normalize().scale(var29);
         quad(var0, var1, var25.add(var31), var25.add(var32), var25.subtract(var31), var25.subtract(var32), var13, var28, var28, var28, var28);
         if (var26 > 0.55F) {
            // 2.109.1: bright stars keep their soft glow but no longer draw a sideways glint (3.5x stretched quad);
            // hundreds of them read as streaks across the sky while the field ran
            flare(var0, var1, var2, var25, var29 * 4.0F, SHEATH, 0.25F * var28);
         }
      }
   }

   private static void tears(Matrix4f var0, VertexConsumer var1, Vec3 var2, BlockPos var3, Vec3 var4, float var5, float var6, float var7, int var8) {
      if (!(var2.distanceToSqr(var4) > (var5 + 24.0F) * (var5 + 24.0F))) {
         double var9 = var3.getX() + 0.5;
         double var11 = var3.getY();
         double var13 = var3.getZ() + 0.5;
         int var15 = Mth.floor((var2.x + var9) / 9.0);
         int var16 = Mth.floor((var2.y + var11) / 9.0);
         int var17 = Mth.floor((var2.z + var13) / 9.0);

         for (int var18 = var15 - 2; var18 <= var15 + 2; var18++) {
            for (int var19 = var16 - 1; var19 <= var16 + 1; var19++) {
               for (int var20 = var17 - 2; var20 <= var17 + 2; var20++) {
                  int var21 = var18 * 73856093 ^ var19 * 19349663 ^ var20 * 83492791 ^ var8;
                  float var22 = 220.0F + 240.0F * RiftCrack.hash(var21, 1);
                  float var23 = var7 + var22 * RiftCrack.hash(var21, 2);
                  int var24 = (int)Math.floor(var23 / var22);
                  float var25 = (var23 / var22 - var24) / 0.28F;
                  if (!(var25 >= 1.0F)) {
                     int var26 = var21 + var24 * 7919;
                     Vec3 var27 = new Vec3(
                        (var18 + RiftCrack.hash(var26, 3)) * 9.0 - var9,
                        (var19 + RiftCrack.hash(var26, 4)) * 9.0 - var11,
                        (var20 + RiftCrack.hash(var26, 5)) * 9.0 - var13
                     );
                     if (!(var27.distanceToSqr(var4) > (var5 - 2.0F) * (var5 - 2.0F))) {
                        float var28 = Mth.sin((float) Math.PI * var25);
                        float var29 = var6 * Math.min(1.0F, var28 * 2.0F);
                        float var30 = 0.9F + 1.3F * RiftCrack.hash(var26, 6);
                        Vec3 var31 = new Vec3(var2.z - var27.z, 0.0, var27.x - var2.x);
                        if (!(var31.lengthSqr() < 1.0E-6)) {
                           var31 = var31.normalize();
                           Vec3 var32 = null;
                           Vec3 var33 = null;
                           Vec3 var34 = null;

                           for (int var35 = 0; var35 <= 6; var35++) {
                              float var36 = var35 / 6.0F;
                              double var37 = (RiftCrack.hash(var26, 10 + var35) - 0.5) * 0.3 * (var35 != 0 && var35 != 6 ? 1 : 0);
                              Vec3 var39 = var27.add(var31.scale(var37)).add(0.0, (var36 - 0.5) * var30, 0.0);
                              double var40 = 0.11 * var28 * Math.sin(Math.PI * var36);
                              Vec3 var42 = var39.add(var31.scale(var40));
                              Vec3 var43 = var39.subtract(var31.scale(var40));
                              if (var34 != null) {
                                 soft(var0, var1, var34, var39, var2, 0.16F, DEEP, 0.3F * var29);
                                 hard(var0, var1, var32, var42, var2, 0.02F, HOT, 0.9F * var29);
                                 hard(var0, var1, var33, var43, var2, 0.02F, HOT, 0.9F * var29);
                              }

                              var32 = var42;
                              var33 = var43;
                              var34 = var39;
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static RiftDestabilizerRenderer.Cable cable(RiftDestabilizerBlockEntity var0, Level var1, BlockPos var2) {
      BlockPos var3 = var0.getServing();
      if (var3 == null) {
         var0.renderCache = null;
         return null;
      } else {
         long var4 = var1.getGameTime();
         if (var0.renderCache instanceof RiftDestabilizerRenderer.Cable var6
            && var6.to.equals(var3)
            && var6.facing == var0.getFacing()
            && var4 - var6.built < 200L) {
            return var6;
         } else {
            BlockState var36 = var1.getBlockState(var3);
            if (!(var36.getBlock() instanceof RiftProjectorBlock)) {
               return var0.renderCache instanceof RiftDestabilizerRenderer.Cable var38 ? var38 : null;
            }

            Direction var37 = (Direction)var36.getValue(RiftProjectorBlock.FACING);
            Vec3 var8 = Vec3.atLowerCornerOf(var37.getClockWise().getNormal());
            Vec3 var9 = Vec3.atLowerCornerOf(var37.getOpposite().getNormal());
            Vec3 var10 = new Vec3(var2.getX() - var3.getX(), 0.0, var2.getZ() - var3.getZ());
            double var11 = 4.5;
            double var13 = 6.5;
            double var15 = Mth.clamp(var10.dot(var8), -var11, var11);
            double var17 = Mth.clamp(var10.dot(var9), -var13, var13);
            if (Math.abs(var15) < var11 && Math.abs(var17) < var13) {
               return null;
            }

            Vec3 var19 = new Vec3(var3.getX() - var2.getX(), var3.getY() - var2.getY(), var3.getZ() - var2.getZ())
               .add(var8.scale(var15))
               .add(var9.scale(var17));
            Vec3 var20 = new Vec3(var19.x, 0.0, var19.z);
            double var21 = var20.length();
            if (var21 < 3.2) {
               return null;
            }

            Vec3 var23 = var20.scale(1.0 / var21);
            Vec3 var24 = new Vec3(-var23.z, 0.0, var23.x);
            Vec3 var25 = var23.scale(2.5);
            int var26 = Math.max(2, (int)Math.ceil(var21 - 2.5));
            Vec3[] var27 = new Vec3[var26 + 3];
            int[] var28 = new int[var26 + 3];
            double[] var29 = new double[var26 + 1];

            for (int var30 = 0; var30 <= var26; var30++) {
               double var31 = (double)var30 / var26;
               double var33 = Math.sin(Math.PI * var31) * Math.sin(var31 * var21 * 0.33) * 0.7;
               Vec3 var35 = var25.add(var19.subtract(var25).scale(var31)).add(var24.scale(var33));
               var29[var30] = ground(var1, var2, var35.x, Mth.lerp(var31, 0.0, var19.y), var35.z);
               var27[var30 + 1] = new Vec3(var35.x, 0.0, var35.z);
            }

            var29[0] = 0.0;
            var29[var26] = var19.y;

            for (int var40 = 0; var40 <= var26; var40++) {
               double var43 = var40 != 0 && var40 != var26 ? (var29[var40 - 1] + 2.0 * var29[var40] + var29[var40 + 1]) / 4.0 : var29[var40];
               if (var40 > 0 && var40 < var26) {
                  var43 = Math.max(var43, var29[var40]);
               }

               var27[var40 + 1] = new Vec3(var27[var40 + 1].x, var43 + 0.08, var27[var40 + 1].z);
            }

            var27[0] = new Vec3(var23.x * 2.3, 0.28, var23.z * 2.3);
            var27[var26 + 2] = var27[var26 + 1].add(var23.scale(0.35)).add(0.0, -0.45, 0.0);

            for (int var41 = 0; var41 < var27.length; var41++) {
               var28[var41] = LevelRenderer.getLightColor(
                  var1, BlockPos.containing(var27[var41].x + var2.getX() + 0.5, var27[var41].y + var2.getY() + 0.6, var27[var41].z + var2.getZ() + 0.5)
               );
            }

            RiftDestabilizerRenderer.Cable var42 = new RiftDestabilizerRenderer.Cable(var27, var28, var4, var3.immutable(), var0.getFacing());
            var0.renderCache = var42;
            return var42;
         }
      }
   }

   private static int trueGround(Level var0, int var1, int var2) {
      long var3 = var0.getGameTime();
      if (var3 - groundAt > 100L || var3 < groundAt || GROUND.size() > 60000) {
         GROUND.clear();
         groundAt = var3;
      }

      long var5 = (long)var1 << 32 ^ var2 & 4294967295L;
      Integer var7 = (Integer)GROUND.get(var5);
      if (var7 != null) {
         return var7;
      }

      MutableBlockPos var8 = new MutableBlockPos();
      int var9 = var0.getHeight(Types.WORLD_SURFACE, var1, var2);
      int var10 = Math.max(var0.getMinBuildHeight(), var9 - 48);
      int var11 = var9;

      for (int var12 = var9 - 1; var12 >= var10; var12--) {
         BlockState var13 = var0.getBlockState(var8.set(var1, var12, var2));
         if (!var13.getFluidState().isEmpty()) {
            var11 = var12 + 1;
            break;
         }

         if (isGround(var13)) {
            BlockState var14 = var0.getBlockState(var8.set(var1, var12 - 1, var2));
            if (isGround(var14) || !var14.getFluidState().isEmpty() || var12 - 1 < var10) {
               var11 = var12 + 1;
               break;
            }
         }
      }

      GROUND.put(var5, var11);
      return var11;
   }

   private static boolean isGround(BlockState var0) {
      return var0.blocksMotion()
         && var0.getRenderShape() != RenderShape.INVISIBLE
         && !var0.is(BlockTags.LEAVES)
         && !var0.is(BlockTags.LOGS)
         && !var0.is(BlockTags.REPLACEABLE)
         && !var0.is(BlockTags.SNOW);
   }

   private static double ground(Level var0, BlockPos var1, double var2, double var4, double var6) {
      int var8 = Mth.floor(var2 + var1.getX() + 0.5);
      int var9 = Mth.floor(var6 + var1.getZ() + 0.5);
      int var10 = Mth.floor(var4 + var1.getY());
      MutableBlockPos var11 = new MutableBlockPos();

      for (int var12 = var10 + 6; var12 >= var10 - 8; var12--) {
         BlockState var13 = var0.getBlockState(var11.set(var8, var12, var9));
         if (var13.blocksMotion() && var13.getRenderShape() != RenderShape.INVISIBLE && !var13.is(BlockTags.LEAVES) && !var13.is(BlockTags.LOGS)) {
            return var12 + 1 - var1.getY();
         }
      }

      return var4;
   }

   private static void drawCable(
      Pose var0, VertexConsumer var1, VertexConsumer var2, RiftDestabilizerRenderer.Cable var3, Vec3 var4, int var5, float var6, float var7
   ) {
      Vec3[] var8 = var3.pts;

      for (int var9 = 0; var9 < var8.length - 1; var9++) {
         bar(var0, var1, var8[var9], var8[var9 + 1], 0.17F, 8, var3.light[var9], var5);
         if (var9 > 0) {
            bar(var0, var1, var8[var9].add(0.0, -0.09, 0.0), var8[var9].add(0.0, 0.09, 0.0), 0.18F, 8, var3.light[var9], var5);
         }

         if (var9 % 4 == 2) {
            Vec3 var10 = var8[var9].add(var8[var9 + 1]).scale(0.5);
            Vec3 var11 = var8[var9 + 1].subtract(var8[var9]).normalize().scale(0.11);
            bar(var0, var1, var10.subtract(var11), var10.add(var11), 0.24F, 0, var3.light[var9], var5);
         }
      }

      bar(var0, var1, var8[0], var8[0].add(var8[1].subtract(var8[0]).normalize().scale(0.22)), 0.3F, 0, var3.light[0], var5);
      int var18 = var8.length - 1;
      bar(var0, var1, var8[var18].add(var8[var18 - 1].subtract(var8[var18]).normalize().scale(0.2)), var8[var18], 0.3F, 0, var3.light[var18], var5);
      if (!(var6 <= 0.01F)) {
         Matrix4f var19 = var0.pose();
         int var20 = var8.length - 1;

         for (int var12 = 0; var12 < 3; var12++) {
            float var13 = (var7 * 0.012F + var12 / 3.0F) % 1.0F * var20;
            int var14 = Math.min(var20 - 1, (int)var13);
            float var15 = var13 - var14;
            Vec3 var16 = var8[var14].lerp(var8[var14 + 1], Math.max(0.0, var15 - 0.5)).add(0.0, 0.1, 0.0);
            Vec3 var17 = var8[var14].lerp(var8[var14 + 1], Math.min(1.0, var15 + 0.5)).add(0.0, 0.1, 0.0);
            soft(var19, var2, var16, var17, var4, 0.3F, DEEP, 0.6F * var6);
            hard(var19, var2, var16, var17, var4, 0.04F, HOT, 0.9F * var6);
         }
      }
   }

   private static void bar(Pose var0, VertexConsumer var1, Vec3 var2, Vec3 var3, float var4, int var5, int var6, int var7) {
      Vector3f var8 = new Vector3f((float)(var3.x - var2.x), (float)(var3.y - var2.y), (float)(var3.z - var2.z));
      float var9 = var8.length();
      if (!(var9 < 1.0E-4F)) {
         var8.div(var9);
         Vector3f var10 = Math.abs(var8.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
         Vector3f var11 = new Vector3f(var8).cross(var10).normalize().mul(var4 / 2.0F);
         Vector3f var12 = new Vector3f(var8).cross(var11).normalize().mul(var4 / 2.0F);
         float var13 = var5 % 4 * 0.25F + 0.002F;
         float var14 = var5 / 4 * 0.125F + 0.002F;
         float var15 = Math.min(1.0F, var4) * 0.25F * 0.9F;
         float var16 = Math.min(1.0F, var9) * 0.125F * 0.95F;
         Vector3f[] var17 = new Vector3f[]{
            new Vector3f(var11).add(var12), new Vector3f(var11).sub(var12), new Vector3f(var11).negate().sub(var12), new Vector3f(var11).negate().add(var12)
         };

         for (int var18 = 0; var18 < 4; var18++) {
            Vector3f var19 = var17[var18];
            Vector3f var20 = var17[(var18 + 1) % 4];
            Vector3f var21 = new Vector3f(var19).add(var20).normalize();
            barVert(var0, var1, var2, var19, var13, var14, var21, var6, var7);
            barVert(var0, var1, var3, var19, var13, var14 + var16, var21, var6, var7);
            barVert(var0, var1, var3, var20, var13 + var15, var14 + var16, var21, var6, var7);
            barVert(var0, var1, var2, var20, var13 + var15, var14, var21, var6, var7);
         }
      }
   }

   private static void barVert(Pose var0, VertexConsumer var1, Vec3 var2, Vector3f var3, float var4, float var5, Vector3f var6, int var7, int var8) {
      var1.addVertex(var0, (float)var2.x + var3.x, (float)var2.y + var3.y, (float)var2.z + var3.z)
         .setColor(-1)
         .setUv(var4, var5)
         .setOverlay(var8)
         .setLight(var7)
         .setNormal(var0, var6.x, var6.y, var6.z);
   }

   private static void soft(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float[] var6, float var7) {
      if (!(var7 <= 0.004F)) {
         Vec3 var8 = var3.subtract(var2).cross(var4.subtract(var2.add(var3).scale(0.5)));
         if (!(var8.lengthSqr() < 1.0E-10)) {
            var8 = var8.normalize().scale(var5);
            Vec3 var9 = var2.subtract(var8);
            Vec3 var10 = var2.add(var8);
            Vec3 var11 = var3.subtract(var8);
            Vec3 var12 = var3.add(var8);
            quad(var0, var1, var9, var2, var3, var11, var6, 0.0F, var7, var7, 0.0F);
            quad(var0, var1, var2, var10, var12, var3, var6, var7, 0.0F, 0.0F, var7);
         }
      }
   }

   private static void hard(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float[] var6, float var7) {
      if (!(var7 <= 0.004F)) {
         Vec3 var8 = var3.subtract(var2).cross(var4.subtract(var2.add(var3).scale(0.5)));
         if (!(var8.lengthSqr() < 1.0E-10)) {
            var8 = var8.normalize().scale(var5);
            quad(var0, var1, var2.subtract(var8), var2.add(var8), var3.add(var8), var3.subtract(var8), var6, var7, var7, var7, var7);
         }
      }
   }

   private static void quad(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, Vec3 var5, float[] var6, float var7, float var8, float var9, float var10
   ) {
      v(var0, var1, var2, var6, var7);
      v(var0, var1, var3, var6, var8);
      v(var0, var1, var4, var6, var9);
      v(var0, var1, var5, var6, var10);
      v(var0, var1, var5, var6, var10);
      v(var0, var1, var4, var6, var9);
      v(var0, var1, var3, var6, var8);
      v(var0, var1, var2, var6, var7);
   }

   private static void v(Matrix4f var0, VertexConsumer var1, Vec3 var2, float[] var3, float var4) {
      var1.addVertex(var0, (float)var2.x, (float)var2.y, (float)var2.z).setColor(var3[0], var3[1], var3[2], var4);
   }

   public boolean shouldRenderOffScreen(RiftDestabilizerBlockEntity var1) {
      return true;
   }

   public int getViewDistance() {
      return 192;
   }

   public AABB getRenderBoundingBox(RiftDestabilizerBlockEntity var1) {
      AABB var2 = new AABB(var1.getBlockPos()).inflate(3.0, 26.0, 3.0).move(0.0, 26.0, 0.0);
      if (var1.getRival() != null) {
         var2 = var2.minmax(new AABB(var1.getRival()).inflate(3.0, 8.0, 3.0).move(0.0, 5.0, 0.0));
      }

      if (!var1.hasField()) {
         return var2;
      }

      Vec3 var3 = var1.getFieldCentre();
      double var4 = var1.getFieldRadius() + 3.0F;
      return var2.minmax(new AABB(var3.x - var4, var3.y - var4, var3.z - var4, var3.x + var4, var3.y + var4, var3.z + var4));
   }

   private record Cable(Vec3[] pts, int[] light, long built, BlockPos to, Direction facing) {
   }

   private record Ctx(
      VertexConsumer vc,
      int light,
      int overlay,
      int glowFrom,
      float time,
      float spin,
      float s,
      float glow,
      boolean on,
      boolean powered,
      boolean estopped,
      float energy,
      float lever,
      float press,
      float[] rings,
      float open,
      float run,
      float jolt,
      Set<String> addons
   ) {
   }
}
