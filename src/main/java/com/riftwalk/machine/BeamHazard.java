package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "riftwalk")
public final class BeamHazard {
   public static final ResourceKey<DamageType> BEAM_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, RiftWalkMod.id("rift_beam"));
   private static final List<BeamHazard.Unmaking> UNMAKING = new ArrayList();
   private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(0.75F, 0.5F, 1.0F), 1.3F);
   private static final DustParticleOptions ASH = new DustParticleOptions(new Vector3f(0.85F, 0.85F, 0.9F), 1.0F);
   private static final int UNMAKE_TICKS = 24;

   private BeamHazard() {
   }

   public static void tick(ServerLevel var0, double var1, double var3, double var5, double var7, double var9, double var11, float var13) {
      if (!(var13 < 0.05F) && !(var7 <= var5) && (Boolean)RiftConfig.get(RiftConfig.BEAM_DAMAGE)) {
         AABB var14 = new AABB(var1 - var11, var5 - 1.0, var3 - var11, var1 + var11, var7 + 1.0, var3 + var11);

         for (Entity var16 : var0.getEntities((Entity)null, var14, var0x -> var0x instanceof LivingEntity || var0x instanceof ItemEntity)) {
            if (!(var16 instanceof Player var17 && (var17.isCreative() || var17.isSpectator()))) {
               double var29 = var16.getX() - var1;
               double var19 = var16.getZ() - var3;
               double var21 = Math.sqrt(var29 * var29 + var19 * var19);
               double var23 = var16.getBbWidth() * 0.5;
               if (!(var21 - var23 > var11) && !(var16.getY() + var16.getBbHeight() < var5) && !(var16.getY() > var7)) {
                  Vec3 var25 = var21 < 0.001 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(var29 / var21, 0.0, var19 / var21);
                  if (var16 instanceof ItemEntity) {
                     var16.setDeltaMovement(var16.getDeltaMovement().add(var25.scale(0.25)).add(0.0, 0.05, 0.0));
                     var16.hasImpulse = true;
                  } else {
                     LivingEntity var26 = (LivingEntity)var16;
                     if (!var26.isDeadOrDying()) {
                        if (var21 - var23 <= var9) {
                           var26.invulnerableTime = 0;
                           float var27 = Math.max(1.2F, var26.getMaxHealth() * 0.055F) * (0.5F + 0.5F * var13);
                           var26.hurt(source(var0), var27);
                           var26.igniteForSeconds(5.0F);
                           if (var0.getGameTime() % 4L == 0L) {
                              var0.sendParticles(
                                 ParticleTypes.END_ROD, var26.getX(), var26.getY() + var26.getBbHeight() * 0.5, var26.getZ(), 3, 0.2, 0.4, 0.2, 0.04
                              );
                           }
                        } else {
                           double var30 = 1.0 - (var21 - var23 - var9) / Math.max(0.1, var11 - var9);
                           if (var30 > 0.5 && var0.random.nextFloat() < 0.15F) {
                              var26.igniteForSeconds(2.0F);
                           }

                           if (var0.getGameTime() % 10L == (var26.getId() & 7)) {
                              var0.playSound(
                                 null,
                                 var26.getX(),
                                 var26.getY() + 1.0,
                                 var26.getZ(),
                                 (SoundEvent)ModSounds.PROJECTOR_ZAP.get(),
                                 SoundSource.BLOCKS,
                                 0.25F + 0.3F * (float)var30,
                                 1.4F + var0.random.nextFloat() * 0.3F
                              );
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static DamageSource source(ServerLevel var0) {
      return new DamageSource(var0.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BEAM_DAMAGE));
   }

   @SubscribeEvent
   public static void onDeath(LivingDeathEvent var0) {
      LivingEntity var1 = var0.getEntity();
      if (var1.level() instanceof ServerLevel var2 && var0.getSource().is(BEAM_DAMAGE)) {
         if ((Boolean)RiftConfig.get(RiftConfig.BEAM_UNMAKING)) {
            var1.setInvisible(true);
            if (!(var1 instanceof Player)) {
               var1.deathTime = 18;
            }

            UNMAKING.add(new BeamHazard.Unmaking(var2, var1.getX(), var1.getY(), var1.getZ(), var1.getBbWidth(), var1.getBbHeight(), (int)var2.getGameTime()));
            var2.playSound(null, var1.getX(), var1.getY() + 1.0, var1.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 1.2F, 0.6F);
            var2.playSound(null, var1.getX(), var1.getY() + 1.0, var1.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.0F, 0.5F);
            var2.playSound(null, var1.getX(), var1.getY() + 1.0, var1.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.0F, 0.5F);
         }
      }
   }

   @SubscribeEvent
   public static void onLevelTick(Post var0) {
      if (var0.getLevel() instanceof ServerLevel var1 && !UNMAKING.isEmpty()) {
         long var24 = var1.getGameTime();
         Iterator var4 = UNMAKING.iterator();

         while (var4.hasNext()) {
            BeamHazard.Unmaking var5 = (BeamHazard.Unmaking)var4.next();
            if (var5.level() == var1) {
               int var6 = (int)(var24 - var5.start());
               if (var6 > 24) {
                  var4.remove();
               } else {
                  float var7 = var6 / 24.0F;
                  double var8 = var5.w() * 0.5;
                  if (var6 < 5) {
                     var1.sendParticles(ParticleTypes.FLASH, var5.x(), var5.y() + var5.h() * 0.5, var5.z(), 1, 0.0, 0.0, 0.0, 0.0);
                     var1.sendParticles(ParticleTypes.END_ROD, var5.x(), var5.y() + var5.h() * 0.5, var5.z(), 10, var8, var5.h() * 0.4, var8, 0.02);
                     var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var5.x(), var5.y() + var5.h() * 0.5, var5.z(), 8, var8, var5.h() * 0.4, var8, 0.15);
                  }

                  double var10 = var5.y() + var5.h() * Mth.clamp(var7 * 1.2F, 0.0F, 1.0F);
                  int var12 = 6 + (int)(var5.w() * var5.h() * 6.0F);

                  for (int var13 = 0; var13 < var12; var13++) {
                     double var14 = var5.x() + (var1.random.nextDouble() - 0.5) * var5.w();
                     double var16 = var5.z() + (var1.random.nextDouble() - 0.5) * var5.w();
                     double var18 = var10 + (var1.random.nextDouble() - 0.2) * var5.h() * 0.3;
                     if (var18 > var5.y() + var5.h()) {
                        var18 = var5.y() + var5.h() * var1.random.nextDouble();
                     }

                     double var20 = (var1.random.nextDouble() - 0.5) * 0.15;
                     double var22 = (var1.random.nextDouble() - 0.5) * 0.15;
                     var1.sendParticles(var13 % 3 == 0 ? ASH : EMBER, var14, var18, var16, 0, var20, 1.0, var22, 0.8 + var1.random.nextDouble());
                     if (var13 % 5 == 0) {
                        var1.sendParticles(ParticleTypes.SMALL_FLAME, var14, var18, var16, 0, var20, 1.0, var22, 0.08);
                     }

                     if (var13 % 4 == 0) {
                        var1.sendParticles(ParticleTypes.END_ROD, var14, var18, var16, 0, var20, 1.0, var22, 0.12);
                     }
                  }

                  var1.sendParticles(ParticleTypes.WHITE_ASH, var5.x(), var5.y() + var5.h(), var5.z(), 6, var8, 0.6, var8, 0.06);
               }
            }
         }
      }
   }

   private record Unmaking(ServerLevel level, double x, double y, double z, float w, float h, int start) {
   }
}
