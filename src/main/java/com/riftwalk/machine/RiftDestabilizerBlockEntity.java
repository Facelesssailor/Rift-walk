package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.client.ClientHooks;
import com.riftwalk.compat.AddonControls;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.compat.AddonControls.Want;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.compat.maps.MapMarkers;
import com.riftwalk.compat.maps.MapMarkers.Kind;
import com.riftwalk.compat.maps.MapMarkers.Marker;
import com.riftwalk.machine.Bubbles.Bubble;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags.EntityTypes;
import net.neoforged.neoforge.energy.EnergyStorage;

public class RiftDestabilizerBlockEntity extends BlockEntity implements LinkHost {
   public static final int COLUMN = 6;
   public static final float HOLD_STRENGTH = 0.5F;
   private final RiftDestabilizerBlockEntity.Buffer energy = new RiftDestabilizerBlockEntity.Buffer(
      (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_CAPACITY), (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_MAX_INPUT)
   ) {
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = super.receiveEnergy(var1, var2);
         if (var3 > 0 && !var2) {
            RiftDestabilizerBlockEntity.this.setChanged();
         }

         return var3;
      }
   };
   private boolean formed;
   private boolean on;
   private boolean powered;
   private float strength;
   // 2.108 overload control desk: DRIVE notch (0..2), SAFETIES key, the two auto-trip channels, strain 0..1, the
   // overload countdown, and whether the VENT button's cage is lifted
   private int drive;
   private boolean safeties = true;
   private int shownFalling;
   private int srvDir;
   private float lastSrv;
   private long lampTestUntil;
   private boolean wasReady;
   private boolean armedIgnite;

   /** 2.113: a refusal from a console shows why, on the action bar of anyone standing at the controls. */
   private void tellNear(String key) {
      if (this.level instanceof ServerLevel lv && key != null && !key.isEmpty()) {
         for (net.minecraft.server.level.ServerPlayer pl : lv.players()) {
            if (pl.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) < 24.0 * 24.0) {
               TimeBubble.bar(pl, net.minecraft.network.chat.Component.translatable(key));
            }
         }
      }
   }

   private boolean chanA = true;
   private boolean chanB = true;
   private float strain;
   private int overloadTicks;
   private boolean cageOpen;
   private long ruptureAt = -4611686018427387904L;
   private long trippedUntil = -4611686018427387904L;
   // 2.110 start-up procedure: mains (the breaker), the capacitor charge switch and charge (0..1, four drums), and the
   // last consequence event played as a Blender clip (1 stall, 2 slam, 3 drop) with when it happened
   private boolean mains = true;
   private boolean capOn;
   private float capCharge;
   private int eventKind;
   private long eventAt = -4611686018427387904L;
   public static final int EV_STALL = 1, EV_SLAM = 2, EV_DROP = 3;
   // 2.109 overload time effects: entities held still (position, velocity) during a stutter or the frozen blast
   private final java.util.Map<java.util.UUID, Vec3[]> held = new java.util.HashMap<>();
   private long thawAt = -1L;
   public static final int FREEZE_TICKS = 50;
   public static final int BLAST_LEAD = 8;
   public static final int OVERLOAD_TICKS = 900;
   public static final int VENT_CUTOFF = 100;
   private static final float[] DRIVE_SPIN = new float[]{1.0F, 1.5F, 2.2F};
   // 2.111: strain only climbs with the safeties out. Unprotected: drive 1 still drains, drive 2 fills in about four
   // minutes, drive 3 in about 75 seconds (was 40 s and 12 s).
   private static final float[] DRIVE_STRAIN = new float[]{-0.001F, 1.0F / 4800.0F, 1.0F / 1500.0F};
   // With the safeties armed the relief valves hold strain at a level instead: per drive, plus a little for each
   // bypassed channel or a rival field. Always well under the trip point.
   private static final float[] RELIEF_LEVEL = new float[]{0.0F, 0.3F, 0.45F};
   @Nullable
   private BlockPos serving;
   private Vec3 fieldCentre = Vec3.ZERO;
   private float fieldRadius;
   private long servedAt = -4611686018427387904L;
   private int syncedEnergyStep = -1;
   private float syncedStrength = -1.0F;
   public static final int DOWN_NONE = 0;
   public static final int DOWN_OFF = 1;
   public static final int DOWN_ESTOP = 2;
   public static final int DOWN_STARVED = 3;
   public static final int DOWN_COLLAPSED = 4;
   @Nullable
   private UUID owner;
   @Nullable
   private BlockPos rival;
   private int contestTicks;
   private long collapsedUntil = -4611686018427387904L;
   private int downCause = 0;
   private long downAt = -4611686018427387904L;
   private long estopUntil = -4611686018427387904L;
   private long pressedAt = -4611686018427387904L;
   private static final Map<Level, Set<RiftDestabilizerBlockEntity>> LIVE = new WeakHashMap();
   private final Map<UUID, Boolean> sides = new HashMap();
   private boolean registered;
   private boolean estopLit;
   private boolean wasStrange;
   private long thrownAt = -4611686018427387904L;
   private long nextOddSound;
   private long nextLull;
   public static final String ADRIFT = "riftwalk_adrift";
   @Nullable
   private AABB adriftBox;
   private float shown;
   private float prevShown;
   private float spin;
   private float prevSpin;
   private float clientEnergy;
   private float lever;
   private float prevLever;
   private float est;
   private int syncedUp = 160;
   private boolean freshStrength;
   public static final float[] RING_SPEED = new float[]{0.4F, -0.66F, 1.0F, 0.13F};
   private static final float[] RING_START = new float[]{0.0F, 0.07F, 0.14F, 0.21F};
   public static final float SHUTDOWN = 0.4F;
   private static final float TAU = (float) (Math.PI * 2);
   private final float[] ringAngle = new float[4];
   private final float[] prevRingAngle = new float[4];
   private final float[] ringSpeed = new float[4];
   private final boolean[] ringLocked = new boolean[]{true, true, true, true};
   private float jolt;
   private float prevJolt;
   private long pressSeen = -4611686018427387904L;
   private long downSeen = -4611686018427387904L;
   public final Map<UUID, Boolean> clientSides = new HashMap();
   public final List<float[]> crossRipples = new ArrayList();
   @Nullable
   public double[] cascadeState;
   public double lastPour = -1.0;
   public Object renderCache;
   public static final int FRAME_HEIGHT = 7;
   public static final int BREAKER_X = -1;
   public static final int ESTOP_X = 1;
   public static final int POST_Z = 2;

   public RiftDestabilizerBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_DESTABILIZER.get(), var1, var2);
   }

   public EnergyStorage getEnergy() {
      return this.energy;
   }

   public void setOwner(UUID var1) {
      this.owner = var1;
      this.setChanged();
   }

   @Nullable
   public BlockPos getRival() {
      return this.rival;
   }

   public long getCollapsedUntil() {
      return this.collapsedUntil;
   }

   public boolean isCollapsed() {
      return this.level != null && this.level.getGameTime() < this.collapsedUntil;
   }

   public boolean isLockedOut() {
      return this.isEstopped() || this.isCollapsed();
   }

   public int getDownCause() {
      return this.downCause;
   }

   public long getDownAt() {
      return this.downAt;
   }

   private void wentDown(int var1) {
      this.downCause = var1;
      this.downAt = this.level != null ? this.level.getGameTime() : 0L;
   }

   private boolean alliedWith(@Nullable UUID var1) {
      return this.owner != null && var1 != null && this.level instanceof ServerLevel var2 ? RiftCompat.ownersAllied(var2.getServer(), this.owner, var1) : true;
   }

   private void refreshInterference(ServerLevel var1) {
      int var2 = (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_INTERFERENCE_RANGE);
      RiftDestabilizerBlockEntity var3 = null;
      if (var2 > 0 && this.formed && this.strength > 0.0F) {
         Set var4 = (Set)LIVE.get(var1);
         double var5 = (double)var2 * var2;
         if (var4 != null) {
            for (RiftDestabilizerBlockEntity var8 : (java.lang.Iterable<RiftDestabilizerBlockEntity>)(Object)(new ArrayList(var4))) {
               if (var8 != this && !var8.isRemoved() && var8.level == var1 && var8.formed && !(var8.strength <= 0.0F) && !var8.isCollapsed()) {
                  double var9 = var8.worldPosition.distSqr(this.worldPosition);
                  if (!(var9 > var5) && !this.alliedWith(var8.owner)) {
                     var5 = var9;
                     var3 = var8;
                  }
               }
            }
         }
      }

      BlockPos var11 = var3 != null ? var3.worldPosition.immutable() : null;
      if (!Objects.equals(var11, this.rival)) {
         if (var11 != null && this.rival == null) {
            var1.playSound(null, this.worldPosition.above(4), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2.0F, 0.5F);
         }

         this.rival = var11;
         this.contestTicks = 0;
         this.sync();
      }

      if (var3 != null) {
         this.contestTicks += 20;
         if (this.contestTicks >= (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_INTERFERENCE_SECONDS) * 20) {
            int var12 = this.energy.getEnergyStored();
            int var6 = var3.energy.getEnergyStored();
            if (var12 < var6 || var12 == var6 && this.worldPosition.asLong() < var3.worldPosition.asLong()) {
               this.collapse(var1);
            }
         }
      }
   }

   private void collapse(ServerLevel var1) {
      boolean var2 = this.strength > 0.0F;
      this.on = false;
      this.strength = 0.0F;
      this.powered = false;
      this.rival = null;
      this.contestTicks = 0;
      this.collapsedUntil = var1.getGameTime() + ((Integer)RiftConfig.get(RiftConfig.DESTABILIZER_COLLAPSE_SECONDS)).intValue() * 20L;
      this.wentDown(4);
      if (var2) {
         double var3 = this.worldPosition.getX() + 0.5;
         double var5 = this.worldPosition.getY() + 5;
         double var7 = this.worldPosition.getZ() + 0.5;
         var1.playSound(null, var3, var5, var7, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3.0F, 0.45F);
         var1.playSound(null, var3, var5, var7, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3.0F, 0.35F);
         var1.playSound(null, var3, var5, var7, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.5F, 0.5F);
         var1.sendParticles(ParticleTypes.FLASH, var3, var5, var7, 1, 0.0, 0.0, 0.0, 0.0);
         var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var3, var5, var7, 160, 1.2, 1.2, 1.2, 0.6);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var3, var5, var7, 60, 0.8, 0.8, 0.8, 0.4);
      }

      this.releaseItems(var1);
      this.sync();
   }

   public void receiveKinetic(int var1) {
      if (var1 > 0 && this.energy.getEnergyStored() < this.energy.getMaxEnergyStored()) {
         this.energy.set(this.energy.getEnergyStored() + var1);
         this.setChanged();
      }
   }

   @Nullable
   public static RiftDestabilizerBlockEntity overFloor(BlockGetter var0, BlockPos var1) {
      for (int var2 = -2; var2 <= 2; var2++) {
         for (int var3 = -2; var3 <= 2; var3++) {
            BlockPos var4 = var1.offset(var2, 1, var3);
            if (var0.getBlockState(var4).is((Block)ModBlocks.RIFT_DESTABILIZER.get())
               && var0.getBlockEntity(var4) instanceof RiftDestabilizerBlockEntity var5
               && var5.formed) {
               return var5;
            }
         }
      }

      return null;
   }

   public boolean isFormed() {
      return this.formed;
   }

   public boolean isOn() {
      return this.on;
   }

   /** 2.159: running, and able to be switched off the ordinary way (not in an overload it has to see through). */
   public boolean wardCanStop() {
      return this.on && this.overloadTicks <= 0;
   }

   public boolean isPowered() {
      return this.powered;
   }

   public float getStrength() {
      return this.strength;
   }

   public float energyFraction() {
      return this.level != null && this.level.isClientSide
         ? this.clientEnergy
         : (float)this.energy.getEnergyStored() / Math.max(1, this.energy.getMaxEnergyStored());
   }

   public boolean hasField() {
      return this.serving != null && this.fieldRadius > 0.0F;
   }

   public Component readout() {
      if (this.overloadTicks > 0) {
         return Component.translatable("display.riftwalk.destab.overload", new Object[]{(this.overloadTicks + 19) / 20});
      } else if (this.strain >= 0.75F && this.strength > 0.0F) {
         return Component.translatable("display.riftwalk.destab.strain", new Object[]{Math.round(this.strain * 100.0F)});
      } else if (this.isCollapsed()) {
         return Component.translatable(
            "display.riftwalk.destab.collapsed", new Object[]{(int)Math.ceil((this.collapsedUntil - this.level.getGameTime()) / 20.0)}
         );
      } else if (this.isEstopped()) {
         return Component.translatable("display.riftwalk.destab.locked", new Object[]{(int)Math.ceil((this.estopUntil - this.level.getGameTime()) / 20.0)});
      } else if (this.rival != null && this.strength > 0.0F) {
         return Component.translatable("display.riftwalk.destab.interference");
      } else if (!this.mains) {
         return Component.translatable("display.riftwalk.destab.mains_off");
      } else if (!this.on && this.capCharge < 1.0F) {
         return Component.translatable(this.capOn ? "display.riftwalk.destab.caps_charging" : "display.riftwalk.destab.caps_needed", (int)(this.capCharge * 4.0F));
      } else if (!this.on) {
         return Component.translatable(this.energyFraction() < 0.001F ? "display.riftwalk.destab.off_empty" : "display.riftwalk.destab.ready_ignite");
      } else if (!this.powered) {
         return Component.translatable("display.riftwalk.destab.no_power");
      } else {
         return this.strength < 0.999F
            ? Component.translatable("display.riftwalk.destab.spinup", new Object[]{Math.round(this.strength * 100.0F)})
            : Component.translatable(this.hasField() ? "display.riftwalk.destab.on" : "display.riftwalk.destab.no_generator");
      }
   }

   public boolean readoutFault() {
      return this.isLockedOut()
         || this.overloadTicks > 0
         || this.strain >= 0.75F
         || this.rival != null && this.strength > 0.0F
         || this.on && !this.powered
         || this.on && this.powered && this.strength >= 0.999F && !this.hasField();
   }

   @Nullable
   public BlockPos getServing() {
      return this.serving;
   }

   public Direction getFacing() {
      return (Direction)this.getBlockState().getValue(RiftDestabilizerBlock.FACING);
   }

   public static BlockPos at(BlockPos var0, Direction var1, int var2, int var3, int var4) {
      return var0.relative(var1.getCounterClockWise(), var2).above(var3).relative(var1, var4);
   }

   public boolean isEstopped() {
      return this.level != null && this.level.getGameTime() < this.estopUntil;
   }

   public long getEstopUntil() {
      return this.estopUntil;
   }

   public long getPressedAt() {
      return this.pressedAt;
   }

   public void throwBreaker() {
      this.throwBreaker(null);
   }

   public void throwBreaker(@Nullable Player var1) {
      if (this.level instanceof ServerLevel var2 && this.formed) {
         if (this.owner == null && var1 != null) {
            this.setOwner(var1.getUUID());
         }

         if (var2.getGameTime() - this.thrownAt >= 12L) {
            this.thrownAt = var2.getGameTime();
            if (this.overloadTicks > 0) {
               // a runaway field doesn't care about the breaker: only the VENT dumps it
               var2.playSound(null, this.worldPosition, ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.2F, 1.4F);
               this.say(var1, "message.riftwalk.destab.runaway");
            } else if (this.isLockedOut()) {
               var2.playSound(null, this.worldPosition, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
            } else {
               this.setMains(var2, !this.mains, var1);
            }
         }
      }
   }

   public void emergencyStop() {
      if (this.level instanceof ServerLevel var1 && this.formed && this.overloadTicks > 0) {
         BlockPos var9 = at(this.worldPosition, this.getFacing(), 1, 1, 2);
         var1.playSound(null, var9, ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.2F, 1.4F);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var9.getX() + 0.5, var9.getY() + 0.7, var9.getZ() + 0.5, 12, 0.1, 0.05, 0.1, 0.2);
         return;
      }
      if (this.level instanceof ServerLevel var1 && this.formed) {
         this.pressedAt = var1.getGameTime();
         BlockPos var4 = at(this.worldPosition, this.getFacing(), 1, 1, 2);
         var1.playSound(null, var4, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 2.0F, 0.5F);
         var1.playSound(null, var4, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.6F, 0.7F);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var4.getX() + 0.5, var4.getY() + 0.7, var4.getZ() + 0.5, 6, 0.1, 0.05, 0.1, 0.05);
         if (!this.isEstopped()) {
            this.estopUntil = var1.getGameTime() + ((Integer)RiftConfig.get(RiftConfig.DESTABILIZER_ESTOP_SECONDS)).intValue() * 20L;
            boolean var3 = this.strength > 0.0F;
            this.on = false;
            this.strength = 0.0F;
            this.powered = false;
            if (var3) {
               this.wentDown(2);
            }

            if (var3) {
               var1.playSound(null, this.worldPosition.above(4), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.5F, 0.4F);
               var1.sendParticles(
                  ParticleTypes.FLASH, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 5, this.worldPosition.getZ() + 0.5, 1, 0.0, 0.0, 0.0, 0.0
               );
            }

            this.releaseItems(var1);
         }

         this.sync();
      }
   }

   public Vec3 getFieldCentre() {
      return this.fieldCentre;
   }

   public float getFieldRadius() {
      return this.fieldRadius;
   }

   public static float fieldFor(ServerLevel var0, BlockPos var1, Vec3 var2, float var3) {
      Set var4 = (Set)LIVE.get(var0);
      if (var4 != null && !var4.isEmpty()) {
         double var5 = ((Integer)RiftConfig.get(RiftConfig.DESTABILIZER_RANGE)).intValue();
         float var7 = 0.0F;

         for (RiftDestabilizerBlockEntity var9 : (java.lang.Iterable<RiftDestabilizerBlockEntity>)(Object)(new ArrayList(var4))) {
            if (var9.isRemoved() || var9.level != var0) {
               var4.remove(var9);
            } else if (var9.formed
               && !(var0.getBlockEntity(var1) instanceof RiftProjectorBlockEntity var10 && var10.getOwner() != null && !var9.alliedWith(var10.getOwner()))) {
               double var14 = var9.worldPosition.getX() - var1.getX();
               double var12 = var9.worldPosition.getZ() - var1.getZ();
               if (!(var14 * var14 + var12 * var12 > var5 * var5)
                  && !(Math.abs(var9.worldPosition.getY() - var1.getY()) > var5)
                  && (var9.serving == null || var9.serving.equals(var1) || var0.getGameTime() - var9.servedAt >= 60L)) {
                  var9.serve(var0, var1, var2, var3);
                  var7 = Math.max(var7, var9.strength);
               }
            }
         }

         return var7;
      } else {
         return 0.0F;
      }
   }

   static List<Bubble> serverBubbles(Level var0) {
      Set var1 = (Set)LIVE.get(var0);
      if (var1 != null && !var1.isEmpty()) {
         ArrayList var2 = new ArrayList(2);

         try {
            for (RiftDestabilizerBlockEntity var4 : (java.lang.Iterable<RiftDestabilizerBlockEntity>)(Object)(var1)) {
               if (var4.formed && var4.strength >= 0.95F && var4.serving != null && var4.fieldRadius > 0.0F && !var4.isRemoved()) {
                  var2.add(new Bubble(var4.fieldCentre.x, var4.fieldCentre.y, var4.fieldCentre.z, var4.fieldRadius));
               }
            }

            return var2;
         } catch (ConcurrentModificationException var5) {
            return List.of();
         }
      } else {
         return List.of();
      }
   }

   private void crossings(ServerLevel var1) {
      if (this.strength >= 0.95F && this.hasField()) {
         double var2 = this.fieldRadius;

         for (ServerPlayer var5 : var1.players()) {
            if (!var5.isSpectator()) {
               double var6 = var5.position().add(0.0, var5.getBbHeight() / 2.0F, 0.0).distanceToSqr(this.fieldCentre);
               if (var6 > (var2 + 6.0) * (var2 + 6.0)) {
                  this.sides.remove(var5.getUUID());
               } else {
                  boolean var8 = var6 < var2 * var2;
                  Boolean var9 = (Boolean)this.sides.put(var5.getUUID(), var8);
                  if (var9 != null && var9 != var8) {
                     var5.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 3, false, false, false));
                     var1.playSound(null, var5.getX(), var5.getY() + 1.0, var5.getZ(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.2F, 0.5F);
                     var1.playSound(null, var5.getX(), var5.getY() + 1.0, var5.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 0.55F);
                  }
               }
            }
         }
      } else {
         this.sides.clear();
      }
   }

   private void serve(ServerLevel var1, BlockPos var2, Vec3 var3, float var4) {
      this.servedAt = var1.getGameTime();
      if (!var2.equals(this.serving) || !(var3.distanceToSqr(this.fieldCentre) < 1.0E-4) || !(Math.abs(var4 - this.fieldRadius) < 0.01F)) {
         this.serving = var2.immutable();
         this.fieldCentre = var3;
         this.fieldRadius = var4;
         this.sync();
      }
   }

   /** 0.3.7.9: where the Destabilizer's model stands, for the blocks that make all of it solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      return this.isFormed() ? new ModelBody.Spec(this.worldPosition, ModelBody.variant("rift_destabilizer"), Math.round(-this.getFacing().toYRot())) : null;
   }

   @Override
   public void onLoad() {
      super.onLoad();
      ModelBody.track(this, this::bodySpec);
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftDestabilizerBlockEntity var3) {
      ModelBody.ensure(var3, var3.bodySpec(), null);
      var3.tickServer((ServerLevel)var0);
   }

   private void tickServer(ServerLevel var1) {
      long var2 = var1.getGameTime();
      this.reportHeat(var1, this.strength);
      if (this.formed && this.strength > 0.4F) {
         double var4 = this.worldPosition.getX() + 0.5;
         double var6 = this.worldPosition.getZ() + 0.5;
         double var8 = this.worldPosition.getY() + 5.2;
         double var10 = var8 + 44.0;
         if (this.fieldCentre != null && this.fieldRadius > 0.0F) {
            double var12 = var4 - this.fieldCentre.x;
            double var14 = var6 - this.fieldCentre.z;
            double var16 = this.fieldRadius * this.fieldRadius - var12 * var12 - var14 * var14;
            if (var16 > 0.0) {
               var10 = this.fieldCentre.y + Math.sqrt(var16);
            }
         }

         BeamHazard.tick(var1, var4, var6, var8, var10, 0.6, 1.8, Mth.clamp((this.strength - 0.4F) / 0.1F, 0.0F, 1.0F));
      }

      if (var2 % 20L == 0L || !this.registered) {
         this.registered = true;
         synchronized (LIVE) {
            ((Set)LIVE.computeIfAbsent(var1, var0 -> Collections.newSetFromMap(new WeakHashMap()))).add(this);
         }

         this.refreshFormed(var1);
         if (this.serving != null && var2 - this.servedAt > 60L) {
            this.serving = null;
            this.fieldRadius = 0.0F;
            this.sync();
         }
      }

      if (var2 % 20L == 0L) {
         this.refreshInterference(var1);
      }

      CreateHook.links(var1, this, "destabilizer");
      if (this.formed && var2 % 10L == 7L) {
         this.syncConsole(var1);
      }

      boolean var21 = this.formed && !this.isLockedOut() && var2 >= this.trippedUntil && this.mains
         && (this.on || var1.hasNeighborSignal(this.worldPosition) && this.capCharge >= 1.0F);
      if (this.estopLit != this.isEstopped()) {
         this.estopLit = this.isEstopped();
         this.sync();
      }

      int var5 = (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_DRAW)
         + (this.rival != null ? (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_INTERFERENCE_DRAW) : 0);
      boolean var22 = var21 && this.energy.pay(var5);
      if (var22) {
         this.setChanged();
      }

      if (var21 && !var22 && this.powered) {
         this.wentDown(3);
      }

      int var7 = Math.max(1, (int)((Integer)RiftConfig.get(RiftConfig.DESTABILIZER_SPINUP) * 20 / DRIVE_SPIN[Mth.clamp(this.drive, 0, 2)]));
      float var23 = Mth.clamp(this.strength + (var22 ? 1.0F / var7 : -1.0F / (var7 * 0.4F)), 0.0F, 1.0F);
      if (var22 && this.rival != null && var23 > 0.85F) {
         var23 = Math.max(0.85F, this.strength - 1.0F / var7);
      }

      boolean var9 = var22 != this.powered || var23 >= 1.0F != this.strength >= 1.0F || var23 <= 0.0F != this.strength <= 0.0F;
      if (var22 && !this.powered) {
         var1.playSound(null, this.worldPosition.above(2), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.6F, 0.55F);
      }

      if (!var22 && this.powered) {
         var1.playSound(null, this.worldPosition.above(2), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.6F, 0.55F);
      }

      this.powered = var22;
      this.strength = var23;
      if (this.strength > 0.0F) {
         if (var2 % 70L == 0L) {
            var1.playSound(
               null, this.worldPosition.above(4), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.9F + 0.6F * this.strength, 0.5F + 0.25F * this.strength
            );
         }

         if (var2 % 3L == 0L) {
            double var24 = var1.random.nextDouble() * Math.PI * 2.0;
            double var26 = 0.4 + var1.random.nextDouble() * 0.9;
            var1.sendParticles(
               var1.random.nextInt(4) == 0 ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.REVERSE_PORTAL,
               this.worldPosition.getX() + 0.5 + Math.cos(var24) * var26,
               this.worldPosition.getY() + 4.2 + var1.random.nextDouble() * 0.9,
               this.worldPosition.getZ() + 0.5 + Math.sin(var24) * var26,
               1,
               0.05,
               0.05,
               0.05,
               0.02
            );
         }
      }

      this.tickPanel(var1, var2);
      this.crossings(var1);
      boolean var25 = this.strength >= 0.6F && this.serving != null && this.fieldRadius > 0.0F && (Boolean)RiftConfig.get(RiftConfig.DESTABILIZER_ANOMALIES);
      if (var25) {
         this.anomalies(var1, var2);
      } else if (this.wasStrange) {
         this.releaseItems(var1);
      }

      this.wasStrange = var25;
      int var11 = Math.round(this.energyFraction() * 20.0F);
      if (var9 || var11 != this.syncedEnergyStep && var2 % 20L == 0L || Math.abs(this.strength - this.syncedStrength) > 0.04F && var2 % 5L == 0L) {
         this.sync();
      }
   }

   private AABB fieldBox(double var1) {
      double var3 = this.fieldRadius + var1;
      return new AABB(
         this.fieldCentre.x - var3,
         this.fieldCentre.y - var3,
         this.fieldCentre.z - var3,
         this.fieldCentre.x + var3,
         this.fieldCentre.y + var3,
         this.fieldCentre.z + var3
      );
   }

   private void anomalies(ServerLevel var1, long var2) {
      double var4 = this.fieldRadius * this.fieldRadius;
      this.adriftBox = this.fieldBox(12.0);
      if (var2 % 5L == 0L) {
         for (ItemEntity var7 : var1.getEntitiesOfClass(ItemEntity.class, this.fieldBox(8.0), var0 -> var0.isAlive())) {
            // 2.153: an item inside a ward with FIELDS on counts as outside the field (so one already adrift is set down)
            boolean var8 = var7.position().distanceToSqr(this.fieldCentre) < var4 && !Wards.blocks(var1, var7.position(), Wards.FIELDS, 0.0004F);
            boolean var9 = var7.getPersistentData().getBoolean("riftwalk_adrift");
            if (var8) {
               if (!var9) {
                  var7.getPersistentData().putBoolean("riftwalk_adrift", true);
                  var7.setNoGravity(true);
               }

               Vec3 var10 = var7.getDeltaMovement();
               double var11 = 0.02 * Math.sin((var2 + var7.getId() * 37L) * 0.06);
               boolean var13 = !ModelBody.air(var1.getBlockState(var7.blockPosition().below())) && var7.getY() - Math.floor(var7.getY()) < 0.6;
               var7.setDeltaMovement(
                  var10.x * 0.85 + (var1.random.nextDouble() - 0.5) * 0.006, var13 ? 0.035 : var11, var10.z * 0.85 + (var1.random.nextDouble() - 0.5) * 0.006
               );
               var7.hasImpulse = true;
            } else if (var9) {
               settle(var7);
            }
         }
      }

      if (var2 % 120L == 37L) {
         List var16 = var1.getEntitiesOfClass(
            Mob.class,
            this.fieldBox(0.0),
            var3 -> var3.isAlive()
               && !var3.isPassenger()
               && !var3.isVehicle()
               && !var3.isNoAi()
               && !(var3 instanceof OwnableEntity var4x && var4x.getOwnerUUID() != null)
               && !var3.getType().is(EntityTypes.BOSSES)
               && var3.position().distanceToSqr(this.fieldCentre) < var4
               && !Wards.covers(var1, var3.position(), Wards.FIELDS)
         );
         if (!var16.isEmpty()) {
            Mob var19 = (Mob)var16.get(var1.random.nextInt(var16.size()));
            double var21 = var19.getX();
            double var23 = var19.getY();
            double var12 = var19.getZ();
            if (var19.randomTeleport(var21 + (var1.random.nextDouble() - 0.5) * 7.0, var23, var12 + (var1.random.nextDouble() - 0.5) * 7.0, false)) {
               var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var21, var23 + var19.getBbHeight() / 2.0F, var12, 20, 0.2, 0.4, 0.2, 0.05);
               var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var19.getX(), var19.getY() + var19.getBbHeight() / 2.0F, var19.getZ(), 20, 0.2, 0.4, 0.2, 0.05);
               var1.playSound(null, var19.getX(), var19.getY(), var19.getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, 0.35F, 0.5F);
            }
         }
      }

      if (this.nextLull == 0L) {
         this.nextLull = var2 + 500L + var1.random.nextInt(600);
      }

      if (var2 >= this.nextLull) {
         this.nextLull = var2 + 900L + var1.random.nextInt(900);

         for (LivingEntity var20 : var1.getEntitiesOfClass(
            LivingEntity.class, this.fieldBox(0.0), var3 -> var3.isAlive() && !var3.isSpectator() && var3.position().distanceToSqr(this.fieldCentre) < var4
               // 2.153: a ward with FIELDS on shelters what stands inside it
               && !Wards.blocks(var1, var3.position(), Wards.FIELDS, 0.0004F)
         )) {
            var20.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 110, 0, true, false, true));
            var20.addEffect(new MobEffectInstance(MobEffects.JUMP, 110, 1, true, false, true));
         }

         var1.playSound(null, this.fieldCentre.x, this.fieldCentre.y, this.fieldCentre.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.AMBIENT, 5.0F, 0.5F);
      }

      if (var2 >= this.nextOddSound) {
         this.nextOddSound = var2 + 140L + var1.random.nextInt(260);
         double var18 = var1.random.nextDouble() * Math.PI * 2.0;
         double var22 = var1.random.nextDouble() * this.fieldRadius * 0.8;
         double var24 = this.fieldCentre.x + Math.cos(var18) * var22;
         double var25 = this.fieldCentre.z + Math.sin(var18) * var22;
         double var14 = this.fieldCentre.y + (var1.random.nextDouble() - 0.3) * 10.0;
         switch (var1.random.nextInt(4)) {
            case 0:
               var1.playSound(null, var24, var14, var25, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 3.0F, 0.5F + var1.random.nextFloat() * 0.3F);
               break;
            case 1:
               var1.playSound(null, var24, var14, var25, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 1.2F, 0.5F);
               break;
            case 2:
               var1.playSound(null, var24, var14, var25, SoundEvents.PORTAL_AMBIENT, SoundSource.AMBIENT, 0.7F, 0.4F + var1.random.nextFloat() * 0.2F);
               break;
            default:
               var1.playSound(null, var24, var14, var25, SoundEvents.RESPAWN_ANCHOR_AMBIENT, SoundSource.AMBIENT, 2.0F, 0.5F);
         }
      }
   }

   public static void settle(ItemEntity var0) {
      var0.getPersistentData().remove("riftwalk_adrift");
      var0.setNoGravity(false);
   }

   private void releaseItems(ServerLevel var1) {
      if (this.adriftBox != null) {
         for (ItemEntity var3 : var1.getEntitiesOfClass(ItemEntity.class, this.adriftBox, var0 -> var0.getPersistentData().getBoolean("riftwalk_adrift"))) {
            settle(var3);
         }

         this.adriftBox = null;
      }
   }

   public void onChunkUnloaded() {
      if (this.level instanceof ServerLevel var1) {
         this.releaseItems(var1);
         CreateHook.dropLinks(var1, this.worldPosition);
      }

      super.onChunkUnloaded();
   }

   @Override
   public Level linkLevel() {
      return this.level;
   }

   @Override
   public BlockPos linkPos() {
      return this.worldPosition;
   }

   @Override
   public boolean linkAlive() {
      return !this.isRemoved() && this.formed && this.level != null && this.level.isLoaded(this.worldPosition);
   }

   @Override
   public List<LinkHost.Channel> linkChannels() {
      return RiftChannels.DESTABILIZER;
   }

   private boolean ready() {
      return this.on && this.powered && this.strength >= 0.999F && this.hasField() && !this.isLockedOut();
   }

   @Override
   public int linkOutput(LinkHost.Channel var1) {
      boolean var2 = this.on && this.powered && this.strength > 0.0F && this.strength < 0.999F;
      // 2.112: lamp test. For a second and a half after mains comes on, every lamp on the desks lights
      if (this.level != null && this.level.getGameTime() < this.lampTestUntil) {
         switch (var1.key()) {
            case "energy", "field", "state", "strain":
               break;
            default:
               return 15;
         }
      }

      return switch (var1.key()) {
         case "ready" -> this.ready() ? 15 : 0;
         case "charging" -> var2 ? 15 : 0;
         case "bubble" -> this.strength > 0.0F && this.hasField() ? 15 : 0;
         case "fault" -> this.readoutFault() ? 15 : 0;
         case "power_loss" -> this.on && !this.powered ? 15 : 0;
         case "lockout" -> this.isLockedOut() ? 15 : 0;
         case "interference" -> this.rival != null && this.strength > 0.0F ? 15 : 0;
         case "energy" -> RiftChannels.level(this.energyFraction());
         case "field" -> RiftChannels.level(this.strength);
         case "state" -> this.isLockedOut() ? 15 : (!this.on ? 0 : (!this.powered ? 3 : (this.strength < 0.999F ? 6 : 12)));
         case "armed" -> this.safetiesArmed() ? 15 : 0;
         // 2.111: it drives the CHARGED lamp, so it is on only when all four drums are full (it used to glow part-way)
         case "caps_full" -> this.capCharge >= 1.0F ? 15 : 0;
         case "overload" -> this.overloadTicks > 0 ? 15 : 0;
         case "strain" -> RiftChannels.level(this.strain);
         default -> 0;
      };
   }

   @Override
   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (this.level instanceof ServerLevel) {
         switch (var1.key()) {
            case "open":
               // 2.110: the console's MAINS switch
               if (var3 > 0 != this.mains && this.overloadTicks <= 0 && !this.isLockedOut()) {
                  this.setMains((ServerLevel)this.level, var3 > 0, null);
               }
               break;
            case "caps":
               // 2.148 (bug screen): CAPS came on, and the drums charged, with the mains off or nothing in the store
               if (var3 > 0 && !this.capOn && !this.capsLive()) {
                  this.tellNear(!this.mains ? "message.riftwalk.destab.no_mains" : "message.riftwalk.destab.no_power");
                  this.level.playSound(null, this.worldPosition.above(2), SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
                  this.sync();
               } else if (var3 > 0 != this.capOn) {
                  this.capOn = var3 > 0;
                  this.sync();
               }
               break;
            case "ignite":
               // 2.115: the IGNITE switch is a real on/off: on runs (or arms), off shuts down. It is kept in step with
               // the machine, so it never has to be flipped twice
               if (var3 > 0 && !this.on && !this.armedIgnite) {
                  this.ignite((ServerLevel)this.level, null, Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.5, 0.0));
               } else if (var3 == 0 && this.armedIgnite) {
                  this.armedIgnite = false;
               } else if (var3 == 0 && this.on && this.overloadTicks <= 0) {
                  this.ignite((ServerLevel)this.level, null, Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.5, 0.0));
               }
               break;
            case "estop":
               if (var2 == 0 && var3 > 0) {
                  this.emergencyStop();
               }
               break;
            case "drive":
               this.setDrive(RiftChannels.notch3(var3), null);
               break;
            case "card":
               if (var2 == 0 && var3 > 0 && this.level instanceof ServerLevel var30) {
                  com.riftwalk.compat.CardLock.swiped(var30, this);
               }
               break;
            case "disarm":
               // 2.167: with a card reader tuned to the destabilizer, SAFE OFF needs a card swiped first
               if (var3 > 0 && this.safeties && this.level instanceof ServerLevel var31 && !com.riftwalk.compat.CardLock.ok(var31, this)) {
                  com.riftwalk.compat.CardLock.refuse(var31, this);
                  break;
               }
               // 2.115: SAFE OFF is a real switch: on = safeties out, off = safeties in
               if (var3 > 0 == this.safeties) {
                  this.safeties = var3 <= 0;
                  if (this.safeties && this.drive == 2) {
                     this.drive = 1;
                  }
                  this.level.playSound(null, this.worldPosition.above(2), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, this.safeties ? 1.4F : 0.9F);
                  this.sync();
               }
               break;
            case "bypass_a":
               if (this.chanA != var3 <= 0) {
                  this.chanA = var3 <= 0;
                  this.sync();
               }
               break;
            case "bypass_b":
               if (this.chanB != var3 <= 0) {
                  this.chanB = var3 <= 0;
                  this.sync();
               }
               break;
            case "vent":
               if (var2 == 0 && var3 > 0) {
                  this.vent((ServerLevel)this.level, null, Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 2.0, 0.0));
                  this.sync();
               }
         }
      }
   }

   public static BlockPos controlSpot(BlockPos var0, Direction var1) {
      return at(var0, var1, 0, 2, 2);
   }

   /** 2.109.1: the overload console, on a second pedestal behind the machine (add-on consoles only). */
   public static BlockPos overloadSpot(BlockPos var0, Direction var1) {
      return at(var0, var1, 0, 2, -2);
   }

   private static List<BlockPos> oldSpots(BlockPos var0, Direction var1) {
      // 2.110.2: the old side spots at (+-1, 2, 2) are now the outer bays of the wide front desk
      return List.of();
   }

   private static boolean addons() {
      return AddonControls.cc();
   }

   private void placeControls(ServerLevel var1) {
      Direction var2 = this.getFacing();
      Direction var3 = var2.getOpposite();

      for (BlockPos var5 : oldSpots(this.worldPosition, var2)) {
         if (AddonControls.isAddon(var1.getBlockState(var5))) {
            var1.removeBlock(var5, false);
         }
      }

      AddonControls.put(
         var1,
         controlSpot(this.worldPosition, var2),
         addons() ? Want.console("destabilizer_control", 20.0F, var3) : null,
         this.worldPosition,
         "destabilizer",
         null
      );
      AddonControls.put(
         var1,
         overloadSpot(this.worldPosition, var2),
         addons() ? Want.console("destabilizer_overload", 20.0F, var2) : null,
         this.worldPosition,
         "destabilizer",
         null
      );
      // 2.110.2: each desk is three consoles wide and they join into one. The operator at the front faces the
      // machine, so their left is -x; the one at the back faces the other way, so their left is +x.
      for (int side = -1; side <= 1; side += 2) {
         AddonControls.put(
            var1,
            at(this.worldPosition, var2, side, 2, 2),
            addons() ? Want.console(side < 0 ? "destabilizer_control_l" : "destabilizer_control_r", 20.0F, var3) : null,
            this.worldPosition,
            "destabilizer",
            null
         );
         AddonControls.put(
            var1,
            at(this.worldPosition, var2, side, 2, -2),
            addons() ? Want.console(side > 0 ? "destabilizer_overload_l" : "destabilizer_overload_r", 20.0F, var2) : null,
            this.worldPosition,
            "destabilizer",
            null
         );
      }
      // the Lights & Controls side lamps hung where the wide pedestal now stands; the desk carries READY and FAULT
      boolean var11 = false;

      for (boolean var8 : new boolean[]{true, false}) {
         BlockPos var9 = lampSpot(this.worldPosition, var2, var8);
         Direction var10 = var8 ? var2.getCounterClockWise() : var2.getClockWise();
         AddonControls.put(
            var1,
            var9,
            var11 ? Want.lac(LightsControls.lamp(var8 ? "cyan" : "red"), AttachFace.WALL, var10, var8 ? RiftChannels.READY : RiftChannels.FAULT) : null,
            this.worldPosition,
            "destabilizer",
            null
         );
      }
   }

   public static BlockPos lampSpot(BlockPos var0, Direction var1, boolean var2) {
      return at(var0, var1, var2 ? 1 : -1, 1, 2);
   }

   private void syncConsole(ServerLevel var1) {
      if (addons()) {
         long var2 = var1.getGameTime();
         String var4 = this.isCollapsed()
            ? ConsoleSync.pad("COLLAPSED", (this.collapsedUntil - var2 + 19L) / 20L + "s")
            : (
               this.isEstopped()
                  ? ConsoleSync.pad("E-STOP", (this.estopUntil - var2 + 19L) / 20L + "s")
                  : (
                     !this.on
                        ? "OFF"
                        : (!this.powered ? "NO POWER" : (this.strength < 0.999F ? "SPINNING UP" : (this.hasField() ? "HOLDING" : "NO GENERATOR")))
                  )
            );
         String var5 = this.rival != null && this.strength > 0.0F ? "INTERFERENCE" : ConsoleSync.pct("POWER", RiftChannels.level(this.energyFraction()));
         ConsoleSync.sync(var1, controlSpot(this.worldPosition, this.getFacing()), this.worldPosition, "destabilizer_control",
            Map.of("power", this.mains ? 15 : 0, "caps", this.capOn ? 15 : 0, "ignite", this.on || this.armedIgnite ? 15 : 0),
            new String[]{var4, ConsoleSync.pct("BUBBLE", RiftChannels.level(this.strength)), var5}
         );
         com.riftwalk.compat.MachineLines.put(var1, this.worldPosition, "RIFT DESTABILIZER", var4, ConsoleSync.pct("BUBBLE", RiftChannels.level(this.strength)), var5);
         Direction back = this.getFacing();
         ConsoleSync.sync(var1, at(this.worldPosition, back, -1, 2, -2), this.worldPosition, "destabilizer_overload_r", Map.of("disarm", this.safeties ? 0 : 15));
         ConsoleSync.sync(var1, overloadSpot(this.worldPosition, back), this.worldPosition, "destabilizer_overload",
            Map.of("bypass_a", this.chanA ? 0 : 15, "bypass_b", this.chanB ? 0 : 15, "drive", this.drive)
         );
      }
   }

   public static boolean isControlSpot(Level var0, BlockPos var1) {
      for (int var2 = -2; var2 <= 2; var2++) {
         for (int var3 = -2; var3 <= 2; var3++) {
            BlockPos var4 = var1.offset(var2, -2, var3);
            if (var0.getBlockEntity(var4) instanceof RiftDestabilizerBlockEntity var5
               && var5.formed
               && (
                  var1.equals(controlSpot(var4, var5.getFacing()))
                     || var1.equals(overloadSpot(var4, var5.getFacing()))
                     || var1.equals(at(var4, var5.getFacing(), -1, 2, 2))
                     || var1.equals(at(var4, var5.getFacing(), 1, 2, 2))
                     || var1.equals(at(var4, var5.getFacing(), -1, 2, -2))
                     || var1.equals(at(var4, var5.getFacing(), 1, 2, -2))
                     || oldSpots(var4, var5.getFacing()).contains(var1)
                     || var1.equals(lampSpot(var4, var5.getFacing(), true))
                     || var1.equals(lampSpot(var4, var5.getFacing(), false))
               )) {
               return true;
            }
         }
      }

      return false;
   }

   private void reportHeat(Level var1, float var2) {
      if (this.formed && !(var2 < 0.05F)) {
         double var3 = this.worldPosition.getX() + 0.5;
         double var5 = this.worldPosition.getZ() + 0.5;
         double var7 = this.worldPosition.getY();
         HeatSources.report(var1, this.worldPosition.asLong(), var3, var5, var7, var7 + 8.0, 8.0, 0.3 * var2);
         if (var2 > 0.4F) {
            HeatSources.report(
               var1, this.worldPosition.asLong() ^ 48807L, var3, var5, var7 + 5.2, var7 + 50.0, 7.0, 0.9 * Mth.clamp((var2 - 0.4F) / 0.1F, 0.0F, 1.0F)
            );
         }
      }
   }

   public static void clientTick(Level var0, BlockPos var1, BlockState var2, RiftDestabilizerBlockEntity var3) {
      var3.reportHeat(var0, var3.shown);
      var3.prevShown = var3.shown;
      if (var3.freshStrength) {
         // 2.113: between server updates the estimate follows the way the server's own figure last moved. It used to
         // assume "powered means rising", so a normal shut-down (still powered) was guessed upward and yanked back down
         // at every update
         if (var3.strength != var3.lastSrv) {
            var3.srvDir = var3.strength > var3.lastSrv ? 1 : -1;
         } else if (var3.strength <= 0.0F || var3.strength >= 1.0F) {
            var3.srvDir = 0;
         }
         var3.lastSrv = var3.strength;
         var3.est = var3.strength;
         var3.freshStrength = false;
      } else {
         float var4 = Math.max(1, var3.syncedUp);
         float var5 = var3.est + (var3.srvDir > 0 ? 1.0F / var4 : (var3.srvDir < 0 ? -1.0F / (var4 * 0.4F) : 0.0F));
         if (var3.powered && var3.rival != null && var5 > 0.85F) {
            var5 = Math.max(0.85F, var3.est - 1.0F / var4);
         }

         var3.est = Mth.clamp(var5, 0.0F, 1.0F);
      }

      if (var3.isLockedOut()) {
         var3.shown = Math.max(0.0F, var3.shown - 0.2F);
      } else {
         // 2.113: the shown strength never reverses on a small correction. Each server update used to nudge it back
         // up for a tick while the field was falling, which made the curtain bounce on the way down (and on the way up).
         float gap = var3.est - var3.shown;
         if (gap < 0.0F) {
            var3.shown += Math.max(gap * 0.35F, -0.03F);
            var3.shownFalling = 12;
         } else if (var3.shownFalling > 0 && gap < 0.12F) {
            var3.shownFalling--;
         } else if (gap > 0.0F) {
            var3.shown += Math.min(gap * 0.35F, 0.03F);
            var3.shownFalling = 0;
         }
      }

      if (var3.shown < 0.002F && var3.est <= 0.0F) {
         var3.shown = 0.0F;
      }

      var3.prevSpin = var3.spin;
      var3.spin = var3.spin + (var3.shown > 0.0F ? 0.012F * Math.min(1.0F, var3.shown * 8.0F) + 0.2F * var3.shown * var3.shown : 0.0F);
      var3.tickRings(var0, var1);
      if (var3.formed && var0.getGameTime() % 20L == 0L) {
         MapMarkers.report(
            new Marker(
               "field:" + var1.asLong(),
               Kind.FIELD,
               var0.dimension(),
               var1.getX(),
               var1.getY(),
               var1.getZ(),
               var3.shown > 0.9F ? "Rift Field (up)" : "Rift Field"
            )
         );
      }

      var3.prevLever = var3.lever;
      var3.lever = var3.lever + Mth.clamp((var3.on ? 1.0F : 0.0F) - var3.lever, -0.2F, 0.2F);
      ClientHooks.destabilizerTick(var3);
   }

   private static float smoothstep(float var0) {
      var0 = Mth.clamp(var0, 0.0F, 1.0F);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   private void tickRings(Level var1, BlockPos var2) {
      long var3 = var1.getGameTime();
      boolean var5 = this.isLockedOut();
      this.prevJolt = this.jolt;
      this.jolt *= 0.86F;
      if (this.downAt != this.downSeen) {
         if (this.downSeen != -4611686018427387904L && this.downCause == 4 && var3 - this.downAt < 10L) {
            this.jolt = 2.2F;
         }

         this.downSeen = this.downAt;
      }

      if (this.pressedAt != this.pressSeen) {
         if (this.pressSeen != -4611686018427387904L && var3 - this.pressedAt < 10L && this.shown > 0.05F) {
            this.jolt = 1.4F;
         }

         this.pressSeen = this.pressedAt;
      }

      float var6 = this.runAmount(1.0F);
      double var7 = var2.getX() + 0.5;
      double var9 = var2.getY() + 4.2;
      double var11 = var2.getZ() + 0.5;

      for (int var13 = 0; var13 < 4; var13++) {
         this.prevRingAngle[var13] = this.ringAngle[var13];
         float var14 = RING_SPEED[var13] * smoothstep((this.shown - RING_START[var13]) / 0.1F);
         if (var13 < 3 && var6 > 0.5F) {
            long var15 = var3 + var13 * 17L;
            long var17 = Math.floorDiv(var15, 50);
            long var19 = (var2.asLong() * 31L + var13) * -7046029254386353131L + var17 * -4658895280553007687L;
            boolean var21 = (var19 >>> 40 & 255L) > 190L;
            if (var21 && Math.floorMod(var15, 50) < 9) {
               var14 *= 0.08F;
            }

            if (var21 && Math.floorMod(var15, 50) == 0) {
               this.jolt = Math.max(this.jolt, 0.55F);
               var1.playLocalSound(var7, var9, var11, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.5F, 0.55F + 0.1F * var13, false);
            }
         }

         this.ringSpeed[var13] = this.ringSpeed[var13] + (var14 - this.ringSpeed[var13]) * (var5 ? 0.3F : 0.05F);
         this.ringAngle[var13] = this.ringAngle[var13] + this.ringSpeed[var13];
         if (var14 == 0.0F && Math.abs(this.ringSpeed[var13]) < 0.004F) {
            this.ringSpeed[var13] = 0.0F;
            float var22 = Math.round(this.ringAngle[var13] / (float) (Math.PI * 2)) * (float) (Math.PI * 2);
            this.ringAngle[var13] = this.ringAngle[var13] + (var22 - this.ringAngle[var13]) * 0.12F;
            if (!this.ringLocked[var13] && Math.abs(var22 - this.ringAngle[var13]) < 0.01F) {
               this.ringAngle[var13] = var22;
               this.ringLocked[var13] = true;
               if (var13 < 3) {
                  var1.playLocalSound(var7, var9, var11, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 0.55F + 0.12F * var13, false);
               }
            }
         } else if (this.ringLocked[var13] && Math.abs(this.ringSpeed[var13]) > 0.002F) {
            this.ringLocked[var13] = false;
            if (var13 < 3) {
               var1.playLocalSound(var7, var9, var11, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 0.6F + 0.15F * var13, false);
            }
         }

         float var23 = (float)Math.floor(this.ringAngle[var13] / (float) (Math.PI * 2)) * (float) (Math.PI * 2);
         this.ringAngle[var13] = this.ringAngle[var13] - var23;
         this.prevRingAngle[var13] = this.prevRingAngle[var13] - var23;
      }
   }

   public float ringAngle(int var1, float var2) {
      return var1 >= 0 && var1 <= 3 ? Mth.lerp(var2, this.prevRingAngle[var1], this.ringAngle[var1]) : 0.0F;
   }

   public float chargeAmount(float var1) {
      return smoothstep(this.shownStrength(var1) / 0.3F);
   }

   public float openAmount(float var1) {
      return smoothstep((this.shownStrength(var1) - 0.18F) / 0.16F);
   }

   public float beamAmount(float var1) {
      return smoothstep((this.shownStrength(var1) - 0.34F) / 0.12F);
   }

   public float seedAmount(float var1) {
      float var2 = this.shownStrength(var1);
      return this.powered ? smoothstep((var2 - 0.46F) / 0.12F) : smoothstep((var2 - 0.3F) / 0.1F);
   }

   public float bloomAmount(float var1) {
      return smoothstep((this.shownStrength(var1) - 0.58F) / 0.39F);
   }

   public float fieldSettled(float var1) {
      return smoothstep((this.shownStrength(var1) - 0.95F) / 0.05F);
   }

   public float runAmount(float var1) {
      return smoothstep((this.shownStrength(var1) - 0.9F) / 0.1F);
   }

   public float joltAmount(float var1) {
      return Mth.lerp(var1, this.prevJolt, this.jolt);
   }

   public float leverPosition(float var1) {
      return Mth.lerp(var1, this.prevLever, this.lever);
   }

   public float shownStrength(float var1) {
      return Mth.lerp(var1, this.prevShown, this.shown);
   }

   public float spinAngle(float var1) {
      return Mth.lerp(var1, this.prevSpin, this.spin);
   }

   public static boolean floorComplete(Level var0, BlockPos var1) {
      for (int var2 = -2; var2 <= 2; var2++) {
         for (int var3 = -2; var3 <= 2; var3++) {
            if (!RiftProjectorMultiblock.isPlatformBlock(var0.getBlockState(var1.offset(var2, -1, var3)))) {
               return false;
            }
         }
      }

      return true;
   }

   private List<RiftDestabilizerBlockEntity.Part> parts() {
      ArrayList var1 = new ArrayList();
      boolean var2 = addons();
      BlockPos var3 = this.worldPosition;
      Direction var4 = this.getFacing();
      BlockPos var5 = at(var3, var4, -1, 0, 2);
      BlockPos var6 = at(var3, var4, 1, 0, 2);
      BlockPos var7 = at(var3, var4, 0, 0, 2);
      BlockPos var8 = at(var3, var4, -2, 0, 0);
      BlockPos var9 = at(var3, var4, 2, 0, 0);

      for (int var10 = -2; var10 <= 2; var10++) {
         for (int var11 = -2; var11 <= 2; var11++) {
            if (var10 != 0 || var11 != 0) {
               BlockPos var12 = var3.offset(var10, 0, var11);
               boolean var13 = Math.abs(var10) <= 1 && Math.abs(var11) <= 1
                  || Math.abs(var10) == 2 && Math.abs(var11) == 2
                  || var12.equals(var8)
                  || var12.equals(var9);
               if (var2 && Math.abs(var10) <= 1 && Math.abs(var11) == 2 && (var12.equals(at(var3, var4, -1, 0, -2)) || var12.equals(at(var3, var4, 0, 0, -2)) || var12.equals(at(var3, var4, 1, 0, -2)) || var12.equals(var5) || var12.equals(var6))) {
                  // 2.110.2: the wide pedestals, three blocks across at the front and the back
                  var1.add(new RiftDestabilizerBlockEntity.Part(var12, RiftDestabilizerPartBlock.Kind.PEDESTAL));
                  continue;
               }
               RiftDestabilizerPartBlock.Kind var14 = !var12.equals(var5) && !var12.equals(var6)
                  ? (
                     var12.equals(var7)
                        ? (var2 ? RiftDestabilizerPartBlock.Kind.PEDESTAL : RiftDestabilizerPartBlock.Kind.PANEL)
                        : (var13 ? RiftDestabilizerPartBlock.Kind.TOWER : RiftDestabilizerPartBlock.Kind.DECK)
                  )
                  : (
                     var2
                        ? RiftDestabilizerPartBlock.Kind.DECK
                        : (var12.equals(var5) ? RiftDestabilizerPartBlock.Kind.BREAKER : RiftDestabilizerPartBlock.Kind.ESTOP)
                  );
               var1.add(new RiftDestabilizerBlockEntity.Part(var12, var14, var14 == RiftDestabilizerPartBlock.Kind.PANEL && var4.getAxis() == Direction.Axis.X ? 1 : 0));
            }
         }
      }

      if (var2) {
         var1.add(new RiftDestabilizerBlockEntity.Part(var7.above(), RiftDestabilizerPartBlock.Kind.PEDESTAL_UPPER));
         for (int var18 = -1; var18 <= 1; var18++) {
            var1.add(new RiftDestabilizerBlockEntity.Part(at(var3, var4, var18, 1, -2), RiftDestabilizerPartBlock.Kind.PEDESTAL_UPPER));
            if (var18 != 0) {
               var1.add(new RiftDestabilizerBlockEntity.Part(at(var3, var4, var18, 1, 2), RiftDestabilizerPartBlock.Kind.PEDESTAL_UPPER));
            }
         }
      } else {
         var1.add(new RiftDestabilizerBlockEntity.Part(var7.above(), RiftDestabilizerPartBlock.Kind.PANEL_UPPER, var4.getAxis() == Direction.Axis.X ? 1 : 0));
      }

      for (int var15 = 1; var15 <= 6; var15++) {
         var1.add(new RiftDestabilizerBlockEntity.Part(var3.above(var15), RiftDestabilizerPartBlock.Kind.TOWER));
         var1.add(new RiftDestabilizerBlockEntity.Part(var8.above(var15), RiftDestabilizerPartBlock.Kind.TOWER));
         var1.add(new RiftDestabilizerBlockEntity.Part(var9.above(var15), RiftDestabilizerPartBlock.Kind.TOWER));
      }

      for (int var16 = -1; var16 <= 1; var16 += 2) {
         for (int var17 = -1; var17 <= 1; var17 += 2) {
            var1.add(new RiftDestabilizerBlockEntity.Part(var3.offset(var16 * 2, 1, var17 * 2), RiftDestabilizerPartBlock.Kind.TOWER));
         }
      }

      return var1;
   }

   private static boolean isPart(BlockState var0) {
      return var0.is((Block)ModBlocks.RIFT_DESTABILIZER_PART.get());
   }

   private void refreshFormed(ServerLevel var1) {
      boolean var2 = floorComplete(var1, this.worldPosition);
      List var3 = this.parts();
      if (var2) {
         for (RiftDestabilizerBlockEntity.Part var5 : (java.lang.Iterable<RiftDestabilizerBlockEntity.Part>)(Object)(var3)) {
            BlockState var6 = var1.getBlockState(var5.pos());
            if (!var6.isAir() && !var6.canBeReplaced() && !isPart(var6) && !AddonControls.isAddon(var6)) {
               var2 = false;
               break;
            }
         }
      }

      if (var2) {
         for (BlockPos var12 : oldSpots(this.worldPosition, this.getFacing())) {
            if (AddonControls.isAddon(var1.getBlockState(var12))) {
               var1.removeBlock(var12, false);
            }
         }

         BlockState var10 = ((RiftDestabilizerPartBlock)ModBlocks.RIFT_DESTABILIZER_PART.get()).defaultBlockState();
         HashSet var13 = new HashSet();

         for (RiftDestabilizerBlockEntity.Part var7 : (java.lang.Iterable<RiftDestabilizerBlockEntity.Part>)(Object)(var3)) {
            var13.add(var7.pos());
            BlockState var8 = (BlockState)((BlockState)var10.setValue(RiftDestabilizerPartBlock.KIND, var7.kind()))
               .setValue(RiftDestabilizerPartBlock.CORNER, var7.corner());
            if (var1.getBlockState(var7.pos()) != var8) {
               var1.setBlock(var7.pos(), var8, 3);
            }
         }

         for (BlockPos var16 : BlockPos.betweenClosed(this.worldPosition.offset(-2, 0, -2), this.worldPosition.offset(2, 8, 2))) {
            if (isPart(var1.getBlockState(var16)) && !var13.contains(var16)) {
               var1.removeBlock(var16.immutable(), false);
            }
         }

         this.placeControls(var1);
      }

      if (var2 != this.formed) {
         this.formed = var2;
         if (var2) {
            var1.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 0.8F);
         } else {
            removeParts(var1, this.worldPosition);
            this.releaseItems(var1);
            this.on = false;
         }

         BlockState var11 = this.getBlockState();
         if ((Boolean)var11.getValue(RiftDestabilizerBlock.FORMED) != var2) {
            var1.setBlock(this.worldPosition, (BlockState)var11.setValue(RiftDestabilizerBlock.FORMED, var2), 3);
         }

         this.sync();
      }
   }

   public static void removeParts(ServerLevel var0, BlockPos var1) {
      if (var0.getBlockEntity(var1) instanceof RiftDestabilizerBlockEntity var2) {
         var2.releaseItems(var0);
      }

      for (Direction var9 : Plane.HORIZONTAL) {
         ArrayList var4 = new ArrayList(oldSpots(var1, var9));
         var4.add(controlSpot(var1, var9));
         var4.add(overloadSpot(var1, var9));
         for (int var10 = -1; var10 <= 1; var10 += 2) {
            var4.add(at(var1, var9, var10, 2, 2));
            var4.add(at(var1, var9, var10, 2, -2));
         }
         var4.add(lampSpot(var1, var9, true));
         var4.add(lampSpot(var1, var9, false));

         for (BlockPos var6 : (java.lang.Iterable<BlockPos>)(Object)(var4)) {
            if (AddonControls.isAddon(var0.getBlockState(var6))) {
               var0.removeBlock(var6, false);
            }
         }
      }

      CreateHook.dropLinks(var0, var1);

      for (BlockPos var10 : BlockPos.betweenClosed(var1.offset(-2, 0, -2), var1.offset(2, 8, 2))) {
         if (isPart(var0.getBlockState(var10))) {
            var0.removeBlock(var10.immutable(), false);
         }
      }
   }

   public void setRemoved() {
      if (this.level != null && this.level.isClientSide) {
         Bubbles.clientForget(this.worldPosition);
      }

      super.setRemoved();
      if (this.level != null && !this.level.isClientSide) {
         synchronized (LIVE) {
            Set var2 = (Set)LIVE.get(this.level);
            if (var2 != null) {
               var2.remove(this);
            }
         }
      }
   }

   private void sync() {
      this.setChanged();
      this.syncedEnergyStep = Math.round(this.energyFraction() * 20.0F);
      this.syncedStrength = this.strength;
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   private void writeShared(CompoundTag var1) {
      var1.putBoolean("Formed", this.formed);
      var1.putBoolean("On", this.on);
      var1.putBoolean("Powered", this.powered);
      var1.putFloat("Strength", this.strength);
      var1.putInt("Up", Math.max(1, (Integer)RiftConfig.get(RiftConfig.DESTABILIZER_SPINUP) * 20));
      var1.putLong("EStop", this.estopUntil);
      var1.putLong("Pressed", this.pressedAt);
      var1.putLong("Collapsed", this.collapsedUntil);
      var1.putInt("Down", this.downCause);
      var1.putLong("DownAt", this.downAt);
      var1.putInt("Drive", this.drive);
      var1.putBoolean("Safe", this.safeties);
      var1.putBoolean("Safe117", true);
      var1.putBoolean("ChA", this.chanA);
      var1.putBoolean("ChB", this.chanB);
      var1.putFloat("Strain", this.strain);
      var1.putInt("Ovl", this.overloadTicks);
      var1.putBoolean("Cage", this.cageOpen);
      var1.putLong("Rupture", this.ruptureAt);
      var1.putBoolean("Mains", this.mains);
      var1.putBoolean("CapOn", this.capOn);
      var1.putFloat("Caps", this.capCharge);
      var1.putInt("Ev", this.eventKind);
      var1.putLong("EvAt", this.eventAt);
      if (this.rival != null) {
         var1.putLong("Rival", this.rival.asLong());
      }

      if (this.serving != null && this.fieldRadius > 0.0F) {
         var1.putLong("Serving", this.serving.asLong());
         var1.putDouble("FX", this.fieldCentre.x);
         var1.putDouble("FY", this.fieldCentre.y);
         var1.putDouble("FZ", this.fieldCentre.z);
         var1.putFloat("FR", this.fieldRadius);
      }
   }

   private void readShared(CompoundTag var1) {
      this.formed = var1.getBoolean("Formed");
      this.on = var1.getBoolean("On");
      this.powered = var1.getBoolean("Powered");
      this.strength = var1.getFloat("Strength");
      if (var1.contains("Up")) {
         this.syncedUp = var1.getInt("Up");
      }

      this.freshStrength = true;
      if (var1.contains("EStop")) {
         this.estopUntil = var1.getLong("EStop");
      }

      if (var1.contains("Pressed")) {
         this.pressedAt = var1.getLong("Pressed");
      }

      if (var1.contains("Collapsed")) {
         this.collapsedUntil = var1.getLong("Collapsed");
      }

      this.downCause = var1.getInt("Down");
      this.drive = Mth.clamp(var1.getInt("Drive"), 0, 2);
      this.safeties = !var1.contains("Safe") || var1.getBoolean("Safe");
      this.chanA = !var1.contains("ChA") || var1.getBoolean("ChA");
      this.chanB = !var1.contains("ChB") || var1.getBoolean("ChB");
      if (!var1.contains("Safe117")) {
         // 2.117: one-time reset. The old press-to-toggle switches left machines with the safeties out and the drive at
         // 3 without the operator knowing, so they ran themselves into overload. Back to safe: safeties in, both trip
         // channels in, drive 1. From here on only the operator's own switches change these.
         this.safeties = true;
         this.chanA = true;
         this.chanB = true;
         this.drive = 0;
         this.strain = 0.0F;
      }
      this.strain = var1.getFloat("Strain");
      this.overloadTicks = var1.getInt("Ovl");
      this.cageOpen = var1.getBoolean("Cage");
      if (var1.contains("Rupture")) {
         this.ruptureAt = var1.getLong("Rupture");
      }
      // older saves have no procedure state: treat a machine that was on as already through it
      this.mains = !var1.contains("Mains") || var1.getBoolean("Mains");
      this.capOn = var1.contains("CapOn") ? var1.getBoolean("CapOn") : var1.getBoolean("On");
      this.capCharge = var1.contains("Caps") ? var1.getFloat("Caps") : (var1.getBoolean("On") ? 1.0F : 0.0F);
      this.eventKind = var1.getInt("Ev");
      if (var1.contains("EvAt")) {
         this.eventAt = var1.getLong("EvAt");
      }
      if (var1.contains("DownAt")) {
         this.downAt = var1.getLong("DownAt");
      }

      this.rival = var1.contains("Rival") ? BlockPos.of(var1.getLong("Rival")) : null;
      if (var1.contains("Serving")) {
         this.serving = BlockPos.of(var1.getLong("Serving"));
         this.fieldCentre = new Vec3(var1.getDouble("FX"), var1.getDouble("FY"), var1.getDouble("FZ"));
         this.fieldRadius = var1.getFloat("FR");
      } else {
         this.serving = null;
         this.fieldRadius = 0.0F;
      }
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      this.writeShared(var1);
      var1.putInt("Energy", this.energy.getEnergyStored());
      if (this.owner != null) {
         var1.putUUID("Owner", this.owner);
      }
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.readShared(var1);
      if (var1.contains("Energy")) {
         this.energy.set(var1.getInt("Energy"));
      }

      this.owner = var1.hasUUID("Owner") ? var1.getUUID("Owner") : null;
      if (var1.contains("EnergyFrac")) {
         this.clientEnergy = var1.getFloat("EnergyFrac");
      }

      this.servedAt = -4611686018427387904L;
      if (this.level != null && this.level.isClientSide && this.shown == 0.0F && this.prevShown == 0.0F && this.strength >= 1.0F) {
         this.shown = this.prevShown = 1.0F;
      }
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = super.getUpdateTag(var1);
      this.writeShared(var2);
      var2.putFloat("EnergyFrac", this.energyFraction());
      return var2;
   }

   @Nullable
   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   private static class Buffer extends EnergyStorage {
      Buffer(int var1, int var2) {
         super(var1, var2, 0);
      }

      boolean pay(int var1) {
         if (this.energy < var1) {
            return false;
         }

         this.energy -= var1;
         return true;
      }

      void set(int var1) {
         this.energy = Mth.clamp(var1, 0, this.capacity);
      }
   }



   // ------------------------------------------------------------------ 2.110: the start-up procedure

   public boolean hasMains() {
      return this.mains;
   }

   public float getCapCharge() {
      return this.capCharge;
   }

   public int getEventKind() {
      return this.eventKind;
   }

   public long getEventAt() {
      return this.eventAt;
   }

   private void event(ServerLevel lv, int kind) {
      this.eventKind = kind;
      this.eventAt = lv.getGameTime();
      this.sync();
   }

   /** Mains on or off (the breaker post, or the console's MAINS switch). Off while running is the hard drop. */
   private void setMains(ServerLevel lv, boolean want, @Nullable Player p) {
      if (want == this.mains) {
         return;
      }
      this.mains = want;
      if (want) {
         this.lampTestUntil = lv.getGameTime() + 30L;
      }
      lv.playSound(null, this.worldPosition, ModSounds.PROJECTOR_BREAKER.get(), SoundSource.BLOCKS, 1.1F, want ? 1.2F : 0.9F);
      if (!want) {
         // 2.111: with the safeties armed, cutting mains under load is an ordinary run-down; the hard drop needs them out
         boolean running = this.strength > 0.3F && !this.safetiesArmed();
         this.on = false;
         if (running) {
            // hard drop: the field falls in on itself, the segments slam home, five seconds down
            this.wentDown(1);
            this.strength = Math.min(this.strength, 0.3F);
            this.collapsedUntil = lv.getGameTime() + 100L;
            Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F, 0.6F);
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 2.0F, 0.5F);
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.5F, 0.4F);
            this.say(p, "message.riftwalk.destab.hard_drop");
            this.event(lv, EV_DROP);
            this.releaseItems(lv);
         } else if (this.strength > 0.0F) {
            this.wentDown(1);
         }
      }
      this.sync();
   }

   /**
    * IGNITE: starts the run once mains is on and all four drums are charged; pressed again it's a normal shut-down.
    * Out of order it has consequences: drums not full is a brown-out stall (the breaker trips with an arc flash, ten
    * seconds locked out); a cold start at drive 3 with the safeties off is a cold slam (strain jumps by 60%).
    */
   private void ignite(ServerLevel lv, @Nullable Player p, Vec3 here) {
      lv.playSound(null, here.x, here.y, here.z, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.6F);
      if (this.overloadTicks > 0) {
         this.say(p, "message.riftwalk.destab.runaway");
         return;
      }
      if (this.on) {
         this.on = false;
         if (this.strength > 0.0F) {
            this.wentDown(1);
         }
         this.sync();
         return;
      }
      if (!this.mains || this.isLockedOut() || lv.getGameTime() < this.trippedUntil) {
         lv.playSound(null, here.x, here.y, here.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
         this.tellNear(!this.mains ? "message.riftwalk.destab.no_mains" : "message.riftwalk.destab.locked");
         return;
      }
      if (this.energy.getEnergyStored() <= 0 && !this.powered) {
         // 2.149 (review B5): IGNITE was accepted with an empty store and stayed on, to start by itself when power came back
         lv.playSound(null, here.x, here.y, here.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
         this.armedIgnite = false;
         this.tellNear("message.riftwalk.destab.no_power");
         return;
      }
      if (this.capCharge < 1.0F && this.safetiesArmed()) {
         // 2.111: the interlock refuses; the stall only happens with the safeties out.
         // 2.113: if the drums are charging it arms instead, and ignites by itself the moment they are full
         if (this.capOn) {
            this.armedIgnite = true;
            this.tellNear("message.riftwalk.destab.armed_ignite");
         } else {
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
            this.tellNear("message.riftwalk.destab.not_charged");
         }
         return;
      }
      if (this.capCharge < 1.0F) {
         // brown-out stall
         this.mains = false;
         this.capCharge = 0.0F;
         this.trippedUntil = lv.getGameTime() + 200L;
         BlockPos b = at(this.worldPosition, this.getFacing(), -1, 1, 2);
         lv.playSound(null, b, ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.6F, 0.8F);
         lv.playSound(null, b, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 0.6F, 1.6F);
         Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.0F, 0.5F);
         this.say(p, "message.riftwalk.destab.stall");
         this.event(lv, EV_STALL);
         return;
      }
      this.on = true;
      // 2.112: the start kicks a ring of dust out across the floor
      for (int i = 0; i < 28; i++) {
         double ang = i * Math.PI * 2.0 / 28.0;
         lv.sendParticles(ParticleTypes.CLOUD, this.worldPosition.getX() + 0.5 + Math.cos(ang) * 3.0, this.worldPosition.getY() + 1.1, this.worldPosition.getZ() + 0.5 + Math.sin(ang) * 3.0, 0, Math.cos(ang), 0.05, Math.sin(ang), 0.35);
      }
      if (this.drive == 2 && !this.safeties && this.strength < 0.05F) {
         // cold slam
         this.strain = Math.min(0.95F, this.strain + 0.35F);
         Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 2.0F, 0.5F);
         lv.playSound(null, c.x, c.y, c.z, ModSounds.PROJECTOR_STRAIN.get(), SoundSource.BLOCKS, 3.0F, 0.6F);
         this.say(p, "message.riftwalk.destab.slam");
         this.event(lv, EV_SLAM);
      }
      this.sync();
   }

   /** 2.112: what the machine does to the room: relief-valve steam, a rumble under strain, dust drawn in, a ready tone. */
   private void tickAmbience(ServerLevel lv, long now, boolean running) {
      double cx = this.worldPosition.getX() + 0.5, cy = this.worldPosition.getY(), cz = this.worldPosition.getZ() + 0.5;
      boolean ready = this.ready();
      if (ready && !this.wasReady) {
         lv.playSound(null, cx, cy + 1.5, cz, (SoundEvent)ModSounds.STARTUP_READY.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
      }
      this.wasReady = ready;
      if (!running || this.overloadTicks > 0) {
         return;
      }
      if (this.safetiesArmed() && this.drive >= 1 && now % 70L == 0L) {
         // the relief valves on the corner tanks, one pair at a time
         int pair = (int)(now / 70L % 2L);
         for (int i = pair; i < 4; i += 2) {
            double ang = i * Math.PI / 2.0 + Math.PI / 4.0;
            lv.sendParticles(ParticleTypes.CLOUD, cx + Math.cos(ang) * 2.6, cy + 3.1, cz + Math.sin(ang) * 2.6, 0, Math.cos(ang) * 0.6, 1.0, Math.sin(ang) * 0.6, 0.12);
            lv.sendParticles(ParticleTypes.CLOUD, cx + Math.cos(ang) * 2.6, cy + 3.1, cz + Math.sin(ang) * 2.6, 5, 0.05, 0.1, 0.05, 0.03);
         }
         lv.playSound(null, cx, cy + 3.0, cz, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.7F);
      }
      if (this.strain > 0.45F && now % 50L == 0L) {
         lv.playSound(null, cx, cy + 4.5, cz, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1.0F + 3.0F * this.strain, 0.5F + 0.3F * (1.0F - this.strain));
      }
      if (now % 8L == 0L) {
         // motes drawn in to the core
         lv.sendParticles(ParticleTypes.PORTAL, cx, cy + 5.0, cz, 4, 1.8, 1.2, 1.8, 0.6);
      }
   }

   private int deadTicks;

   /** Mains on and power in the store: what charging the drums needs. */
   private boolean capsLive() {
      // a running machine fed exactly what it draws shows an empty store between ticks, so "paid this tick" counts too
      return this.mains && (this.energy.getEnergyStored() > 0 || this.on && this.powered);
   }

   private void tickCaps(ServerLevel lv) {
      if (this.energy.getEnergyStored() > 0 || this.on && this.powered) {
         this.deadTicks = 0;
      } else if (++this.deadTicks == 100 && (this.capOn || this.on)) {
         // the store has been empty for five seconds: CAPS drops out, and (2.149, review B5) so does IGNITE, so the
         // machine does not sit "on" with nothing in it and start by itself when power returns
         this.capOn = false;
         this.armedIgnite = false;
         if (this.on) {
            this.on = false;
            if (this.strength > 0.0F) {
               this.wentDown(1);
            }
         }
         this.tellNear("message.riftwalk.destab.no_power");
         this.sync();
      }
      if (!this.mains && this.capOn) {
         // 2.149 (review B6): CAPS was refused with MAINS off, but stayed on if MAINS went off afterwards
         this.capOn = false;
         this.armedIgnite = false;
         this.sync();
      }
      if (this.armedIgnite) {
         if (!this.mains || !this.capOn || this.on) {
            this.armedIgnite = false;
         } else if (this.capCharge >= 1.0F) {
            this.armedIgnite = false;
            this.ignite(lv, null, Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.5, 0.0));
         }
      }
      float before = this.capCharge;
      if (this.on && this.mains) {
         this.capCharge = 1.0F;
      } else if (this.mains && this.capOn && this.energy.getEnergyStored() > 0) {
         this.capCharge = Math.min(1.0F, this.capCharge + 1.0F / 160.0F);
      } else if (!this.mains) {
         this.capCharge = Math.max(0.0F, this.capCharge - 1.0F / 600.0F);
      }
      if ((int)(before * 4.0F) != (int)(this.capCharge * 4.0F)) {
         if (this.capCharge > before) {
            Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.5, 0.0);
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 0.6F + 0.15F * (int)(this.capCharge * 4.0F));
         }
         this.sync();
      }
   }

   // ------------------------------------------------------------------ 2.108: the overload control desk

   public int getDrive() {
      return this.drive;
   }

   public boolean safetiesArmed() {
      return this.safeties && (this.chanA || this.chanB);
   }

   public float getStrain() {
      return this.strain;
   }

   public int getOverloadTicks() {
      return this.overloadTicks;
   }

   public long getRuptureAt() {
      return this.ruptureAt;
   }

   /** The strain at which the armed safeties trip the breaker: 90% with both channels, 95% with one, never with none. */
   public float tripAt() {
      if (!this.safeties || !this.chanA && !this.chanB) {
         return 2.0F;
      }
      return this.chanA && this.chanB ? 0.9F : 0.95F;
   }

   /** Model state keys for the desk: lamps, lever notch, key, covers, cage, strain bar. */
   public java.util.Set<String> panelKeys(float partial) {
      java.util.HashSet<String> k = new java.util.HashSet<>();
      long t = this.level != null ? this.level.getGameTime() : 0L;
      k.add("d" + (this.drive + 1));
      if (this.safeties) {
         k.add("key_on");
      }
      if (this.chanA) {
         k.add("chanA");
      }
      if (this.chanB) {
         k.add("chanB");
      }
      if (this.cageOpen) {
         k.add("cage_open");
      }
      if (this.capOn) {
         k.add("caps_on");
      }
      if (this.capCharge >= 1.0F) {
         k.add("caps_full");
      }
      if (this.mains && this.capCharge >= 1.0F && !this.on) {
         if ((t / 10L) % 2L == 0L) {
            k.add("ignite_ready");
         }
      } else if (this.on) {
         k.add("ignite_ready");
      }
      if (this.safetiesArmed()) {
         k.add("panel_armed");
      }
      boolean ovl = this.overloadTicks > 0;
      if (this.strain >= 0.5F || ovl) {
         k.add("panel_heat");
      }
      int blink = ovl ? (this.overloadTicks <= VENT_CUTOFF ? 3 : 6) : 10;
      if (ovl ? (t / blink) % 2L == 0L : this.strain >= 0.85F) {
         k.add("panel_crit");
      }
      if (ovl && (t / 4L) % 2L == 0L) {
         k.add("panel_alarm");
      }
      int seg = ovl ? 5 : (int)Math.ceil(this.strain * 5.0F - 0.001F);
      for (int i = 1; i <= seg; i++) {
         k.add("s" + i);
      }
      return k;
   }

   private void setDrive(int want, @Nullable Player p) {
      if (want == 2 && this.safeties) {
         want = 1;
         if (this.level != null && this.drive != 1) {
            this.level.playSound(null, this.worldPosition.above(2), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.6F);
         }
         this.say(p, "message.riftwalk.destab.drive_gated");
      }
      if (want != this.drive) {
         this.drive = want;
         this.sync();
      }
   }

   private void say(@Nullable Player p, String key, Object... args) {
      if (p != null) {
         TimeBubble.bar(p, Component.translatable(key, args));
      }
   }

   /** A click on the desk, hit given in world space. Works out which control it landed on from the sloped face. */
   public void panelClick(Player p, Vec3 hit) {
      if (!(this.level instanceof ServerLevel lv) || !this.formed) {
         return;
      }
      Direction f = this.getFacing();
      Direction l = f.getCounterClockWise();
      Vec3 d = hit.subtract(Vec3.atBottomCenterOf(this.worldPosition));
      double x = d.x * l.getStepX() + d.z * l.getStepZ();
      double z = d.x * f.getStepX() + d.z * f.getStepZ();
      double a = 0.5;
      double dy = d.y - 1.37, dz = z - 1.99;
      double w = -dy * Math.sin(a) + dz * Math.cos(a);
      double u = x;
      String c = null;
      double best = 1.0E9;
      double[][] at = {{-0.31, -0.11, 0.11}, {0.24, -0.11, 0.07}, {0.355, -0.11, 0.07}, {-0.2, 0.13, 0.11}, {0.14, 0.12, 0.13}, {-0.02, -0.11, 0.18},
         {-0.37, 0.14, 0.07}, {0.37, 0.14, 0.07}};
      String[] names = {"key", "chanA", "chanB", "drive", "vent", "screen", "caps", "ignite"};
      for (int i = 0; i < at.length; i++) {
         double e = Math.hypot(u - at[i][0], w - at[i][1]);
         if (e < at[i][2] && e < best) {
            best = e;
            c = names[i];
         }
      }
      if (c == null) {
         c = "screen";
      }
      Vec3 here = hit;
      switch (c) {
         case "key" -> {
            this.safeties = !this.safeties;
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.6F, this.safeties ? 1.6F : 1.2F);
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, 1.4F);
            if (!this.safeties && this.drive == 2) {
               // nothing to do: drive 3 was only reachable with the key off
            }
            if (this.safeties && this.drive == 2) {
               this.drive = 1;
               lv.playSound(null, here.x, here.y, here.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.5F, 1.4F);
            }
            this.say(p, this.safeties ? "message.riftwalk.destab.safeties_on" : "message.riftwalk.destab.safeties_off");
         }
         case "chanA", "chanB" -> {
            boolean on = c.equals("chanA") ? (this.chanA = !this.chanA) : (this.chanB = !this.chanB);
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, on ? 1.3F : 0.9F);
            this.say(p, on ? "message.riftwalk.destab.channel_on" : "message.riftwalk.destab.channel_off", c.equals("chanA") ? "A" : "B");
         }
         case "drive" -> {
            int next = (this.drive + 1) % 3;
            if (next == 2 && this.safeties) {
               next = 0;
               lv.playSound(null, here.x, here.y, here.z, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.5F, 1.6F);
               this.say(p, "message.riftwalk.destab.drive_gated");
            }
            this.drive = next;
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 0.6F + 0.2F * this.drive);
            if (next != 0 || !this.safeties) {
               this.say(p, "message.riftwalk.destab.drive", this.drive + 1);
            }
         }
         case "caps" -> {
            if (!this.capOn && !this.capsLive()) {
               lv.playSound(null, here.x, here.y, here.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
               this.say(p, !this.mains ? "message.riftwalk.destab.no_mains" : "message.riftwalk.destab.no_power");
               return;
            }
            this.capOn = !this.capOn;
            lv.playSound(null, here.x, here.y, here.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.8F, this.capOn ? 1.2F : 0.8F);
            this.say(p, !this.mains ? "message.riftwalk.destab.caps_dead" : (this.capOn ? "message.riftwalk.destab.caps_on" : "message.riftwalk.destab.caps_off"));
         }
         case "ignite" -> this.ignite(lv, p, here);
         case "vent" -> {
            if (!this.cageOpen || p.isShiftKeyDown()) {
               this.cageOpen = !this.cageOpen;
               lv.playSound(null, here.x, here.y, here.z, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, this.cageOpen ? 1.5F : 1.2F);
            } else {
               this.vent(lv, p, here);
            }
         }
         default -> this.say(
            p, "message.riftwalk.destab.status", Math.round(this.strain * 100.0F), this.drive + 1,
            Component.translatable(this.safetiesArmed() ? "message.riftwalk.destab.armed" : "message.riftwalk.destab.disarmed")
         );
      }
      this.sync();
   }

   private void vent(ServerLevel lv, @Nullable Player p, Vec3 here) {
      lv.playSound(null, here.x, here.y, here.z, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.2F, 0.5F);
      if (this.overloadTicks > 0 && this.overloadTicks <= VENT_CUTOFF) {
         lv.playSound(null, here.x, here.y, here.z, ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.2F, 1.4F);
         lv.sendParticles(ParticleTypes.ELECTRIC_SPARK, here.x, here.y, here.z, 20, 0.1, 0.1, 0.1, 0.3);
         this.say(p, "message.riftwalk.destab.vent_late");
         return;
      }
      if (this.strength <= 0.0F && this.overloadTicks <= 0) {
         this.say(p, "message.riftwalk.destab.vent_idle");
         return;
      }
      double cx = this.worldPosition.getX() + 0.5, cz = this.worldPosition.getZ() + 0.5;
      for (int i = 0; i < 4; i++) {
         double ang = i * Math.PI / 2.0 + Math.PI / 4.0;
         lv.sendParticles(ParticleTypes.CLOUD, cx + Math.cos(ang) * 2.4, this.worldPosition.getY() + 2.2, cz + Math.sin(ang) * 2.4, 30, 0.2, 0.8, 0.2, 0.08);
      }
      lv.playSound(null, cx, this.worldPosition.getY() + 2, cz, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 3.0F, 0.5F);
      lv.playSound(null, cx, this.worldPosition.getY() + 2, cz, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.5F, 0.6F);
      this.overloadTicks = 0;
      this.strain = 0.0F;
      this.cageOpen = false;
      this.event(lv, 4);   // 2.114: the vent clip
      this.collapse(lv);
      this.say(p, "message.riftwalk.destab.vented");
   }

   private Vec3 fieldMiddle() {
      return this.hasField() ? this.fieldCentre : Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
   }

   private double fieldReach() {
      return this.hasField() ? Math.max(8.0, this.fieldRadius) : 14.0;
   }

   /**
    * Holds everything inside the field where it was when the hold began: position fixed, motion zero. With players
    * true, players are pinned too (heavy slowness) rather than teleported, so the camera stays free.
    */
   private void holdEntities(ServerLevel lv, boolean players) {
      Vec3 c = this.fieldMiddle();
      double r = this.fieldReach();
      for (net.minecraft.world.entity.Entity e : lv.getEntities((net.minecraft.world.entity.Entity)null, new AABB(c, c).inflate(r), x -> x.isAlive() && !x.isSpectator())) {
         if (e.position().distanceToSqr(c) > r * r) {
            continue;
         }
         if (e instanceof Player p) {
            if (players) {
               p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 4, 7, false, false, false));
            }
            continue;
         }
         Vec3[] h = this.held.computeIfAbsent(e.getUUID(), k -> new Vec3[]{e.position(), e.getDeltaMovement()});
         e.setPos(h[0].x, h[0].y, h[0].z);
         e.setDeltaMovement(Vec3.ZERO);
         e.hurtMarked = true;
         e.fallDistance = 0.0F;
      }
   }

   /** Lets everything held carry on with the motion it had when it was stopped. */
   private void releaseHeld(ServerLevel lv) {
      for (java.util.Map.Entry<java.util.UUID, Vec3[]> en : this.held.entrySet()) {
         net.minecraft.world.entity.Entity e = lv.getEntity(en.getKey());
         if (e != null) {
            e.setDeltaMovement(en.getValue()[1]);
            e.hurtMarked = true;
         }
      }
      this.held.clear();
   }

   /** Testing (2.109): straight into overload with the given countdown, as if the strain had just reached 100%. */
   /** 2.122: the nearest formed Destabilizer to a point, within reach, or null. */
   public static RiftDestabilizerBlockEntity nearest(ServerLevel lv, BlockPos from, double reach) {
      Set<RiftDestabilizerBlockEntity> live = LIVE.get(lv);
      RiftDestabilizerBlockEntity best = null;
      double bestD = reach * reach;
      if (live != null) {
         for (RiftDestabilizerBlockEntity d : new ArrayList<>(live)) {
            double dd = d.worldPosition.distSqr(from);
            if (!d.isRemoved() && d.formed && dd < bestD) {
               bestD = dd;
               best = d;
            }
         }
      }
      return best;
   }

   /**
    * 2.122: a Rift Generator's overload has reached across to this machine. With the safeties armed it trips (and is
    * none the worse); with them out, and the machine running, the overload takes it too.
    */
   public void cascadeHit(ServerLevel lv) {
      Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
      lv.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 120, 1.5, 2.5, 1.5, 0.6);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 4.0F, 1.3F);
      if (this.strength <= 0.05F || this.overloadTicks > 0) {
         return;
      }
      if (this.safetiesArmed()) {
         this.strain = Math.max(this.strain, this.tripAt());
      } else {
         this.forceOverload(lv, OVERLOAD_TICKS);
      }
      this.sync();
   }

   public void forceOverload(ServerLevel lv, int ticks) {
      this.strain = 1.0F;
      this.overloadTicks = Math.max(VENT_CUTOFF + 20, ticks);
      Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.BLOCKS, 4.0F, 0.6F);
      this.sync();
   }

   private void tickPanel(ServerLevel lv, long now) {
      this.tickCaps(lv);
      // 7: the frozen detonation. Time stands still round the blast, then it finishes all at once
      if (this.thawAt > 0L) {
         if (now < this.thawAt) {
            if (now >= this.ruptureAt + BLAST_LEAD) {
               this.holdEntities(lv, true);
            }
            return;
         }
         this.thawAt = -1L;
         this.releaseHeld(lv);
         this.blast(lv);
         return;
      }
      boolean running = this.formed && this.strength > 0.5F && this.powered;
      float before = this.strain;
      this.tickAmbience(lv, now, running);
      if (this.overloadTicks > 0) {
         this.overloadTicks--;
         this.strain = 1.0F;
         Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
         if (this.overloadTicks % 20 == 0) {
            lv.playSound(null, c.x, c.y, c.z, ModSounds.PROJECTOR_ALARM.get(), SoundSource.BLOCKS, 4.0F, 0.8F + 0.4F * (1.0F - this.overloadTicks / (float)OVERLOAD_TICKS));
         }
         if (this.overloadTicks % 30 == 0) {
            lv.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 1.2, 1.2, 1.2, 0.4);
         }
         if (this.overloadTicks <= VENT_CUTOFF && this.overloadTicks % 10 == 0) {
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 5.0F, 0.7F + 0.6F * (1.0F - this.overloadTicks / (float)VENT_CUTOFF));
         }
         if (this.overloadTicks % 100 == 0 || this.overloadTicks == VENT_CUTOFF || this.overloadTicks <= 40) {
            this.sync();
         }
         // 1: time stutters inside the field: everything not a player hangs for a beat, then carries on, more often
         // as the countdown runs out
         float frac = 1.0F - this.overloadTicks / (float)OVERLOAD_TICKS;
         int period = (int)Mth.lerp(frac, 60.0F, 18.0F);
         int phase = this.overloadTicks % period;
         if (phase < 7) {
            this.holdEntities(lv, false);
            if (phase == 6) {
               lv.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2.5F, 0.5F);
            }
         } else if (!this.held.isEmpty()) {
            this.releaseHeld(lv);
         }
         if (this.overloadTicks <= 0) {
            this.rupture(lv);
         }
         return;
      }
      if (running && this.safetiesArmed()) {
         // 2.111: self-relieving. The relief valves bleed strain toward a safe holding level, whatever it was
         float hold = RELIEF_LEVEL[Mth.clamp(this.drive, 0, 2)] + (this.chanA && this.chanB ? 0.0F : 0.2F) + (this.rival != null ? 0.1F : 0.0F);
         this.strain = this.strain > hold ? Math.max(hold, this.strain - 0.003F) : Math.min(hold, this.strain + 0.001F);
      } else {
         float rate = running ? DRIVE_STRAIN[Mth.clamp(this.drive, 0, 2)] + (this.rival != null ? 0.0002F : 0.0F) : -0.002F;
         this.strain = Mth.clamp(this.strain + rate, 0.0F, 1.0F);
      }
      if (running && this.strain >= this.tripAt()) {
         // the armed safeties throw the breaker and hold the field down for ten seconds, redstone or not
         this.on = false;
         this.trippedUntil = now + 200L;
         this.wentDown(1);
         Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.5, 0.0);
         lv.playSound(null, c.x, c.y, c.z, ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.6F, 0.9F);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.5F, 1.4F);
         this.sync();
      } else if (running && this.strain >= 1.0F) {
         this.overloadTicks = OVERLOAD_TICKS;
         Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.WITHER_SPAWN, SoundSource.BLOCKS, 4.0F, 0.6F);
         lv.playSound(null, c.x, c.y, c.z, ModSounds.PROJECTOR_STRAIN.get(), SoundSource.BLOCKS, 6.0F, 0.6F);
         this.sync();
      }
      if (Math.abs(this.strain - before) > 0.0F && ((int)(this.strain * 50.0F) != (int)(before * 50.0F))) {
         this.sync();
      }
   }

   /**
    * The overload runs out: 2.108 placeholder blast (flash, boom, knockback and damage falling off with distance, no
    * block damage), then the collapse cooldown. The full sequence (draw-in, detonation, wreck, the strange after
    * effects) replaces this once it's designed.
    */
   /**
    * The overload runs out (2.109): the blast starts, and BLAST_LEAD ticks in, time stops round it for FREEZE_TICKS.
    * Everything inside is held where it is (players pinned) and the blast hangs frozen on screen; then time resumes,
    * the boom lands, everything is thrown and hurt, and the machine collapses. No block damage.
    */
   private void rupture(ServerLevel lv) {
      this.overloadTicks = 0;
      this.strain = 0.0F;
      this.cageOpen = false;
      this.ruptureAt = lv.getGameTime();
      this.thawAt = this.ruptureAt + BLAST_LEAD + FREEZE_TICKS;
      this.releaseHeld(lv);
      Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 6.0F, 0.5F);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 6.0F, 0.4F);
      this.sync();
   }

   private void blast(ServerLevel lv) {
      Vec3 c = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 4.5, 0.0);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 12.0F, 0.5F);
      lv.playSound(null, c.x, c.y, c.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.BLOCKS, 12.0F, 0.45F);
      lv.playSound(null, c.x, c.y, c.z, ModSounds.PROJECTOR_MELTDOWN.get(), SoundSource.BLOCKS, 10.0F, 0.7F);
      double reach = 16.0;
      for (net.minecraft.world.entity.Entity e : lv.getEntities((net.minecraft.world.entity.Entity)null, new AABB(c, c).inflate(reach), e -> e.isAlive() && !e.isSpectator())) {
         Vec3 off = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(c);
         double dist = Math.max(1.0, off.length());
         if (dist > reach) {
            continue;
         }
         double k = 1.0 - dist / reach;
         Vec3 dir = off.normalize();
         e.push(dir.x * 2.2 * k, 0.4 + 0.8 * k, dir.z * 2.2 * k);
         e.hurtMarked = true;
         if (e instanceof net.minecraft.world.entity.LivingEntity le) {
            le.hurt(lv.damageSources().explosion(null, null), (float)(18.0 * k * k + 2.0 * k));
         }
      }
      this.collapse(lv);
   }

   private record Part(BlockPos pos, RiftDestabilizerPartBlock.Kind kind, int corner) {
      Part(BlockPos var1, RiftDestabilizerPartBlock.Kind var2) {
         this(var1, var2, 0);
      }
   }
}
