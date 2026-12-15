package com.riftwalk.entity;

import com.riftwalk.compat.RiftCompat;
import com.riftwalk.machine.RiftLinks;
import com.riftwalk.registry.ModEntities;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class StableRiftEntity extends RiftEntity {
   private static final EntityDataAccessor<Boolean> DATA_SETTLED = SynchedEntityData.defineId(StableRiftEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Float> DATA_INSTABILITY = SynchedEntityData.defineId(StableRiftEntity.class, EntityDataSerializers.FLOAT);
   private static final int TRAVEL_COOLDOWN = 20;
   private static final Map<UUID, Long> COOLDOWNS = new HashMap();
   @Nullable
   private UUID linkId;
   @Nullable
   private ResourceKey<Level> partnerDim;
   private Vec3 partnerArrival = Vec3.ZERO;
   private float arrivalYaw;
   private int unstableUntil;

   public StableRiftEntity(EntityType<? extends StableRiftEntity> var1, Level var2) {
      super(var1, var2);
   }

   public static StableRiftEntity create(
      Level var0, Vec3 var1, float var2, boolean var3, boolean var4, UUID var5, ResourceKey<Level> var6, Vec3 var7, float var8
   ) {
      StableRiftEntity var9 = new StableRiftEntity((EntityType<? extends StableRiftEntity>)ModEntities.STABLE_RIFT.get(), var0);
      var9.setFlags(var3, var4, true);
      var9.setPos(var1.x, var1.y - RiftEntity.halfHeight(true), var1.z);
      var9.setYRot(var2);
      var9.linkId = var5;
      var9.partnerDim = var6;
      var9.partnerArrival = var7;
      var9.arrivalYaw = var8;
      return var9;
   }

   @Override
   protected void defineSynchedData(Builder var1) {
      super.defineSynchedData(var1);
      var1.define(DATA_SETTLED, false);
      var1.define(DATA_INSTABILITY, 0.0F);
   }

   @Override
   public boolean isMachine() {
      return true;
   }

   @Override
   protected boolean hasLifetime() {
      return false;
   }

   @Override
   protected boolean playSpawnSounds() {
      return !(Boolean)this.entityData.get(DATA_SETTLED);
   }

   @Override
   protected boolean forceFullyOpen() {
      return (Boolean)this.entityData.get(DATA_SETTLED);
   }

   public void setPartnerArrival(Vec3 var1) {
      this.partnerArrival = var1;
   }

   @Nullable
   public UUID getLinkId() {
      return this.linkId;
   }

   @Override
   public float instability() {
      return (Float)this.entityData.get(DATA_INSTABILITY);
   }

   public void setInstability(float var1) {
      this.entityData.set(DATA_INSTABILITY, Mth.clamp(var1, 0.0F, 1.0F));
      this.unstableUntil = this.tickCount + 60;
   }

   @Override
   public void tick() {
      super.tick();
      if (this.level() instanceof ServerLevel var1 && !this.isClosing()) {
         float var10 = this.instability();
         if (var10 > 0.0F && this.tickCount > this.unstableUntil) {
            this.entityData.set(DATA_INSTABILITY, 0.0F);
         }

         if (var10 > 0.0F && this.tickCount % 20 == 7) {
            Vec3 var3 = this.getCenter();

            for (Entity var5 : var1.getEntities(
               this, new AABB(var3, var3).inflate(4.0, this.halfHeight(), 4.0), var0 -> var0 instanceof LivingEntity && var0.isAlive() && !var0.isSpectator()
            )) {
               if (this.random.nextFloat() < 0.3F + var10 * 0.5F) {
                  var5.hurt(this.damageSources().magic(), 1.0F + 3.0F * var10);
                  var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var5.getX(), var5.getY() + 1.0, var5.getZ(), 8, 0.3, 0.5, 0.3, 0.2);
                  var1.playSound(null, var5.getX(), var5.getY(), var5.getZ(), (SoundEvent)SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.25F, 1.8F);
               }
            }
         }

         if (this.tickCount > 2 && this.tickCount % 40 != 0 || this.linkId != null && RiftLinks.get(var1.getServer()).isOpen(this.linkId)) {
            if (this.tickCount == 50) {
               this.entityData.set(DATA_SETTLED, true);
            }

            if (this.tickCount >= 30) {
               Vec3 var11 = this.getCenter();
               AABB var12 = new AABB(var11, var11).inflate(1.3, this.halfHeight() * 0.85, 1.3);
               long var13 = var1.getServer().overworld().getGameTime();

               for (Entity var8 : var1.getEntities(
                  this,
                  var12,
                  var0 -> !(var0 instanceof RiftEntity)
                     && !(var0 instanceof LanceTearEntity)
                     && var0.isAlive()
                     && !var0.isSpectator()
                     && !var0.isPassenger()
                     && !var0.isVehicle()
               )) {
                  Long var9 = (Long)COOLDOWNS.get(var8.getUUID());
                  if (var9 != null && var13 - var9 < 20L) {
                     COOLDOWNS.put(var8.getUUID(), var13);
                  } else {
                     this.sendThrough(var1, var8, var13);
                  }
               }

               if (this.tickCount % 600 == 0) {
                  COOLDOWNS.values().removeIf(var2 -> var13 - var2 > 20L);
               }
            }
         } else {
            if (this.tickCount <= 2) {
               this.discard();
            } else {
               this.close();
            }
         }
      }
   }

   private void sendThrough(ServerLevel var1, Entity var2, long var3) {
      if (this.partnerDim != null) {
         ServerLevel var5 = var1.getServer().getLevel(this.partnerDim);
         if (var5 != null) {
            if (var2 instanceof ServerPlayer var6 && !RiftCompat.canEnter(var6, var5, BlockPos.containing(this.partnerArrival))) {
               COOLDOWNS.put(var2.getUUID(), var3);
               var6.displayClientMessage(Component.translatable("ui.riftwalk.error.claimed"), true);
            } else {
               COOLDOWNS.put(var2.getUUID(), var3);
               Vec3 var11 = var2.position();
               var1.playSound(null, var11.x, var11.y, var11.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 1.2F, 0.7F);
               var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var11.x, var11.y + 1.0, var11.z, 40, 0.3, 0.6, 0.3, 0.3);
               var5.getChunk(BlockPos.containing(this.partnerArrival));
               UUID var7 = var2.getUUID();
               Entity var8 = var2;
               if (var2.teleportTo(var5, this.partnerArrival.x, this.partnerArrival.y, this.partnerArrival.z, Set.of(), this.arrivalYaw, var2.getXRot())) {
                  Entity var9 = var5.getEntity(var7);
                  if (var9 != null) {
                     var8 = var9;
                  }
               }

               var8.fallDistance = 0.0F;
               if (var8 instanceof LivingEntity var12) {
                  var12.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 12, 0, false, false, false));
                  float var10 = this.instability();
                  if (var10 > 0.0F) {
                     var12.hurt(var8.damageSources().magic(), 3.0F + 7.0F * var10);
                     var12.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0));
                     var12.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 0));
                  }
               }

               Vec3 var13 = var8.position();
               var5.playSound(null, var13.x, var13.y, var13.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.NEUTRAL, 1.2F, 0.8F);
               var5.sendParticles(ParticleTypes.REVERSE_PORTAL, var13.x, var13.y + 1.0, var13.z, 50, 0.3, 0.6, 0.3, 0.35);
               var5.sendParticles(ParticleTypes.END_ROD, var13.x, var13.y + 1.0, var13.z, 12, 0.3, 0.6, 0.3, 0.1);
            }
         }
      }
   }

   @Override
   public boolean shouldRenderAtSqrDistance(double var1) {
      return var1 < 65536.0;
   }

   @Override
   protected void addAdditionalSaveData(CompoundTag var1) {
      if (this.linkId != null) {
         var1.putUUID("Link", this.linkId);
      }

      if (this.partnerDim != null) {
         var1.putString("PartnerDim", this.partnerDim.location().toString());
      }

      var1.putDouble("ArrX", this.partnerArrival.x);
      var1.putDouble("ArrY", this.partnerArrival.y);
      var1.putDouble("ArrZ", this.partnerArrival.z);
      var1.putFloat("ArrYaw", this.arrivalYaw);
      var1.putBoolean("Exit", this.isExit());
      var1.putBoolean("Dimensional", this.isDimensional());
   }

   @Override
   protected void readAdditionalSaveData(CompoundTag var1) {
      if (var1.hasUUID("Link")) {
         this.linkId = var1.getUUID("Link");
      }

      if (var1.contains("PartnerDim")) {
         ResourceLocation var2 = ResourceLocation.tryParse(var1.getString("PartnerDim"));
         if (var2 != null) {
            this.partnerDim = ResourceKey.create(Registries.DIMENSION, var2);
         }
      }

      this.partnerArrival = new Vec3(var1.getDouble("ArrX"), var1.getDouble("ArrY"), var1.getDouble("ArrZ"));
      this.arrivalYaw = var1.getFloat("ArrYaw");
      this.setFlags(var1.getBoolean("Exit"), var1.getBoolean("Dimensional"), true);
      this.entityData.set(DATA_SETTLED, true);
   }
}
