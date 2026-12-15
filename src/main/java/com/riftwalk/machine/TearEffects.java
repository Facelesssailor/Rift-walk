package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.SkyRifts.Rift;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent.Post;

@EventBusSubscriber(modid = "riftwalk")
public final class TearEffects {
   private static final ResourceLocation GRAVITY_ID = ResourceLocation.fromNamespaceAndPath("riftwalk", "sky_tear_gravity");
   private static final ResourceLocation FALL_ID = ResourceLocation.fromNamespaceAndPath("riftwalk", "sky_tear_fall");
   private static final double AROUND = 48.0;
   private static final Set<LivingEntity> LIGHT = Collections.newSetFromMap(new WeakHashMap());
   private static final List<ItemEntity> FALLING = new ArrayList();
   private static final WeakHashMap<Animal, Long> STARING = new WeakHashMap();

   private TearEffects() {
   }

   @SubscribeEvent
   public static void onLevelTick(Post var0) {
      if (var0.getLevel() instanceof ServerLevel var1) {
         long var20 = var1.getGameTime();
         List var4 = SkyRifts.server(var1);
         boolean var5 = (Boolean)RiftConfig.get(RiftConfig.TEAR_WORLD);
         if (var20 % 10L == 0L) {
            lighten(var1, var5 && !var4.isEmpty() && RiftConfig.get(RiftConfig.TEAR_GRAVITY) ? var4 : List.of());
         }

         tickFalling(var1);
         if (var5 && !var4.isEmpty()) {
            boolean var6 = (Boolean)RiftConfig.get(RiftConfig.TEAR_WIND);
            boolean var7 = (Boolean)RiftConfig.get(RiftConfig.TEAR_GRAVITY);
            RandomSource var8 = var1.random;
            Rift[] var9 = new Rift[1];
            HashSet var10 = new HashSet();

            for (ServerPlayer var12 : var1.players()) {
               if (!var12.isSpectator()) {
                  float var13 = SkyRifts.under(var4, var12.getX(), var12.getZ(), var9);
                  if (!(var13 < 0.02F) || nearAny(var4, var12)) {
                     AABB var14 = var12.getBoundingBox().inflate(48.0, 24.0, 48.0);

                     for (Entity var16 : var1.getEntities(
                        (Entity)null, var14, var0x -> var0x instanceof ItemEntity || var0x instanceof ExperienceOrb || var0x instanceof Mob
                     )) {
                        if (var10.add(var16)) {
                           Rift[] var17 = new Rift[1];
                           float var18 = SkyRifts.under(var4, var16.getX(), var16.getZ(), var17);
                           if (!(var18 < 0.02F) && var17[0] != null) {
                              if ((var16 instanceof ItemEntity || var16 instanceof ExperienceOrb)
                                 && var7
                                 && !(var16 instanceof ItemEntity var19 && FALLING.contains(var19))) {
                                 hover(var1, var16, var18, var20);
                              }

                              if (var6) {
                                 blow(var16, var17[0], var18);
                              }
                           }
                        }
                     }

                     if (var6 && var20 % 20L == 0L) {
                        creatures(var1, var4, var14, var20, var8);
                     }

                     if ((Boolean)RiftConfig.get(RiftConfig.TEAR_CRYSTALS) && var20 % 100L == (var12.getId() & 63)) {
                        grow(var1, var4, var12, var8);
                     }

                     if ((Boolean)RiftConfig.get(RiftConfig.TEAR_ARRIVALS)
                        && var20 % 400L == (var12.getId() & 0xFF)
                        && var13 > 0.3F
                        && var9[0] != null
                        && var8.nextFloat() < 0.18F * var13) {
                        arrive(var1, var9[0], var12, var8);
                     }
                  }
               }
            }

            if (var6) {
               Iterator var21 = STARING.entrySet().iterator();

               while (var21.hasNext()) {
                  Entry var22 = (Entry)var21.next();
                  Animal var23 = (Animal)var22.getKey();
                  if (!var23.isRemoved() && var23.level() == var1 && var20 <= (Long)var22.getValue()) {
                     Rift[] var24 = new Rift[1];
                     if (!(SkyRifts.under(var4, var23.getX(), var23.getZ(), var24) < 0.02F) && var24[0] != null) {
                        Vec3 var25 = SkyRifts.underLine(var24[0], var23.getX(), var24[0].y(), var23.getZ());
                        var23.getLookControl().setLookAt(var25.x, var25.y, var25.z, 10.0F, 40.0F);
                     }
                  } else if (var23.isRemoved() || var20 > (Long)var22.getValue()) {
                     var21.remove();
                  }
               }
            }
         } else {
            STARING.keySet().removeIf(var1x -> var1x.isRemoved() || var1x.level() == var1);
         }
      }
   }

