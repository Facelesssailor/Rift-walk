package com.riftwalk.travel;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.entity.RiftEntity;
import com.riftwalk.network.OpenRiftScreenPayload;
import com.riftwalk.network.RiftDestinationPayload;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.util.CameraShakeData;
import io.redspace.ironsspellbooks.api.util.CameraShakeManager;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import io.redspace.ironsspellbooks.particle.BlastwaveParticleOptions;
import io.redspace.ironsspellbooks.particle.ShockwaveParticleOptions;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.common.Tags.EntityTypes;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

@EventBusSubscriber(modid = "riftwalk")
public class RiftTravelManager {
   private static final int PROMPT_TIMEOUT = 1200;
   private static final int LANDING_MAX_TICKS = 300;
   private static final double[] GRAND_EJECT_BACK_TRIES = new double[]{20.0, 14.0, 8.0, 0.0};
   private static final ResourceLocation FLIGHT_MODIFIER = RiftWalkMod.id("rift_flight");
   private static final Vector3f RIFT_PURPLE = new Vector3f(0.8F, 0.3F, 1.0F);
   private static final Vector3f RIFT_CYAN = new Vector3f(0.5F, 0.8F, 1.0F);
   private static final Vector3f RIFT_GOLD = new Vector3f(1.0F, 0.78F, 0.3F);
   private static final Vector3f RIFT_WHITE = new Vector3f(1.0F, 0.97F, 0.85F);
   private static final Map<UUID, RiftTravelManager.Pending> PENDING = new HashMap();
   private static final Map<UUID, RiftTravelManager.Journey> JOURNEYS = new HashMap();
   private static final Set<UUID> SELF_TELEPORTING = new HashSet();
   private static final Map<UUID, Long> LAST_CROUCH = new HashMap();
   private static final int CROUCH_GRACE = 60;

   public static boolean isBusy(ServerPlayer var0) {
      RiftTravelManager.Journey var1 = (RiftTravelManager.Journey)JOURNEYS.get(var0.getUUID());
      return var1 != null && var1.phase != RiftTravelManager.Phase.LANDING && var1.phase != RiftTravelManager.Phase.AFTERMATH;
   }

   public static void beginDestinationPrompt(ServerPlayer var0, AbstractSpell var1, int var2, CastSource var3, int var4) {
      beginDestinationPrompt(var0, var1, var2, var3, var4, RiftStyle.NORMAL);
   }

   public static void beginDestinationPrompt(ServerPlayer var0, AbstractSpell var1, int var2, CastSource var3, int var4, RiftStyle var5) {
      VisitedDimensions.markVisited(var0, var0.level().dimension());
      PENDING.put(var0.getUUID(), new RiftTravelManager.Pending(var1, var2, var3, var4, var0.serverLevel().getGameTime() + 1200L, var5));
      boolean var6 = !paysMana(var0, var3);
      PacketDistributor.sendToPlayer(
         var0,
         new OpenRiftScreenPayload(
            var4,
            RiftConfig.<Integer>get(RiftConfig.MANA_PER_1000_BLOCKS),
            RiftConfig.<Integer>get(RiftConfig.CROSS_DIMENSION_MANA),
            var6,
            var5.grand,
            VisitedDimensions.destinationsFor(var0)
         ),
         new CustomPacketPayload[0]
      );
   }

   public static void handleDestination(ServerPlayer var0, RiftDestinationPayload var1) {
      RiftTravelManager.Pending var2 = (RiftTravelManager.Pending)PENDING.remove(var0.getUUID());
      if (var2 != null) {
         ServerLevel var3 = var0.serverLevel();
         if (var3.getGameTime() > var2.expiresAt()) {
            fail(var0, "ui.riftwalk.error.expired");
         } else if (!var1.confirmed()) {
            refund(var0, var2);
            var0.displayClientMessage(Component.translatable("ui.riftwalk.cancelled").withStyle(ChatFormatting.LIGHT_PURPLE), true);
         } else if (Double.isFinite(var1.x()) && Double.isFinite(var1.y()) && Double.isFinite(var1.z())) {
            ResourceKey var4 = ResourceKey.create(Registries.DIMENSION, var1.dimension());
            ServerLevel var5 = var0.server.getLevel(var4);
            if (var5 != null && VisitedDimensions.isAllowedDestination(var0, var4)) {
               boolean var6 = var5 != var3;
               Vec3 var7 = new Vec3(Math.floor(var1.x()) + 0.5, Math.floor(var1.y()), Math.floor(var1.z()) + 0.5);
               double var8 = RiftCost.distance(var0.position(), var3.dimensionType().coordinateScale(), var5.dimensionType().coordinateScale(), var7);
               if (var8 > var2.maxRange() + 1) {
                  refund(var0, var2);
                  fail(var0, "ui.riftwalk.error.too_far");
               } else if (!var5.getWorldBorder().isWithinBounds(BlockPos.containing(var7))) {
                  refund(var0, var2);
                  fail(var0, "ui.riftwalk.error.outside_border");
               } else {
                  int var10 = RiftCost.extraMana(
                     var8, var6, RiftConfig.<Integer>get(RiftConfig.MANA_PER_1000_BLOCKS), RiftConfig.<Integer>get(RiftConfig.CROSS_DIMENSION_MANA)
                  );
                  MagicData var11 = MagicData.getPlayerMagicData(var0);
                  boolean var12 = paysMana(var0, var2.castSource());
                  if (var12 && var10 > 0 && var11.getMana() < var10) {
                     refund(var0, var2);
                     var0.displayClientMessage(Component.translatable("ui.riftwalk.error.mana", new Object[]{var10}).withStyle(ChatFormatting.RED), true);
                  } else {
                     Vec3 var13 = findSafeDestination(var5, var7, var0);
                     if (var13 == null) {
                        refund(var0, var2);
                        fail(var0, "ui.riftwalk.error.no_space");
                     } else if (!RiftCompat.canEnter(var0, var5, BlockPos.containing(var13))) {
                        refund(var0, var2);
                        fail(var0, "ui.riftwalk.error.claimed");
                     } else {
                        if (var12 && var10 > 0) {
                           var11.setMana(var11.getMana() - var10);
                           PacketDistributor.sendToPlayer(var0, new SyncManaPacket(var11), new CustomPacketPayload[0]);
                        }

                        double var14 = 0.0;
                        double var16 = 0.0;
                        if (var2.style().grand) {
                           Vec3 var18 = Vec3.directionFromRotation(0.0F, var0.getYRot()).scale(-1.0);

                           for (double var22 : GRAND_EJECT_BACK_TRIES) {
                              Vec3 var24 = var13.add(var18.scale(var22));
                              var5.getChunk(BlockPos.containing(var24));
                              if (hasRoom(var5, var24, var0) && (!(var22 > 0.0) || RiftCompat.canEnter(var0, var5, BlockPos.containing(var24)))) {
                                 double var25 = openSkyAbove(var5, var24, var0);
                                 Vec3 var27 = var24.add(0.0, RiftEntity.halfHeight(true) + 0.6 + var25 - 0.8 + 0.9, 0.0);
                                 if (var22 == 0.0 || bodyPathClear(var5, var0, var27, var13.add(0.0, 1.5, 0.0))) {
                                    var16 = var22;
                                    var14 = var25;
                                    break;
                                 }
                              }
                           }
                        }

                        startJourney(var0, var4, var13, var6, var2.style(), var14, var16);
                     }
                  }
               }
            } else {
               refund(var0, var2);
               fail(var0, "ui.riftwalk.error.dimension");
            }
         } else {
            refund(var0, var2);
         }
      }
   }

