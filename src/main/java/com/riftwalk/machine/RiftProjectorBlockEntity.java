package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.client.ClientHooks;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.AddonControls;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.compat.light.Glows;
import com.riftwalk.compat.light.Glows.Glow;
import com.riftwalk.compat.maps.MapMarkers;
import com.riftwalk.compat.maps.MapMarkers.Kind;
import com.riftwalk.compat.maps.MapMarkers.Marker;
import com.riftwalk.entity.LanceTearEntity;
import com.riftwalk.entity.RiftEntity;
import com.riftwalk.entity.RiftRuptureEntity;
import com.riftwalk.entity.StableRiftEntity;
import com.riftwalk.network.OpenRiftScreenPayload.DimOption;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModEntities;
import com.riftwalk.registry.ModSounds;
import com.riftwalk.travel.RiftCost;
import com.riftwalk.travel.RiftTravelManager;
import com.riftwalk.travel.VisitedDimensions;
import io.redspace.ironsspellbooks.api.util.CameraShakeData;
import io.redspace.ironsspellbooks.api.util.CameraShakeManager;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.particle.ShockwaveParticleOptions;
import io.redspace.ironsspellbooks.particle.SparkParticleOptions;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.joml.Vector3f;

public class RiftProjectorBlockEntity extends BlockEntity implements LinkHost, MenuProvider {
   public static final int CHARGE_TICKS = 200;
   public static final int FIRE_TICKS = 40;
   public static final int CLOSE_TICKS = 160;

   /** 2.121: the opening takes twenty seconds (it was ten); a Lance shot keeps its ten-second charge. */
   public int chargeTicks() {
      return this.lanceMode ? 200 : 400;
   }

