package com.riftwalk.machine;

import com.riftwalk.client.AnchorClient;
import com.riftwalk.registry.ModBlockEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RiftAnchorBlockEntity extends BlockEntity {
   public static final double RADIUS = 0.95;
   public static final int DWELL_TICKS = 30;
   private static final Map<UUID, Long> RIDING = new HashMap();
   private static final Map<UUID, Integer> DWELL = new HashMap();

   public RiftAnchorBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_ANCHOR.get(), var1, var2);
   }

   @Nullable
   public static SkyRifts.Rift over(List<SkyRifts.Rift> var0, BlockPos var1, double[] var2) {
      for (SkyRifts.Rift var4 : var0) {
         if (var4.exit() && !(var4.open() < 0.6F)) {
            double var5 = SkyRifts.overhead(var4, var1.getX() + 0.5, var1.getZ() + 0.5, 0.95);
            if (!Double.isNaN(var5) && !(var5 < var1.getY() + 4)) {
               var2[0] = var5;
               return var4;
            }
         }
      }

      return null;
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftAnchorBlockEntity var3) {
      if (var0 instanceof ServerLevel var4) {
         double[] var5 = new double[1];
         if (over(SkyRifts.server(var4), var1, var5) != null) {
            double var6 = var1.getX() + 0.5;
            double var8 = var1.getZ() + 0.5;
            double var10 = var1.getY() + 1;
            long var12 = var4.getGameTime();
            AABB var14 = new AABB(var6 - 1.3, var10 - 0.5, var8 - 1.3, var6 + 1.3, var5[0] + 14.0, var8 + 1.3);

            for (Entity var16 : var4.getEntities((Entity)null, var14, var0x -> var0x.isAlive() && !var0x.isSpectator() && !var0x.isPassenger())) {
               UUID var17 = var16.getUUID();
               double var18 = var16.getX() - var6;
               double var20 = var16.getZ() - var8;
               if (!(var18 * var18 + var20 * var20 > 0.9025) && !(var16 instanceof Player var22 && var22.getAbilities().flying)) {
                  Long var25 = (Long)RIDING.get(var17);
                  if (var25 == null || var12 - var25 > 4L || var12 < var25) {
                     if (var16.getY() > var10 + 1.0) {
                        continue;
                     }

                     int var23 = (Integer)DWELL.merge(var17, 1, Integer::sum);
                     if (var23 < 30) {
                        continue;
                     }

                     DWELL.remove(var17);
                     var4.playSound(null, var16.getX(), var16.getY(), var16.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.4F);
                  }

                  RIDING.put(var17, var12);
                  var16.fallDistance = 0.0F;
                  if (var16 instanceof LivingEntity var26) {
                     RiftSpireBlockEntity.floatUp(var26, (int)Mth.clamp(4.0 + (var16.getY() - var10) / 7.0, 4.0, 17.0));
                     if (!(var16 instanceof Player)) {
                        var16.setDeltaMovement(var16.getDeltaMovement().add((var6 - var16.getX()) * 0.08, 0.0, (var8 - var16.getZ()) * 0.08));
                        var16.hurtMarked = true;
                     }
                  } else {
                     Vec3 var24 = var16.getDeltaMovement();
                     var16.setDeltaMovement((var6 - var16.getX()) * 0.1, var24.y + (0.5 - var24.y) * 0.2, (var8 - var16.getZ()) * 0.1);
                     var16.hurtMarked = true;
                  }
               } else {
                  DWELL.remove(var17);
               }
            }

            if (var12 % 200L == 0L) {
               RIDING.values().removeIf(var2x -> var12 - var2x > 200L || var12 < var2x);
               if (DWELL.size() > 256) {
                  DWELL.clear();
               }
            }
         }
      }
   }

   public static void clientTick(Level var0, BlockPos var1, BlockState var2, RiftAnchorBlockEntity var3) {
      AnchorClient.tick(var0, var1);
   }
}