   private static double openSkyAbove(ServerLevel var0, Vec3 var1, ServerPlayer var2) {
      double var3 = 0.0;

      for (int var5 = 1; var5 <= 14 && hasRoom(var0, var1.add(0.0, var5, 0.0), var2); var5++) {
         var3 = var5;
      }

      return Math.max(0.0, Math.min(10.0, var3 - 3.0));
   }

   private static void startJourney(ServerPlayer var0, ResourceKey<Level> var1, Vec3 var2, boolean var3, RiftStyle var4, double var5, double var7) {
      ServerLevel var9 = var0.serverLevel();
      float var10 = var0.getYRot();
      Vec3 var11 = findRiftSpot(var9, var0, var4, var10);
      RiftTravelManager.Journey var12 = new RiftTravelManager.Journey(var1, var2, var10, var4, var5);
      var12.exitBack = var7;
      var12.crossDim = var3;
      var12.originCenter = var11;
      if (!var4.grand) {
         RiftEntity var13 = RiftEntity.create(var9, var11, var10, false, var3, false);
         var9.addFreshEntity(var13);
         var12.originRift = var13;
      }

      AttributeInstance var14 = var0.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
      if (var14 != null) {
         var14.addOrUpdateTransientModifier(new AttributeModifier(FLIGHT_MODIFIER, 1.0, Operation.ADD_VALUE));
      }

      var0.stopRiding();
      JOURNEYS.put(var0.getUUID(), var12);
      if (var4.grand) {
         var9.playSound(null, var0.getX(), var0.getY(), var0.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 2.5F, 0.5F);
         var9.playSound(null, var11.x, var11.y, var11.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 3.0F, 0.5F);
      } else {
         var0.setNoGravity(true);
         strikeVisualLightning(var9, var11.add(0.0, 2.4F, 0.0));
         MagicManager.spawnParticles(var9, new ShockwaveParticleOptions(RIFT_PURPLE, -2.5F, true), var11.x, var11.y, var11.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         MagicManager.spawnParticles(
            var9, new BlastwaveParticleOptions(RIFT_PURPLE, 5.0F), var0.getX(), var0.getY() + 0.15, var0.getZ(), 1, 0.0, 0.0, 0.0, 0.0, true
         );
         CameraShakeManager.addCameraShake(new CameraShakeData(var9, 30, var11, 24.0F));
         var9.playSound(null, var0.getX(), var0.getY(), var0.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.5F, 0.6F);
         var9.playSound(null, var11.x, var11.y, var11.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 2.0F, 0.7F);
      }
   }

   @SubscribeEvent
   public static void onServerTick(Post var0) {
      long var1 = var0.getServer().overworld().getGameTime();

      for (ServerPlayer var4 : var0.getServer().getPlayerList().getPlayers()) {
         if (var4.isShiftKeyDown() || var4.isCrouching()) {
            LAST_CROUCH.put(var4.getUUID(), var1);
         }
      }

      if (var1 % 1200L == 0L) {
         LAST_CROUCH.values().removeIf(var2 -> var1 - var2 > 60L);
      }

      if (!JOURNEYS.isEmpty() || !PENDING.isEmpty()) {
         PENDING.entrySet().removeIf(var1x -> {
            ServerPlayer var2 = var0.getServer().getPlayerList().getPlayer((UUID)var1x.getKey());
            return var2 == null || var2.serverLevel().getGameTime() > ((RiftTravelManager.Pending)var1x.getValue()).expiresAt() + 20L;
         });
         Iterator var7 = JOURNEYS.entrySet().iterator();

         while (var7.hasNext()) {
            Entry var8 = (Entry)var7.next();
            ServerPlayer var5 = var0.getServer().getPlayerList().getPlayer((UUID)var8.getKey());
            RiftTravelManager.Journey var6 = (RiftTravelManager.Journey)var8.getValue();
            if (var5 != null && var5.isAlive()) {
               var6.phaseTicks++;
               var5.fallDistance = 0.0F;
               if (tickJourney(var5, var6)) {
                  restorePlayer(var5, var6);
                  var7.remove();
               }
            } else {
               cleanupRifts(var6);
               var7.remove();
            }
         }
      }
   }

   private static boolean tickJourney(ServerPlayer var0, RiftTravelManager.Journey var1) {
      ServerLevel var2 = var0.serverLevel();
      switch (var1.phase) {
         case GATHER:
            grandGatherTick(var2, var0, var1);
            if (var1.phaseTicks >= var1.style.gatherTicks) {
               Vec3 var15 = var1.originCenter != null ? var1.originCenter : var0.position().add(0.0, var1.style.heightAboveFeet, 0.0);
               RiftEntity var18 = RiftEntity.create(var2, var15, var1.yaw, false, var1.crossDim, true);
               var2.addFreshEntity(var18);
               var1.originRift = var18;
               var0.setNoGravity(true);
               grandOpening(var2, var0, var15);
               var1.next(RiftTravelManager.Phase.RISE);
            }
            break;
         case RISE:
            float var14 = (float)var1.phaseTicks / var1.style.riseTicks;
            double var17 = 0.02 + var1.style.riseAccel * var14;
            double var6 = Math.sin(var1.phaseTicks * 0.35) * 0.02;
            push(var0, new Vec3(var6, var17, -var6));
            vortex(var2, var0.position().add(0.0, 0.9, 0.0), var1.phaseTicks, 1.6 - var14 * 0.6, 3);
            if (var1.phaseTicks % 2 == 0) {
               var2.sendParticles(ParticleTypes.END_ROD, var0.getX(), var0.getY(), var0.getZ(), 3, 0.25, 0.0, 0.25, 0.03);
            }

            if (var1.originRift != null) {
               dragNearby(var2, var0, var1.originRift, 0.05);
            }

            if (var1.phaseTicks % 12 == 0) {
               var2.playSound(null, var0.getX(), var0.getY(), var0.getZ(), SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 1.2F, 0.5F + var14);
            }

            if (var1.style.grand) {
               grandRiseTick(var2, var0, var1);
            }

            if (var1.phaseTicks >= var1.style.riseTicks) {
               var1.next(RiftTravelManager.Phase.PULL);
               var2.playSound(null, var0.getX(), var0.getY(), var0.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 1.5F, 0.6F);
               var2.playSound(null, var0.getX(), var0.getY(), var0.getZ(), SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, 1.0F, 1.4F);
            }
            break;
         case PULL:
            Vec3 var13 = var1.originRift != null ? var1.originRift.getCenter() : var0.position().add(0.0, 2.0, 0.0);
            Vec3 var16 = var13.subtract(var0.getBoundingBox().getCenter());
            double var19 = var16.length();
            double var20 = Math.min(var19, var1.style.pullBase + var1.phaseTicks * var1.style.pullAccel);
            if (!var1.phasing) {
               if (var19 < var1.bestDist - 0.05) {
                  var1.bestDist = var19;
                  var1.stallTicks = 0;
               } else if (++var1.stallTicks >= 5) {
                  var1.phasing = true;
               }
            }

            if (var1.phasing) {
               Vec3 var9 = var0.position().add(var16.normalize().scale(Math.min(var19, Math.max(0.5, var20))));
               var0.connection.teleport(var9.x, var9.y, var9.z, var0.getYRot(), var0.getXRot());
               var0.setDeltaMovement(Vec3.ZERO);
            } else {
               push(var0, var16.normalize().scale(var20));
            }

            vortex(var2, var0.getBoundingBox().getCenter(), var1.phaseTicks * 2, 1.0, 4);

            for (int var21 = 0; var21 < 6; var21++) {
               double var23 = var2.random.nextDouble();
               Vec3 var12 = var0.getBoundingBox().getCenter().add(var16.scale(var23));
               var2.sendParticles(ParticleHelper.UNSTABLE_ENDER, var12.x, var12.y, var12.z, 1, 0.1, 0.1, 0.1, 0.0);
            }

            var2.sendParticles(ParticleTypes.PORTAL, var0.getX(), var0.getY() + 1.0, var0.getZ(), 16, 0.5, 0.7, 0.5, 0.6);
            if (var1.originRift != null) {
               dragNearby(var2, var0, var1.originRift, 0.12);
               if (var1.phaseTicks % 8 == 0) {
                  Vec3 var22 = var1.originRift.getCenter();
                  MagicManager.spawnParticles(
                     var2, new ShockwaveParticleOptions(RIFT_PURPLE, 1.6F, true), var22.x, var22.y, var22.z, 1, 0.0, 0.0, 0.0, 0.0, true
                  );
               }
            }

            if (var1.style.grand) {
               grandPullTick(var2, var0, var1, var13);
            }

            if (var19 < 0.8 || var1.phaseTicks >= var1.style.pullMaxTicks) {
               enterRift(var0, var1);
            }
            break;
         case TRANSIT:
            Vec3 var3 = holdPoint(var1);
            var0.connection.teleport(var3.x, var3.y, var3.z, var1.yaw, 0.0F);
            var0.setDeltaMovement(Vec3.ZERO);
            if (var1.exitRift != null) {
               Vec3 var4 = var1.exitRift.getCenter();
               double var5 = 3.0 * var1.exitRiftScale() * (1.0 - (double)var1.phaseTicks / var1.style.transitTicks) + 0.4;

               for (int var7 = 0; var7 < 8; var7++) {
                  double var8 = var2.random.nextDouble() * (float) (Math.PI * 2);
                  double var10 = (var2.random.nextDouble() - 0.5) * Math.PI;
                  var2.sendParticles(
                     ParticleTypes.END_ROD,
                     var4.x + Math.cos(var8) * Math.cos(var10) * var5,
                     var4.y + Math.sin(var10) * var5 * 1.4,
                     var4.z + Math.sin(var8) * Math.cos(var10) * var5,
                     1,
                     0.0,
                     0.0,
                     0.0,
                     0.0
                  );
               }

               if (var1.phaseTicks == var1.style.transitTicks - 8) {
                  var2.playSound(null, var4.x, var4.y, var4.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 2.0F, 1.1F);
               }
            }

            if (var1.style.grand) {
               grandTransitTick(var2, var1);
            }

            if (var1.phaseTicks >= var1.style.transitTicks) {
               eject(var0, var1);
            }
            break;
         case EJECT:
            if (var1.phaseTicks % 3 == 0) {
               var2.sendParticles(ParticleTypes.REVERSE_PORTAL, var0.getX(), var0.getY() + 1.0, var0.getZ(), 8, 0.2, 0.4, 0.2, 0.05);
            }

            if (var1.style.grand && !var1.impactDone) {
               if (!var0.onGround() && !var0.isInWater() && !var0.isInLava()) {
                  var2.sendParticles(ParticleTypes.FLAME, var0.getX(), var0.getY() + 0.8, var0.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
                  var2.sendParticles(ParticleTypes.END_ROD, var0.getX(), var0.getY() + 0.8, var0.getZ(), 6, 0.2, 0.4, 0.2, 0.05);
                  var2.sendParticles(ParticleTypes.LARGE_SMOKE, var0.getX(), var0.getY() + 1.2, var0.getZ(), 4, 0.3, 0.3, 0.3, 0.01);
               } else {
                  grandImpact(var2, var0, var1);
               }
            }

            if (!var1.style.grand && var1.phaseTicks >= var1.style.ejectHoldTicks && var1.exitRift != null) {
               var1.exitRift.close();
               var1.exitRift = null;
            }

            if (var1.phaseTicks >= var1.style.ejectHoldTicks) {
               var1.next(RiftTravelManager.Phase.LANDING);
            }
            break;
         case LANDING:
            if (!var0.onGround() && !var0.isInWater() && !var0.isInLava() && var1.phaseTicks <= 300) {
               break;
            }

            if (var1.style.grand) {
               if (!var1.impactDone) {
                  grandImpact(var2, var0, var1);
               }

               var1.next(RiftTravelManager.Phase.AFTERMATH);
               return false;
            }

            return true;
         case AFTERMATH:
            grandAftermathTick(var2, var1);
            if (var1.phaseTicks >= var1.style.aftermathTicks) {
               return true;
            }
      }

      return false;
   }

   private static void enterRift(ServerPlayer var0, RiftTravelManager.Journey var1) {
      ServerLevel var2 = var0.serverLevel();
      Vec3 var3 = var0.getBoundingBox().getCenter();
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 2.0F, 0.5F);
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1.5F, 0.5F);
      var2.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8F, 1.6F);
      var2.sendParticles(ParticleTypes.REVERSE_PORTAL, var3.x, var3.y, var3.z, 120, 0.3, 0.5, 0.3, 0.6);
      var2.sendParticles(ParticleTypes.FLASH, var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      var2.sendParticles(ParticleTypes.EXPLOSION, var3.x, var3.y, var3.z, 3, 0.4, 0.4, 0.4, 0.0);
      MagicManager.spawnParticles(var2, new ShockwaveParticleOptions(RIFT_PURPLE, -4.0F, true), var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      CameraShakeManager.addCameraShake(new CameraShakeData(var2, 20, var3, 20.0F));
      if (var1.originRift != null) {
         var1.originRift.close();
         var1.originRift = null;
      }

      var0.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, var1.style.transitTicks + 14, 0, false, false, false));
      var0.addEffect(new MobEffectInstance(MobEffects.CONFUSION, var1.style.transitTicks + 40, 0, false, false, false));
      var0.setInvisible(true);
      ServerLevel var4 = var0.server.getLevel(var1.destDim);
      if (var4 == null) {
         var4 = var2;
      }

