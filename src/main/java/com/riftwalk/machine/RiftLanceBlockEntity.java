package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.entity.LanceTearEntity;
import com.riftwalk.machine.LinkHost.Channel;
import com.riftwalk.network.LanceActionPayload;
import com.riftwalk.network.LanceStatePayload;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.common.Tags.EntityTypes;
import net.neoforged.neoforge.network.PacketDistributor;

public class RiftLanceBlockEntity extends BlockEntity implements LinkHost {
   public static final int SWEEP_TICKS = 50;
   private static final int[] RADII = new int[]{256, 64, 16, 4};
   private static final int MAX_CREATURES = 48;
   private static final int PER_PLAYER = 12;
   private boolean armed;
   @Nullable
   private UUID selected;
   private boolean selectedIsPlayer = true;
   private String targetName = "";
   private int sweep;
   private int sweepTicks = -1;
   private final float[] circles = new float[12];
   private long lockUntil;
   private long cooldownUntil;
   private long purgedFor = Long.MIN_VALUE;
   private long firedAt = -4611686018427387904L;
   private String lockedDim = "";
   private double radarX;
   private double radarZ;
   private double machineX;
   private double machineZ;
   private boolean machineKnown;
   private long lockedAt = -4611686018427387904L;
   private double anchorX;
   private double anchorZ;
   private float[] contacts = new float[0];
   public static final float LOCK_VIEW = 24.0F;
   private boolean hidden;
   private String status = "";
   private String statusArg = "";
   @Nullable
   private BlockPos projector;
   private long lastScan = -4611686018427387904L;
   @Nullable
   private UUID operator;
   public static final float LOCAL_VIEW = 48.0F;
   private static final int LOCAL_MAX = 32;
   public static final int KIND_PLAYER = 0;
   public static final int KIND_HOSTILE = 1;
   public static final int KIND_OTHER = 2;
   private float[] local = new float[0];
   private long pressedAt = -4611686018427387904L;
   private long chargeStart = -4611686018427387904L;
   private long strikeAt = -4611686018427387904L;
   private boolean strikeKilled;
   private boolean armedSeen;
   private boolean armInit;
   private long armedChangedAt = -4611686018427387904L;
   private double shownX;
   private double shownZ;
   private double prevShownX;
   private double prevShownZ;
   private boolean shownInit;

