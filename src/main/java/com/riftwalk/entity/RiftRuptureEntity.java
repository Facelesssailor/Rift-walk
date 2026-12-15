package com.riftwalk.entity;

import com.riftwalk.registry.ModEntities;
import com.riftwalk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RiftRuptureEntity extends Entity {
   private static final EntityDataAccessor<Long> DATA_BORN = SynchedEntityData.defineId(RiftRuptureEntity.class, EntityDataSerializers.LONG);
   private static final EntityDataAccessor<Long> DATA_CLOSE_AT = SynchedEntityData.defineId(RiftRuptureEntity.class, EntityDataSerializers.LONG);
   public static final float HALF_H = 13.0F;
   public static final float HALF_W = 4.6F;
   public static final int OPEN_TICKS = 50;
   public static final int SEAL_TICKS = 120;

   public RiftRuptureEntity(EntityType<? extends RiftRuptureEntity> var1, Level var2) {
      super(var1, var2);
      this.noPhysics = true;
      this.setNoGravity(true);
   }

   public static RiftRuptureEntity create(ServerLevel var0, Vec3 var1, float var2, long var3) {
      RiftRuptureEntity var5 = new RiftRuptureEntity((EntityType<? extends RiftRuptureEntity>)ModEntities.RIFT_RUPTURE.get(), var0);
      var5.setPos(var1.x, var1.y, var1.z);
      var5.setYRot(var2);
      var5.entityData.set(DATA_BORN, var0.getGameTime());
      var5.entityData.set(DATA_CLOSE_AT, var0.getGameTime() + Math.max(170L, var3));
      return var5;
   }

   protected void defineSynchedData(Builder var1) {
      var1.define(DATA_BORN, 0L);
      var1.define(DATA_CLOSE_AT, Long.MAX_VALUE);
   }

   public long born() {
      return (Long)this.entityData.get(DATA_BORN);
   }

   public long closeAt() {
      return (Long)this.entityData.get(DATA_CLOSE_AT);
   }

   public void tick() {
      super.tick();
      if (this.level() instanceof ServerLevel var1) {
         long var12 = var1.getGameTime();
         long var4 = this.closeAt() - var12;
         if (var4 <= 0L) {
            var1.playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.RIFT_CLOSE.get(), SoundSource.BLOCKS, 3.0F, 0.6F);
            var1.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            var1.sendParticles(ParticleTypes.REVERSE_PORTAL, this.getX(), this.getY(), this.getZ(), 200, 1.5, 6.5, 1.5, 0.4);
            this.discard();
         } else {
            if (var4 == 120L) {
               var1.playSound(
                  null, this.getX(), this.getY(), this.getZ(), (SoundEvent)SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 3.0F, 0.5F
               );
            }

            if (this.tickCount % 80 == 3) {
               var1.playSound(
                  null, this.getX(), this.getY(), this.getZ(), SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 1.4F, 0.45F + this.random.nextFloat() * 0.1F
               );
            }

            if (this.random.nextInt(140) == 0) {
               var1.playSound(
                  null,
                  this.getX(),
                  this.getY(),
                  this.getZ(),
                  (SoundEvent)SoundEvents.TRIDENT_THUNDER.value(),
                  SoundSource.BLOCKS,
                  0.6F,
                  0.5F + this.random.nextFloat() * 0.3F
               );
            }

            if (this.tickCount % 4 == 0) {
               double var6 = (this.random.nextDouble() - 0.5) * 4.6F;
               double var8 = (this.random.nextDouble() - 0.5) * 2.0 * 13.0 * 0.85;
               double var10 = Math.toRadians(this.getYRot());
               var1.sendParticles(
                  this.random.nextInt(3) == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.REVERSE_PORTAL,
                  this.getX() + Math.cos(var10) * var6,
                  this.getY() + var8,
                  this.getZ() + Math.sin(var10) * var6,
                  1,
                  0.2,
                  0.2,
                  0.2,
                  0.05
               );
            }

            if (this.tickCount % 10 == 4) {
               for (Entity var7 : var1.getEntities(
                  this,
                  new AABB(this.position(), this.position()).inflate(3.2, 11.05F, 3.2),
                  var0 -> var0 instanceof LivingEntity && var0.isAlive() && !var0.isSpectator()
               )) {
                  var7.hurt(this.damageSources().magic(), 4.0F);
                  var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var7.getX(), var7.getY() + 1.0, var7.getZ(), 10, 0.3, 0.5, 0.3, 0.2);
                  var1.playSound(null, var7.getX(), var7.getY(), var7.getZ(), (SoundEvent)SoundEvents.TRIDENT_THUNDER.value(), SoundSource.HOSTILE, 0.3F, 1.7F);
               }
            }
         }
      }
   }

   public boolean shouldRenderAtSqrDistance(double var1) {
      return var1 < 65536.0;
   }

   public boolean isPickable() {
      return false;
   }

   public boolean isPushable() {
      return false;
   }

   protected void addAdditionalSaveData(CompoundTag var1) {
      var1.putLong("Born", this.born());
      var1.putLong("CloseAt", this.closeAt());
   }

   protected void readAdditionalSaveData(CompoundTag var1) {
      this.entityData.set(DATA_BORN, var1.getLong("Born"));
      this.entityData.set(DATA_CLOSE_AT, var1.getLong("CloseAt"));
   }
}