      boolean var5 = var4 != var2;
      List var6 = var1.style.grand && RiftConfig.<Boolean>get(RiftConfig.GRAND_CARRY_PETS) ? findPets(var2, var0) : List.of();
      List var7 = var1.style.grand && RiftConfig.<Boolean>get(RiftConfig.GRAND_CARRY_PARTY) ? findPartyPassengers(var2, var0, var1) : List.of();
      if (var1.style.grand) {
         var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 2.5F, 0.6F);
         MagicManager.spawnParticles(var2, new ShockwaveParticleOptions(RIFT_GOLD, -7.0F, true), var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         CameraShakeManager.addCameraShake(new CameraShakeData(var2, 30, var3, 36.0F));
      }

      Vec3 var8 = holdPoint(var1);
      SELF_TELEPORTING.add(var0.getUUID());

      try {
         var0.teleportTo(var4, var8.x, var8.y, var8.z, var1.yaw, 0.0F);
      } finally {
         SELF_TELEPORTING.remove(var0.getUUID());
      }

      var0.setNoGravity(true);
      var0.setDeltaMovement(Vec3.ZERO);
      var0.hurtMarked = true;
      Vec3 var9 = exitCenter(var1);
      RiftEntity var10 = RiftEntity.create(var4, var9, var1.yaw, true, var5, var1.style.grand);
      var4.addFreshEntity(var10);
      var1.exitRift = var10;
      strikeVisualLightning(var4, var9.add(0.0, RiftEntity.halfHeight(var1.style.grand), 0.0));
      CameraShakeManager.addCameraShake(new CameraShakeData(var4, 25, var9, var1.style.grand ? 40.0F : 24.0F));
      if (var1.style.grand) {
         strikeVisualLightning(var4, var1.destination);

         for (TamableAnimal var12 : (java.lang.Iterable<TamableAnimal>)(Object)(var6)) {
            carryPet(var12, var4, var1);
         }

         for (ServerPlayer var16 : (java.lang.Iterable<ServerPlayer>)(Object)(var7)) {
            carryPartyMember(var16, var0, var4, var1);
         }
      }