   public RiftLanceBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_LANCE.get(), var1, var2);
   }

   public boolean isArmed() {
      return this.armed;
   }

   public int getSweep() {
      return this.sweep;
   }

   public float getSweepProgress() {
      return this.sweepTicks < 0 ? -1.0F : this.sweepTicks / 50.0F;
   }

   public boolean isLocked(long var1) {
      return this.sweep == 4 && var1 <= this.lockUntil;
   }

   public String getTargetName() {
      return this.targetName;
   }

   public long getCooldownUntil() {
      return this.cooldownUntil;
   }

   public long getFiredAt() {
      return this.firedAt;
   }

   public boolean isHidden() {
      return this.hidden;
   }

   public float[] getCircles() {
      return this.circles;
   }

   public double getRadarX() {
      return this.radarX;
   }

   public double getRadarZ() {
      return this.radarZ;
   }

   public long getLockedAt() {
      return this.lockedAt;
   }

   public double getAnchorX() {
      return this.anchorX;
   }

   public double getAnchorZ() {
      return this.anchorZ;
   }

   public float[] getContacts() {
      return this.contacts;
   }

   public boolean isMachineKnown() {
      return this.machineKnown;
   }

   public double getMachineX() {
      return this.machineX;
   }

   public double getMachineZ() {
      return this.machineZ;
   }

   public boolean isTargetHere() {
      return this.level != null && this.lockedDim.equals(this.level.dimension().location().toString());
   }

   @Nullable
   public RiftProjectorBlockEntity projector() {
      if (this.level == null) {
         return null;
      }

      if (this.projector != null && this.level.getBlockEntity(this.projector) instanceof RiftProjectorBlockEntity var1 && var1.isFormed()) {
         return var1;
      }

      this.projector = null;
      if (this.level.getGameTime() - this.lastScan < 40L) {
         return null;
      }

      this.lastScan = this.level.getGameTime();
      BlockPos var10 = RiftProjectorMultiblock.findController(this.level, this.worldPosition);
      if (var10 != null
         && this.level.getBlockEntity(var10) instanceof RiftProjectorBlockEntity var11
         && var11.isFormed()
         && RiftProjectorMultiblock.lancePos(var10, var11.getFacing()).equals(this.worldPosition)) {
         this.projector = var10.immutable();
         return var11;
      }

      int var12 = (Integer)RiftConfig.get(RiftConfig.LANCE_PANEL_RANGE);
      double var13 = Double.MAX_VALUE;

      for (BlockPos var6 : BlockPos.betweenClosed(this.worldPosition.offset(-var12, -var12 / 2, -var12), this.worldPosition.offset(var12, var12 / 2, var12))) {
         if (this.level.getBlockState(var6).is((Block)ModBlocks.RIFT_PROJECTOR.get())
            && this.level.getBlockEntity(var6) instanceof RiftProjectorBlockEntity var7
            && var7.isFormed()) {
            double var16 = var6.distSqr(this.worldPosition);
            if (var16 < var13) {
               var13 = var16;
               this.projector = var6.immutable();
            }
         }
      }

      return this.projector != null && this.level.getBlockEntity(this.projector) instanceof RiftProjectorBlockEntity var14 ? var14 : null;
   }

   public Level linkLevel() {
      return this.level;
   }

   public BlockPos linkPos() {
      return this.worldPosition;
   }

   public boolean linkAlive() {
      return !this.isRemoved() && this.level != null && this.level.isLoaded(this.worldPosition);
   }

   public List<Channel> linkChannels() {
      return RiftChannels.LANCE;
   }

   @Override
   public int linkSwitch(Channel var1) {
      // 2.149 (review B3): KEY shows whether the Lance is armed (it could be armed with the key showing off)
      return var1.key().equals("arm") ? (this.armed ? 15 : 0) : -1;
   }

   public int linkOutput(Channel var1) {
      long var2 = this.level == null ? 0L : this.level.getGameTime();
      boolean var4 = var2 < this.cooldownUntil;
      boolean var5 = var2 < this.chargeStart + 200L + 20L;

      return switch (var1.key()) {
         case "ready" -> this.armed && this.isLocked(var2) && !var4 && !var5 && this.isPowered() ? 15 : 0;
         case "armed" -> this.armed ? 15 : 0;
         case "locked" -> this.isLocked(var2) ? 15 : 0;
         case "charging" -> var5 ? 15 : 0;
         case "cooling" -> var4 ? 15 : 0;
         case "fault" -> this.statusIsProblem() ? 15 : 0;
         case "sweep" -> Math.min(15, this.sweep * 15 / 4);
         case "energy" -> {
            RiftProjectorBlockEntity var8 = this.projector();
            yield var8 == null ? 0 : var8.linkOutput(RiftChannels.ENERGY);
         }
         default -> 0;
      };
   }

   public void linkInput(Channel var1, int var2, int var3, long var4) {
      if (this.level instanceof ServerLevel var6) {
         switch (var1.key()) {
            case "card":
               if (var2 == 0 && var3 > 0) {
                  com.riftwalk.compat.CardLock.swiped(var6, this);
               }
               break;
            case "arm":
               // 2.167: with a card reader tuned to the Lance, turning the KEY on needs a card swiped first
               if (var3 > 0 && !this.armed && !com.riftwalk.compat.CardLock.ok(var6, this)) {
                  com.riftwalk.compat.CardLock.refuse(var6, this);
                  break;
               }
               if (var3 > 0 != this.armed) {
                  this.toggleArm(null);
               }
               break;
            case "purge":
               // 2.118: PURGE blows the barrel through with coolant. Once per shot, it halves what is left of the
               // cool-down
               if (var2 == 0 && var3 > 0) {
                  long now = var6.getGameTime();
                  if (now < this.cooldownUntil && this.purgedFor != this.cooldownUntil) {
                     this.cooldownUntil = now + (this.cooldownUntil - now) / 2L;
                     this.purgedFor = this.cooldownUntil;
                     net.minecraft.world.phys.Vec3 at = net.minecraft.world.phys.Vec3.atCenterOf(this.worldPosition).add(0.0, 1.0, 0.0);
                     var6.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, at.x, at.y, at.z, 40, 0.4, 0.4, 0.4, 0.12);
                     var6.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 2.0F, 0.7F);
                     this.setStatus("ui.riftwalk.lance.status.purged", "");
                     this.sync();
                  } else {
                     var6.playSound(null, this.worldPosition, net.minecraft.sounds.SoundEvents.DISPENSER_FAIL, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 0.8F);
                  }
               }
               break;
            case "seek":
            case "fire":
               if (var2 > 0 || var3 == 0) {
                  return;
               }

               ServerPlayer var9 = this.remoteOperator(var6);
               if (var9 == null) {
                  this.setStatus("ui.riftwalk.lance.status.no_operator", "");
                  this.sync();
                  return;
               }

               if (var1.key().equals("seek")) {
                  this.seek(var9);
                  this.sync();
               } else {
                  this.pressButton(var9);
               }
         }
      }
   }

   @Nullable
   private ServerPlayer remoteOperator(ServerLevel var1) {
      if (this.operator != null) {
         ServerPlayer var2 = var1.getServer().getPlayerList().getPlayer(this.operator);
         if (var2 != null) {
            return var2;
         }
      }

      RiftProjectorBlockEntity var4 = this.projector();
      UUID var3 = var4 == null ? null : var4.getOwner();
      return var3 == null ? null : var1.getServer().getPlayerList().getPlayer(var3);
   }

   public void setRemoved() {
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
      }

      super.setRemoved();
   }

   public void openFor(ServerPlayer var1) {
      this.operator = var1.getUUID();
      if (!(Boolean)RiftConfig.get(RiftConfig.LANCE_ENABLED)) {
         TimeBubble.bar(var1, Component.translatable("ui.riftwalk.lance.disabled").withStyle(ChatFormatting.RED));
      } else {
         var1.openMenu(
            new SimpleMenuProvider(
               (var1x, var2, var3) -> new RiftLanceMenu(var1x, var2, this.worldPosition), Component.translatable("block.riftwalk.rift_lance")
            ),
            var1x -> var1x.writeBlockPos(this.worldPosition)
         );
         this.sendState(var1);
      }
   }

   @Nullable
   private Entity resolve(MinecraftServer var1) {
      if (this.selected == null) {
         return null;
      }

      if (this.selectedIsPlayer) {
         return var1.getPlayerList().getPlayer(this.selected);
      }

      for (ServerLevel var3 : var1.getAllLevels()) {
         Entity var4 = var3.getEntity(this.selected);
         if (var4 != null) {
            return var4.isAlive() ? var4 : null;
         }
      }

      return null;
   }

   @Nullable
   private String targetProblem(ServerPlayer var1, @Nullable Entity var2, boolean var3) {
      if (var2 == null || !var2.isAlive()) {
         return this.selectedIsPlayer ? "ui.riftwalk.lance.status.offline" : "ui.riftwalk.lance.status.gone";
      }

      if (var2 == var1) {
         return "ui.riftwalk.lance.status.self";
      }

      if (var2 instanceof ServerPlayer var4) {
         if (!(Boolean)RiftConfig.get(RiftConfig.LANCE_HITS_PLAYERS) || !var1.server.isPvpAllowed()) {
            return "ui.riftwalk.lance.status.no_pvp";
         }

         if (var4.isCreative() || var4.isSpectator()) {
            return "ui.riftwalk.lance.status.untouchable";
         }
      } else {
         if (!(Boolean)RiftConfig.get(RiftConfig.LANCE_HITS_CREATURES)) {
            return "ui.riftwalk.lance.status.no_creatures";
         }

         if (!(Boolean)RiftConfig.get(RiftConfig.LANCE_HITS_BOSSES) && var2.getType().is(EntityTypes.BOSSES)) {
            return "ui.riftwalk.lance.status.boss";
         }

         if (RiftCompat.isFriendlyPet(var1, var2)) {
            return "ui.riftwalk.lance.status.protected";
         }

         if (!(var2.level() instanceof ServerLevel var5) || !var5.isPositionEntityTicking(var2.blockPosition())) {
            return "ui.riftwalk.lance.status.gone";
         }
      }

      return var3 && !RiftCompat.canStrikeAt(var1, var2) ? "ui.riftwalk.lance.status.claimed" : null;
   }

   private List<LanceStatePayload.Entry> creatures(ServerPlayer var1) {
      ArrayList var2 = new ArrayList();
      if (!(Boolean)RiftConfig.get(RiftConfig.LANCE_HITS_CREATURES)) {
         return var2;
      }

      int var3 = (Integer)RiftConfig.get(RiftConfig.LANCE_CREATURE_CHUNKS);

      for (ServerPlayer var5 : var1.server.getPlayerList().getPlayers()) {
         if (!var5.isSpectator()) {
            ServerLevel var6 = var5.serverLevel();
            ChunkPos var7 = var5.chunkPosition();
            AABB var8 = new AABB(
               var7.getMinBlockX() - var3 * 16,
               var6.getMinBuildHeight(),
               var7.getMinBlockZ() - var3 * 16,
               var7.getMaxBlockX() + 1 + var3 * 16,
               var6.getMaxBuildHeight(),
               var7.getMaxBlockZ() + 1 + var3 * 16
            );
            List var9 = var6.getEntitiesOfClass(
               LivingEntity.class, var8, var1x -> !(var1x instanceof Player) && var1x.isAlive() && var6.isPositionEntityTicking(var1x.blockPosition())
            );
            var9.sort(Comparator.comparingDouble((LivingEntity var1x) -> var1x.distanceToSqr(var5)));
            int var10 = 0;

            for (LivingEntity var12 : (java.lang.Iterable<LivingEntity>)(Object)(var9)) {
               if (var10++ >= (Integer)RiftConfig.get(RiftConfig.LANCE_CREATURES_PER_PLAYER) || var2.size() >= (Integer)RiftConfig.get(RiftConfig.LANCE_CREATURES_LISTED)) {
                  break;
               }

               boolean var13 = !(Boolean)RiftConfig.get(RiftConfig.LANCE_HITS_BOSSES) && var12.getType().is(EntityTypes.BOSSES)
                  || RiftCompat.isFriendlyPet(var1, var12)
                  || !RiftCompat.canStrikeAt(var1, var12);
               var2.add(
                  new LanceStatePayload.Entry(
                     var12.getUUID(),
                     var12.getDisplayName().getString(),
                     var6.dimension().location().toString(),
                     var13,
                     var5.getGameProfile().getName(),
                     (int)Math.sqrt(var12.distanceToSqr(var5))
                  )
               );
            }
         }
      }

      return var2;
   }

   public void serverTick() {
      if (this.level instanceof ServerLevel var1) {
         long var8 = var1.getGameTime();
         if (this.sweepTicks >= 0 && ++this.sweepTicks >= 50) {
            this.completeSweep(var1);
         }

         if (this.sweep == 4 && var8 > this.lockUntil) {
            this.sweep = this.selectedIsPlayer ? 2 : 0;
            this.setStatus("ui.riftwalk.lance.status.lock_lost", "");
            this.sync();
         }

         if (var8 % 20L == 0L && this.selected != null) {
            Entity var4 = this.resolve(var1.getServer());
            if (var4 == null) {
               if (this.sweep > 0) {
                  this.resetSeek();
                  this.setStatus(this.selectedIsPlayer ? "ui.riftwalk.lance.status.offline" : "ui.riftwalk.lance.status.gone", this.targetName);
                  this.sync();
               }
            } else if (this.sweep > 0 && !this.lockedDim.isEmpty() && !var4.level().dimension().location().toString().equals(this.lockedDim)) {
               this.resetSeek();
               this.setStatus("ui.riftwalk.lance.status.changed_dim", this.targetName);
               this.sync();
            }
         }

         CreateHook.links(var1, this, "lance");
         if (var8 % 10L == 0L) {
            this.refreshPower(var1);
            this.refreshRadar(var1);

            for (ServerPlayer var5 : var1.players()) {
               if (var5.containerMenu instanceof RiftLanceMenu var6 && var6.getPos().equals(this.worldPosition)) {
                  this.sendState(var5);
               }
            }
         }
      }
   }

   private void refreshPower(ServerLevel var1) {
      RiftProjectorBlockEntity var2 = this.projector();
      boolean var3 = var2 != null && var2.isFormed() && !var2.isBreakerOpen();
      BlockState var4 = this.getBlockState();
      if (var4.hasProperty(RiftLanceBlock.POWERED) && (Boolean)var4.getValue(RiftLanceBlock.POWERED) != var3) {
         var1.setBlock(this.worldPosition, (BlockState)var4.setValue(RiftLanceBlock.POWERED, var3), 18);
         BlockState var5 = var1.getBlockState(this.worldPosition.above());
         if (var5.is(var4.getBlock())) {
            var1.setBlock(this.worldPosition.above(), (BlockState)var5.setValue(RiftLanceBlock.POWERED, var3), 18);
         }

         if (!var3 && this.sweepTicks >= 0) {
            this.sweepTicks = -1;
            this.setStatus("ui.riftwalk.lance.status.breaker", "");
            this.sync();
         }
      }
   }

   public boolean isPowered() {
      BlockState var1 = this.getBlockState();
      return var1.hasProperty(RiftLanceBlock.POWERED) && (Boolean)var1.getValue(RiftLanceBlock.POWERED);
   }

   private void refreshRadar(ServerLevel var1) {
      boolean var2 = false;
      RiftProjectorBlockEntity var3 = this.projector();
      if (var3 != null) {
         double var4 = var3.getBlockPos().getX() + 0.5;
         double var6 = var3.getBlockPos().getZ() + 0.5;
         if (!this.machineKnown || var4 != this.machineX || var6 != this.machineZ) {
            this.machineX = var4;
            this.machineZ = var6;
            this.machineKnown = true;
            var2 = true;
         }
      }

      if (this.isLocked(var1.getGameTime())) {
         Entity var10 = this.resolve(var1.getServer());
         if (var10 != null) {
            if (Math.abs(var10.getX() - this.radarX) > 0.3 || Math.abs(var10.getZ() - this.radarZ) > 0.3) {
               this.radarX = var10.getX();
               this.radarZ = var10.getZ();
               var2 = true;
            }

            double var5 = this.radarX - this.anchorX;
            double var7 = this.radarZ - this.anchorZ;
            if (var5 * var5 + var7 * var7 > 207.36F) {
               this.anchorX = this.radarX;
               this.anchorZ = this.radarZ;
               var2 = true;
            }

            float[] var9 = nearbyContacts(var10);
            if (!Arrays.equals(var9, this.contacts)) {
               this.contacts = var9;
               var2 = true;
            }
         }
      }

      float[] var11 = this.isPowered() && this.machineKnown ? this.localContacts(var1) : new float[0];
      if (!Arrays.equals(var11, this.local)) {
         this.local = var11;
         var2 = true;
      }

      if (var2) {
         this.sync();
      }
   }

   public float[] getLocal() {
      return this.local;
   }

   private float[] localContacts(ServerLevel var1) {
      double var2 = 48.0;
      AABB var4 = new AABB(
         this.machineX - var2, this.worldPosition.getY() - 32, this.machineZ - var2, this.machineX + var2, this.worldPosition.getY() + 48, this.machineZ + var2
      );
      List var5 = var1.getEntitiesOfClass(
         LivingEntity.class,
         var4,
         var3 -> var3.isAlive()
            && !var3.isSpectator()
            && !var3.isInvisible()
            && !(var3 instanceof ArmorStand)
            && (var3.getX() - this.machineX) * (var3.getX() - this.machineX) + (var3.getZ() - this.machineZ) * (var3.getZ() - this.machineZ) <= var2 * var2
      );
      var5.sort(
         Comparator.comparingDouble(
            (LivingEntity var1x) -> (var1x.getX() - this.machineX) * (var1x.getX() - this.machineX) + (var1x.getZ() - this.machineZ) * (var1x.getZ() - this.machineZ)
         )
      );
      int var6 = Math.min(32, var5.size());
      float[] var7 = new float[var6 * 3];

      for (int var8 = 0; var8 < var6; var8++) {
         LivingEntity var9 = (LivingEntity)var5.get(var8);
         var7[var8 * 3] = (float)Math.round((var9.getX() - this.machineX) * 2.0) / 2.0F;
         var7[var8 * 3 + 1] = (float)Math.round((var9.getZ() - this.machineZ) * 2.0) / 2.0F;
         var7[var8 * 3 + 2] = var9 instanceof Player ? 0.0F : (var9 instanceof Enemy ? 1.0F : 2.0F);
      }

      return var7;
   }

   private static float[] nearbyContacts(Entity var0) {
      List var1 = var0.level()
         .getEntitiesOfClass(
            LivingEntity.class, var0.getBoundingBox().inflate(24.0, 8.0, 24.0), var1x -> var1x != var0 && var1x.isAlive() && !var1x.isSpectator()
         );
      var1.sort(Comparator.comparingDouble((LivingEntity var1x) -> var1x.distanceToSqr(var0)));
      int var2 = Math.min(8, var1.size());
      float[] var3 = new float[var2 * 2];

      for (int var4 = 0; var4 < var2; var4++) {
         var3[var4 * 2] = (float)Math.round((((LivingEntity)var1.get(var4)).getX() - var0.getX()) * 2.0) / 2.0F;
         var3[var4 * 2 + 1] = (float)Math.round((((LivingEntity)var1.get(var4)).getZ() - var0.getZ()) * 2.0) / 2.0F;
      }

      return var3;
   }

   private void resetSeek() {
      this.sweep = 0;
      this.sweepTicks = -1;
      this.hidden = false;
      this.lockedDim = "";
   }

   private void setStatus(String var1, String var2) {
      this.status = var1;
      this.statusArg = var2;
   }

   public void select(ServerPlayer var1, UUID var2) {
      if (!var2.equals(this.selected)) {
         this.clearKill();
         ServerPlayer var3 = var1.server.getPlayerList().getPlayer(var2);
         UUID var4 = this.selected;
         boolean var5 = this.selectedIsPlayer;
         this.selected = var2;
         this.selectedIsPlayer = var3 != null;
         Entity var6 = this.resolve(var1.server);
         String var7 = this.targetProblem(var1, var6, !(var6 instanceof Player));
         if (var7 != null) {
            this.setStatus(var7, var6 != null ? var6.getDisplayName().getString() : "");
            this.selected = var4;
            this.selectedIsPlayer = var5;
         } else {
            this.targetName = var6.getDisplayName().getString();
            this.resetSeek();
            this.setStatus("ui.riftwalk.lance.status.selected", this.targetName);
            this.sync();
         }
      }
   }

   public void seek(ServerPlayer var1) {
      RiftProjectorBlockEntity var2 = this.projector();
      if (var2 == null) {
         this.setStatus("ui.riftwalk.lance.status.no_projector", "");
      } else if (var2.isBreakerOpen()) {
         this.setStatus("ui.riftwalk.lance.status.breaker", "");
      } else if (this.selected == null) {
         this.setStatus("ui.riftwalk.lance.status.pick", "");
      } else if (this.sweepTicks < 0 && this.sweep < 4) {
         this.clearKill();
         Entity var3 = this.resolve(var1.server);
         String var4 = this.targetProblem(var1, var3, !(var3 instanceof Player));
         if (var4 != null) {
            this.setStatus(var4, var3 != null ? var3.getDisplayName().getString() : this.targetName);
         } else {
            int var5 = (Integer)RiftConfig.get(RiftConfig.LANCE_SEEK_COST);
            if (!var2.lanceDrain(var5)) {
               this.setStatus("ui.riftwalk.lance.status.no_power", String.format("%,d", new Object[]{var5 / 1000}));
            } else {
               this.sweepTicks = 0;
               this.setStatus("ui.riftwalk.lance.status.sweeping", Integer.toString(this.sweep + 1));
               this.level.playSound(null, this.worldPosition, (SoundEvent)ModSounds.RIFT_LANCE_SEEK.get(), SoundSource.BLOCKS, 1.0F, 0.9F + 0.1F * this.sweep);
               this.sync();
            }
         }
      }
   }

   private void completeSweep(ServerLevel var1) {
      this.sweepTicks = -1;
      Entity var2 = this.resolve(var1.getServer());
      if (var2 == null) {
         this.resetSeek();
         this.setStatus(this.selectedIsPlayer ? "ui.riftwalk.lance.status.offline" : "ui.riftwalk.lance.status.gone", this.targetName);
         this.sync();
      } else {
         this.lockedDim = var2.level().dimension().location().toString();
         if (!this.selectedIsPlayer) {
            this.circles[0] = (float)var2.getX();
            this.circles[1] = (float)var2.getZ();
            this.circles[2] = RADII[3];
            this.sweep = 4;
            this.radarX = var2.getX();
            this.radarZ = var2.getZ();
            this.lock(var1);
         } else if (this.sweep >= 2 && var2 instanceof ServerPlayer var3 && isHidden(var3)) {
            this.hidden = true;
            this.setStatus("ui.riftwalk.lance.status.hidden", this.targetName);
            this.sync();
         } else {
            this.hidden = false;
            int var13 = this.sweep;
            float var4 = RADII[var13];
            double var5 = 0.0;
            double var7 = 0.0;
            if (var13 < 3) {
               double var9 = var1.random.nextDouble() * Math.PI * 2.0;
               double var11 = Math.sqrt(var1.random.nextDouble()) * var4 * 0.6;
               var5 = Math.cos(var9) * var11;
               var7 = Math.sin(var9) * var11;
            }

            this.circles[var13 * 3] = (float)(var2.getX() + var5);
            this.circles[var13 * 3 + 1] = (float)(var2.getZ() + var7);
            this.circles[var13 * 3 + 2] = var4;
            this.sweep = var13 + 1;
            this.radarX = this.sweep == 4 ? var2.getX() : this.circles[var13 * 3];
            this.radarZ = this.sweep == 4 ? var2.getZ() : this.circles[var13 * 3 + 1];
            if (this.sweep == 4) {
               this.lock(var1);
            } else {
               this.setStatus("ui.riftwalk.lance.status.narrowed", Integer.toString(RADII[var13]));
               this.sync();
            }
         }
      }
   }

   private void lock(ServerLevel var1) {
      this.lockUntil = var1.getGameTime() + ((Integer)RiftConfig.get(RiftConfig.LANCE_LOCK_SECONDS)).intValue() * 20L;
      this.lockedAt = var1.getGameTime();
      double var2 = var1.random.nextDouble() * Math.PI * 2.0;
      this.anchorX = this.radarX + Math.cos(var2) * 24.0 * 0.25;
      this.anchorZ = this.radarZ + Math.sin(var2) * 24.0 * 0.25;
      Entity var4 = this.resolve(var1.getServer());
      if (var4 != null) {
         this.contacts = nearbyContacts(var4);
      }

      this.setStatus("ui.riftwalk.lance.status.locked", this.targetName);
      this.level.playSound(null, this.worldPosition, (SoundEvent)ModSounds.RIFT_LANCE_LOCK.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
      this.sync();
   }

   private static boolean isHidden(ServerPlayer var0) {
      int var1 = (Integer)RiftConfig.get(RiftConfig.LANCE_HIDE_DEPTH);
      if (var1 > 0 && !var0.level().dimensionType().hasCeiling()) {
         int var2 = var0.level().getHeight(Types.MOTION_BLOCKING_NO_LEAVES, var0.getBlockX(), var0.getBlockZ());
         return var0.getY() < var2 - var1;
      } else {
         return false;
      }
   }

   public void toggleArm(ServerPlayer var1) {
      this.armed = !this.armed;
      if (this.armed) {
         this.clearKill();
      }

      this.level.playSound(null, this.worldPosition, (SoundEvent)ModSounds.RIFT_LANCE_KEY.get(), SoundSource.BLOCKS, 1.0F, this.armed ? 1.0F : 0.85F);
      this.setStatus(this.armed ? "ui.riftwalk.lance.status.armed" : "ui.riftwalk.lance.status.safe", "");
      this.sync();
   }

   public long getPressedAt() {
      return this.pressedAt;
   }

   public boolean statusIsProblem() {
      return !this.status.endsWith(".armed")
         && !this.status.endsWith(".safe")
         && !this.status.endsWith(".charging")
         && !this.status.endsWith(".wild")
         && !this.status.endsWith(".opening")
         && !this.status.endsWith(".fired")
         && !this.status.isEmpty();
   }

   public Component statusLine() {
      return Component.translatable(this.status, new Object[]{this.statusArg})
         .withStyle(!this.status.endsWith(".armed") && !this.status.endsWith(".charging") ? ChatFormatting.GOLD : ChatFormatting.RED);
   }

   public void pressButton(ServerPlayer var1) {
      if (this.level instanceof ServerLevel var2) {
         if (var1 != null) {
            this.operator = var1.getUUID();
         }

         if (!this.armed) {
            this.setStatus("ui.riftwalk.lance.status.not_armed", "");
            this.level.playSound(null, this.worldPosition, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.8F, 1.3F);
         } else {
            this.pressedAt = var2.getGameTime();
            this.level.playSound(null, this.worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.6F);
            this.fire(var1);
            this.sync();
         }
      }
   }

   public void fire(ServerPlayer var1) {
      if (this.level instanceof ServerLevel var2) {
         long var10 = var2.getGameTime();
         if (!this.armed) {
            this.setStatus("ui.riftwalk.lance.status.not_armed", "");
         } else if (var10 < this.cooldownUntil) {
            this.setStatus("ui.riftwalk.lance.status.cooling", Long.toString((this.cooldownUntil - var10 + 19L) / 20L));
         } else {
            boolean var5 = !this.isLocked(var10);
            RiftProjectorBlockEntity var6 = this.projector();
            if (var6 == null) {
               this.setStatus("ui.riftwalk.lance.status.no_projector", "");
            } else if (var6.isEstopped()) {
               this.setStatus("ui.riftwalk.lance.status.estop", Long.toString((var6.getEstopUntil() - var10 + 19L) / 20L));
            } else if (!var6.hasField()) {
               this.setStatus("ui.riftwalk.lance.status.no_field", "");
            } else if (!var6.canFireLance()) {
               this.setStatus(var6.isBreakerOpen() ? "ui.riftwalk.lance.status.breaker" : "ui.riftwalk.lance.status.busy", "");
            } else {
               Entity var7 = var5 ? this.randomTarget(var1) : this.resolve(var1.server);
               if (var5 && var7 == null) {
                  this.setStatus("ui.riftwalk.lance.status.no_lock", "");
               } else {
                  String var8 = this.targetProblem(var1, var7, true);
                  if (var8 == null) {
                     if (var6.lanceEntrance(var2) == null) {
                        this.setStatus("ui.riftwalk.lance.status.blocked", "");
                     } else {
                        int var9 = (Integer)RiftConfig.get(RiftConfig.LANCE_SHOT_COST);
                        if (var6.getEnergyStored() < var9) {
                           this.setStatus("ui.riftwalk.lance.status.no_power", String.format("%,d", new Object[]{var9 / 1000}));
                        } else if (!var6.startLance(var1, var7, ((Double)RiftConfig.get(RiftConfig.LANCE_DAMAGE)).floatValue(), var9, this.worldPosition)) {
                           this.setStatus("ui.riftwalk.lance.status.busy", "");
                        } else {
                           this.chargeStart = var10;
                           if (var5) {
                              this.setStatus("ui.riftwalk.lance.status.wild", "");
                           } else {
                              this.lockUntil = Math.max(this.lockUntil, var10 + 200L + 60L);
                              this.setStatus("ui.riftwalk.lance.status.charging", this.targetName);
                           }

                           this.sync();
                        }
                     }
                  } else {
                     this.setStatus(var8, !var5 && var7 != null ? var7.getDisplayName().getString() : this.targetName);
                  }
               }
            }
         }
      }
   }

   /**
    * 2.137: the ALL button. One Lance shot, with a beam for every creature on the scan list that the Lance is allowed to
    * hit (the same list the CREATURES tab shows, minus allies, protected pets and, by config, bosses). Needs the same
    * things a normal shot does (armed, cooled down, the Generator free and powered); it does not need a lock.
    */
   public void fireAll(ServerPlayer var1) {
      if (this.level instanceof ServerLevel var2 && var1 != null) {
         long now = var2.getGameTime();
         this.operator = var1.getUUID();
         RiftProjectorBlockEntity gen = this.projector();
         if (!this.armed) {
            this.setStatus("ui.riftwalk.lance.status.not_armed", "");
         } else if (now < this.cooldownUntil) {
            this.setStatus("ui.riftwalk.lance.status.cooling", Long.toString((this.cooldownUntil - now + 19L) / 20L));
         } else if (gen == null) {
            this.setStatus("ui.riftwalk.lance.status.no_projector", "");
         } else if (gen.isEstopped()) {
            this.setStatus("ui.riftwalk.lance.status.estop", Long.toString((gen.getEstopUntil() - now + 19L) / 20L));
         } else if (!gen.hasField()) {
            this.setStatus("ui.riftwalk.lance.status.no_field", "");
         } else if (!gen.canFireLance()) {
            this.setStatus(gen.isBreakerOpen() ? "ui.riftwalk.lance.status.breaker" : "ui.riftwalk.lance.status.busy", "");
         } else {
            ArrayList<Entity> targets = new ArrayList<>();
            for (LanceStatePayload.Entry e : this.creatures(var1)) {
               if (e.ally()) {
                  continue;
               }
               for (ServerLevel lv : var1.server.getAllLevels()) {
                  Entity en = lv.getEntity(e.id());
                  if (en != null) {
                     if (en.isAlive() && this.targetProblem(var1, en, true) == null) {
                        targets.add(en);
                     }
                     break;
                  }
               }
            }
            int cost = (Integer)RiftConfig.get(RiftConfig.LANCE_SHOT_COST);
            if (targets.isEmpty()) {
               this.setStatus("ui.riftwalk.lance.status.no_creatures", "");
            } else if (gen.lanceEntrance(var2) == null) {
               this.setStatus("ui.riftwalk.lance.status.blocked", "");
            } else if (gen.getEnergyStored() < cost) {
               this.setStatus("ui.riftwalk.lance.status.no_power", String.format("%,d", new Object[]{cost / 1000}));
            } else if (!gen.startLance(var1, targets.get(0), ((Double)RiftConfig.get(RiftConfig.LANCE_DAMAGE)).floatValue(), cost, this.worldPosition)) {
               this.setStatus("ui.riftwalk.lance.status.busy", "");
            } else {
               ArrayList<UUID> rest = new ArrayList<>();
               for (int i = 1; i < targets.size(); i++) {
                  rest.add(targets.get(i).getUUID());
               }
               gen.lanceExtras(rest);
               this.chargeStart = now;
               this.pressedAt = now;
               this.setStatus("ui.riftwalk.lance.status.all", Integer.toString(targets.size()));
            }
         }
         this.sync();
      }
   }

   @Nullable
   private Entity randomTarget(ServerPlayer var1) {
      ArrayList var2 = new ArrayList();
      HashSet var3 = new HashSet();
      int var4 = (Integer)RiftConfig.get(RiftConfig.LANCE_CREATURE_CHUNKS);

      for (ServerPlayer var6 : var1.server.getPlayerList().getPlayers()) {
         if (!var6.isSpectator()) {
            ServerLevel var7 = var6.serverLevel();
            ChunkPos var8 = var6.chunkPosition();
            AABB var9 = new AABB(
               var8.getMinBlockX() - var4 * 16,
               var7.getMinBuildHeight(),
               var8.getMinBlockZ() - var4 * 16,
               var8.getMaxBlockX() + 1 + var4 * 16,
               var7.getMaxBuildHeight(),
               var8.getMaxBlockZ() + 1 + var4 * 16
            );

            for (LivingEntity var11 : var7.getEntitiesOfClass(
               LivingEntity.class,
               var9,
               var1x -> var1x.isAlive() && !var1x.isSpectator() && !(var1x instanceof ArmorStand) && var7.isPositionEntityTicking(var1x.blockPosition())
            )) {
               if (var3.add(var11.getUUID()) && this.targetProblem(var1, var11, true) == null) {
                  var2.add(var11);
               }
            }
         }
      }

      return var2.isEmpty() ? null : (Entity)var2.get(var1.getRandom().nextInt(var2.size()));
   }

   public long getChargeStart() {
      return this.chargeStart;
   }

   public void onStrike(boolean var1) {
      if (this.level instanceof ServerLevel var2) {
         long var7 = var2.getGameTime();
         this.strikeAt = var7;
         this.strikeKilled = var1;
         if (var1) {
            this.resetSeek();
         } else if (this.sweep == 4) {
            long var5 = var7
               + ((Integer)RiftConfig.get(RiftConfig.LANCE_COOLDOWN)).intValue() * 20L
               + ((Integer)RiftConfig.get(RiftConfig.LANCE_LOCK_SECONDS)).intValue() * 20L;
            this.lockUntil = Math.max(this.lockUntil, var5);
            this.setStatus("ui.riftwalk.lance.status.survived", this.targetName);
         }

         this.sync();
      }
   }

   public boolean isKillLit() {
      return this.strikeKilled;
   }

   private void clearKill() {
      if (this.strikeKilled) {
         this.strikeKilled = false;
         this.sync();
      }
   }

   public void onLanceResult(boolean var1, String var2, String var3) {
      if (this.level instanceof ServerLevel var4) {
         long var7 = var4.getGameTime();
         if (var1 && var2.endsWith(".fired")) {
            this.chargeStart = -4611686018427387904L;
            this.cooldownUntil = var7 + ((Integer)RiftConfig.get(RiftConfig.LANCE_COOLDOWN)).intValue() * 20L;
            this.firedAt = var7;
            if (var7 - this.strikeAt <= 2L && !this.strikeKilled) {
               var2 = this.status;
               var3 = this.statusArg;
            }

            if (this.armed) {
               this.armed = false;
               this.level.playSound(null, this.worldPosition, (SoundEvent)ModSounds.RIFT_LANCE_KEY.get(), SoundSource.BLOCKS, 1.0F, 0.85F);
            }
         } else if (!var1) {
            this.chargeStart = -4611686018427387904L;
         }

         this.setStatus(var2, var3);
         this.sync();
      }
   }

   @Nullable
   public static Vec3 findExitSpot(ServerLevel var0, Vec3 var1) {
      double[] var2 = new double[]{12.0, 9.0, 7.0, 5.0, 4.0, 3.0};
      double[] var3 = new double[]{4.0, 2.5, 1.0, 5.5, 0.0};
      int var4 = 16;
      double var5 = var0.random.nextDouble() * Math.PI * 2.0;

      for (double var10 : var2) {
         for (double var15 : var3) {
            for (int var17 = 0; var17 < var4; var17++) {
               double var18 = var5 + var17 * Math.PI * 2.0 / var4;
               Vec3 var20 = var1.add(Math.cos(var18) * var10, var15, Math.sin(var18) * var10);
               BlockPos var21 = BlockPos.containing(var20);
               if (var0.isLoaded(var21)
                  && var0.getBlockState(var21).getCollisionShape(var0, var21).isEmpty()
                  && var0.getBlockState(var21.above()).getCollisionShape(var0, var21.above()).isEmpty()) {
                  BlockHitResult var22 = LanceTearEntity.clipSolid(var0, var20, var1);
                  if (var22.getType() == Type.MISS) {
                     return var20;
                  }
               }
            }
         }
      }

      return null;
   }

   private void sendState(ServerPlayer var1) {
      if (this.level instanceof ServerLevel var2) {
         long var17 = var2.getGameTime();
         ArrayList var5 = new ArrayList();

         for (ServerPlayer var7 : var2.getServer().getPlayerList().getPlayers()) {
            if (var7 != var1) {
               var5.add(
                  new LanceStatePayload.Entry(
                     var7.getUUID(),
                     var7.getGameProfile().getName(),
                     var7.level().dimension().location().toString(),
                     var7.isCreative() || var7.isSpectator(),
                     "",
                     -1
                  )
               );
            }
         }

         var5.addAll(this.creatures(var1));
         RiftProjectorBlockEntity var18 = this.projector();
         Vec3 var19 = var18 != null ? Vec3.atCenterOf(var18.getBlockPos()) : Vec3.atCenterOf(this.worldPosition);
         Entity var8 = this.resolve(var2.getServer());
         boolean var9 = this.isLocked(var17) && var8 != null;
         double var10 = 0.0;
         double var12 = 0.0;
         if (var9) {
            var10 = var8.getX();
            var12 = var8.getZ();
         } else if (this.sweep > 0) {
            var10 = this.circles[(this.sweep - 1) * 3];
            var12 = this.circles[(this.sweep - 1) * 3 + 1];
         }

         int var14 = -1;
         String var15 = var8 != null ? var8.level().dimension().location().toString() : "";
         if (this.sweep > 0 && var15.equals(var2.dimension().location().toString())) {
            var14 = (int)Math.sqrt((var10 - var19.x) * (var10 - var19.x) + (var12 - var19.z) * (var12 - var19.z));
         }

         float[] var16;
         if (!this.selectedIsPlayer && this.sweep == 4) {
            var16 = new float[]{this.circles[0], this.circles[1], this.circles[2]};
         } else {
            var16 = new float[this.sweep * 3];
            System.arraycopy(this.circles, 0, var16, 0, var16.length);
         }

         PacketDistributor.sendToPlayer(
            var1,
            new LanceStatePayload(
               this.worldPosition,
               var5,
               this.selected != null ? this.selected : LanceActionPayload.NONE,
               this.sweep,
               this.getSweepProgress(),
               var16,
               var9,
               var10,
               var12,
               var14,
               var15,
               var19.x,
               var19.z,
               this.armed,
               (int)Math.max(0L, this.cooldownUntil - var17),
               var18 != null ? var18.getEnergyStored() / 1000 : 0,
               (Integer)RiftConfig.get(RiftConfig.LANCE_SHOT_COST) / 1000,
               var18 != null,
               this.hidden,
               this.status,
               this.statusArg,
               this.anchorX,
               this.anchorZ,
               (int)Math.max(0L, Math.min(100000L, var17 - this.lockedAt)),
               this.contacts,
               this.local
            ),
            new CustomPacketPayload[0]
         );
      }
   }

   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   private void writeShared(CompoundTag var1) {
      var1.putBoolean("Armed", this.armed);
      var1.putInt("Sweep", this.sweep);
      var1.putInt("SweepTicks", this.sweepTicks);
      var1.putLong("LockUntil", this.lockUntil);
      var1.putLong("Cooldown", this.cooldownUntil);
      var1.putLong("Fired", this.firedAt);
      var1.putLong("Pressed", this.pressedAt);
      var1.putLong("Strike", this.strikeAt);
      var1.putBoolean("Killed", this.strikeKilled);
      var1.putString("TargetName", this.targetName);
      var1.putBoolean("Hidden", this.hidden);
      var1.putLong("Charge", this.chargeStart);
      int[] var2 = new int[this.circles.length];

      for (int var3 = 0; var3 < var2.length; var3++) {
         var2[var3] = Float.floatToIntBits(this.circles[var3]);
      }

      var1.putIntArray("Circles", var2);
      var1.putDouble("RX", this.radarX);
      var1.putDouble("RZ", this.radarZ);
      var1.putBoolean("MachineKnown", this.machineKnown);
      var1.putDouble("MX", this.machineX);
      var1.putDouble("MZ", this.machineZ);
      var1.putString("LockedDim", this.lockedDim);
      var1.putLong("LockedAt", this.lockedAt);
      var1.putDouble("AX", this.anchorX);
      var1.putDouble("AZ", this.anchorZ);
      int[] var6 = new int[this.contacts.length];

      for (int var4 = 0; var4 < var6.length; var4++) {
         var6[var4] = Float.floatToIntBits(this.contacts[var4]);
      }

      var1.putIntArray("Contacts", var6);
      int[] var7 = new int[this.local.length];

      for (int var5 = 0; var5 < var7.length; var5++) {
         var7[var5] = Float.floatToIntBits(this.local[var5]);
      }

      var1.putIntArray("Local", var7);
   }

   private void readShared(CompoundTag var1) {
      this.armed = var1.getBoolean("Armed");
      this.sweep = var1.getInt("Sweep");
      this.sweepTicks = var1.contains("SweepTicks") ? var1.getInt("SweepTicks") : -1;
      this.lockUntil = var1.getLong("LockUntil");
      this.cooldownUntil = var1.getLong("Cooldown");
      if (var1.contains("Fired")) {
         this.firedAt = var1.getLong("Fired");
      }

      if (var1.contains("Pressed")) {
         this.pressedAt = var1.getLong("Pressed");
      }

      if (var1.contains("Strike")) {
         this.strikeAt = var1.getLong("Strike");
      }

      this.strikeKilled = var1.getBoolean("Killed");
      this.targetName = var1.getString("TargetName");
      this.hidden = var1.getBoolean("Hidden");
      if (var1.contains("Charge")) {
         this.chargeStart = var1.getLong("Charge");
      }

      int[] var2 = var1.getIntArray("Circles");

      for (int var3 = 0; var3 < Math.min(var2.length, this.circles.length); var3++) {
         this.circles[var3] = Float.intBitsToFloat(var2[var3]);
      }

      this.radarX = var1.getDouble("RX");
      this.radarZ = var1.getDouble("RZ");
      this.machineKnown = var1.getBoolean("MachineKnown");
      this.machineX = var1.getDouble("MX");
      this.machineZ = var1.getDouble("MZ");
      this.lockedDim = var1.getString("LockedDim");
      if (var1.contains("LockedAt")) {
         this.lockedAt = var1.getLong("LockedAt");
      }

      this.anchorX = var1.getDouble("AX");
      this.anchorZ = var1.getDouble("AZ");
      int[] var7 = var1.getIntArray("Contacts");
      this.contacts = new float[var7.length];

      for (int var4 = 0; var4 < var7.length; var4++) {
         this.contacts[var4] = Float.intBitsToFloat(var7[var4]);
      }

      int[] var8 = var1.getIntArray("Local");
      float[] var5 = new float[var8.length - var8.length % 3];

      for (int var6 = 0; var6 < var5.length; var6++) {
         var5[var6] = Float.intBitsToFloat(var8[var6]);
      }

      this.local = var5;
   }

   public double shownX(float var1) {
      return this.prevShownX + (this.shownX - this.prevShownX) * var1;
   }

   public double shownZ(float var1) {
      return this.prevShownZ + (this.shownZ - this.prevShownZ) * var1;
   }

   public void clientTick() {
      if (this.sweepTicks >= 0 && this.sweepTicks < 50) {
         this.sweepTicks++;
      }

      this.prevShownX = this.shownX;
      this.prevShownZ = this.shownZ;
      if (this.shownInit && !(Math.abs(this.radarX - this.shownX) > 40.0) && !(Math.abs(this.radarZ - this.shownZ) > 40.0)) {
         this.shownX = this.shownX + (this.radarX - this.shownX) * 0.25;
         this.shownZ = this.shownZ + (this.radarZ - this.shownZ) * 0.25;
      } else {
         this.shownX = this.prevShownX = this.radarX;
         this.shownZ = this.prevShownZ = this.radarZ;
         this.shownInit = true;
      }

      if (!this.armInit) {
         this.armInit = true;
         this.armedSeen = this.armed;
      } else if (this.level != null && this.armed != this.armedSeen) {
         this.armedSeen = this.armed;
         this.armedChangedAt = this.level.getGameTime();
      }
   }

   public float armAnim(float var1) {
      if (this.level == null) {
         return this.armed ? 1.0F : 0.0F;
      }

      if (this.armInit && this.armed != this.armedSeen) {
         this.armedSeen = this.armed;
         this.armedChangedAt = this.level.getGameTime();
      }

      float var2 = Math.min(1.0F, Math.max(0.0F, ((float)(this.level.getGameTime() - this.armedChangedAt) + var1) / 8.0F));
      return this.armed ? var2 : 1.0F - var2;
   }

   public float getCooldownTotal() {
      return (float)Math.max(1L, this.cooldownUntil - this.firedAt);
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putBoolean("Armed", this.armed);
      if (this.selected != null) {
         var1.putUUID("Target", this.selected);
      }

      var1.putBoolean("TargetIsPlayer", this.selectedIsPlayer);
      var1.putString("TargetName", this.targetName);
      if (this.operator != null) {
         var1.putUUID("Operator", this.operator);
      }
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.armed = var1.getBoolean("Armed");
      this.selected = var1.hasUUID("Target") ? var1.getUUID("Target") : null;
      this.selectedIsPlayer = !var1.contains("TargetIsPlayer") || var1.getBoolean("TargetIsPlayer");
      this.targetName = var1.getString("TargetName");
      this.operator = var1.hasUUID("Operator") ? var1.getUUID("Operator") : null;
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = new CompoundTag();
      this.writeShared(var2);
      return var2;
   }

   public void handleUpdateTag(CompoundTag var1, Provider var2) {
      this.readShared(var1);
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   public void onDataPacket(Connection var1, ClientboundBlockEntityDataPacket var2, Provider var3) {
      this.readShared(var2.getTag());
   }
}