   private static final Vector3f CYAN = new Vector3f(0.3F, 0.9F, 1.0F);
   private final EnergyStorage energy = new EnergyStorage(
      (Integer)RiftConfig.get(RiftConfig.PROJECTOR_CAPACITY), (Integer)RiftConfig.get(RiftConfig.PROJECTOR_MAX_INPUT), 0
   ) {
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = super.receiveEnergy(var1, var2);
         if (var3 > 0 && !var2) {
            RiftProjectorBlockEntity.this.setChanged();
         }

         return var3;
      }
   };
   private final ItemStackHandler fuel = new ItemStackHandler(1) {
      public boolean isItemValid(int var1, ItemStack var2) {
         return RiftProjectorBlockEntity.fuelValue(var2) > 0;
      }

      protected void onContentsChanged(int var1) {
         RiftProjectorBlockEntity.this.setChanged();
      }
   };
   private RiftProjectorBlockEntity.State state = RiftProjectorBlockEntity.State.IDLE;
   private int stateTicks;
   private RiftProjectorBlockEntity.RedstoneMode redstoneMode = RiftProjectorBlockEntity.RedstoneMode.LEVEL;
   private boolean lastPowered;
   private boolean formed;
   @Nullable
   private ResourceKey<Level> targetDim;
   @Nullable
   private Vec3 target;
   private int openCost;
   private boolean overloadTarget;
   private int overloadTicks;
   @Nullable
   private UUID linkId;
   @Nullable
   private UUID entranceId;
   @Nullable
   private UUID exitId;
   @Nullable
   private Vec3 entranceCenter;
   private String status = "";
   public static final int L_OK = 0;
   public static final int L_WALL = 1;
   public static final int L_LAVA = 2;
   public static final int L_WATER = 3;
   public static final int L_DROP = 4;
   public static final int L_VOID = 5;
   public static final int C_AIR = 0;
   public static final int C_SOLID = 1;
   public static final int C_LAVA = 2;
   public static final int C_WATER = 3;
   public static final int V_VOID = 1;
   public static final int V_LAVA_NEAR = 2;
   public static final int V_LAVA_AT = 4;
   public static final int V_FALL = 8;
   public static final int V_WATER = 16;
   public static final int V_SHIFTED = 32;
   public static final int SURVEY = 9;
   public static final int COLUMN = 16;
   private byte[] landGrid = new byte[0];
   private byte[] landColumn = new byte[0];
   private int landFlags;
   private int landShift;
   private int landFall;
   private boolean surveyed;
   private boolean cascade;
   private int cascadeArm = -1;
   private float cascadeOrigin;
   private boolean tripped;
   private int nextZap;
   private boolean forceCascade;
   public long lastRunning = -4611686018427387904L;
   public long breakerPulledAt = -4611686018427387904L;
   private Boolean breakerSeen;
   private RiftProjectorBlockEntity.State prevStateSeen;
   // 2.111 start-up: coolant pumps, then coil pre-charge, then the rift. The interlock refuses anything out of order;
   // only with the interlock bypassed do mistakes have consequences (coil burst, boil-over).
   // 2.149 (review B11): a newly built machine starts cold. (Saves from before 2.111 have no keys and still load as on.)
   private boolean pumpsOn = false;
   private boolean coilsOn = false;
   private boolean interlock = true;
   private float coolant = 0.0F;
   private float coilCharge = 0.0F;
   private boolean boilOver;
   private long burstAt = Long.MIN_VALUE;
   private boolean wasReadyTone;
   private boolean armedOpen;
   private long embersUntil;
   private long estopAt = Long.MIN_VALUE;
   private long arcAt = Long.MIN_VALUE;
   private long arcTo;
   private boolean cascadeSent;

   /** 2.122: game time of the last emergency stop, for its hard-stop clip. */
   public long estopAt() {
      return this.estopAt;
   }

   /** 2.122: when and where the overload last reached across to another machine. */
   public long arcAt() {
      return this.arcAt;
   }

   public BlockPos arcTo() {
      return BlockPos.of(this.arcTo);
   }

   private long lampTestUntil;

   /** 2.113: a refusal from a console shows why, on the action bar of anyone standing at the controls. */
   private void tellNear(String key) {
      if (this.level instanceof ServerLevel lv && key != null && !key.isEmpty() && !TimeBubble.quiet(lv, this.worldPosition)) {
         for (net.minecraft.server.level.ServerPlayer pl : lv.players()) {
            if (pl.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) < 24.0 * 24.0) {
               TimeBubble.bar(pl, net.minecraft.network.chat.Component.translatable(key));
            }
         }
      }
   }


   /** Game time of the last coil burst (2.112), for the burst clip and the smoking stack. */
   public long burstAt() {
      return this.burstAt;
   }

   public boolean boilingOver() {
      return this.boilOver;
   }

   private RiftProjectorBlockEntity.State startupPrev = RiftProjectorBlockEntity.State.IDLE;

   public boolean pumpsOn() {
      return this.pumpsOn;
   }

   public float coolant() {
      return this.coolant;
   }

   public float coilCharge() {
      return this.coilCharge;
   }

   private void tickStartup(ServerLevel lv) {
      float c0 = this.coolant, k0 = this.coilCharge;
      // 2.148 (bug screen): "powered" used to mean only "breaker shut and formed", so the pumps ran and the coils
      // charged with nothing in the store. It now needs power in the machine, and switches left on with the store
      // empty for five seconds drop out, so nothing sits there turning on no power
      boolean powered = this.startupLive();
      if (this.energy.getEnergyStored() > 0 || this.state != RiftProjectorBlockEntity.State.IDLE) {
         this.deadTicks = 0;
      } else if (++this.deadTicks == 100 && AddonControls.cc() && (this.pumpsOn || this.coilsOn)) {
         this.setPumps(false);
         this.coilsOn = false;
         this.armedOpen = false;
         this.tellNear("ui.riftwalk.projector.status.no_power");
         this.sync();
      }
      if (AddonControls.cc() && this.state == RiftProjectorBlockEntity.State.IDLE) {
         // 2.149 (review B6): the refusals only looked at the moment a switch was thrown. Take the breaker away
         // afterwards, or the pumps from under a charge, and the later switch now drops out too
         if (this.breakerOpen && (this.pumpsOn || this.coilsOn)) {
            this.setPumps(false);
            this.coilsOn = false;
            this.armedOpen = false;
            this.tellNear("ui.riftwalk.projector.status.breaker");
            this.sync();
         } else if (this.coilsOn && !this.pumpsOn && this.interlock) {
            this.coilsOn = false;
            this.armedOpen = false;
            this.tellNear("ui.riftwalk.projector.status.need_pumps");
            this.sync();
         }
      }
      this.coolant = Mth.clamp(this.coolant + (this.pumpsOn && powered ? 1.0F / 100.0F : -1.0F / 300.0F), 0.0F, 1.0F);
      boolean idle = this.state == RiftProjectorBlockEntity.State.IDLE;
      if (this.startupPrev != RiftProjectorBlockEntity.State.IDLE && idle) {
         // the run spent the coils; they charge again (about ten seconds) before the next rift
         this.coilCharge = 0.0F;
         this.boilOver = false;
         this.embersUntil = lv.getGameTime() + 300L;
      }
      if (lv.getGameTime() < this.embersUntil && lv.getGameTime() % 3L == 0L) {
         // 2.114: the floor under the head stays hot for a while after a run: smoke and drifting ash
         Vec3 hot = this.local(0.0, 0.25, -4.0);
         lv.sendParticles(ParticleTypes.SMOKE, hot.x, hot.y, hot.z, 2, 0.9, 0.05, 0.9, 0.01);
         lv.sendParticles(ParticleTypes.WHITE_ASH, hot.x, hot.y + 0.5, hot.z, 3, 1.2, 0.4, 1.2, 0.01);
         if (lv.getGameTime() % 12L == 0L) {
            lv.sendParticles(ParticleTypes.SMALL_FLAME, hot.x, hot.y, hot.z, 1, 0.8, 0.02, 0.8, 0.005);
         }
      }
      this.startupPrev = this.state;
      if (idle) {
         boolean feed = this.coilsOn && powered && (this.coolant >= 1.0F || !this.interlock);
         this.coilCharge = Mth.clamp(this.coilCharge + (feed ? 1.0F / 200.0F : -1.0F / 600.0F), 0.0F, 1.0F);
         if (feed && this.coilCharge < 1.0F && (int)(k0 * 4.0F) != (int)(this.coilCharge * 4.0F)) {
            Vec3 at = this.local(0.0, 2.0, 0.0);
            lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_CHARGE.get(), SoundSource.BLOCKS, 2.0F, 0.8F + 0.12F * (int)(this.coilCharge * 4.0F));
         }
      } else if (this.state == RiftProjectorBlockEntity.State.OPEN && this.coolant < 0.5F) {
         if (this.interlock) {
            // self-relieving: coolant lost under load, the interlock runs the rift down by itself
            this.status = "ui.riftwalk.projector.status.coolant_lost";
            this.beginClose();
         } else if (!this.boilOver) {
            this.boilOver = true;
            Vec3 at = this.local(0.0, 2.0, 0.0);
            lv.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 3.0F, 0.5F);
            lv.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 60, 2.0, 0.6, 3.0, 0.05);
         }
      }
      if (this.boilOver && this.coolant >= 0.5F) {
         this.boilOver = false;
      }
      // 2.112: what each stage looks and sounds like in the room
      long now = lv.getGameTime();
      Direction face = this.getFacing();
      if (this.pumpsOn && powered && this.coolant < 1.0F && now % 4L == 0L) {
         // frost creeping out of the four pumps as the coolant comes up
         for (int i = 0; i < 4; i++) {
            Vec3 at = this.local(i < 2 ? -1.9 : 1.9, 0.6 + 2.0 * this.coolant, i % 2 == 0 ? -2.67 : 2.67);
            lv.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y, at.z, 2, 0.15, 0.3, 0.15, 0.01);
         }
      }
      if (this.boilOver) {
         // steam from the pump corners in pulses that quicken as the overload runs
         int period = Math.max(6, 40 - this.overloadTicks / 10);
         if (now % period == 0L) {
            for (int i = 0; i < 4; i++) {
               Vec3 at = this.local(i < 2 ? -1.9 : 1.9, 1.2, i % 2 == 0 ? -2.67 : 2.67);
               lv.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, 0.0, 1.0, 0.0, 0.25);
               lv.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 6, 0.1, 0.2, 0.1, 0.05);
            }
            Vec3 c = this.local(0.0, 1.5, 0.0);
            lv.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.8F);
         }
      }
      if (now - this.burstAt < 600L && now % 3L == 0L) {
         // the burst stack smokes for as long as the lockout lasts
         Vec3 at = this.local(-3.0, 3.3, -4.0);
         lv.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y, at.z, 0, 0.0, 1.0, 0.0, 0.06);
         lv.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 2, 0.2, 0.2, 0.2, 0.01);
      }
      if (this.armedOpen && idle) {
         if (!this.pumpsOn || !this.coilsOn || !powered) {
            this.armedOpen = false;
         } else if (this.coolant >= 1.0F && this.coilCharge >= 1.0F) {
            this.armedOpen = false;
            if (!this.tryOpen(null)) {
               this.tellNear(this.status);
            }
         }
      }
      this.tickRevamp(lv, now);
      boolean tone = this.isReadyToOpen();
      if (tone && !this.wasReadyTone) {
         Vec3 c = this.local(0.0, 1.5, -5.0);
         lv.playSound(null, c.x, c.y, c.z, (SoundEvent)ModSounds.STARTUP_READY.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
      }
      this.wasReadyTone = tone;
      if ((c0 < 1.0F) != (this.coolant < 1.0F) || (c0 > 0.0F) != (this.coolant > 0.0F) || (int)(k0 * 4.0F) != (int)(this.coilCharge * 4.0F) || (int)(c0 * 8.0F) != (int)(this.coolant * 8.0F)) {
         this.sync();
      }
   }

   private static final double[][] STACKS = {{-3, -4}, {3, -4}, {-3, 4}, {3, 4}};
   private static final double[][] VENTS = {{-1.62, -2.665}, {-1.62, 2.665}, {1.62, -2.665}, {1.62, 2.665}};
   private RiftProjectorBlockEntity.State revampPrev = RiftProjectorBlockEntity.State.IDLE;

   /**
    * 2.121: what the opening's beats, the wind-down and an overload do in the world (the motion itself is in the
    * clips). Overload now acts: in its middle stage arcs off the coil stacks hurt whatever stands by them, and in its
    * last stage the rift pulls players, creatures and loose items toward it.
    */
   private void tickRevamp(ServerLevel lv, long now) {
      RiftProjectorBlockEntity.State st = this.state;
      if (st == RiftProjectorBlockEntity.State.CHARGING && !this.lanceMode) {
         int t = this.stateTicks;
         for (int k = 0; k < 4; k++) {
            if (t == (5 + 5 * k) * 4) {
               // lock: the clamps drive home on stack k
               Vec3 at = this.local(STACKS[k][0], 1.2, STACKS[k][1]);
               lv.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 0.55F);
               lv.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.2F, 0.6F);
               lv.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 8, 0.5, 0.1, 0.5, 0.05);
            } else if (t == (28 + 10 * k) * 4) {
               // feed: the charge passes through stack k
               Vec3 at = this.local(STACKS[k][0], 3.2, STACKS[k][1]);
               lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_CHARGE.get(), SoundSource.BLOCKS, 2.5F, 0.7F + 0.1F * k);
            }
         }
         if (t >= 276 && t % 3 == 0) {
            // suspend: the floor's dust and loose grit lift and hang
            Vec3 at = this.local(0.0, 5.2, -4.5);
            lv.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y, at.z, 6, 2.2, 0.6, 2.2, 0.0);
            lv.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.4, at.z, 0, 0.0, 1.0, 0.0, 0.012);
         }
         if (t == 276) {
            Vec3 at = this.local(0.0, 6.5, -4.0);
            lv.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 4.0F, 0.6F);
            lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_IRIS.get(), SoundSource.BLOCKS, 2.0F, 0.6F);
         }
      }
      if (st == RiftProjectorBlockEntity.State.CLOSING && this.revampPrev != RiftProjectorBlockEntity.State.CLOSING || st == RiftProjectorBlockEntity.State.CLOSING && this.stateTicks % 40 == 20) {
         // wind-down: the relief stacks over the pumps vent
         for (double[] v : VENTS) {
            Vec3 at = this.local(v[0], 1.95, v[1]);
            lv.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, 0.0, 1.0, 0.0, 0.3);
            lv.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 8, 0.08, 0.3, 0.08, 0.04);
         }
         Vec3 c = this.local(0.0, 1.5, 0.0);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.6F, 0.6F);
      }
      if (st == RiftProjectorBlockEntity.State.CLOSING) {
         for (int k = 0; k < 4; k++) {
            if (this.stateTicks == (int)((39 + 12 * k) * 1.6F)) {
               Vec3 at = this.local(STACKS[k][0], 3.0, STACKS[k][1]);
               lv.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.35F, 0.7F + 0.05F * k);
            }
         }
      }
      if (now < this.embersUntil && lv.random.nextInt(9) == 0) {
         // cooling metal ticking
         Vec3 c = this.local((lv.random.nextDouble() - 0.5) * 6.0, 2.0 + lv.random.nextDouble() * 4.0, (lv.random.nextDouble() - 0.5) * 8.0);
         lv.playSound(null, c.x, c.y, c.z, SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundSource.BLOCKS, 0.5F, 1.4F + lv.random.nextFloat() * 0.5F);
      }
      this.revampPrev = st;

      float sev = this.overloadSeverity();
      if (sev <= 0.0F) {
         this.cascadeSent = false;
      } else if (sev > 0.85F && !this.cascadeSent) {
         // 2.122 cascade: the overload reaches across to the nearest Destabilizer. The arc shows for two seconds
         // before that machine takes the hit
         this.cascadeSent = true;
         RiftDestabilizerBlockEntity next = RiftDestabilizerBlockEntity.nearest(lv, this.worldPosition, 48.0);
         if (next != null) {
            this.arcAt = now;
            this.arcTo = next.getBlockPos().asLong();
            Vec3 at = this.local(0.0, 6.5, -4.0);
            lv.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 6.0F, 0.7F);
            this.sync();
         }
      }
      if (this.arcAt != Long.MIN_VALUE && now - this.arcAt == 40L && lv.getBlockEntity(BlockPos.of(this.arcTo)) instanceof RiftDestabilizerBlockEntity hit) {
         hit.cascadeHit(lv);
      }
      if (sev > 0.9F) {
         // the lead-in to the meltdown: the last tenth is the most violent thing the machine does
         float fin = (sev - 0.9F) / 0.1F;
         if (now % Math.max(3L, (long)(10.0F - 7.0F * fin)) == 0L) {
            double[] s = STACKS[lv.random.nextInt(4)];
            Vec3 at = this.local(s[0], 1.5 + lv.random.nextDouble() * 5.0, s[1] * lv.random.nextDouble());
            lv.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.5, 0.5, 0.5, 0.0);
            lv.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 6, 0.6, 0.4, 0.6, 0.0);
            lv.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5F + 2.0F * fin, 0.6F + lv.random.nextFloat() * 0.5F);
         }
         if (now % 20L == 0L) {
            Vec3 at = this.local(0.0, 3.0, 0.0);
            lv.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 3.0F + 3.0F * fin, 0.5F);
         }
      }
      if (sev > 0.4F && now % (sev > 0.9F ? 10L : 30L) == 0L) {
         // middle: an arc off one of the stacks; it bites
         double[] s = STACKS[lv.random.nextInt(4)];
         Vec3 at = this.local(s[0], 2.2, s[1]);
         lv.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 40, 1.2, 0.9, 1.2, 0.3);
         lv.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 1.2F, 1.6F);
         for (net.minecraft.world.entity.LivingEntity le : lv.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(2.6))) {
            le.hurt(lv.damageSources().lightningBolt(), 2.0F + 3.0F * sev);
         }
      }
      if (sev > 0.7F) {
         // late: the rift draws everything loose toward it, harder as it nears the end
         Vec3 rift = this.local(0.0, 6.5, -15.0);
         double reach = 20.0;
         double pull = 0.025 + 0.085 * (sev - 0.7F) / 0.3F + (sev > 0.9F ? 0.1 * (sev - 0.9F) / 0.1F : 0.0);
         for (Entity en : lv.getEntities((Entity)null, new net.minecraft.world.phys.AABB(rift, rift).inflate(reach), x -> x instanceof net.minecraft.world.entity.LivingEntity || x instanceof net.minecraft.world.entity.item.ItemEntity)) {
            if (en instanceof Player pl && (pl.isCreative() || pl.isSpectator())) {
               continue;
            }
            Vec3 d = rift.subtract(en.position().add(0.0, en.getBbHeight() * 0.5, 0.0));
            double dist = d.length();
            if (dist > 1.0 && dist < reach) {
               Vec3 add = d.scale(pull * (1.0 - dist / reach) / dist);
               en.setDeltaMovement(en.getDeltaMovement().add(add.x, add.y * 0.6 + 0.01, add.z));
               en.hurtMarked = true;
            }
         }
         if (now % 10L == 0L) {
            lv.sendParticles(ParticleTypes.PORTAL, rift.x, rift.y, rift.z, 30, 5.0, 3.0, 5.0, 1.2);
         }
      }
   }

   private int deadTicks;

   /** 2.148: each core safety is heard as well as seen: a latch thrown (A lower, B higher), or dropped back. */
   private void safetySound(boolean open, float pitch) {
      if (this.level != null) {
         Vec3 at = this.local(0.0, 6.5, 0.0);
         this.level.playSound(null, at.x, at.y, at.z, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.5F, pitch);
         this.level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, pitch);
      }
   }

   /** Breaker shut, formed, and power in the store: what any start-up step needs. */
   private boolean startupLive() {
      return !this.breakerOpen && this.formed && (this.energy.getEnergyStored() > 0 || this.state != RiftProjectorBlockEntity.State.IDLE);
   }

   /** Says why a start-up switch was refused (and makes the refusal sound). */
   private void refuseStartup(String key) {
      this.tellNear(key);
      if (this.level != null) {
         Vec3 at = this.local(0.0, 1.0, 0.0);
         this.level.playSound(null, at.x, at.y, at.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
      }
      this.sync();
   }

   private void setPumps(boolean on) {
      if (on != this.pumpsOn) {
         this.pumpsOn = on;
         if (on && this.level != null) {
            this.lampTestUntil = this.level.getGameTime() + 30L;
         }
         if (this.level != null) {
            Vec3 at = this.local(0.0, 1.0, 0.0);
            if (on) {
               this.level.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_PUMP.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
            } else {
               this.level.playSound(null, at.x, at.y, at.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0F, 0.6F);
            }
         }
         this.sync();
      }
   }

   private float field;
   private int fieldMisses;
   private int brownoutTicks;
   private long ruptureUntil = -4611686018427387904L;
   public static final int FINAL_TICKS = 200;
   private int nextCreak;
   private static final int LAYOUT = 6;
   private int layout;
   @Nullable
   private UUID owner;
   public static final String WRECK_STATUS = "ui.riftwalk.projector.status.meltdown_wreck";
   private long wreckAt;
   private long wreckUntil;
   private boolean wreckApplied;
   private int kineticThisTick;
   private int kineticLastTick;
   private int syncedEnergyK;
   private int syncedKineticFe;
   private float spin;
   private float lastSpinTime = Float.NaN;
   private static final TicketType<ChunkPos> SURVEY_TICKET = TicketType.create("riftwalk_survey", Comparator.comparingLong(ChunkPos::toLong), 300);
   private static final int PENDING_TIMEOUT = 280;
   @Nullable
   private UUID pendingPlayer;
   @Nullable
   private ResourceKey<Level> pendingDim;
   @Nullable
   private Vec3 pendingTarget;
   private int pendingTicks;
   private boolean linkTrip;
   public static final double BEAM_Y = 6.5;
   public long lanceShotAt = -4611686018427387904L;
   private boolean lanceMode;
   @Nullable
   private UUID lanceShooter;
   @Nullable
   private UUID lanceTarget;
   @Nullable
   private UUID lanceEntranceTear;
   private float lanceDamage;
   private int lanceCost;
   @Nullable
   private BlockPos lancePanel;
   private String lanceTargetName = "";
   private static final int LANCE_ENTRANCE_LEAD = 80;
   public static final int PLASMA_IGNITES = 80;
   private int[] ports = new int[0];
   private long estopUntil = -4611686018427387904L;
   private boolean breakerOpen;
   public final ContainerData data = new ContainerData() {
      public int get(int var1) {
         return switch (var1) {
            case 0 -> Math.min(32767, RiftProjectorBlockEntity.this.energy.getEnergyStored() / 1000);
            case 1 -> Math.min(32767, RiftProjectorBlockEntity.this.energy.getMaxEnergyStored() / 1000);
            case 2 -> Math.min(32767, RiftProjectorBlockEntity.this.openCost / 1000);
            default -> 0;
         };
      }

      public void set(int var1, int var2) {
      }

      public int getCount() {
         return 3;
      }
   };

   public RiftProjectorBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_PROJECTOR.get(), var1, var2);
   }

   public EnergyStorage getEnergy() {
      return this.energy;
   }

   public ItemStackHandler getFuel() {
      return this.fuel;
   }

   public RiftProjectorBlockEntity.State getState() {
      return this.state;
   }

   public int getStateTicks() {
      return this.stateTicks;
   }

   public boolean isFormed() {
      return this.formed;
   }

   public RiftProjectorBlockEntity.RedstoneMode getRedstoneMode() {
      return this.redstoneMode;
   }

   @Nullable
   public Vec3 getEntranceCenter() {
      return this.entranceCenter;
   }

   @Nullable
   public Vec3 getTarget() {
      return this.target;
   }

   @Nullable
   public ResourceKey<Level> getTargetDim() {
      return this.targetDim;
   }

   public boolean hasSurvey() {
      return this.surveyed && this.landGrid.length == 81;
   }

   public byte[] getLandGrid() {
      return this.landGrid;
   }

   public byte[] getLandColumn() {
      return this.landColumn;
   }

   public int getLandFlags() {
      return this.landFlags;
   }

   public int getLandShift() {
      return this.landShift;
   }

   public int getLandFall() {
      return this.landFall;
   }

   public String landVerdictKey() {
      if (!this.hasSurvey()) {
         return "survey.riftwalk.none";
      } else if ((this.landFlags & 1) != 0) {
         return "survey.riftwalk.void";
      } else if ((this.landFlags & 4) != 0) {
         return "survey.riftwalk.lava_at";
      } else if ((this.landFlags & 2) != 0) {
         return "survey.riftwalk.lava_near";
      } else if ((this.landFlags & 8) != 0) {
         return "survey.riftwalk.fall";
      } else if ((this.landFlags & 16) != 0) {
         return "survey.riftwalk.water";
      } else {
         return (this.landFlags & 32) != 0 ? "survey.riftwalk.shifted" : "survey.riftwalk.safe";
      }
   }

   public boolean landIsDangerous() {
      return (this.landFlags & 15) != 0;
   }

   private static int kind(ServerLevel var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      FluidState var3 = var2.getFluidState();
      if (var3.is(FluidTags.LAVA) || var2.is(Blocks.MAGMA_BLOCK) || var2.is(BlockTags.FIRE) || var2.is(BlockTags.CAMPFIRES)) {
         return 2;
      } else if (var3.is(FluidTags.WATER)) {
         return 3;
      } else {
         return var2.getCollisionShape(var0, var1).isEmpty() ? 0 : 1;
      }
   }

   private void surveyLanding(ServerLevel var1, Vec3 var2, Vec3 var3) {
      this.landFlags = 0;
      this.landShift = 0;
      this.landFall = 0;
      BlockPos var4 = BlockPos.containing(var2);
      if (!var1.getBlockState(var4).getCollisionShape(var1, var4).isEmpty()) {
         this.landFlags |= 32;
         this.landShift = Math.max(0, (int)Math.round(var3.y - var2.y));
      }

      int var5 = var1.getMinBuildHeight();
      BlockPos var6 = BlockPos.containing(var3);
      byte[] var7 = new byte[81];
      int var8 = 4;

      for (int var9 = -var8; var9 <= var8; var9++) {
         for (int var10 = -var8; var10 <= var8; var10++) {
            BlockPos var11 = var6.offset(var9, 0, var10);
            int var13 = kind(var1, var11);
            int var14 = kind(var1, var11.above());
            byte var12;
            if (var13 == 2 || var14 == 2 || kind(var1, var11.below()) == 2) {
               var12 = 2;
            } else if (var13 == 1 || var14 == 1) {
               var12 = 1;
            } else if (var13 == 3) {
               var12 = 3;
            } else {
               var12 = 5;
               int var15 = 0;

               for (int var16 = var11.getY() - 1; var16 >= var5; var16--) {
                  int var17 = kind(var1, new BlockPos(var11.getX(), var16, var11.getZ()));
                  if (var17 != 0) {
                     var12 = (byte)(var17 == 2 ? 2 : (var17 == 3 ? (var15 > 3 ? 4 : 3) : (var15 > 3 ? 4 : 0)));
                     break;
                  }

                  var15++;
               }

               if (var9 == 0 && var10 == 0) {
                  this.landFall = var15;
               }
            }

            var7[(var10 + var8) * 9 + var9 + var8] = (byte)var12;
            int var20 = Math.max(Math.abs(var9), Math.abs(var10));
            if (var12 == 2) {
               this.landFlags |= var20 == 0 ? 4 : (var20 <= 2 ? 2 : 0);
            }

            if (var20 == 0) {
               if (var12 == 5) {
                  this.landFlags |= 1;
               }

               if (var12 == 4) {
                  this.landFlags |= 8;
               }

               if (var12 == 3) {
                  this.landFlags |= 16;
               }
            }
         }
      }

      byte[] var18 = new byte[16];

      for (int var19 = 0; var19 < 16; var19++) {
         var18[var19] = (byte)kind(var1, var6.above(var19 - 8));
      }

      this.landGrid = var7;
      this.landColumn = var18;
      this.surveyed = true;
   }

   public int getOpenCost() {
      return this.openCost;
   }

   public boolean isOverloadTarget() {
      return this.overloadTarget;
   }

   public boolean isOverloading() {
      return (this.overloadTarget || this.cascade || this.boilOver)
         && (this.state == RiftProjectorBlockEntity.State.OPEN || this.state == RiftProjectorBlockEntity.State.FIRING);
   }

   public boolean isCascade() {
      return this.cascade;
   }

   public float getCascadeOrigin() {
      return this.cascadeOrigin;
   }

   public boolean isTripped() {
      return this.tripped;
   }

   private void beginCascade(ServerLevel var1) {
      boolean var2 = this.overloadTarget && this.state == RiftProjectorBlockEntity.State.OPEN;
      this.cascade = true;
      this.cascadeArm = -1;
      if (!var2) {
         this.overloadTicks = 0;
      }

      this.cascadeOrigin = 4.5F + var1.random.nextFloat() * 12.0F;
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      var1.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)ModSounds.PROJECTOR_ZAP.get(), SoundSource.BLOCKS, 1.8F, 0.8F);
      var1.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)ModSounds.PROJECTOR_SURGE.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var3.x, var3.y, var3.z, 60, 1.5, 0.8, 3.0, 0.4);
      this.sync();
   }

   public void debugCascade(ServerPlayer var1, boolean var2) {
      if (this.level instanceof ServerLevel var3) {
         if (this.cascade) {
            int var6 = overloadLimitTicks();
            if (var2 && var6 > 0) {
               this.overloadTicks = Math.max(this.overloadTicks, var6 - 200);
               var1.displayClientMessage(Component.literal("[debug] Cascade: last ten seconds").withStyle(ChatFormatting.LIGHT_PURPLE), true);
               this.sync();
            } else {
               int var5 = var6 > 0 ? (var6 - this.overloadTicks) / 20 : -1;
               var1.displayClientMessage(
                  Component.literal("[debug] Cascade running, " + var5 + " s left. Pull the breaker, or sneak-use to skip ahead.")
                     .withStyle(ChatFormatting.LIGHT_PURPLE),
                  true
               );
            }
         } else if (this.state == RiftProjectorBlockEntity.State.OPEN) {
            this.beginCascade(var3);
            if (var2 && overloadLimitTicks() > 0) {
               this.overloadTicks = overloadLimitTicks() - 200;
            }

            var1.displayClientMessage(Component.literal("[debug] Cascade started").withStyle(ChatFormatting.LIGHT_PURPLE), true);
         } else {
            this.forceCascade = true;
            if (this.state == RiftProjectorBlockEntity.State.CHARGING) {
               this.cascadeArm = Math.max(2, this.chargeTicks() - this.stateTicks + 40 + 100);
            } else if (this.state == RiftProjectorBlockEntity.State.FIRING) {
               this.cascadeArm = Math.max(2, 40 - this.stateTicks + 100);
            }

            var1.displayClientMessage(
               Component.literal("[debug] The next startup will cascade five seconds after the rift opens").withStyle(ChatFormatting.LIGHT_PURPLE), true
            );
         }
      }
   }

   private void tripCascade(ServerLevel var1) {
      this.cascade = false;
      this.cascadeArm = -1;
      this.tripped = true;
      this.overloadTicks = 0;
      this.pushInstability(var1, 0.0F);

      for (int var2 = 0; var2 < 6; var2++) {
         Vec3 var3 = this.local((var1.random.nextDouble() - 0.5) * 3.0, 4.3 + var1.random.nextDouble() * 2.5, (var1.random.nextDouble() - 0.5) * 9.0);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var3.x, var3.y, var3.z, 25, 0.3, 0.3, 0.3, 0.3);
      }

      Vec3 var4 = this.local(0.0, 6.5, 0.0);
      var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
      this.status = "ui.riftwalk.projector.status.cascade_contained";
      this.shutDown();
   }

   private void tickCascade(ServerLevel var1) {
      if (this.overloadTicks >= this.nextZap || this.nextZap - this.overloadTicks > 120) {
         Vec3 var2 = this.local((var1.random.nextDouble() - 0.5) * 7.0, 1.0 + var1.random.nextDouble() * 6.0, (var1.random.nextDouble() - 0.5) * 11.0);
         var1.playSound(
            null,
            var2.x,
            var2.y,
            var2.z,
            (SoundEvent)ModSounds.PROJECTOR_ZAP.get(),
            SoundSource.BLOCKS,
            0.7F + 0.5F * this.overloadSeverity(),
            0.9F + var1.random.nextFloat() * 0.4F
         );
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var2.x, var2.y, var2.z, 18, 0.25, 0.25, 0.25, 0.35);
         this.nextZap = this.overloadTicks + 30 + var1.random.nextInt(50) - (int)(20.0F * this.overloadSeverity());
      }

      if (this.overloadTicks % 4 == 0) {
         Vec3 var3 = this.local(2.0, 1.6, -6.0);
         var1.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.1F), 1.2F), var3.x, var3.y, var3.z, 3, 0.3, 0.3, 0.2, 0.0);
      }
   }

   public int getOverloadTicks() {
      return this.overloadTicks;
   }

   public static int overloadLimitTicks() {
      return (Integer)RiftConfig.get(RiftConfig.PROJECTOR_OVERLOAD_SECONDS) * 20;
   }

   public float overloadSeverity() {
      if (!this.isOverloading()) {
         return 0.0F;
      }

      int var1 = overloadLimitTicks();
      return var1 <= 0 ? 0.3F : Mth.clamp((float)this.overloadTicks / var1, 0.0F, 1.0F);
   }

   public String getStatus() {
      return this.status;
   }

   public Direction getFacing() {
      return (Direction)this.getBlockState().getValue(RiftProjectorBlock.FACING);
   }

   public static int fuelValue(ItemStack var0) {
      if (var0.isEmpty()) {
         return 0;
      }

      Item var1 = var0.getItem();
      ResourceLocation var2 = BuiltInRegistries.ITEM.getKey(var1);
      int var3;
      if (var2.toString().equals("irons_spellbooks:arcane_essence")) {
         var3 = 10000;
      } else if (var1 == Items.ENDER_EYE) {
         var3 = 5000;
      } else if (var1 == Items.ENDER_PEARL) {
         var3 = 3000;
      } else if (var1 == Items.ECHO_SHARD) {
         var3 = 25000;
      } else {
         if (var1 != Items.NETHER_STAR) {
            return 0;
         }

         var3 = 500000;
      }

      return (int)Math.round(var3 * (Double)RiftConfig.get(RiftConfig.PROJECTOR_FUEL_MULTIPLIER));
   }

   public int getComparatorSignal() {
      if (this.isOverloading()) {
         return 15;
      }

      return switch (this.state) {
         case IDLE -> 0;
         case CHARGING -> 5;
         case FIRING -> 10;
         case OPEN -> 12;
         case CLOSING -> 3;
      };
   }

   /** 0.3.7.9: where the Generator's model stands, for the blocks that make all of it solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      // 0.3.7.16: a wrecked Generator is drawn as its wreck, and its deck has fallen: no body of the whole machine over it
      return this.formed && !this.isWrecked() ? new ModelBody.Spec(this.worldPosition, ModelBody.variant("rift_generator"), Math.round(180.0F - this.getFacing().toYRot())) : null;
   }

   @Override
   public void onLoad() {
      super.onLoad();
      ModelBody.track(this, this::bodySpec);
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftProjectorBlockEntity var3) {
      ModelBody.ensure(var3, var3.bodySpec(), null);
      var3.reportHeat(var0);
      var3.tickServer((ServerLevel)var0);
      var3.tickStartup((ServerLevel)var0);
      var3.tickCore((ServerLevel)var0);
      CreateHook.links((ServerLevel)var0, var3, "generator");
      if (var3.formed && var0.getGameTime() % 10L == 3L) {
         var3.syncConsoles();
      }
   }

   private void reportHeat(Level var1) {
      if (this.isActive() || this.state == RiftProjectorBlockEntity.State.CLOSING) {
         double var2 = 0.4 + (this.isOverloading() ? 0.8 : 0.0);
         HeatSources.report(
            var1,
            this.worldPosition.asLong(),
            this.worldPosition.getX() + 0.5,
            this.worldPosition.getZ() + 0.5,
            this.worldPosition.getY(),
            this.worldPosition.getY() + 8,
            12.0,
            var2
         );
      }
   }

   public static void clientTick(Level var0, BlockPos var1, BlockState var2, RiftProjectorBlockEntity var3) {
      var3.reportHeat(var0);
      if (var3.bubbleUntil != Long.MIN_VALUE && var0.getGameTime() < var3.bubbleUntil) {
         BubbleZones.report(var1.asLong(), var3.local(0.0, 6.5, 0.0), var3.bubbleAt, var3.bubbleUntil, var0.getGameTime());
      }
      var3.stateTicks++;
      if (var3.isActive() && var3.entranceCenter != null) {
         Glows.want("rift:" + var1.asLong(), new Glow(var3.entranceCenter.x, var3.entranceCenter.y, var3.entranceCenter.z, 9.0F, 0.5F, 0.85F, 1.0F, 1.3F));
      }

      if (var3.formed && var0.getGameTime() % 20L == 0L) {
         MapMarkers.report(new Marker("machine:" + var1.asLong(), Kind.MACHINE, var0.dimension(), var1.getX(), var1.getY(), var1.getZ(), "Rift Machine"));
         if (var3.isActive() && var3.target != null && var3.targetDim != null) {
            MapMarkers.report(
               new Marker(
                  "exit:" + var1.asLong(),
                  Kind.RIFT_EXIT,
                  var3.targetDim,
                  Mth.floor(var3.target.x),
                  Mth.floor(var3.target.y),
                  Mth.floor(var3.target.z),
                  "Rift Exit"
               )
            );
         }
      }

      if (var3.breakerSeen != null && var3.breakerOpen && !var3.breakerSeen) {
         boolean var4 = var3.state != RiftProjectorBlockEntity.State.IDLE || var0.getGameTime() - var3.lastRunning < 52L;
         var3.breakerPulledAt = var4 ? var0.getGameTime() : -4611686018427387904L;
         if (var4) {
            Vec3 var5 = var3.local(0.0, 6.5, -0.15);
            var0.playLocalSound(var5.x, var5.y, var5.z, (SoundEvent)ModSounds.PROJECTOR_PLASMA_CHOKE.get(), SoundSource.BLOCKS, 1.2F, 1.0F, false);
         }
      }

      var3.breakerSeen = var3.breakerOpen;
      if (var3.prevStateSeen != null
         && var3.prevStateSeen != RiftProjectorBlockEntity.State.IDLE
         && var3.state == RiftProjectorBlockEntity.State.IDLE
         && !var3.breakerOpen
         && !var3.status.contains("meltdown")) {
         Vec3 var13 = var3.local(0.0, 6.5, -0.15);
         var0.playLocalSound(var13.x, var13.y, var13.z, (SoundEvent)ModSounds.PROJECTOR_PLASMA_COLLAPSE.get(), SoundSource.BLOCKS, 1.2F, 1.0F, false);
      }

      var3.prevStateSeen = var3.state;
      if (var3.state != RiftProjectorBlockEntity.State.IDLE) {
         var3.lastRunning = var0.getGameTime();
      }

      if (var3.isOverloading()) {
         var3.overloadTicks++;
      }

      if (var3.isBrownout()) {
         var3.brownoutTicks++;
      }

      if (var3.formed || var3.state != RiftProjectorBlockEntity.State.IDLE) {
         ClientHooks.projectorHum(var3);
      }

      if (var3.isWrecked()) {
         ClientHooks.projectorWreck(var3);
      }

      if (var3.state == RiftProjectorBlockEntity.State.OPEN
         || var3.state == RiftProjectorBlockEntity.State.FIRING
         || var3.state == RiftProjectorBlockEntity.State.CHARGING && var3.stateTicks > 100) {
         boolean var14 = var3.isOverloading();
         int var16 = var3.state == RiftProjectorBlockEntity.State.FIRING
            ? 3
            : (var3.state == RiftProjectorBlockEntity.State.OPEN ? 1 + var0.random.nextInt(2) : (var0.random.nextInt(3) == 0 ? 1 : 0));

         for (int var6 = 0; var6 < var16; var6++) {
            double var7 = var0.random.nextDouble() * Math.PI * 2.0;
            double var9 = -1.25 + var0.random.nextDouble() * 2.2;
            Vec3 var11 = var3.local(Math.cos(var7) * 0.9, 6.5 + Math.sin(var7) * 0.9, var9);
            Vec3 var12 = var3.local(Math.cos(var7) * 0.22, 0.06 + Math.sin(var7) * 0.22, -0.12).subtract(var3.local(0.0, 0.0, 0.0));
            var0.addParticle(
               var14 ? new SparkParticleOptions(1.0F, 0.3F, 0.2F) : new SparkParticleOptions(0.25F, 0.6F, 1.0F),
               var11.x,
               var11.y,
               var11.z,
               var12.x,
               var12.y,
               var12.z
            );
         }

         if (var0.random.nextInt(var3.state == RiftProjectorBlockEntity.State.FIRING ? 2 : 6) == 0) {
            double var17 = var0.random.nextDouble() * Math.PI * 2.0;
            Vec3 var8 = var3.local(Math.cos(var17) * 0.95, 6.5 + Math.sin(var17) * 0.95, -1.25 + var0.random.nextDouble() * 2.2);
            var0.addParticle(ParticleHelper.ELECTRICITY, var8.x, var8.y, var8.z, 0.0, 0.0, 0.0);
         }
      }

      if ((var3.state == RiftProjectorBlockEntity.State.OPEN || var3.state == RiftProjectorBlockEntity.State.FIRING)
         && var0.random.nextInt(var3.state == RiftProjectorBlockEntity.State.FIRING ? 1 : 3) == 0) {
         double var15 = var0.random.nextDouble() * Math.PI * 2.0;
         double var18 = -2.6 + var0.random.nextDouble() * 4.9;
         double var19 = var0.random.nextFloat() < 0.3F ? 0.42 : 0.98;
         Vec3 var10 = var3.local(Math.cos(var15) * var19, 6.5 + Math.sin(var15) * var19, var18);
         Vec3 var20 = var3.local(Math.cos(var15) * 0.06, Math.sin(var15) * 0.06, 0.0).subtract(var3.local(0.0, 0.0, 0.0));
         var0.addParticle(ParticleTypes.ELECTRIC_SPARK, var10.x, var10.y, var10.z, var20.x, var20.y + 0.02, var20.z);
      }
   }

   private void tickServer(ServerLevel var1) {
      this.tickPending(var1);
      this.kineticLastTick = this.kineticThisTick;
      this.kineticThisTick = 0;
      if (var1.getGameTime() % 40L == 0L && (this.syncedEnergyK != this.getEnergyK() || this.syncedKineticFe != this.kineticLastTick)) {
         this.syncedEnergyK = this.getEnergyK();
         this.syncedKineticFe = this.kineticLastTick;
         this.sync();
      }

      if (var1.getGameTime() % 20L == 0L) {
         this.refreshFormed(var1);
         this.refreshSignalPorts();
         this.refreshBreakers();
         this.refreshField(var1);
         this.refreshLights(var1);
         if (var1.getGameTime() % 100L == 0L) {
            this.scanPorts();
         }
      }

      this.burnFuel();
      if (this.status.equals("ui.riftwalk.projector.status.ruptured") && !this.isRuptured()) {
         this.status = "";
         this.sync();
      }

      if (this.status.equals("ui.riftwalk.projector.status.estop") && !this.isEstopped()) {
         this.status = "";
         this.sync();
      }

      this.stateTicks++;
      switch (this.state) {
         case IDLE:
         default:
            break;
         case CHARGING:
            if (this.cascadeArm > 1) {
               this.cascadeArm--;
            }

            if (this.payOperatingDraw()) {
               this.chargingEffects(var1);
               if (this.lanceMode) {
                  this.lanceCharging(var1);
               }

               if (this.stateTicks >= this.chargeTicks()) {
                  this.setState(RiftProjectorBlockEntity.State.FIRING);
               }
            }
            break;
         case FIRING:
            if (this.cascadeArm > 1) {
               this.cascadeArm--;
            }

            if (this.stateTicks <= 1 || this.payOperatingDraw()) {
               if (this.lanceMode) {
                  if (this.stateTicks == 9) {
                     this.lanceShot(var1);
                  }

                  if (this.stateTicks >= 40) {
                     this.setState(RiftProjectorBlockEntity.State.CLOSING);
                  }
               } else {
                  // 2.156: the beam leaves the lens when FIRING begins and takes BEAM_LEAD ticks to reach the rift point
                  // (the renderer draws it growing). The rift is torn open when it gets there, not before
                  if (this.stateTicks == BEAM_LEAD + 1 && !this.openRifts(var1)) {
                     this.energy.receiveEnergy(this.openCost, false);
                     this.setState(RiftProjectorBlockEntity.State.IDLE);
                     return;
                  }

                  if (this.stateTicks >= 40) {
                     this.setState(RiftProjectorBlockEntity.State.OPEN);
                  }
               }
            }
            break;
         case OPEN:
            int var2 = (Integer)RiftConfig.get(RiftConfig.PROJECTOR_UPKEEP) + (Integer)RiftConfig.get(RiftConfig.PROJECTOR_OPERATING_DRAW);
            boolean var3 = var2 > 0 && this.drain(var2) < var2 && !this.cascade;
            if (var3) {
               this.tickBrownout(var1);
               if (this.state != RiftProjectorBlockEntity.State.OPEN) {
                  break;
               }
            } else if (this.brownoutTicks > 0) {
               this.endBrownout(var1);
            }

            if (!var3 && this.stateTicks % 40 == 0) {
               this.ensureEntrance(var1);
               ServerLevel var4 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
               if (var4 != null && this.exitId != null && var4.getEntity(this.exitId) instanceof StableRiftEntity var5) {
                  var5.setPartnerArrival(this.gangwayArrival());
               }
            }

            if (this.cascadeArm > 0 && --this.cascadeArm == 0) {
               this.beginCascade(var1);
            }

            if ((this.overloadTarget || this.cascade) && this.state == RiftProjectorBlockEntity.State.OPEN) {
               this.tickOverload(var1);
            }

            if (this.cascade && this.state == RiftProjectorBlockEntity.State.OPEN) {
               this.tickCascade(var1);
            }
            break;
         case CLOSING:
            if (this.stateTicks == 1) {
               this.closeRifts(var1);
               var1.playSound(null, this.getBlockPos(), (SoundEvent)ModSounds.PROJECTOR_SPINDOWN.get(), SoundSource.BLOCKS, 1.1F, 1.0F);
            }

            if (this.stateTicks >= CLOSE_TICKS) {
               this.entranceCenter = null;
               this.setState(RiftProjectorBlockEntity.State.IDLE);
            }
      }
   }

   public float getField() {
      return this.field;
   }

   public static boolean needsField() {
      return (Boolean)RiftConfig.get(RiftConfig.PROJECTOR_NEEDS_FIELD);
   }

   public boolean hasField() {
      return !needsField() || this.field >= 0.999F;
   }

   public Vec3 fieldCentre() {
      return this.local(0.0, 4.0, -4.75);
   }

   public static float fieldRadius() {
      double var0 = 11.25;
      double var2 = 4.5;
      return Math.max(((Integer)RiftConfig.get(RiftConfig.DESTABILIZER_RADIUS)).intValue(), (float)Math.sqrt(var0 * var0 + var2 * var2) + 2.0F);
   }

   private void refreshField(ServerLevel var1) {
      float var2 = this.formed ? RiftDestabilizerBlockEntity.fieldFor(var1, this.getBlockPos(), this.fieldCentre(), fieldRadius()) : 0.0F;
      boolean var3 = this.hasField();
      boolean var4 = Math.abs(var2 - this.field) > 0.02F || var2 >= 0.999F != this.field >= 0.999F || var2 <= 0.0F != this.field <= 0.0F;
      this.field = var2;
      if (this.status.equals("ui.riftwalk.projector.status.no_field") && this.hasField()) {
         this.status = "";
         var4 = true;
      }

      if (var4 || var3 != this.hasField()) {
         this.sync();
      }

      if (needsField() && !(this.field >= 0.5F)) {
         if (++this.fieldMisses >= 3 && this.isActive() && !this.cascade) {
            this.status = "ui.riftwalk.projector.status.field_lost";
            this.shutDown();
            this.sync();
         }
      } else {
         this.fieldMisses = 0;
      }
   }

   public static int brownoutLimitTicks() {
      return (Integer)RiftConfig.get(RiftConfig.PROJECTOR_BROWNOUT_SECONDS) * 20;
   }

   public boolean isBrownout() {
      return this.brownoutTicks > 0 && this.state == RiftProjectorBlockEntity.State.OPEN;
   }

   public int getBrownoutTicks() {
      return this.brownoutTicks;
   }

   public float brownoutSeverity() {
      if (!this.isBrownout()) {
         return 0.0F;
      }

      int var1 = brownoutLimitTicks();
      return var1 <= 0 ? 1.0F : Mth.clamp((float)this.brownoutTicks / var1, 0.0F, 1.0F);
   }

   public boolean isRuptured() {
      return this.level != null && this.level.getGameTime() < this.ruptureUntil;
   }

   public long getRuptureUntil() {
      return this.ruptureUntil;
   }

   private void tickBrownout(ServerLevel var1) {
      int var2 = brownoutLimitTicks();
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      if (this.brownoutTicks == 0) {
         this.status = "ui.riftwalk.projector.status.power_loss";
         var1.playSound(null, this.getBlockPos(), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2.5F, 0.6F);
      }

      this.brownoutTicks++;
      if (this.brownoutTicks >= var2) {
         this.brownoutTicks = 0;
         if (this.entranceCenter != null && var1.random.nextDouble() < (Double)RiftConfig.get(RiftConfig.PROJECTOR_RUPTURE_CHANCE)) {
            this.rupture(var1);
         } else {
            this.status = "ui.riftwalk.projector.status.power_lost";
            this.shutDown();
            this.refreshLights(var1);
            this.sync();
         }
      } else {
         if (this.brownoutTicks % 10 == 1) {
            var1.playSound(null, this.getBlockPos().above(4), (SoundEvent)ModSounds.PROJECTOR_ALARM.get(), SoundSource.BLOCKS, 0.8F, 1.25F);
            this.refreshLights(var1);
         }

         if (this.brownoutTicks % 20 == 1) {
            this.pushInstability(var1, 0.5F + 0.5F * this.brownoutSeverity());
            this.sync();
         }

         for (int var4 = 0; var4 < 3; var4++) {
            Vec3 var5 = this.local((var1.random.nextDouble() - 0.5) * 3.0, 4.1 + var1.random.nextDouble() * 3.0, (var1.random.nextDouble() - 0.5) * 10.0);
            var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var5.x, var5.y, var5.z, 1, 0.1, 0.1, 0.1, 0.05);
         }
      }
   }

   private void endBrownout(ServerLevel var1) {
      this.brownoutTicks = 0;
      if (this.status.equals("ui.riftwalk.projector.status.power_loss")) {
         this.status = "";
      }

      this.pushInstability(var1, 0.0F);
      var1.playSound(null, this.getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.9F);
      this.refreshLights(var1);
      this.sync();
   }

   private void rupture(ServerLevel var1) {
      Vec3 var2 = this.entranceCenter;
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      this.closeRifts(var1);
      this.entranceCenter = null;
      this.setEnergyStored(0);
      this.cascade = false;
      this.cascadeArm = -1;
      if (var2 != null) {
         float var4 = ((Double)RiftConfig.get(RiftConfig.PROJECTOR_OVERLOAD_EXPLOSION)).floatValue();
         if (var4 > 0.0F) {
            var1.explode(
               null,
               null,
               null,
               var2.x,
               var2.y,
               var2.z,
               var4 * 1.5F,
               false,
               ExplosionInteraction.NONE,
               ParticleTypes.EXPLOSION,
               ParticleTypes.EXPLOSION_EMITTER,
               ModSounds.PROJECTOR_MELTDOWN
            );
         } else {
            var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)ModSounds.PROJECTOR_MELTDOWN.get(), SoundSource.BLOCKS, 4.0F, 0.7F);
         }

         var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 6.0F, 0.5F);
         var1.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var2.x, var2.y, var2.z, 4, 1.5, 3.0, 1.5, 0.0);
         var1.sendParticles(ParticleTypes.FLASH, var2.x, var2.y, var2.z, 3, 1.0, 3.0, 1.0, 0.0);
         var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var2.x, var2.y, var2.z, 400, 2.0, 6.0, 2.0, 1.2);
         MagicManager.spawnParticles(var1, new ShockwaveParticleOptions(CYAN, -12.0F, true), var2.x, var2.y, var2.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 80, var2, 64.0F));
         long var5 = ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_RUPTURE_SECONDS)).intValue() * 20L;
         Vec3 var7 = var2.add(0.0, 13.0F - RiftEntity.halfHeight(true), 0.0);
         var1.addFreshEntity(RiftRuptureEntity.create(var1, var7, this.getFacing().toYRot(), var5));
         this.ruptureUntil = var1.getGameTime() + var5;
      }

      var1.sendParticles(ParticleTypes.LARGE_SMOKE, var3.x, var3.y + 2.0, var3.z, 40, 2.0, 2.0, 2.0, 0.05);
      this.status = "ui.riftwalk.projector.status.ruptured";
      this.setState(RiftProjectorBlockEntity.State.IDLE);
      this.refreshLights(var1);
      this.sync();
   }

   public boolean debugPowerLoss(ServerPlayer var1, boolean var2) {
      if (this.level instanceof ServerLevel var3 && this.state == RiftProjectorBlockEntity.State.OPEN && !this.cascade) {
         this.setEnergyStored(0);
         if (var2) {
            this.brownoutTicks = 0;
            this.rupture(var3);
         }

         return true;
      } else {
         return false;
      }
   }

   private void tickOverload(ServerLevel var1) {
      this.overloadTicks++;
      int var2 = overloadLimitTicks();
      float var3 = this.overloadSeverity();
      BlockPos var4 = this.getBlockPos();
      Vec3 var5 = this.local(0.0, 6.5, 0.0);
      int var6 = var2 > 0 ? (var2 - this.overloadTicks) / 20 : 999;
      int var7 = var6 <= 10 ? 20 : 40;
      if (this.overloadTicks % var7 == 1) {
         var1.playSound(null, var4.above(4), (SoundEvent)ModSounds.PROJECTOR_ALARM.get(), SoundSource.BLOCKS, 0.55F, var6 <= 10 ? 1.12F : 1.0F);
      }

      if (this.overloadTicks % 20 == 1) {
         this.pushInstability(var1, 0.35F + 0.65F * var3);
         if (var2 > 0) {
            var6 = Math.max(0, var6);
            MutableComponent var8 = Component.translatable(
                  this.cascade ? "ui.riftwalk.projector.cascade_alert" : "ui.riftwalk.projector.overload_alert", new Object[]{var6}
               )
               .withStyle(var6 > 10 && !this.cascade ? ChatFormatting.GOLD : ChatFormatting.RED);

            for (ServerPlayer var10 : var1.players()) {
               if (var10.distanceToSqr(var5) < 1024.0) {
                  TimeBubble.bar(var10, var8);
               }
            }
         }

         this.sync();
      }

      for (int var17 = 0; var17 < 1 + (int)(var3 * 6.0F); var17++) {
         Vec3 var19 = this.local((var1.random.nextDouble() - 0.5) * 3.0, 4.1 + var1.random.nextDouble() * 3.0, (var1.random.nextDouble() - 0.5) * 10.0);
         double var21 = var19.x;
         double var12 = var19.y;
         double var14 = var19.z;
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var21, var12, var14, 1, 0.1, 0.1, 0.1, 0.05);
      }

      int var18 = var2 - this.overloadTicks;
      if (var2 > 0 && var18 <= 200) {
         float var20 = 1.0F - var18 / 200.0F;
         if (this.overloadTicks >= this.nextCreak || this.nextCreak - this.overloadTicks > 60) {
            Vec3 var22 = this.local((var1.random.nextDouble() - 0.5) * 8.0, 1.0 + var1.random.nextDouble() * 5.0, (var1.random.nextDouble() - 0.5) * 12.0);
            var1.playSound(
               null,
               var22.x,
               var22.y,
               var22.z,
               (SoundEvent)ModSounds.PROJECTOR_CREAK.get(),
               SoundSource.BLOCKS,
               0.9F + 0.8F * var20,
               0.85F + var1.random.nextFloat() * 0.2F
            );
            this.nextCreak = this.overloadTicks + 46 - (int)(22.0F * var20) + var1.random.nextInt(18);
         }

         if (var1.random.nextFloat() < 0.4F + 0.6F * var20) {
            Vec3 var23 = this.local((var1.random.nextDouble() - 0.5) * 8.5, 2.95, (var1.random.nextDouble() - 0.5) * 12.5);
            var1.sendParticles(
               new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.IRON_BLOCK.defaultBlockState()),
               var23.x,
               var23.y,
               var23.z,
               1 + (int)(var20 * 2.0F),
               0.3,
               0.0,
               0.3,
               0.0
            );
         }
      }

      if (var2 > 0 && this.overloadTicks >= var2) {
         this.meltdown(var1);
      }
   }

   private void pushInstability(ServerLevel var1, float var2) {
      if (this.entranceId != null && var1.getEntity(this.entranceId) instanceof StableRiftEntity var3) {
         var3.setInstability(var2);
      }

      ServerLevel var6 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var6 != null && this.exitId != null && var6.getEntity(this.exitId) instanceof StableRiftEntity var7) {
         var7.setInstability(var2);
      }
   }

   private void meltdown(ServerLevel var1) {
      BlockPos var2 = this.getBlockPos();
      Direction var3 = this.getFacing();
      Vec3 var4 = this.local(0.0, 6.5, 0.0);
      this.closeRifts(var1);
      this.entranceCenter = null;
      this.overloadTicks = 0;
      this.setEnergyStored(0);
      float var5 = ((Double)RiftConfig.get(RiftConfig.PROJECTOR_OVERLOAD_EXPLOSION)).floatValue();
      if (var5 > 0.0F) {
         var1.explode(
            null,
            null,
            null,
            var4.x,
            var4.y,
            var4.z,
            var5,
            false,
            ExplosionInteraction.NONE,
            ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION_EMITTER,
            ModSounds.PROJECTOR_MELTDOWN
         );
      } else {
         var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_MELTDOWN.get(), SoundSource.BLOCKS, 4.0F, 0.7F);
      }

      var1.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var4.x, var4.y + 1.0, var4.z, 2, 1.0, 1.0, 1.0, 0.0);
      var1.sendParticles(
         new BlockParticleOption(ParticleTypes.BLOCK, Blocks.IRON_BLOCK.defaultBlockState()), var4.x, var4.y + 1.0, var4.z, 120, 2.5, 2.0, 2.5, 0.4
      );
      var1.sendParticles(ParticleTypes.LARGE_SMOKE, var4.x, var4.y + 2.0, var4.z, 60, 2.0, 2.0, 2.0, 0.05);
      boolean var6 = this.cascade;
      this.cascade = false;
      this.cascadeArm = -1;
      boolean var7 = false;
      if (var6 || var1.random.nextDouble() < (Double)RiftConfig.get(RiftConfig.PROJECTOR_COIL_BREAK_CHANCE)) {
         int var8 = (Integer)RiftConfig.get(RiftConfig.PROJECTOR_REBUILD_SECONDS);
         if (var8 > 0) {
            this.wreck(var1, var8);
            var7 = true;
         }

         int var9 = var1.random.nextBoolean() ? 3 : -3;
         int var10 = var1.random.nextBoolean() ? 4 : -4;
         BlockPos var11 = RiftProjectorMultiblock.at(var2, var3, var9, 0, var10);
         if (var1.getBlockState(var11).is((Block)ModBlocks.RESONANCE_COIL.get())) {
            var1.destroyBlock(var11, false);
            var1.playSound(null, var11, (SoundEvent)ModSounds.PROJECTOR_COIL_BURST.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
            var1.sendParticles(ParticleTypes.LAVA, var11.getX() + 0.5, var11.getY() + 1, var11.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.1);
         }
      }

      this.status = var6 ? "ui.riftwalk.projector.status.cascade_meltdown" : "ui.riftwalk.projector.status.meltdown";
      if (var7) {
         this.status = "ui.riftwalk.projector.status.meltdown_wreck";
      }

      this.setState(RiftProjectorBlockEntity.State.IDLE);
   }

   private boolean payOperatingDraw() {
      int var1 = (Integer)RiftConfig.get(RiftConfig.PROJECTOR_OPERATING_DRAW);
      if (var1 > 0 && this.drain(var1) < var1) {
         this.setStatus("ui.riftwalk.projector.status.no_power");
         this.cascade = false;
         this.shutDown();
         return false;
      } else {
         return true;
      }
   }

   public static int operatingDraw(RiftProjectorBlockEntity.State var0) {
      return switch (var0) {
         case CHARGING, FIRING -> RiftConfig.get(RiftConfig.PROJECTOR_OPERATING_DRAW);
         case OPEN -> RiftConfig.get(RiftConfig.PROJECTOR_OPERATING_DRAW) + RiftConfig.get(RiftConfig.PROJECTOR_UPKEEP);
         default -> 0;
      };
   }

   private int drain(int var1) {
      int var2 = Math.min(var1, this.energy.getEnergyStored());
      this.setEnergyStored(this.energy.getEnergyStored() - var2);
      return var2;
   }

   private void setEnergyStored(int var1) {
      this.energy.deserializeNBT(null, IntTag.valueOf(Mth.clamp(var1, 0, this.energy.getMaxEnergyStored())));
      this.setChanged();
   }

   private void burnFuel() {
      ItemStack var1 = this.fuel.getStackInSlot(0);
      int var2 = fuelValue(var1);
      if (var2 > 0 && this.energy.getEnergyStored() + var2 <= this.energy.getMaxEnergyStored()) {
         this.fuel.extractItem(0, 1, false);
         this.setEnergyStored(this.energy.getEnergyStored() + var2);
      }
   }

   @Nullable
   public UUID getOwner() {
      return this.owner;
   }

   public void setOwner(UUID var1) {
      this.owner = var1;
      this.setChanged();
   }

   public boolean isWrecked() {
      return this.level != null && this.level.getGameTime() < this.wreckUntil;
   }

   public float wreckAge(float var1) {
      return this.isWrecked() ? (float)(this.level.getGameTime() - this.wreckAt) + var1 : -1.0F;
   }

   public float wreckLeft(float var1) {
      return this.isWrecked() ? (float)(this.wreckUntil - this.level.getGameTime()) - var1 : 0.0F;
   }

   public int wreckTotal() {
      return (int)Math.max(1L, this.wreckUntil - this.wreckAt);
   }

   public long getWreckAt() {
      return this.wreckAt;
   }

   private void wreck(ServerLevel var1, int var2) {
      this.wreckAt = var1.getGameTime();
      this.wreckUntil = this.wreckAt + var2 * 20L;
      this.wreckApplied = true;
      RiftProjectorMultiblock.dropDeck(var1, this.getBlockPos(), this.getFacing());
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      var1.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GLASS.defaultBlockState()), var3.x, var3.y, var3.z, 260, 0.7, 0.5, 0.7, 0.9);
      var1.sendParticles(ParticleTypes.FLASH, var3.x, var3.y, var3.z, 1, 0.0, 0.0, 0.0, 0.0);
      var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3.0F, 0.6F);
      var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3.0F, 0.9F);
      this.setChanged();
   }

   private void finishWreck(ServerLevel var1) {
      this.wreckApplied = false;
      if (this.formed) {
         Direction var2 = this.getFacing();
         RiftProjectorMultiblock.placeGhosts(var1, this.getBlockPos(), var2);
         RiftProjectorMultiblock.placeStation(var1, this.getBlockPos(), var2);
         RiftProjectorMultiblock.placeCoils(var1, this.getBlockPos(), var2, true);
         var1.playSound(null, this.getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.2F);
      }

      if ("ui.riftwalk.projector.status.meltdown_wreck".equals(this.status)) {
         this.status = "";
      }

      this.setChanged();
      this.sync();
   }

   private void refreshFormed(ServerLevel var1) {
      if (this.layout != 6) {
         RiftProjectorMultiblock.sweepGhosts(var1, this.getBlockPos());
         RiftProjectorMultiblock.removeOldConsole(var1, this.getBlockPos(), this.getFacing());
         this.layout = 6;
         this.formed = !RiftProjectorMultiblock.isFormed(var1, this.getBlockPos(), this.getFacing());
         this.setChanged();
      }

      if (!this.formed) {
         this.ports = new int[0];
      }

      Direction var2 = this.getFacing();
      boolean var3 = RiftProjectorMultiblock.isFormed(var1, this.getBlockPos(), var2);
      if (var3 != this.formed) {
         this.formed = var3;
         RiftProjectorMultiblock.setCoilsActive(var1, this.getBlockPos(), var2, var3);
         if (var3) {
            RiftProjectorMultiblock.alignConsole(var1, this.getBlockPos(), var2);
            this.scanPorts();
            int var4 = RiftProjectorMultiblock.placeGhosts(var1, this.getBlockPos(), var2)
               + RiftProjectorMultiblock.placeStation(var1, this.getBlockPos(), var2)
               + (this.isWrecked() ? 0 : RiftProjectorMultiblock.placeCoils(var1, this.getBlockPos(), var2, true));
            if (this.isWrecked()) {
               RiftProjectorMultiblock.dropDeck(var1, this.getBlockPos(), var2);
            }

            this.status = var4 > 0 ? "ui.riftwalk.projector.status.cramped" : "";
            var1.playSound(null, this.getBlockPos(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5F, 1.2F);
         } else {
            RiftProjectorMultiblock.removeStation(var1, this.getBlockPos(), var2);
            RiftProjectorMultiblock.removeGhosts(var1, this.getBlockPos(), var2);
            RiftProjectorMultiblock.removeCoils(var1, this.getBlockPos(), var2);
         }

         BlockState var5 = this.getBlockState();
         if ((Boolean)var5.getValue(RiftProjectorBlock.FORMED) != var3) {
            var1.setBlock(this.getBlockPos(), (BlockState)var5.setValue(RiftProjectorBlock.FORMED, var3), 3);
         }

         if (!var3 && this.state != RiftProjectorBlockEntity.State.IDLE && this.state != RiftProjectorBlockEntity.State.CLOSING) {
            this.setStatus("ui.riftwalk.projector.status.broken");
            this.cascade = false;
            this.shutDown();
         }

         this.sync();
      }

      if (this.wreckApplied && !this.isWrecked()) {
         this.finishWreck(var1);
      }

      if (this.formed && !this.isWrecked() && var1.getGameTime() % 40L == 0L) {
         RiftProjectorMultiblock.placeStation(var1, this.getBlockPos(), var2);
         RiftProjectorMultiblock.placeCoils(var1, this.getBlockPos(), var2, true);
      }
   }

   public void onNeighborChanged(ServerLevel var1) {
      this.refreshFormed(var1);
      boolean var2 = this.isPowered(var1);
      if (var2 != this.lastPowered) {
         this.lastPowered = var2;
         this.setChanged();
         switch (this.redstoneMode) {
            case LEVEL:
               if (var2 && this.state == RiftProjectorBlockEntity.State.IDLE) {
                  this.tryOpen(null);
               } else if (!var2 && this.isActive()) {
                  this.beginClose();
               }
               break;
            case PULSE:
               if (var2) {
                  if (this.state == RiftProjectorBlockEntity.State.IDLE) {
                     this.tryOpen(null);
                  } else if (this.isActive()) {
                     this.beginClose();
                  }
               }
            case IGNORED:
         }
      }
   }

   private boolean isPowered(Level var1) {
      if (var1.hasNeighborSignal(this.getBlockPos())) {
         return true;
      }

      for (BlockPos var3 : RiftProjectorMultiblock.platform(this.getBlockPos(), this.getFacing())) {
         if (var1.getBlockState(var3).is((Block)ModBlocks.RIFT_POWER_PORT.get()) && var1.hasNeighborSignal(var3)) {
            return true;
         }
      }

      return false;
   }

   public int getKineticPerTick() {
      return this.level != null && this.level.isClientSide ? this.syncedKineticFe : this.kineticLastTick;
   }

   public int getEnergyK() {
      return this.level != null && this.level.isClientSide ? this.syncedEnergyK : this.energy.getEnergyStored() / 1000;
   }

   public int getCapacityK() {
      return (Integer)RiftConfig.get(RiftConfig.PROJECTOR_CAPACITY) / 1000;
   }

   public void receiveKinetic(int var1) {
      if (var1 > 0) {
         this.kineticThisTick += var1;
         this.setEnergyStored(Math.min(this.energy.getMaxEnergyStored(), this.energy.getEnergyStored() + var1));
      }
   }

   public float spinAngle(float var1, float var2) {
      float var3 = (float)(this.level != null ? this.level.getGameTime() : 0L) + var2;
      if (!Float.isNaN(this.lastSpinTime)) {
         this.spin = this.spin + var1 * Math.max(0.0F, Math.min(var3 - this.lastSpinTime, 5.0F));
      }

      this.lastSpinTime = var3;
      this.spin %= 6283.1855F;
      return this.spin;
   }

   public void openMenu(ServerPlayer var1) {
      if (!this.formed) {
         // 2.149 (review C5): these two went to chat. One short line above the hotbar instead
         TimeBubble.bar(var1, Component.translatable("ui.riftwalk.projector.incomplete").withStyle(ChatFormatting.RED));
      } else {
         var1.openMenu(this, var2 -> this.writeMenuData(var1, var2));
      }
   }

   private boolean isActive() {
      return this.state == RiftProjectorBlockEntity.State.CHARGING
         || this.state == RiftProjectorBlockEntity.State.FIRING
         || this.state == RiftProjectorBlockEntity.State.OPEN;
   }

   public boolean setTarget(ServerPlayer var1, ResourceLocation var2, Vec3 var3) {
      if (this.level instanceof ServerLevel var4) {
         if (this.state != RiftProjectorBlockEntity.State.IDLE) {
            return this.fail(var1, "ui.riftwalk.projector.locked_active");
         }

         ResourceKey var11 = ResourceKey.create(Registries.DIMENSION, var2);
         ServerLevel var6 = var4.getServer().getLevel(var11);
         if (var6 == null || !VisitedDimensions.isAllowedDestination(var1, var11)) {
            return this.fail(var1, "ui.riftwalk.error.dimension");
         }

         if (Double.isFinite(var3.x) && Double.isFinite(var3.y) && Double.isFinite(var3.z)) {
            Vec3 var7 = new Vec3(Math.floor(var3.x) + 0.5, Math.floor(var3.y), Math.floor(var3.z) + 0.5);
            double var8 = RiftCost.distance(
               Vec3.atCenterOf(this.getBlockPos()), var4.dimensionType().coordinateScale(), var6.dimensionType().coordinateScale(), var7
            );
            if (isBeyondLimit(var8)) {
               return this.fail(var1, "ui.riftwalk.projector.beyond_limit");
            }

            if (!var6.getWorldBorder().isWithinBounds(BlockPos.containing(var7))) {
               return this.fail(var1, "ui.riftwalk.error.outside_border");
            }

            if (var6 == var4 && this.tooCloseToMachine(var7)) {
               return this.fail(var1, "ui.riftwalk.projector.too_close");
            }

            this.cancelPending();
            ChunkPos var10 = new ChunkPos(BlockPos.containing(var7));
            if (chunksReady(var6, var10)) {
               return this.finishTarget(var1, var6, var7);
            }

            var6.getChunkSource().addRegionTicket(SURVEY_TICKET, var10, 1, var10);
            this.pendingPlayer = var1.getUUID();
            this.pendingDim = var11;
            this.pendingTarget = var7;
            this.pendingTicks = 0;
            this.status = "ui.riftwalk.projector.status.surveying";
            TimeBubble.bar(var1,
               Component.translatable("ui.riftwalk.projector.locking", new Object[]{Mth.floor(var7.x), Mth.floor(var7.y), Mth.floor(var7.z)})
                  .withStyle(ChatFormatting.GRAY),
               true
            );
            this.sync();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private boolean tooCloseToMachine(Vec3 var1) {
      Direction var2 = this.getFacing();
      Vec3 var3 = var1.subtract(Vec3.atBottomCenterOf(this.getBlockPos()));
      Vec3 var4 = Vec3.atLowerCornerOf(var2.getClockWise().getNormal());
      Vec3 var5 = Vec3.atLowerCornerOf(var2.getOpposite().getNormal());
      double var6 = var3.dot(var4);
      double var8 = var3.dot(var5);
      boolean var10 = Math.abs(var6) <= 6.5 && var8 <= 8.5 && var8 >= -16.0;
      double var11 = var6;
      double var13 = var8 + 15.0;
      return var10 || var11 * var11 + var13 * var13 < 49.0;
   }

   public boolean isLockingIn() {
      return this.pendingDim != null;
   }

   private static boolean chunksReady(ServerLevel var0, ChunkPos var1) {
      for (int var2 = -1; var2 <= 1; var2++) {
         for (int var3 = -1; var3 <= 1; var3++) {
            if (var0.getChunkSource().getChunkNow(var1.x + var2, var1.z + var3) == null) {
               return false;
            }
         }
      }

      return true;
   }

   private void cancelPending() {
      if (this.pendingDim != null && this.level instanceof ServerLevel var1 && this.pendingTarget != null) {
         ServerLevel var4 = var1.getServer().getLevel(this.pendingDim);
         ChunkPos var3 = new ChunkPos(BlockPos.containing(this.pendingTarget));
         if (var4 != null) {
            var4.getChunkSource().removeRegionTicket(SURVEY_TICKET, var3, 1, var3);
         }
      }

      this.pendingPlayer = null;
      this.pendingDim = null;
      this.pendingTarget = null;
      this.pendingTicks = 0;
      if ("ui.riftwalk.projector.status.surveying".equals(this.status)) {
         this.status = "";
      }
   }

   private void tickPending(ServerLevel var1) {
      if (this.pendingDim != null && this.pendingTarget != null) {
         ServerLevel var2 = var1.getServer().getLevel(this.pendingDim);
         ServerPlayer var3 = this.pendingPlayer == null ? null : var1.getServer().getPlayerList().getPlayer(this.pendingPlayer);
         if (var2 != null && var3 != null) {
            if (++this.pendingTicks > 280) {
               this.cancelPending();
               this.fail(var3, "ui.riftwalk.projector.survey_timeout");
               this.sync();
            } else if (chunksReady(var2, new ChunkPos(BlockPos.containing(this.pendingTarget)))) {
               Vec3 var4 = this.pendingTarget;
               this.cancelPending();
               if (!this.finishTarget(var3, var2, var4)) {
                  this.sync();
               }
            }
         } else {
            this.cancelPending();
            this.sync();
         }
      }
   }

   private boolean overlapsMachine(Vec3 var1) {
      Direction var2 = this.getFacing();
      Vec3 var3 = var1.subtract(Vec3.atBottomCenterOf(this.getBlockPos()));
      Vec3 var4 = Vec3.atLowerCornerOf(var2.getClockWise().getNormal());
      Vec3 var5 = Vec3.atLowerCornerOf(var2.getOpposite().getNormal());
      double var6 = var3.dot(var4);
      double var8 = var3.dot(var5);
      double var10 = var3.y;
      if (!(var10 < -4.0) && !(var10 > 18.0)) {
         if (Math.abs(var6) <= 5.5 && Math.abs(var8) <= 7.5) {
            return true;
         }

         if (Math.abs(var6) <= 2.0 && var8 <= -6.0 && var8 >= -14.0) {
            return true;
         }

         double var12 = var8 + 15.0;
         return var6 * var6 + var12 * var12 < 25.0;
      } else {
         return false;
      }
   }

   private boolean finishTarget(ServerPlayer var1, ServerLevel var2, Vec3 var3) {
      ServerLevel var4 = (ServerLevel)this.level;
      double var5 = RiftCost.distance(Vec3.atCenterOf(this.getBlockPos()), var4.dimensionType().coordinateScale(), var2.dimensionType().coordinateScale(), var3);
      if (var2 == var4 && this.overlapsMachine(var3)) {
         return this.fail(var1, "ui.riftwalk.projector.too_close");
      }

      Vec3 var7 = RiftTravelManager.findSafeDestination(var2, var3, var1);
      if (var7 == null) {
         return this.fail(var1, "ui.riftwalk.error.no_space");
      }

      if (var2 == var4 && this.overlapsMachine(var7)) {
         return this.fail(var1, "ui.riftwalk.projector.too_close");
      }

      if (!RiftCompat.canEnter(var1, var2, BlockPos.containing(var7))) {
         return this.fail(var1, "ui.riftwalk.error.claimed");
      }

      // 2.153: a ward with RIFTS on lets no rift be set down inside it (and feels the attempt)
      if (Wards.blocks(var2, var7, Wards.RIFTS, 0.35F)) {
         return this.fail(var1, "ui.riftwalk.ward.rift_blocked");
      }

      this.targetDim = var2.dimension();
      this.target = var7;
      this.openCost = computeCost(var5, var2 != var4);
      this.overloadTarget = isOverloadDistance(var5);
      this.surveyLanding(var2, var3, var7);
      this.status = "";
      TimeBubble.bar(var1,
         this.overloadTarget
            ? Component.translatable("ui.riftwalk.projector.target_set_overload", new Object[]{Mth.floor(var7.x), Mth.floor(var7.y), Mth.floor(var7.z)})
               .withStyle(ChatFormatting.RED)
            : Component.translatable("ui.riftwalk.projector.target_set", new Object[]{Mth.floor(var7.x), Mth.floor(var7.y), Mth.floor(var7.z)})
               .withStyle(ChatFormatting.AQUA),
         true
      );
      this.sync();
      return true;
   }

   public static boolean isOverloadDistance(double var0) {
      return var0 > ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_MAX_RANGE)).intValue();
   }

   public static boolean isBeyondLimit(double var0) {
      return var0 > ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_HARD_LIMIT)).intValue();
   }

   public static int safeLimitCost(boolean var0) {
      return computeCost(((Integer)RiftConfig.get(RiftConfig.PROJECTOR_MAX_RANGE)).intValue(), var0);
   }

   public static int computeCost(double var0, boolean var2) {
      double var3 = ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_MAX_RANGE)).intValue();
      double var5 = Math.max(var3 + 1.0, ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_HARD_LIMIT)).intValue());
      double var7 = ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_OPEN_COST)).intValue()
         + Math.min(var0, var3) * (Double)RiftConfig.get(RiftConfig.PROJECTOR_COST_PER_BLOCK)
         + (var2 ? (Integer)RiftConfig.get(RiftConfig.PROJECTOR_CROSS_DIM_COST) : 0);
      if (var0 > var3) {
         double var9 = Math.max(var7, ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_CAPACITY)).intValue());
         var7 += (var9 - var7) * Math.min(1.0, (var0 - var3) / (var5 - var3));
      }

      return (int)Math.min(2147483647L, Math.round(var7));
   }

   public boolean tryOpen(@Nullable ServerPlayer var1) {
      if (this.state != RiftProjectorBlockEntity.State.IDLE) {
         return false;
      }

      if (!this.formed) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.broken");
      }

      if (this.bayOpen || this.detonateAt != Long.MIN_VALUE) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.bay_open");
      }

      if (this.isLockingIn()) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.surveying");
      }

      if (this.target == null || this.targetDim == null) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.no_target");
      }

      // 2.153: a ward with RIFTS on, raised since the destination was set, still lets no rift down inside it
      if (this.level instanceof ServerLevel var40 && var40.getServer().getLevel(this.targetDim) instanceof ServerLevel var41
         && Wards.blocks(var41, this.target, Wards.RIFTS, 0.35F)) {
         if (var1 != null) {
            this.fail(var1, "ui.riftwalk.ward.rift_blocked");
         }
         return false;
      }

      if (this.breakerOpen) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.breaker");
      }

      if (this.isEstopped()) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.estop");
      }

      if (this.isRuptured()) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.ruptured");
      }

      if (!this.hasField()) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.no_field");
      }

      if (this.isWrecked()) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.meltdown_wreck");
      }

      if (!RiftProjectorMultiblock.coilsWhole(this.level, this.getBlockPos(), this.getFacing())) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.cramped");
      }

      if (this.energy.getEnergyStored() < this.openCost) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.no_power");
      }

      // 2.111: the start-up interlock. Armed, it refuses; bypassed, cold coils burst (the e-stop lockout)
      if (this.interlock && this.coolant < 1.0F) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.no_coolant");
      }

      if (this.coilCharge < 1.0F) {
         if (this.interlock) {
            return this.failStatus(var1, "ui.riftwalk.projector.status.coils_cold");
         }

         Vec3 burst = this.local(0.0, 3.0, 0.0);
         this.level.playSound(null, burst.x, burst.y, burst.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 2.0F, 1.4F);
         this.level.playSound(null, burst.x, burst.y, burst.z, (SoundEvent)ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 2.0F, 0.8F);
         ((ServerLevel)this.level).sendParticles(ParticleTypes.ELECTRIC_SPARK, burst.x, burst.y, burst.z, 80, 3.0, 1.5, 4.0, 0.4);
         this.coilCharge = 0.0F;
         this.burstAt = this.level.getGameTime();
         ((ServerLevel)this.level).sendParticles(ParticleTypes.EXPLOSION, burst.x - 3.0, burst.y, burst.z, 3, 0.4, 0.4, 0.4, 0.0);
         this.level.playSound(null, burst.x, burst.y, burst.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.0F, 0.7F);
         this.emergencyStop();
         return this.failStatus(var1, "ui.riftwalk.projector.status.coil_burst");
      }

      if (this.findEntranceCenter((ServerLevel)this.level) == null) {
         return this.failStatus(var1, "ui.riftwalk.projector.status.blocked");
      }

      this.drain(this.openCost);
      this.status = "";
      this.cascade = false;
      this.tripped = false;
      this.cascadeArm = this.forceCascade
         ? 340
         : (
            this.level.random.nextDouble() < RiftConfig.get(RiftConfig.PROJECTOR_CASCADE_CHANCE)
               ? (Integer)RiftConfig.get(RiftConfig.PROJECTOR_CASCADE_DELAY) * 20
               : -1
         );
      this.forceCascade = false;
      this.setState(RiftProjectorBlockEntity.State.CHARGING);
      this.level.playSound(null, this.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2.0F, 0.6F);
      return true;
   }

   public void setRemoved() {
      super.setRemoved();
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
      }
   }

   public void onChunkUnloaded() {
      super.onChunkUnloaded();
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
      }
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
      return RiftChannels.GENERATOR;
   }

   @Override
   public int linkOutput(LinkHost.Channel var1) {
      if (var1 == RiftChannels.CORE) {
         return this.hasCore ? 15 : 0;
      }
      // 2.113: lamp test for a second and a half when the pumps are switched on
      if (this.level != null && this.level.getGameTime() < this.lampTestUntil && var1 != RiftChannels.COOLANT && var1 != RiftChannels.CAPS_FULL
         && var1 != RiftChannels.ENERGY && var1 != RiftChannels.FIELD && var1 != RiftChannels.STATE) {
         return 15;
      }

      if (var1 == RiftChannels.COOLANT) {
         return RiftChannels.level(this.coolant);
      }

      if (var1 == RiftChannels.CAPS_FULL) {
         return RiftChannels.level(this.coilCharge);
      }

      if (var1 == RiftChannels.ARMED) {
         return this.interlock ? 15 : 0;
      }

      if (var1 == RiftChannels.READY) {
         return this.isReadyToOpen() ? 15 : 0;
      }

      if (var1 != RiftChannels.CHARGING) {
         if (var1 == RiftChannels.RIFT_OPEN) {
            return this.state == RiftProjectorBlockEntity.State.OPEN ? 15 : 0;
         } else if (var1 == RiftChannels.CLOSING) {
            return this.state == RiftProjectorBlockEntity.State.CLOSING ? 15 : 0;
         } else if (var1 == RiftChannels.FAULT) {
            // 3.2 (owner: "Alarms should not activate if the breakers are on or off. That's just power off"): the
            // breaker open is shown on its own lamp, not as a fault
            return this.isOverloading() || this.cascade || this.brownoutTicks > 0 || this.isRuptured() || this.isWrecked() || this.isEstopped() ? 15 : 0;
         } else if (var1 == RiftChannels.BUBBLE) {
            return this.hasField() ? 15 : 0;
         } else if (var1 == RiftChannels.OVERLOAD) {
            return this.isOverloading() ? 15 : 0;
         } else if (var1 == RiftChannels.CASCADE) {
            return this.cascade ? 15 : 0;
         } else if (var1 == RiftChannels.POWER_LOSS) {
            return this.brownoutTicks > 0 && !this.breakerOpen ? 15 : 0;
         } else if (var1 == RiftChannels.LOCKOUT) {
            return this.isEstopped() ? 15 : 0;
         } else if (var1 == RiftChannels.BREAKER) {
            return this.breakerOpen ? 15 : 0;
         } else if (var1 == RiftChannels.ENERGY) {
            return this.energy.getMaxEnergyStored() <= 0 ? 0 : RiftChannels.level((float)this.energy.getEnergyStored() / this.energy.getMaxEnergyStored());
         } else if (var1 == RiftChannels.FIELD) {
            return RiftChannels.level(this.fieldIntensity() / 1.2F);
         } else {
            return var1 == RiftChannels.STATE ? this.getComparatorSignal() : 0;
         }
      } else {
         return this.state != RiftProjectorBlockEntity.State.CHARGING && this.state != RiftProjectorBlockEntity.State.FIRING ? 0 : 15;
      }
   }

   @Override
   public int linkSwitch(LinkHost.Channel var1) {
      return var1 == RiftChannels.TRIP ? (this.linkTrip ? 15 : 0) : -1;
   }

   @Override
   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (var1 == RiftChannels.OPEN) {
         if (var3 == 0 && this.armedOpen) {
            this.armedOpen = false;
         }
         if (var2 == 0 && var3 > 0) {
            if (this.state == RiftProjectorBlockEntity.State.IDLE && this.interlock && this.pumpsOn && this.coilsOn && !this.breakerOpen && this.formed
               && (this.coolant < 1.0F || this.coilCharge < 1.0F)) {
               // 2.113: pumps and charge are on and only finishing: arm, and open the moment they are ready
               this.armedOpen = true;
               this.tellNear("ui.riftwalk.projector.status.armed");
            } else if (this.state == RiftProjectorBlockEntity.State.IDLE) {
               if (!this.tryOpen(null)) {
                  this.tellNear(this.status);
               }
            }
         } else if (var3 == 0 && var4 > 30L && this.isActive()) {
            this.beginClose();
         }
      } else if (var1 == RiftChannels.ESTOP) {
         if (var2 == 0 && var3 > 0) {
            this.emergencyStop();
         }
      } else if (var1 == RiftChannels.BAY) {
         this.setBay(var3 > 0);
      } else if (var1 == RiftChannels.CORE_SAFE_A) {
         if (this.coreSafeA != var3 > 0) {
            this.coreSafeA = var3 > 0;
            this.safetySound(this.coreSafeA, 0.9F);
            this.sync();
         }
      } else if (var1 == RiftChannels.CORE_SAFE_B) {
         if (this.coreSafeB != var3 > 0) {
            this.coreSafeB = var3 > 0;
            this.safetySound(this.coreSafeB, 1.3F);
            this.sync();
         }
      } else if (var1 == RiftChannels.CARD) {
         if (var2 == 0 && var3 > 0 && this.level instanceof ServerLevel var40) {
            com.riftwalk.compat.CardLock.swiped(var40, this);
         }
      } else if (var1 == RiftChannels.DETONATE) {
         if (var2 == 0 && var3 > 0) {
            // 2.167: with a card reader tuned to the generator, DETONATE needs a card swiped first
            if (this.level instanceof ServerLevel var41 && !com.riftwalk.compat.CardLock.ok(var41, this)) {
               com.riftwalk.compat.CardLock.refuse(var41, this);
            } else {
               this.pressDetonate();
            }
         }
      } else if (var1 == RiftChannels.PUMPS) {
         if (var3 > 0 && !this.pumpsOn && !this.startupLive()) {
            this.refuseStartup(this.breakerOpen ? "ui.riftwalk.projector.status.breaker" : "ui.riftwalk.projector.status.no_power");
         } else {
            this.setPumps(var3 > 0);
         }
      } else if (var1 == RiftChannels.PRECHARGE) {
         if (var3 > 0 && !this.coilsOn && !this.startupLive()) {
            this.refuseStartup(this.breakerOpen ? "ui.riftwalk.projector.status.breaker" : "ui.riftwalk.projector.status.no_power");
         } else if (var3 > 0 && !this.coilsOn && !this.pumpsOn && this.interlock) {
            // out of order: the interlock will not charge the coils with the pumps off (bypassed, it lets you)
            this.refuseStartup("ui.riftwalk.projector.status.need_pumps");
         } else if (var3 > 0 != this.coilsOn) {
            this.coilsOn = var3 > 0;
            this.sync();
         }
      } else if (var1 == RiftChannels.BYPASS_A) {
         // 2.115: BYPASS is a real switch: on = interlock out, off = interlock in
         if (var3 > 0 == this.interlock) {
            this.interlock = var3 <= 0;
            if (this.level != null) {
               Vec3 at = this.local(0.0, 1.0, 0.0);
               this.level.playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8F, this.interlock ? 1.4F : 0.9F);
            }
            this.sync();
         }
      } else if (var1 == RiftChannels.TRIP) {
         boolean var6 = var3 > 0;
         if (var6 != this.linkTrip) {
            this.linkTrip = var6;
            this.setChanged();
            this.refreshBreakers();
         }
      }
   }

   public boolean isRunning() {
      return this.isActive();
   }

   // ---------------------------------------------------------------------------------------------------------------
   // 2.139: the core bay. The machine's shell slides open, a Temporal Core is seated in the middle by hand, the bay is
   // closed, and DETONATE (behind two guarded safeties) starts a ten-second countdown. The blast wrecks this Generator,
   // knocks out the other Rift Walk machines within the bubble's radius, and leaves a time bubble (TimeBubble).
   private boolean bayOpen;
   private boolean hasCore;
   private boolean coreSafeA;
   private boolean coreSafeB;
   private long detonateAt = Long.MIN_VALUE;
   private long bubbleAt = Long.MIN_VALUE;
   private long bubbleUntil = Long.MIN_VALUE;
   private static final int DETONATE_TICKS = 200;
   // 2.143: the flash comes at detonateAt; the blast itself (wreck, shockwave, bubble) a beat later, at blastAt
   private long blastAt = Long.MIN_VALUE;
   private static final int BEAT_TICKS = 30;
   private long bayMovedAt = Long.MIN_VALUE;
   private final java.util.List<long[]> knockOuts = new java.util.ArrayList<>();

   public long blastAt() {
      return this.blastAt;
   }

   public boolean bayOpen() {
      return this.bayOpen;
   }

   public boolean hasCore() {
      return this.hasCore;
   }

   public boolean coreSafeA() {
      return this.coreSafeA;
   }

   public boolean coreSafeB() {
      return this.coreSafeB;
   }

   public long detonateAt() {
      return this.detonateAt;
   }

   public long bubbleAt() {
      return this.bubbleAt;
   }

   public long bubbleUntil() {
      return this.bubbleUntil;
   }

   private void tell(net.minecraft.server.level.ServerPlayer var1, String var2) {
      if (var1 != null) {
         TimeBubble.bar(var1, net.minecraft.network.chat.Component.translatable(var2));
      }
   }

   private void setBay(boolean var1) {
      if (var1 == this.bayOpen || !(this.level instanceof ServerLevel var2)) {
         return;
      }
      if (this.state != RiftProjectorBlockEntity.State.IDLE || this.detonateAt != Long.MIN_VALUE || this.isWrecked() || !this.formed) {
         this.tellNear("ui.riftwalk.core.bay_busy");
         return;
      }
      this.bayOpen = var1;
      this.bayMovedAt = var2.getGameTime();
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      // the seals let go with a hiss and a warning chirp; the shutters follow (tickCore), one click each
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.6F);
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2.0F, 1.2F);
      var2.sendParticles(ParticleTypes.CLOUD, var3.x, var3.y + 1.0, var3.z, 14, 0.2, 0.1, 0.6, 0.02);
      this.sync();
   }

   /** A player holding a core right-clicked the machine. True if the core went in. */
   public boolean insertCore(net.minecraft.server.level.ServerPlayer var1) {
      if (!(this.level instanceof ServerLevel var2) || !this.formed) {
         return false;
      }
      if (!this.bayOpen) {
         this.tell(var1, "ui.riftwalk.core.open_bay");
         return false;
      }
      if (this.hasCore) {
         this.tell(var1, "ui.riftwalk.core.full");
         return false;
      }
      this.hasCore = true;
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.5F, 0.7F);
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.5F, 0.6F);
      this.tell(var1, "ui.riftwalk.core.in");
      this.sync();
      return true;
   }

   /** A sneaking, empty-handed player right-clicked the open machine. True if the core came out. */
   public boolean removeCore(net.minecraft.server.level.ServerPlayer var1) {
      if (!(this.level instanceof ServerLevel var2) || !this.hasCore || !this.bayOpen || this.detonateAt != Long.MIN_VALUE) {
         return false;
      }
      this.hasCore = false;
      Vec3 var3 = this.local(0.0, 6.5, 0.0);
      var2.playSound(null, var3.x, var3.y, var3.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.5F, 0.8F);
      this.tell(var1, "ui.riftwalk.core.out");
      this.sync();
      return true;
   }

   private void pressDetonate() {
      if (!(this.level instanceof ServerLevel var1) || this.detonateAt != Long.MIN_VALUE) {
         return;
      }
      String var2 = !this.hasCore ? "ui.riftwalk.core.no_core" : (this.bayOpen ? "ui.riftwalk.core.close_bay" : (this.coreSafeA && this.coreSafeB ? null : "ui.riftwalk.core.safeties"));
      Vec3 var3 = this.local(0.0, 1.0, 0.0);
      if (var2 != null || this.isWrecked() || !this.formed) {
         if (var2 != null) {
            this.tellNear(var2);
         }
         var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
         return;
      }
      if (this.isActive()) {
         this.shutDown();
      }
      this.detonateAt = var1.getGameTime() + DETONATE_TICKS;
      var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.BLOCKS, 3.0F, 0.5F);
      this.sync();
   }

   private void tellFar(ServerLevel var1, net.minecraft.network.chat.Component var2, double var3) {
      Vec3 var5 = Vec3.atCenterOf(this.worldPosition);
      for (net.minecraft.server.level.ServerPlayer var7 : var1.players()) {
         if (var7.distanceToSqr(var5) < var3 * var3) {
            TimeBubble.bar(var7, var2);
         }
      }
   }

   private void tickCore(ServerLevel var1) {
      long var2 = var1.getGameTime();
      if (this.bayMovedAt != Long.MIN_VALUE) {
         long var20 = var2 - this.bayMovedAt;
         Vec3 var22 = this.local(0.0, 6.5, 0.0);
         if (var20 > 0L && var20 <= 56L && var20 % 7L == 0L) {
            // one shutter stave seating (or leaving its seat) at a time
            var1.playSound(null, var22.x, var22.y, var22.z, this.bayOpen ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.2F, 0.7F + 0.05F * var20 / 7.0F);
         } else if (var20 >= 70L) {
            var1.playSound(null, var22.x, var22.y, var22.z, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.5F, 0.6F);
            var1.playSound(null, var22.x, var22.y, var22.z, this.bayOpen ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.5F, this.bayOpen ? 1.4F : 0.6F);
            this.bayMovedAt = Long.MIN_VALUE;
         }
      }
      if (this.blastAt != Long.MIN_VALUE && var2 >= this.blastAt) {
         this.blastCore(var1);
      }
      if (!this.knockOuts.isEmpty()) {
         for (java.util.Iterator<long[]> var23 = this.knockOuts.iterator(); var23.hasNext(); ) {
            long[] var24 = var23.next();
            if (var2 >= var24[1]) {
               var23.remove();
               this.knockOut(var1, BlockPos.of(var24[0]));
            }
         }
      }
      if (this.detonateAt != Long.MIN_VALUE) {
         if (!this.hasCore || !this.coreSafeA || !this.coreSafeB || !this.formed) {
            // closing either safety aborts
            this.detonateAt = Long.MIN_VALUE;
            this.tellFar(var1, net.minecraft.network.chat.Component.translatable("ui.riftwalk.core.aborted"), 160.0);
            Vec3 var4 = this.local(0.0, 6.5, 0.0);
            var1.playSound(null, var4.x, var4.y, var4.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 3.0F, 0.6F);
            this.sync();
         } else if (var2 >= this.detonateAt) {
            this.detonateCore(var1);
         } else {
            long var4 = this.detonateAt - var2;
            if (var4 % 20L == 0L) {
               Vec3 var6 = this.local(0.0, 6.5, 0.0);
               float var7 = 1.0F - (float)var4 / DETONATE_TICKS;
               var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 4.0F, 0.6F + 0.8F * var7);
               var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, 0.5F);
               var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var6.x, var6.y, var6.z, 40, 1.2, 1.2, 1.2, 0.3);
               String var8 = var4 > 140L ? "ui.riftwalk.core.countdown" : (var4 > 60L ? "ui.riftwalk.core.countdown.fail" : "ui.riftwalk.core.countdown.implode");
               this.tellFar(var1, net.minecraft.network.chat.Component.translatable(var8, Long.toString(var4 / 20L)), 160.0);
               if (var4 <= 140L) {
                  // containment failing: sparks off the coil stacks, the glass complaining
                  var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 2.0F, 0.6F + var7);
                  var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var6.x, var6.y, var6.z, 30, 2.5, 1.5, 3.5, 0.3);
               }
               if (var4 <= 60L) {
                  // implosion: the air is pulled in, the pitch drops, the ground starts to shake
                  var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 5.0F, 0.5F + 0.2F * var4 / 60.0F);
                  var1.playSound(null, var6.x, var6.y, var6.z, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.6F, 1.6F);
                  CameraShakeManager.addCameraShake(new CameraShakeData(var1, 20, var6, 40.0F));
                  for (net.minecraft.world.entity.Entity var9 : var1.getEntities((net.minecraft.world.entity.Entity)null, new net.minecraft.world.phys.AABB(var6, var6).inflate(16.0), var0 -> var0 instanceof net.minecraft.world.entity.LivingEntity)) {
                     Vec3 var10 = var6.subtract(var9.position());
                     if (var10.lengthSqr() > 4.0) {
                        var9.push(var10.normalize().x * 0.25, 0.02, var10.normalize().z * 0.25);
                        var9.hurtMarked = true;
                     }
                  }
               }
            }
         }
      }
      if (this.bubbleUntil != Long.MIN_VALUE) {
         if (var2 < this.bubbleUntil) {
            TimeBubble.tick(var1, this.worldPosition, this.local(0.0, 6.5, 0.0), this.bubbleAt);
         } else {
            TimeBubble.end(var1, this.worldPosition);
            this.bubbleUntil = Long.MIN_VALUE;
            this.bubbleAt = Long.MIN_VALUE;
            this.sync();
         }
      }
   }

   /** T-0: the FLASH. The core is gone in a white point; the blast follows a beat later (blastCore). */
   private void detonateCore(ServerLevel var1) {
      Vec3 var2 = this.local(0.0, 6.5, 0.0);
      this.detonateAt = Long.MIN_VALUE;
      this.hasCore = false;
      this.coreSafeA = false;
      this.coreSafeB = false;
      this.blastAt = var1.getGameTime() + BEAT_TICKS;
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 6.0F, 0.5F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 6.0F, 1.6F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.TRIDENT_THUNDER.value(), SoundSource.BLOCKS, 4.0F, 1.8F);
      var1.sendParticles(ParticleTypes.FLASH, var2.x, var2.y, var2.z, 4, 1.0, 1.0, 1.0, 0.0);
      var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var2.x, var2.y, var2.z, 300, 6.0, 4.0, 6.0, 0.0);
      this.sync();
   }

   private void knockOut(ServerLevel var1, BlockPos var2) {
      net.minecraft.world.level.block.entity.BlockEntity var3 = var1.getBlockEntity(var2);
      try {
         if (var3 == this || var3 == null) {
            return;
         } else if (var3 instanceof RiftProjectorBlockEntity var4) {
            var4.emergencyStop();
         } else if (var3 instanceof RiftDestabilizerBlockEntity var5) {
            var5.cascadeHit(var1);
            var5.emergencyStop();
         } else if (var3 instanceof RiftSpireBlockEntity var6) {
            var6.knockOut(var1);
         } else if (var3 instanceof RiftLoomBlockEntity var7) {
            var7.knockOut(var1);
         } else if (var3 instanceof WardConsoleBlockEntity var9) {
            var9.knockOut(var1);
         } else if (var3 instanceof RiftGateBlockEntity var10) {
            var10.knockOut(var1);       // 2.161
         } else {
            return;
         }
         Vec3 var8 = Vec3.atCenterOf(var2).add(0.0, 3.0, 0.0);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var8.x, var8.y, var8.z, 80, 1.5, 2.0, 1.5, 0.5);
         var1.playSound(null, var8.x, var8.y, var8.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 3.0F, 0.7F);
      } catch (RuntimeException var9) {
         com.riftwalk.RiftWalkMod.LOGGER.warn("Rift Walk: core blast could not knock out the machine at {}", var2, var9);
      }
   }

   /** The SHOCKWAVE: this Generator is wrecked, everything near is thrown outward, the other machines go down as the front reaches them, and the bubble begins. */
   private void blastCore(ServerLevel var1) {
      Vec3 var2 = this.local(0.0, 6.5, 0.0);
      this.blastAt = Long.MIN_VALUE;
      this.closeRifts(var1);
      this.entranceCenter = null;
      this.overloadTicks = 0;
      this.cascade = false;
      this.cascadeArm = -1;
      this.setEnergyStored(0);
      var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)ModSounds.PROJECTOR_MELTDOWN.get(), SoundSource.BLOCKS, 6.0F, 0.5F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 8.0F, 0.5F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 8.0F, 0.5F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.WITHER_BREAK_BLOCK, SoundSource.BLOCKS, 4.0F, 0.5F);
      var1.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var2.x, var2.y, var2.z, 6, 2.0, 1.5, 2.0, 0.0);
      var1.sendParticles(ParticleTypes.FLASH, var2.x, var2.y, var2.z, 3, 1.0, 1.0, 1.0, 0.0);
      var1.sendParticles(ParticleTypes.END_ROD, var2.x, var2.y, var2.z, 400, 1.0, 1.0, 1.0, 1.2);
      var1.sendParticles(ParticleTypes.LARGE_SMOKE, var2.x, var2.y, var2.z, 120, 3.0, 2.0, 3.0, 0.08);
      var1.sendParticles(ParticleTypes.LAVA, var2.x, var2.y, var2.z, 60, 2.0, 1.0, 2.0, 0.0);
      CameraShakeManager.addCameraShake(new CameraShakeData(var1, 120, var2, 128.0F));
      // thrown outward: hard near the machine, fading to nothing at 40 blocks; no damage
      for (net.minecraft.world.entity.Entity var4 : var1.getEntities((net.minecraft.world.entity.Entity)null, new net.minecraft.world.phys.AABB(var2, var2).inflate(40.0), var0 -> var0.isAlive() && !var0.isSpectator())) {
         Vec3 var5 = var4.position().add(0.0, var4.getBbHeight() * 0.5, 0.0).subtract(var2);
         double var6 = var5.length();
         if (var6 < 40.0 && var6 > 0.01 && (var4 instanceof net.minecraft.world.entity.LivingEntity || var4 instanceof net.minecraft.world.entity.item.ItemEntity)) {
            double var8 = 2.2 * (1.0 - var6 / 40.0);
            var4.push(var5.x / var6 * var8, 0.35 + 0.5 * (1.0 - var6 / 40.0), var5.z / var6 * var8);
            var4.hurtMarked = true;
         }
      }
      int var10 = Math.max(60, (Integer)RiftConfig.get(RiftConfig.PROJECTOR_REBUILD_SECONDS));
      if (this.state != RiftProjectorBlockEntity.State.IDLE) {
         this.setState(RiftProjectorBlockEntity.State.IDLE);
      }
      this.pumpsOn = false;
      this.coilsOn = false;
      this.armedOpen = false;
      this.wreck(var1, var10);
      this.status = "ui.riftwalk.projector.status.meltdown_wreck";
      // every other Rift Walk machine inside the bubble goes down as the front reaches it (the front crosses the
      // bubble in four seconds)
      int var11 = (int)TimeBubble.RADIUS;
      long var12 = var1.getGameTime();
      for (int var14 = (this.worldPosition.getX() - var11) >> 4; var14 <= (this.worldPosition.getX() + var11) >> 4; var14++) {
         for (int var15 = (this.worldPosition.getZ() - var11) >> 4; var15 <= (this.worldPosition.getZ() + var11) >> 4; var15++) {
            net.minecraft.world.level.chunk.LevelChunk var16 = var1.getChunkSource().getChunkNow(var14, var15);
            if (var16 == null) {
               continue;
            }
            for (net.minecraft.world.level.block.entity.BlockEntity var18 : var16.getBlockEntities().values()) {
               double var19 = Math.sqrt(var18.getBlockPos().distSqr(this.worldPosition));
               if (var18 != this && var19 <= var11
                  && (var18 instanceof RiftProjectorBlockEntity || var18 instanceof RiftDestabilizerBlockEntity || var18 instanceof RiftSpireBlockEntity || var18 instanceof RiftLoomBlockEntity
                     || var18 instanceof WardConsoleBlockEntity || var18 instanceof RiftGateBlockEntity)) {
                  this.knockOuts.add(new long[]{var18.getBlockPos().asLong(), var12 + (long)(80.0 * var19 / var11)});
               }
            }
         }
      }
      this.bubbleAt = var1.getGameTime();
      this.bubbleUntil = this.bubbleAt + TimeBubble.DURATION;
      this.refreshLights(var1);
      this.sync();
   }

   private void syncConsoles() {
      if (ControllingConsoles.block() != null) {
         BlockPos var1 = RiftProjectorMultiblock.at(this.worldPosition, this.getFacing(), -2, 1, RiftProjectorMultiblock.DESK_Z);
         boolean var2 = this.state == RiftProjectorBlockEntity.State.CHARGING
            || this.state == RiftProjectorBlockEntity.State.FIRING
            || this.state == RiftProjectorBlockEntity.State.OPEN;

         String var3 = switch (this.state) {
            case CHARGING -> ConsoleSync.pad("CHARGING", Math.min(100, this.stateTicks * 100 / this.chargeTicks()) + "%");
            case FIRING -> "FIRING";
            case OPEN -> this.isOverloading()
               ? "OVERLOAD"
               : ConsoleSync.pad("RIFT OPEN", this.stateTicks / 1200 + ":" + String.format("%02d", new Object[]{this.stateTicks / 20 % 60}));
            case CLOSING -> "CLOSING";
            default -> "IDLE";
         };
         String var4 = this.isBreakerOpen()
            ? "BREAKER OFF"
            : (
               this.isEstopped()
                  ? ConsoleSync.pad("LOCKED OUT", (this.getEstopUntil() - this.level.getGameTime() + 19L) / 20L + "s")
                  : (
                     this.linkOutput(RiftChannels.POWER_LOSS) > 0
                        ? "POWER LOSS"
                        : (
                           this.linkOutput(RiftChannels.CASCADE) > 0
                              ? "CASCADE"
                              : (
                                 !this.hasField()
                                    ? "NO FIELD"
                                    : (
                                       this.state == RiftProjectorBlockEntity.State.IDLE && this.isReadyToOpen()
                                          ? "READY"
                                          : ConsoleSync.pct("FIELD", this.linkOutput(RiftChannels.FIELD))
                                    )
                              )
                        )
                  )
            );
         ConsoleSync.sync(this.level, RiftProjectorMultiblock.at(this.worldPosition, this.getFacing(), RiftProjectorMultiblock.CORE_CONSOLE[0], RiftProjectorMultiblock.CORE_CONSOLE[1], RiftProjectorMultiblock.CORE_CONSOLE[2]), this.worldPosition, "generator_core",
            Map.of("bay", this.bayOpen ? 15 : 0, "safe_a", this.coreSafeA ? 15 : 0, "safe_b", this.coreSafeB ? 15 : 0)
         );
         // 2.149 (review B1, B3): the breaker console's TRIP follows the machine too (it was never reported)
         ConsoleSync.sync(this.level, RiftProjectorMultiblock.at(this.worldPosition, this.getFacing(), RiftProjectorMultiblock.BREAKER_X, 1, -6), this.worldPosition, "generator_breaker", Map.of("trip", this.linkTrip ? 15 : 0));
         ConsoleSync.sync(this.level, RiftProjectorMultiblock.at(this.worldPosition, this.getFacing(), -4, 1, RiftProjectorMultiblock.DESK_Z), this.worldPosition, "generator_start",
            Map.of("pumps", this.pumpsOn ? 15 : 0, "precharge", this.coilsOn ? 15 : 0, "bypass", this.interlock ? 0 : 15)
         );
         ConsoleSync.sync(this.level, var1, this.worldPosition, "generator_control",
            Map.of("open", var2 || this.armedOpen ? 15 : 0),
            new String[]{var3, ConsoleSync.pct("POWER", this.linkOutput(RiftChannels.ENERGY)), var4}
         );
         com.riftwalk.compat.MachineLines.put(this.level, this.worldPosition, "RIFT GENERATOR", var3, ConsoleSync.pct("POWER", this.linkOutput(RiftChannels.ENERGY)), var4);
      }
   }

   public boolean isReadyToOpen() {
      return this.state == RiftProjectorBlockEntity.State.IDLE
         && this.formed
         && this.target != null
         && this.targetDim != null
         && !this.breakerOpen
         && !this.isEstopped()
         && !this.isRuptured()
         && this.hasField()
         && !this.isWrecked()
         && (!this.interlock || this.coolant >= 1.0F && this.coilCharge >= 1.0F)
         && !this.isLockingIn()
         && this.energy.getEnergyStored() >= this.openCost;
   }

   public boolean hasFault() {
      return this.isOverloading() || this.cascade || this.brownoutTicks > 0 || this.isRuptured() || this.isWrecked() || this.breakerOpen || this.isEstopped();
   }

   public void beginClose() {
      if (this.isActive()) {
         if (!this.cascade) {
            this.shutDown();
         } else {
            if (!"ui.riftwalk.projector.status.cascade_controls".equals(this.status) || this.level != null && this.level.getGameTime() % 40L == 0L) {
               this.status = "ui.riftwalk.projector.status.cascade_controls";
               if (this.level != null) {
                  this.level.playSound(null, this.getBlockPos(), SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.6F);
               }

               this.sync();
            }
         }
      }
   }

   private void shutDown() {
      if (this.isActive()) {
         this.cascadeArm = -1;
         if (this.lanceMode && this.level instanceof ServerLevel var1) {
            boolean var3 = this.state == RiftProjectorBlockEntity.State.CLOSING || this.state == RiftProjectorBlockEntity.State.FIRING && this.stateTicks >= 9;
            this.endLance(var1, !var3);
            this.setState(this.state == RiftProjectorBlockEntity.State.CHARGING ? RiftProjectorBlockEntity.State.IDLE : RiftProjectorBlockEntity.State.CLOSING);
         } else if (this.state == RiftProjectorBlockEntity.State.CHARGING) {
            this.setEnergyStored(this.energy.getEnergyStored() + this.openCost);
            this.setState(RiftProjectorBlockEntity.State.IDLE);
         } else {
            this.setState(RiftProjectorBlockEntity.State.CLOSING);
         }
      }
   }

   public void cycleRedstoneMode() {
      this.redstoneMode = RiftProjectorBlockEntity.RedstoneMode.values()[(this.redstoneMode.ordinal() + 1)
         % RiftProjectorBlockEntity.RedstoneMode.values().length];
      this.lastPowered = this.level != null && this.isPowered(this.level);
      this.sync();
   }

   private boolean fail(ServerPlayer var1, String var2) {
      TimeBubble.bar(var1, Component.translatable(var2).withStyle(ChatFormatting.RED));
      return false;
   }

   private boolean failStatus(@Nullable ServerPlayer var1, String var2) {
      this.setStatus(var2);
      if (var1 != null) {
         this.fail(var1, var2);
      }

      return false;
   }

   private void setStatus(String var1) {
      this.status = var1;
      this.sync();
   }

   @Nullable
   private Vec3 findEntranceCenter(ServerLevel var1) {
      Vec3 var2 = this.entrancePoint();
      AABB var3 = new AABB(var2, var2).inflate(1.2, 2.2, 1.2);

      for (BlockPos var5 : BlockPos.betweenClosed(BlockPos.containing(var3.minX, var3.minY, var3.minZ), BlockPos.containing(var3.maxX, var3.maxY, var3.maxZ))) {
         BlockState var6 = var1.getBlockState(var5);
         if (!var6.isAir() && !RiftProjectorMultiblock.isGhost(var6)) {
            VoxelShape var7 = var6.getCollisionShape(var1, var5);
            if (!var7.isEmpty()) {
               for (AABB var9 : var7.toAabbs()) {
                  if (var9.move(var5).intersects(var3)) {
                     return null;
                  }
               }
            }
         }
      }

      return var2;
   }

   public Vec3 entrancePoint() {
      BlockPos var1 = RiftProjectorMultiblock.at(this.getBlockPos(), this.getFacing(), 0, 0, -15);
      return Vec3.atBottomCenterOf(var1).add(0.0, 6.5, 0.0);
   }

   public boolean isLanceMode() {
      return this.lanceMode;
   }

   public boolean canFireLance() {
      return this.formed
         && !this.breakerOpen
         && !this.isEstopped()
         && !this.isRuptured()
         && !this.isWrecked()
         && this.hasField()
         && this.state == RiftProjectorBlockEntity.State.IDLE
         && !this.isLockingIn();
   }

   public int getEnergyStored() {
      return this.energy.getEnergyStored();
   }

   public boolean lanceDrain(int var1) {
      if (this.energy.getEnergyStored() < var1) {
         return false;
      }

      this.drain(var1);
      return true;
   }

   @Nullable
   public Vec3 lanceEntrance(ServerLevel var1) {
      return this.findEntranceCenter(var1);
   }

   public Vec3 lanceMuzzle() {
      return this.local(0.0, 6.5, -6.4);
   }

   // 2.137: the other creatures an ALL shot strikes. Each gets its own exit tear when the far side opens
   private final java.util.List<UUID> lanceExtras = new java.util.ArrayList<>();
   private boolean lanceWarded;

   public void lanceExtras(java.util.List<UUID> var1) {
      this.lanceExtras.clear();
      this.lanceExtras.addAll(var1);
   }

   public boolean startLance(ServerPlayer var1, Entity var2, float var3, int var4, BlockPos var5) {
      if (!(this.canFireLance() && this.level instanceof ServerLevel var6)) {
         return false;
      }

      if (this.findEntranceCenter(var6) == null) {
         return false;
      }

      if (!this.lanceDrain(var4)) {
         return false;
      }

      this.lanceWarded = false;
      this.lanceExtras.clear();
      this.lanceMode = true;
      this.lanceShooter = var1.getUUID();
      this.lanceTarget = var2.getUUID();
      this.lanceTargetName = var2.getDisplayName().getString();
      this.lanceDamage = var3;
      this.lanceCost = var4;
      this.lancePanel = var5.immutable();
      this.lanceEntranceTear = null;
      this.cascadeArm = -1;
      this.status = "";
      this.setState(RiftProjectorBlockEntity.State.CHARGING);
      this.level.playSound(null, this.getBlockPos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2.0F, 0.5F);
      return true;
   }

   private void lanceCharging(ServerLevel var1) {
      if (this.stateTicks == 120) {
         int var2 = 89;
         if (!this.lanceOpenFar(var1, var2)) {
            this.endLance(var1, true);
            this.setState(RiftProjectorBlockEntity.State.CLOSING);
         } else {
            Vec3 var3 = this.findEntranceCenter(var1);
            if (var3 != null) {
               LanceTearEntity var4 = LanceTearEntity.create(var1, var3, this.lanceMuzzle(), false, null, null, 0.0F, var2);
               var1.addFreshEntity(var4);
               this.lanceEntranceTear = var4.getUUID();
            }
         }
      }
   }

   private boolean lanceOpenFar(ServerLevel var1, int var2) {
      Entity var3 = null;

      for (ServerLevel var5 : var1.getServer().getAllLevels()) {
         var3 = this.lanceTarget != null ? var5.getEntity(this.lanceTarget) : null;
         if (var3 != null) {
            break;
         }
      }

      RiftLanceBlockEntity var9 = this.lancePanel != null && var1.getBlockEntity(this.lancePanel) instanceof RiftLanceBlockEntity var10 ? var10 : null;
      if (var3 != null && var3.isAlive()) {
         ServerLevel var11 = (ServerLevel)var3.level();
         Vec3 var12 = var3.position().add(0.0, var3.getBbHeight() * 0.6, 0.0);
         if (Wards.covers(var11, var3.position().add(0.0, 0.1, 0.0), Wards.RIFTS)) {
            // 1.0.0: the Lance does not reach into a ward that keeps rifts out; the shot is refused and the ward takes no load
            this.lanceWarded = true;
            return false;
         }
         Vec3 var7 = orbitalSpot(var11, var3, var12);
         boolean orbital = var7 != null;
         if (var7 == null) {
            var7 = RiftLanceBlockEntity.findExitSpot(var11, var12);
         }
         if (var7 == null) {
            if (var9 != null) {
               var9.onLanceResult(false, "ui.riftwalk.lance.status.no_line", this.lanceTargetName);
            }

            return false;
         } else {
            LanceTearEntity var8 = LanceTearEntity.create(var11, var7, var12, true, this.lanceShooter, this.lanceTarget, this.lanceDamage, var2);
            if (this.lancePanel != null) {
               var8.reportTo(var1.dimension(), this.lancePanel);
            }

            var11.addFreshEntity(var8);
            for (UUID extra : this.lanceExtras) {
               Entity other = null;
               for (ServerLevel lv : var1.getServer().getAllLevels()) {
                  other = lv.getEntity(extra);
                  if (other != null) {
                     break;
                  }
               }
               if (other == null || !other.isAlive()) {
                  continue;
               }
               ServerLevel olv = (ServerLevel)other.level();
               if (Wards.covers(olv, other.position().add(0.0, 0.1, 0.0), Wards.RIFTS)) {
                  continue;      // 1.0.0: a warded creature is left alone, and the ward feels nothing
               }
               Vec3 aim = other.position().add(0.0, other.getBbHeight() * 0.6, 0.0);
               Vec3 from = orbitalSpot(olv, other, aim);
               if (from == null) {
                  from = RiftLanceBlockEntity.findExitSpot(olv, aim);
               }
               if (from != null) {
                  olv.addFreshEntity(LanceTearEntity.create(olv, from, aim, true, this.lanceShooter, extra, this.lanceDamage, var2));
               }
            }
            if (var9 != null) {
               var9.onLanceResult(true, orbital ? "ui.riftwalk.lance.status.opening_sky" : "ui.riftwalk.lance.status.opening", this.lanceTargetName);
            }

            return true;
         }
      } else {
         if (var9 != null) {
            var9.onLanceResult(false, "ui.riftwalk.lance.status.gone", this.lanceTargetName);
         }

         return false;
      }
   }

   /**
    * Orbital strike (2.103): if the target stands under a sky rift held open by a Spire, the far tear opens in the
    * sky straight above them, so the Lance comes down out of the rift. It sits two blocks under the rift's floor
    * but never more than 28 blocks over the target (the strike re-locks on targets within 32), and only if the
    * fall to the target is clear. Null when there is no such rift or no clear line; the strike then opens beside
    * the target as usual.
    */
   @Nullable
   private static Vec3 orbitalSpot(ServerLevel level, Entity target, Vec3 aim) {
      if (!RiftConfig.<Boolean>get(RiftConfig.LANCE_ORBITAL)) {
         return null;
      }
      SkyRifts.Rift[] hit = new SkyRifts.Rift[1];
      if (SkyRifts.under(SkyRifts.server(level), aim.x, aim.z, hit) < 0.35F || hit[0] == null) {
         return null;
      }
      double floor = SkyRifts.overhead(hit[0], aim.x, aim.z, 1.0);
      if (Double.isNaN(floor)) {
         floor = hit[0].y();
      }
      double y = Math.min(floor - 2.0, aim.y + 28.0);
      if (y < aim.y + 8.0) {
         return null;
      }
      Vec3 spot = new Vec3(aim.x, y, aim.z);
      BlockPos at = BlockPos.containing(spot);
      if (!level.isLoaded(at) || !level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
         return null;
      }
      BlockHitResult line = LanceTearEntity.clipSolid(level, spot, aim);
      return line.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? spot : null;
   }

   private void lanceShot(ServerLevel var1) {
      this.lanceShotAt = var1.getGameTime();
      if (this.lancePanel != null && var1.getBlockEntity(this.lancePanel) instanceof RiftLanceBlockEntity var2) {
         var2.onLanceResult(true, "ui.riftwalk.lance.status.fired", this.lanceTargetName);
      }

      Vec3 var4 = this.lanceMuzzle();
      var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_FIRE.get(), SoundSource.BLOCKS, 1.8F, 0.85F);
      CameraShakeManager.addCameraShake(new CameraShakeData(var1, 30, var4, 24.0F));
      this.sync();
   }

   private void endLance(ServerLevel var1, boolean var2) {
      if (this.lanceEntranceTear != null && var1.getEntity(this.lanceEntranceTear) instanceof LanceTearEntity var3 && var3.age() < var3.getFireAt()) {
         var3.collapse();
      }

      for (ServerLevel var9 : var1.getServer().getAllLevels()) {
         for (LanceTearEntity var6 : var9.getEntities(
            ModEntities.LANCE_TEAR.get(), var1x -> this.lanceTarget != null && this.lanceTarget.equals(var1x.getTargetId()) || var1x.getTargetId() != null && this.lanceExtras.contains(var1x.getTargetId())
         )) {
            if (var6.age() < var6.getFireAt()) {
               var6.collapse();
            }
         }
      }

      if (var2 && this.lanceCost > 0) {
         this.setEnergyStored(this.energy.getEnergyStored() + this.lanceCost);
         if (this.lancePanel != null && var1.getBlockEntity(this.lancePanel) instanceof RiftLanceBlockEntity var8) {
            // 1.0.0: say why, when it was a ward that turned the shot away
            var8.onLanceResult(false, this.lanceWarded ? "ui.riftwalk.lance.status.warded" : "ui.riftwalk.lance.status.aborted", this.lanceWarded ? this.lanceTargetName : "");
         }
      }

      this.lanceMode = false;
      this.lanceCost = 0;
      this.lanceEntranceTear = null;
   }

   private Vec3 gangwayArrival() {
      return Vec3.atBottomCenterOf(RiftProjectorMultiblock.at(this.getBlockPos(), this.getFacing(), 0, 3, -12)).add(0.0, 1.02, 0.0);
   }

   /** Ticks the beam takes from the lens to the rift point at the start of FIRING. */
   public static final int BEAM_LEAD = 6;

   private boolean openRifts(ServerLevel var1) {
      Vec3 var2 = this.findEntranceCenter(var1);
      ServerLevel var3 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var2 != null && var3 != null && this.target != null) {
         Direction var4 = this.getFacing();
         float var5 = var4.toYRot();
         boolean var6 = var3 != var1;
         var3.getChunk(BlockPos.containing(this.target));
         Vec3 var7 = standSpot(var3, this.target, this.target);
         Vec3 var8 = var7.add(0.0, RiftEntity.halfHeight(true) - 1.2, 0.0);
         Vec3 var9 = arrivalBeside(var3, var7, var4);
         Vec3 var10 = this.gangwayArrival();
         UUID var11 = UUID.randomUUID();
         RiftLinks.get(var1.getServer()).add(var11);
         StableRiftEntity var12 = StableRiftEntity.create(var1, var2, var5, false, var6, var11, var3.dimension(), var9, var5);
         var1.addFreshEntity(var12);
         var3.getChunk(BlockPos.containing(var8));
         StableRiftEntity var13 = StableRiftEntity.create(var3, var8, var5, true, var6, var11, var1.dimension(), var10, var4.getOpposite().toYRot());
         var3.addFreshEntity(var13);
         this.linkId = var11;
         this.entranceId = var12.getUUID();
         this.exitId = var13.getUUID();
         this.entranceCenter = var2;
         MagicManager.spawnParticles(var1, new ShockwaveParticleOptions(CYAN, -6.0F, true), var2.x, var2.y, var2.z, 1, 0.0, 0.0, 0.0, 0.0, true);
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 40, var2, 40.0F));
         Vec3 var14 = this.local(0.0, 6.5, -6.3);
         var1.playSound(null, var14.x, var14.y, var14.z, (SoundEvent)ModSounds.PROJECTOR_FIRE.get(), SoundSource.BLOCKS, 1.7F, 1.0F);
         var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)ModSounds.RIFT_OPEN.get(), SoundSource.BLOCKS, 1.6F, 1.0F);
         var3.playSound(null, var8.x, var8.y, var8.z, (SoundEvent)ModSounds.RIFT_OPEN.get(), SoundSource.BLOCKS, 1.6F, 0.9F);
         this.sync();
         return true;
      } else {
         this.setStatus(var2 == null ? "ui.riftwalk.projector.status.blocked" : "ui.riftwalk.projector.status.no_target");
         return false;
      }
   }

   private static Vec3 arrivalBeside(ServerLevel var0, Vec3 var1, Direction var2) {
      Vec3 var3 = Vec3.atLowerCornerOf(var2.getNormal());
      Vec3 var4 = Vec3.atLowerCornerOf(var2.getClockWise().getNormal());
      Vec3[] var5 = new Vec3[]{
         var3.scale(3.0),
         var3.scale(4.0),
         var3.scale(3.0).add(var4.scale(2.0)),
         var3.scale(3.0).subtract(var4.scale(2.0)),
         var4.scale(3.0),
         var4.scale(-3.0),
         var3.scale(-3.0)
      };

      for (Vec3 var9 : var5) {
         Vec3 var10 = nearFooting(var0, var1.add(var9), 4);
         if (var10 != null) {
            return var10;
         }
      }

      Vec3 var11 = var1.add(var3.scale(3.0));
      BlockPos var12 = var0.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(var11));
      return new Vec3(var11.x, var12.getY(), var11.z);
   }

   @Nullable
   private static Vec3 nearFooting(ServerLevel var0, Vec3 var1, int var2) {
      var0.getChunk(BlockPos.containing(var1));
      Vec3 var3 = new Vec3(var1.x, Math.floor(var1.y), var1.z);

      for (int var4 = 0; var4 <= var2; var4++) {
         for (int var5 = 1; var5 >= -1; var5 -= 2) {
            if (var4 != 0 || var5 != -1) {
               Vec3 var6 = var3.add(0.0, var4 * var5, 0.0);
               boolean var7 = var0.noCollision(new AABB(var6.x - 0.3, var6.y + 0.01, var6.z - 0.3, var6.x + 0.3, var6.y + 1.8, var6.z + 0.3))
                  && !var0.containsAnyLiquid(new AABB(var6.x - 0.3, var6.y + 0.01, var6.z - 0.3, var6.x + 0.3, var6.y + 1.8, var6.z + 0.3));
               boolean var8 = !var0.noCollision(new AABB(var6.x - 0.3, var6.y - 0.25, var6.z - 0.3, var6.x + 0.3, var6.y - 0.01, var6.z + 0.3));
               if (var7 && var8) {
                  return var6;
               }
            }
         }
      }

      return null;
   }

   private static Vec3 standSpot(ServerLevel var0, Vec3 var1, Vec3 var2) {
      var0.getChunk(BlockPos.containing(var1));
      Vec3 var3 = new Vec3(var1.x, Math.floor(var1.y), var1.z);

      for (int var4 = 0; var4 <= 12; var4++) {
         for (int var5 = -1; var5 <= 1; var5 += 2) {
            if (var4 != 0 || var5 != 1) {
               Vec3 var6 = var3.add(0.0, var4 * var5, 0.0);
               boolean var7 = var0.noCollision(new AABB(var6.x - 0.3, var6.y + 0.01, var6.z - 0.3, var6.x + 0.3, var6.y + 1.8, var6.z + 0.3));
               boolean var8 = !var0.noCollision(new AABB(var6.x - 0.3, var6.y - 0.25, var6.z - 0.3, var6.x + 0.3, var6.y - 0.01, var6.z + 0.3));
               if (var7 && var8) {
                  return var6;
               }
            }
         }
      }

      return var2;
   }

   private static Vec3 groundNear(ServerLevel var0, Vec3 var1, Vec3 var2) {
      var0.getChunk(BlockPos.containing(var1));

      for (int var3 = 0; var3 < 6; var3++) {
         Vec3 var4 = var1.add(0.0, var3, 0.0);
         if (var0.noCollision(new AABB(var4.x - 0.3, var4.y, var4.z - 0.3, var4.x + 0.3, var4.y + 1.8, var4.z + 0.3))) {
            return var4;
         }
      }

      return var2;
   }

   private void ensureEntrance(ServerLevel var1) {
      if (this.entranceId != null && this.entranceCenter != null && this.linkId != null) {
         if (var1.isLoaded(BlockPos.containing(this.entranceCenter))) {
            Entity var2 = var1.getEntity(this.entranceId);
            if (var2 == null || var2.isRemoved()) {
               ServerLevel var3 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
               if (var3 == null || this.target == null) {
                  return;
               }

               Direction var4 = this.getFacing();
               Vec3 var5 = standSpot(var3, this.target, this.target);
               Vec3 var6 = arrivalBeside(var3, var5, var4);
               StableRiftEntity var7 = StableRiftEntity.create(
                  var1, this.entranceCenter, var4.toYRot(), false, var3 != var1, this.linkId, var3.dimension(), var6, var4.toYRot()
               );
               var1.addFreshEntity(var7);
               this.entranceId = var7.getUUID();
               this.setChanged();
            }
         }
      }
   }

   private void closeRifts(ServerLevel var1) {
      if (this.linkId != null) {
         RiftLinks.get(var1.getServer()).remove(this.linkId);
      }

      if (this.entranceId != null && var1.getEntity(this.entranceId) instanceof StableRiftEntity var2) {
         var2.close();
      }

      ServerLevel var5 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var5 != null && this.exitId != null && var5.getEntity(this.exitId) instanceof StableRiftEntity var6) {
         var6.close();
      }

      if (this.entranceCenter != null) {
         MagicManager.spawnParticles(
            var1,
            new ShockwaveParticleOptions(CYAN, -5.0F, true),
            this.entranceCenter.x,
            this.entranceCenter.y,
            this.entranceCenter.z,
            1,
            0.0,
            0.0,
            0.0,
            0.0,
            true
         );
         var1.sendParticles(ParticleTypes.FLASH, this.entranceCenter.x, this.entranceCenter.y, this.entranceCenter.z, 1, 0.0, 0.0, 0.0, 0.0);
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 12, this.entranceCenter, 18.0F));
         var1.playSound(
            null, this.entranceCenter.x, this.entranceCenter.y, this.entranceCenter.z, (SoundEvent)ModSounds.RIFT_CLOSE.get(), SoundSource.BLOCKS, 1.5F, 1.0F
         );
      }

      this.linkId = null;
      this.entranceId = null;
      this.exitId = null;
   }

   /** 2.149 (review A2): the core in the bay, as an item, when the machine is broken (it used to vanish). */
   public ItemStack takeCoreForDrop() {
      if (this.hasCore && this.detonateAt == Long.MIN_VALUE && this.blastAt == Long.MIN_VALUE) {
         this.hasCore = false;
         return new ItemStack((net.minecraft.world.level.ItemLike)ModBlocks.TEMPORAL_CORE.get());
      }
      return ItemStack.EMPTY;
   }

   public void shutdownNow() {
      if (this.level instanceof ServerLevel var1 && this.linkId != null) {
         this.closeRifts(var1);
      }

      if (this.level != null && !this.level.isClientSide) {
         RiftProjectorMultiblock.removeStation(this.level, this.getBlockPos(), this.getFacing());
         RiftProjectorMultiblock.removeGhosts(this.level, this.getBlockPos(), this.getFacing());
         RiftProjectorMultiblock.removeCoils(this.level, this.getBlockPos(), this.getFacing());
      }

      this.state = RiftProjectorBlockEntity.State.IDLE;
      this.stateTicks = 0;
      this.entranceCenter = null;
   }

   public Vec3 local(double var1, double var3, double var5) {
      Direction var7 = this.getFacing();
      Vec3 var8 = Vec3.atLowerCornerOf(var7.getClockWise().getNormal());
      Vec3 var9 = Vec3.atLowerCornerOf(var7.getOpposite().getNormal());
      return Vec3.atBottomCenterOf(this.getBlockPos()).add(var8.scale(var1)).add(0.0, var3, 0.0).add(var9.scale(var5));
   }

   private void chargingEffects(ServerLevel var1) {
      BlockPos var2 = this.getBlockPos();
      Direction var3 = this.getFacing();
      Vec3 var4 = Vec3.atBottomCenterOf(var2);
      Vec3 var5 = this.local(0.0, 6.5, -6.3);
      float var6 = this.stateTicks / (float)this.chargeTicks();
      if (var6 < 0.3F) {
         for (int var7 = -1; var7 <= 1; var7 += 2) {
            for (int var8 = -1; var8 <= 1; var8 += 2) {
               if (var1.random.nextFloat() < 0.35F) {
                  Vec3 var9 = Vec3.atBottomCenterOf(RiftProjectorMultiblock.at(var2, var3, var7 * 3, 1, var8 * 4)).add(0.0, 0.9, 0.0);
                  var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var9.x, var9.y, var9.z, 2, 0.25, 0.5, 0.25, 0.05);
               }
            }
         }
      }

      if (var6 > 0.2F && var6 < 0.75F) {
         double var14 = (var6 - 0.2F) / 0.55F;

         for (int var19 = 0; var19 < 4; var19++) {
            Vec3 var10 = var14 < 0.3
               ? this.local(var1.random.nextBoolean() ? 1.3 : -1.3, var14 / 0.3 * 4.0, var1.random.nextBoolean() ? 3.25 : -3.25)
               : this.local((var1.random.nextDouble() - 0.5) * 2.4, 6.5 + (var1.random.nextDouble() - 0.5) * 2.2, 3.0 - (var14 - 0.3) / 0.7 * 7.0);
            var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var10.x, var10.y, var10.z, 1, 0.05, 0.1, 0.05, 0.02);
         }
      }

      if (var6 > 0.5F) {
         for (int var15 = 0; var15 < 2 + (int)(var6 * 10.0F); var15++) {
            double var18 = var1.random.nextDouble() * (float) (Math.PI * 2);
            double var20 = 3.0 + var1.random.nextDouble() * 3.0;
            Vec3 var12 = var5.add(Math.cos(var18) * var20, (var1.random.nextDouble() - 0.3) * 3.0, Math.sin(var18) * var20);
            Vec3 var13 = var5.subtract(var12).normalize();
            var1.sendParticles(ParticleTypes.END_ROD, var12.x, var12.y, var12.z, 0, var13.x, var13.y, var13.z, 0.3 + var6 * 0.6);
         }

         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var5.x, var5.y, var5.z, 3, 0.6, 0.4, 0.6, 0.1);
      }

      if (this.stateTicks == 2) {
         var1.playSound(null, var2, (SoundEvent)(this.lanceMode ? ModSounds.PROJECTOR_SPINUP : ModSounds.PROJECTOR_SPINUP_LONG).get(), SoundSource.BLOCKS, 1.3F, 1.0F);
         var1.playSound(null, var2, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.6F, 0.5F);
      }

      if (this.stateTicks == 80) {
         Vec3 var16 = this.local(0.0, 6.5, -0.15);
         var1.playSound(null, var16.x, var16.y, var16.z, (SoundEvent)ModSounds.PROJECTOR_PLASMA_IGNITE.get(), SoundSource.BLOCKS, 1.3F, 1.0F);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var16.x, var16.y, var16.z, 30, 0.5, 0.5, 0.9, 0.3);
      }

      if (this.stateTicks == 100) {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 14, this.local(0.0, 2.0, 0.0), 14.0F));
      }

      if (this.stateTicks == 150) {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 50, this.local(0.0, 2.0, 0.0), 18.0F));
      }

      if (this.stateTicks == 100) {
         Vec3 var17 = this.local(0.0, 6.5, -5.6);
         var1.playSound(null, var17.x, var17.y, var17.z, (SoundEvent)ModSounds.PROJECTOR_IRIS.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
      }
   }

   private static void visualLightning(ServerLevel var0, Vec3 var1) {
      if ((Boolean)RiftConfig.get(RiftConfig.LIGHTNING_EFFECTS)) {
         LightningBolt var2 = (LightningBolt)EntityType.LIGHTNING_BOLT.create(var0);
         if (var2 != null) {
            var2.moveTo(var1.x, var1.y, var1.z);
            var2.setVisualOnly(true);
            var0.addFreshEntity(var2);
         }
      }
   }

   private void setState(RiftProjectorBlockEntity.State var1) {
      this.state = var1;
      this.stateTicks = 0;
      if (var1 == RiftProjectorBlockEntity.State.IDLE && this.lanceMode) {
         this.lanceMode = false;
         this.lanceCost = 0;
         this.lanceEntranceTear = null;
      }

      if (var1 == RiftProjectorBlockEntity.State.IDLE) {
         this.cascade = false;
         this.cascadeArm = -1;
         this.tripped = false;
      }

      if (var1 != RiftProjectorBlockEntity.State.OPEN && var1 != RiftProjectorBlockEntity.State.FIRING) {
         this.overloadTicks = 0;
      }

      if (var1 != RiftProjectorBlockEntity.State.OPEN) {
         this.brownoutTicks = 0;
      }

      if (this.level != null) {
         this.level.updateNeighbourForOutputSignal(this.getBlockPos(), this.getBlockState().getBlock());

         for (BlockPos var3 : RiftProjectorMultiblock.platform(this.getBlockPos(), this.getFacing())) {
            BlockState var4 = this.level.getBlockState(var3);
            if (var4.is((Block)ModBlocks.RIFT_POWER_PORT.get())) {
               this.level.updateNeighbourForOutputSignal(var3, var4.getBlock());
            }
         }
      }

      this.refreshSignalPorts();
      if (this.level instanceof ServerLevel var5) {
         this.refreshLights(var5);
      }

      this.sync();
   }

   private void refreshLights(ServerLevel var1) {
      if (this.formed && !this.breakerOpen) {
         boolean var2 = this.state == RiftProjectorBlockEntity.State.OPEN
            || this.state == RiftProjectorBlockEntity.State.FIRING
            || this.state == RiftProjectorBlockEntity.State.CLOSING
            || this.state == RiftProjectorBlockEntity.State.CHARGING && this.stateTicks > 40;
         boolean var3 = this.state == RiftProjectorBlockEntity.State.OPEN
            || this.state == RiftProjectorBlockEntity.State.FIRING
            || this.state == RiftProjectorBlockEntity.State.CHARGING && this.stateTicks > 80;
         if (this.isBrownout()) {
            int var4 = this.brownoutTicks / 10 % 2 == 0 ? 2 : 7;
            RiftProjectorMultiblock.applyLights(var1, this.getBlockPos(), this.getFacing(), var1x -> var4);
         } else {
            RiftProjectorMultiblock.applyLights(var1, this.getBlockPos(), this.getFacing(), var2x -> {
               return switch (var2x) {
                  case WORK -> var2 ? 13 : 11;
                  case STATION -> var2 ? 11 : 10;
                  case GANGWAY -> var2 ? 12 : 8;
                  case UNDER_GANGWAY -> var2 ? 11 : 7;
                  case FLOOD -> var2 ? 15 : 9;
                  case BAY -> var3 ? 12 : 0;
                  default -> throw new MatchException(null, null);
               };
            });
         }
      } else {
         RiftProjectorMultiblock.removeLights(var1, this.getBlockPos(), this.getFacing());
      }
   }

   public int[] getPorts() {
      return this.ports;
   }

   private void scanPorts() {
      if (this.level != null) {
         ArrayList var1 = new ArrayList();

         for (int var2 = -4; var2 <= 4; var2++) {
            for (int var3 = -6; var3 <= 6; var3++) {
               BlockState var4 = this.level.getBlockState(RiftProjectorMultiblock.at(this.getBlockPos(), this.getFacing(), var2, -1, var3));
               int var5 = var4.is((Block)ModBlocks.RIFT_POWER_PORT.get())
                  ? 0
                  : (var4.is((Block)ModBlocks.RIFT_SIGNAL_PORT.get()) ? 2 : (RiftProjectorMultiblock.EXTRA_PLATFORM_BLOCKS.contains(var4.getBlock()) ? 1 : -1));
               if (var5 >= 0) {
                  var1.add(var5 << 8 | var2 + 4 << 4 | var3 + 6);
               }
            }
         }

         int[] var6 = ((java.util.List<Integer>)var1).stream().mapToInt(Integer::intValue).toArray();
         if (!Arrays.equals(var6, this.ports)) {
            this.ports = var6;
            this.sync();
         }
      }
   }

   public long getEstopUntil() {
      return this.estopUntil;
   }

   public boolean isEstopped() {
      return this.level != null && this.level.getGameTime() < this.estopUntil;
   }

   public void emergencyStop() {
      if (this.level instanceof ServerLevel var1) {
         if (!this.isEstopped()) {
            this.estopUntil = var1.getGameTime() + ((Integer)RiftConfig.get(RiftConfig.PROJECTOR_ESTOP_SECONDS)).intValue() * 20L;
            this.estopAt = var1.getGameTime();
            var1.playSound(null, this.getBlockPos(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.5F, 0.5F);
            var1.playSound(null, this.getBlockPos(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 2.0F, 0.5F);
            var1.playSound(null, this.getBlockPos(), (SoundEvent)ModSounds.PROJECTOR_BREAKER.get(), SoundSource.BLOCKS, 1.4F, 0.8F);
            if (this.cascade) {
               this.tripCascade(var1);
            } else if (this.isActive()) {
               this.shutDown();
            }

            this.status = "ui.riftwalk.projector.status.estop";
            this.refreshLights(var1);
            this.sync();
         }
      }
   }

   public boolean isBreakerOpen() {
      return this.breakerOpen;
   }

   public void refreshBreakers() {
      if (this.level instanceof ServerLevel var1) {
         boolean var11 = false;
         int[] var3 = new int[]{0, 1, 4, 5};

         label66:
         for (int var7 : var3) {
            for (int var8 = -4; var8 <= 4; var8++) {
               for (int var9 = -6; var9 <= 6; var9++) {
                  BlockState var10 = var1.getBlockState(RiftProjectorMultiblock.at(this.getBlockPos(), this.getFacing(), var8, var7, var9));
                  if (var10.is((Block)ModBlocks.RIFT_BREAKER.get()) && !(Boolean)var10.getValue(RiftBreakerBlock.ON)) {
                     var11 = true;
                     break label66;
                  }
               }
            }
         }

         if (this.linkTrip) {
            var11 = true;
         }

         if (var11 != this.breakerOpen) {
            this.breakerOpen = var11;
            if (var11) {
               if (!this.cascade) {
                  var1.playSound(null, this.getBlockPos(), (SoundEvent)ModSounds.PROJECTOR_BREAKER.get(), SoundSource.BLOCKS, 1.2F, 1.0F);
               }

               if (this.cascade) {
                  this.tripCascade(var1);
               } else if (this.isActive()) {
                  this.setStatus("ui.riftwalk.projector.status.breaker");
                  this.shutDown();
               }
            } else {
               var1.playSound(null, this.getBlockPos(), (SoundEvent)ModSounds.PROJECTOR_BREAKER.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
               if (this.status.equals("ui.riftwalk.projector.status.breaker") || this.status.equals("ui.riftwalk.projector.status.cascade_contained")) {
                  this.status = "";
               }
            }

            this.refreshLights(var1);
            this.sync();
         }
      }
   }

   public float fieldIntensity() {
      float var1 = this.stateTicks;

      return switch (this.state) {
         case IDLE -> 0.0F;
         case CHARGING -> 0.85F * Mth.clamp(var1 / (float)this.chargeTicks(), 0.0F, 1.0F);
         case FIRING -> 1.0F;
         case OPEN -> 0.78F + (this.isOverloading() ? 0.42F * this.overloadSeverity() : 0.0F);
         case CLOSING -> 0.78F * Math.max(0.0F, 1.0F - var1 / (float)CLOSE_TICKS);
      };
   }

   private void refreshSignalPorts() {
      if (this.level != null && !this.level.isClientSide) {
         int var1 = this.formed ? this.getComparatorSignal() : 0;

         for (BlockPos var3 : RiftProjectorMultiblock.platform(this.getBlockPos(), this.getFacing())) {
            BlockState var4 = this.level.getBlockState(var3);
            if (var4.is((Block)ModBlocks.RIFT_SIGNAL_PORT.get()) && (Integer)var4.getValue(RiftSignalPortBlock.POWER) != var1) {
               this.level.setBlock(var3, (BlockState)var4.setValue(RiftSignalPortBlock.POWER, var1), 3);
            }
         }
      }
   }

   public Component getDisplayName() {
      return Component.translatable("block.riftwalk.rift_projector");
   }

   public AbstractContainerMenu createMenu(int var1, Inventory var2, Player var3) {
      return new RiftProjectorMenu(var1, var2, this, this.data);
   }

   public void writeMenuData(ServerPlayer var1, RegistryFriendlyByteBuf var2) {
      var2.writeBlockPos(this.getBlockPos());
      List var3 = VisitedDimensions.destinationsFor(var1);
      var2.writeVarInt(var3.size());

      for (DimOption var5 : (java.lang.Iterable<DimOption>)(Object)(var3)) {
         DimOption.STREAM_CODEC.encode(var2, var5);
      }
   }

   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.getBlockPos(), this.getBlockState(), this.getBlockState(), 3);
      }
   }

   private void writeShared(CompoundTag var1) {
      var1.putBoolean("Pumps", this.pumpsOn);
      var1.putBoolean("BayOpen", this.bayOpen);
      var1.putBoolean("HasCore", this.hasCore);
      var1.putBoolean("CoreSafeA", this.coreSafeA);
      var1.putBoolean("CoreSafeB", this.coreSafeB);
      var1.putLong("DetonateAt", this.detonateAt);
      var1.putLong("BlastAt", this.blastAt);
      var1.putLong("BubbleAt", this.bubbleAt);
      var1.putLong("BubbleUntil", this.bubbleUntil);
      var1.putLong("BurstAt", this.burstAt);
      var1.putLong("EstopAt", this.estopAt);
      var1.putLong("ArcAt", this.arcAt);
      var1.putLong("ArcTo", this.arcTo);
      var1.putBoolean("Boil", this.boilOver);
      var1.putBoolean("CoilsOn", this.coilsOn);
      var1.putBoolean("LinkTrip", this.linkTrip);
      var1.putBoolean("Interlock", this.interlock);
      var1.putBoolean("Safe117", true);
      var1.putFloat("Coolant", this.coolant);
      var1.putFloat("CoilCharge", this.coilCharge);
      var1.putString("State", this.state.name());
      var1.putInt("StateTicks", this.stateTicks);
      var1.putString("Redstone", this.redstoneMode.name());
      var1.putBoolean("Formed", this.formed);
      var1.putString("Status", this.status);
      var1.putInt("OpenCost", this.openCost);
      var1.putBoolean("Overload", this.overloadTarget);
      var1.putBoolean("Breaker", this.breakerOpen);
      var1.putLong("EStop", this.estopUntil);
      var1.putInt("Brownout", this.brownoutTicks);
      var1.putFloat("Field", this.field);
      var1.putLong("RuptureUntil", this.ruptureUntil);
      var1.putLong("WreckAt", this.wreckAt);
      var1.putLong("WreckUntil", this.wreckUntil);
      var1.putBoolean("Surveyed", this.surveyed);
      if (this.surveyed) {
         var1.putByteArray("LandGrid", this.landGrid);
         var1.putByteArray("LandCol", this.landColumn);
         var1.putInt("LandFlags", this.landFlags);
         var1.putInt("LandShift", this.landShift);
         var1.putInt("LandFall", this.landFall);
      }

      var1.putInt("EnergyK", this.energy.getEnergyStored() / 1000);
      var1.putIntArray("Ports", this.ports);
      var1.putInt("KineticFe", this.kineticLastTick);
      var1.putInt("OverloadTicks", this.overloadTicks);
      var1.putBoolean("Cascade", this.cascade);
      var1.putFloat("CascadeOrigin", this.cascadeOrigin);
      var1.putBoolean("Tripped", this.tripped);
      var1.putLong("LanceShot", this.lanceShotAt);
      var1.putBoolean("LanceMode", this.lanceMode);
      if (this.targetDim != null && this.target != null) {
         var1.putString("TargetDim", this.targetDim.location().toString());
         var1.putDouble("TX", this.target.x);
         var1.putDouble("TY", this.target.y);
         var1.putDouble("TZ", this.target.z);
      }

      if (this.entranceCenter != null) {
         var1.putDouble("EX", this.entranceCenter.x);
         var1.putDouble("EY", this.entranceCenter.y);
         var1.putDouble("EZ", this.entranceCenter.z);
      }
   }

   private void readShared(CompoundTag var1) {
      // older saves have none of these: everything on and ready, as the machine behaved before
      this.pumpsOn = !var1.contains("Pumps") || var1.getBoolean("Pumps");
      this.bayOpen = var1.getBoolean("BayOpen");
      this.hasCore = var1.getBoolean("HasCore");
      this.coreSafeA = var1.getBoolean("CoreSafeA");
      this.coreSafeB = var1.getBoolean("CoreSafeB");
      this.detonateAt = var1.contains("DetonateAt") ? var1.getLong("DetonateAt") : Long.MIN_VALUE;
      this.blastAt = var1.contains("BlastAt") ? var1.getLong("BlastAt") : Long.MIN_VALUE;
      this.bubbleAt = var1.contains("BubbleAt") ? var1.getLong("BubbleAt") : Long.MIN_VALUE;
      this.bubbleUntil = var1.contains("BubbleUntil") ? var1.getLong("BubbleUntil") : Long.MIN_VALUE;
      this.burstAt = var1.contains("BurstAt") ? var1.getLong("BurstAt") : Long.MIN_VALUE;
      this.estopAt = var1.contains("EstopAt") ? var1.getLong("EstopAt") : Long.MIN_VALUE;
      this.arcAt = var1.contains("ArcAt") ? var1.getLong("ArcAt") : Long.MIN_VALUE;
      this.arcTo = var1.getLong("ArcTo");
      this.boilOver = var1.getBoolean("Boil");
      this.coilsOn = !var1.contains("CoilsOn") || var1.getBoolean("CoilsOn");
      this.linkTrip = var1.getBoolean("LinkTrip");
      // 2.117: one-time reset to interlock in (the old press-to-toggle BYPASS left it out unnoticed)
      this.interlock = !var1.contains("Safe117") || !var1.contains("Interlock") || var1.getBoolean("Interlock");
      this.coolant = var1.contains("Coolant") ? var1.getFloat("Coolant") : 1.0F;
      this.coilCharge = var1.contains("CoilCharge") ? var1.getFloat("CoilCharge") : 1.0F;
      try {
         this.state = RiftProjectorBlockEntity.State.valueOf(var1.getString("State"));
      } catch (IllegalArgumentException var4) {
         this.state = RiftProjectorBlockEntity.State.IDLE;
      }

      this.stateTicks = var1.getInt("StateTicks");
      if (var1.contains("LanceShot")) {
         this.lanceShotAt = var1.getLong("LanceShot");
      }

      this.lanceMode = var1.getBoolean("LanceMode");

      try {
         this.redstoneMode = RiftProjectorBlockEntity.RedstoneMode.valueOf(var1.getString("Redstone"));
      } catch (IllegalArgumentException var3) {
         this.redstoneMode = RiftProjectorBlockEntity.RedstoneMode.LEVEL;
      }

      this.formed = var1.getBoolean("Formed");
      this.status = var1.getString("Status");
      this.openCost = var1.getInt("OpenCost");
      this.overloadTarget = var1.getBoolean("Overload");
      this.breakerOpen = var1.getBoolean("Breaker");
      if (var1.contains("EStop")) {
         this.estopUntil = var1.getLong("EStop");
      }

      this.brownoutTicks = var1.getInt("Brownout");
      this.field = var1.getFloat("Field");
      if (var1.contains("RuptureUntil")) {
         this.ruptureUntil = var1.getLong("RuptureUntil");
      }

      this.wreckAt = var1.getLong("WreckAt");
      this.wreckUntil = var1.getLong("WreckUntil");
      this.surveyed = var1.getBoolean("Surveyed");
      this.landGrid = var1.getByteArray("LandGrid");
      this.landColumn = var1.getByteArray("LandCol");
      this.landFlags = var1.getInt("LandFlags");
      this.landShift = var1.getInt("LandShift");
      this.landFall = var1.getInt("LandFall");
      this.syncedEnergyK = var1.getInt("EnergyK");
      this.ports = var1.getIntArray("Ports");
      this.syncedKineticFe = var1.getInt("KineticFe");
      this.overloadTicks = var1.getInt("OverloadTicks");
      this.cascade = var1.getBoolean("Cascade");
      this.cascadeOrigin = var1.getFloat("CascadeOrigin");
      this.tripped = var1.getBoolean("Tripped");
      if (var1.contains("TargetDim")) {
         ResourceLocation var2 = ResourceLocation.tryParse(var1.getString("TargetDim"));
         this.targetDim = var2 == null ? null : ResourceKey.create(Registries.DIMENSION, var2);
         this.target = new Vec3(var1.getDouble("TX"), var1.getDouble("TY"), var1.getDouble("TZ"));
      } else {
         this.targetDim = null;
         this.target = null;
      }

      this.entranceCenter = var1.contains("EX") ? new Vec3(var1.getDouble("EX"), var1.getDouble("EY"), var1.getDouble("EZ")) : null;
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      this.writeShared(var1);
      var1.put("Energy", this.energy.serializeNBT(var2));
      var1.putInt("Layout", this.layout);
      var1.putBoolean("WreckApplied", this.wreckApplied);
      if (this.owner != null) {
         var1.putUUID("Owner", this.owner);
      }

      var1.put("Fuel", this.fuel.serializeNBT(var2));
      var1.putBoolean("LastPowered", this.lastPowered);
      if (this.linkId != null) {
         var1.putUUID("Link", this.linkId);
      }

      if (this.entranceId != null) {
         var1.putUUID("Entrance", this.entranceId);
      }

      if (this.exitId != null) {
         var1.putUUID("ExitRift", this.exitId);
      }

      var1.putInt("CascadeArm", this.cascadeArm);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.readShared(var1);
      if (var1.contains("Energy")) {
         this.energy.deserializeNBT(var2, var1.get("Energy"));
      }

      this.layout = var1.getInt("Layout");
      this.wreckApplied = var1.getBoolean("WreckApplied");
      this.owner = var1.hasUUID("Owner") ? var1.getUUID("Owner") : null;
      if (var1.contains("Fuel")) {
         this.fuel.deserializeNBT(var2, var1.getCompound("Fuel"));
      }

      this.lastPowered = var1.getBoolean("LastPowered");
      this.linkId = var1.hasUUID("Link") ? var1.getUUID("Link") : null;
      this.entranceId = var1.hasUUID("Entrance") ? var1.getUUID("Entrance") : null;
      this.exitId = var1.hasUUID("ExitRift") ? var1.getUUID("ExitRift") : null;
      if (this.state == RiftProjectorBlockEntity.State.CHARGING) {
         this.state = RiftProjectorBlockEntity.State.IDLE;
      }

      if (this.state == RiftProjectorBlockEntity.State.FIRING) {
         this.state = this.linkId != null ? RiftProjectorBlockEntity.State.OPEN : RiftProjectorBlockEntity.State.IDLE;
      }

      if (this.state == RiftProjectorBlockEntity.State.CLOSING) {
         this.state = RiftProjectorBlockEntity.State.IDLE;
      }

      this.cascadeArm = var1.contains("CascadeArm") ? var1.getInt("CascadeArm") : -1;
      if (this.state == RiftProjectorBlockEntity.State.IDLE) {
         this.cascade = false;
         this.cascadeArm = -1;
         this.tripped = false;
         this.lanceMode = false;
      }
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

   public enum RedstoneMode {
      LEVEL,
      PULSE,
      IGNORED;
   }

   public enum State {
      IDLE,
      CHARGING,
      FIRING,
      OPEN,
      CLOSING;
   }
}
