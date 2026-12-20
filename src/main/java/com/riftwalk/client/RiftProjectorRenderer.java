package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.RiftProjectorBlock;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftProjectorMultiblock;
import com.riftwalk.machine.RiftStructureBlock;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import com.riftwalk.registry.ModBlocks;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RiftProjectorRenderer implements BlockEntityRenderer<RiftProjectorBlockEntity> {
   public static final ResourceLocation ATLAS = RiftWalkMod.id("textures/entity/rift_generator_atlas.png");
   private static final float PETAL_OPEN = 1.1F;
   private static final float PETAL_STAGGER = 0.35F;
   private static boolean previewFailed;
   private static final float NOZZLE_TRAVEL = 0.3F;
   private static final int AMBER = 12;
   private static final int GLOW_RED = 14;
   private static final int GLASS = 15;
   /** 2.152: the core chamber's tube: smoked glass, drawn see-through in a pass of its own after the machine. */
   private static final int SMOKED = 29;
   private static final java.util.ArrayList<float[]> SMOKED_QUADS = new java.util.ArrayList<>();

   private static boolean glass(int mat) {
      return mat == GLASS || mat == SMOKED;
   }

   /** The smoked glass collected while the machine was drawn, now drawn translucent (a dark tint you can see through). */
   private static void flushSmoked(MultiBufferSource buffers, int light, int overlay) {
      if (SMOKED_QUADS.isEmpty()) {
         return;
      }
      // 2.156: a translucent type that does not write depth. The plasma and arcs inside the tube are drawn later, in the
      // glow pass; with the 2.152 type the glass had already claimed the depth and they were cut away behind it
      VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(ATLAS));
      for (float[] q : SMOKED_QUADS) {
         for (int i = 0; i < 32; i += 8) {
            vc.addVertex(q[i], q[i + 1], q[i + 2]).setColor(255, 255, 255, 255).setUv(q[i + 3], q[i + 4]).setOverlay(overlay).setLight(light).setNormal(q[i + 5], q[i + 6], q[i + 7]);
         }
      }
      SMOKED_QUADS.clear();
   }
   private static final int RUBBER = 8;
   private static final int COPPER = 3;
   private static final int STEEL = 0;
   private static final int DARK = 1;
   private static final int CHROME = 7;
   private static final float STRIKE_TICKS = 13.0F;
   private static final double FORK_REACH = 3.0;

   public RiftProjectorRenderer(Context var1) {
   }

   static Set<String> addons(RiftProjectorBlockEntity var0) {
      HashSet var1 = new HashSet(2);
      BlockState var2 = ((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState();
      Level var3 = var0.getLevel();
      BlockPos var4 = var0.getBlockPos();
      Direction var5 = var0.getFacing();
      if (var3.getBlockState(RiftProjectorMultiblock.at(var4, var5, -2, 0, -6)).equals(var2)) {
         var1.add("desk");
      }

      return var1;
   }

   public void render(RiftProjectorBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      long perf0 = System.nanoTime();
      try {
         this.render0(var1, var2, var3, var4, var5, var6);
      } finally {
         Perf.add(0, System.nanoTime() - perf0);
      }
   }

   private void render0(RiftProjectorBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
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

   private void renderInWorld(RiftProjectorBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (var1.getLevel() != null && (Boolean)var1.getBlockState().getValue(RiftProjectorBlock.FORMED)) {
         MachineModel var7 = MachineModel.get();
         if (var7 != null) {
            BlockPos var8 = var1.getBlockPos();
            State var9 = var1.getState();
            float var10 = var1.getStateTicks() + var2;
            float var11 = (float)var1.getLevel().getGameTime() + var2;
            Direction var12 = (Direction)var1.getBlockState().getValue(RiftProjectorBlock.FACING);
            float var13 = 180.0F - var12.toYRot();
            float var14 = Mth.clamp(var10 / (float)var1.chargeTicks(), 0.0F, 1.0F);
            float var15 = Mth.clamp(var10 / (float)RiftProjectorBlockEntity.CLOSE_TICKS, 0.0F, 1.0F);
            float var16;
            float var17;
            float var18;
            float var19;
            float var20;
            switch (var9) {
               case CHARGING:
                  var16 = smooth(Mth.clamp(var14 / 0.25F, 0.0F, 1.0F));
                  var17 = smooth(Mth.clamp((var14 - 0.5F) / 0.35F, 0.0F, 1.0F));
                  var18 = -0.6F + var7.surgeTop * smooth(Mth.clamp((var14 - 0.12F) / 0.6F, 0.0F, 1.0F));
                  var19 = 1.0F;
                  var20 = 0.004F + 0.11F * var14 * var14;
                  break;
               case FIRING:
                  var16 = 1.0F;
                  var17 = 1.0F;
                  var18 = var7.surgeTop;
                  var19 = 0.0F;
                  var20 = 0.13F;
                  break;
               case OPEN:
                  var16 = 1.0F;
                  var17 = 1.0F;
                  var18 = var7.surgeTop;
                  var19 = 0.0F;
                  var20 = 0.07F;
                  break;
               case CLOSING:
                  if (var1.isTripped()) {
                     float var21 = Mth.clamp(var15 / 0.12F, 0.0F, 1.0F);
                     var16 = 1.0F - smooth(Mth.clamp((var15 - 0.15F) / 0.6F, 0.0F, 1.0F));
                     var17 = 1.0F - smooth(Mth.clamp(var15 / 0.35F, 0.0F, 1.0F));
                     var18 = var7.surgeTop - (var7.surgeTop + 0.6F) * var21;
                     var19 = var15 < 0.12F ? 1.0F : 0.0F;
                     var20 = 0.07F * (1.0F - var15) * (1.0F - var15) * (1.0F - var15);
                  } else {
                     var16 = 1.0F - smooth(Mth.clamp((var15 - 0.5F) / 0.5F, 0.0F, 1.0F));
                     var17 = 1.0F - smooth(Mth.clamp(var15 / 0.55F, 0.0F, 1.0F));
                     var18 = var7.surgeTop - (var7.surgeTop + 0.6F) * smooth(Mth.clamp(var15 / 0.85F, 0.0F, 1.0F));
                     var19 = 0.5F;
                     var20 = 0.07F * (1.0F - var15) * (1.0F - var15);
                  }
                  break;
               default:
                  var16 = 0.0F;
                  var17 = 0.0F;
                  var18 = -1.0F;
                  var19 = 0.0F;
                  var20 = 0.0F;
            }

            float var53 = var9 == State.CHARGING && var14 > 0.82F ? 0.75F + 0.5F * Mth.abs(Mth.sin(var11 * 2.7F) * Mth.sin(var11 * 1.3F + 1.0F)) : 1.0F;
            if (var9 == State.FIRING) {
               int var22 = (int)var10;
               var53 = var22 < 2 ? 0.1F : (var22 < 4 ? 1.5F : (var22 < 6 ? 0.15F : (var22 < 8 ? 1.3F : 1.0F + 0.6F * Math.max(0.0F, 1.0F - var10 / 14.0F))));
            }

            Vec3 var54 = new Vec3(var7.head[0], var7.head[1], var7.head[2]);
            Vec3 var23 = var1.getEntranceCenter() != null
               ? toModel(var1.getEntranceCenter().subtract(var8.getX() + 0.5, var8.getY(), var8.getZ() + 0.5), var13)
               : new Vec3(var7.rift[0], var7.rift[1], var7.rift[2]);
            float var24 = var9 == State.FIRING ? Mth.clamp(var10 / 1.5F, 0.0F, 1.0F) * (float)Math.exp(-Math.max(0.0F, var10 - 1.5F) / 6.0F) : 0.0F;
            boolean var25 = var1.isLanceMode();
            float var26 = var1.spinAngle(var20, var2);
            boolean var27 = var1.isCascade() && var1.isOverloading();
            float var28 = var27 ? 0.6F + (var1.getOverloadTicks() + var2) * 0.05F : 0.0F;
            float var29 = var1.isOverloading() ? 0.15F + 0.85F * var1.overloadSeverity() : 0.0F;
            boolean var30 = var1.isBrownout();
            if (var30) {
               var29 = Math.max(var29, 0.45F + 0.55F * var1.brownoutSeverity());
               float var31 = var1.getBrownoutTicks() + var2;
               var53 *= Mth.sin(var31 * 1.9F) * Mth.sin(var31 * 0.83F + 1.0F) > -0.15F ? 1.0F : 0.15F;
            }

            int var55 = LevelRenderer.getLightColor(var1.getLevel(), var8.above(3));
            var3.pushPose();
            var3.translate(0.5, 0.0, 0.5);
            var3.mulPose(Axis.YP.rotationDegrees(var13));
            if (var9 == State.CHARGING || var9 == State.FIRING) {
               float var32 = var9 == State.CHARGING ? var14 * var14 : Math.max(0.0F, 1.0F - var10 / 20.0F);
               float var33 = 0.004F + 0.035F * var32;
               var3.translate(Mth.sin(var11 * 11.3F) * var33, Mth.sin(var11 * 17.1F + 2.0F) * var33 * 0.6F, Mth.sin(var11 * 9.7F + 1.0F) * var33);
            }

            float var56 = 0.0F;
            if (var29 > 0.0F) {
               int var57 = RiftProjectorBlockEntity.overloadLimitTicks();
               if (var57 > 0) {
                  var56 = Mth.clamp(1.0F - (var57 - var1.getOverloadTicks() - var2) / 200.0F, 0.0F, 1.0F);
               }

               float var34 = 0.012F + 0.07F * var29 * var29 + 0.11F * var56 * var56;
               var3.translate(Mth.sin(var11 * 9.1F) * var34, Mth.sin(var11 * 13.7F + 1.0F) * var34 * 0.5F, Mth.sin(var11 * 7.3F + 2.0F) * var34);
               if (var56 > 0.0F) {
                  float var35 = var56 * (0.6F + 0.4F * Mth.sin(var11 * 0.37F));
                  var3.mulPose(Axis.ZP.rotation(0.012F * var35 * Mth.sin(var11 * 1.9F)));
                  var3.mulPose(Axis.XP.rotation(0.008F * var35 * Mth.sin(var11 * 1.3F + 1.2F)));
                  var3.translate(0.0F, 0.03F * var35 * Math.abs(Mth.sin(var11 * 2.6F)), 0.0F);
               }
            }

            float var58 = var1.wreckAge(var2);
            float var59 = var1.wreckLeft(var2);
            boolean var60 = var58 >= 0.0F;
            float var36 = Math.min(100.0F, var1.wreckTotal() * 0.4F);
            if (var60 && var58 < 45.0F) {
               float var37 = 0.07F * (float)Math.exp(-var58 / 16.0F);
               var3.translate(Mth.sin(var11 * 9.7F) * var37, Math.abs(Mth.sin(var11 * 6.1F)) * var37 * 0.6F, Mth.sin(var11 * 12.3F + 1.0F) * var37);
            }

            double var61 = Minecraft.getInstance()
               .gameRenderer
               .getMainCamera()
               .getPosition()
               .distanceToSqr(var8.getX() + 0.5, var8.getY() + 4, var8.getZ() + 0.5);
            RiftProjectorRenderer.Ctx var39 = new RiftProjectorRenderer.Ctx(
               var4.getBuffer(RenderType.entityCutout(ATLAS)),
               var55,
               var6,
               var7.glowFrom,
               var7.surgeTop,
               var61 < 576.0 ? 0 : (var61 < 1600.0 ? 1 : (var61 < 10000.0 ? 2 : 3)),
               var9,
               var11,
               0.0F,
               0.0F,
               1.1F * var17,
               var26,
               var16,
               var17,
               var18,
               var19,
               var53,
               var29,
               var27,
               var1.getCascadeOrigin(),
               var28,
               var24,
               var1.isBreakerOpen() || var60 && var59 > 8.0F,
               var60 ? var58 : -1.0F,
               var59,
               var36,
               addons(var1)
            );
            StartupFx.pump = StartupFx.pumpAngle(var1, var11);
            StartupFx.bay = StartupFx.bayNow(var1, var11);
            StartupFx.rattle = var1.detonateAt() != Long.MIN_VALUE ? Mth.clamp((1.0F - ((float)var1.detonateAt() - var11) / 200.0F - 0.3F) / 0.7F, 0.0F, 1.0F) : 0.0F;
            StartupFx.coilFill(var1);
            if (var9 == State.CHARGING) {
               // the feed beat: each stack lights as the charge reaches it
               for (int var43 = 0; var43 < 4; var43++) {
                  StartupFx.COIL_FILL[var43] = Mth.clamp((var14 - (0.26F + 0.1F * var43)) / 0.08F, 0.0F, 1.0F);
               }
            }
            // 2.112: Blender-keyed clips: the coil stacks lifting and locking with the pre-charge, and the coil burst
            float burstAge = var11 - (float)var1.burstAt();
            Clips.Clip burst = burstAge >= 0.0F && burstAge < 79.0F ? Clips.get(MachineModel.GENERATOR, "burst") : null;
            if (burst != null) {
               Clips.begin(burst, burstAge);
            } else {
               Clips.begin(Clips.get(MachineModel.GENERATOR, "precharge"), var1.coilCharge() * 100.0F);
            }
            // 2.114: every stage has its own keyed clip, layered: pump start, the opening charge, boil-over
            Clips.add(Clips.get(MachineModel.GENERATOR, "precharge"), var1.coilCharge() * 100.0F, burst != null ? 1.0F : 0.0F);
            Clips.add(Clips.get(MachineModel.GENERATOR, "pumps"), var1.coolant() * 100.0F, var1.pumpsOn() ? 1.0F : 0.0F);
            // 2.121: the cycle's own clips: the four-beat opening, the held (suspended) loop, the wind-down, and the
            // overload straining against the clamps
            if (var9 == State.CHARGING) {
               Clips.add(Clips.get(MachineModel.GENERATOR, "open"), var14 * 100.0F, 1.0F);
            } else if (var9 == State.FIRING || var9 == State.OPEN) {
               Clips.loop(Clips.get(MachineModel.GENERATOR, "hold"), var11 * 0.5F, 1.0F);
            } else if (var9 == State.CLOSING) {
               Clips.add(Clips.get(MachineModel.GENERATOR, "close"), var15 * 100.0F, 1.0F);
            }
            float estopAge = var11 - (float)var1.estopAt();
            if (estopAge >= 0.0F && estopAge < 79.0F) {
               // 2.122: the emergency stop's own hard stop, on top of whatever the cycle is doing
               Clips.add(Clips.get(MachineModel.GENERATOR, "estop"), estopAge, 1.0F);
            }
            if (var1.overloadSeverity() > 0.9F) {
               // the last tenth before a meltdown: everything shaking itself apart
               Clips.loop(Clips.get(MachineModel.GENERATOR, "boil"), var11 * 1.7F, 6.0F * (var1.overloadSeverity() - 0.9F) / 0.1F);
            }
            if (var1.overloadSeverity() > 0.0F) {
               Clips.add(Clips.get(MachineModel.GENERATOR, "strain"), var1.overloadSeverity() * 100.0F, 1.0F);
               if (var1.overloadSeverity() > 0.35F && !var1.boilingOver()) {
                  Clips.loop(Clips.get(MachineModel.GENERATOR, "boil"), var11, 2.0F * (var1.overloadSeverity() - 0.35F));
               }
            }
            if (var1.boilingOver()) {
               Clips.loop(Clips.get(MachineModel.GENERATOR, "boil"), var11, 1.0F + 1.5F * var1.overloadSeverity());
            }
            drawNode(var7.root, var3, var39);
            Clips.end();
            drawPortCables(var1.getPorts(), var3.last(), var39);
            // 2.152: last of the solid parts are in; now the core chamber's smoked glass, see-through
            flushSmoked(var4, var39.light, var39.overlay);
            Vec3 var40 = toModel(
               Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(var8.getX() + 0.5, var8.getY(), var8.getZ() + 0.5), var13
            );
            VertexConsumer var41 = LateGlow.glow();
            Matrix4f var42 = var3.last().pose();
            StartupFx.core(var41, var42, var40, var1, var11);
            StartupFx.generator(var41, var42, var40, var1, var11, var9 == State.CHARGING ? var14 : -1.0F, var9 == State.FIRING ? var10 : -1.0F, new Vec3(var7.head[0], var7.head[1], var7.head[2]), toModel(new Vec3(var1.arcTo().getX() - var8.getX(), var1.arcTo().getY() - var8.getY() + 5.0, var1.arcTo().getZ() - var8.getZ()), var13));

            float var43 = switch (var9) {
               case CHARGING -> var14 < 0.3F ? 0.0F : (var14 - 0.3F) / 0.7F;
               case FIRING -> 1.0F;
               case OPEN -> var27 ? 0.55F + 0.45F * var29 : (var29 > 0.0F ? 0.3F + 0.6F * var29 : ((int)var11 / 7 % 5 == 0 ? 0.6F : 0.0F));
               case CLOSING -> var15 < 0.3F ? 0.4F * (1.0F - var15 / 0.3F) : 0.0F;
               default -> 0.0F;
            };
            if (var43 > 0.0F) {
               float var44 = 34.0F - 18.0F * var43;

               for (int var45 = 0; var45 < var7.arcs.length; var45++) {
                  float[] var46 = var7.arcs[var45];
                  float var47 = var11 + var45 * 7.3F;
                  long var48 = (long)Math.floor(var47 / var44);
                  float var50 = (var47 - (float)var48 * var44) / 13.0F;
                  if (!(var50 >= 1.0F)) {
                     long var51 = var8.asLong() * 31L + var45 * 7919L + var48 * 104729L;
                     if (!(hash01(var51) > var43)) {
                        travelArc(
                           var42,
                           var41,
                           new Vec3(var46[0], var46[1], var46[2]),
                           new Vec3(var46[3], var46[4], var46[5]),
                           var40,
                           var51,
                           var50,
                           0.03F + 0.04F * var43,
                           var27
                        );
                     }
                  }
               }
            }

            float var62 = var11 - (float)var1.lastRunning;
            float var63 = var1.isBreakerOpen() ? var11 - (float)var1.breakerPulledAt : -1.0F;
            ChamberPlasma.Params var64 = ChamberPlasma.timeline(var9, var10, var62, var11, var29 > 0.0F || var25, var63);
            if (var60) {
               var64 = ChamberPlasma.timeline(State.IDLE, 1000000.0F, 1000000.0F, var11, false, -1.0F);
            }

            deckEffects(var7, var42, var41, var40, var9, var14, var15, var11, var29, var25, var8.asLong(), var1.isBreakerOpen() || var60, var64);
            float var65 = var9 == State.FIRING ? Mth.clamp(var10 / 40.0F, 0.0F, 1.0F) : 1.0F;

            float var66 = switch (var9) {
               case CHARGING -> var14 > 0.9F ? 0.07F * (var14 - 0.9F) / 0.1F : 0.0F;
               case FIRING -> 0.3F + 0.25F * (float)Math.sqrt(1.0F - var65);
               case OPEN -> 0.24F + 0.008F * Mth.sin(var11 * 0.7F);
               case CLOSING -> 0.3F * Math.max(0.0F, 1.0F - var10 / 30.000002F) * (0.6F + 0.4F * Mth.sin(var11 * 2.1F));
               default -> 0.0F;
            };
            if (var25) {
               var66 = 0.0F;
            }

            // 2.156: how far the beam has got. While the charge peaks it is only a stub at the lens; when it fires its
            // head runs out to the rift point over BEAM_LEAD ticks, and the rift is opened as it arrives (not before)
            Vec3 var201 = var54.add(0.0, 0.0, -(var7.lens + 0.3F * var39.deploy()) + 0.16F * var24);
            float var202 = var9 == State.CHARGING ? 0.12F : (var9 == State.FIRING ? Mth.clamp(var10 / (float)RiftProjectorBlockEntity.BEAM_LEAD, 0.04F, 1.0F) : 1.0F);
            Vec3 var203 = var202 >= 1.0F ? var23 : var201.lerp(var23, var202);
            if (var66 > 0.01F) {
               drawBeam(var42, var41, var201, var203, var40, var66, var11);
               if (var9 == State.FIRING || var9 == State.OPEN || var9 == State.CLOSING) {
                  float var68 = var9 == State.FIRING ? 1.0F : (var9 == State.OPEN ? 0.45F : 0.25F);
                  beamExtras(var42, var41, var201, var203, var40, var66, var11, var68, var9 == State.FIRING ? var65 : -1.0F, var8.asLong());
               }
            }

            if (!var25 && !var60 && var9 != State.IDLE) {
               ProjectorRadiance.draw(var41, var42, var40, var8, var201, var203, var9, var10, var14, var11);
            }

            if (var25 && (var9 == State.FIRING || var9 == State.CHARGING && var14 > 0.9F)) {
               float var67 = var9 == State.FIRING ? var10 - 1.0F - 8.0F : -1.0F;
               float var69 = var9 == State.CHARGING ? 0.12F * (var14 - 0.9F) / 0.1F : (var67 < 0.0F ? 0.15F : LanceTearRenderer.envelope(var67));
               if (var69 > 0.01F) {
                  Vec3 var70 = var54.add(0.0, 0.0, -(var7.lens + 0.3F * var17) + 0.16F * var24);
                  LanceTearRenderer.lance(var41, var42, var70, new Vec3(var7.rift[0], var7.rift[1], var7.rift[2]), var40, var69, var11);
               }
            }

            LightClip.frame(var1.getLevel(), var8, var13, 0.0);
            com.riftwalk.machine.PlainExterior.frame(var1.getLevel(), var8);
            headEffects(var7, var42, var41, var40, var54, var23, var9, var14, var10, var11, var66, var29 > 0.0F || var25, var17, var1.isBreakerOpen() || var60);
            var3.popPose();
         }
      }
   }

   private static void headEffects(
      MachineModel var0,
      Matrix4f var1,
      VertexConsumer var2,
      Vec3 var3,
      Vec3 var4,
      Vec3 var5,
      State var6,
      float var7,
      float var8,
      float var9,
      float var10,
      boolean var11,
      float var12,
      boolean var13
   ) {
      float var14 = var11 ? 1.0F : 0.35F;
      float var15 = var11 ? 0.3F : 0.75F;
      float var16 = var11 ? 0.25F : 1.0F;
      Vec3 var17 = var4.add(0.0, 0.0, -(var0.lens + 0.3F * var12));
      Vec3 var18 = new Vec3(0.0, 0.0, -1.0);
      Vec3 var19 = new Vec3(1.0, 0.0, 0.0);
      Vec3 var20 = new Vec3(0.0, 1.0, 0.0);
      if (var6 == State.FIRING && var8 < 16.0F) {
         float var21 = var8 / 16.0F;
         Vec3 var22 = var3.subtract(var17).normalize();
         Vec3 var23 = var22.cross(var20);
         var23 = var23.lengthSqr() < 1.0E-4 ? var19 : var23.normalize();
         Vec3 var24 = var23.cross(var22).normalize();
         disc(var1, var2, var17, var23, var24, 0.0F, 1.2F + 2.2F * var21, 0.9F, 0.97F, 1.0F, 0.9F * (1.0F - var21), 0.0F);
         disc(
            var1,
            var2,
            var17.add(var18.scale(0.3 + 2.5 * var21)),
            var19,
            var20,
            0.6F + 2.4F * var21,
            0.8F + 2.6F * var21,
            var14,
            var15,
            var16,
            0.8F * (1.0F - var21),
            0.0F
         );
      }

      if (var10 > 0.01F) {
         float var37 = 0.8F + 0.2F * Mth.sin(var9 * 1.3F);
         disc(var1, var2, var17, var19, var20, 0.0F, 0.55F + var10, var14, var15, var16, 0.55F * var37, 0.0F);
         disc(var1, var2, var17, var19, var20, 0.0F, 0.25F + var10 * 0.5F, 0.9F, 0.97F, 1.0F, 0.7F * var37, 0.0F);

         for (int var39 = 0; var39 < var0.guides.length; var39++) {
            float var42 = var0.guides[var39];
            double var45 = (var42 - var17.z) / (var5.z - var17.z);
            Vec3 var26 = var17.lerp(var5, Mth.clamp(var45, 0.0, 1.0));
            float var27 = 0.6F + 0.4F * Mth.sin(var9 * 0.35F - var39 * 1.4F);
            disc(var1, var2, var26, var19, var20, 0.44F, 0.62F, var14, var15, var16, 0.75F * var27, 0.0F);
            disc(var1, var2, var26, var19, var20, 0.2F, 0.47F, 0.9F, 0.97F, 1.0F, 0.0F, 0.35F * var27);
         }
      }

      float var38 = var6 == State.IDLE ? 0.07F : 0.14F;
      int var40 = 0;

      for (float[] var49 : var13 ? new float[0][] : var0.floods) {
         var40++;
         float var51 = 1.0F;
         if (var6 == State.CHARGING || var11) {
            long var28 = (long)var9;
            float var30 = (float)((var28 * 7919L + var40 * 104729L ^ (var28 >> 2) * 31L) & 1023L) / 1023.0F;
            float var31 = var6 == State.CHARGING ? Mth.clamp((var7 - 0.15F) / 0.7F, 0.0F, 1.0F) : 0.4F;
            var51 = var30 < 0.55F - 0.5F * var31 ? 0.08F : 0.75F + 0.25F * Mth.sin(var9 * 3.1F + var40);
         }

         if (var6 == State.FIRING && var8 < 9.0F) {
            int var53 = (int)var8;
            var51 = var53 >= 2 && (var53 < 4 || var53 >= 6) ? 1.3F : 0.05F;
         }

         Vec3 var54 = new Vec3(var49[0], var49[1], var49[2]);
         Vec3 var29 = new Vec3(var49[3], var49[4], var49[5]);
         // 0.3.7.9: the cone ends at the first block it meets (a wall round the machine, or its own gantry)
         float floodReach = com.riftwalk.machine.PlainExterior.on() ? 0.0F : LightClip.reach(var54, var29.normalize(), 7.5F, var40);
         Vec3 var57 = var54.add(var29.normalize().scale(floodReach));
         Vec3 var59 = var29.cross(var20);
         var59 = var59.lengthSqr() < 1.0E-4 ? var19 : var59.normalize();
         Vec3 var32 = var29.cross(var59).normalize();

         for (int var33 = 0; var33 < 3; var33++) {
            double var34 = var33 * Math.PI / 3.0;
            Vec3 var36 = var59.scale(Math.cos(var34)).add(var32.scale(Math.sin(var34)));
            if (floodReach > 0.6F) {
               quadFan(var1, var2, var54, var57, var36, 0.08F, 0.08F + 1.42F * floodReach / 7.5F, 0.9F, 0.95F, 1.0F, var38 * var51);
            }
         }

         if (!com.riftwalk.machine.PlainExterior.on()) {
            disc(var1, var2, var54, var59, var32, 0.0F, Math.min(0.28F, 0.08F + LightClip.room(var54, 1.0F, 200 + var40)), 1.0F, 1.0F, 0.95F, 0.6F * var51, 0.0F);
         }
      }

      if (var6 != State.IDLE && !com.riftwalk.machine.PlainExterior.on()) {
         float var44 = var11 ? 0.5F : 0.22F;

         for (int var47 = 0; var47 < var0.beacons.length; var47++) {
            float[] var48 = var0.beacons[var47];
            Vec3 var50 = new Vec3(var48[0], var48[1], var48[2]);

            for (int var52 = 0; var52 < 2; var52++) {
               float var55 = var9 * var44 + var47 * 1.1F + var52 * (float) Math.PI;
               Vec3 var56 = new Vec3(Mth.cos(var55), 0.0, Mth.sin(var55));
               Vec3 var58 = var50.add(var56.scale(LightClip.reach(var50, var56, 2.6F, -1)));
               Vec3 var61 = var56.cross(var20).normalize();
               float var62 = var11 ? 1.0F : 1.0F;
               float var63 = var11 ? 0.2F : 0.6F;
               float var64 = var11 ? 0.1F : 0.12F;
               quadFan(var1, var2, var50, var58, var61, 0.03F, 0.55F, var62, var63, var64, 0.35F);
               quadFan(var1, var2, var50, var58, var20, 0.03F, 0.35F, var62, var63, var64, 0.25F);
            }

            disc(var1, var2, var50, var19, var20, 0.0F, 0.3F, 1.0F, var11 ? 0.3F : 0.7F, 0.2F, 0.6F, 0.0F);
         }
      }
   }

   private static void quadFan(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8, float var9, float var10
   ) {
      Vec3 var11 = var2.subtract(var4.scale(var5));
      Vec3 var12 = var2.add(var4.scale(var5));
      Vec3 var13 = var3.subtract(var4.scale(var6));
      Vec3 var14 = var3.add(var4.scale(var6));
      v(var1, var0, var11, var7, var8, var9, var10);
      v(var1, var0, var12, var7, var8, var9, var10);
      v(var1, var0, var14, var7, var8, var9, 0.0F);
      v(var1, var0, var13, var7, var8, var9, 0.0F);
      v(var1, var0, var13, var7, var8, var9, 0.0F);
      v(var1, var0, var14, var7, var8, var9, 0.0F);
      v(var1, var0, var12, var7, var8, var9, var10);
      v(var1, var0, var11, var7, var8, var9, var10);
   }

   private static float smooth(float var0) {
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private static float glowAt(RiftProjectorRenderer.Ctx var0, float var1) {
      if (var0.dead()) {
         return 0.02F;
      }

      float var2 = 0.13F + 0.04F * Mth.sin(var0.time() * 0.06F);
      if (var0.st() == State.IDLE) {
         return var2;
      }

      float var3 = smooth(Mth.clamp((var0.surge() - var1) / 0.7F + 0.5F, 0.0F, 1.0F));
      float var4 = (var1 - var0.surge()) / 0.32F;
      float var5 = var0.band() * (float)Math.exp(-var4 * var4);

      float var6 = switch (var0.st()) {
         case FIRING -> 1.0F;
         case OPEN -> {
            float var7 = 0.5F + 0.5F * Mth.sin(var1 * 5.2F - var0.time() * 0.16F);
            float var8 = var0.time() * 0.012F - var1 * 0.2F;
            float var9 = var8 - Mth.floor(var8) - 0.5F;
            yield 0.5F + 0.32F * var7 + 0.45F * (float)Math.exp(-var9 * var9 / 0.006F);
         }
         default -> 0.85F;
      };
      return (var2 + (var6 - var2) * var3 + 0.7F * var5) * var0.flicker();
   }

   private static Vec3 toModel(Vec3 var0, float var1) {
      return var0.yRot(-var1 * (float) (Math.PI / 180.0));
   }

   private static void drawNode(MachineModel.Node var0, PoseStack var1, RiftProjectorRenderer.Ctx var2) {
      if (!var0.wreckOnly || var2.wreckAge() >= 14.0F && var2.wreckLeft() > var2.wreckRise() * 0.6F) {
         if (var0.shownWith(var2.addons())) {
            var1.pushPose();
            if (var0.wreck != null && var2.wreckAge() >= 0.0F) {
               float[] var3 = var0.wreck;
               float var4 = MachineModel.wreckAmount(var3, var2.wreckAge(), var2.wreckLeft(), var2.wreckRise());
               if (var4 > 0.0F) {
                  var1.translate(var3[0] + var3[3] * var4, var3[1] + var3[4] * var4, var3[2] + var3[5] * var4);
                  var1.mulPose(new Quaternionf().rotationXYZ(var3[6] * var4, var3[7] * var4, var3[8] * var4));
                  var1.translate(-var3[0], -var3[1], -var3[2]);
               }
            }

            var1.translate(var0.px, var0.py, var0.pz);
            if (var0.rx != 0.0F || var0.ry != 0.0F || var0.rz != 0.0F) {
               var1.mulPose(new Quaternionf().rotationXYZ(var0.rx, var0.ry, var0.rz));
            }
            Clips.apply(var0.name, var1);
            if (var0.name != null && var0.name.startsWith("glass_")) {
               // 2.151: the core bay's glass is one tube again, as long as the chamber, and slides straight back along the
               // machine through the rear collar as ONE piece (2.147 had cut it short and slid the staves one after
               // another, so it read as glass shrinking). Before a detonation it rattles in its guides
               int k = (var0.name.charAt(6) - '0') * 10 + (var0.name.charAt(7) - '0');
               float slide = 0.0F;
               if (StartupFx.bay > 0.0F) {
                  float p = Mth.clamp(StartupFx.bay, 0.0F, 1.0F);
                  slide = 1.6F * p * p * (3.0F - 2.0F * p);
               }
               if (StartupFx.rattle > 0.0F) {
                  slide += 0.03F * StartupFx.rattle * Mth.sin(var2.time() * 2.9F) * Mth.sin(var2.time() * 0.83F);
               }
               if (slide != 0.0F) {
                  var1.translate(0.0F, 0.0F, slide);
               }
            }

            switch (var0.anim) {
               case AIM_YAW:
                  var1.mulPose(Axis.YP.rotation(var2.yaw));
                  break;
               case AIM_PITCH:
                  var1.mulPose(Axis.XP.rotation(var2.pitch));
                  break;
               case PETAL:
                  // 2.137: the petals open together (each used to start a little after the one before it)
                  float var6 = Mth.clamp(var2.deploy() / 0.65F, 0.0F, 1.0F);
                  var6 = var6 * var6 * (3.0F - 2.0F * var6);
                  var1.mulPose(Axis.XP.rotation(1.1F * var6));
                  break;
               case SPIN:
                  // 2.111: the coolant pump fans turn with the pumps, not with the machine
                  var1.mulPose((var0.spinAxis == 0 ? Axis.XP : (var0.spinAxis == 1 ? Axis.YP : Axis.ZP)).rotation("pump".equals(var0.name) ? StartupFx.pump : var2.spinAngle * var0.spinSpeed));
                  break;
               case LIFT:
                  var1.translate(0.0F, var0.lift * var2.wake, 0.0F);
                  break;
               case RISE:
                  var1.translate(0.0F, var0.lift * var2.deploy, 0.0F);
                  break;
               case EXTEND:
                  var1.translate(0.0F, 0.0F, -var0.lift * var2.deploy);
                  break;
               case RECOIL:
                  var1.translate(0.0F, 0.0F, var0.lift * var2.recoil);
                  break;
               case GAUGE:
                  float var5 = 0.08F
                     + 0.4F * var2.wake
                     + 0.52F * var2.deploy
                     + (var2.danger > 0.0F ? 0.1F * var2.danger + 0.08F * Mth.sin(var2.time * 1.7F) : 0.0F);
                  var1.mulPose(Axis.ZP.rotation(var0.lift * (0.5F - Mth.clamp(var5, 0.0F, 1.08F))));
            }

            if (var2.danger() > 0.0F && var0.anim != MachineModel.Anim.NONE) {
               float var8 = var0.hashCode() % 97;
               float var10 = 0.03F * var2.danger()
                  + (var2.danger() > 0.75F ? 0.12F * (var2.danger() - 0.75F) * 4.0F : 0.0F)
                  + (var2.danger() > 0.97F ? 0.08F : 0.0F);
               var1.mulPose(Axis.XP.rotation(Mth.sin(var2.time() * 11.3F + var8) * var10));
               var1.mulPose(Axis.ZP.rotation(Mth.sin(var2.time() * 8.9F + var8 * 1.7F) * var10));
            }

            // 2.118: a coil stack's own glowing parts brighten with its share of the pre-charge
            boolean var40 = var0.name != null && var0.name.startsWith("coil_") && (var2.st() == State.IDLE || var2.st() == State.CHARGING);
            if (var40) {
               StartupFx.section = StartupFx.COIL_FILL[Mth.clamp(var0.name.charAt(5) - '0', 0, 3)];
            }
            drawBaked(var0, var1.last(), var2);

            for (MachineModel.Node var11 : var0.children) {
               drawNode(var11, var1, var2);
            }

            if (var40) {
               StartupFx.section = -1.0F;
            }

            var1.popPose();
         }
      }
   }

   private static void drawBaked(MachineModel.Node var0, Pose var1, RiftProjectorRenderer.Ctx var2) {
      boolean var3 = var2.lod() >= 2;
      float[] var4 = var3 ? var0.coarse : var0.baked;
      int[] var5 = var3 ? var0.coarseBox : var0.quadBox;
      int var6 = -1;
      int var7 = -1;
      int var8 = var2.light;
      float var9 = 0.0F;
      float var10 = 0.0F;
      int var11 = var2.lod() == 0
         ? var0.quadBox.length
         : (var2.lod() == 1 ? var0.detailFrom : (var2.lod() == 2 ? var0.coarseSmallFrom : var0.coarseMediumFrom));
      boolean var12 = var2.wreckAge() >= 0.0F && var2.wreckLeft() > 6.0F;
      boolean var13 = false;
      boolean smoked = false;
      VertexConsumer var14 = LateGlow.bloomOnly();
      boolean var15 = false;

      for (int var16 = 0; var16 < var11; var16++) {
         int var17 = var5[var16];
         if (var17 != var6) {
            var6 = var17;
            MachineModel.Box var18 = (MachineModel.Box)var0.boxes.get(var17);
            var13 = var12 && glass(var18.mat()) && !var0.wreckOnly;
            smoked = var18.mat() == SMOKED;
            if (var13) {
               continue;
            }

            long var19 = shade(var18, var2);
            var7 = (int)var19;
            if (StartupFx.section >= 0.0F && var18.mat() >= var2.glowFrom && !glass(var18.mat())) {
               int var22 = Math.max(var7 >> 16 & 0xFF, (int)(18.0F + 220.0F * StartupFx.section));
               var7 = 0xFF000000 | var22 << 16 | var22 << 8 | var22;
            }
            int var21 = (int)(var19 >> 32) - 1;
            var8 = var18.mat() >= var2.glowFrom ? 15728880 : var2.light;
            var15 = var14 != null && var18.mat() >= var2.glowFrom && !glass(var18.mat()) && (var7 >> 16 & 0xFF) > 40;
            var10 = 0.0F;
            var9 = 0.0F;
            if (var21 >= 0) {
               var9 = (var21 % 4 - var18.mat() % 4) * 0.25F;
               var10 = (var21 / 4 - var18.mat() / 4) * 0.125F;
            }
         }

         if (!var13 && smoked) {
            // kept for the translucent pass, already in place (position and normal through this node's pose)
            int o = var16 * 32;
            float[] q = new float[32];
            org.joml.Vector3f v = new org.joml.Vector3f();
            for (int i = 0; i < 32; i += 8) {
               var1.pose().transformPosition(var4[o + i], var4[o + i + 1], var4[o + i + 2], v);
               q[i] = v.x; q[i + 1] = v.y; q[i + 2] = v.z;
               q[i + 3] = var4[o + i + 3]; q[i + 4] = var4[o + i + 4];
               var1.transformNormal(var4[o + i + 5], var4[o + i + 6], var4[o + i + 7], v);
               q[i + 5] = v.x; q[i + 6] = v.y; q[i + 7] = v.z;
            }
            SMOKED_QUADS.add(q);
         } else if (!var13) {
            int var22 = var16 * 32;
            if (var15) {
               for (int var23 = var22; var23 < var22 + 32; var23 += 8) {
                  var14.addVertex(var1.pose(), var4[var23], var4[var23 + 1], var4[var23 + 2]).setColor(var7);
               }
            }

            for (int var24 = var22; var24 < var22 + 32; var24 += 8) {
               var2.vc
                  .addVertex(var1, var4[var24], var4[var24 + 1], var4[var24 + 2])
                  .setColor(var7)
                  .setUv(var4[var24 + 3] + var9, var4[var24 + 4] + var10)
                  .setOverlay(var2.overlay)
                  .setLight(var8)
                  .setNormal(var1, var4[var24 + 5], var4[var24 + 6], var4[var24 + 7]);
            }
         }
      }
   }

   private static void drawPortCables(int[] var0, Pose var1, RiftProjectorRenderer.Ctx var2) {
      for (int var6 : var0) {
         int var7 = var6 >> 8;
         int var8 = (var6 >> 4 & 15) - 4;
         int var9 = (var6 & 15) - 6;
         if (Math.abs(var8) > 1 || Math.abs(var9) > 3) {
            float var10 = var7 == 2 ? 0.07F : 0.12F;
            Vec3 var11 = new Vec3(var8, 0.06, var9);
            bar(var1, var2, new Vec3(var8, 0.0, var9), new Vec3(var8, 0.1, var9), 0.3F, 0);
            if (var7 == 2) {
               double var12 = var8 < -2 ? -2.45 : -1.55;
               Vec3 var14 = new Vec3(var8, 0.05, -6.0);
               Vec3 var15 = new Vec3(var12, 0.05, -6.0);
               if (var8 != -2 || var9 != -6) {
                  Vec3 var16 = var11;
                  Vec3 var17 = var9 == -6 ? var15 : var14;
                  bar(var1, var2, var16, var17, var10, 8);
                  if (var17 != var15) {
                     bar(var1, var2, var17, var15, var10, 8);
                  }
               }
            } else {
               double var25 = Mth.clamp(var8, -1.5, 1.5);
               double var26 = Mth.clamp(var9, -3.5, 3.5);
               double var27 = Math.sqrt((var8 - var25) * (var8 - var25) + (var9 - var26) * (var9 - var26));
               if (!(var27 < 0.001)) {
                  double var18 = (var25 - var8) / var27;
                  double var20 = (var26 - var9) / var27;
                  Vec3 var22 = new Vec3(var8 + var18 * 0.35, 0.07, var9 + var20 * 0.35);
                  Vec3 var23 = new Vec3(var25 - var18 * 0.2, 0.07, var26 - var20 * 0.2);
                  Vec3 var24 = new Vec3(var25 - var18 * 0.02, 0.32, var26 - var20 * 0.02);
                  bar(var1, var2, var11, var22, var10, 8);
                  bar(var1, var2, var22, var23, var10, 8);
                  bar(var1, var2, var23, var24, var10, 8);
                  bar(var1, var2, var23.add(-var18 * 0.05, 0.0, -var20 * 0.05), var23.add(var18 * 0.08, 0.0, var20 * 0.08), var10 * 1.5F, var7 == 1 ? 3 : 0);
                  if (var7 == 1) {
                     bar(var1, var2, var11, var22, var10 * 0.6F, 3);
                  }
               }
            }
         }
      }
   }

   private static void deckEffects(
      MachineModel var0,
      Matrix4f var1,
      VertexConsumer var2,
      Vec3 var3,
      State var4,
      float var5,
      float var6,
      float var7,
      float var8,
      boolean var9,
      long var10,
      boolean var12,
      ChamberPlasma.Params var13
   ) {
      float var14 = switch (var4) {
         case CHARGING -> Mth.clamp((var5 - 0.35F) / 0.5F, 0.0F, 1.0F);
         case FIRING -> 1.0F;
         case OPEN -> 0.8F;
         case CLOSING -> Math.max(0.0F, 1.0F - var6 / 0.5F) * 0.8F;
         default -> 0.0F;
      };
      boolean var15 = var8 > 0.0F || var9;
      float var16 = var15 ? 1.0F : 0.45F;
      float var17 = var15 ? 0.35F : 0.9F;
      float var18 = var15 ? 0.3F : 1.0F;
      if (var0.chamber != null && var13.visible()) {
         ChamberPlasma.draw(var0.chamber, var1, var2, var3, var13);
      }

      if (!(var14 <= 0.01F)) {
         for (int var19 = 0; var19 < var0.ladders.length; var19++) {
            float[] var20 = var0.ladders[var19];
            float var21 = var7 * (0.018F + 0.012F * var14) + var19 * 0.41F;
            var21 -= Mth.floor(var21);
            float var22 = Mth.lerp(var21, var20[1] + 0.03F, var20[5] - 0.04F);
            float var23 = var22 < var20[3]
               ? Mth.lerp((var22 - var20[1]) / (var20[3] - var20[1]), var20[2], var20[4])
               : Mth.lerp((var22 - var20[3]) / (var20[5] - var20[3]), var20[4], var20[6]);
            RandomSource var24 = RandomSource.create(var10 * 13L + var19 * 7919L + (long)(var7 * 1.5F));
            arc(var1, var2, new Vec3(-var23, var22, var20[0]), new Vec3(var23, var22 + 0.02F, var20[0]), var3, var24, 0.02F + 0.03F * var14 * (0.5F + var21));
         }

         float var52 = var0.run[0];
         float var53 = var0.run[1];
         float var55 = var0.run[2];
         int var56 = var4 == State.CHARGING ? 3 : 6;
         float var57 = var4 == State.FIRING ? 0.03F : 0.009F + 0.005F * var14;

         for (int var58 = 0; var58 < var56; var58++) {
            float var25 = var7 * var57 + (float)var58 / var56;
            var25 -= Mth.floor(var25);
            float var26 = Mth.lerp(var25, var53, var55);
            Vec3 var27 = new Vec3(0.0, var52, var26 + 0.22F);
            Vec3 var28 = new Vec3(0.0, var52, var26 - 0.22F);
            Vec3 var29 = var28.subtract(var27).cross(var3.subtract(var27)).normalize();
            float var30 = Math.min(1.0F, Math.min(var25, 1.0F - var25) * 8.0F) * var14;
            quad(var1, var2, var27, var28, var29.scale(0.34F), var16 * 0.5F, var17 * 0.7F, var18, 0.35F * var30);
            quad(var1, var2, var27, var28, var29.scale(0.2F), 0.9F, 0.98F, 1.0F, 0.8F * var30);
         }

         if (var0.chamber != null) {
            float[] var59 = var0.chamber;
            float var62 = (var59[1] + var59[2]) / 2.0F;
            float var64 = var59[1] - var59[2];
            Vec3 var66 = new Vec3(0.0, var59[0], var62);
            Vec3 var67 = var3.subtract(var66).normalize();
            Vec3 var68 = var67.cross(new Vec3(0.0, 1.0, 0.0));
            if (var68.lengthSqr() < 1.0E-4) {
               var68 = new Vec3(1.0, 0.0, 0.0);
            }

            var68 = var68.normalize();
            Vec3 var70 = var68.cross(var67).normalize();
            float var31 = 0.85F + 0.15F * Mth.sin(var7 * 0.5F);
            disc(var1, var2, var66, var68, var70, 0.0F, 1.6F + 0.4F * var14, var16 * 0.6F, var17 * 0.85F, var18, 0.22F * var14 * var31, 0.0F);
            disc(var1, var2, var66, var68, var70, 0.0F, 0.9F, 0.85F, 0.95F, 1.0F, 0.18F * var14 * var31, 0.0F);
            int var32 = var4 == State.FIRING ? 46 : 30;

            for (int var33 = 0; var33 < var32; var33++) {
               RandomSource var34 = RandomSource.create(var10 * 31L + var33 * 104729L);
               float var35 = 0.012F + var34.nextFloat() * 0.02F;
               float var36 = var7 * var35 + var34.nextFloat();
               long var37 = (long)Math.floor(var36);
               var36 -= (float)var37;
               RandomSource var39 = RandomSource.create(var10 * 17L + var33 * 7919L + var37 * 65537L);
               double var40 = var39.nextDouble() * Math.PI * 2.0;
               double var42 = var59[2] + var39.nextDouble() * var64;
               double var44 = var59[3] + 0.05;
               Vec3 var46 = new Vec3(Math.cos(var40) * var44, var59[0] + Math.sin(var40) * var44, var42);
               Vec3 var47 = new Vec3(
                  Math.cos(var40) * (0.8 + var39.nextDouble()), Math.sin(var40) * (0.8 + var39.nextDouble()) + 0.4, -0.6 - var39.nextDouble() * 1.4
               );
               Vec3 var48 = var46.add(var47.scale(var36 * 2.2));
               Vec3 var49 = var48.subtract(var47.normalize().scale(0.22 + 0.12 * var14));
               Vec3 var50 = var48.subtract(var49).cross(var3.subtract(var48)).normalize().scale(0.025);
               float var51 = (1.0F - var36) * var14;
               quad(var1, var2, var49, var48, var50.scale(2.2), var15 ? 1.0F : 0.1F, var15 ? 0.2F : 0.45F, var15 ? 0.12F : 1.0F, var51 * 0.9F);
               quad(var1, var2, var49, var48, var50, var15 ? 1.0F : 0.55F, var15 ? 0.75F : 0.88F, var15 ? 0.6F : 1.0F, var51);
            }
         }

         for (int var60 = 0; var60 < var0.collars.length; var60++) {
            float var63 = 0.5F + 0.5F * Mth.sin(var7 * 0.25F - var60 * 1.3F);
            Vec3 var65 = new Vec3(0.0, var52, var0.collars[var60]);
            disc(
               var1, var2, var65, new Vec3(1.0, 0.0, 0.0), new Vec3(0.0, 1.0, 0.0), 0.4F, 0.5F + 0.08F * var63, var16, var17, var18, 0.5F * var14 * var63, 0.0F
            );
         }
      }
   }

   private static void bar(Pose var0, RiftProjectorRenderer.Ctx var1, Vec3 var2, Vec3 var3, float var4, int var5) {
      Vector3f var6 = new Vector3f((float)(var3.x - var2.x), (float)(var3.y - var2.y), (float)(var3.z - var2.z));
      float var7 = var6.length();
      if (!(var7 < 1.0E-4F)) {
         var6.div(var7);
         Vector3f var8 = Math.abs(var6.y) > 0.9F ? new Vector3f(1.0F, 0.0F, 0.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
         Vector3f var9 = new Vector3f(var6).cross(var8).normalize().mul(var4 / 2.0F);
         Vector3f var10 = new Vector3f(var6).cross(var9).normalize().mul(var4 / 2.0F);
         float var11 = var5 % 4 * 0.25F + 0.002F;
         float var12 = var5 / 4 * 0.125F + 0.002F;
         float var13 = Math.min(1.0F, var4) * 0.25F * 0.9F;
         float var14 = Math.min(1.0F, var7) * 0.125F * 0.95F;
         Vector3f[] var15 = new Vector3f[]{
            new Vector3f(var9).add(var10), new Vector3f(var9).sub(var10), new Vector3f(var9).negate().sub(var10), new Vector3f(var9).negate().add(var10)
         };

         for (int var16 = 0; var16 < 4; var16++) {
            Vector3f var17 = var15[var16];
            Vector3f var18 = var15[(var16 + 1) % 4];
            Vector3f var19 = new Vector3f(var17).add(var18).normalize();
            vert(var0, var1, var2, var17, var11, var12, var19);
            vert(var0, var1, var3, var17, var11, var12 + var14, var19);
            vert(var0, var1, var3, var18, var11 + var13, var12 + var14, var19);
            vert(var0, var1, var2, var18, var11 + var13, var12, var19);
         }
      }
   }

   private static void vert(Pose var0, RiftProjectorRenderer.Ctx var1, Vec3 var2, Vector3f var3, float var4, float var5, Vector3f var6) {
      var1.vc
         .addVertex(var0, (float)var2.x + var3.x, (float)var2.y + var3.y, (float)var2.z + var3.z)
         .setColor(-1)
         .setUv(var4, var5)
         .setOverlay(var1.overlay)
         .setLight(var1.light)
         .setNormal(var0, var6.x, var6.y, var6.z);
   }

   private static int scaleCol(int var0, float var1) {
      int var2 = Mth.clamp((int)((var0 & 0xFF) * var1), 0, 255);
      return 0xFF000000 | var2 << 16 | var2 << 8 | var2;
   }

   private static long shade(MachineModel.Box var0, RiftProjectorRenderer.Ctx var1) {
      boolean var2 = var0.mat() >= var1.glowFrom;
      int var3 = -1;
      int var4 = -1;
      if (var2) {
         int var5 = Mth.clamp((int)(glowAt(var1, var0.wy()) * 255.0F), var1.dead() ? 6 : 30, 255);
         var3 = 0xFF000000 | var5 << 16 | var5 << 8 | var5;
         if (var1.danger() > 0.0F) {
            boolean var6 = (int)(var1.time() / 5.0F) % 2 == 0;
            if (var0.mat() == 12) {
               var4 = 14;
               var3 = var6 ? -1 : -12578800;
            } else if (var1.cascade() && !glass(var0.mat())) {
               float var7 = Math.abs(var0.wy() - var1.cOrigin());
               if (var7 < var1.cSpread() && Mth.sin(var1.time() * 1.3F + var0.wy() * 2.1F) > -0.6F) {
                  var4 = 14;
               }

               if (Math.abs(var7 - var1.cSpread()) < 0.5F) {
                  var3 = -1;
               } else if (var7 >= var1.cSpread()) {
                  var3 = scaleCol(var3, 0.55F + 0.45F * Math.abs(Mth.sin(var1.time() * 0.9F + var0.wy())));
               }
            } else if (!glass(var0.mat()) && Mth.sin(var1.time() * 0.6F + var0.wy() * 0.8F) > 1.0F - 1.6F * var1.danger()) {
               var4 = 14;
            }
         }
      }

      return (long)(var4 + 1) << 32 | var3 & 4294967295L;
   }

   private static void box(PoseStack var0, MachineModel.Box var1, RiftProjectorRenderer.Ctx var2) {
      var0.pushPose();
      var0.translate(var1.cx(), var1.cy(), var1.cz());
      if (var1.rx() != 0.0F || var1.ry() != 0.0F || var1.rz() != 0.0F) {
         var0.mulPose(new Quaternionf().rotationXYZ(var1.rx(), var1.ry(), var1.rz()));
      }

      var0.scale(var1.w(), var1.h(), var1.d());
      Pose var3 = var0.last();
      boolean var4 = var1.mat() >= var2.glowFrom;
      int var5 = var4 ? 15728880 : var2.light;
      int var7 = -1;
      int var6;
      if (var4) {
         int var8 = Mth.clamp((int)(glowAt(var2, var1.wy()) * 255.0F), var2.dead() ? 6 : 30, 255);
         var6 = 0xFF000000 | var8 << 16 | var8 << 8 | var8;
         if (var2.danger() > 0.0F) {
            boolean var9 = (int)(var2.time() / 5.0F) % 2 == 0;
            if (var1.mat() == 12) {
               var7 = 14;
               var6 = var9 ? -1 : -12578800;
            } else if (var2.cascade() && !glass(var1.mat())) {
               float var10 = Math.abs(var1.wy() - var2.cOrigin());
               if (var10 < var2.cSpread() && Mth.sin(var2.time() * 1.3F + var1.wy() * 2.1F) > -0.6F) {
                  var7 = 14;
               }

               if (Math.abs(var10 - var2.cSpread()) < 0.5F) {
                  var6 = -1;
               } else if (var10 >= var2.cSpread()) {
                  var6 = scaleCol(var6, 0.55F + 0.45F * Math.abs(Mth.sin(var2.time() * 0.9F + var1.wy())));
               }
            } else if (!glass(var1.mat()) && Mth.sin(var2.time() * 0.6F + var1.wy() * 0.8F) > 1.0F - 1.6F * var2.danger()) {
               var7 = 14;
            }
         }
      } else {
         var6 = -1;
      }

      float var13 = 0.0F;
      float var14 = 0.0F;
      if (var7 >= 0) {
         var13 = (var7 % 4 - var1.mat() % 4) * 0.25F;
         var14 = (var7 / 4 - var1.mat() / 4) * 0.125F;
      }

      float[] var15 = var1.mesh();
      VertexConsumer var11 = var4 && !glass(var1.mat()) && (var6 >> 16 & 0xFF) > 40 ? LateGlow.bloomOnly() : null;
      if (var11 != null) {
         for (int var12 = 0; var12 < var15.length; var12 += 8) {
            var11.addVertex(var3.pose(), var15[var12], var15[var12 + 1], var15[var12 + 2]).setColor(var6);
         }
      }

      for (int var16 = 0; var16 < var15.length; var16 += 8) {
         var2.vc
            .addVertex(var3, var15[var16], var15[var16 + 1], var15[var16 + 2])
            .setColor(var6)
            .setUv(var15[var16 + 3] + var13, var15[var16 + 4] + var14)
            .setOverlay(var2.overlay)
            .setLight(var5)
            .setNormal(var3, var15[var16 + 5], var15[var16 + 6], var15[var16 + 7]);
      }

      var0.popPose();
   }

   private static void arc(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, RandomSource var5, float var6) {
      arc(var0, var1, var2, var3, var4, var5, var6, false);
   }

   private static void arc(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, RandomSource var5, float var6, boolean var7) {
      int var8 = 7;
      Vec3 var9 = var2;

      for (int var10 = 1; var10 <= var8; var10++) {
         float var11 = (float)var10 / var8;
         Vec3 var12 = var2.lerp(var3, var11);
         if (var10 < var8) {
            float var13 = 0.35F * Mth.sin(var11 * (float) Math.PI);
            var12 = var12.add((var5.nextFloat() - 0.5F) * var13, (var5.nextFloat() - 0.5F) * var13, (var5.nextFloat() - 0.5F) * var13);
         }

         Vec3 var14 = var12.subtract(var9).cross(var4.subtract(var9)).normalize();
         if (var7) {
            quad(var0, var1, var9, var12, var14.scale(var6 * 2.5), 1.0F, 0.2F, 0.15F, 0.4F);
            quad(var0, var1, var9, var12, var14.scale(var6), 1.0F, 0.8F, 0.7F, 0.9F);
         } else {
            quad(var0, var1, var9, var12, var14.scale(var6 * 2.5), 0.3F, 0.8F, 1.0F, 0.35F);
            quad(var0, var1, var9, var12, var14.scale(var6), 0.85F, 0.97F, 1.0F, 0.9F);
         }

         var9 = var12;
      }
   }

   private static float hash01(long var0) {
      var0 ^= var0 >>> 33;
      var0 *= -49064778989728563L;
      var0 ^= var0 >>> 33;
      var0 *= -4265267296055464877L;
      var0 ^= var0 >>> 33;
      return (float)(var0 >>> 40) / 1.6777216E7F;
   }

   static Vec3[] boltPath(Vec3 var0, Vec3 var1, long var2, int var4, double var5, double var7) {
      int var9 = 1 << var4;
      Vec3[] var10 = new Vec3[var9 + 1];
      var10[0] = var0;
      var10[var9] = var1;
      Vec3 var11 = var1.subtract(var0);
      double var12 = var11.length();
      Vec3 var14 = var11.scale(1.0 / Math.max(1.0E-6, var12));
      Vec3 var15 = new Vec3(0.0, 1.0, 0.0);
      Vec3 var16 = var14.cross(var15);
      if (var16.lengthSqr() < 1.0E-6) {
         var16 = var14.cross(new Vec3(1.0, 0.0, 0.0));
      }

      var16 = var16.normalize();
      Vec3 var17 = var16.cross(var14).normalize();
      RandomSource var18 = RandomSource.create(var2);
      double var19 = var7 * var12;

      for (int var21 = var9; var21 > 1; var19 *= 0.55) {
         for (int var22 = var21 / 2; var22 < var9; var22 += var21) {
            Vec3 var23 = var10[var22 - var21 / 2].add(var10[var22 + var21 / 2]).scale(0.5);
            var10[var22] = var23.add(var16.scale((var18.nextDouble() - 0.5) * var19)).add(var17.scale((var18.nextDouble() - 0.5) * var19));
         }

         var21 /= 2;
      }

      for (int var25 = 1; var25 < var9; var25++) {
         var10[var25] = var10[var25].add(var17.scale(var5 * var12 * Math.sin(Math.PI * var25 / var9)));
      }

      return var10;
   }

   private static void travelArc(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, long var5, float var7, float var8, boolean var9) {
      double var10 = var2.distanceTo(var3);
      int var12 = Mth.clamp((int)Math.round(Math.log(var10 / 0.07) / Math.log(2.0)), 2, 4);
      Vec3[] var13 = boltPath(var2, var3, var5, var12, 0.16, 0.3);
      int var14 = var13.length - 1;
      float var15 = 0.32F;
      float var16 = 0.45F;
      float var17 = var7 < var15 ? Mth.clamp(var7 / var15, 0.0F, 1.0F) : 1.0F;
      var17 = 1.0F - (1.0F - var17) * (1.0F - var17);
      float var18;
      float var19;
      if (var7 < var15) {
         var18 = 0.55F;
         var19 = var8 * 0.6F;
      } else if (var7 < var16) {
         var18 = 1.0F;
         var19 = var8 * 1.3F;
      } else {
         float var20 = 1.0F - (var7 - var16) / (1.0F - var16);
         boolean var21 = hash01(var5 + (long)(var7 * 22.0F)) > 0.3F;
         var18 = var20 * (var21 ? 1.0F : 0.3F);
         var19 = var8 * (0.8F + 0.4F * var20);
      }

      float var45 = var9 ? 1.0F : 0.3F;
      float var46 = var9 ? 0.2F : 0.8F;
      float var22 = var9 ? 0.15F : 1.0F;
      float var23 = var9 ? 1.0F : 0.85F;
      float var24 = var9 ? 0.8F : 0.97F;
      float var25 = var9 ? 0.7F : 1.0F;
      float var26 = var17 * var14;
      Vec3 var27 = var2;

      for (int var28 = 0; var28 < var14 && var28 < var26; var28++) {
         Vec3 var29 = var13[var28];
         Vec3 var30 = var13[var28 + 1];
         if (var28 + 1 > var26) {
            var30 = var29.lerp(var30, var26 - var28);
         }

         Vec3 var31 = var30.subtract(var29).cross(var4.subtract(var29));
         if (!(var31.lengthSqr() < 1.0E-8)) {
            var31 = var31.normalize();
            quad(var0, var1, var29, var30, var31.scale(var19 * 1.8), var45, var46, var22, 0.3F * var18);
            quad(var0, var1, var29, var30, var31.scale(var19), var23, var24, var25, 0.92F * var18);
            var27 = var30;
         }
      }

      if (var7 < var15) {
         Vec3 var47 = var4.subtract(var27).normalize();
         Vec3 var49 = var47.cross(new Vec3(0.0, 1.0, 0.0));
         var49 = var49.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : var49.normalize();
         disc(var0, var1, var27, var49, var49.cross(var47).normalize(), 0.0F, 0.16F, var23, var24, var25, 0.9F, 0.0F);
      }

      RandomSource var48 = RandomSource.create(var5 ^ 25214903917L);
      int var51 = var14 >= 8 ? 2 + var48.nextInt(2) : 1;

      for (int var52 = 0; var52 < var51; var52++) {
         int var54 = var14 >= 6 ? 2 + var48.nextInt(var14 - 4) : 1 + var48.nextInt(Math.max(1, var14 - 2));
         if (!(var54 > var26)) {
            Vec3 var32 = var13[var54];
            Vec3 var33 = var13[var54 + 1].subtract(var13[var54 - 1]).normalize();
            Vec3 var34 = new Vec3(var48.nextDouble() - 0.5, var48.nextDouble() - 0.3, var48.nextDouble() - 0.5).normalize();
            Vec3 var35 = var32.add(var33.scale(0.25).add(var34).normalize().scale((0.35 + var48.nextDouble() * 0.45) * Math.min(1.0, var10)));
            Vec3[] var36 = boltPath(var32, var35, var5 + var52 * 31L, 2, 0.0, 0.35);
            float var37 = Mth.clamp((var26 - var54) / 2.5F, 0.0F, 1.0F);
            int var38 = var36.length - 1;

            for (int var39 = 0; var39 < var38 && var39 < var37 * var38; var39++) {
               Vec3 var40 = var36[var39];
               Vec3 var41 = var36[var39 + 1];
               Vec3 var42 = var41.subtract(var40).cross(var4.subtract(var40));
               if (!(var42.lengthSqr() < 1.0E-8)) {
                  var42 = var42.normalize();
                  float var43 = 1.0F - (float)var39 / var38;
                  quad(var0, var1, var40, var41, var42.scale(var19 * 1.6F * var43), var45, var46, var22, 0.3F * var18);
                  quad(var0, var1, var40, var41, var42.scale(var19 * 0.55F * var43), var23, var24, var25, 0.75F * var18);
               }
            }
         }
      }
   }

   private static void beamExtras(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8, long var9
   ) {
      Vec3 var11 = var3.subtract(var2);
      double var12 = var11.length();
      Vec3 var14 = var11.scale(1.0 / var12);
      Vec3 var15 = var14.cross(new Vec3(0.0, 1.0, 0.0));
      if (var15.lengthSqr() < 1.0E-4) {
         var15 = var14.cross(new Vec3(1.0, 0.0, 0.0));
      }

      var15 = var15.normalize();
      Vec3 var16 = var14.cross(var15).normalize();
      int var17 = 3 + (int)(7.0F * var7);

      for (int var18 = 0; var18 < var17; var18++) {
         float var19 = (float)((var6 * (0.035 + 0.01 * (var18 % 3)) + var18 * 0.6180339) % 1.0);
         float var20 = Mth.sin(var19 * (float) Math.PI);
         if (!(var20 < 0.05F)) {
            RandomSource var21 = RandomSource.create(var9 * 31L + var18 * 7919L + (long)(var6 / 3.0F));
            double var22 = 0.08 + var19 * 0.84;
            Vec3 var24 = var2.add(var11.scale(var22));
            double var25 = var21.nextDouble() * Math.PI * 2.0;
            Vec3 var27 = var15.scale(Math.cos(var25)).add(var16.scale(Math.sin(var25)));
            fork(var0, var1, var24, var27, var14, var2, var14, var4, var21, 0, 0.9F * var20 * var7, 0.045F);
         }
      }

      Vec3 var29 = var4.subtract(var3).normalize();
      Vec3 var30 = var29.cross(new Vec3(0.0, 1.0, 0.0));
      if (var30.lengthSqr() < 1.0E-4) {
         var30 = new Vec3(1.0, 0.0, 0.0);
      }

      var30 = var30.normalize();
      Vec3 var32 = var30.cross(var29).normalize();
      float var33 = var5 * 3.2F * (0.85F + 0.15F * Mth.sin(var6 * 1.9F));
      disc(var0, var1, var3, var30, var32, 0.0F, var33, 1.0F, 1.0F, 1.0F, 0.75F * var7, 0.0F);
      disc(var0, var1, var3, var30, var32, var33 * 0.4F, var33 * 1.7F, 0.4F, 0.85F, 1.0F, 0.35F * var7, 0.0F);
      if (var8 >= 0.0F) {
         for (int var34 = 0; var34 < 3; var34++) {
            float var23 = (var8 * 9.0F + var34 * 1.6F) % 9.0F;
            float var35 = 0.7F * (1.0F - var23 / 9.0F);
            disc(var0, var1, var3, var30, var32, var23, var23 + 0.35F, 0.6F, 0.95F, 1.0F, var35, 0.0F);
         }
      }
   }

   private static void fork(
      Matrix4f var0,
      VertexConsumer var1,
      Vec3 var2,
      Vec3 var3,
      Vec3 var4,
      Vec3 var5,
      Vec3 var6,
      Vec3 var7,
      RandomSource var8,
      int var9,
      float var10,
      float var11
   ) {
      Vec3 var12 = var2;
      int var13 = var9 == 0 ? 5 + var8.nextInt(3) : 3 + var8.nextInt(2);

      for (int var14 = 0; var14 < var13; var14++) {
         Vec3 var15 = var3.scale(0.18 + var8.nextDouble() * 0.22)
            .add(var4.scale(0.15 + var8.nextDouble() * 0.35))
            .add((var8.nextDouble() - 0.5) * 0.28, (var8.nextDouble() - 0.5) * 0.28, (var8.nextDouble() - 0.5) * 0.28);
         Vec3 var16 = var12.add(var15);
         Vec3 var17 = var16.subtract(var5);
         Vec3 var18 = var17.subtract(var6.scale(var17.dot(var6)));
         double var19 = var18.length();
         if (var19 > 3.0) {
            var16 = var16.subtract(var18.scale(1.0 - 3.0 / var19));
         }

         float var21 = 1.0F - (float)var14 / var13;
         Vec3 var22 = var16.subtract(var12).cross(var7.subtract(var16)).normalize();
         quad(var0, var1, var12, var16, var22.scale(var11 * var21 + 0.008), 0.85F, 0.98F, 1.0F, var10 * (0.5F + 0.5F * var21));
         quad(var0, var1, var12, var16, var22.scale(var11 * 2.6 * var21 + 0.02), 0.35F, 0.8F, 1.0F, var10 * 0.35F * var21);
         if (var9 < 2 && var8.nextFloat() < (var9 == 0 ? 0.45F : 0.25F)) {
            Vec3 var23 = var3.add((var8.nextDouble() - 0.5) * 1.2, (var8.nextDouble() - 0.5) * 1.2, (var8.nextDouble() - 0.5) * 1.2).normalize();
            fork(var0, var1, var16, var23, var4, var5, var6, var7, var8, var9 + 1, var10 * 0.75F, var11 * 0.6F);
         }

         var12 = var16;
      }
   }

   private static void disc(
      Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8, float var9, float var10, float var11
   ) {
      int var12 = 24;

      for (int var13 = 0; var13 < var12; var13++) {
         double var14 = var13 * Math.PI * 2.0 / var12;
         double var16 = (var13 + 1) * Math.PI * 2.0 / var12;
         Vec3 var18 = var3.scale(Math.cos(var14)).add(var4.scale(Math.sin(var14)));
         Vec3 var19 = var3.scale(Math.cos(var16)).add(var4.scale(Math.sin(var16)));
         v(var1, var0, var2.add(var18.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var18.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var19.scale(var6)), var7, var8, var9, var11);
         v(var1, var0, var2.add(var19.scale(var5)), var7, var8, var9, var10);
         v(var1, var0, var2.add(var18.scale(var5)), var7, var8, var9, var10);
      }
   }

   private static void drawBeam(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6) {
      Vec3 var7 = var3.subtract(var2);
      double var8 = var7.length();
      if (!(var8 < 1.0E-4)) {
         int var10 = Math.max(12, (int)(var8 * 6.0));

         for (int var11 = 0; var11 < var10; var11++) {
            float var12 = (float)var11 / var10;
            float var13 = (float)(var11 + 1) / var10;
            Vec3 var14 = var2.add(var7.scale(var12));
            Vec3 var15 = var2.add(var7.scale(var13));
            Vec3 var16 = var7.cross(var4.subtract(var14.add(var15).scale(0.5)));
            if (!(var16.lengthSqr() < 1.0E-8)) {
               var16 = var16.normalize();
               float var17 = (float)((var12 + var13) * 0.5 * var8);
               float var18 = Mth.clamp(var17 / 0.45F, 0.0F, 1.0F);
               float var19 = var5 * (1.0F + 0.35F * (1.0F - var18 * var18 * (3.0F - 2.0F * var18)));
               float var20 = 0.93F + 0.035F * Mth.sin(var17 * 7.3F - var6 * 2.1F) + 0.035F * Mth.sin(var17 * 3.1F - var6 * 1.3F + 1.7F);
               quad(var0, var1, var14, var15, var16.scale(var19 * 3.2F), 0.18F, 0.5F, 1.0F, 0.16F * var20);
               quad(var0, var1, var14, var15, var16.scale(var19 * 1.5F), 0.35F, 0.82F, 1.0F, 0.45F * var20);
               quad(var0, var1, var14, var15, var16.scale(var19 * 0.75F), 0.75F, 0.95F, 1.0F, 0.7F * var20);
               quad(var0, var1, var14, var15, var16.scale(var19 * 0.28F), 1.0F, 1.0F, 1.0F, 0.95F);
            }
         }

         Vec3 var21 = var4.subtract(var2).normalize();
         Vec3 var22 = var21.cross(new Vec3(0.0, 1.0, 0.0));
         if (var22.lengthSqr() < 1.0E-4) {
            var22 = new Vec3(1.0, 0.0, 0.0);
         }

         var22 = var22.normalize();
         Vec3 var24 = var22.cross(var21).normalize();
         disc(var0, var1, var2, var22, var24, 0.0F, var5 * 1.4F, 1.0F, 1.0F, 1.0F, 0.8F, 0.0F);
         disc(var0, var1, var2, var22, var24, var5 * 0.6F, var5 * 3.0F, 0.35F, 0.82F, 1.0F, 0.3F, 0.0F);
      }
   }

   private static void quad(Matrix4f var0, VertexConsumer var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float var6, float var7, float var8) {
      v(var1, var0, var2.subtract(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var2, var5, var6, var7, var8);
      v(var1, var0, var3, var5, var6, var7, var8);
      v(var1, var0, var3.subtract(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var2, var5, var6, var7, var8);
      v(var1, var0, var2.add(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var3.add(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var3, var5, var6, var7, var8);
      v(var1, var0, var3.subtract(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var3, var5, var6, var7, var8);
      v(var1, var0, var2, var5, var6, var7, var8);
      v(var1, var0, var2.subtract(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var3, var5, var6, var7, var8);
      v(var1, var0, var3.add(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var2.add(var4), var5, var6, var7, 0.0F);
      v(var1, var0, var2, var5, var6, var7, var8);
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float var3, float var4, float var5, float var6) {
      var0.addVertex(var1, (float)var2.x, (float)var2.y, (float)var2.z).setColor(var3, var4, var5, var6);
   }

   public boolean shouldRenderOffScreen(RiftProjectorBlockEntity var1) {
      return true;
   }

   public int getViewDistance() {
      return 128;
   }

   public AABB getRenderBoundingBox(RiftProjectorBlockEntity var1) {
      if (var1.bubbleUntil() != Long.MIN_VALUE) {
         return new AABB(var1.getBlockPos()).inflate(140.0);
      }
      return new AABB(var1.getBlockPos()).inflate(17.0, 12.0, 17.0).move(0.0, 6.0, 0.0);
   }

   private record Ctx(
      VertexConsumer vc,
      int light,
      int overlay,
      int glowFrom,
      float surgeTop,
      int lod,
      State st,
      float time,
      float yaw,
      float pitch,
      float petal,
      float spinAngle,
      float wake,
      float deploy,
      float surge,
      float band,
      float flicker,
      float danger,
      boolean cascade,
      float cOrigin,
      float cSpread,
      float recoil,
      boolean dead,
      float wreckAge,
      float wreckLeft,
      float wreckRise,
      Set<String> addons
   ) {
   }
}