   private static boolean nearAny(List<Rift> var0, ServerPlayer var1) {
      for (int var2 = 0; var2 < 4; var2++) {
         double var3 = var2 * Math.PI / 2.0;
         if (SkyRifts.under(var0, var1.getX() + Math.cos(var3) * 48.0, var1.getZ() + Math.sin(var3) * 48.0, null) > 0.02F) {
            return true;
         }
      }

      return false;
   }

   private static void lighten(ServerLevel var0, List<Rift> var1) {
      if (!var1.isEmpty()) {
         for (ServerPlayer var3 : var0.players()) {
            for (LivingEntity var5 : var0.getEntitiesOfClass(LivingEntity.class, var3.getBoundingBox().inflate(48.0, 32.0, 48.0))) {
               if (SkyRifts.under(var1, var5.getX(), var5.getZ(), null) > 0.02F) {
                  LIGHT.add(var5);
               }
            }
         }
      }

      Iterator var6 = LIGHT.iterator();

      while (var6.hasNext()) {
         LivingEntity var7 = (LivingEntity)var6.next();
         if (var7.isRemoved() || var7.level() == var0) {
            float var8 = var7.isRemoved() ? 0.0F : SkyRifts.under(var1, var7.getX(), var7.getZ(), null);
            set(var7, Attributes.GRAVITY, GRAVITY_ID, -0.5 * var8, Operation.ADD_MULTIPLIED_BASE);
            set(var7, Attributes.FALL_DAMAGE_MULTIPLIER, FALL_ID, -0.6 * var8, Operation.ADD_MULTIPLIED_TOTAL);
            if (var8 <= 0.02F) {
               var6.remove();
            }
         }
      }
   }

   private static void set(LivingEntity var0, Holder<Attribute> var1, ResourceLocation var2, double var3, Operation var5) {
      AttributeInstance var6 = var0.getAttribute(var1);
      if (var6 != null) {
         AttributeModifier var7 = var6.getModifier(var2);
         if (Math.abs(var3) < 0.01) {
            if (var7 != null) {
               var6.removeModifier(var2);
            }
         } else if (var7 == null || !(Math.abs(var7.amount() - var3) < 0.02)) {
            var6.addOrUpdateTransientModifier(new AttributeModifier(var2, var3, var5));
         }
      }
   }

   private static void hover(ServerLevel var0, Entity var1, float var2, long var3) {
      int var5 = var0.getHeight(Types.MOTION_BLOCKING, Mth.floor(var1.getX()), Mth.floor(var1.getZ()));
      if (!(var1.getY() < var5 - 1)) {
         double var6 = var5 + 0.7 + 1.1 * var2 + 0.25 * Mth.sin((float)(var3 + var1.getId() * 13) * 0.08F);
         Vec3 var8 = var1.getDeltaMovement();
         double var9 = var1 instanceof ExperienceOrb ? 0.03 : 0.04;
         double var11 = var8.y * (1.0 - 0.06 * var2) + var9 * var2 + Mth.clamp((var6 - var1.getY()) * 0.01, -0.015, 0.015) * var2;
         var1.setDeltaMovement(var8.x, var11, var8.z);
         var1.hasImpulse = true;
      }
   }

   private static void blow(Entity var0, Rift var1, float var2) {
      Vec3 var3 = SkyRifts.underLine(var1, var0.getX(), var0.getY(), var0.getZ()).subtract(var0.position());
      double var4 = Math.hypot(var3.x, var3.z);
      if (!(var4 < 3.0)) {
         double var6 = (var0 instanceof Mob ? 0.012 : 0.0025) * var2 * Math.min(1.0, (var4 - 3.0) / 6.0);
         var0.setDeltaMovement(var0.getDeltaMovement().add(var3.x / var4 * var6, 0.0, var3.z / var4 * var6));
         var0.hasImpulse = true;
      }
   }

