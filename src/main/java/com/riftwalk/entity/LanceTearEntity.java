package com.riftwalk.entity;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.machine.RiftLanceBlockEntity;
import com.riftwalk.registry.ModEntities;
import com.riftwalk.registry.ModSounds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.SynchedEntityData.Builder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

public class LanceTearEntity extends Entity {
   public static final int EXIT_FIRE_AT = 8;
   public static final int BEAM_TICKS = 24;
   public static final int CLOSE_TICKS = 12;
   public static final int FADE_TICKS = 6;
   public static final ResourceKey<DamageType> LANCE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, RiftWalkMod.id("rift_lance"));
   private static final EntityDataAccessor<Boolean> EXIT = SynchedEntityData.defineId(LanceTearEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Vector3f> BEAM = SynchedEntityData.defineId(LanceTearEntity.class, EntityDataSerializers.VECTOR3);
   private static final EntityDataAccessor<Integer> FIRE = SynchedEntityData.defineId(LanceTearEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> COLLAPSED = SynchedEntityData.defineId(LanceTearEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Long> BIRTH = SynchedEntityData.defineId(LanceTearEntity.class, EntityDataSerializers.LONG);
   @Nullable
   private UUID shooter;
   @Nullable
   private UUID target;
   private float damage;
   private boolean collapsing;
   private boolean opened;
   private boolean fired;
   private boolean closing;
   @Nullable
   private ResourceKey<Level> panelDim;
   @Nullable
   private BlockPos panelPos;

   public void reportTo(ResourceKey<Level> var1, BlockPos var2) {
      this.panelDim = var1;
      this.panelPos = var2.immutable();
   }

   public LanceTearEntity(EntityType<? extends LanceTearEntity> var1, Level var2) {
      super(var1, var2);
      this.noPhysics = true;
   }

   public static LanceTearEntity create(Level var0, Vec3 var1, Vec3 var2, boolean var3, @Nullable UUID var4, @Nullable UUID var5, float var6, int var7) {
      LanceTearEntity var8 = new LanceTearEntity((EntityType<? extends LanceTearEntity>)ModEntities.LANCE_TEAR.get(), var0);
      var8.setPos(var1.x, var1.y, var1.z);
      Vec3 var9 = var2.subtract(var1);
      var8.entityData.set(BEAM, new Vector3f((float)var9.x, (float)var9.y, (float)var9.z));
      var8.entityData.set(EXIT, var3);
      var8.entityData.set(FIRE, var7);
      var8.entityData.set(BIRTH, var0.getGameTime());
      var8.shooter = var4;
      var8.target = var5;
      var8.damage = var6;
      return var8;
   }

   protected void defineSynchedData(Builder var1) {
      var1.define(EXIT, true);
      var1.define(BEAM, new Vector3f(0.0F, 0.0F, 1.0F));
      var1.define(FIRE, 8);
      var1.define(COLLAPSED, false);
      var1.define(BIRTH, Long.MIN_VALUE);
   }

   public int age() {
      long var1 = (Long)this.entityData.get(BIRTH);
      return var1 == Long.MIN_VALUE ? this.tickCount : (int)Math.max(0L, Math.min(100000L, this.level().getGameTime() - var1));
   }

   public boolean shouldBeSaved() {
      return false;
   }

   public boolean isExit() {
      return (Boolean)this.entityData.get(EXIT);
   }

   public int getFireAt() {
      return (Integer)this.entityData.get(FIRE);
   }

   public int closeFrom() {
      return this.getFireAt() + 24;
   }

   public int life() {
      return this.closeFrom() + 12 + 6;
   }

   public boolean isCollapsed() {
      return (Boolean)this.entityData.get(COLLAPSED);
   }

   @Nullable
   public UUID getTargetId() {
      return this.target;
   }

   public void collapse() {
      if (!this.collapsing) {
         this.collapsing = true;
         this.entityData.set(FIRE, this.age() - 24);
         this.entityData.set(COLLAPSED, true);
      }
   }

   public Vector3f getBeam() {
      return (Vector3f)this.entityData.get(BEAM);
   }

   public void tick() {
      super.tick();
      if (this.level().isClientSide) {
         com.riftwalk.client.LanceImpact.clientTick(this);
         if (this.age() < this.closeFrom() && this.random.nextInt(2) == 0) {
            Vec3 var6 = this.position();
            double var7 = this.random.nextDouble() * Math.PI * 2.0;
            Vec3 var8 = var6.add(Math.cos(var7) * 1.2, (this.random.nextDouble() - 0.5) * 2.6, Math.sin(var7) * 1.2);
            Vec3 var9 = var6.subtract(var8).scale(0.12);
            this.level().addParticle(ParticleTypes.FLAME, var8.x, var8.y, var8.z, var9.x, var9.y, var9.z);
         }
      } else {
         ServerLevel var1 = (ServerLevel)this.level();
         int var2 = this.age();
         if (this.isExit() && !this.collapsing && var2 < this.getFireAt() && this.target != null && var2 % 2 == 0) {
            Entity var3 = var1.getEntity(this.target);
            if (var3 != null && var3.isAlive()) {
               Vec3 var4 = var3.position().add(0.0, var3.getBbHeight() * 0.6, 0.0);
               Vec3 var5 = var4.subtract(this.position());
               this.entityData.set(BEAM, new Vector3f((float)var5.x, (float)var5.y, (float)var5.z));
            }
         }

         if (!this.opened) {
            this.opened = true;
            var1.playSound(
               null,
               this.getX(),
               this.getY(),
               this.getZ(),
               (SoundEvent)ModSounds.RIFT_LANCE_TEAR.get(),
               SoundSource.PLAYERS,
               2.2F,
               0.95F + this.random.nextFloat() * 0.1F
            );
         }
         if (!this.fired && var2 >= this.getFireAt() && !this.collapsing) {
            this.fired = true;
            var1.playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.RIFT_LANCE_FIRE.get(), SoundSource.PLAYERS, 3.5F, 1.0F);
            if (this.isExit()) {
               this.strike(var1);
            }
         }

         if (!this.closing && var2 >= this.closeFrom() + 4) {
            this.closing = true;
            var1.playSound(null, this.getX(), this.getY(), this.getZ(), (SoundEvent)ModSounds.RIFT_LANCE_CLOSE.get(), SoundSource.PLAYERS, 1.6F, 1.0F);
         }

         if (var2 >= this.life()) {
            var1.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 14, 0.3, 0.9, 0.3, 0.02);
            this.discard();
         }
      }
   }

   public static BlockHitResult clipSolid(BlockGetter var0, Vec3 var1, Vec3 var2) {
      double var3 = RiftConfig.<Double>get(RiftConfig.LANCE_STOPPED_BY);
      return (BlockHitResult)BlockGetter.traverseBlocks(var1, var2, var0, (var4, var5) -> {
         BlockState var6 = var4.getBlockState(var5);
         if (!stopsLance(var6, var3)) {
            return null;
         }

         VoxelShape var7 = var6.getCollisionShape(var4, var5, CollisionContext.empty());
         return var4.clipWithInteractionOverride(var1, var2, var5, var7, var6);
      }, var2x -> {
         Vec3 var3x = var1.subtract(var2);
         return BlockHitResult.miss(var2, Direction.getNearest(var3x.x, var3x.y, var3x.z), BlockPos.containing(var2));
      });
   }

   public static boolean stopsLance(BlockState var0, double var1) {
      if (var0.isAir() || var0.is(com.riftwalk.registry.ModBlocks.RIFT_BODY.get())) {
         return false;               // 0.3.7.16: a machine's own unseen body never stops its Lance
      } else {
         return !var0.is(Blocks.BEDROCK) && !var0.is(Blocks.BARRIER) ? var0.getBlock().getExplosionResistance() >= var1 : true;
      }
   }

   private void strike(ServerLevel var1) {
      Vec3 var2 = this.position();
      Vec3 var3 = new Vec3(this.getBeam());
      Vec3 var4 = var2.add(var3);
      Entity var5 = this.target != null ? var1.getEntity(this.target) : null;
      boolean sees = false;
      if (var5 != null && var5.isAlive() && var5.distanceToSqr(var2) < 1024.0) {
         Vec3 var6 = var5.position().add(0.0, var5.getBbHeight() * 0.6, 0.0);
         BlockHitResult var7 = clipSolid(var1, var2, var6);
         if (var7.getType() == Type.MISS) {
            var4 = var6;
            sees = true;
         }
      }

      Vec3 var17 = var4.subtract(var2).normalize();
      Vec3 var18 = var4.add(var17.scale(3.0));
      BlockHitResult var8 = clipSolid(var1, var2, var18);
      Vec3 var9 = var8.getType() == Type.MISS ? var18 : var8.getLocation();
      // 1.0.0 (owner: ALL "didn't kill all targeted"): a beam with a target it can see strikes that target. Before, it
      // struck the first creature along its line, so in a herd two beams could land on one animal and a third go unhit.
      final Entity aimed = sees ? var5 : null;
      EntityHitResult var10 = aimed == null ? null : ProjectileUtil.getEntityHitResult(
         var1, this, var2, var9, new AABB(var2, var9).inflate(1.0), var0 -> var0 == aimed && !var0.isSpectator()
            && !(var0 instanceof Player var1x && var1x.isCreative()), 0.4F
      );
      if (var10 == null) {
         var10 = ProjectileUtil.getEntityHitResult(
         var1,
         this,
         var2,
         var9,
         new AABB(var2, var9).inflate(1.0),
         var0 -> var0.isAlive()
            && var0.isPickable()
            && !var0.isSpectator()
            && !(var0 instanceof LanceTearEntity)
            && !(var0 instanceof Player var1x && var1x.isCreative()),
         0.4F
      );
      }
      // 1.0.0 (owner: "make sure that it can't break the ward"): a ward with RIFTS on stops the Lance at its edge. Nothing
      // inside is struck, and the ward takes no load from it (covers, not blocks), so no number of beams can trip a pylon.
      if (var10 != null && com.riftwalk.machine.Wards.covers(var1, var10.getEntity().position().add(0.0, 0.1, 0.0), com.riftwalk.machine.Wards.RIFTS)) {
         var10 = null;
      }
      if (var10 != null) {
         var9 = var10.getLocation();
      }

      this.entityData.set(BEAM, new Vector3f((float)(var9.x - var2.x), (float)(var9.y - var2.y), (float)(var9.z - var2.z)));
      boolean var11 = false;
      if (var10 != null && var10.getEntity() instanceof LivingEntity var12) {
         ServerPlayer var21 = this.shooter != null ? var1.getServer().getPlayerList().getPlayer(this.shooter) : null;
         DamageSource var14 = new DamageSource(var1.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(LANCE_DAMAGE), this, var21);
         var12.invulnerableTime = 0;
         float var15 = Math.max(
            this.damage > 0.0F ? this.damage : RiftConfig.<Double>get(RiftConfig.LANCE_DAMAGE).floatValue(),
            var12.getHealth() + var12.getAbsorptionAmount() + 20.0F
         );
         if (var21 instanceof ServerPlayer var16) {
            if (RiftCompat.canStrikeAt(var16, var12)) {
               RiftCompat.underOwnRules(this, () -> var12.hurt(var14, var15));
            }
         } else {
            var12.hurt(var14, var15);
         }

         var11 = this.target != null && this.target.equals(var12.getUUID()) && (var12.isDeadOrDying() || !var12.isAlive());
      }

      if (!var11 && var5 instanceof LivingEntity var19 && !var19.isAlive()) {
         var11 = true;
      }

      if (this.panelDim != null && this.panelPos != null) {
         ServerLevel var20 = var1.getServer().getLevel(this.panelDim);
         if (var20 != null && var20.isLoaded(this.panelPos) && var20.getBlockEntity(this.panelPos) instanceof RiftLanceBlockEntity var22) {
            var22.onStrike(var11);
         }
      }

      var1.sendParticles(ParticleTypes.EXPLOSION, var9.x, var9.y, var9.z, 3, 0.3, 0.3, 0.3, 0.0);
      var1.sendParticles(ParticleTypes.LAVA, var9.x, var9.y, var9.z, 12, 0.4, 0.3, 0.4, 0.1);
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var9.x, var9.y, var9.z, 40, 0.5, 0.5, 0.5, 0.6);
      var1.playSound(null, var9.x, var9.y, var9.z, (SoundEvent)ModSounds.RIFT_LANCE_FIRE.get(), SoundSource.PLAYERS, 2.0F, 1.25F);
   }

   protected void readAdditionalSaveData(CompoundTag var1) {
   }

   protected void addAdditionalSaveData(CompoundTag var1) {
   }

   public boolean isPickable() {
      return false;
   }

   public boolean isPushable() {
      return false;
   }

   public boolean shouldRenderAtSqrDistance(double var1) {
      return var1 < 65536.0;
   }

   public AABB getBoundingBoxForCulling() {
      Vec3 var1 = new Vec3(this.getBeam());
      return new AABB(this.position(), this.position().add(var1)).inflate(3.0);
   }
}
