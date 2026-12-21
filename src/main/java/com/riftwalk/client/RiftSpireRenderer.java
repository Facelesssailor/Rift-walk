package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.AddonControls;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.machine.RiftSpireBlock;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.SkyRifts;
import com.riftwalk.machine.RiftSpireBlockEntity.State;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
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
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public class RiftSpireRenderer implements BlockEntityRenderer<RiftSpireBlockEntity> {
   public static final ResourceLocation MODEL = RiftWalkMod.id("machine/rift_spire.json");
   private static final int AMBER = 12;
   private static final int SCREEN = 13;
   private static final int GLOW_RED = 14;
   private static final int GLASS = 15;
   private static final int GLOW_WHITE = 11;
   private static final int CRYSTAL = 16;
   private static final int CRYSTAL_DEEP = 17;
   private static final int GILDED = 18;
   private static final int TREAD = 20;
   private static List<float[]> wrecks;
   static final float WRECK_RISE = 100.0F;
   private static final float COLUMN_TOP = 57.4F;
   private static boolean previewFailed;

   public RiftSpireRenderer(Context var1) {
   }

   public static List<float[]> wrecks() {
      if (wrecks == null) {
         MachineModel.Aux var0 = MachineModel.aux(MODEL);
         if (var0 == null) {
            return List.of();
         }

         ArrayList<float[]> var1 = new ArrayList<>();
         ArrayDeque var2 = new ArrayDeque();
         var2.add(var0.root());

         while (!var2.isEmpty()) {
            MachineModel.Node var3 = (MachineModel.Node)var2.poll();
            if (var3.wreck != null && var1.stream().noneMatch(var1x -> Arrays.equals(var1x, var3.wreck))) {
               var1.add(var3.wreck);
            }

            var2.addAll(var3.children);
         }

         wrecks = var1;
      }

      return wrecks;
   }

   static Set<String> addons(RiftSpireBlockEntity var0) {
      HashSet var1 = new HashSet(4);
      Level var2 = var0.getLevel();
      BlockPos var3 = var0.getBlockPos();
      Direction var4 = var0.getFacing();
      if (RiftSpireBlockEntity.consolePedestals(var2, var3, var4)) {
         var1.add("cc");
      }

      if (RiftSpireBlockEntity.labDesk(var2, var3, var4)) {
         var1.add("desk");
      }

      BlockState var5 = var2.getBlockState(var3.offset(RiftSpireBlockEntity.breakerCell(var4)));
      if (AddonControls.isAddon(var5)) {
         var1.add("breaker");
      }

      if (LightsControls.isControl(var5)) {
         var1.add("breakerframe");
      }

      if (RiftSpireBlockEntity.breakerPedestal(var2, var3, var4)) {
         var1.add("breakerped");
      }

      return var1;
   }

   public void render(RiftSpireBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (!InWorld.is(var1)) {
         return;          // 0.3.7.16: a guide book's stand-in, not a machine in the world
      }
      long perf0 = System.nanoTime();
      try {
         this.render0(var1, var2, var3, var4, var5, var6);
      } finally {
         Perf.add(1, System.nanoTime() - perf0);
      }
   }

   private void render0(RiftSpireBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (var1.getLevel() instanceof ClientLevel) {
         this.renderInWorld(var1, var2, var3, var4, var5, var6);
      } else if (!previewFailed) {
         try {
            this.renderInWorld(var1, var2, var3, var4, var5, var6);
         } catch (Throwable var8) {
            previewFailed = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: couldn't draw the Rift Spire outside the world ({}); leaving it out", var8.toString());
         }
      }
   }

   private void renderInWorld(RiftSpireBlockEntity var1, float var2, PoseStack var3, MultiBufferSource var4, int var5, int var6) {
      if (var1.getLevel() != null && (Boolean)var1.getBlockState().getValue(RiftSpireBlock.FORMED)) {
         MachineModel.Aux var7 = MachineModel.aux(MODEL);
         if (var7 != null) {
            BlockPos var8 = var1.getBlockPos();
            float var9 = (float)var1.getLevel().getGameTime() + var2;
            float var10 = var1.charge(var2);
            float var11 = var1.overloadFraction();
            float var12 = 0.12F + 0.88F * var10 * (0.9F + 0.1F * Mth.sin(var9 * 0.9F) * Mth.sin(var9 * 0.31F));
            // 2.131: the plain glow parts (most of the dark blue on the tower) only ever followed the run-up charge, so
            // through the whole start-up they sat at their dimmest and looked dead. They now breathe faintly whenever the
            // Spire has power, brighten as the pylons charge, and step up again when the iris opens
            if (var1.hasPower()) {
               float ready = 0.55F * var1.pylonCharge() + (var1.irisOpen() ? 0.2F : 0.0F);
               float alive = 0.2F + 0.05F * Mth.sin(var9 * 0.06F) + ready * (0.92F + 0.08F * Mth.sin(var9 * 0.21F));
               var12 = Math.max(var12, Math.min(1.0F, alive));
            }
            if (var1.overloading()) {
               var12 = Mth.clamp(var12 * (0.55F + 0.45F * Mth.sin(var9 * (0.8F + 2.5F * var11))) + 0.3F * (Mth.sin(var9 * 3.7F) > 0.6F ? 1 : 0), 0.0F, 1.0F);
            }

            float var13 = var1.getState() == State.OPEN && !var1.overloading() ? Mth.clamp((var1.strainFraction() - 0.5F) * 2.0F, 0.0F, 1.0F) : 0.0F;
            if (var13 > 0.0F) {
               var12 *= 1.0F - 0.35F * var13 * (Mth.sin(var9 * 1.9F) * Mth.sin(var9 * 0.7F) > 0.3F ? 1 : 0);
            }

            if (var1.burntOut()) {
               var12 = 0.05F;
            }

            String var14 = var1.getStatus();
            boolean var15 = var14.endsWith("starved")
               || var14.endsWith("unformed")
               || var14.endsWith("bad_dim")
               || var14.endsWith("disabled")
               || var1.overloading()
               || var1.burntOut();
            float var16 = var1.progress(var2);
            float var17 = var1.meter(var2);
            VertexConsumer var18 = var4.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS));
            Vec3 var19 = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            double var20 = var19.x - (var8.getX() + 0.5);
            double var22 = var19.z - (var8.getZ() + 0.5);
            double var24 = Math.max(0.0, Math.max(var8.getY() - var19.y, var19.y - (var8.getY() + 75)));
            double var26 = Math.sqrt(var20 * var20 + var22 * var22 + var24 * var24);
            int var28 = var26 < 36.0 ? 0 : (var26 < 80.0 ? 1 : (var26 < 160.0 ? 2 : 3));
            RiftSpireRenderer.Ctx var29 = new RiftSpireRenderer.Ctx(
               var18,
               var5,
               var6,
               var7.glowFrom(),
               var9,
               var12,
               var10,
               var1.energyFraction(),
               var1.getState() != State.IDLE,
               var15,
               var1.deploy(var2),
               var1.spool(var2),
               var1,
               var2,
               var1.built(var2),
               var28,
               var17,
               var11,
               addons(var1),
               var1.wreckAge(var2),
               var1.wreckLeft(var2),
               100.0F
            );
            var3.pushPose();
            var3.translate(0.5, 0.0, 0.5);
            var3.pushPose();
            var3.mulPose(Axis.YP.rotationDegrees(-var1.getFacing().toYRot()));
            TowerLights.begin();
            // 2.112: the lens alignment clip (crown rings winding in and clicking into line)
            StartupFx.irisNow = StartupFx.iris(var1, var9);
            Clips.begin(Clips.get(MODEL, "align"), var1.alignment(var2) * 100.0F);
            // 2.114: pylon charge and the iris have their own keyed clips, layered with the alignment
            Clips.add(Clips.get(MODEL, "pylons"), var1.pylonCharge() * 100.0F, 1.0F);
            Clips.add(Clips.get(MODEL, "iris"), StartupFx.irisNow * 100.0F, Mth.clamp(1.0F - var29.charge() / 0.85F, 0.0F, 1.0F));
            drawNode(var7.root(), var3, var29, 0.0F);
            Clips.end();
            if (var28 == 0 && var29.built() >= 1.0F) {
               board(var1, var3, var4, var29.addons().contains("desk"));
            }

            var3.popPose();
            Vec3 var30 = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(var8.getX() + 0.5, var8.getY(), var8.getZ() + 0.5);
            VertexConsumer var31 = LateGlow.glow();
            if (var1.getLink() != null && var28 < 3) {
               linkCable(
                  var1, var3, var4.getBuffer(RenderType.entityCutout(RiftProjectorRenderer.ATLAS)), var31, var30, var6, var9, var1.hasPower() ? var10 : -1.0F
               );
            }

            Matrix4f var32 = var3.last().pose();
            if (var29.built() >= 1.0F) {
               float[][] marks = TowerLights.take(var32);
               LightClip.frame(var1.getLevel(), var8, 0.0F, 0.0);
               com.riftwalk.machine.PlainExterior.frame(var1.getLevel(), var8);
               TowerLights.draw(var31, var32, var30, marks, var9, var8.asLong());
               if (var28 < 3) {
                  StartupFx.spireSky(var31, var32, var30, var1.riftHeight(), var1.openAmount(var2), var9);
                  if (var1.openAmount(var2) > 0.05F && StartupFx.level() >= 1) {
                     // 2.118: the sky takes a faint violet cast from an open tear
                     ScreenLight.request(Vec3.atBottomCenterOf(var8).add(0.0, var1.riftHeight(), 0.0), 0.1F * var1.openAmount(var2), 0.62F, 0.45F, 1.0F);
                  }
                  StartupFx.spire(var31, var32, var30, var1, marks, new Vec3(var7.lens()[0], var7.lens()[1], var7.lens()[2]), var9, var2);
               }
            } else {
               TowerLights.begin();
            }
            Vec3 var33 = new Vec3(var7.core()[0], var7.core()[1], var7.core()[2]);
            Vec3 var34 = var33.add(0.0, -2.9F * (1.0F - RiftSpireBlockEntity.emerge(var10)), 0.0);
            float var35 = SpireLightning.flash(var1, var9);
            if (var10 > 0.01F || var35 > 0.01F) {
               float var36 = 0.85F + 0.15F * Mth.sin(var9 * 0.7F) + 0.6F * var35;
               billboard(var31, var32, var34, var30, 7.0F * var35, new float[]{1.0F, 0.76F, 0.34F}, 0.35F * var35);
               billboard(var31, var32, var34, var30, (1.2F + 3.5F * var10) * var36, new float[]{1.0F, 0.84F, 0.48F}, 0.5F * var10);
               billboard(var31, var32, var34, var30, (0.5F + 1.2F * var10) * var36, new float[]{1.0F, 1.0F, 1.0F}, 0.8F * var10);
            }

            float var63 = var1.arcs(var2);
            int var37 = RiftConfig.<Integer>get(RiftConfig.SPIRE_EFFECTS);
            boolean var38 = var37 >= 2 ? var28 < 3 : var37 == 1 && var28 < 2;
            SpireLightning.render(var31, var32, var30, var1, var9, var38);
            if (var63 > 0.01F) {
               for (int var39 = 0; var39 < 4; var39++) {
                  double var40 = var9 * 0.01 + var39 * Math.PI / 4.0;
                  Vec3 var42 = new Vec3(Math.cos(var40), 0.35 * Math.sin(var40 * 1.7), Math.sin(var40)).normalize();
                  float var43 = (4.0F + 3.0F * var63) * (0.8F + 0.2F * Mth.sin(var9 * 0.3F + var39));
                  beamPart(
                     var31,
                     var32,
                     var33.subtract(var42.scale(var43)),
                     var33.add(var42.scale(var43)),
                     var30,
                     0.25F,
                     new float[]{1.0F, 0.91F, 0.60F},
                     0.35F * var63
                  );
               }
            }

            float var64 = var29.run();
            if (var64 > 0.05F && var1.getState() == State.RUNUP) {
               for (int var65 = 0; var65 < 4; var65++) {
                  float var41 = Mth.frac(var9 * (0.006F + 0.02F * var64) + var65 / 4.0F);
                  float var70 = 6.0F + var41 * 50.0F;
                  float var75 = 2.6F - (var70 - 5.4F) / 2.0F * 0.045F + 0.6F;
                  ringWave(var31, var32, var70, var75, 0.5F, 0.5F * (1.0F - var41) * var64);
               }
            }

            float var66 = var1.beam(var2);
            // 2.108.1: the wisp cone in the crown, from the core ring up into the lens, gathering through the run-up
            float var300 = Math.max(var66, var1.getState() == State.RUNUP ? 0.7F * var64 : 0.0F);
            if (var300 > 0.01F) {
               SpireRadiance.wispCone(var31, var32, var30, var7.core()[1], var7.lens()[1], var7.ring(), var300, var9);
            }
            if (var66 <= 0.001F && var1.getState() == State.RUNUP) {
               // 2.134: the run-up circle used to be drawn only once the pillar existed, which is why it appeared as the
               // Spire fired. It is now drawn from the first tick of the run-up
               SpireRadiance.draw(var31, var32, var30, var1, var9, 0.0F, var7.lens()[1], var7.lens()[1], var1.riftHeight(), false, var38);
            }
            if (var66 > 0.001F) {
               float var67 = var7.lens()[1] + (var1.riftHeight() - var7.lens()[1]) * var66;
               Vec3 var71 = new Vec3(0.0, var7.lens()[1], 0.0);
               Vec3 var76 = new Vec3(0.0, var67, 0.0);
               boolean var44 = var1.getState() == State.OPEN;
               float var45 = 0.8F + 0.2F * Mth.sin(var9 * 1.3F);
               float var46 = var44 ? 0.7F * (1.0F + 0.22F * var1.throttle()) : 1.0F;
               float var47 = var1.overloading() ? var1.overloadFraction() : 0.0F;
               float[] var48 = new float[]{1.0F, 0.67F, 0.20F};
               float[] var49 = new float[]{1.0F, 0.84F, 0.48F};
               float var50 = 1.0F;
               if (var47 > 0.0F) {
                  var45 *= 1.0F + 0.7F * var47 * Mth.sin(var9 * (1.5F + 5.0F * var47));
                  if (SkyRifts.hash((long)var9 * 7L + var1.getBlockPos().asLong(), 3) < 0.25F * var47) {
                     var50 = 0.35F;
                  }

                  var48 = new float[]{1.0F, 0.67F - 0.5F * var47, 0.2F - 0.12F * var47};
                  var49 = new float[]{1.0F, 0.84F - 0.45F * var47, 0.48F - 0.36F * var47};
               }

               // 2.105: the reference pillar (Fx.beam), in the Spire's own blue, reddening as it overloads
               float[][] var200 = {
                  {0.0F, 44.0F, 26.0F, 6.0F},
                  {0.55F, var48[0] * 255.0F, var48[1] * 255.0F, var48[2] * 255.0F},
                  {0.72F, var49[0] * 255.0F, var49[1] * 255.0F, var49[2] * 255.0F},
                  {0.9F, (var49[0] * 0.4F + 0.6F) * 255.0F, (var49[1] * 0.4F + 0.6F) * 255.0F, (var49[2] * 0.4F + 0.6F) * 255.0F},
                  {1.0F, 250.0F, 252.0F, 255.0F}
               };
               Fx.beam(var31, var32, var30, var71, var76, 0.75F * var46 * (0.6F + 0.4F * var45), var200, var50 * (1.0F + 0.4F * var47), var9, true);
               SpireRadiance.draw(var31, var32, var30, var1, var9, var66, var7.lens()[1], var67, var1.riftHeight(), var44, var38);
               // 2.127: the spark pillar. While the pillar climbs the burst rides its tip and swells as it reaches the sky;
               // once the tear is open the sparks keep running at half strength
               // 2.130: the beam pierces the rift. Once the pillar has reached the sky it keeps going: a tapering lance
               // runs on through the tear and out the far side, with a ring where it punches through
               float pierce = var44 ? 1.0F : Mth.clamp((var66 - 0.88F) / 0.12F, 0.0F, 1.0F);
               if (pierce > 0.01F) {
                  float through = (9.0F + 1.2F * Mth.sin(var9 * 0.11F)) * Fx.ease(pierce);
                  float hw = 0.75F * var46 * (0.6F + 0.4F * var45);
                  Vec3 out = var76.add(0.0, through, 0.0);
                  Fx.taper(var31, var32, var30, var76, out, hw * 2.6F, 0.0F, var48, 0.35F * var50 * pierce);
                  Fx.taper(var31, var32, var30, var76, out, hw * 1.3F, 0.0F, var49, 0.8F * var50 * pierce);
                  Fx.taper(var31, var32, var30, var76, out, hw * 0.45F, 0.0F, new float[]{1.0F, 1.0F, 1.0F}, var50 * pierce);
                  Vec3 px = new Vec3(1.0, 0.0, 0.0), pz = new Vec3(0.0, 0.0, 1.0);
                  float beat = (var9 * 0.025F) % 1.0F;
                  Fx.ring(var31, var32, var30, var76, px, pz, 1.2F + 0.2F * Mth.sin(var9 * 0.2F), 0.14F, var49, 0.8F * var50 * pierce, var9 * 0.03F, 6.2832F);
                  Fx.ring(var31, var32, var30, var76, px, pz, 1.2F + 5.0F * beat, 0.1F, var48, 0.6F * var50 * pierce * (1.0F - beat), 0.0F, 6.2832F);
                  Fx.twinkle(var31, var32, var30, out, 0.5F + 0.1F * Mth.sin(var9 * 0.3F), var49, 0.9F * var50 * pierce);
               }
               StartupFx.sparkPillar(var31, var32, var30, var71, var76, (var44 ? 0.5F : 1.0F) * var50, var9, var44 ? -1.0F : 0.4F + 0.6F * var66, var1.getBlockPos().asLong(), 2.2F, var49, var7.lens()[1]);
               if (var38 && var47 > 0.7F) {
                  float var51 = (var47 - 0.7F) / 0.3F;
                  long var52 = (long)(var9 / 2.0F);

                  for (int var54 = 0; var54 < 6; var54++) {
                     float var55 = (float)var71.y + (var67 - (float)var71.y) * SkyRifts.hash(var52 * 13L + var54, 1);
                     float var56 = 6.0F + 16.0F * SkyRifts.hash(var52 * 13L + var54, 2);
                     double var57 = SkyRifts.hash(var52 * 13L + var54, 3) * Math.PI * 2.0;
                     double var59 = 0.6 + 1.4 * var51 * SkyRifts.hash(var52 * 13L + var54, 4);
                     Vec3 var61 = new Vec3(Math.cos(var57) * var59, var55, Math.sin(var57) * var59);
                     Vec3 var62 = new Vec3(Math.cos(var57 + 0.8) * var59, Math.min(var67, var55 + var56), Math.sin(var57 + 0.8) * var59);
                     beamPart(var31, var32, var61, var62, var30, 0.3F, new float[]{1.0F, 0.45F, 0.3F}, 0.6F * var51);
                  }
               }

               if (var66 < 0.999F) {
                  billboard(var31, var32, var76, var30, 6.0F, new float[]{1.0F, 0.84F, 0.48F}, 0.7F);
                  billboard(var31, var32, var76, var30, 2.5F, new float[]{1.0F, 1.0F, 1.0F}, 1.0F);

                  for (int var119 = 0; var119 < 3; var119++) {
                     float var123 = Mth.frac(var9 * 0.12F + var119 / 3.0F);
                     ringWave(var31, var32, (float)var76.y - var123 * 14.0F, 1.5F + var123 * 7.0F, 0.6F, 0.55F * (1.0F - var123));
                  }
               }

               float var120 = var1.riftHeight();
               if (var66 > 0.98F) {
                  Vec3 var124 = new Vec3(0.0, var120, 0.0);
                  float var53 = var1.getState() == State.RUNUP ? Mth.clamp((p0Of(var1, var2) - 0.62F) / 0.38F, 0.0F, 1.0F) : 0.0F;
                  billboard(var31, var32, var124, var30, 14.0F + 10.0F * var53, new float[]{1.0F, 0.76F, 0.34F}, 0.45F);
                  billboard(var31, var32, var124, var30, 4.0F, new float[]{1.0F, 1.0F, 1.0F}, 0.8F);
                  if (var53 > 0.0F && var53 < 1.0F) {
                     for (int var129 = 0; var129 < 4; var129++) {
                        float var132 = Mth.frac(var9 * 0.03F + var129 / 4.0F);
                        ringWave(var31, var32, var120 - 1.0F, 6.0F + var132 * 90.0F, 2.0F + 3.0F * var132, 0.45F * (1.0F - var132) * (1.0F - var53 * 0.6F));
                     }
                  }
               }

               if (var44 && var66 > 0.98F && var28 < 3) {
                  for (int var125 = 0; var125 < (var38 ? 36 : 14); var125++) {
                     float var128 = Mth.frac(var9 * (0.008F + 0.004F * (var125 % 5)) + var125 * 0.618F);
                     float var130 = var120 - var128 * (var120 - var7.lens()[1]);
                     double var133 = var125 * 2.39996 + var9 * 0.02;
                     double var134 = 0.6 + 0.9 * Mth.frac(var125 * 0.37F);
                     billboard(
                        var31,
                        var32,
                        new Vec3(Math.cos(var133) * var134, var130, Math.sin(var133) * var134),
                        var30,
                        0.35F + 0.25F * (var125 % 3),
                        new float[]{1.0F, 0.94F, 0.65F},
                        0.7F * Mth.sin(var128 * (float) Math.PI)
                     );
                  }
               }
            }

            if (var1.overloading()) {
               float var68 = var1.overloadFraction();
               float[] var72 = new float[]{1.0F, 0.18F, 0.1F};
               float[] var77 = new float[]{1.0F, 0.5F, 0.15F};
               float[] var81 = new float[]{1.0F, 0.88F, 0.65F};

               for (int var88 = 0; var88 < 5; var88++) {
                  float var94 = Mth.frac(var9 * (0.008F + 0.02F * var68) + var88 / 5.0F);
                  float var99 = 57.4F - var94 * 51.0F;
                  float var105 = 2.6F - Math.max(0.0F, var99 - 5.4F) / 2.0F * 0.045F + 0.55F;
                  ringAt(var31, var32, 0.0, var99, 0.0, var105, 0.3F, var72, 0.5F * (1.0F - var94) * (0.5F + 0.5F * var68));
               }

               float var89 = Mth.clamp((var68 - 0.35F + 0.1F) / 0.4F, 0.0F, 1.0F);
               if (var89 > 0.0F) {
                  Vec3 var95 = new Vec3(0.0, 61.6F, 0.0);
                  billboard(var31, var32, var95, var30, 5.0F + 7.0F * var89, var77, 0.3F * var89 * (0.8F + 0.2F * Mth.sin(var9 * 1.3F)));
                  long var100 = (long)(var9 / 2.0F);

                  for (int var110 = 0; var110 < (var38 ? (int)(12.0F * var89) : 0); var110++) {
                     long var115 = var100 * 31L + var110;
                     double var126 = SkyRifts.hash(var115, 1) * Math.PI * 2.0;
                     double var131 = 59.1F + SkyRifts.hash(var115, 2) * 3.6;
                     billboard(
                        var31,
                        var32,
                        new Vec3(Math.cos(var126) * 3.18, var131, Math.sin(var126) * 3.18),
                        var30,
                        0.3F + 0.5F * SkyRifts.hash(var115, 3),
                        var81,
                        0.85F * var89
                     );
                  }
               }

               float var96 = Mth.clamp((var68 - 0.7F) / 0.3F, 0.0F, 1.0F);
               if (var96 > 0.0F) {
                  float var101 = 0.015F + 0.05F * var96;

                  for (int var106 = 0; var106 < 3; var106++) {
                     float var111 = Mth.frac(var9 * var101 + var106 / 3.0F);
                     float var116 = 59.1F - var111 * 52.0F;
                     float var121 = 2.6F - Math.max(0.0F, var116 - 5.4F) / 2.0F * 0.045F + 0.7F + var111 * 3.0F;
                     ringAt(var31, var32, 0.0, var116, 0.0, var121, 0.5F + var111, var106 % 2 == 0 ? var72 : var77, 0.7F * (1.0F - var111) * var96);
                  }
               }

               float var102 = Mth.clamp((var68 - 0.95F) / 0.05F, 0.0F, 1.0F);
               if (var102 > 0.0F) {
                  Vec3 var107 = new Vec3(0.0, 65.1, 0.0);
                  billboard(var31, var32, var107, var30, 30.0F * (1.0F - var102) + 4.0F, var72, 0.5F * var102);
                  billboard(var31, var32, var107, var30, 2.0F + 6.0F * var102, var81, var102);
               }
            }

            float var69 = var1.getState() == State.OPEN && !var1.overloading() ? Mth.clamp((var1.openAmount(var2) - 0.6F) / 0.3F, 0.0F, 1.0F) : 0.0F;
            if (var69 > 0.01F && var28 < 3) {
               Vec3 var73 = var1.toWorld(0.0, 0.0, 5.7).subtract(var8.getX() + 0.5, var8.getY(), var8.getZ() + 0.5);
               float var78 = 43.0F;
               float var82 = var1.riftHeight();
               float[] var90 = new float[]{1.0F, 0.81F, 0.43F};
               float[] var97 = new float[]{1.0F, 0.97F, 0.72F};
               float var103 = 0.75F + 0.25F * Mth.sin(var9 * 0.25F);
               ringAt(var31, var32, var73.x, var78 + 0.12F, var73.z, 0.85F, 0.18F, var97, 0.7F * var69 * var103);
               billboard(var31, var32, new Vec3(var73.x, var78 + 0.6, var73.z), var30, 1.6F, var90, 0.25F * var69);
               int var108 = var28 == 0 ? 22 : 12;

               for (int var112 = 0; var112 < var108; var112++) {
                  float var117 = Mth.frac(var9 * 0.011F + (float)var112 / var108);
                  float var122 = var78 + 0.3F + (var82 - var78) * var117 * var117;
                  ringAt(
                     var31,
                     var32,
                     var73.x,
                     var122,
                     var73.z,
                     0.95F + 0.25F * var117,
                     0.12F,
                     var112 % 3 == 0 ? var97 : var90,
                     0.5F * var69 * (1.0F - var117) * Math.min(1.0F, var117 * 30.0F)
                  );
               }

               for (int var113 = 0; var113 < 4; var113++) {
                  double var118 = var113 * Math.PI / 2.0 + var9 * 0.01;
                  Vec3 var127 = new Vec3(Math.cos(var118) * 0.95, 0.0, Math.sin(var118) * 0.95);
                  beamPart(
                     var31,
                     var32,
                     var73.add(var127).add(0.0, var78, 0.0),
                     var73.add(var127.scale(1.2)).add(0.0, Math.min(var82, var78 + 40.0F), 0.0),
                     var30,
                     0.07F,
                     var97,
                     0.18F * var69
                  );
               }

               beamPart(var31, var32, var73.add(0.0, var78, 0.0), var73.add(0.0, var82, 0.0), var30, 2.0F, var90, 0.06F * var69);
            }

            float var74 = p0Of(var1, var2);
            if (var1.getState() == State.RUNUP && var74 >= 0.55F && var74 < 0.58F) {
               float var79 = (var74 - 0.55F) / 0.03F;
               Vec3 var83 = var30.subtract(var33).cross(new Vec3(0.0, 1.0, 0.0));
               var83 = var83.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var83.normalize();
               float var91 = 18.0F + 30.0F * var79;
               beamPart(
                  var31,
                  var32,
                  var33.subtract(var83.scale(var91)),
                  var33.add(var83.scale(var91)),
                  var30,
                  1.2F * (1.0F - var79),
                  new float[]{1.0F, 0.89F, 0.57F},
                  0.6F * (1.0F - var79)
               );
               beamPart(
                  var31,
                  var32,
                  var33.subtract(var83.scale(var91 * 0.5F)),
                  var33.add(var83.scale(var91 * 0.5F)),
                  var30,
                  0.4F * (1.0F - var79),
                  new float[]{1.0F, 1.0F, 1.0F},
                  0.9F * (1.0F - var79)
               );
            }

            float var80 = SpireClient.sinceRupture(var1);
            if (var80 >= 0.0F && var80 < 40.0F) {
               float var85 = var80 / 40.0F;
               ringWave(var31, var32, 0.8F, 4.0F + 60.0F * var85, 3.0F + 4.0F * var85, 0.9F * (1.0F - var85));
               ringWave(var31, var32, var7.core()[1], 3.0F + 45.0F * var85, 3.0F, 0.7F * (1.0F - var85));
               billboard(var31, var32, var33, var30, 10.0F + 40.0F * var85, new float[]{1.0F, 0.88F, 0.54F}, 0.7F * (1.0F - var85) * (1.0F - var85));
               billboard(var31, var32, var33, var30, 4.0F + 6.0F * var85, new float[]{1.0F, 1.0F, 1.0F}, 1.0F - var85);
            }

            if (var1.getState() == State.IDLE && !var1.burntOut() && !var1.breakerOff() && var1.energyFraction() >= 0.999F && var1.hasTarget()) {
               float var86 = 0.5F + 0.5F * Mth.sin(var9 * 0.08F);

               for (float[] var109 : var7.tips()) {
                  Vec3 var114 = new Vec3(var109[0], var109[1] - 8.0, var109[2]);
                  billboard(var31, var32, var114, var30, 0.9F + 0.4F * var86, new float[]{1.0F, 0.72F, 0.29F}, 0.25F + 0.25F * var86);
               }
            }

            float var87 = var1.progress(var2);
            if (var1.getState() == State.RUNUP && var87 >= 0.55F && var87 < 0.6F) {
               float var93 = (var87 - 0.55F) / 0.05F;
               ringWave(var31, var32, 1.2F, 4.0F + 40.0F * var93, 3.0F + 3.0F * var93, 0.8F * (1.0F - var93));
               ringWave(var31, var32, var7.core()[1], 3.0F + 30.0F * var93, 2.0F, 0.6F * (1.0F - var93));
            }

            var3.popPose();
         }
      }
   }

   private static void drawNode(MachineModel.Node var0, PoseStack var1, RiftSpireRenderer.Ctx var2, float var3) {
      if (var0.shownWith(var2.addons())) {
         if (!var0.wreckOnly || var2.wreckAge() >= 14.0F && var2.wreckLeft() > var2.wreckRise() * 0.6F) {
            float var4 = var3 + var0.py;
            float var5 = 1.0F;
            if (var0.order >= 0.0F && var2.built() < 1.0F) {
               var5 = Mth.clamp((var2.built() * 1.25F - var0.order) / 0.22F, 0.0F, 1.0F);
               if (var5 <= 0.0F) {
                  return;
               }
            }

            var1.pushPose();
            if (var5 < 1.0F) {
               float var6 = 1.0F - var5;
               var1.translate(0.0F, 16.0F * var6 * var6, 0.0F);
            }

            if (var0.wreck != null && var2.wreckAge() >= 0.0F) {
               float[] var19 = var0.wreck;
               float var7 = MachineModel.wreckAmount(var19, var2.wreckAge(), var2.wreckLeft(), var2.wreckRise());
               if (var7 > 0.0F) {
                  var1.translate(var19[0] + var19[3] * var7, var19[1] + var19[4] * var7, var19[2] + var19[5] * var7);
                  var1.mulPose(new Quaternionf().rotationXYZ(var19[6] * var7, var19[7] * var7, var19[8] * var7));
                  var1.translate(-var19[0], -var19[1], -var19[2]);
               }
            }

            if (var0.anim == MachineModel.Anim.BURST) {
               float var20 = Mth.sqrt(var0.px * var0.px + var0.py * var0.py + var0.pz * var0.pz);
               float var25 = Mth.frac(Mth.sin(var0.px * 12.9898F + var0.py * 78.233F + var0.pz * 37.719F) * 43758.547F);
               float var8 = var2.charge() * var2.charge() * (3.0F - 2.0F * var2.charge());
               float var9 = var0.lift * var8 + 0.15F * var2.run() * Mth.sin(var2.time() * 0.06F + var25 * 6.283F);
               float var10 = var20 < 1.0E-4F ? 0.0F : var9 / var20;
               var1.translate(var0.px * (1.0F + var10), var0.py * (1.0F + var10), var0.pz * (1.0F + var10));
               if (var8 > 0.01F) {
                  var1.mulPose(Axis.XP.rotation(0.12F * var8 * Mth.sin(var2.time() * 0.03F + var25 * 9.0F)));
                  var1.mulPose(Axis.ZP.rotation(0.12F * var8 * Mth.cos(var2.time() * 0.027F + var25 * 5.0F)));
               }
            } else {
               var1.translate(var0.px, var0.py, var0.pz);
            }

            if (var0.rx != 0.0F || var0.ry != 0.0F || var0.rz != 0.0F) {
               var1.mulPose(new Quaternionf().rotationXYZ(var0.rx, var0.ry, var0.rz));
            }
            Clips.apply(var0.name, var1);

            switch (var0.anim) {
               case SPIN:
                  int var23 = Mth.clamp(var0.stage, 0, 7);
                  if (var23 == 5 && var2.overload() > 0.35F) {
                     float var27 = 0.05F * var2.overload();
                     var1.mulPose(Axis.XP.rotation(var27 * Mth.sin(var2.time() * 1.9F + var0.py)));
                     var1.mulPose(Axis.ZP.rotation(var27 * Mth.cos(var2.time() * 2.3F + var0.py)));
                  }

                  if (var23 < 3 && var2.run() > 0.6F) {
                     float var28 = 0.04F * (var2.run() - 0.6F);
                     var1.mulPose(Axis.XP.rotation(var28 * Mth.sin(var2.time() * 0.13F + var23 * 2.1F)));
                     var1.mulPose(Axis.ZP.rotation(var28 * Mth.cos(var2.time() * 0.11F + var23 * 1.3F)));
                  }

                  int var29 = Mth.clamp(var0.stage, 0, 7);
                  float var32 = var2.be().ringAngle(var29, var2.pt()) * (var29 >= 4 ? Math.signum(var0.spinSpeed) : 1.0F);
                  var1.mulPose((var0.spinAxis == 0 ? Axis.XP : (var0.spinAxis == 1 ? Axis.YP : Axis.ZP)).rotation(var32));
                  break;
               case RISE:
                  var1.translate(0.0F, var0.lift * var2.deploy(), 0.0F);
                  break;
               case EMERGE:
                  var1.translate(0.0F, var0.lift * Math.min(var2.deploy(), RiftSpireBlockEntity.emerge(var2.charge())), 0.0F);
                  break;
               case LIFT:
                  var1.translate(0.0F, 0.6F * var2.charge() + var0.lift * Mth.sin(var2.time() * 0.05F) * var2.charge(), 0.0F);
                  break;
               case PETAL:
                  // 2.113: the petals also open for the iris stage of the start-up
                  var1.mulPose(Axis.XP.rotation(var0.lift * var2.charge()));
                  break;
               case LEVER:
                  var1.mulPose(Axis.XP.rotation(-var0.lift * (var2.be().lever(var2.pt()) * 2.0F - 1.0F)));
                  break;
               case PRESS:
                  var1.translate(0.0F, -var0.lift * var2.be().pressed(var2.pt()), 0.0F);
                  break;
               case HATCH:
                  var1.mulPose(Axis.YP.rotation(var0.lift * ease(var2.be().hatch(var2.pt()))));
                  break;
               case OVERRIDE:
                  var1.mulPose(Axis.XP.rotation(var0.lift * var2.be().overrideLever(var2.pt())));
                  break;
               case SLIDE:
                  var1.translate(-var0.lift * ease(var2.be().door(var2.pt())), 0.0F, 0.0F);
                  break;
               case BREAKER:
                  var1.mulPose(Axis.ZP.rotation(var0.lift * ease(var2.be().breakerHandle(var2.pt()))));
                  break;
               case EXTEND:
                  float var22 = var0.px * 3.1F + var0.pz * 1.7F;
                  float var26 = var2.run();
                  float var31 = 0.35F;
                  if (var2.overload() > 0.0F) {
                     var26 = 1.0F;
                     var31 = 0.35F * (1.0F + 3.0F * var2.overload());
                  }

                  var1.translate(0.0F, var0.lift * var26 * (0.5F + 0.5F * Mth.sin(var2.time() * var31 + var22)), 0.0F);
                  break;
               case GAUGE:
                  var1.mulPose(Axis.ZP.rotation(var0.lift * (0.5F - var2.energy()) + 0.03F * var2.run() * Mth.sin(var2.time() * 1.7F)));
                  break;
               case STRAIN:
                  float var21 = var2.be().strainFraction();
                  var1.mulPose(Axis.ZP.rotation(var0.lift * (0.5F - var21) + 0.04F * var21 * var21 * Mth.sin(var2.time() * 3.1F)));
            }

            Pose var24 = var1.last();
            boolean var30 = var2.lod() > 0;
            float[] var33 = var30 ? var0.coarse : var0.baked;
            int[] var34 = var30 ? var0.coarseBox : var0.quadBox;

            int var35 = switch (var2.lod()) {
               case 0 -> var34.length;
               case 1 -> var0.coarseDetailFrom;
               case 2 -> var0.coarseSmallFrom;
               default -> var0.coarseMediumFrom;
            };
            VertexConsumer var11 = var2.lod() < 2 ? LateGlow.bloomOnly() : null;

            for (int var12 = 0; var12 < var35; var12++) {
               MachineModel.Box var13 = (MachineModel.Box)var0.boxes.get(var34[var12]);
               float var14 = shade(var13, var2);
               if (var14 > 0.0F && var13.mat() != 12 && var13.mat() != 14 && var13.mat() != 13) {
                  float var15 = var4 + var13.cy();
                  var14 *= 0.35F + 0.65F * Mth.clamp((var15 - 42.0F) / 16.0F, 0.0F, 1.0F);
               }

               int var38 = -1;
               int var16 = var2.light();
               if (var14 >= 0.0F) {
                  int var17 = Mth.clamp((int)(var14 * 255.0F), 20, 255);
                  boolean var18 = var13.mat() != 12 && var13.mat() != 14 && var13.mat() != 13 && var13.mat() != 11 && var13.mat() != 16 && var13.mat() != 17;
                  var38 = (byte)(var18
                     ? 0xFF000000 | (int)(var17 * 0.86F) << 16 | (int)(var17 * 0.52F) << 8 | var17
                     : 0xFF000000 | var17 << 16 | var17 << 8 | var17);
                  var16 = 15728880;
               }

               if (var11 != null && var14 > 0.15F && var13.mat() != 15) {
                  for (int var39 = 0; var39 < 4; var39++) {
                     int var41 = var12 * 32 + var39 * 8;
                     var11.addVertex(var24.pose(), var33[var41], var33[var41 + 1], var33[var41 + 2]).setColor(var38);
                  }
               }

               for (int var40 = 0; var40 < 4; var40++) {
                  int var42 = var12 * 32 + var40 * 8;
                  var2.vc()
                     .addVertex(var24, var33[var42], var33[var42 + 1], var33[var42 + 2])
                     .setColor(var38)
                     .setUv(var33[var42 + 3], var33[var42 + 4])
                     .setOverlay(var2.overlay())
                     .setLight(var16)
                     .setNormal(var24, var33[var42 + 5], var33[var42 + 6], var33[var42 + 7]);
               }
            }

            if (var0.lights != null) {
               TowerLights.mark(var1.last().pose(), var0.lights);
            }

            for (MachineModel.Node var37 : var0.children) {
               drawNode(var37, var1, var2, var4);
            }

            var1.popPose();
         }
      }
   }

   private static float shade(MachineModel.Box var0, RiftSpireRenderer.Ctx var1) {
      int var2 = var0.mat();
      if (var2 < var1.glowFrom() || var2 == 15 || var2 == 18 || var2 == 20) {
         return -1.0F;
      }

      if (dead(var1.be())) {
         return 0.02F;
      }

      boolean var3 = (int)(var1.time() / (var1.overload() > 0.0F ? Math.max(2.0F, 6.0F - 4.5F * var1.overload()) : 6.0F)) % 2 == 0;

      return switch (var2) {
         case 11 -> 0.3F + 0.7F * var1.charge();
         case 12 -> var1.running() ? (var3 ? 1.0F : 0.3F) : 0.15F;
         case 13 -> var1.energy() >= var0.wy() - 0.01F ? 0.95F : 0.12F;
         case 14 -> var1.fault() ? (var3 ? 1.0F : 0.2F) : 0.08F;
         default -> {
            if (var0.wy() >= 200.0F) {
               float var4 = (var0.wy() - 200.0F - 6.0F) / 51.4F;
               if (!var1.be().hasPower() && var1.meter() <= 0.0F) {
                  yield 0.04F;
               } else if (var1.overload() > 0.0F) {
                  yield var3 ? 1.0F : 0.15F;
               } else if (var4 > var1.meter() + 0.001F) {
                  yield 0.06F;
               } else {
                  float var5 = Mth.clamp(1.0F - (var1.meter() - var4) * 12.0F, 0.0F, 1.0F);
                  float var6 = var1.run() > 0.05F ? Mth.clamp(Mth.sin(var4 * 18.0F - var1.time() * (0.3F + 0.5F * var1.run())), 0.0F, 1.0F) : 0.0F;
                  yield Math.min(1.0F, 0.55F + 0.25F * var6 * var1.run() + var5 * 0.45F * (0.5F + 0.5F * Mth.sin(var1.time() * 0.5F)));
               }
            } else if (var0.wy() >= 100.0F && var1.be().hasPower()) {
               float var7 = var0.wy() - 100.0F;
               float var8 = Mth.sin(var7 * 0.45F - var1.time() * (0.15F + 0.45F * var1.run()));
               float var9 = var8 > 0.0F ? var8 * var8 * var8 * var8 : 0.0F;
               yield Math.min(1.0F, var1.glow() * (0.45F + 0.55F * var9) + 0.5F * var9 * var1.run());
            } else {
               yield var1.glow();
            }
         }
         case 16, 17 -> 0.5F + 0.5F * var1.charge();
      };
   }

   private static boolean dead(RiftSpireBlockEntity var0) {
      return var0.breakerOff() && var0.getState() == State.IDLE;
   }

   private static void board(RiftSpireBlockEntity var0, PoseStack var1, MultiBufferSource var2, boolean var3) {
      if (!dead(var0)) {
         Font var4 = Minecraft.getInstance().font;

         String var5 = switch (var0.getState()) {
            case IDLE -> "idle";
            case RUNUP -> {
               float var6 = var0.progress(0.0F);
               yield var6 < 0.25F ? "spool" : (var6 < 0.55F ? "charge" : (var6 < 0.62F ? "fire" : "tear"));
            }
            case OPEN -> "open";
            case SEAL -> "seal";
            default -> throw new MatchException(null, null);
         };
         MutableComponent var24 = Component.translatable("ui.riftwalk.spire.state." + var5);
         String var8 = var0.getStatus();
         boolean var9 = !var0.isFormed() || var8.endsWith("starved") || var8.endsWith("need_target") || var8.endsWith("need_charge") || var8.endsWith("estop");
         MutableComponent var7;
         if (!var0.isFormed()) {
            var7 = Component.translatable("ui.riftwalk.spire.status.unformed.short", new Object[]{var0.getRingCount(), 169});
         } else if (var9) {
            var7 = Component.translatable(var8);
         } else {
            var7 = Component.translatable("ui.riftwalk.spire.board.charge", new Object[]{(int)(var0.energyFraction() * 100.0F)});
         }

         if (var0.overloading()) {
            boolean var10 = (int)(var0.getLevel().getGameTime() / 5L) % 2 == 0;
            var24 = Component.translatable("ui.riftwalk.spire.state.overload").withStyle(var10 ? ChatFormatting.RED : ChatFormatting.DARK_RED);
            var7 = Component.translatable("ui.riftwalk.spire.board.overload", new Object[]{var0.overloadSecondsLeft()});
            var9 = true;
         } else if (var0.burntOut() && var0.getState() == State.IDLE) {
            var24 = Component.translatable("ui.riftwalk.spire.state.burnt");
            var7 = Component.translatable("ui.riftwalk.spire.board.burnt", new Object[]{var0.burntSecondsLeft()});
            var9 = true;
         }

         MutableComponent var25 = Component.translatable("ui.riftwalk.spire.board.help");
         var1.pushPose();
         var1.translate(0.0, 0.6, 11.0);
         var1.mulPose(Axis.YP.rotationDegrees(180.0F));
         var1.pushPose();
         var1.translate(0.0, 2.55, -0.359);
         float var11 = 0.0105F;
         var1.scale(var11, -var11, var11);
         float var12 = -36.0F;
         var4.drawInBatch(var24, -var4.width(var24) / 2.0F, var12, -3624705, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880);
         var12 += 13.0F;

         for (FormattedCharSequence var14 : var4.split(var7, 240)) {
            if (var12 > 14.0F) {
               break;
            }

            var4.drawInBatch(
               var14, -var4.width(var14) / 2.0F, var12, var9 ? -36752 : -6297345, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880
            );
            var12 += 10.0F;
         }

         if (var0.getState() == State.OPEN && !var0.overloading()) {
            float var27 = var0.strainFraction();
            int var29 = var27 > 0.8F ? -44976 : (var27 > 0.5F ? -20416 : -6297345);
            MutableComponent var15 = Component.translatable("ui.riftwalk.spire.console.strain", new Object[]{(int)(var27 * 100.0F)});
            if (var0.throttle() > 0) {
               var15 = var15.append("   ")
                  .append(
                     Component.translatable("ui.riftwalk.spire.throttle." + var0.throttle())
                        .withStyle(var0.throttle() == 2 ? ChatFormatting.RED : ChatFormatting.GOLD)
                  );
            }

            var4.drawInBatch(var15, -var4.width(var15) / 2.0F, 26.0F, var29, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880);
         }

         var4.drawInBatch(var25, -var4.width(var25) / 2.0F, 40.0F, -7698784, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880);
         var1.popPose();
         var1.pushPose();
         if (var3) {
            var1.scale(0.0F, 0.0F, 0.0F);
         } else {
            var1.translate(0.28, 1.461F, 0.22);
         }

         var1.mulPose(Axis.XP.rotationDegrees(90.0F));
         var1.scale(0.012F, 0.012F, 0.012F);
         var4.drawInBatch("i", -var4.width("i") / 2.0F, -4.0F, -1, false, var1.last().pose(), var2, DisplayMode.POLYGON_OFFSET, 0, 15728880);
         var1.popPose();
         var1.popPose();
         int var28 = var0.clientPortCount();
         boolean var30 = var0.overloading();
         boolean var31 = var0.burntOut() && var0.getState() == State.IDLE;
         boolean var16 = (int)(var0.getLevel().getGameTime() / 5L) % 2 == 0;
         Component[][] var17 = new Component[][]{
            {Component.translatable("ui.riftwalk.spire.console.state"), var24},
            {
                  Component.translatable("ui.riftwalk.spire.console.charge"),
                  Component.literal((int)(var0.energyFraction() * 100.0F) + "%"),
                  Component.translatable("ui.riftwalk.spire.console.in", new Object[]{String.format("%,d", new Object[]{var0.inRate()}), var28})
            },
            {
                  Component.translatable("ui.riftwalk.spire.console.tear"),
                  var30
                     ? Component.translatable("ui.riftwalk.spire.board.overload", new Object[]{var0.overloadSecondsLeft()})
                     : (
                        var31
                           ? Component.translatable("ui.riftwalk.spire.board.burnt", new Object[]{var0.burntSecondsLeft()})
                           : (
                              var0.getState() == State.OPEN
                                 ? Component.translatable("ui.riftwalk.spire.console.open")
                                 : Component.translatable("ui.riftwalk.spire.console.shut")
                           )
                     ),
                  Component.translatable("ui.riftwalk.spire.console.strain", new Object[]{(int)(var0.strainFraction() * 100.0F)})
            }
         };

         for (int var18 = 0; var18 < 3; var18++) {
            var1.pushPose();
            var1.translate(2.405, 1.95, -1.0 + var18);
            var1.mulPose(Axis.YP.rotationDegrees(-90.0F));
            float var19 = 0.0075F;
            var1.scale(var19, -var19, var19);
            float var20 = -32.0F;

            for (int var21 = 0; var21 < var17[var18].length; var21++) {
               int var22 = var21 == 0 ? -7698784 : (var30 && var18 != 1 ? (var16 ? -44976 : -7331808) : (var9 ? -20368 : -6297345));
               List var23 = var4.split(var17[var18][var21], 86);
               if (!var23.isEmpty()) {
                  var4.drawInBatch(
                     (FormattedCharSequence)var23.get(0),
                     -var4.width((FormattedCharSequence)var23.get(0)) / 2.0F,
                     var20,
                     var22,
                     false,
                     var1.last().pose(),
                     var2,
                     DisplayMode.POLYGON_OFFSET,
                     0,
                     15728880
                  );
               }

               var20 += var21 == 0 ? 14.0F : 12.0F;
            }

            var1.popPose();
         }
      }
   }

   private static void linkCable(
      RiftSpireBlockEntity var0, PoseStack var1, VertexConsumer var2, VertexConsumer var3, Vec3 var4, int var5, float var6, float var7
   ) {
      BlockPos var8 = var0.getBlockPos();
      BlockPos var9 = var0.getLink();
      Vec3 var10 = new Vec3(var9.getX() - var8.getX(), var9.getY() - var8.getY() + 0.6, var9.getZ() - var8.getZ());
      Vec3 var11 = new Vec3(var10.x, 0.0, var10.z);
      double var12 = var11.length();
      if (!(var12 < 6.0)) {
         Vec3 var14 = var11.scale(1.0 / var12);
         Vec3 var15 = var14.scale(4.1).add(0.0, 1.2, 0.0);
         int var16 = Mth.clamp((int)(var12 / 1.5), 12, 96);
         double var17 = Math.min(var12 * 0.06, 9.0);
         Vec3[] var19 = new Vec3[var16 + 1];

         for (int var20 = 0; var20 <= var16; var20++) {
            double var21 = (double)var20 / var16;
            var19[var20] = var15.add(var10.subtract(var15).scale(var21)).add(0.0, -var17 * 4.0 * var21 * (1.0 - var21), 0.0);
         }

         Matrix4f var40 = var1.last().pose();
         Pose var41 = var1.last();
         Level var22 = var0.getLevel();
         float var23 = 0.01F;
         float var24 = 0.24F;
         float var25 = 0.255F;
         float var26 = 0.37F;

         for (int var27 = 0; var27 < var16; var27++) {
            Vec3 var28 = var19[var27];
            Vec3 var29 = var19[var27 + 1];
            int var30 = LevelRenderer.getLightColor(
               var22, BlockPos.containing(var28.x + var8.getX() + 0.5, var28.y + var8.getY() + 0.5, var28.z + var8.getZ() + 0.5)
            );
            Vec3 var31 = var29.subtract(var28).normalize();
            Vec3 var32 = var31.cross(new Vec3(0.0, 1.0, 0.0));
            var32 = var32.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var32.normalize();
            Vec3 var33 = var32.cross(var31).normalize();
            float var34 = 0.2F;
            Vec3[] var35 = new Vec3[]{var32.scale(var34), var33.scale(var34), var32.scale(-var34), var33.scale(-var34)};

            for (int var36 = 0; var36 < 4; var36++) {
               Vec3 var37 = var35[var36];
               Vec3 var38 = var35[(var36 + 1) % 4];
               Vec3 var39 = var37.add(var38).normalize();
               cableV(var2, var41, var28.add(var37), var23, var25, var30, var5, var39);
               cableV(var2, var41, var29.add(var37), var23, var26, var30, var5, var39);
               cableV(var2, var41, var29.add(var38), var24, var26, var30, var5, var39);
               cableV(var2, var41, var28.add(var38), var24, var25, var30, var5, var39);
            }

            if (!(var7 < 0.0F)) {
               float var43 = Mth.sin((float)(var27 * 0.5 - var6 * 0.35));
               float var44 = (0.15F + 0.85F * var7) * (var43 > 0.6F ? (var43 - 0.6F) * 2.5F : 0.0F);
               if (var44 > 0.01F) {
                  beamPart(var3, var40, var28.add(0.0, 0.21, 0.0), var29.add(0.0, 0.21, 0.0), var4, 0.22F, new float[]{1.0F, 0.74F, 0.31F}, var44);
               }
            }
         }
      }
   }

   private static void cableV(VertexConsumer var0, Pose var1, Vec3 var2, float var3, float var4, int var5, int var6, Vec3 var7) {
      var0.addVertex(var1, (float)var2.x, (float)var2.y, (float)var2.z)
         .setColor(-1)
         .setUv(var3, var4)
         .setOverlay(var6)
         .setLight(var5)
         .setNormal(var1, (float)var7.x, (float)var7.y, (float)var7.z);
   }

   private static void v(VertexConsumer var0, Matrix4f var1, Vec3 var2, float[] var3, float var4) {
      TwoSided.v(var0, var1, var2, var3, var4);
   }

   private static void billboard(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, float var4, float[] var5, float var6) {
      Vec3 var7 = var2.subtract(var3).normalize();
      Vec3 var8 = var7.cross(new Vec3(0.0, 1.0, 0.0));
      var8 = var8.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var8.normalize();
      Vec3 var9 = var8.cross(var7).normalize();
      float[] var10 = new float[]{0.0F, 0.0F, 0.0F};
      Vec3[] var11 = new Vec3[]{var8.scale(var4), var9.scale(var4), var8.scale(-var4), var9.scale(-var4)};

      for (int var12 = 0; var12 < 4; var12++) {
         Vec3 var13 = var11[var12].add(var11[(var12 + 1) % 4]).scale(0.5);
         v(var0, var1, var2, var5, var6);
         v(var0, var1, var2.add(var11[var12]), var10, 0.0F);
         v(var0, var1, var2.add(var13), var10, 0.0F);
         v(var0, var1, var2.add(var11[(var12 + 1) % 4]), var10, 0.0F);
      }
   }

   private static void beamPart(VertexConsumer var0, Matrix4f var1, Vec3 var2, Vec3 var3, Vec3 var4, float var5, float[] var6, float var7) {
      Vec3 var8 = var3.subtract(var2).normalize();
      Vec3 var9 = var2.add(var3).scale(0.5).subtract(var4);
      Vec3 var10 = var8.cross(var9);
      var10 = var10.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : var10.normalize();
      Vec3 var11 = var10.scale(var5 / 2.0F);
      float[] var12 = new float[]{0.0F, 0.0F, 0.0F};
      v(var0, var1, var2.subtract(var11), var12, 0.0F);
      v(var0, var1, var3.subtract(var11), var12, 0.0F);
      v(var0, var1, var3, var6, var7);
      v(var0, var1, var2, var6, var7);
      v(var0, var1, var2, var6, var7);
      v(var0, var1, var3, var6, var7);
      v(var0, var1, var3.add(var11), var12, 0.0F);
      v(var0, var1, var2.add(var11), var12, 0.0F);
   }

   private static float p0Of(RiftSpireBlockEntity var0, float var1) {
      return var0.progress(var1);
   }

   private static float ease(float var0) {
      var0 = Mth.clamp(var0, 0.0F, 1.0F);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private static double rand(long var0, int var2) {
      return SkyRifts.hash(var0, var2) * 2.0F - 1.0F;
   }

   private static void ringAt(VertexConsumer var0, Matrix4f var1, double var2, float var4, double var5, float var7, float var8, float[] var9, float var10) {
      if (!(var10 <= 0.003F)) {
         int var11 = 32;
         float[] var12 = new float[]{0.0F, 0.0F, 0.0F};

         for (int var13 = 0; var13 < var11; var13++) {
            double var14 = var13 * Math.PI * 2.0 / var11;
            double var16 = (var13 + 1) * Math.PI * 2.0 / var11;
            Vec3 var18 = new Vec3(var2 + Math.cos(var14) * var7, var4, var5 + Math.sin(var14) * var7);
            Vec3 var19 = new Vec3(var2 + Math.cos(var16) * var7, var4, var5 + Math.sin(var16) * var7);
            Vec3 var20 = new Vec3(var2 + Math.cos(var14) * (var7 + var8), var4, var5 + Math.sin(var14) * (var7 + var8));
            Vec3 var21 = new Vec3(var2 + Math.cos(var16) * (var7 + var8), var4, var5 + Math.sin(var16) * (var7 + var8));
            Vec3 var22 = new Vec3(var2 + Math.cos(var14) * (var7 - var8), var4, var5 + Math.sin(var14) * (var7 - var8));
            Vec3 var23 = new Vec3(var2 + Math.cos(var16) * (var7 - var8), var4, var5 + Math.sin(var16) * (var7 - var8));
            v(var0, var1, var22, var12, 0.0F);
            v(var0, var1, var23, var12, 0.0F);
            v(var0, var1, var19, var9, var10);
            v(var0, var1, var18, var9, var10);
            v(var0, var1, var18, var9, var10);
            v(var0, var1, var19, var9, var10);
            v(var0, var1, var21, var12, 0.0F);
            v(var0, var1, var20, var12, 0.0F);
         }
      }
   }

   private static void ringWave(VertexConsumer var0, Matrix4f var1, float var2, float var3, float var4, float var5) {
      int var6 = 64;
      float[] var7 = new float[]{1.0F, 0.76F, 0.34F};
      float[] var8 = new float[]{0.0F, 0.0F, 0.0F};

      for (int var9 = 0; var9 < var6; var9++) {
         double var10 = var9 * Math.PI * 2.0 / var6;
         double var12 = (var9 + 1) * Math.PI * 2.0 / var6;
         Vec3 var14 = new Vec3(Math.cos(var10) * var3, var2, Math.sin(var10) * var3);
         Vec3 var15 = new Vec3(Math.cos(var12) * var3, var2, Math.sin(var12) * var3);
         Vec3 var16 = new Vec3(Math.cos(var10) * (var3 + var4), var2, Math.sin(var10) * (var3 + var4));
         Vec3 var17 = new Vec3(Math.cos(var12) * (var3 + var4), var2, Math.sin(var12) * (var3 + var4));
         Vec3 var18 = new Vec3(Math.cos(var10) * (var3 - var4), var2, Math.sin(var10) * (var3 - var4));
         Vec3 var19 = new Vec3(Math.cos(var12) * (var3 - var4), var2, Math.sin(var12) * (var3 - var4));
         v(var0, var1, var18, var8, 0.0F);
         v(var0, var1, var19, var8, 0.0F);
         v(var0, var1, var15, var7, var5);
         v(var0, var1, var14, var7, var5);
         v(var0, var1, var14, var7, var5);
         v(var0, var1, var15, var7, var5);
         v(var0, var1, var17, var8, 0.0F);
         v(var0, var1, var16, var8, 0.0F);
      }
   }

   public boolean shouldRenderOffScreen(RiftSpireBlockEntity var1) {
      return true;
   }

   public int getViewDistance() {
      return 512;
   }

   public AABB getRenderBoundingBox(RiftSpireBlockEntity var1) {
      BlockPos var2 = var1.getBlockPos();
      AABB var3 = new AABB(
         var2.getX() - 14, var2.getY() - 1, var2.getZ() - 14, var2.getX() + 15, var2.getY() + Math.max(84.0F, var1.riftHeight() + 4.0F), var2.getZ() + 15
      );
      if (var1.getLink() != null) {
         var3 = var3.minmax(new AABB(var1.getLink()).inflate(2.0, 12.0, 2.0));
      }

      return var3;
   }

   private record Ctx(
      VertexConsumer vc,
      int light,
      int overlay,
      int glowFrom,
      float time,
      float glow,
      float charge,
      float energy,
      boolean running,
      boolean fault,
      float deploy,
      float run,
      RiftSpireBlockEntity be,
      float pt,
      float built,
      int lod,
      float meter,
      float overload,
      Set<String> addons,
      float wreckAge,
      float wreckLeft,
      float wreckRise
   ) {
   }
}
