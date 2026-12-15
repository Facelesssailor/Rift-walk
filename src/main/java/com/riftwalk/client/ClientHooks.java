package com.riftwalk.client;

import com.riftwalk.client.MachineModel.Aux;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.machine.Bubbles;
import com.riftwalk.machine.RiftDestabilizerBlockEntity;
import com.riftwalk.machine.RiftLanceMenu;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.Bubbles.Bubble;
import com.riftwalk.network.LanceStatePayload;
import com.riftwalk.network.OpenRiftScreenPayload;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import com.riftwalk.registry.ModSounds;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

public class ClientHooks {
   private static final Map<BlockPos, ProjectorHumSound> HUMS = new HashMap();
   private static final Map<BlockPos, ProjectorStrainSound> STRAINS = new HashMap();
   private static final Map<BlockPos, DestabHumSound> DESTAB_HUMS = new HashMap();
   /** Per destabilizer: {last shown strength, next crackle time}. */
   private static final Map<BlockPos, float[]> DESTAB_SND = new HashMap();
   private static final Map<BlockPos, long[]> WRECK_FX = new HashMap();
   private static final Map<BlockPos, BitSet> WRECK_LANDED = new HashMap();
   private static final Map<BlockPos, long[]> SPIRE_FX = new HashMap();
   private static final Map<BlockPos, BitSet> SPIRE_LANDED = new HashMap();

   private static Vec3 spireLocal(RiftSpireBlockEntity var0, double var1, double var3, double var5) {
      float var7 = -var0.getFacing().toYRot() * (float) (Math.PI / 180.0);
      Vec3 var8 = new Vec3(var1, var3, var5).yRot(var7);
      return Vec3.atBottomCenterOf(var0.getBlockPos()).add(var8);
   }