   private static void creatures(ServerLevel var0, List<Rift> var1, AABB var2, long var3, RandomSource var5) {
      for (Mob var7 : var0.getEntitiesOfClass(Mob.class, var2)) {
         Rift[] var8 = new Rift[1];
         float var9 = SkyRifts.under(var1, var7.getX(), var7.getZ(), var8);
         if (!(var9 < 0.1F) && var8[0] != null) {
            if (var7 instanceof Animal var10 && !var10.isLeashed()) {
               if (!STARING.containsKey(var10) && var5.nextFloat() < 0.15F * var9) {
                  STARING.put(var10, var3 + 40L + var5.nextInt(60));
               }

               if (var5.nextFloat() < 0.06F * var9 && !var10.getNavigation().isInProgress()) {
                  double var17 = var5.nextDouble() * Math.PI * 2.0;
                  double var15 = 6.0 + var5.nextDouble() * 6.0;
                  var10.getNavigation().moveTo(var10.getX() + Math.cos(var17) * var15, var10.getY(), var10.getZ() + Math.sin(var17) * var15, 1.6);
                  if (var5.nextInt(3) == 0) {
                     var10.playAmbientSound();
                  }
               }
            } else if (var7 instanceof EnderMan var11 && var11.getTarget() == null) {
               Vec3 var13 = SkyRifts.underLine(var8[0], var11.getX(), var11.getY(), var11.getZ());
               if (var13.distanceToSqr(var11.position()) > 64.0 && var5.nextFloat() < 0.4F) {
                  var11.getNavigation().moveTo(var13.x, var13.y, var13.z, 1.0);
               }
            } else if (var7 instanceof Villager var12 && var9 > 0.15F) {
               var12.getBrain().setMemory(MemoryModuleType.HEARD_BELL_TIME, var3);
            }
         }
      }
   }

