package com.riftwalk.entity;

import com.riftwalk.registry.ModEntities;
import io.redspace.ironsspellbooks.util.ParticleHelper;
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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RiftEntity extends Entity {
   public static final float HALF_HEIGHT = 2.4F;
   public static final float HALF_WIDTH = 0.95F;
   private static final int MAX_LIFETIME = 400;
   private static final int CLOSE_DURATION = 14;
   private static final EntityDataAccessor<Boolean> DATA_EXIT = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_GRAND = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_DIMENSIONAL = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Boolean> DATA_CLOSING = SynchedEntityData.defineId(RiftEntity.class, EntityDataSerializers.BOOLEAN);
   private int closeTicks;
   private long spawnTime = -1L;
   private float openness;
   private float prevOpenness;
   public static final float GRAND_SCALE = 2.8F;

   public RiftEntity(EntityType<? extends RiftEntity> var1, Level var2) {
      super(var1, var2);
      this.noPhysics = true;
      this.setNoGravity(true);
   }

   public static float halfHeight(boolean var0) {
      return 2.4F * (var0 ? 2.8F : 1.0F);
   }

   public static RiftEntity create(Level var0, Vec3 var1, float var2, boolean var3, boolean var4) {
      return create(var0, var1, var2, var3, var4, false);
   }

   public static RiftEntity create(Level var0, Vec3 var1, float var2, boolean var3, boolean var4, boolean var5) {
      RiftEntity var6 = new RiftEntity((EntityType<? extends RiftEntity>)ModEntities.RIFT.get(), var0);
      var6.spawnTime = var0.getGameTime();
      var6.entityData.set(DATA_GRAND, var5);
      var6.setPos(var1.x, var1.y - halfHeight(var5), var1.z);
      var6.setYRot(var2);
      var6.entityData.set(DATA_EXIT, var3);
      var6.entityData.set(DATA_DIMENSIONAL, var4);
      return var6;
   }

   protected void defineSynchedData(Builder var1) {
      var1.define(DATA_EXIT, false);
      var1.define(DATA_CLOSING, false);
      var1.define(DATA_DIMENSIONAL, false);
      var1.define(DATA_GRAND, false);
   }

   public Vec3 getCenter() {
      return this.position().add(0.0, this.halfHeight(), 0.0);
   }

   protected boolean hasLifetime() {
      return true;
   }

   protected boolean playSpawnSounds() {
      return true;
   }

   protected boolean forceFullyOpen() {
      return false;
   }

   public boolean isMachine() {
      return false;
   }

   protected void setFlags(boolean var1, boolean var2, boolean var3) {
      this.entityData.set(DATA_EXIT, var1);
      this.entityData.set(DATA_DIMENSIONAL, var2);
      this.entityData.set(DATA_GRAND, var3);
   }

   private int closeDuration() {
      // 2.122: a machine's rift closes slowly enough to read: it narrows to a seam, then the seam zips shut from both
      // ends (it used to snap shut in under a second)
      return this.isMachine() ? 50 : (this.isGrand() ? 32 : 14);
   }

   public boolean isGrand() {
      return (Boolean)this.entityData.get(DATA_GRAND);
   }

   public float scale() {
      return this.isGrand() ? 2.8F : 1.0F;
   }

   public float halfHeight() {
      return 2.4F * this.scale();
   }

   public float halfWidth() {
      return 0.95F * this.scale();
   }

   public AABB getBoundingBoxForCulling() {
      return this.getBoundingBox().inflate(4.0F * this.scale(), 3.0F * this.scale(), 4.0F * this.scale());
   }

   public boolean isExit() {
      return (Boolean)this.entityData.get(DATA_EXIT);
   }

   public boolean isDimensional() {
      return (Boolean)this.entityData.get(DATA_DIMENSIONAL);
   }

   public boolean isClosing() {
      return (Boolean)this.entityData.get(DATA_CLOSING);
   }

   public void close() {
      if (this.level() instanceof ServerLevel var1 && !var1.isPositionEntityTicking(this.blockPosition())) {
         this.discard();
      } else {
         if (!this.isClosing()) {
            this.entityData.set(DATA_CLOSING, true);
            this.level()
               .playSound(
                  null,
                  this.getX(),
                  this.getY() + this.halfHeight(),
                  this.getZ(),
                  (SoundEvent)SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                  SoundSource.PLAYERS,
                  1.2F,
                  1.4F
               );
         }
      }
   }

   public boolean isExpired(long var1) {
      return this.hasLifetime() && this.spawnTime >= 0L && var1 - this.spawnTime > 400L;
   }

   public float instability() {
      return 0.0F;
   }

   private boolean closingSeen;

   public boolean closingSeen() {
      return this.closingSeen;
   }

   public float getOpenness(float var1) {
      return Mth.lerp(var1, this.prevOpenness, this.openness);
   }

   public void tick() {
      super.tick();
      if (this.level().isClientSide) {
         this.prevOpenness = this.openness;
         if (this.isClosing()) {
            this.closingSeen = true;
         }
         // 2.137: once a rift has started to close it only ever closes. (If the closing flag dropped for a tick the rift
         // used to swell back open before finishing.)
         if (this.closingSeen) {
            this.openness = Math.max(0.0F, this.openness - 1.0F / this.closeDuration());
         } else if (this.forceFullyOpen()) {
            this.openness = 1.0F;
         } else {
            this.openness = Math.min(1.0F, this.openness + (1.08F - this.openness) * (this.isGrand() ? 0.045F : 0.12F));
         }

         this.spawnParticles();
      } else {
         if (this.tickCount == 1 && this.playSpawnSounds()) {
            this.level()
               .playSound(null, this.getX(), this.getY() + this.halfHeight(), this.getZ(), SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 1.0F, 1.2F);
            this.level()
               .playSound(null, this.getX(), this.getY() + this.halfHeight(), this.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.8F, 1.3F);
         }

         if (this.tickCount % (this.isMachine() ? 100 : 40) == 0 && !this.isClosing()) {
            this.level()
               .playSound(
                  null,
                  this.getX(),
                  this.getY() + this.halfHeight(),
                  this.getZ(),
                  SoundEvents.PORTAL_AMBIENT,
                  SoundSource.PLAYERS,
                  this.isMachine() ? 0.35F : 0.6F,
                  0.8F
               );
         }

         if (this.isClosing() && this.isMachine() && this.closeTicks == this.closeDuration() - 2 && this.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            // 2.137: no flash at the end (it read as the rift popping back open). The rift folds in to a point; a few
            // sparks drift off from where it was
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, this.getX(), this.getY() + this.halfHeight(), this.getZ(), 14, 0.05, 0.05, 0.05, 0.03);
            sl.playSound(null, this.getX(), this.getY() + this.halfHeight(), this.getZ(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 2.0F, 0.6F);
         }
         if (this.isClosing() && ++this.closeTicks > this.closeDuration() + 2) {
            this.discard();
         }

         if (this.hasLifetime()) {
            long var1 = this.level().getGameTime();
            if (this.spawnTime < 0L) {
               this.spawnTime = var1;
            }

            long var3 = var1 - this.spawnTime;
            if (var3 > 460L) {
               this.discard();
            } else if (var3 > 400L) {
               this.close();
            }
         }
      }
   }

   private void spawnParticles() {
      float var1 = this.openness;
      if (!(var1 < 0.05F)) {
         Vec3 var2 = this.getCenter();
         RandomSource var3 = this.random;
         boolean var4 = this.isMachine();
         float var5 = this.instability();
         if (!var4 || !(var5 <= 0.0F) || (this.tickCount & 1) != 1) {
            if (!this.isExit()) {
               int var6 = var4 ? 6 + (int)(var5 * 10.0F) : (this.isGrand() ? 24 : 10);

               for (int var7 = 0; var7 < var6; var7++) {
                  double var8 = (var3.nextDouble() - 0.5) * 10.0 * this.scale();
                  double var10 = (var3.nextDouble() - 0.5) * 10.0 * this.scale();
                  double var12 = (var3.nextDouble() - 0.5) * 10.0 * this.scale();
                  this.level()
                     .addParticle(ParticleTypes.PORTAL, var2.x, var2.y + (var3.nextDouble() - 0.5) * this.halfHeight() * var1, var2.z, var8, var10, var12);
               }
            } else {
               int var14 = var4 ? 5 + (int)(var5 * 8.0F) : 8;

               for (int var17 = 0; var17 < var14; var17++) {
                  double var20 = (var3.nextDouble() - 0.5) * 0.8;
                  double var21 = (var3.nextDouble() - 0.5) * 0.8;
                  double var22 = (var3.nextDouble() - 0.5) * 0.8;
                  this.level()
                     .addParticle(
                        ParticleTypes.REVERSE_PORTAL, var2.x, var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight() * var1, var2.z, var20, var21, var22
                     );
               }
            }

            for (int var15 = 0; var15 < (var4 ? 1 : 2) + (int)(var5 * 4.0F); var15++) {
               double var18 = var3.nextDouble() * Math.PI * 2.0;
               this.level()
                  .addParticle(
                     ParticleHelper.UNSTABLE_ENDER,
                     var2.x + Math.cos(var18) * this.halfWidth() * var1 * 1.2,
                     var2.y + Math.sin(var18) * this.halfHeight() * var1,
                     var2.z,
                     0.0,
                     0.0,
                     0.0
                  );
            }

            if (var3.nextFloat() < 0.7F) {
               this.level()
                  .addParticle(
                     ParticleTypes.END_ROD,
                     var2.x,
                     var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight() * var1,
                     var2.z,
                     (var3.nextDouble() - 0.5) * 0.3,
                     (var3.nextDouble() - 0.5) * 0.3,
                     (var3.nextDouble() - 0.5) * 0.3
                  );
            }

            if (this.isDimensional() && var3.nextFloat() < 0.5F) {
               this.level()
                  .addParticle(
                     ParticleTypes.SOUL_FIRE_FLAME,
                     var2.x + (var3.nextDouble() - 0.5) * this.halfWidth() * 2.0,
                     var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight() * var1,
                     var2.z,
                     0.0,
                     0.02,
                     0.0
                  );
            }

            if (var5 > 0.0F && var3.nextFloat() < var5) {
               this.level()
                  .addParticle(
                     ParticleTypes.LAVA,
                     var2.x + (var3.nextDouble() - 0.5) * this.halfWidth() * 2.0,
                     var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight(),
                     var2.z,
                     0.0,
                     0.0,
                     0.0
                  );
               this.level()
                  .addParticle(ParticleTypes.LARGE_SMOKE, var2.x, var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight(), var2.z, 0.0, 0.03, 0.0);
            }

            if (this.isGrand() && !var4) {
               for (int var16 = 0; var16 < 10; var16++) {
                  double var19 = var3.nextDouble() * Math.PI * 2.0;
                  double var9 = this.halfWidth() * (1.5 + var3.nextDouble() * 2.5);
                  this.level()
                     .addParticle(
                        ParticleTypes.WAX_OFF,
                        var2.x + Math.cos(var19) * var9,
                        var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight(),
                        var2.z + Math.sin(var19) * var9,
                        0.0,
                        0.0,
                        0.0
                     );
               }

               if (var3.nextFloat() < 0.6F) {
                  this.level()
                     .addParticle(
                        ParticleTypes.FIREWORK,
                        var2.x,
                        var2.y + (var3.nextDouble() - 0.5) * 2.0 * this.halfHeight() * var1,
                        var2.z,
                        (var3.nextDouble() - 0.5) * 0.4,
                        (var3.nextDouble() - 0.5) * 0.4,
                        (var3.nextDouble() - 0.5) * 0.4
                     );
               }
            }

            if (var3.nextFloat() < 0.4F) {
               this.level()
                  .addParticle(
                     ParticleTypes.ASH,
                     var2.x + (var3.nextDouble() - 0.5) * 6.0 * this.scale(),
                     var2.y - this.halfHeight() - 1.0,
                     var2.z + (var3.nextDouble() - 0.5) * 6.0,
                     0.0,
                     0.1,
                     0.0
                  );
            }
         }
      }
   }

   public boolean shouldBeSaved() {
      return !this.hasLifetime() && super.shouldBeSaved();
   }

   public boolean isPickable() {
      return false;
   }

   public boolean isPushable() {
      return false;
   }

   public boolean shouldRenderAtSqrDistance(double var1) {
      return var1 < 16384.0;
   }

   protected void readAdditionalSaveData(CompoundTag var1) {
   }

   protected void addAdditionalSaveData(CompoundTag var1) {
   }
}