   public static void spireWreck(RiftSpireBlockEntity var0) {
      Level var1 = var0.getLevel();
      if (var1 != null) {
         List var2 = RiftSpireRenderer.wrecks();
         RandomSource var3 = var1.random;
         BlockPos var4 = var0.getBlockPos().immutable();
         long[] var5 = (long[])SPIRE_FX.computeIfAbsent(var4, var0x -> new long[]{Long.MIN_VALUE});
         BitSet var6 = (BitSet)SPIRE_LANDED.computeIfAbsent(var4, var0x -> new BitSet());
         if (var5[0] != var0.getBurntAt()) {
            var5[0] = var0.getBurntAt();
            var6.clear();
         }

         float var7 = var0.wreckAge(0.0F);
         float var8 = var0.wreckLeft(0.0F);
         float var9 = 100.0F;
         BlockParticleOption var10 = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());

         for (int var11 = 0; var11 < var2.size(); var11++) {
            float[] var12 = (float[])var2.get(var11);
            float var13 = var12[9] + MachineModel.wreckFall(var12);
            if (!var6.get(var11) && !(var7 < var13)) {
               var6.set(var11);
               if (!(var7 > var13 + 12.0F)) {
                  boolean var14 = Math.abs(var12[4]) > 30.0F;
                  Vec3 var15 = spireLocal(var0, var12[0] + var12[3], Math.max(0.4, var12[1] + var12[4]), var12[2] + var12[5]);
                  var1.playLocalSound(
                     var15.x,
                     var15.y,
                     var15.z,
                     SoundEvents.ANVIL_LAND,
                     SoundSource.BLOCKS,
                     var14 ? 4.0F : 2.0F,
                     var14 ? 0.35F : 0.5F + 0.2F * var3.nextFloat(),
                     false
                  );
                  var1.playLocalSound(
                     var15.x,
                     var15.y,
                     var15.z,
                     var14 ? (SoundEvent)SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.IRON_GOLEM_DAMAGE,
                     SoundSource.BLOCKS,
                     var14 ? 3.0F : 1.0F,
                     var14 ? 0.6F : 0.55F,
                     false
                  );
                  int var16 = var14 ? 60 : 16;
                  double var17 = var14 ? 6.0 : 2.0;

                  for (int var19 = 0; var19 < var16; var19++) {
                     double var20 = var15.x + (var3.nextDouble() - 0.5) * var17;
                     double var22 = var15.z + (var3.nextDouble() - 0.5) * var17;
                     var1.addParticle(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        var20,
                        var15.y,
                        var22,
                        (var3.nextDouble() - 0.5) * 0.12,
                        0.03 + var3.nextDouble() * 0.05,
                        (var3.nextDouble() - 0.5) * 0.12
                     );
                     var1.addParticle(
                        var10, var20, var15.y + 0.3, var22, (var3.nextDouble() - 0.5) * 0.8, var3.nextDouble() * 0.6, (var3.nextDouble() - 0.5) * 0.8
                     );
                     if (var19 % 3 == 0) {
                        var1.addParticle(
                           ParticleTypes.POOF, var20, var15.y + 0.2, var22, (var3.nextDouble() - 0.5) * 0.4, 0.06, (var3.nextDouble() - 0.5) * 0.4
                        );
                     }
                  }
               }
            }
         }

         if (var8 > var9) {
            if (var3.nextInt(2) == 0) {
               Vec3 var24 = spireLocal(var0, (var3.nextDouble() - 0.5) * 3.0, 34.2 + var3.nextDouble(), (var3.nextDouble() - 0.5) * 3.0);
               var1.addParticle(
                  var3.nextInt(3) == 0 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.LARGE_SMOKE, var24.x, var24.y, var24.z, 0.0, 0.06, 0.0
               );
            }

            if (var7 > 50.0F && var3.nextInt(4) == 0) {
               double var25 = var3.nextInt(3);
               Vec3 var31 = var25 == 0.0
                  ? spireLocal(var0, -5.2 - var3.nextDouble() * 8.0, 1.0 + var3.nextDouble() * 5.0, (var3.nextDouble() - 0.5) * 6.0)
                  : (
                     var25 == 1.0
                        ? spireLocal(var0, 6.0 + var3.nextDouble() * 12.0, 2.0 + var3.nextDouble() * 4.0, (var3.nextDouble() - 0.5) * 5.0)
                        : spireLocal(var0, (var3.nextDouble() - 0.5) * 6.0, 2.0 + var3.nextDouble() * 5.0, -6.0 - var3.nextDouble() * 11.0)
                  );
               var1.addParticle(ParticleTypes.LARGE_SMOKE, var31.x, var31.y, var31.z, 0.0, 0.04, 0.0);
            }

            if (var7 > 40.0F && var3.nextInt(14) == 0) {
               Vec3 var26 = var3.nextBoolean()
                  ? spireLocal(var0, (var3.nextDouble() - 0.5) * 5.0, 33.8 + var3.nextDouble(), (var3.nextDouble() - 0.5) * 5.0)
                  : spireLocal(var0, (var3.nextDouble() - 0.5) * 14.0, 0.8 + var3.nextDouble() * 2.0, (var3.nextDouble() - 0.5) * 14.0);

               for (int var29 = 0; var29 < 8; var29++) {
                  var1.addParticle(
                     ParticleTypes.ELECTRIC_SPARK,
                     var26.x,
                     var26.y,
                     var26.z,
                     (var3.nextDouble() - 0.5) * 0.6,
                     var3.nextDouble() * 0.3,
                     (var3.nextDouble() - 0.5) * 0.6
                  );
               }

               var1.playLocalSound(
                  var26.x, var26.y, var26.z, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 1.0F, 1.3F + 0.5F * var3.nextFloat(), false
               );
            }
         } else if (var8 > 0.0F) {
            if (var3.nextInt(2) == 0) {
               Vec3 var27 = spireLocal(var0, (var3.nextDouble() - 0.5) * 14.0, 1.0 + var3.nextDouble() * 4.0, (var3.nextDouble() - 0.5) * 14.0);

               for (int var30 = 0; var30 < 5; var30++) {
                  var1.addParticle(
                     ParticleTypes.ELECTRIC_SPARK,
                     var27.x,
                     var27.y,
                     var27.z,
                     (var3.nextDouble() - 0.5) * 0.4,
                     -var3.nextDouble() * 0.2,
                     (var3.nextDouble() - 0.5) * 0.4
                  );
               }
            }

            if (var1.getGameTime() % 7L == 0L) {
               Vec3 var28 = spireLocal(var0, (var3.nextDouble() - 0.5) * 12.0, 3.0, (var3.nextDouble() - 0.5) * 12.0);
               var1.playLocalSound(
                  var28.x,
                  var28.y,
                  var28.z,
                  var3.nextInt(3) == 0 ? SoundEvents.IRON_GOLEM_REPAIR : SoundEvents.ANVIL_USE,
                  SoundSource.BLOCKS,
                  1.0F,
                  0.9F + 0.6F * var3.nextFloat(),
                  false
               );
            }
         }
      }
   }

   public static void projectorWreck(RiftProjectorBlockEntity var0) {
      Level var1 = var0.getLevel();
      MachineModel var2 = MachineModel.get();
      if (var1 != null && var2 != null) {
         RandomSource var3 = var1.random;
         long[] var4 = (long[])WRECK_FX.computeIfAbsent(var0.getBlockPos().immutable(), var0x -> new long[]{Long.MIN_VALUE, 0L});
         BitSet var5 = (BitSet)WRECK_LANDED.computeIfAbsent(var0.getBlockPos().immutable(), var0x -> new BitSet());
         if (var4[0] != var0.getWreckAt()) {
            var4[0] = var0.getWreckAt();
            var5.clear();
         }

         float var6 = var0.wreckAge(0.0F);
         float var7 = var0.wreckLeft(0.0F);
         float var8 = Math.min(100.0F, var0.wreckTotal() * 0.4F);
         BlockParticleOption var9 = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState());

         for (int var10 = 0; var10 < var2.wrecks.size(); var10++) {
            float[] var11 = (float[])var2.wrecks.get(var10);
            float var12 = var11[9] + MachineModel.wreckFall(var11);
            if (!var5.get(var10) && !(var6 < var12)) {
               var5.set(var10);
               if (!(var6 > var12 + 12.0F)) {
                  boolean var13 = Math.abs(var11[4]) < 3.4F || var10 % 4 == 0;
                  if (var13 || var10 % 2 != 0) {
                     Vec3 var14 = var0.local(var11[0] + var11[3], Math.max(0.3, var11[1] + var11[4]), var11[2] + var11[5]);
                     if (var13) {
                        var1.playLocalSound(var14.x, var14.y, var14.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.8F, 0.45F + 0.3F * var3.nextFloat(), false);
                        var1.playLocalSound(
                           var14.x, var14.y, var14.z, SoundEvents.IRON_GOLEM_DAMAGE, SoundSource.BLOCKS, 1.0F, 0.5F + 0.3F * var3.nextFloat(), false
                        );
                     } else if (var10 % 3 == 0) {
                        var1.playLocalSound(var14.x, var14.y, var14.z, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.4F, 0.5F + 0.4F * var3.nextFloat(), false);
                     }

                     for (int var15 = 0; var15 < (var13 ? 14 : 5); var15++) {
                        double var16 = var14.x + (var3.nextDouble() - 0.5) * 1.6;
                        double var18 = var14.z + (var3.nextDouble() - 0.5) * 1.6;
                        var1.addParticle(
                           ParticleTypes.CAMPFIRE_COSY_SMOKE,
                           var16,
                           var14.y,
                           var18,
                           (var3.nextDouble() - 0.5) * 0.08,
                           0.02 + var3.nextDouble() * 0.04,
                           (var3.nextDouble() - 0.5) * 0.08
                        );
                        var1.addParticle(
                           var9, var16, var14.y + 0.3, var18, (var3.nextDouble() - 0.5) * 0.6, var3.nextDouble() * 0.5, (var3.nextDouble() - 0.5) * 0.6
                        );
                        if (var15 % 3 == 0) {
                           var1.addParticle(
                              ParticleTypes.POOF, var16, var14.y + 0.2, var18, (var3.nextDouble() - 0.5) * 0.3, 0.05, (var3.nextDouble() - 0.5) * 0.3
                           );
                        }
                     }
                  }
               }
            }
         }

         boolean var20 = var7 < var8;
         if (!var20) {
            if (var3.nextInt(3) == 0) {
               Vec3 var21 = var0.local((var3.nextDouble() - 0.5) * 2.0, 5.2 + var3.nextDouble(), (var3.nextDouble() - 0.5) * 9.0);
               var1.addParticle(
                  var3.nextInt(4) == 0 ? ParticleTypes.CAMPFIRE_SIGNAL_SMOKE : ParticleTypes.LARGE_SMOKE, var21.x, var21.y, var21.z, 0.0, 0.04, 0.0
               );
            }

            if (var6 > 40.0F && var3.nextInt(22) == 0) {
               Vec3 var22 = var0.local((var3.nextDouble() - 0.5) * 8.0, 0.6 + var3.nextDouble() * 2.6, (var3.nextDouble() - 0.5) * 12.0);

               for (int var25 = 0; var25 < 8; var25++) {
                  var1.addParticle(
                     ParticleTypes.ELECTRIC_SPARK,
                     var22.x,
                     var22.y,
                     var22.z,
                     (var3.nextDouble() - 0.5) * 0.5,
                     var3.nextDouble() * 0.3,
                     (var3.nextDouble() - 0.5) * 0.5
                  );
               }

               var1.playLocalSound(
                  var22.x, var22.y, var22.z, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 0.7F, 1.4F + 0.5F * var3.nextFloat(), false
               );
            }
         } else {
            if (var3.nextInt(2) == 0) {
               Vec3 var23 = var0.local((var3.nextDouble() - 0.5) * 8.5, 3.6 + var3.nextDouble() * 0.8, (var3.nextDouble() - 0.5) * 12.5);

               for (int var26 = 0; var26 < 5; var26++) {
                  var1.addParticle(
                     ParticleTypes.ELECTRIC_SPARK,
                     var23.x,
                     var23.y,
                     var23.z,
                     (var3.nextDouble() - 0.5) * 0.4,
                     -var3.nextDouble() * 0.2,
                     (var3.nextDouble() - 0.5) * 0.4
                  );
               }
            }

            if (var1.getGameTime() % 9L == 0L) {
               Vec3 var24 = var0.local((var3.nextDouble() - 0.5) * 8.0, 4.0, (var3.nextDouble() - 0.5) * 12.0);
               var1.playLocalSound(
                  var24.x,
                  var24.y,
                  var24.z,
                  var3.nextInt(3) == 0 ? SoundEvents.IRON_GOLEM_REPAIR : SoundEvents.ANVIL_USE,
                  SoundSource.BLOCKS,
                  0.8F,
                  0.9F + 0.6F * var3.nextFloat(),
                  false
               );
            }
         }
      }
   }

   private static final Map<BlockPos, WardHumSound> WARD_HUMS = new HashMap();

   /**
    * 2.153: a Ward Pylon's hum, asked for from its client tick. No more than three loops at once: the three nearest
    * the camera that want one (a ring of eight humming at eight pitches is a beat, not a hum).
    */
   public static void wardHum(com.riftwalk.machine.WardPylonBlockEntity be) {
      Minecraft mc = Minecraft.getInstance();
      SoundManager sm = mc.getSoundManager();
      WARD_HUMS.values().removeIf(h -> h.isStopped() || !sm.isActive(h) && h.started());
      BlockPos pos = be.getBlockPos();
      WardHumSound hum = WARD_HUMS.get(pos);
      if (!WardHumSound.wants(be) || hum != null && !hum.isEnding()) {
         return;
      }
      Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
      double mine = pos.distToCenterSqr(cam);
      int live = 0;
      WardHumSound farthest = null;
      double far = -1.0;
      for (WardHumSound h : WARD_HUMS.values()) {
         if (!h.isEnding()) {
            live++;
            double d = h.at().distToCenterSqr(cam);
            if (d > far) {
               far = d;
               farthest = h;
            }
         }
      }
      if (live >= 3) {
         if (farthest == null || mine >= far) {
            return;
         }
         farthest.fadeOut();
      }
      hum = new WardHumSound(be);
      WARD_HUMS.put(pos.immutable(), hum);
      sm.play(hum);
   }

   private static final Map<Long, GateLoopSound>[] GATE_LOOPS = new Map[GateLoopSound.KINDS];

   /**
    * 2.161: a Rift Gate's client tick: its four loops (pumps, the ring rolling, the field, the open drone), asked for
    * here and not from the renderer, so a gate nobody has looked at yet is still heard. No more than three of one loop
    * at once: the three gates nearest the camera that want it. And the wreck's smoke, off the vanes, while it cools.
    */
   /** 2.163: how fast the Rift Gate's cooling fans should be turning now, 0..1: the power clip's curve "fan" at the gate's real progress. */
   public static float gateFan(com.riftwalk.machine.RiftGateBlockEntity be) {
      return RiftGateRenderer.fanAt(be, be.state() == com.riftwalk.machine.RiftGateBlockEntity.State.RECOVERING ? com.riftwalk.machine.RiftGateBlockEntity.T_POWER : be.power(0.0F));
   }

   public static void gateClient(com.riftwalk.machine.RiftGateBlockEntity be) {
      Minecraft mc = Minecraft.getInstance();
      SoundManager sm = mc.getSoundManager();
      BlockPos pos = be.getBlockPos();
      Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
      for (int kind = 0; kind < GateLoopSound.KINDS; kind++) {
         if (GATE_LOOPS[kind] == null) {
            GATE_LOOPS[kind] = new HashMap<>();
         }
         Map<Long, GateLoopSound> loops = GATE_LOOPS[kind];
         loops.values().removeIf(h -> h.isStopped() || !sm.isActive(h) && h.started());
         GateLoopSound loop = loops.get(pos.asLong());
         if (GateLoopSound.level(be, kind) <= 0.01F || loop != null && !loop.isEnding()) {
            continue;
         }
         double mine = pos.distToCenterSqr(cam);
         int live = 0;
         GateLoopSound farthest = null;
         double far = -1.0;
         for (GateLoopSound h : loops.values()) {
            if (!h.isEnding()) {
               live++;
               double d = h.at().distToCenterSqr(cam);
               if (d > far) {
                  far = d;
                  farthest = h;
               }
            }
         }
         if (live >= 3) {
            if (farthest == null || mine >= far) {
               continue;
            }
            farthest.fadeOut();
         }
         loop = new GateLoopSound(be, kind);
         loops.put(pos.asLong(), loop);
         sm.play(loop);
      }
      Level lv = be.getLevel();
      if (lv != null && be.state() == com.riftwalk.machine.RiftGateBlockEntity.State.BROKEN && StartupFx.level() >= 1) {
         long age = lv.getGameTime() - be.stateAt();
         if (age > 20L && age < com.riftwalk.machine.RiftGateBlockEntity.T_COOL && lv.random.nextInt(age < 300L ? 2 : 6) == 0) {
            // smoke from the vane banks on the outer face of each buttress, thinning as the wreck cools
            net.minecraft.core.Direction f = be.facing();
            BlockPos side = com.riftwalk.machine.GateShape.turn(1, 0, 0, f);
            // 2.170: the supersized gate's vane banks are where its own buttresses put them (13/7 out, up and across)
            double k = be.shape().large ? 13.6 / 7.7 : 1.0;
            double out = (lv.random.nextBoolean() ? 7.7 : -7.7) * k, deep = (lv.random.nextDouble() - 0.5) * 3.0 * k;
            double x = pos.getX() + 0.5 + side.getX() * out + f.getStepX() * deep, z = pos.getZ() + 0.5 + side.getZ() * out + f.getStepZ() * deep;
            lv.addParticle(ParticleTypes.LARGE_SMOKE, x, pos.getY() + (3.0 + lv.random.nextDouble() * 3.5) * k, z, 0.0, 0.03, 0.0);
         }
      }
   }

   private static final Map<BlockPos, LoomHumSound> LOOM_HUMS = new HashMap();

   /** 2.151: keep the Chrono Loom's hum loop going while its rings turn (called from the Loom's client tick). */
   public static void loomHum(com.riftwalk.machine.RiftLoomBlockEntity be) {
      BlockPos pos = be.getBlockPos();
      LoomHumSound hum = LOOM_HUMS.get(pos);
      if (LoomHumSound.wants(be)) {
         SoundManager sm = Minecraft.getInstance().getSoundManager();
         if (hum == null || hum.isStopped() || hum.isEnding() || !sm.isActive(hum)) {
            hum = new LoomHumSound(be);
            LOOM_HUMS.put(pos.immutable(), hum);
            sm.play(hum);
         }
      } else if (hum != null && hum.isStopped()) {
         LOOM_HUMS.remove(pos);
      }
   }

   public static void projectorHum(RiftProjectorBlockEntity var0) {
      BlockPos var1 = var0.getBlockPos();
      ProjectorHumSound var2 = (ProjectorHumSound)HUMS.get(var1);
      SoundManager var3 = Minecraft.getInstance().getSoundManager();
      if (ProjectorHumSound.wants(var0)) {
         if (var2 == null || var2.isStopped() || var2.isEnding() || !var3.isActive(var2)) {
            var2 = new ProjectorHumSound(var0);
            HUMS.put(var1.immutable(), var2);
            var3.play(var2);
         }
      } else if (var2 != null && var2.isStopped()) {
         HUMS.remove(var1);
      }

      ProjectorStrainSound var4 = (ProjectorStrainSound)STRAINS.get(var1);
      if (ProjectorStrainSound.wants(var0)) {
         if (var4 == null || var4.isStopped() || var4.isEnding() || !var3.isActive(var4)) {
            var4 = new ProjectorStrainSound(var0);
            STRAINS.put(var1.immutable(), var4);
            var3.play(var4);
         }
      } else if (var4 != null && var4.isStopped()) {
         STRAINS.remove(var1);
      }
   }

   /**
    * The Rift Destabilizer's sounds (2.104): the looping drone, and one-shots as the field passes each stage on the
    * way up (charging, the beam igniting at the top, the field pouring down over the dome) and on the way down,
    * with random crackles from the core while it holds.
    */
   private static void destabilizerSounds(RiftDestabilizerBlockEntity be, Minecraft mc) {
      BlockPos pos = be.getBlockPos();
      SoundManager sm = mc.getSoundManager();
      DestabHumSound hum = DESTAB_HUMS.get(pos);
      if (DestabHumSound.wants(be)) {
         if (hum == null || hum.isStopped() || hum.isEnding() || !sm.isActive(hum)) {
            hum = new DestabHumSound(be);
            DESTAB_HUMS.put(pos.immutable(), hum);
            sm.play(hum);
         }
      } else if (hum != null && hum.isStopped()) {
         DESTAB_HUMS.remove(pos);
      }
      float[] st = DESTAB_SND.computeIfAbsent(pos.immutable(), k -> new float[]{be.shownStrength(1.0F), 0.0F});
      float now = be.shownStrength(1.0F), was = st[0];
      st[0] = now;
      double x = pos.getX() + 0.5, y = pos.getY() + 4.2, z = pos.getZ() + 0.5;
      var level = mc.level;
      if (was < 0.02F && now >= 0.02F) {
         level.playLocalSound(x, y, z, ModSounds.DESTABILIZER_CHARGE.get(), SoundSource.BLOCKS, 2.2F, 1.0F, false);
      }
      if (was < 0.4F && now >= 0.4F) {
         level.playLocalSound(x, y + 3.0, z, ModSounds.DESTABILIZER_IGNITE.get(), SoundSource.BLOCKS, 4.0F, 1.0F, false);
      }
      if (was < 0.6F && now >= 0.6F) {
         level.playLocalSound(x, y + 6.0, z, ModSounds.DESTABILIZER_POUR.get(), SoundSource.BLOCKS, 4.0F, 1.0F, false);
      }
      if (was >= 0.5F && now < 0.5F) {
         level.playLocalSound(x, y, z, ModSounds.DESTABILIZER_SHUTDOWN.get(), SoundSource.BLOCKS, 2.5F, 1.0F, false);
      }
      float t = (float)level.getGameTime();
      if (now > 0.35F && t >= st[1]) {
         st[1] = t + 18.0F + level.random.nextFloat() * (70.0F - 40.0F * now);
         level.playLocalSound(x + (level.random.nextDouble() - 0.5) * 2.0, y + 1.0, z + (level.random.nextDouble() - 0.5) * 2.0,
            ModSounds.DESTABILIZER_CRACKLE.get(), SoundSource.BLOCKS, 0.5F + 0.6F * now, 0.85F + level.random.nextFloat() * 0.3F, false);
      }
      if (now <= 0.0F && was <= 0.0F && (hum == null || hum.isStopped())) {
         DESTAB_SND.remove(pos);
      }
   }

   public static void destabilizerTick(RiftDestabilizerBlockEntity var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.level != null) {
         destabilizerSounds(var0, var1);
         OverloadClient.note(var0);
      }
      float var2 = var0.shownStrength(1.0F) * var0.fieldSettled(1.0F);
      if (var1.player != null && var1.level != null) {
         glow(var0, var2);
         boolean var3 = var2 > 0.9F && var0.hasField();
         if (var3) {
            Bubbles.clientFeed(
               var1.level, var0.getBlockPos(), new Bubble(var0.getFieldCentre().x, var0.getFieldCentre().y, var0.getFieldCentre().z, var0.getFieldRadius())
            );
         }

         crossings(var0, var3, var1.level);
         splashes(var0, var1.level);
         if (!(var2 < 0.05F) && var0.hasField()) {
            Vec3 var4 = var1.gameRenderer.getMainCamera().getPosition();
            Vec3 var5 = var0.getFieldCentre();
            double var6 = var0.getFieldRadius();
            BubbleLens.feed(var5, var0.getFieldRadius(), var2, var4);
            if (!(var4.distanceToSqr(var5) > var6 * var6)) {
               FieldWarp.feed(var2);
               RandomSource var8 = var1.level.random;

               for (int var9 = 0; var9 < 2; var9++) {
                  if (!(var8.nextFloat() > 0.55F * var2)) {
                     double var10 = var4.x + (var8.nextDouble() - 0.5) * 22.0;
                     double var12 = var4.y + (var8.nextDouble() - 0.6) * 8.0;
                     double var14 = var4.z + (var8.nextDouble() - 0.5) * 22.0;
                     if (!(var5.distanceToSqr(var10, var12, var14) > var6 * var6)) {
                        if (var8.nextInt(6) == 0) {
                           var1.level.addParticle(ParticleTypes.END_ROD, var10, var12, var14, 0.0, 0.012 + var8.nextDouble() * 0.02, 0.0);
                        } else {
                           var1.level
                              .addParticle(
                                 ParticleTypes.REVERSE_PORTAL,
                                 var10,
                                 var12,
                                 var14,
                                 (var8.nextDouble() - 0.5) * 0.01,
                                 0.03 + var8.nextDouble() * 0.05,
                                 (var8.nextDouble() - 0.5) * 0.01
                              );
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void splashes(RiftDestabilizerBlockEntity var0, ClientLevel var1) {
      double[] var2 = var0.cascadeState;
      if (var2 != null && var0.hasField()) {
         double var3 = var2[3];
         double var5 = var0.lastPour;
         var0.lastPour = var3;
         if (!(var5 < 0.0) && !(var3 <= var5)) {
            Vec3 var7 = var0.getFieldCentre();
            double var8 = var0.getFieldRadius();
            double var10 = var7.y - 4.0;
            Vec3 var12 = new Vec3(var2[0], var2[1], var2[2]);
            int var13 = (int)var0.getBlockPos().asLong() * 31 + (int)(var0.getBlockPos().asLong() >> 32);
            Cascade var14 = new Cascade(var12, var8, var7.y - var10, var5, var13);
            Cascade var15 = new Cascade(var12, var8, var7.y - var10, var3, var13);
            double var16 = Math.sqrt(Math.max(0.0, var8 * var8 - (var7.y - var10) * (var7.y - var10)));
            RandomSource var18 = var1.random;
            boolean var19 = false;

            for (int var20 = 0; var20 < 48; var20++) {
               double var21 = var18.nextDouble() * Math.PI * 2.0;
               Vec3 var23 = new Vec3(var7.x + Math.cos(var21) * var16, var10, var7.z + Math.sin(var21) * var16);
               Vec3 var24 = var23.subtract(var7).normalize();
               if (var15.reached(var24) && !var14.reached(var24)) {
                  int var25 = var1.getHeight(Types.MOTION_BLOCKING, Mth.floor(var23.x), Mth.floor(var23.z));
                  double var26 = Math.abs(var25 - var10) < 8.0 ? var25 : var10;

                  for (int var28 = 0; var28 < 5; var28++) {
                     var1.addParticle(
                        ParticleTypes.END_ROD,
                        var23.x,
                        var26 + 0.2,
                        var23.z,
                        (var18.nextDouble() - 0.5) * 0.12,
                        0.05 + var18.nextDouble() * 0.12,
                        (var18.nextDouble() - 0.5) * 0.12
                     );
                  }

                  var1.addParticle(ParticleTypes.FALLING_OBSIDIAN_TEAR, var23.x, var26 + 1.2, var23.z, 0.0, 0.0, 0.0);
                  var19 = true;
               }
            }

            if (var19 && var1.getGameTime() % 3L == 0L) {
               Vec3 var29 = new Vec3(var7.x, var10, var7.z);
               var1.playLocalSound(
                  var29.x, var29.y + 1.0, var29.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5F, 0.6F + 0.3F * var18.nextFloat(), false
               );
            }
         }
      } else {
         var0.lastPour = -1.0;
      }
   }

   private static void crossings(RiftDestabilizerBlockEntity var0, boolean var1, ClientLevel var2) {
      long var3 = var2.getGameTime();
      var0.crossRipples.removeIf(var2x -> (float)var3 - var2x[3] > 40.0F);
      if (!var1) {
         var0.clientSides.clear();
      } else {
         Vec3 var5 = var0.getFieldCentre();
         double var6 = var0.getFieldRadius();

         for (Player var9 : var2.players()) {
            if (!var9.isSpectator()) {
               Vec3 var10 = var9.position().add(0.0, var9.getBbHeight() / 2.0F, 0.0);
               double var11 = var10.distanceToSqr(var5);
               if (var11 > (var6 + 6.0) * (var6 + 6.0)) {
                  var0.clientSides.remove(var9.getUUID());
               } else {
                  boolean var13 = var11 < var6 * var6;
                  Boolean var14 = (Boolean)var0.clientSides.put(var9.getUUID(), var13);
                  if (var14 != null && var14 != var13 && var0.crossRipples.size() <= 12) {
                     Vec3 var15 = var10.subtract(var5).normalize();
                     var0.crossRipples.add(new float[]{(float)var15.x, (float)var15.y, (float)var15.z, (float)var3});
                  }
               }
            }
         }
      }
   }

   public static void lanceState(LanceStatePayload var0) {
      if (Minecraft.getInstance().screen instanceof RiftLanceScreen var1 && ((RiftLanceMenu)var1.getMenu()).getPos().equals(var0.pos())) {
         var1.update(var0);
      }
   }

   public static void openRiftScreen(OpenRiftScreenPayload var0) {
      Minecraft var1 = Minecraft.getInstance();
      if (var1.player != null) {
         var1.setScreen(new RiftCoordinateScreen(var0));
      }
   }

   private static void glow(RiftDestabilizerBlockEntity var0, float var1) {
      Aux var2 = MachineModel.aux(RiftDestabilizerRenderer.MODEL);
      double var3 = var2 != null ? var2.core()[1] : 2.5;
      BlockPos var5 = var0.getBlockPos();
      float var6 = Math.max(var0.openAmount(1.0F) * 0.6F, Math.max(var0.beamAmount(1.0F), var0.runAmount(1.0F) * 0.5F));
      Glows.want(
         "core:" + var5.asLong(),
         new Glows.Glow(var5.getX() + 0.5, var5.getY() + var3, var5.getZ() + 0.5, 10.0F + 8.0F * var0.beamAmount(1.0F), 0.72F, 0.45F, 1.0F, 1.6F * var6)
      );
      if (var1 > 0.05F && var0.hasField()) {
         Vec3 var7 = var0.getFieldCentre();
         float var8 = var0.getFieldRadius();
         Glows.want("field:" + var5.asLong(), new Glows.Glow(var7.x, var7.y, var7.z, var8 * 1.05F, 0.55F, 0.38F, 1.0F, 0.35F * var1));
      }
   }
}