   private static void grow(ServerLevel var0, List<Rift> var1, ServerPlayer var2, RandomSource var3) {
      for (int var4 = 0; var4 < 3; var4++) {
         double var5 = var2.getX() + (var3.nextDouble() - 0.5) * 80.0;
         double var7 = var2.getZ() + (var3.nextDouble() - 0.5) * 80.0;
         float var9 = SkyRifts.under(var1, var5, var7, null);
         if (!(var9 < 0.3F) && !(var3.nextFloat() > 0.12F * var9)) {
            int var10 = var0.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(var5), Mth.floor(var7));
            BlockPos var11 = BlockPos.containing(var5, var10, var7);
            if (var0.isLoaded(var11) && var0.getBlockState(var11).isAir()) {
               BlockState var12 = var0.getBlockState(var11.below());
               if (var12.isFaceSturdy(var0, var11.below(), Direction.UP) && var0.getFluidState(var11).isEmpty() && !crowded(var0, var11)) {
                  var0.setBlock(var11, ((RiftCrystalBlock)ModBlocks.RIFT_CRYSTAL.get()).defaultBlockState(), 3);
                  var0.playSound(null, var11, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7F, 0.8F + var3.nextFloat() * 0.3F);
                  var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var11.getX() + 0.5, var11.getY() + 0.3, var11.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.04);
                  return;
               }
            }
         }
      }
   }

   private static boolean crowded(ServerLevel var0, BlockPos var1) {
      int var2 = 0;

      for (BlockPos var4 : BlockPos.betweenClosed(var1.offset(-4, -2, -4), var1.offset(4, 2, 4))) {
         if (var0.getBlockState(var4).is((Block)ModBlocks.RIFT_CRYSTAL.get())) {
            if (++var2 >= 1) {
               return true;
            }
         }
      }

      return false;
   }

   private static void arrive(ServerLevel var0, Rift var1, ServerPlayer var2, RandomSource var3) {
      Vec3 var4 = null;

      for (int var5 = 0; var5 < 8 && var4 == null; var5++) {
         double var6 = var3.nextDouble() * Math.PI * 2.0;
         double var8 = 10.0 + var3.nextDouble() * 22.0;
         double var10 = var2.getX() + Math.cos(var6) * var8;
         double var12 = var2.getZ() + Math.sin(var6) * var8;
         if (!(SkyRifts.under(var1, var10, var12) < 0.3F) && var0.isLoaded(BlockPos.containing(var10, 0.0, var12))) {
            var4 = new Vec3(var10, var0.getHeight(Types.MOTION_BLOCKING, Mth.floor(var10), Mth.floor(var12)), var12);
         }
      }

      if (var4 != null) {
         if (var3.nextFloat() < 0.3F) {
            int var15 = 1 + var3.nextInt(3);

            for (int var16 = 0; var16 < var15; var16++) {
               Endermite var17 = (Endermite)EntityType.ENDERMITE.create(var0);
               if (var17 != null) {
                  var17.moveTo(var4.x + var3.nextGaussian(), var4.y + 0.2, var4.z + var3.nextGaussian(), var3.nextFloat() * 360.0F, 0.0F);
                  var17.finalizeSpawn(var0, var0.getCurrentDifficultyAt(var17.blockPosition()), MobSpawnType.EVENT, null);
                  var0.addFreshEntity(var17);
               }
            }

            var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var4.x, var4.y + 1.0, var4.z, 60, 1.2, 1.2, 1.2, 0.15);
            var0.playSound(null, var4.x, var4.y, var4.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.2F, 0.6F);
         } else {
            double var14 = Math.min(var2.getY() + 60.0, var1.y() - 6.0);
            if (var14 < var4.y + 20.0) {
               var14 = var4.y + 20.0;
            }

            for (ItemStack var18 : cache(var3)) {
               ItemEntity var9 = new ItemEntity(var0, var4.x + var3.nextGaussian() * 0.3, var14, var4.z + var3.nextGaussian() * 0.3, var18);
               var9.setDeltaMovement(var3.nextGaussian() * 0.02, -0.9, var3.nextGaussian() * 0.02);
               var9.setPickUpDelay(20);
               var0.addFreshEntity(var9);
               FALLING.add(var9);
            }

            var0.playSound(null, var4.x, var14, var4.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 4.0F, 0.5F);
         }
      }
   }

   private static List<ItemStack> cache(RandomSource var0) {
      ArrayList var1 = new ArrayList();
      var1.add(new ItemStack((ItemLike)ModBlocks.RIFT_SHARD.get(), 1 + var0.nextInt(3)));
      float var2 = var0.nextFloat();
      Item var3 = var2 < 0.25F
         ? Items.ENDER_PEARL
         : (
            var2 < 0.45F
               ? Items.CHORUS_FRUIT
               : (var2 < 0.62F ? Items.AMETHYST_SHARD : (var2 < 0.74F ? Items.END_STONE : (var2 < 0.78F ? Items.ECHO_SHARD : null)))
         );
      if (var2 >= 0.78F) {
         Item var4 = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "arcane_essence"));
         if (var4 != Items.AIR) {
            var3 = var4;
         }
      }

      if (var3 != null) {
         var1.add(new ItemStack(var3, var3 == Items.ECHO_SHARD ? 1 : (var3 == Items.ENDER_PEARL ? 1 + var0.nextInt(2) : 2 + var0.nextInt(4))));
      }

      return var1;
   }

   private static void tickFalling(ServerLevel var0) {
      if (!FALLING.isEmpty()) {
         Iterator var1 = FALLING.iterator();

         while (var1.hasNext()) {
            ItemEntity var2 = (ItemEntity)var1.next();
            if (var2.level() == var0) {
               if (var2.isRemoved()) {
                  var1.remove();
               } else if (!var2.onGround() && !var2.isInWater() && var2.tickCount <= 400) {
                  var0.sendParticles(ParticleTypes.END_ROD, var2.getX(), var2.getY() + 0.2, var2.getZ(), 2, 0.05, 0.3, 0.05, 0.01);
                  var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var2.getX(), var2.getY() + 0.5, var2.getZ(), 2, 0.1, 0.4, 0.1, 0.02);
               } else {
                  var0.sendParticles(ParticleTypes.END_ROD, var2.getX(), var2.getY() + 0.3, var2.getZ(), 24, 0.4, 0.2, 0.4, 0.12);
                  var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var2.getX(), var2.getY() + 0.3, var2.getZ(), 30, 0.6, 0.3, 0.6, 0.1);
                  var0.playSound(null, var2.getX(), var2.getY(), var2.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 1.5F, 0.6F);
                  var0.playSound(null, var2.getX(), var2.getY(), var2.getZ(), (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.4F, 1.6F);
                  var1.remove();
               }
            }
         }
      }
   }
}