      var1.next(RiftTravelManager.Phase.TRANSIT);
   }

   private static void eject(ServerPlayer var0, RiftTravelManager.Journey var1) {
      ServerLevel var2 = var0.serverLevel();
      var0.setInvisible(false);
      var0.removeEffect(MobEffects.BLINDNESS);
      var0.setNoGravity(false);
      Vec3 var3 = Vec3.directionFromRotation(0.0F, var1.yaw);
      Vec3 var4;
      if (!var1.style.grand) {
         var4 = var3.scale(1.15).add(0.0, 0.55, 0.0);
      } else if (var1.exitBack > 0.0) {
         var4 = var3.scale(0.6 + var1.exitBack * 0.09).add(0.0, 0.35, 0.0);
      } else {
         var4 = var3.scale(0.7).add(0.0, -1.1, 0.0);
      }

      var0.setDeltaMovement(var4);
      var0.hurtMarked = true;
      Vec3 var5 = var0.getBoundingBox().getCenter();
      Vec3 var6 = var1.destination;
      var2.playSound(null, var5.x, var5.y, var5.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0F, 1.0F);
      var2.playSound(null, var5.x, var5.y, var5.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.5F, 1.2F);
      var2.playSound(null, var5.x, var5.y, var5.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.5F, 0.6F);
      var2.sendParticles(ParticleTypes.SONIC_BOOM, var5.x + var3.x, var5.y, var5.z + var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      var2.sendParticles(ParticleTypes.FLASH, var5.x, var5.y, var5.z, 1, 0.0, 0.0, 0.0, 0.0);
      var2.sendParticles(ParticleTypes.REVERSE_PORTAL, var5.x, var5.y, var5.z, 150, 0.2, 0.6, 0.2, 0.8);
      var2.sendParticles(ParticleTypes.END_ROD, var5.x, var5.y, var5.z, 40, 0.2, 0.6, 0.2, 0.3);
      var2.sendParticles(ParticleTypes.EXPLOSION, var5.x, var5.y, var5.z, 4, 0.6, 0.6, 0.6, 0.0);
      Vector3f var7 = var1.style.grand ? RIFT_WHITE : RIFT_CYAN;
      MagicManager.spawnParticles(
         var2, new ShockwaveParticleOptions(var7, var1.style.grand ? -8.0F : -5.0F, true), var5.x, var5.y, var5.z, 1, 0.0, 0.0, 0.0, 0.0, true
      );
      if (!var1.style.grand) {
         MagicManager.spawnParticles(var2, new BlastwaveParticleOptions(RIFT_CYAN, 7.0F), var6.x, var6.y + 0.15, var6.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      }

      CameraShakeManager.addCameraShake(new CameraShakeData(var2, 25, var5, 20.0F));
      strikeVisualLightning(var2, var6);

      for (Entity var9 : var2.getEntities(var0, new AABB(var5, var5).inflate(6.0), var0x -> var0x instanceof LivingEntity || var0x instanceof ItemEntity)) {
         if (!(var9 instanceof RiftEntity) && RiftCompat.canAffect(var0, var9)) {
            Vec3 var10 = var9.position().subtract(var5).multiply(1.0, 0.0, 1.0);
            double var11 = Math.max(0.5, var10.length());
            Vec3 var13 = var10.normalize().scale(1.4 / var11 * 2.0).add(0.0, 0.4, 0.0);
            var9.setDeltaMovement(var9.getDeltaMovement().add(var13));
            var9.hurtMarked = true;
         }
      }

      var1.next(RiftTravelManager.Phase.EJECT);
   }

   private static void vortex(ServerLevel var0, Vec3 var1, int var2, double var3, int var5) {
      for (int var6 = 0; var6 < var5; var6++) {
         double var7 = var2 * 0.45 + var6 * ((float) (Math.PI * 2) / var5);

         for (int var9 = 0; var9 < 3; var9++) {
            double var10 = (var9 - 1) * 0.7;
            double var12 = var7 + var9 * 0.6;
            var0.sendParticles(
               ParticleHelper.UNSTABLE_ENDER, var1.x + Math.cos(var12) * var3, var1.y + var10, var1.z + Math.sin(var12) * var3, 1, 0.0, 0.0, 0.0, 0.0
            );
         }

         var0.sendParticles(
            ParticleTypes.WITCH, var1.x + Math.cos(var7 + Math.PI) * var3 * 0.7, var1.y, var1.z + Math.sin(var7 + Math.PI) * var3 * 0.7, 1, 0.0, 0.0, 0.0, 0.0
         );
      }
   }

   private static void dragNearby(ServerLevel var0, ServerPlayer var1, RiftEntity var2, double var3) {
      if (RiftConfig.<Boolean>get(RiftConfig.PULL_NEARBY)) {
         Vec3 var5 = var2.getCenter();

         for (Entity var7 : var0.getEntities(
            var2,
            new AABB(var5, var5).inflate(9.0),
            var0x -> var0x instanceof ItemEntity || var0x instanceof ExperienceOrb || var0x instanceof Mob var1x && !var1x.getType().is(EntityTypes.BOSSES)
         )) {
            if (RiftCompat.canAffect(var1, var7)) {
               Vec3 var8 = var5.subtract(var7.position());
               double var9 = var8.length();
               if (!(var9 < 1.5)) {
                  var7.setDeltaMovement(var7.getDeltaMovement().scale(0.9).add(var8.normalize().scale(var3 * Math.min(1.5, 6.0 / var9))));
                  var7.hurtMarked = true;
               }
            }
         }
      }
   }

   private static void strikeVisualLightning(ServerLevel var0, Vec3 var1) {
      if (RiftConfig.<Boolean>get(RiftConfig.LIGHTNING_EFFECTS)) {
         LightningBolt var2 = (LightningBolt)EntityType.LIGHTNING_BOLT.create(var0);
         if (var2 != null) {
            var2.moveTo(var1.x, var1.y, var1.z);
            var2.setVisualOnly(true);
            var0.addFreshEntity(var2);
         }
      }
   }

   private static Vec3 exitCenter(RiftTravelManager.Journey var0) {
      Vec3 var1 = Vec3.directionFromRotation(0.0F, var0.yaw).scale(-var0.exitBack);
      return var0.destination.add(var1).add(0.0, RiftEntity.halfHeight(var0.style.grand) + 0.6 + var0.exitLift, 0.0);
   }

   private static Vec3 holdPoint(RiftTravelManager.Journey var0) {
      return exitCenter(var0).add(0.0, -0.8, 0.0);
   }

   private static void grandOpening(ServerLevel var0, ServerPlayer var1, Vec3 var2) {
      for (int var3 = 0; var3 < 8; var3++) {
         double var4 = var3 * (float) (Math.PI * 2) / 8.0F;
         strikeVisualLightning(var0, var1.position().add(Math.cos(var4) * 8.0, 0.0, Math.sin(var4) * 8.0));
      }

      strikeVisualLightning(var0, var2.add(0.0, RiftEntity.halfHeight(true), 0.0));
      MagicManager.spawnParticles(var0, new ShockwaveParticleOptions(RIFT_GOLD, -6.0F, true), var2.x, var2.y, var2.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      MagicManager.spawnParticles(
         var0, new BlastwaveParticleOptions(RIFT_GOLD, 18.0F), var1.getX(), var1.getY() + 0.15, var1.getZ(), 1, 0.0, 0.0, 0.0, 0.0, true
      );
      CameraShakeManager.addCameraShake(new CameraShakeData(var0, 80, var2, 64.0F));
      var0.playSound(null, var2.x, var2.y, var2.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.0F, 0.5F);
      var0.playSound(null, var1.getX(), var1.getY(), var1.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.5F, 0.5F);
      var0.playSound(null, var2.x, var2.y, var2.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 3.0F, 0.5F);
      var0.playSound(null, var2.x, var2.y, var2.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 2.5F, 0.7F);
   }

   private static void grandRiseTick(ServerLevel var0, ServerPlayer var1, RiftTravelManager.Journey var2) {
      BlockPos var3 = BlockPos.containing(var1.getX(), var1.getY() - 0.5 - var2.phaseTicks * 0.05, var1.getZ());
      BlockState var4 = var0.getBlockState(var3);

      for (int var5 = 0; var5 < 3 && !var4.isAir(); var5++) {
         BlockPos var6 = var3.below();
         if (!var0.getBlockState(var6).isAir()) {
            break;
         }

         var3 = var6;
         var4 = var0.getBlockState(var3);
      }

      if (com.riftwalk.machine.ModelBody.air(var4)) {     // 0.3.7.16: an unseen body block has nothing to throw up as dust
         var4 = Blocks.STONE.defaultBlockState();
      }

      BlockParticleOption var11 = new BlockParticleOption(ParticleTypes.BLOCK, var4);

      for (int var12 = 0; var12 < 8; var12++) {
         double var7 = var0.random.nextDouble() * (float) (Math.PI * 2);
         double var9 = 2.5 + var0.random.nextDouble() * 5.0;
         var0.sendParticles(
            var11,
            var1.getX() + Math.cos(var7) * var9,
            var3.getY() + 1.1,
            var1.getZ() + Math.sin(var7) * var9,
            0,
            0.0,
            1.0,
            0.0,
            0.6 + var0.random.nextDouble() * 0.6
         );
      }

      var0.sendParticles(ParticleTypes.WAX_OFF, var1.getX(), var1.getY() + 1.0, var1.getZ(), 6, 1.5, 1.0, 1.5, 0.2);
      if (var2.phaseTicks % 10 == 0) {
         double var13 = var0.random.nextDouble() * (float) (Math.PI * 2);
         strikeVisualLightning(var0, new Vec3(var1.getX() + Math.cos(var13) * 9.0, var3.getY() + 1, var1.getZ() + Math.sin(var13) * 9.0));
      }

      if (var2.phaseTicks % 20 == 0 && var2.originRift != null) {
         Vec3 var14 = var2.originRift.getCenter();
         MagicManager.spawnParticles(var0, new ShockwaveParticleOptions(RIFT_GOLD, -5.0F, true), var14.x, var14.y, var14.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         CameraShakeManager.addCameraShake(new CameraShakeData(var0, 15, var14, 40.0F));
      }

      for (int var15 = 0; var15 < 3; var15++) {
         double var16 = var2.phaseTicks * 0.3 + var15 * (float) (Math.PI * 2) / 3.0F;
         var0.sendParticles(
            ParticleTypes.END_ROD,
            var1.getX() + Math.cos(var16) * 3.0,
            var1.getY() + var2.phaseTicks % 20 * 0.15,
            var1.getZ() + Math.sin(var16) * 3.0,
            1,
            0.0,
            0.0,
            0.0,
            0.0
         );
      }

      if (var2.phaseTicks % 20 == 0) {
         var0.playSound(
            null, var1.getX(), var1.getY(), var1.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 2.0F, 0.5F + var2.phaseTicks / 120.0F
         );
      }
   }

   private static void grandImpact(ServerLevel var0, ServerPlayer var1, RiftTravelManager.Journey var2) {
      var2.impactDone = true;
      Vec3 var3 = var1.position();
      var2.impactPos = var3;
      removeFlight(var1);
      BlockState var4 = var0.getBlockState(var1.blockPosition().below());
      if (com.riftwalk.machine.ModelBody.air(var4)) {     // 0.3.7.16: an unseen body block has nothing to throw up as dust
         var4 = Blocks.STONE.defaultBlockState();
      }

      var0.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var3.x, var3.y + 0.5, var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      var0.sendParticles(ParticleTypes.FLASH, var3.x, var3.y + 1.0, var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      var0.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, var4), var3.x, var3.y + 0.2, var3.z, 160, 2.5, 0.3, 2.5, 0.6);
      var0.sendParticles(ParticleTypes.END_ROD, var3.x, var3.y + 0.5, var3.z, 60, 0.5, 0.2, 0.5, 0.5);
      var0.sendParticles(ParticleTypes.WAX_OFF, var3.x, var3.y + 0.5, var3.z, 60, 3.0, 0.5, 3.0, 0.4);
      MagicManager.spawnParticles(var0, new BlastwaveParticleOptions(RIFT_GOLD, 14.0F), var3.x, var3.y + 0.15, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      MagicManager.spawnParticles(var0, new BlastwaveParticleOptions(RIFT_WHITE, 8.0F), var3.x, var3.y + 0.2, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      MagicManager.spawnParticles(var0, new ShockwaveParticleOptions(RIFT_GOLD, -9.0F, true), var3.x, var3.y + 1.0, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      CameraShakeManager.addCameraShake(new CameraShakeData(var0, 40, var3, 40.0F));

      for (int var5 = 0; var5 < 5; var5++) {
         double var6 = var5 * (float) (Math.PI * 2) / 5.0F + 0.3;
         strikeVisualLightning(var0, var3.add(Math.cos(var6) * 5.0, 0.0, Math.sin(var6) * 5.0));
      }

      var0.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 3.0F, 0.6F);
      var0.playSound(null, var3.x, var3.y, var3.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.5F, 0.6F);
      var0.playSound(null, var3.x, var3.y, var3.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.5F, 0.5F);
      var0.playSound(null, var3.x, var3.y, var3.z, SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 0.8F);

      for (Entity var12 : var0.getEntities(var1, new AABB(var3, var3).inflate(10.0), var0x -> var0x instanceof LivingEntity || var0x instanceof ItemEntity)) {
         if (!(var12 instanceof RiftEntity) && RiftCompat.canAffect(var1, var12)) {
            Vec3 var7 = var12.position().subtract(var3).multiply(1.0, 0.0, 1.0);
            double var8 = Math.max(0.5, var7.length());
            Vec3 var10 = var7.normalize().scale(Math.min(2.5, 6.0 / var8)).add(0.0, 0.6, 0.0);
            var12.setDeltaMovement(var12.getDeltaMovement().add(var10));
            var12.hurtMarked = true;
         }
      }
   }

   private static void grandGatherTick(ServerLevel var0, ServerPlayer var1, RiftTravelManager.Journey var2) {
      Vec3 var3 = var2.originCenter != null ? var2.originCenter : var1.position().add(0.0, 10.0, 0.0);
      float var4 = (float)var2.phaseTicks / var2.style.gatherTicks;
      var1.setDeltaMovement(0.0, Math.min(0.0, var1.getDeltaMovement().y), 0.0);
      var1.hurtMarked = true;

      for (int var5 = 0; var5 < 10; var5++) {
         double var6 = var0.random.nextDouble() * (float) (Math.PI * 2);
         double var8 = (var0.random.nextDouble() - 0.3) * Math.PI * 0.6;
         double var10 = 14.0 + var0.random.nextDouble() * 10.0;
         Vec3 var12 = var3.add(Math.cos(var6) * Math.cos(var8) * var10, Math.sin(var8) * var10, Math.sin(var6) * Math.cos(var8) * var10);
         Vec3 var13 = var3.subtract(var12).normalize();
         var0.sendParticles(ParticleTypes.END_ROD, var12.x, var12.y, var12.z, 0, var13.x, var13.y, var13.z, 0.9 + var4);
      }

      var0.sendParticles(ParticleTypes.ENCHANT, var3.x, var3.y, var3.z, 30, 3.0, 3.0, 3.0, 1.5);
      if (var2.phaseTicks % 10 == 0) {
         var0.sendParticles(ParticleTypes.FLASH, var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      }

      var0.sendParticles(ParticleTypes.WAX_OFF, var3.x, var3.y, var3.z, 6, 0.4 + var4, 0.6 + var4 * 2.0F, 0.4 + var4, 0.05);
      double var14 = 2.0F + var4 * 7.0F;

      for (int var7 = 0; var7 < 24; var7++) {
         double var15 = var7 * (float) (Math.PI * 2) / 24.0F + var2.phaseTicks * 0.05;
         var0.sendParticles(
            ParticleTypes.SOUL_FIRE_FLAME,
            var1.getX() + Math.cos(var15) * var14,
            var1.getY() + 0.1,
            var1.getZ() + Math.sin(var15) * var14,
            1,
            0.0,
            0.02,
            0.0,
            0.0
         );
      }

      if (var2.phaseTicks % 10 == 0) {
         var0.playSound(null, var1.getX(), var1.getY(), var1.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 2.5F, 0.6F + var4 * 0.8F);
         CameraShakeManager.addCameraShake(new CameraShakeData(var0, 12, var1.position(), 6.0F + 20.0F * var4));
      }

      if (var2.phaseTicks == var2.style.gatherTicks - 15) {
         var0.playSound(null, var3.x, var3.y, var3.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 3.0F, 0.5F);
      }
   }

   private static void grandPullTick(ServerLevel var0, ServerPlayer var1, RiftTravelManager.Journey var2, Vec3 var3) {
      Vec3 var4 = var1.getBoundingBox().getCenter();
      Vec3 var5 = var3.subtract(var4);

      for (int var6 = 0; var6 < 14; var6++) {
         Vec3 var7 = var4.add(var5.scale(var6 / 14.0));
         var0.sendParticles(ParticleTypes.END_ROD, var7.x, var7.y, var7.z, 1, 0.05, 0.05, 0.05, 0.0);
      }

      var0.sendParticles(ParticleTypes.WAX_OFF, var4.x, var4.y, var4.z, 14, 0.8, 1.0, 0.8, 0.5);
      if (var2.phaseTicks == 1) {
         var0.playSound(null, var4.x, var4.y, var4.z, SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 3.0F, 0.7F);
      }

      if (var2.phaseTicks % 6 == 0) {
         MagicManager.spawnParticles(var0, new ShockwaveParticleOptions(RIFT_WHITE, 3.0F, true), var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0, true);
      }
   }

   private static void grandTransitTick(ServerLevel var0, RiftTravelManager.Journey var1) {
      Vec3 var2 = var1.destination;
      float var3 = (float)var1.phaseTicks / var1.style.transitTicks;
      double var4 = 9.0F - var3 * 6.0F;

      for (int var6 = 0; var6 < 30; var6++) {
         double var7 = var6 * (float) (Math.PI * 2) / 30.0F - var1.phaseTicks * 0.06;
         var0.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, var2.x + Math.cos(var7) * var4, var2.y + 0.1, var2.z + Math.sin(var7) * var4, 1, 0.0, 0.03, 0.0, 0.0);
      }

      Vec3 var14 = exitCenter(var1);

      for (int var15 = 0; var15 < 6; var15++) {
         double var8 = var0.random.nextDouble() * (float) (Math.PI * 2);
         double var10 = 10.0 + var0.random.nextDouble() * 8.0;
         Vec3 var12 = var14.add(Math.cos(var8) * var10, (var0.random.nextDouble() - 0.5) * var10, Math.sin(var8) * var10);
         Vec3 var13 = var14.subtract(var12).normalize();
         var0.sendParticles(ParticleTypes.END_ROD, var12.x, var12.y, var12.z, 0, var13.x, var13.y, var13.z, 1.2);
      }

      if (var1.phaseTicks == var1.style.transitTicks / 2) {
         strikeVisualLightning(var0, var2);
         CameraShakeManager.addCameraShake(new CameraShakeData(var0, 20, var14, 40.0F));
      }
   }

   private static void grandAftermathTick(ServerLevel var0, RiftTravelManager.Journey var1) {
      Vec3 var2 = var1.impactPos != null ? var1.impactPos : var1.destination;
      int var3 = var1.phaseTicks;
      if (var3 == 10 || var3 == 28 || var3 == 46) {
         float var4 = 10.0F + var3 * 0.4F;
         MagicManager.spawnParticles(
            var0, new BlastwaveParticleOptions(var3 == 28 ? RIFT_WHITE : RIFT_GOLD, var4), var2.x, var2.y + 0.15, var2.z, 1, 0.0, 0.0, 0.0, 0.0, true
         );
         var0.playSound(null, var2.x, var2.y, var2.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F + var3 / 100.0F);
      }

      for (int var9 = 0; var9 < 6; var9++) {
         double var5 = var0.random.nextDouble() * (float) (Math.PI * 2);
         double var7 = var0.random.nextDouble() * 8.0;
         var0.sendParticles(
            ParticleTypes.WAX_OFF,
            var2.x + Math.cos(var5) * var7,
            var2.y + 6.0 + var0.random.nextDouble() * 4.0,
            var2.z + Math.sin(var5) * var7,
            0,
            0.0,
            -1.0,
            0.0,
            0.15
         );
      }

      if (var0.random.nextFloat() < 0.5F) {
         double var10 = var0.random.nextDouble() * (float) (Math.PI * 2);
         double var6 = 1.0 + var0.random.nextDouble() * 4.0;
         var0.sendParticles(ParticleTypes.LAVA, var2.x + Math.cos(var10) * var6, var2.y + 0.2, var2.z + Math.sin(var10) * var6, 1, 0.0, 0.0, 0.0, 0.0);
         var0.sendParticles(
            ParticleTypes.CAMPFIRE_COSY_SMOKE, var2.x + Math.cos(var10) * var6, var2.y + 0.2, var2.z + Math.sin(var10) * var6, 0, 0.0, 0.06, 0.0, 1.0
         );
      }

      if (var3 == 60 && var1.exitRift != null) {
         Vec3 var11 = var1.exitRift.getCenter();
         var1.exitRift.close();
         var1.exitRift = null;
         MagicManager.spawnParticles(var0, new ShockwaveParticleOptions(RIFT_GOLD, -6.0F, true), var11.x, var11.y, var11.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         var0.sendParticles(ParticleTypes.FLASH, var11.x, var11.y, var11.z, 1, 0.0, 0.0, 0.0, 0.0);
         var0.playSound(null, var11.x, var11.y, var11.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 2.5F, 0.5F);
         var0.playSound(null, var11.x, var11.y, var11.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 3.0F, 0.5F);
         CameraShakeManager.addCameraShake(new CameraShakeData(var0, 25, var11, 40.0F));
      }
   }

   private static void removeFlight(ServerPlayer var0) {
      AttributeInstance var1 = var0.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
      if (var1 != null && var1.hasModifier(FLIGHT_MODIFIER)) {
         var1.removeModifier(FLIGHT_MODIFIER);
         if (!var0.mayFly() && var0.getAbilities().flying) {
            var0.getAbilities().flying = false;
            var0.onUpdateAbilities();
         }
      }
   }

   private static Vec3 findRiftSpot(ServerLevel var0, ServerPlayer var1, RiftStyle var2, float var3) {
      Vec3 var4 = var1.position();
      double var5 = clearHeightAbove(var0, var1, var2.grand ? 6.0 : 2.5);
      Vec3 var7 = var4.add(0.0, var5 + var1.getBbHeight() / 2.0F, 0.0);
      double[] var8 = new double[]{1.0, 0.75, 0.55, 0.35, 0.2};
      double[] var9 = new double[]{1.0, 0.8, 0.6, 0.4, 0.25};
      float[] var10 = new float[]{0.0F, -30.0F, 30.0F, -60.0F, 60.0F};

      for (float var14 : var10) {
         Vec3 var15 = Vec3.directionFromRotation(0.0F, var3 + var14);

         for (double var19 : var8) {
            if (var14 == 0.0F || !(var19 > 0.75)) {
               for (double var24 : var9) {
                  double var26 = Math.max(1.5, var2.forward * var19);
                  double var28 = Math.max(1.6, var2.heightAboveFeet * var24);
                  Vec3 var30 = var4.add(var15.scale(var26)).add(0.0, var28, 0.0);
                  if (riftSpotClear(var0, var1, var30, var7, var2)) {
                     return var30;
                  }
               }
            }
         }
      }

      return var4.add(0.0, var5 + var1.getBbHeight() + 0.2, 0.0);
   }

   private static boolean riftSpotClear(ServerLevel var0, ServerPlayer var1, Vec3 var2, Vec3 var3, RiftStyle var4) {
      double var5 = var4.grand ? 1.5 : 0.7;
      return !var0.noCollision(new AABB(var2, var2).inflate(var5, var5 * 1.6, var5)) ? false : bodyPathClear(var0, var1, var3, var2);
   }

   private static boolean bodyPathClear(ServerLevel var0, ServerPlayer var1, Vec3 var2, Vec3 var3) {
      Vec3 var4 = var3.subtract(var2);
      int var5 = Math.max(1, (int)Math.ceil(var4.length() / 0.4));

      for (int var6 = 0; var6 <= var5; var6++) {
         Vec3 var7 = var2.add(var4.scale((double)var6 / var5));
         if (!var0.noCollision(var1, AABB.ofSize(var7, 0.6, 1.8, 0.6))) {
            return false;
         }
      }

      return true;
   }

   private static double clearHeightAbove(ServerLevel var0, ServerPlayer var1, double var2) {
      double var4 = 0.0;

      for (double var6 = 0.25; var6 <= var2 && var0.noCollision(var1, var1.getBoundingBox().move(0.0, var6, 0.0)); var6 += 0.25) {
         var4 = var6;
      }

      return var4;
   }

   private static void unstick(ServerPlayer var0) {
      if (!var0.level().noCollision(var0, var0.getBoundingBox())) {
         for (int var1 = 1; var1 <= 10; var1++) {
            if (var0.level().noCollision(var0, var0.getBoundingBox().move(0.0, var1, 0.0))) {
               var0.connection.teleport(var0.getX(), var0.getY() + var1, var0.getZ(), var0.getYRot(), var0.getXRot());
               return;
            }
         }
      }
   }

   private static List<TamableAnimal> findPets(ServerLevel var0, ServerPlayer var1) {
      return var0.getEntitiesOfClass(
         TamableAnimal.class,
         var1.getBoundingBox().inflate(12.0),
         var1x -> var1x.isAlive() && var1x.isOwnedBy(var1) && !var1x.isOrderedToSit() && !var1x.isPassenger()
      );
   }

   private static List<ServerPlayer> findPartyPassengers(ServerLevel var0, ServerPlayer var1, RiftTravelManager.Journey var2) {
      double var3 = RiftConfig.<Double>get(RiftConfig.PARTY_CARRY_RADIUS);
      Vec3 var5 = var2.originCenter != null ? new Vec3(var2.originCenter.x, var1.getY(), var2.originCenter.z) : var1.position();
      ArrayList var6 = new ArrayList();
      long var7 = var0.getServer().overworld().getGameTime();

      for (ServerPlayer var10 : var0.players()) {
         if (var10 != var1 && var10.isAlive() && !var10.isSpectator()) {
            Long var11 = (Long)LAST_CROUCH.get(var10.getUUID());
            boolean var12 = var10.isShiftKeyDown() || var10.isCrouching() || var11 != null && var7 - var11 <= 60L;
            if (var12 && !JOURNEYS.containsKey(var10.getUUID())) {
               double var13 = Math.min(var10.position().distanceTo(var5), var10.position().distanceTo(var1.position()));
               if (!(var13 > var3)) {
                  boolean var15 = RiftCompat.hasPartySystem() || var1.getTeam() != null;
                  if (var15 && !RiftCompat.isAlly(var1, var10)) {
                     var10.displayClientMessage(
                        Component.translatable("ui.riftwalk.party_not_ally", new Object[]{var1.getDisplayName()}).withStyle(ChatFormatting.GRAY), true
                     );
                  } else {
                     var6.add(var10);
                  }
               }
            }
         }
      }

      return var6;
   }

   private static void carryPartyMember(ServerPlayer var0, ServerPlayer var1, ServerLevel var2, RiftTravelManager.Journey var3) {
      if (!RiftCompat.canEnter(var0, var2, BlockPos.containing(var3.destination))) {
         var0.displayClientMessage(Component.translatable("ui.riftwalk.party_blocked").withStyle(ChatFormatting.RED), true);
      } else {
         double var4 = var0.getRandom().nextDouble() * (float) (Math.PI * 2);
         Vec3 var6 = var3.destination.add(Math.cos(var4) * 2.5, 1.5, Math.sin(var4) * 2.5);
         if (!hasRoom(var2, var6, var0)) {
            var6 = var3.destination.add(0.0, 1.5, 0.0);
         }

         var0.stopRiding();
         var0.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
         var0.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, false, false));
         var0.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 4, false, false));
         SELF_TELEPORTING.add(var0.getUUID());

         try {
            var0.teleportTo(var2, var6.x, var6.y, var6.z, var3.yaw, 0.0F);
         } finally {
            SELF_TELEPORTING.remove(var0.getUUID());
         }

         var0.fallDistance = 0.0F;
         var0.displayClientMessage(Component.translatable("ui.riftwalk.carried_by", new Object[]{var1.getDisplayName()}).withStyle(ChatFormatting.GOLD), true);
         var2.sendParticles(ParticleTypes.REVERSE_PORTAL, var6.x, var6.y + 1.0, var6.z, 40, 0.3, 0.5, 0.3, 0.3);
         var2.sendParticles(ParticleTypes.WAX_OFF, var6.x, var6.y + 1.0, var6.z, 20, 0.4, 0.6, 0.4, 0.2);
      }
   }

   private static void carryPet(TamableAnimal var0, ServerLevel var1, RiftTravelManager.Journey var2) {
      double var3 = var0.getRandom().nextDouble() * (float) (Math.PI * 2);
      Vec3 var5 = var2.destination.add(Math.cos(var3) * 1.5, 0.5, Math.sin(var3) * 1.5);
      Object var6 = var0;
      if (var0.teleportTo(var1, var5.x, var5.y, var5.z, Set.of(), var2.yaw, 0.0F)) {
         Entity var7 = var1.getEntity(var0.getUUID());
         if (var7 != null) {
            var6 = var7;
         }
      }

      if (var6 instanceof LivingEntity var8) {
         var8.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
         var8.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 4, false, false));
         var8.fallDistance = 0.0F;
      }

      var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var5.x, var5.y + 0.5, var5.z, 30, 0.3, 0.4, 0.3, 0.2);
   }

   private static void push(ServerPlayer var0, Vec3 var1) {
      var0.setDeltaMovement(var1);
      var0.hurtMarked = true;
   }

   private static void restorePlayer(ServerPlayer var0, RiftTravelManager.Journey var1) {
      var0.setNoGravity(false);
      unstick(var0);
      var0.setInvisible(var0.hasEffect(MobEffects.INVISIBILITY));
      AttributeInstance var2 = var0.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
      if (var2 != null && var2.hasModifier(FLIGHT_MODIFIER)) {
         var2.removeModifier(FLIGHT_MODIFIER);
         if (!var0.mayFly() && var0.getAbilities().flying) {
            var0.getAbilities().flying = false;
            var0.onUpdateAbilities();
         }
      }

      cleanupRifts(var1);
   }

   private static void cleanupRifts(RiftTravelManager.Journey var0) {
      if (var0.originRift != null) {
         var0.originRift.close();
      }

      if (var0.exitRift != null) {
         var0.exitRift.close();
      }

      var0.originRift = null;
      var0.exitRift = null;
   }

   @Nullable
   public static Vec3 findSafeDestination(ServerLevel var0, Vec3 var1, ServerPlayer var2) {
      boolean var3 = var0.dimensionType().hasCeiling();
      int var4 = var0.getMinBuildHeight() + 1;
      int var5 = (var3 ? var0.getMinBuildHeight() + var0.dimensionType().logicalHeight() : var0.getMaxBuildHeight()) - 6;
      double var6 = Mth.clamp(var1.y, var4, var5);
      var0.getChunk(BlockPos.containing(var1));

      for (int var8 = 0; var8 <= 24 && var6 + var8 <= var5; var8++) {
         Vec3 var9 = new Vec3(var1.x, var6 + var8, var1.z);
         if (hasRoom(var0, var9, var2)) {
            return var9;
         }
      }

      if (!var3) {
         BlockPos var11 = var0.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(var1));
         Vec3 var13 = new Vec3(var1.x, Math.min(var11.getY(), var5), var1.z);
         return hasRoom(var0, var13, var2) ? var13 : null;
      }

      for (int var10 = 1; var10 <= 96 && var6 - var10 >= var4; var10++) {
         Vec3 var12 = new Vec3(var1.x, var6 - var10, var1.z);
         if (hasRoom(var0, var12, var2)) {
            return var12;
         }
      }

      return null;
   }

   public static boolean hasRoom(ServerLevel var0, Vec3 var1, ServerPlayer var2) {
      AABB var3 = var2.getType().getDimensions().makeBoundingBox(var1).expandTowards(0.0, 3.0, 0.0);
      return var0.noCollision(var3) && !var0.containsAnyLiquid(var3);
   }

   private static void refund(ServerPlayer var0, RiftTravelManager.Pending var1) {
      MagicData var2 = MagicData.getPlayerMagicData(var0);
      if (paysMana(var0, var1.castSource())) {
         var2.addMana(var1.spell().getManaCost(var1.spellLevel()));
         PacketDistributor.sendToPlayer(var0, new SyncManaPacket(var2), new CustomPacketPayload[0]);
      }

      var2.getPlayerCooldowns().removeCooldown(var1.spell().getSpellId());
      var2.getPlayerCooldowns().syncToPlayer(var0);
   }

   public static boolean paysMana(Player var0, CastSource var1) {
      return !var1.consumesMana() ? false : !var0.isCreative() || (Boolean)ServerConfigs.CREATIVE_MANA_COST.get();
   }

   private static void fail(ServerPlayer var0, String var1) {
      var0.displayClientMessage(Component.translatable(var1).withStyle(ChatFormatting.RED), true);
   }

   private static void abort(ServerPlayer var0) {
      PENDING.remove(var0.getUUID());
      RiftTravelManager.Journey var1 = (RiftTravelManager.Journey)JOURNEYS.remove(var0.getUUID());
      if (var1 != null) {
         restorePlayer(var0, var1);
      }
   }

   @SubscribeEvent
   public static void onIncomingDamage(LivingIncomingDamageEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1 && JOURNEYS.containsKey(var1.getUUID())) {
         DamageSource var3 = var0.getSource();
         if (var3.is(DamageTypeTags.IS_FALL) || var3.is(DamageTypes.IN_WALL) || var3.is(DamageTypes.FLY_INTO_WALL) || var3.is(DamageTypes.LIGHTNING_BOLT)) {
            var0.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public static void onLogout(PlayerLoggedOutEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         abort(var1);
      }
   }

   @SubscribeEvent
   public static void onDeath(LivingDeathEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1) {
         abort(var1);
      }
   }

   @SubscribeEvent
   public static void onChangeDimension(PlayerChangedDimensionEvent var0) {
      if (var0.getEntity() instanceof ServerPlayer var1 && !SELF_TELEPORTING.contains(var1.getUUID())) {
         abort(var1);
      }
   }

   public static boolean isInRift(Player var0) {
      return JOURNEYS.containsKey(var0.getUUID());
   }

   private static final class Journey {
      final ResourceKey<Level> destDim;
      final Vec3 destination;
      final float yaw;
      final RiftStyle style;
      final double exitLift;
      double exitBack;
      boolean impactDone;
      boolean crossDim;
      @Nullable
      Vec3 originCenter;
      @Nullable
      Vec3 impactPos;
      double bestDist = Double.MAX_VALUE;
      int stallTicks;
      boolean phasing;
      RiftTravelManager.Phase phase;
      int phaseTicks;
      @Nullable
      RiftEntity originRift;
      @Nullable
      RiftEntity exitRift;

      Journey(ResourceKey<Level> var1, Vec3 var2, float var3, RiftStyle var4, double var5) {
         this.destDim = var1;
         this.destination = var2;
         this.yaw = var3;
         this.style = var4;
         this.exitLift = var5;
         this.phase = var4.gatherTicks > 0 ? RiftTravelManager.Phase.GATHER : RiftTravelManager.Phase.RISE;
      }

      double exitRiftScale() {
         return this.style.grand ? 2.8F : 1.0;
      }

      void next(RiftTravelManager.Phase var1) {
         this.phase = var1;
         this.phaseTicks = 0;
      }
   }

   private record Pending(AbstractSpell spell, int spellLevel, CastSource castSource, int maxRange, long expiresAt, RiftStyle style) {
   }

   private enum Phase {
      GATHER,
      RISE,
      PULL,
      TRANSIT,
      EJECT,
      LANDING,
      AFTERMATH;
   }
}
