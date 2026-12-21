package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.client.ClientHooks;
import com.riftwalk.client.SpireClient;
import com.riftwalk.compat.AddonControls;
import com.riftwalk.compat.RiftCompat;
import com.riftwalk.compat.AddonControls.Want;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.compat.lac.LightsControls;
import com.riftwalk.machine.LinkHost.Channel;
import com.riftwalk.machine.RiftStructureBlock.Kind;
import com.riftwalk.machine.SkyRifts.Rift;
import com.riftwalk.network.SpirePayloads;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import com.riftwalk.travel.VisitedDimensions;
import io.redspace.ironsspellbooks.api.util.CameraShakeData;
import io.redspace.ironsspellbooks.api.util.CameraShakeManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredHolder;

public class RiftSpireBlockEntity extends BlockEntity implements LinkHost {
   public static final int PYLON = 6;
   public static final double CORE_Y = 65.1;
   public static final double PYLON_TOP = 30.0;
   public static final double MAST_RISE = 8.0;
   public static final int HALF = 6;
   public static final int RING_BLOCKS = 169;
   public static final int SEAL_TICKS = 160;
   public static final float LENGTH = 760.0F;
   public static final float WIDTH = 86.0F;
   public static final float EXIT_LENGTH = 520.0F;
   public static final float EXIT_WIDTH = 62.0F;
   private static final TagKey<Block> FLOOR = BlockTags.create(RiftWalkMod.id("machine_floor"));
   public static final float CHARGE_AT = 0.25F;
   public static final float FIRE_AT = 0.55F;
   public static final float TEAR_AT = 0.62F;
   private final RiftSpireBlockEntity.Buffer energy = new RiftSpireBlockEntity.Buffer(
      (Integer)RiftConfig.get(RiftConfig.SPIRE_CAPACITY), (Integer)RiftConfig.get(RiftConfig.SPIRE_MAX_INPUT)
   );
   private boolean formed;
   private boolean chunkForced;
   private int ringCount;
   private RiftSpireBlockEntity.State state = RiftSpireBlockEntity.State.IDLE;
   private int stateTicks;
   private float sealFrom = 1.0F;
   private float sealP = 1.0F;
   private float strain;
   private int overloadTicks;
   private int overloadLen = 1;
   private int burntTicks;
   private boolean panelOpen;
   private boolean overridePulled;
   // 3.6.4: the console's override guard (OVERRIDE_ARM) is up and on
   private boolean overrideArmed;
   // 2.111 start-up: charge the four pylons, then align the lens, then tear. Each firing spends the pylons and knocks
   // the lens out of line. The interlock refuses a start until both are done; nothing here punishes a mistake.
   // 2.149 (review B11): a newly built Spire starts cold. (Saves from before the start-up sequence still load as on.)
   private boolean pylonsOn = false;
   private float pylonCharge = 0.0F;
   private boolean aligned = false;
   private int alignTicks;
   private boolean wasReadyTone;
   // 2.113: the iris (the crown petals) must be open before the lens can be aligned or the tear started; TEAR pressed
   // while the last stage is still finishing arms the machine, and it starts by itself the moment it is ready
   private boolean irisOpen;
   private float iris;
   private boolean armedStart;
   // 2.118 start-up revamp. Six steps, three of them every run:
   //   PYLON (switch, stays on) -> PRIME (button: charges the pylons, 8 s) -> IRIS (switch) -> ALIGN (button: lens
   //   sweep, 5 s; needs charged pylons and an open iris) -> ARM (guarded switch; needs all of the above) -> TEAR.
   // A firing spends the charge, knocks the lens out and drops the arm, so PRIME, ALIGN and ARM are done again.
   private boolean priming;
   private boolean spireArmed;

   private boolean armOk() {
      return !this.manual || this.spireArmed || this.overridePulled;
   }

   private long lampTestUntil;
   private boolean manual;
   private int deadTicks;

   public boolean irisOpen() {
      return this.irisOpen || this.state != RiftSpireBlockEntity.State.IDLE;
   }

   private boolean irisOk() {
      return !this.manual || this.iris >= 1.0F;
   }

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

   private RiftSpireBlockEntity.State startupPrev = RiftSpireBlockEntity.State.IDLE;
   public static final int ALIGN_TICKS = 100;

   public float pylonCharge() {
      return this.pylonCharge;
   }

   /** 0 out of line, 0..1 while the alignment sweep runs, 1 aligned. */
   public float alignment(float partial) {
      return this.aligned ? 1.0F : (this.alignTicks > 0 ? Mth.clamp(1.0F - (this.alignTicks - partial) / ALIGN_TICKS, 0.0F, 0.99F) : 0.0F);
   }

   private void tickStartup(ServerLevel lv) {
      float k0 = this.pylonCharge;
      boolean manual = AddonControls.cc();
      this.manual = manual;
      float iris0 = this.iris;
      this.iris = Mth.clamp(this.iris + (this.irisOpen ? 1.0F / 40.0F : -1.0F / 40.0F), 0.0F, 1.0F);
      if ((iris0 < 1.0F) != (this.iris < 1.0F)) {
         this.sync();
      }
      if (this.armedStart && this.state == RiftSpireBlockEntity.State.IDLE) {
         if (!this.pylonsOn || this.breakerOff || !this.irisOpen || !this.aligned && this.alignTicks == 0) {
            this.armedStart = false;
         } else if (this.pylonCharge >= 1.0F && this.aligned && this.iris >= 1.0F) {
            this.armedStart = false;
            this.start(lv, null);
            if (this.state == RiftSpireBlockEntity.State.IDLE) {
               this.tellNear(this.status);
            }
         }
      }
      boolean wasRunning = this.startupPrev == RiftSpireBlockEntity.State.RUNUP || this.startupPrev == RiftSpireBlockEntity.State.OPEN;
      boolean running = this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN;
      if (wasRunning && !running && manual) {
         // 2.119: the moment a run stops (it used to wait for the seal to finish, and left PYLON and IRIS on), the whole
         // panel goes back to its start: pylons off and empty, iris shut, lens out of line, arm dropped. The consoles'
         // switches are moved to match, so the next start-up begins from step one.
         this.pylonsOn = false;
         this.pylonCharge = 0.0F;
         this.priming = false;
         this.irisOpen = false;
         this.aligned = false;
         this.alignTicks = 0;
         this.spireArmed = false;
         this.sync();
      }
      if (this.startupPrev == RiftSpireBlockEntity.State.IDLE && this.state != RiftSpireBlockEntity.State.IDLE && manual && !this.aligned) {
         // 2.118: fired through a misaligned lens (only possible with the override pulled): the tower takes the strain
         this.strain = Math.min(0.95F, this.strain + 0.3F);
         this.sync();
      }
      this.startupPrev = this.state;
      if (!manual) {
         // no console to run the procedure from: the machine sequences itself
         this.pylonsOn = true;
         this.aligned = true;
         this.priming = this.pylonCharge < 1.0F;
      }
      if (this.spireArmed && (this.pylonCharge < 1.0F || !this.aligned || this.iris < 1.0F || this.breakerOff) && this.state == RiftSpireBlockEntity.State.IDLE) {
         // something it was armed on has gone: the arm drops
         this.spireArmed = false;
         this.sync();
      }
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         if (manual && this.pylonsOn && this.breakerOff) {
            // 2.149 (review B6): PYLON was refused with the breaker off, but stayed on if the breaker went off afterwards
            this.pylonsOn = false;
            this.priming = false;
            this.tellNear("ui.riftwalk.spire.status.breaker");
            this.sync();
         }
         boolean feed = this.pylonsOn && this.priming && !this.breakerOff && this.formed && this.energy.getEnergyStored() > 0;
         if (this.energy.getEnergyStored() > 0) {
            this.deadTicks = 0;
         } else if (++this.deadTicks == 100 && manual && this.pylonsOn) {
            // the store has been empty for five seconds: the pylons drop out
            this.pylonsOn = false;
            this.priming = false;
            this.tellNear("ui.riftwalk.spire.status.no_power");
            this.sync();
         }
         if (this.priming && (!this.pylonsOn || this.pylonCharge >= 1.0F)) {
            this.priming = false;
         }
         // charged pylons hold their charge while PYLON stays on; switched off they bleed away
         this.pylonCharge = Mth.clamp(this.pylonCharge + (feed ? 1.0F / 160.0F : (this.pylonsOn && !this.breakerOff && this.energy.getEnergyStored() > 0 ? 0.0F : -1.0F / 400.0F)), 0.0F, 1.0F);
         if ((int)(k0 * 4.0F) != (int)(this.pylonCharge * 4.0F)) {
            if (this.pylonCharge > k0) {
               Vec3 at = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 30.0, 0.0);
               lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_CHARGE.get(), SoundSource.BLOCKS, 4.0F, 0.7F + 0.1F * (int)(this.pylonCharge * 4.0F));
            }
            this.sync();
         }
      }
      boolean tone = this.readyToStart();
      if (tone && !this.wasReadyTone) {
         Vec3 at = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 2.0, 0.0);
         lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_READY.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
      }
      this.wasReadyTone = tone;
      if (this.alignTicks > 0 && --this.alignTicks == 0) {
         this.aligned = true;
         Vec3 at = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 2.0, 0.0);
         lv.playSound(null, at.x, at.y, at.z, (SoundEvent)ModSounds.STARTUP_LOCK.get(), SoundSource.BLOCKS, 3.0F, 1.0F);
         this.sync();
      }
   }

   private float hatchShown;
   private float prevHatch;
   private float overrideShown;
   private float prevOverride;
   private long panelCloseAt;
   private int throttle;
   public static final float[] THROTTLE_POWER = new float[]{1.0F, 2.0F, 3.5F};
   public static final float[] THROTTLE_STRAIN = new float[]{1.0F, 2.5F, 6.0F};
   public static final float[] THROTTLE_SIZE = new float[]{1.0F, 1.15F, 1.35F};
   private boolean breakerOff;
   private float breakerShown;
   private float prevBreaker;
   public static final int BURNT_TICKS = 2400;
   private float doorShown;
   private float prevDoor;
   private int sealLen = 160;
   private long pressedAt = -1000L;
   private float leverShown;
   private float prevLever;
   @Nullable
   private ResourceKey<Level> targetDim;
   private int tx;
   private int tz;
   private double exitY;
   private boolean hasTarget;
   private String status = "ui.riftwalk.spire.status.ready";
   @Nullable
   private UUID owner;
   private int openAge;
   private final List<BlockPos> ports = new ArrayList();
   private int kinetic;
   private long receivedThisSecond;
   private long refusedSent;
   private long refusedAsked;
   private int inRate;
   @Nullable
   private BlockPos link;
   private boolean lastSignal;
   public static final int LINK_RANGE = 160;
   private final float[] rings = new float[8];
   private final float[] prevRings = new float[8];
   private double builtAt = Double.NaN;
   @Nullable
   private Boolean seenFormed;
   private static final Map<Level, Set<BlockPos>> LOADED = Collections.synchronizedMap(new WeakHashMap());
   private static final Function<Direction, BlockPos> BREAKER_CELL = var0 -> local(var0, -2, 1, 0);
   public static final int DESK_Z = 11;
   public static final double[][] BANKS = new double[][]{{6.9, 0.0}, {-6.9, 0.0}, {0.0, -6.9}, {2.0, 7.3}, {-2.0, 7.3}};
   public static final double LIFT_Z = 5.7;
   public static final double LIFT_FLOOR = 43.0;
   public static final double LIFT_RADIUS = 0.85;
   private boolean structureFresh;
   private static final Map<UUID, Long> COOLDOWN = new HashMap();
   public static final float OVERLOAD_HEAT = 0.35F;
   public static final float OVERLOAD_CRITICAL = 0.7F;
   private long burntAt = Long.MIN_VALUE;
   public static final float EMITTER_RISE = 2.9F;
   public static final int BUILD_TICKS = 160;
   private int clientPorts;

   public RiftSpireBlockEntity(BlockPos var1, BlockState var2) {
      super((BlockEntityType)ModBlockEntities.RIFT_SPIRE.get(), var1, var2);
   }

   public void onLoad() {
      super.onLoad();
      if (this.level != null) {
         RailShapes.register(this.level, this.worldPosition, this.getFacing());
         ModelBody.track(this, this::bodySpec);
         ((Set)LOADED.computeIfAbsent(this.level, var0 -> Collections.synchronizedSet(new HashSet()))).add(this.worldPosition.immutable());
      }
   }

   public void setRemoved() {
      super.setRemoved();
      if (this.level != null) {
         RailShapes.unregister(this.level, this.worldPosition, this.getFacing());
         Set var1 = (Set)LOADED.get(this.level);
         if (var1 != null) {
            var1.remove(this.worldPosition);
         }

         if (this.level instanceof ServerLevel var2) {
            SkyRifts.forget(var2, this.riftId());
            CreateHook.dropLinks(var2, this.worldPosition);
         }
      }
   }

   public void onChunkUnloaded() {
      super.onChunkUnloaded();
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
      }
   }

   private void placeConsoles(ServerLevel var1) {
      Direction var2 = this.getFacing();
      boolean var3 = AddonControls.cc();
      boolean var4 = AddonControls.lac();
      if (var3 == consolePedestals(var1, this.worldPosition, var2)
         && (var3 || var4) == labDesk(var1, this.worldPosition, var2)
         && (var3 && !var4) == breakerPedestal(var1, this.worldPosition, var2)) {
         for (Entry var6 : consoleCells(var2).entrySet()) {
            AddonControls.put(
               var1,
               this.worldPosition.offset((Vec3i)var6.getKey()),
               var3 ? Want.console((String)var6.getValue(), 30.0F, var2) : null,
               this.worldPosition,
               "spire",
               null
            );
         }

         for (Entry var10 : addonCells(var2).entrySet()) {
            BlockPos var7 = this.worldPosition.offset((Vec3i)var10.getKey());
            if (var1.getBlockState(var7).is((Block)ModBlocks.RIFT_STRUCTURE.get())) {
               var1.setBlock(var7, Blocks.AIR.defaultBlockState(), 18);
            }

            AddonControls.put(var1, var7, (Want)var10.getValue(), this.worldPosition, "spire", null);
         }
      } else {
         BlockPos var5 = this.worldPosition.offset((Vec3i)BREAKER_CELL.apply(var2));
         if (AddonControls.isAddon(var1.getBlockState(var5))) {
            var1.removeBlock(var5, false);
         }

         this.structureFresh = false;
      }
   }

   public static Map<BlockPos, Want> addonCells(Direction var0) {
      AttachFace var1 = AttachFace.FLOOR;
      AttachFace var2 = AttachFace.WALL;
      boolean var3 = AddonControls.cc();
      boolean var4 = AddonControls.lac();
      LinkedHashMap var5 = new LinkedHashMap();
      // 3.6.5 (owner: "somehow you have reversed the direction of the consoles on the Spire out side"): facing as before
      // 3.5.1 again (3.5.1 had turned them round)
      var5.put(local(var0, 0, 2, 11), AddonControls.lever("spire_desk", 10.0F, var0, var1, var0, RiftChannels.OPEN));
      var5.put(local(var0, -1, 2, 11), AddonControls.stop("spire", 10.0F, var0, RiftChannels.ESTOP));
      var5.put(local(var0, 1, 2, 11), var4 ? Want.lac(LightsControls.lamp("red"), var1, Direction.UP, RiftChannels.FAULT) : null);
      var5.put(
         (BlockPos)BREAKER_CELL.apply(var0),
         var4
            ? Want.lac(LightsControls.GEAR_SWITCH, var2, var0.getCounterClockWise(), RiftChannels.TRIP)
            : (var3 ? Want.console("spire_breaker", 30.0F, var0.getClockWise()) : null)
      );
      var5.put(local(var0, 1, 2, 0), var4 ? Want.lac(LightsControls.lamp("red"), var1, Direction.DOWN, RiftChannels.FAULT) : null);
      var5.put(local(var0, -1, 2, 0), var4 ? Want.lac(LightsControls.lamp("orange"), var1, Direction.DOWN, RiftChannels.RIFT_OPEN) : null);
      return var5;
   }

   public static BlockPos breakerCell(Direction var0) {
      return (BlockPos)BREAKER_CELL.apply(var0);
   }

   private void syncConsoles(ServerLevel var1) {
      if (ControllingConsoles.block() != null) {
         Direction var2 = this.getFacing();
         boolean var3 = this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN;
         float var4 = this.progress(0.0F);
         String var10000;
         if (this.overloading()) {
            var10000 = "OVERLOAD";
         } else {
            switch (this.state) {
               case RUNUP:
                  var10000 = ConsoleSync.pad(
                     var4 < 0.25F ? "SPOOLING" : (var4 < 0.55F ? "CHARGING" : (var4 < 0.62F ? "FIRING" : "TEARING")), Math.round(var4 * 100.0F) + "%"
                  );
                  break;
               case OPEN:
                  var10000 = "SKY OPEN";
                  break;
               case SEAL:
                  var10000 = "SEALING";
                  break;
               default:
                  var10000 = this.burntOut() ? "BURNT OUT" : "IDLE";
            }
         }

         String var5 = var10000;
         String var6 = this.overloading()
            ? ConsoleSync.pad("SEAL IN", this.overloadSecondsLeft() + "s")
            : (
               this.state == RiftSpireBlockEntity.State.OPEN
                  ? ConsoleSync.pad("STRAIN", Math.round(this.strainFraction() * 100.0F) + "%")
                  : (
                     this.burntOut()
                        ? ConsoleSync.pad("COOL IN", this.burntSecondsLeft() + "s")
                        : (
                           this.breakerOff
                              ? "BREAKER OFF"
                              : (
                                 !this.hasTarget
                                    ? "NO TARGET"
                                    : (
                                       this.energy.getEnergyStored() < this.energy.getMaxEnergyStored()
                                          ? "CHARGING UP"
                                          : (this.state == RiftSpireBlockEntity.State.IDLE ? "READY" : "")
                                    )
                              )
                        )
                  )
            );
         ConsoleSync.sync(var1, this.worldPosition.offset(local(var2, 0, 2, 11)), this.worldPosition, "spire_desk",
            Map.of("open", var3 ? 15 : 0, "throttle", this.throttle == 0 ? 0 : (this.throttle == 1 ? 8 : 15)),
            var5,
            ConsoleSync.pct("CHARGE", RiftChannels.level(this.energyFraction())),
            var6
         );
         com.riftwalk.compat.MachineLines.put(var1, this.worldPosition, "RIFT SPIRE", var5, ConsoleSync.pct("CHARGE", RiftChannels.level(this.energyFraction())), var6);
         ConsoleSync.sync(var1, this.worldPosition.offset(local(var2, -1, 1, 2)), this.worldPosition, "spire_control", Map.of("pylons", this.pylonsOn ? 15 : 0, "iris", this.irisOpen ? 15 : 0, "arm", this.spireArmed ? 15 : 0, "open", var3 ? 15 : 0)
         );
      }
   }

   public static Map<BlockPos, String> consoleCells(Direction var0) {
      LinkedHashMap var1 = new LinkedHashMap();
      var1.put(local(var0, 1, 1, 2), "spire_status");
      var1.put(local(var0, -1, 1, 2), "spire_control");
      return var1;
   }

   public static boolean breakerPedestal(BlockGetter var0, BlockPos var1, Direction var2) {
      BlockState var3 = var0.getBlockState(var1.offset(((BlockPos)BREAKER_CELL.apply(var2)).below()));
      return var3.is((Block)ModBlocks.RIFT_STRUCTURE.get()) && var3.getValue(RiftStructureBlock.KIND) == Kind.SOLID;
   }

   public static boolean labDesk(BlockGetter var0, BlockPos var1, Direction var2) {
      BlockState var3 = var0.getBlockState(var1.offset(local(var2, 0, 1, 11)));
      return var3.is((Block)ModBlocks.RIFT_STRUCTURE.get()) && var3.getValue(RiftStructureBlock.KIND) == Kind.SOLID;
   }

   public static boolean consolePedestals(BlockGetter var0, BlockPos var1, Direction var2) {
      BlockState var3 = var0.getBlockState(var1.offset(local(var2, 1, 0, 2)));
      return var3.is((Block)ModBlocks.RIFT_STRUCTURE.get()) && var3.getValue(RiftStructureBlock.KIND) == Kind.SOLID;
   }

   public static boolean isConsoleSpot(Level var0, BlockPos var1) {
      RiftSpireBlockEntity var2 = near(var0, var1);
      if (var2 != null && var2.formed) {
         BlockPos var3 = var1.subtract(var2.worldPosition);
         return consoleCells(var2.getFacing()).containsKey(var3) || addonCells(var2.getFacing()).containsKey(var3);
      } else {
         return false;
      }
   }

   @Nullable
   public static RiftSpireBlockEntity onRing(BlockGetter var0, BlockPos var1) {
      if (var0 instanceof Level var2) {
         Set var3 = (Set)LOADED.get(var2);
         if (var3 != null && !var3.isEmpty()) {
            synchronized (var3) {
               for (BlockPos var6 : (java.lang.Iterable<BlockPos>)(Object)(var3)) {
                  if (var1.getY() == var6.getY() - 1) {
                     int var7 = Math.abs(var1.getX() - var6.getX());
                     int var8 = Math.abs(var1.getZ() - var6.getZ());
                     if (isFloorOffset(var7, var8) && var2.getBlockEntity(var6) instanceof RiftSpireBlockEntity var9 && var9.formed) {
                        return var9;
                     }
                  }
               }

               return null;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static boolean isFloorOffset(int var0, int var1) {
      return var0 <= 6 && var1 <= 6;
   }

   private boolean inRing(BlockPos var1) {
      return var1.getY() != this.worldPosition.getY() - 1
         ? false
         : isFloorOffset(Math.abs(var1.getX() - this.worldPosition.getX()), Math.abs(var1.getZ() - this.worldPosition.getZ()));
   }

   private List<BlockPos> ringPositions() {
      ArrayList var1 = new ArrayList(169);
      BlockPos var2 = this.worldPosition.below();

      for (int var3 = -6; var3 <= 6; var3++) {
         for (int var4 = -6; var4 <= 6; var4++) {
            var1.add(var2.offset(var3, 0, var4));
         }
      }

      return var1;
   }

   public Vec3 toWorld(double var1, double var3, double var5) {
      Direction var7 = this.getFacing();
      Direction var8 = var7.getCounterClockWise();
      return new Vec3(
         this.worldPosition.getX() + 0.5 + var7.getStepX() * var5 + var8.getStepX() * var1,
         this.worldPosition.getY() + var3,
         this.worldPosition.getZ() + 0.5 + var7.getStepZ() * var5 + var8.getStepZ() * var1
      );
   }

   public boolean inLift(Entity var1) {
      if (this.state == RiftSpireBlockEntity.State.OPEN && !(this.openAmount(0.0F) < 0.6F) && !this.overloading()) {
         Vec3 var2 = this.toWorld(0.0, 0.0, 5.7);
         double var3 = var1.getX() - var2.x;
         double var5 = var1.getZ() - var2.z;
         double var7 = var1.getY() - this.worldPosition.getY();
         return var3 * var3 + var5 * var5 < 0.7225F && var7 > 42.8 && var7 < this.riftY() - this.worldPosition.getY() + 12.0;
      } else {
         return false;
      }
   }

   public Vec3 bank(int var1) {
      Direction var2 = this.getFacing();
      Direction var3 = var2.getCounterClockWise();
      double var4 = BANKS[var1][0];
      double var6 = BANKS[var1][1];
      return new Vec3(var2.getStepX() * var6 + var3.getStepX() * var4, 0.0, var2.getStepZ() * var6 + var3.getStepZ() * var4);
   }

   private static BlockPos local(Direction var0, int var1, int var2, int var3) {
      Direction var4 = var0.getCounterClockWise();
      return new BlockPos(var0.getStepX() * var3 + var4.getStepX() * var1, var2, var0.getStepZ() * var3 + var4.getStepZ() * var1);
   }

   private static List<BlockPos> solidCells(Direction var0) {
      ArrayList var1 = new ArrayList(1400);

      for (double[] var5 : BANKS) {
         for (int var6 = 0; var6 <= 5; var6++) {
            var1.add(local(var0, (int)Math.round(var5[0]), var6, (int)Math.round(var5[1])));
         }
      }

      for (int var7 = 57; var7 <= 63; var7++) {
         for (int var12 = -2; var12 <= 2; var12++) {
            for (int var16 = -2; var16 <= 2; var16++) {
               if (Math.abs(var12) + Math.abs(var16) <= 3) {
                  var1.add(new BlockPos(var12, var7, var16));
               }
            }
         }
      }

      for (int var8 = 0; var8 <= 4; var8++) {
         for (int var13 = -3; var13 <= 3; var13++) {
            for (int var17 = -3; var17 <= 3; var17++) {
               if (Math.abs(var13) + Math.abs(var17) <= 4 && (var13 != 0 || var8 != 0 || var17 != 0) && (var8 > 2 || !inRoom(var13, var17))) {
                  var1.add(local(var0, var13, var8, var17));
               }
            }
         }
      }

      for (int var9 = -1; var9 <= 1; var9++) {
         var1.add(local(var0, 2, 0, var9));
      }

      for (int var10 = 5; var10 <= 56; var10++) {
         for (int var14 = -2; var14 <= 2; var14++) {
            for (int var18 = -2; var18 <= 2; var18++) {
               if (inColumn(var14, var10, var18)) {
                  var1.add(new BlockPos(var14, var10, var18));
               }
            }
         }
      }

      for (int var11 = -1; var11 <= 1; var11 += 2) {
         for (int var15 = -1; var15 <= 1; var15 += 2) {
            for (int var19 = 0; var19 <= 2; var19++) {
               for (int var21 = -1; var21 <= 1; var21++) {
                  for (int var22 = -1; var22 <= 1; var22++) {
                     var1.add(new BlockPos(var11 * 6 + var21, var19, var15 * 6 + var22));
                  }
               }
            }

            for (int var20 = 3; var20 <= 30; var20++) {
               var1.add(new BlockPos(var11 * 6, var20, var15 * 6));
            }
         }
      }

      return var1;
   }

   private static boolean inRoom(int var0, int var1) {
      return Math.abs(var0) <= 2 && Math.abs(var1) <= 2 && (Math.abs(var0) != 2 || Math.abs(var1) != 2) || var0 == 0 && var1 >= 3;
   }

   private static List<BlockPos> lightCells(Direction var0) {
      return List.of(local(var0, 0, 2, 1), local(var0, 0, 2, -1));
   }

   private static double columnApothem(double var0) {
      return 2.6 - Math.max(0.0, var0 - 5.4) / 2.0 * 0.045;
   }

   private static boolean inColumn(int var0, int var1, int var2) {
      return Math.sqrt(var0 * var0 + var2 * var2) <= Math.max(1.42, columnApothem(var1 + 0.5) - 0.2);
   }

   private static List<BlockPos> catwalkCells(Direction var0) {
      ArrayList var1 = new ArrayList();
      HashSet var2 = new HashSet(ladderCells(var0).keySet());

      for (int var6 : new int[]{19, 31, 43}) {
         double var7 = columnApothem(var6) + 2.85;

         for (int var9 = -6; var9 <= 6; var9++) {
            for (int var10 = -6; var10 <= 6; var10++) {
               double var11 = Math.sqrt(var9 * var9 + var10 * var10);
               BlockPos var13 = new BlockPos(var9, var6 - 1, var10);
               if (var11 <= var7 && !inColumn(var9, var6 - 1, var10) && !var2.contains(var13)) {
                  var1.add(var13);
               }
            }
         }
      }

      return var1;
   }

   // 0.3.7.7: the catwalks' plates and rails are the cells the model's own plates and top rails pass through
   // (RailShapes, written by tools/gen_rail_shapes.py), each with the shape of what is drawn there. The stair-stepped
   // ring below (legacyCatwalkParts) is only the fallback for a missing table.
   private static Map<BlockPos, BlockState> catwalkParts(Direction var0) {
      java.util.List<RailShapes.Cell> cells = RailShapes.spire(var0);
      if (cells.isEmpty()) {
         return legacyCatwalkParts(var0);
      }

      LinkedHashMap<BlockPos, BlockState> out = new LinkedHashMap<>();
      BlockState plate = (BlockState)((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState().setValue(RiftStructureBlock.KIND, Kind.FLOOR);
      BlockState rail = (BlockState)plate.setValue(RiftStructureBlock.KIND, Kind.RAIL);
      java.util.Set<BlockPos> ladders = ladderCells(var0).keySet();

      for (RailShapes.Cell c : cells) {
         BlockPos p = new BlockPos(c.dx(), c.dy(), c.dz());
         if (!inColumn(c.dx(), c.dy(), c.dz()) && !ladders.contains(p)) {
            out.put(p, c.rail() ? rail : plate);
         }
      }

      return out;
   }

   private static Map<BlockPos, BlockState> legacyCatwalkParts(Direction var0) {
      LinkedHashMap var1 = new LinkedHashMap();
      BlockState var2 = (BlockState)((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState().setValue(RiftStructureBlock.KIND, Kind.FLOOR);
      BlockState var3 = (BlockState)var2.setValue(RiftStructureBlock.KIND, Kind.RAIL);

      for (BlockPos var6 : catwalkCells(var0)) {
         BlockState var7 = var2;
         BlockState var8 = var3;
         boolean var9 = false;
         double var10 = columnApothem(var6.getY() + 1) + 2.85;

         for (Direction var13 : Plane.HORIZONTAL) {
            int var14 = var6.getX() + var13.getStepX();
            int var15 = var6.getZ() + var13.getStepZ();
            if (Math.sqrt(var14 * var14 + var15 * var15) > var10) {
               var7 = (BlockState)var7.setValue(RiftStructureBlock.rail(var13), true);
               var8 = (BlockState)var8.setValue(RiftStructureBlock.rail(var13), true);
               var9 = true;
            }
         }

         var1.put(var6, var7);
         if (var9) {
            var1.put(var6.above(), var8);
         }
      }

      Direction var16 = var0.getCounterClockWise();

      for (int var17 = -1; var17 <= 1; var17++) {
         BlockPos var19 = local(var0, var17, 42, 4);
         BlockState var21 = (BlockState)var1.get(var19);
         if (var21 != null) {
            var1.put(var19, (BlockState)var21.setValue(RiftStructureBlock.rail(var0), false));
            BlockState var23 = (BlockState)var1.get(var19.above());
            if (var23 != null) {
               var23 = (BlockState)var23.setValue(RiftStructureBlock.rail(var0), false);
               boolean var26 = false;

               for (Direction var29 : Plane.HORIZONTAL) {
                  var26 |= var23.getValue(RiftStructureBlock.rail(var29));
               }

               if (var26) {
                  var1.put(var19.above(), var23);
               } else {
                  var1.remove(var19.above());
               }
            }
         }
      }

      for (int var18 = -1; var18 <= 1; var18++) {
         for (int var20 = 5; var20 <= 6; var20++) {
            BlockState var22 = var2;
            BlockState var25 = var3;
            boolean var27 = false;
            if (var18 == 1) {
               var22 = (BlockState)var22.setValue(RiftStructureBlock.rail(var16), true);
               var25 = (BlockState)var25.setValue(RiftStructureBlock.rail(var16), true);
               var27 = true;
            }

            if (var18 == -1) {
               var22 = (BlockState)var22.setValue(RiftStructureBlock.rail(var16.getOpposite()), true);
               var25 = (BlockState)var25.setValue(RiftStructureBlock.rail(var16.getOpposite()), true);
               var27 = true;
            }

            if (var20 == 6) {
               var22 = (BlockState)var22.setValue(RiftStructureBlock.rail(var0), true);
               var25 = (BlockState)var25.setValue(RiftStructureBlock.rail(var0), true);
               var27 = true;
            }

            BlockPos var28 = local(var0, var18, 42, var20);
            var1.put(var28, var22);
            if (var27) {
               var1.put(var28.above(), var25);
            }
         }
      }

      return var1;
   }

   private static Map<BlockPos, Direction> ladderCells(Direction var0) {
      LinkedHashMap var1 = new LinkedHashMap();
      Direction var2 = var0.getOpposite();

      for (int var3 = 0; var3 <= 4; var3++) {
         var1.put(new BlockPos(var2.getStepX() * 4, var3, var2.getStepZ() * 4), var0);
      }

      for (int var4 = 5; var4 <= 43; var4++) {
         var1.put(new BlockPos(var2.getStepX() * 3, var4, var2.getStepZ() * 3), var0);
      }

      return var1;
   }

   private static Map<BlockPos, BlockState> deckCells(Direction var0) {
      boolean var1 = AddonControls.cc();
      boolean var2 = AddonControls.lac();
      return deckCells(var0, var1, var1 || var2, var1 && !var2);
   }

   private static Map<BlockPos, BlockState> deckCells(Direction var0, boolean var1, boolean var2) {
      return deckCells(var0, var1, var2, var1);
   }

   private static Map<BlockPos, BlockState> deckCells(Direction var0, boolean var1, boolean var2, boolean var3) {
      LinkedHashMap var4 = new LinkedHashMap();
      BlockState var5 = ((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState();
      BlockState var6 = (BlockState)var5.setValue(RiftStructureBlock.KIND, Kind.DECK);
      Direction var7 = var0.getCounterClockWise();
      HashSet var8 = new HashSet(solidCells(var0));
      var8.addAll(ladderCells(var0).keySet());
      var8.add(BlockPos.ZERO);
      BlockState var9 = (BlockState)var5.setValue(RiftStructureBlock.rail(var0), true);

      for (int var10 = -1; var10 <= 1; var10++) {
         var4.put(local(var0, var10, 0, 11), var5);
         if (var2) {
            var4.put(local(var0, var10, 1, 11), var5);
         } else {
            var4.put(local(var0, var10, 1, 11), (BlockState)var9.setValue(RiftStructureBlock.KIND, Kind.DESK));
            var4.put(local(var0, var10, 2, 11), (BlockState)var9.setValue(RiftStructureBlock.KIND, var10 == 1 && !var2 ? Kind.LEVER : Kind.PANEL));
         }

         var4.put(local(var0, var10, 3, 11), (BlockState)var9.setValue(RiftStructureBlock.KIND, Kind.BOARD));
      }

      if (var1) {
         for (int var15 = -1; var15 <= 1; var15 += 2) {
            var4.put(local(var0, var15, 0, 2), var5);
         }
      }

      if (var3) {
         var4.put(((BlockPos)BREAKER_CELL.apply(var0)).below(), var5);
      }

      Direction var16 = var0.getCounterClockWise();

      for (int var11 = -1; var11 <= 1; var11++) {
         var4.put(
            local(var0, 2, 1, var11),
            (BlockState)((BlockState)var5.setValue(RiftStructureBlock.KIND, Kind.PANEL)).setValue(RiftStructureBlock.rail(var16), true)
         );
      }

      for (int var17 = -3; var17 <= 3; var17++) {
         for (int var12 = 9; var12 <= 12; var12++) {
            BlockPos var13 = local(var0, var17, 0, var12);
            if (!var4.containsKey(var13)) {
               BlockState var14 = var6;
               if (var17 == 3) {
                  var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var7), true);
               }

               if (var17 == -3) {
                  var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var7.getOpposite()), true);
               }

               if (var12 == 12) {
                  var14 = (BlockState)var14.setValue(RiftStructureBlock.rail(var0), true);
               }

               var4.put(var13, var14);
            }
         }
      }

      for (int var18 = -8; var18 <= 8; var18++) {
         for (int var19 = -8; var19 <= 8; var19++) {
            BlockPos var20 = new BlockPos(var18, 0, var19);
            if (Math.abs(var18) + Math.abs(var19) <= 11 && !var8.contains(var20) && !var4.containsKey(var20)) {
               var4.put(var20, var6);
            }
         }
      }

      return var4;
   }

   private static List<BlockPos> oldDeskCells(Direction var0) {
      ArrayList var1 = new ArrayList();

      for (int var2 = -1; var2 <= 1; var2++) {
         for (int var3 = 0; var3 <= 1; var3++) {
            var1.add(local(var0, var2, var3, 8));
         }
      }

      return var1;
   }

   private void placeStructure(ServerLevel var1) {
      BlockState var2 = ((RiftStructureBlock)ModBlocks.RIFT_STRUCTURE.get()).defaultBlockState();

      for (BlockPos var4 : solidCells(this.getFacing())) {
         setPart(var1, this.worldPosition.offset(var4), var2);
      }

      for (Entry var16 : catwalkParts(this.getFacing()).entrySet()) {
         setPart(var1, this.worldPosition.offset((Vec3i)var16.getKey()), (BlockState)var16.getValue());
      }

      for (Entry var17 : ladderCells(this.getFacing()).entrySet()) {
         BlockPos var5 = this.worldPosition.offset((Vec3i)var17.getKey());
         BlockState var6 = var1.getBlockState(var5);
         if (var6.canBeReplaced() || var6.is((Block)ModBlocks.RIFT_STRUCTURE.get())) {
            var1.setBlock(
               var5,
               (BlockState)((RiftLadderBlock)ModBlocks.RIFT_LADDER.get()).defaultBlockState().setValue(RiftLadderBlock.FACING, (Direction)var17.getValue()),
               18
            );
         }
      }

      Map var15 = deckCells(this.getFacing());

      for (BlockPos var21 : oldDeskCells(this.getFacing())) {
         BlockPos var24 = this.worldPosition.offset(var21);
         if (!var15.containsKey(var21) && var1.getBlockState(var24).is((Block)ModBlocks.RIFT_STRUCTURE.get())) {
            var1.setBlock(var24, Blocks.AIR.defaultBlockState(), 18);
         }
      }

      for (Entry var22 : (java.lang.Iterable<Entry>)(Object)(var15.entrySet())) {
         setPart(var1, this.worldPosition.offset((Vec3i)var22.getKey()), (BlockState)var22.getValue());
      }

      HashSet var20 = new HashSet(solidCells(this.getFacing()));
      var20.addAll(var15.keySet());
      var20.addAll(catwalkParts(this.getFacing()).keySet());
      var20.addAll(ladderCells(this.getFacing()).keySet());
      int var23 = 13;

      for (int var25 = 0; var25 <= 64; var25++) {
         int var7 = var25 <= 5 ? var23 : 7;

         for (int var8 = -var7; var8 <= var7; var8++) {
            for (int var9 = -var7; var9 <= var7; var9++) {
               BlockPos var10 = new BlockPos(var8, var25, var9);
               if (!var20.contains(var10)) {
                  BlockPos var11 = this.worldPosition.offset(var10);
                  BlockState var12 = var1.getBlockState(var11);
                  if (var12.is((Block)ModBlocks.RIFT_STRUCTURE.get()) || var12.is((Block)ModBlocks.RIFT_LADDER.get())) {
                     var1.setBlock(var11, Blocks.AIR.defaultBlockState(), 18);
                  }
               }
            }
         }
      }

      for (BlockPos var27 : lightCells(this.getFacing())) {
         BlockPos var28 = this.worldPosition.offset(var27);
         if (ModelBody.air(var1.getBlockState(var28))) {      // 0.3.7.16: a light takes its cell from a body block
            var1.setBlock(var28, ((RiftLightBlock)ModBlocks.RIFT_LIGHT.get()).defaultBlockState(), 3);
         }
      }

      this.structureFresh = true;
   }

   private static void setPart(ServerLevel var0, BlockPos var1, BlockState var2) {
      BlockState var3 = var0.getBlockState(var1);
      if (!var3.equals(var2)) {
         if (var3.canBeReplaced() || var3.is((Block)ModBlocks.RIFT_STRUCTURE.get())) {
            var0.setBlock(var1, var2, 18);
         }
      }
   }

   static void removeStructure(ServerLevel var0, BlockPos var1) {
      BlockState var2 = var0.getBlockState(var1);
      if (var2.hasProperty(RiftSpireBlock.FACING)) {
         Direction var10000 = (Direction)var2.getValue(RiftSpireBlock.FACING);
      }

      HashSet var4 = new HashSet();

      for (Direction var6 : Plane.HORIZONTAL) {
         var4.addAll(solidCells(var6));
         var4.addAll(catwalkParts(var6).keySet());
         var4.addAll(ladderCells(var6).keySet());
         var4.addAll(deckCells(var6, false, false).keySet());
         var4.addAll(deckCells(var6, true, true).keySet());
         var4.addAll(oldDeskCells(var6));
         var4.addAll(lightCells(var6));
      }

      for (Direction var12 : Plane.HORIZONTAL) {
         for (BlockPos var8 : consoleCells(var12).keySet()) {
            BlockPos var9 = var1.offset(var8);
            if (ControllingConsoles.isConsole(var0.getBlockState(var9))) {
               var0.removeBlock(var9, false);
            }
         }

         for (BlockPos var16 : addonCells(var12).keySet()) {
            BlockPos var18 = var1.offset(var16);
            if (AddonControls.isAddon(var0.getBlockState(var18))) {
               var0.removeBlock(var18, false);
            }
         }
      }

      for (BlockPos var13 : (java.lang.Iterable<BlockPos>)(Object)(var4)) {
         BlockPos var15 = var1.offset(var13);
         BlockState var17 = var0.getBlockState(var15);
         if (var17.is((Block)ModBlocks.RIFT_STRUCTURE.get()) || var17.is((Block)ModBlocks.RIFT_LADDER.get()) || var17.is((Block)ModBlocks.RIFT_LIGHT.get())) {
            var0.setBlock(var15, Blocks.AIR.defaultBlockState(), 18);
         }
      }
   }

   @Nullable
   public static RiftSpireBlockEntity near(Level var0, BlockPos var1) {
      Set var2 = (Set)LOADED.get(var0);
      if (var2 == null) {
         return null;
      }

      synchronized (var2) {
         for (BlockPos var5 : (java.lang.Iterable<BlockPos>)(Object)(var2)) {
            int var6 = var1.getX() - var5.getX();
            int var7 = var1.getY() - var5.getY();
            int var8 = var1.getZ() - var5.getZ();
            if (Math.abs(var6) <= 14
               && Math.abs(var8) <= 14
               && var7 >= 0
               && var7 <= 80
               && var0.getBlockEntity(var5) instanceof RiftSpireBlockEntity var9
               && var9.formed) {
               return var9;
            }
         }

         return null;
      }
   }

   /** 0.3.7.9: where the Spire's model stands, for the blocks that make all of it solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      return this.isFormed() ? new ModelBody.Spec(this.worldPosition, ModelBody.variant("rift_spire"), Math.round(-this.getFacing().toYRot())) : null;
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftSpireBlockEntity var3) {
      if (var0 instanceof ServerLevel var4) {
         ModelBody.ensure(var3, var3.bodySpec(), null);
         if (var0.getGameTime() % 20L == (var1.asLong() & 15L)) {
            var3.checkRing(var4);
         }

         var3.tickStartup(var4);
         CreateHook.links(var4, var3, "spire");
         if (var3.formed && var0.getGameTime() % 40L == (var1.asLong() >> 2 & 31L)) {
            var3.placeConsoles(var4);
         }

         if (var3.formed && var0.getGameTime() % 10L == 5L) {
            var3.syncConsoles(var4);
         }

         if (var0.getGameTime() % 20L == 0L) {
            var3.inRate = (int)(var3.receivedThisSecond / 20L);
            var3.receivedThisSecond = 0L;
         }

         if (var0.getGameTime() % 100L == (var1.asLong() >> 4 & 63L)) {
            var3.findLink(var4);
         }

         var3.holdChunk(var4, var3.state != RiftSpireBlockEntity.State.IDLE);
         var3.reportHeat(var4);
         float var5 = var3.beam(0.0F);
         if (var5 > 0.01F) {
            double var6 = var1.getY() + 71.2;
            double var8 = var6 + (var3.riftHeight() - 71.2) * var5;
            float var10 = var3.state == RiftSpireBlockEntity.State.OPEN ? 0.7F * (1.0F + 0.22F * var3.throttle) : 1.0F;
            BeamHazard.tick(var4, var1.getX() + 0.5, var1.getZ() + 0.5, var6, var8, 1.3 * var10, 3.5 * var10, var5);
         }

         if (var3.state == RiftSpireBlockEntity.State.IDLE) {
            if (var3.burntTicks > 0) {
               var3.burntTicks--;
               float var11 = var3.burntTicks / 2400.0F;
               if (var11 > 0.02F) {
                  SkyRifts.report(var4, var3.entrance(0.11F * var11));
                  ServerLevel var7 = var3.targetDim == null ? null : var4.getServer().getLevel(var3.targetDim);
                  if (var7 != null && var3.hasTarget) {
                     SkyRifts.report(var7, var3.exit(0.11F * var11));
                  }
               }

               if (var3.burntTicks % 100 == 0) {
                  var3.sync();
               }

               if (var3.burntTicks == 0) {
                  var3.forgetBoth(var4);
               }
            }

            if (var3.overridePulled && !var3.panelOpen && var0.getGameTime() % 100L == 0L) {
               var3.overridePulled = false;
               var3.sync();
            }
         }

         if (var3.panelOpen && var3.panelCloseAt > 0L && var0.getGameTime() >= var3.panelCloseAt) {
            var3.panelOpen = false;
            var3.panelCloseAt = 0L;
            Vec3 var12 = var3.toWorld(0.0, 1.8, -2.5);
            var0.playSound(null, var12.x, var12.y, var12.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
            var3.sync();
         }

         if (!var3.formed && (var3.state == RiftSpireBlockEntity.State.RUNUP || var3.state == RiftSpireBlockEntity.State.OPEN)) {
            var3.abort(var4, "ui.riftwalk.spire.status.unformed");
         }

         if (var3.formed || var3.state != RiftSpireBlockEntity.State.IDLE) {
            var3.stateTicks++;
            switch (var3.state) {
               case RUNUP:
                  var3.tickRunup(var4);
                  break;
               case OPEN:
                  var3.tickOpen(var4);
                  break;
               case SEAL:
                  if (var3.stateTicks >= var3.sealLen) {
                     var3.setState(
                        RiftSpireBlockEntity.State.IDLE,
                        !var3.status.endsWith("estop") && !var3.status.endsWith("breaker") ? "ui.riftwalk.spire.status.ready" : var3.status
                     );
                     var3.forgetBoth(var4);
                  }
            }

            float var13 = var3.openAmount(0.0F);
            if (var13 > 0.001F) {
               var3.report(var4, var13);
            }

            if (var0.getGameTime() % 20L == 0L) {
               var3.sync();
            }
         }
      }
   }

   private void checkRing(ServerLevel var1) {
      int var2 = 0;
      this.ports.clear();
      this.kinetic = 0;

      for (BlockPos var4 : this.ringPositions()) {
         BlockState var5 = var1.getBlockState(var4);
         if (var5.is(FLOOR)) {
            var2++;
            if (var5.is((Block)ModBlocks.RIFT_POWER_PORT.get())) {
               this.ports.add(var4);
            } else if ("rift_kinetic_port".equals(BuiltInRegistries.BLOCK.getKey(var5.getBlock()).getPath())) {
               this.kinetic++;
            }
         }
      }

      this.ringCount = var2;
      boolean var7 = var2 == 169;
      if (var7 && this.formed && !this.structureFresh) {
         this.placeStructure(var1);
      }

      if (var7 != this.formed) {
         this.formed = var7;
         BlockState var8 = this.getBlockState();
         if (var8.hasProperty(RiftSpireBlock.FORMED)) {
            var1.setBlock(this.worldPosition, (BlockState)var8.setValue(RiftSpireBlock.FORMED, var7), 3);
         }

         for (BlockPos var6 : this.ringPositions()) {
            var1.invalidateCapabilities(var6);
         }

         if (var7) {
            this.placeStructure(var1);
         } else {
            removeStructure(var1, this.worldPosition);
            this.structureFresh = false;
         }

         if (var7) {
            var1.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.5F);
            this.status = "ui.riftwalk.spire.status.ready";
         }

         this.sync();
      }
   }

   private int startupTicks() {
      return (Integer)RiftConfig.get(RiftConfig.SPIRE_STARTUP_SECONDS) * 20;
   }

   private void tickRunup(ServerLevel var1) {
      int var2 = this.startupTicks();
      float var3 = (float)(this.stateTicks - 1) / var2;
      float var4 = (float)this.stateTicks / var2;
      int var5 = Math.max(1, this.energy.getMaxEnergyStored() / var2);
      if (this.energy.getEnergyStored() < var5 && var4 < 0.62F) {
         this.abort(var1, "ui.riftwalk.spire.status.starved");
      } else {
         this.energy.set(this.energy.getEnergyStored() - var5);
         Vec3 var6 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 65.1, 0.0);
         if (var3 < 0.25F && var4 >= 0.25F) {
            var1.playSound(null, var6.x, var6.y, var6.z, (SoundEvent)ModSounds.SPIRE_CHARGE.get(), SoundSource.BLOCKS, 10.0F, 1.0F);
         }

         if (var3 < 0.55F && var4 >= 0.55F) {
            this.fire(var1, var6);
         }

         if (!(var3 < 0.62F) || !(var4 >= 0.62F) || this.prepareExit(var1)) {
            if (this.stateTicks >= var2) {
               this.openAge = 0;
               this.setState(RiftSpireBlockEntity.State.OPEN, "ui.riftwalk.spire.status.open");
            }
         }
      }
   }

   private void fire(ServerLevel var1, Vec3 var2) {
      var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)ModSounds.SPIRE_FIRE.get(), SoundSource.BLOCKS, 24.0F, 1.0F);

      try {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 25, Vec3.atCenterOf(this.worldPosition), 64.0F));
      } catch (Throwable var4) {
      }

      // 2.108.1: no vanilla flash / end-rod sprites here any more; they read as hard pixel squares over the smooth
      // strike the client draws
   }

   private boolean prepareExit(ServerLevel var1) {
      ServerLevel var2 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var2 != null && this.hasTarget) {
         this.snapToAnchor(var2);
         this.exitY = skyAbove(var2, this.tx, this.tz);
         return true;
      } else {
         this.abort(var1, "ui.riftwalk.spire.status.need_target");
         return false;
      }
   }

   private boolean snapToAnchor(ServerLevel var1) {
      BlockPos var2 = RiftAnchors.nearest(var1, this.tx, this.tz, 64);
      if (var2 == null) {
         return false;
      }

      this.tx = var2.getX();
      this.tz = var2.getZ();
      return true;
   }

   static void floatUp(LivingEntity var0, int var1) {
      MobEffectInstance var2 = var0.getEffect(MobEffects.SLOW_FALLING);
      if (var2 == null || var2.getDuration() < 40) {
         var0.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, true, false, false));
      }

      if (var0.isShiftKeyDown()) {
         var0.removeEffect(MobEffects.LEVITATION);
      } else {
         MobEffectInstance var3 = var0.getEffect(MobEffects.LEVITATION);
         if (var3 == null || var3.getAmplifier() != var1 || var3.getDuration() < 4) {
            var0.removeEffect(MobEffects.LEVITATION);
            var0.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 12, var1, true, false, false));
         }
      }
   }

   static double skyAbove(ServerLevel var0, int var1, int var2) {
      var0.getChunk(var1 >> 4, var2 >> 4);
      int var3 = var0.getMinBuildHeight() + var0.dimensionType().logicalHeight();
      if (!var0.dimensionType().hasCeiling()) {
         int var7 = var0.getHeight(Types.MOTION_BLOCKING, var1, var2);
         return Math.min(Math.max(var7 + 90, 200), var0.getMaxBuildHeight() + 30);
      }

      for (int var4 = var3 - 12; var4 > var0.getMinBuildHeight() + 8; var4--) {
         boolean var5 = true;

         for (int var6 = 0; var6 < 10 && var5; var6++) {
            var5 = var0.getBlockState(new BlockPos(var1, var4 - var6, var2)).isAir();
         }

         if (var5) {
            return var4 - 3;
         }
      }

      return var3 - 20;
   }

   private double riftY() {
      if (this.level == null) {
         return this.worldPosition.getY() + 150;
      } else {
         return this.level.dimensionType().hasCeiling()
            ? Math.min(this.worldPosition.getY() + 60, this.level.getMinBuildHeight() + this.level.dimensionType().logicalHeight() - 10)
            : Math.max(this.worldPosition.getY() + 100, Math.min(this.worldPosition.getY() + 160, this.level.getMaxBuildHeight() + 40));
      }
   }

   public float riftHeight() {
      return (float)(this.riftY() - this.worldPosition.getY());
   }

   private long riftId() {
      return this.worldPosition.asLong() * 31L + 7L;
   }

   public Rift entrance(float var1) {
      Direction var2 = this.getFacing();
      float var3 = this.overloadFraction();
      return new Rift(
         this.riftId(),
         this.worldPosition.getX() + 0.5,
         this.riftY(),
         this.worldPosition.getZ() + 0.5,
         var2.getClockWise().toYRot(),
         760.0F * THROTTLE_SIZE[this.throttle] * (1.0F + 0.12F * var3),
         86.0F * THROTTLE_SIZE[this.throttle] * (1.0F + 0.4F * var3),
         var1,
         this.openAge,
         false
      );
   }

   private Rift exit(float var1) {
      Direction var2 = this.getFacing();
      return new Rift(this.riftId() ^ 20823L, this.tx + 0.5, this.exitY, this.tz + 0.5, var2.getClockWise().toYRot(), 520.0F, 62.0F, var1, this.openAge, true);
   }

   private void report(ServerLevel var1, float var2) {
      SkyRifts.report(var1, this.entrance(var2));
      ServerLevel var3 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var3 != null && this.hasTarget) {
         SkyRifts.report(var3, this.exit(var2));
      }
   }

   private boolean tended(ServerLevel var1) {
      Vec3 var2 = Vec3.atBottomCenterOf(this.worldPosition);

      for (ServerPlayer var4 : var1.players()) {
         if (!var4.isSpectator() && var4.position().subtract(var2).horizontalDistanceSqr() < 25600.0) {
            return true;
         }
      }

      return false;
   }

   private void tickLift(ServerLevel var1) {
      if (this.state == RiftSpireBlockEntity.State.OPEN && !(this.openAmount(0.0F) < 0.6F) && !this.overloading()) {
         Vec3 var2 = this.toWorld(0.0, 0.0, 5.7);
         double var3 = this.riftY() + 12.0;
         AABB var5 = new AABB(var2.x - 1.2, this.worldPosition.getY() + 43.0 - 0.3, var2.z - 1.2, var2.x + 1.2, var3, var2.z + 1.2);

         for (Entity var7 : var1.getEntities((Entity)null, var5, var0 -> var0.isAlive() && !var0.isSpectator() && !var0.isPassenger())) {
            if (this.inLift(var7) && !(var7 instanceof Player var8 && var8.getAbilities().flying)) {
               var7.fallDistance = 0.0F;
               double var12 = var7.getY() - this.worldPosition.getY();
               if (var7 instanceof LivingEntity var10) {
                  floatUp(var10, (int)Mth.clamp(4.0 + (var12 - 43.0) / 7.0, 4.0, 17.0) + 2 * this.throttle);
                  if (!(var7 instanceof Player)) {
                     var7.setDeltaMovement(var7.getDeltaMovement().add((var2.x - var7.getX()) * 0.08, 0.0, (var2.z - var7.getZ()) * 0.08));
                     var7.hurtMarked = true;
                  }
               } else {
                  Vec3 var11 = var7.getDeltaMovement();
                  var7.setDeltaMovement((var2.x - var7.getX()) * 0.1, var11.y + (0.5 - var11.y) * 0.2, (var2.z - var7.getZ()) * 0.1);
                  var7.hurtMarked = true;
               }
            }
         }
      }
   }

   private void tickOpen(ServerLevel var1) {
      this.openAge++;
      this.tickLift(var1);
      if (this.overloading()) {
         float var2 = this.overloadFraction();
         this.overloadTicks--;
         this.overloadEscalates(var1, var2, this.overloadFraction());
         if (this.overloadTicks % (this.overloadTicks <= 200 ? 10 : 20) == 0) {
            Vec3 var3 = Vec3.atBottomCenterOf(this.worldPosition);
            var1.playSound(null, var3.x, var3.y + 4.0, var3.z, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 4.0F, 0.6F + 0.4F * this.overloadFraction());
            var1.playSound(null, var3.x, var3.y + 65.1, var3.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 8.0F, 0.5F + this.overloadFraction());
            if (this.overloadTicks % 100 == 0) {
               this.sync();
            }
         }

         if (this.overloadTicks <= 0) {
            this.rupture(var1);
            return;
         }
      }

      int var13 = (int)(((Integer)RiftConfig.get(RiftConfig.SPIRE_TAP)).intValue() * THROTTLE_POWER[this.throttle]);
      int var14 = this.energy.getEnergyStored();
      this.energy.set(var14 + var13);
      int var4 = var14 + var13 - this.energy.getEnergyStored();
      int var5 = this.energy.getEnergyStored();
      this.pushPower(var1);
      RiftProjectorBlockEntity var6 = this.linked();
      if (var6 != null) {
         int var7 = Math.min(this.energy.getEnergyStored(), var13);
         int var8 = var6.getEnergy().receiveEnergy(var7, false);
         if (var8 > 0) {
            this.energy.set(this.energy.getEnergyStored() - var8);
         }
      }

      var5 -= this.energy.getEnergyStored();
      int var16 = Math.max(0, var4 - var5);
      long var17 = Math.max(this.refusedSent, this.refusedAsked);
      this.refusedSent = this.refusedAsked = 0L;
      if (!this.overloading() && (Boolean)RiftConfig.get(RiftConfig.SPIRE_OVERLOADS) && this.tended(var1)) {
         float var10 = this.strainRate(var1, var16, var17);
         if (var10 > 0.0F) {
            this.strain += var10;
         } else {
            this.strain = Math.max(0.0F, this.strain - Math.max(3.0F, this.strainLimit() / 600.0F));
         }

         if (this.strain >= this.strainLimit()) {
            this.startOverload(var1);
         }
      }

      if (this.stateTicks % 80 == 1) {
         Vec3 var18 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 65.1, 0.0);
         var1.playSound(null, var18.x, var18.y, var18.z, (SoundEvent)ModSounds.SPIRE_HUM.get(), SoundSource.BLOCKS, 6.0F, 1.0F + 0.15F * this.throttle);
      }

      ServerLevel var19 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var19 != null && this.hasTarget) {
         long var11 = var1.getGameTime();
         if ((var11 & 1L) == 0L) {
            sweep(var1, var19, this.entrance(1.0F), this.exit(1.0F), var11);
         } else {
            sweep(var19, var1, this.exit(1.0F), this.entrance(1.0F), var11);
         }

         if (this.stateTicks % 1200 == 0) {
            COOLDOWN.values().removeIf(var2x -> var11 - var2x > 200L || var11 < var2x);
         }
      } else {
         this.beginSeal(var1);
      }
   }

   private static void sweep(ServerLevel var0, ServerLevel var1, Rift var2, Rift var3, long var4) {
      AABB var6 = new AABB(var2.centre(), var2.centre())
         .inflate(var2.length() / 2.0F + 4.0F, var2.length() * 0.04 + var2.width() * 0.2 + 8.0, var2.length() / 2.0F + 4.0F)
         .move(0.0, var2.length() * 0.015, 0.0);

      for (Entity var8 : var0.getEntities(
         (Entity)null,
         var6,
         var0x -> var0x.isAlive() && !var0x.isSpectator() && !var0x.isPassenger() && !var0x.isVehicle() && !(var0x instanceof EnderDragonPart)
      )) {
         double[] var9 = SkyRifts.locate(var2, var8.getBoundingBox().getCenter());
         if (var9 != null && !(var9[1] > 0.9)) {
            Long var10 = (Long)COOLDOWN.get(var8.getUUID());
            if (var10 == null || var4 - var10 >= 60L || var4 < var10) {
               carry(var0, var1, var8, var9[0], var3, var4);
            }
         }
      }
   }

   private static void carry(ServerLevel var0, ServerLevel var1, Entity var2, double var3, Rift var5, long var6) {
      COOLDOWN.put(var2.getUUID(), var6);
      Vec3 var8 = SkyRifts.axis(var5, Mth.clamp(var3, 0.15, 0.85));
      double var9 = 4.0;

      for (double var11 = 5.0; var11 <= 12.0; var9 = var11++) {
         BlockPos var13 = BlockPos.containing(var8.x, var8.y - var11 - 1.0, var8.z);
         if (!var1.getBlockState(var13).isAir() || !var1.getBlockState(var13.below()).isAir()) {
            break;
         }
      }

      Vec3 var19 = var8.add(0.0, -var9, 0.0);
      double var12 = Math.hypot(var19.x - var5.x(), var19.z - var5.z());
      if (var5.exit() && var12 < 8.0) {
         var19 = var19.add(var5.dir().scale(10.0));
      } else if (!var5.exit() && var12 < 14.0) {
         var19 = var19.add(var5.dir().scale(16.0));
      }

      if (var2 instanceof ServerPlayer var14 && !RiftCompat.canEnter(var14, var1, BlockPos.containing(var19))) {
         TimeBubble.bar(var14, Component.translatable("ui.riftwalk.spire.status.claimed"));
      } else {
         Vec3 var20 = var2.getDeltaMovement();
         Vec3 var15 = var2.position();
         var0.sendParticles(ParticleTypes.REVERSE_PORTAL, var15.x, var15.y + 1.0, var15.z, 40, 0.4, 0.6, 0.4, 0.3);
         var0.playSound(null, var15.x, var15.y, var15.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 2.0F, 0.6F);
         var1.getChunk(BlockPos.containing(var19));
         UUID var16 = var2.getUUID();
         Entity var17 = var2;
         if (var2.teleportTo(var1, var19.x, var19.y, var19.z, Set.of(), var2.getYRot(), var2.getXRot())) {
            Entity var18 = var1.getEntity(var16);
            if (var18 != null) {
               var17 = var18;
            }
         }

         COOLDOWN.put(var17.getUUID(), var6);
         var17.setDeltaMovement(var20.x, Math.min(var20.y, 0.0), var20.z);
         var17.hurtMarked = true;
         var17.fallDistance = 0.0F;
         if (var17 instanceof LivingEntity var21) {
            var21.removeEffect(MobEffects.LEVITATION);
            if (!var21.isFallFlying()) {
               var21.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0, false, true, true));
            }
         }

         var1.sendParticles(ParticleTypes.REVERSE_PORTAL, var19.x, var19.y + 1.0, var19.z, 60, 0.5, 0.8, 0.5, 0.35);
         var1.playSound(null, var19.x, var19.y, var19.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.NEUTRAL, 2.0F, 0.6F);
      }
   }

   private void findLink(ServerLevel var1) {
      BlockPos var2 = null;
      double var3 = Double.MAX_VALUE;
      int var5 = 10;
      int var6 = this.worldPosition.getX() >> 4;
      int var7 = this.worldPosition.getZ() >> 4;

      for (int var8 = var6 - var5; var8 <= var6 + var5; var8++) {
         for (int var9 = var7 - var5; var9 <= var7 + var5; var9++) {
            if (var1.hasChunk(var8, var9)) {
               for (Entry var11 : var1.getChunk(var8, var9).getBlockEntities().entrySet()) {
                  if (var11.getValue() instanceof RiftProjectorBlockEntity var12 && var12.isFormed()) {
                     double var15 = ((BlockPos)var11.getKey()).distSqr(this.worldPosition);
                     if (var15 < var3 && var15 <= 25600.0) {
                        var3 = var15;
                        var2 = ((BlockPos)var11.getKey()).immutable();
                     }
                  }
               }
            }
         }
      }

      if (!Objects.equals(var2, this.link)) {
         this.link = var2;
         this.sync();
      }
   }

   @Nullable
   private RiftProjectorBlockEntity linked() {
      return this.link != null
            && this.level != null
            && this.level.isLoaded(this.link)
            && this.level.getBlockEntity(this.link) instanceof RiftProjectorBlockEntity var1
            && var1.isFormed()
         ? var1
         : null;
   }

   public void click(ServerPlayer var1, Vec3 var2) {
      if (this.level instanceof ServerLevel var3) {
         Direction var15 = this.getFacing();
         Direction var5 = var15.getCounterClockWise();
         Vec3 var6 = var2.subtract(Vec3.atBottomCenterOf(this.worldPosition));
         double var7 = var6.x * var5.getStepX() + var6.z * var5.getStepZ();
         double var9 = var6.x * var15.getStepX() + var6.z * var15.getStepZ();
         boolean var11 = var9 > 10.2 && var9 < 11.6 && Math.abs(var7) < 1.6 && var6.y < 4.2;
         boolean var12 = var11 && var9 < 11.3 && var6.y < 3.15;
         boolean var13 = labDesk(var3, this.worldPosition, var15);
         boolean var14 = !AddonControls.isAddon(var3.getBlockState(this.worldPosition.offset((Vec3i)BREAKER_CELL.apply(var15))));
         if (var12 && var7 > 0.5 && !var13) {
            var3.playSound(null, var2.x, var2.y, var2.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 0.6F);
            if (this.state == RiftSpireBlockEntity.State.IDLE) {
               this.start(var3, var1);
            } else if (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN) {
               this.userSeal(var3, var1);
            }
         } else if (var12 && var7 < -0.6 && !var13) {
            var3.playSound(null, var2.x, var2.y, var2.z, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0F, 0.5F);
            this.pressedAt = var3.getGameTime();
            if (this.overloading()) {
               this.refuse(var3, var1);
            } else if (this.state != RiftSpireBlockEntity.State.RUNUP && this.state != RiftSpireBlockEntity.State.OPEN) {
               this.sync();
            } else {
               // 2.133: the stop button runs the regular shut-down (same length as closing it normally), not a 2.5 s snap
               this.beginSeal(var3);
            }
         } else if (var9 < -1.85 && var9 > -2.8 && Math.abs(var7) < 0.75 && var6.y > 0.9 && var6.y < 2.8) {
            this.panel(var3, var1, var2);
         } else if (var7 < -2.15 && var7 > -2.8 && Math.abs(var9) < 0.5 && var6.y > 1.0 && var6.y < 2.6 && var14) {
            this.breaker(var3, var2);
         } else if (var11 || screenSpot(var7, var9, var6.y)) {
            // 0.3.7.15 (owner: "move the Spire GUI. So it only does it at the outside console and the screens inside.
            // Not the entire body"): anywhere else on the Spire a click does nothing
            this.openScreen(var1, var12 && var7 <= 0.0 && var7 >= -0.6);
         }
      }
   }

   /** The two screens in the control room (the cells of {@link #consoleCells}): across, depth and height from the foot of the Spire's block. */
   private static boolean screenSpot(double across, double depth, double y) {
      return Math.abs(across) > 0.3 && Math.abs(across) < 1.7 && depth > 1.3 && depth < 2.7 && y > 0.8 && y < 3.2;
   }

   /**
    * Whether a click here on the Spire's body does anything: its outside console, its service panel, its breaker or
    * the screens inside. Worked out the same on both sides, so that elsewhere the click is left to whatever is in
    * hand (a block set against the Spire).
    */
   public boolean clickable(Vec3 var2) {
      Direction var15 = this.getFacing();
      Direction var5 = var15.getCounterClockWise();
      Vec3 var6 = var2.subtract(Vec3.atBottomCenterOf(this.worldPosition));
      double var7 = var6.x * var5.getStepX() + var6.z * var5.getStepZ();
      double var9 = var6.x * var15.getStepX() + var6.z * var15.getStepZ();
      return var9 > 10.2 && var9 < 11.6 && Math.abs(var7) < 1.6 && var6.y < 4.2
         || var9 < -1.85 && var9 > -2.8 && Math.abs(var7) < 0.75 && var6.y > 0.9 && var6.y < 2.8
         || var7 < -2.15 && var7 > -2.8 && Math.abs(var9) < 0.5 && var6.y > 1.0 && var6.y < 2.6
         || screenSpot(var7, var9, var6.y);
   }

   private void breaker(ServerLevel var1, Vec3 var2) {
      if (this.overloading()) {
         var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)ModSounds.PROJECTOR_BREAKER_TRIP.get(), SoundSource.BLOCKS, 1.2F, 1.3F);
         var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var2.x, var2.y, var2.z, 16, 0.15, 0.2, 0.15, 0.3);
      } else {
         this.setBreaker(var1, !this.breakerOff, var2);
      }
   }

   private void setBreaker(ServerLevel var1, boolean var2, Vec3 var3) {
      if (var2 != this.breakerOff) {
         this.breakerOff = var2;
         var1.playSound(
            null,
            var3.x,
            var3.y,
            var3.z,
            this.breakerOff ? (SoundEvent)ModSounds.PROJECTOR_BREAKER_TRIP.get() : (SoundEvent)ModSounds.PROJECTOR_BREAKER.get(),
            SoundSource.BLOCKS,
            1.2F,
            0.85F
         );
         if (this.breakerOff) {
            if (this.state != RiftSpireBlockEntity.State.RUNUP && this.state != RiftSpireBlockEntity.State.OPEN) {
               if (this.state == RiftSpireBlockEntity.State.IDLE) {
                  this.status = "ui.riftwalk.spire.status.breaker";
               }

               this.sync();
            } else {
               this.enterSeal(var1, 60, "ui.riftwalk.spire.status.breaker");
            }
         } else {
            if (this.state == RiftSpireBlockEntity.State.IDLE) {
               this.status = "ui.riftwalk.spire.status.ready";
            }

            this.sync();
         }

         if (this.level != null) {
            for (BlockPos var5 : this.ringPositions()) {
               this.level.invalidateCapabilities(var5);
            }
         }
      }
   }

   public int throttle() {
      return this.throttle;
   }

   public Level linkLevel() {
      return this.level;
   }

   public BlockPos linkPos() {
      return this.worldPosition;
   }

   public boolean linkAlive() {
      return !this.isRemoved() && this.formed && this.level != null && this.level.isLoaded(this.worldPosition);
   }

   public List<Channel> linkChannels() {
      return RiftChannels.SPIRE;
   }

   public boolean readyToStart() {
      return this.state == RiftSpireBlockEntity.State.IDLE
         && this.formed
         && !this.breakerOff
         && this.burntTicks <= 0
         && this.pylonCharge >= 1.0F
         && this.irisOk()
         && this.armOk()
         && this.aligned
         && this.hasTarget
         && this.targetDim != null
         && this.energy.getEnergyStored() >= this.energy.getMaxEnergyStored()
         && (Boolean)RiftConfig.get(RiftConfig.SPIRE_ENABLED);
   }

   public boolean liftRunning() {
      return this.state == RiftSpireBlockEntity.State.OPEN && !this.overloading() && this.openAmount(0.0F) >= 0.6F;
   }

   @Override
   public int linkSwitch(Channel var1) {
      // 2.149 (review B3): the breaker console's TRIP shows where the breaker really is
      return var1 == RiftChannels.TRIP ? (this.breakerOff ? 15 : 0) : -1;
   }

   public int linkOutput(Channel var1) {
      // 2.113: lamp test for a second and a half when the pylons are switched on
      if (this.level != null && this.level.getGameTime() < this.lampTestUntil && var1 != RiftChannels.ENERGY && var1 != RiftChannels.STRAIN
         && var1 != RiftChannels.LEVEL && var1 != RiftChannels.STATE) {
         return 15;
      }

      if (var1 == RiftChannels.CAPS_FULL) {
         // steady when charged, blinking while PRIME is charging them
         return this.pylonCharge >= 1.0F ? 15 : (this.priming && this.level != null && this.level.getGameTime() / 5L % 2L == 0L ? 15 : 0);
      }

      if (var1 == RiftChannels.ARMED) {
         return this.spireArmed ? 15 : 0;
      }

      if (var1 == RiftChannels.ALIGNED) {
         // steady when aligned, blinking while the sweep runs
         return this.aligned ? 15 : (this.alignTicks > 0 && this.alignTicks / 5 % 2 == 0 ? 15 : 0);
      }

      if (var1 == RiftChannels.READY) {
         return this.readyToStart() ? 15 : 0;
      }

      if (var1 == RiftChannels.CHARGING) {
         return this.state == RiftSpireBlockEntity.State.RUNUP ? 15 : 0;
      }

      if (var1 == RiftChannels.RIFT_OPEN) {
         return this.state == RiftSpireBlockEntity.State.OPEN ? 15 : 0;
      }

      if (var1 == RiftChannels.CLOSING) {
         return this.state == RiftSpireBlockEntity.State.SEAL ? 15 : 0;
      }

      if (var1 != RiftChannels.FAULT) {
         if (var1 == RiftChannels.OVERLOAD) {
            return this.overloading() ? 15 : 0;
         }

         if (var1 == RiftChannels.BURNT) {
            return this.burntOut() ? 15 : 0;
         }

         if (var1 == RiftChannels.BREAKER) {
            return this.breakerOff ? 15 : 0;
         }

         if (var1 == RiftChannels.LIFT) {
            return this.liftRunning() ? 15 : 0;
         }

         if (var1 == RiftChannels.ENERGY) {
            return RiftChannels.level(this.energyFraction());
         }

         if (var1 == RiftChannels.STRAIN) {
            return RiftChannels.level(this.strainFraction());
         }

         if (var1 == RiftChannels.LEVEL) {
            return this.throttle == 0 ? 0 : (this.throttle == 1 ? 7 : 15);
         }

         if (var1 == RiftChannels.STATE) {
            byte var10000;
            if (this.overloading()) {
               var10000 = 15;
            } else {
               switch (this.state) {
                  case IDLE:
                     var10000 = 0;
                     break;
                  case RUNUP:
                     var10000 = 5;
                     break;
                  case OPEN:
                     var10000 = 12;
                     break;
                  case SEAL:
                     var10000 = 3;
                     break;
                  default:
                     throw new MatchException(null, null);
               }
            }

            return var10000;
         } else {
            return 0;
         }
      } else {
         // 3.2 (owner: a breaker on or off is "just power off", not an alarm): the breaker off is its own lamp
         return !this.overloading() && !this.burntOut() && !this.status.endsWith("starved") && !this.status.endsWith("estop") ? 0 : 15;
      }
   }

   public void linkInput(Channel var1, int var2, int var3, long var4) {
      if (this.level instanceof ServerLevel var6) {
         Vec3 var9 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 1.0, 0.0);
         // 2.148 (bug screen): none of the start-up steps looked at whether the Spire had any power, so pylons lit and
         // charged and the iris ran on an empty store. Each is now refused without power
         boolean dead = this.state == RiftSpireBlockEntity.State.IDLE && (this.breakerOff || this.energy.getEnergyStored() <= 0);
         if (dead && var3 > 0 && (var1 == RiftChannels.PYLONS && !this.pylonsOn || var1 == RiftChannels.IRIS && !this.irisOpen
            || var2 == 0 && (var1 == RiftChannels.PRIME || var1 == RiftChannels.ALIGN))) {
            this.tellNear(this.breakerOff ? "ui.riftwalk.spire.status.breaker" : "ui.riftwalk.spire.status.no_power");
            var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
            this.sync();
            return;
         }
         if (var1 == RiftChannels.PYLONS) {
            if (var3 > 0 != this.pylonsOn) {
               this.pylonsOn = var3 > 0;
               if (this.pylonsOn) {
                  this.lampTestUntil = var6.getGameTime() + 30L;
               }
               var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, this.pylonsOn ? 1.2F : 0.8F);
               this.sync();
            }
         } else if (var1 == RiftChannels.PRIME) {
            if (var2 == 0 && var3 > 0 && this.state == RiftSpireBlockEntity.State.IDLE) {
               if (!this.pylonsOn || this.breakerOff) {
                  this.tellNear(this.breakerOff ? "ui.riftwalk.spire.status.breaker" : "ui.riftwalk.spire.status.need_pylon_power");
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
               } else if (this.pylonCharge < 1.0F && !this.priming) {
                  this.priming = true;
                  var6.playSound(null, var9.x, var9.y, var9.z, (SoundEvent)ModSounds.STARTUP_PUMP.get(), SoundSource.BLOCKS, 2.0F, 1.3F);
                  this.sync();
               }
            }
         } else if (var1 == RiftChannels.ARM) {
            if (var3 > 0 && !this.spireArmed && this.state == RiftSpireBlockEntity.State.IDLE) {
               String why = this.breakerOff ? "ui.riftwalk.spire.status.breaker" : (this.pylonCharge < 1.0F ? "ui.riftwalk.spire.status.need_pylons" : (this.iris < 1.0F ? "ui.riftwalk.spire.status.need_iris" : (!this.aligned ? "ui.riftwalk.spire.status.need_align" : null)));
               if (why != null) {
                  this.tellNear(why);
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
               } else {
                  this.spireArmed = true;
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
                  var6.playSound(null, var9.x, var9.y, var9.z, (SoundEvent)ModSounds.STARTUP_LOCK.get(), SoundSource.BLOCKS, 1.5F, 0.7F);
                  this.sync();
               }
            } else if (var3 == 0 && this.spireArmed && this.state == RiftSpireBlockEntity.State.IDLE) {
               this.spireArmed = false;
               this.sync();
            }
         } else if (var1 == RiftChannels.IRIS) {
            if (var3 > 0 != this.irisOpen && this.state == RiftSpireBlockEntity.State.IDLE) {
               this.irisOpen = var3 > 0;
               var6.playSound(null, var9.x, var9.y + 60.0, var9.z, (SoundEvent)ModSounds.STARTUP_IRIS.get(), SoundSource.BLOCKS, 8.0F, this.irisOpen ? 1.0F : 0.85F);
               var6.playSound(null, var9.x, var9.y, var9.z, (SoundEvent)ModSounds.STARTUP_IRIS.get(), SoundSource.BLOCKS, 1.0F, this.irisOpen ? 1.0F : 0.85F);
               var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, this.irisOpen ? 1.2F : 0.8F);
               if (!this.irisOpen && this.alignTicks > 0) {
                  this.alignTicks = 0;
               }
               this.sync();
            }
         } else if (var1 == RiftChannels.COURIER) {
            if (var2 == 0 && var3 > 0) {
               this.courierSend(var6);
            }
         } else if (var1 == RiftChannels.ALIGN) {
            if (var2 == 0 && var3 > 0 && this.state == RiftSpireBlockEntity.State.IDLE && !this.aligned && this.alignTicks == 0 && (this.iris < 1.0F || this.pylonCharge < 1.0F)) {
               this.tellNear(this.pylonCharge < 1.0F ? "ui.riftwalk.spire.status.need_pylons" : "ui.riftwalk.spire.status.need_iris");
               var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
            } else if (var2 == 0 && var3 > 0 && this.state == RiftSpireBlockEntity.State.IDLE && !this.aligned && this.alignTicks == 0 && !this.breakerOff) {
               this.alignTicks = ALIGN_TICKS;
               var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.SPYGLASS_USE, SoundSource.BLOCKS, 2.0F, 0.7F);
               var6.playSound(null, var9.x, var9.y + 60.0, var9.z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 6.0F, 1.6F);
               this.sync();
            }
         } else if (var1 == RiftChannels.OPEN) {
            if (var3 == 0) {
               this.armedStart = false;
            }
            if (var2 == 0 && var3 > 0) {
               if (false && this.state == RiftSpireBlockEntity.State.IDLE
                  && this.pylonsOn && !this.breakerOff && this.irisOpen && (this.aligned || this.alignTicks > 0)
                  && (this.pylonCharge < 1.0F || !this.aligned || this.iris < 1.0F)) {
                  // everything is switched on and only finishing: arm, and start the moment it is ready
                  this.armedStart = true;
                  this.tellNear("ui.riftwalk.spire.status.armed");
               } else if (this.state == RiftSpireBlockEntity.State.IDLE) {
                  this.start(var6, null);
                  if (this.state == RiftSpireBlockEntity.State.IDLE) {
                     this.tellNear(this.status);
                  }
               }
            } else if (var3 == 0 && var4 > 30L && (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN)) {
               this.userSeal(var6, null);
            }
         } else if (var1 == RiftChannels.OVERRIDE_ARM) {
            this.overrideArmed = var3 > 0;
         } else if (var1 == RiftChannels.OVERRIDE) {
            // 3.6.4: the overload override from a console (the Spire's breaker console, and its copy in a control room)
            if (var2 == 0 && var3 > 0) {
               if (!this.overloading()) {
                  this.tellNear("ui.riftwalk.spire.status.override_idle");
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
               } else if (!this.overrideArmed) {
                  this.tellNear("ui.riftwalk.spire.status.override_arm");
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.7F);
               } else {
                  var6.playSound(null, var9.x, var9.y, var9.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6F, 1.6F);
                  this.overloadTicks = 0;
                  this.strain = 0.0F;
                  this.enterSeal(var6, 60, "ui.riftwalk.spire.status.override");
                  com.riftwalk.RiftWalkMod.LOGGER.info("Spire at {}: overload override from a console", this.worldPosition.toShortString());
               }
            }
         } else if (var1 == RiftChannels.ESTOP) {
            if (var2 == 0 && var3 > 0) {
               this.pressedAt = var6.getGameTime();
               if (this.overloading()) {
                  this.refuse(var6, null);
               } else if (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN) {
                  this.aligned = !this.manual;
                  this.beginSeal(var6);
               }
            }
         } else if (var1 == RiftChannels.TRIP) {
            if (this.overloading()) {
               this.refuse(var6, null);
            } else {
               this.setBreaker(var6, var3 > 0, var9);
            }
         } else if (var1 == RiftChannels.THROTTLE) {
            int var8 = var3 <= 4 ? 0 : (var3 <= 10 ? 1 : 2);
            if (var8 == this.throttle) {
               return;
            }

            if (this.overloading()) {
               this.refuse(var6, null);
               return;
            }

            this.throttle = var8;
            var6.playSound(
               null,
               var9.x,
               var9.y + 1.0,
               var9.z,
               var8 > 0 ? (SoundEvent)ModSounds.PROJECTOR_SURGE.get() : SoundEvents.BEACON_DEACTIVATE,
               SoundSource.BLOCKS,
               1.5F,
               0.8F + 0.2F * var8
            );
            this.sync();
         }
      }
   }

   public boolean breakerOff() {
      return this.breakerOff;
   }

   public float meter(float var1) {
      return switch (this.state) {
         case IDLE -> this.burntOut() ? 0.0F : this.energyFraction();
         case RUNUP -> Mth.clamp(this.progress(var1) / 0.55F, 0.0F, 1.0F);
         case OPEN -> 1.0F;
         case SEAL -> this.charge(var1);
      };
   }

   public float breakerHandle(float var1) {
      return Mth.lerp(var1, this.prevBreaker, this.breakerShown);
   }

   private void panel(ServerLevel var1, ServerPlayer var2, Vec3 var3) {
      if (this.panelOpen && (!var2.isShiftKeyDown() || this.overridePulled)) {
         if (this.overridePulled) {
            this.panelOpen = false;
            var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F);
            this.sync();
         } else {
            this.overridePulled = true;
            this.panelCloseAt = var1.getGameTime() + 30L;
            var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6F, 1.6F);
            var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 0.4F);
            if (this.overloading()) {
               this.overloadTicks = 0;
               this.strain = 0.0F;
               this.enterSeal(var1, 60, "ui.riftwalk.spire.status.override");
            } else if (this.state != RiftSpireBlockEntity.State.RUNUP && this.state != RiftSpireBlockEntity.State.OPEN) {
               this.sync();
            } else {
               this.enterSeal(var1, 60, "ui.riftwalk.spire.status.override");
            }
         }
      } else {
         this.panelOpen = !this.panelOpen;
         var1.playSound(
            null, var3.x, var3.y, var3.z, this.panelOpen ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.8F
         );
         this.sync();
      }
   }

   private float strainRate(ServerLevel var1, int var2, long var3) {
      float var5 = Math.max(1, (Integer)RiftConfig.get(RiftConfig.SPIRE_TAP));
      float var6 = 0.12F * Mth.clamp(var2 / (var5 * THROTTLE_POWER[this.throttle]), 0.0F, 1.0F) + 0.6F * Mth.clamp((float)var3 / var5, 0.0F, 2.0F);
      if (var6 <= 0.001F) {
         return 0.0F;
      }

      float var7 = THROTTLE_STRAIN[this.throttle];
      if (var1.isThundering()) {
         var7 *= 1.3F;
      }

      if (this.openAge > 12000) {
         var7 *= 1.25F;
      }

      double var8 = Math.hypot(this.tx - this.worldPosition.getX(), this.tz - this.worldPosition.getZ());
      var7 *= 1.0F + (float)Math.min(0.3, var8 / 200000.0 * 0.3);
      if (this.targetDim != null && (this.targetDim.equals(Level.NETHER) || this.targetDim.equals(Level.END))) {
         var7 *= 1.15F;
      }

      return var6 * var7;
   }

   private float strainLimit() {
      return Math.max(1, (Integer)RiftConfig.get(RiftConfig.SPIRE_OVERLOAD_AFTER) * 20);
   }

   public float strainFraction() {
      return this.overloading() ? 1.0F : Mth.clamp(this.strain / this.strainLimit(), 0.0F, 1.0F);
   }

   public boolean overloading() {
      return this.overloadTicks > 0;
   }

   public float overloadFraction() {
      return this.overloading() ? 1.0F - (float)this.overloadTicks / Math.max(1, this.overloadLen) : 0.0F;
   }

   public int overloadSecondsLeft() {
      return (this.overloadTicks + 19) / 20;
   }

   public int burntSecondsLeft() {
      return (this.burntTicks + 19) / 20;
   }

   private void userSeal(ServerLevel var1, @Nullable ServerPlayer var2) {
      if (this.overloading()) {
         this.refuse(var1, var2);
      } else {
         this.beginSeal(var1);
      }
   }

   private void refuse(ServerLevel var1, @Nullable ServerPlayer var2) {
      Vec3 var3 = Vec3.atCenterOf(this.worldPosition);
      var1.playSound(null, var3.x, var3.y + 1.0, var3.z, (SoundEvent)SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 2.0F, 0.5F);
   }

   private void overloadEscalates(ServerLevel var1, float var2, float var3) {
      Vec3 var4 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 61.1F, 0.0);
      int var5 = (int)Mth.lerp(var3, 90.0F, 28.0F);
      if (this.overloadTicks % var5 == 0) {
         var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_CREAK.get(), SoundSource.BLOCKS, 5.0F + 4.0F * var3, 0.55F + 0.35F * var3);
      }

      for (float var9 : new float[]{0.35F, 0.7F}) {
         if (var2 < var9 && var3 >= var9) {
            int var10 = (int)(var1.getGameTime() & 3L);
            Vec3 var11 = Vec3.atBottomCenterOf(this.worldPosition).add(var10 != 1 && var10 != 2 ? -6 : 6, 38.0, var10 >= 2 ? 6 : -6);
            var1.playSound(null, var11.x, var11.y, var11.z, (SoundEvent)ModSounds.PROJECTOR_COIL_BURST.get(), SoundSource.BLOCKS, 8.0F, 0.8F);
            var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_STRAIN.get(), SoundSource.BLOCKS, 8.0F, 0.6F);
            var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var11.x, var11.y, var11.z, 60, 0.8, 0.8, 0.8, 0.4);
            var1.sendParticles(ParticleTypes.LARGE_SMOKE, var11.x, var11.y, var11.z, 20, 0.5, 0.5, 0.5, 0.05);
            this.shake(var1, 30, 90);
         }
      }

      if (var3 >= 0.5F && this.overloadTicks % (int)Mth.lerp((var3 - 0.5F) * 2.0F, 80.0F, 30.0F) == 0) {
         this.shake(var1, 12 + (int)(20.0F * var3), 70);
      }

      if (this.overloadTicks == 100) {
         var1.playSound(null, var4.x, var4.y, var4.z, (SoundEvent)ModSounds.PROJECTOR_MELTDOWN.get(), SoundSource.BLOCKS, 10.0F, 0.8F);
      }

      if (this.overloadTicks <= 200 && this.overloadTicks % 20 == 10) {
         var1.playSound(
            null, var4.x, var4.y, var4.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.BLOCKS, 6.0F, 0.7F + 0.6F * (1.0F - this.overloadTicks / 200.0F)
         );
      }
   }

   private void shake(ServerLevel var1, int var2, int var3) {
      try {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, var2, Vec3.atCenterOf(this.worldPosition), var3));
      } catch (Throwable var5) {
      }
   }

   private void startOverload(ServerLevel var1) {
      this.overloadLen = Math.max(1, (Integer)RiftConfig.get(RiftConfig.SPIRE_OVERLOAD_SECONDS) * 20);
      this.overloadTicks = this.overloadLen;
      this.status = "ui.riftwalk.spire.status.overload";
      Vec3 var2 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 65.1, 0.0);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.WITHER_SPAWN, SoundSource.BLOCKS, 6.0F, 0.5F);

      try {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 40, Vec3.atCenterOf(this.worldPosition), 80.0F));
      } catch (Throwable var4) {
      }

      this.sync();
   }

   private void rupture(ServerLevel var1) {
      this.overloadTicks = 0;
      this.strain = 0.0F;
      this.energy.set(0);
      this.burntTicks = 2400;
      this.burntAt = var1.getGameTime();
      Vec3 var2 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 65.1, 0.0);
      Vec3 var3 = Vec3.atBottomCenterOf(this.worldPosition);
      this.enterSeal(var1, 30, "ui.riftwalk.spire.status.ruptured");
      var1.playSound(null, var2.x, var2.y, var2.z, (SoundEvent)SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 30.0F, 0.5F);
      var1.playSound(null, var2.x, var2.y, var2.z, SoundEvents.DRAGON_FIREBALL_EXPLODE, SoundSource.BLOCKS, 30.0F, 0.4F);
      var1.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)ModSounds.SKY_RIFT_CLOSE.get(), SoundSource.BLOCKS, 30.0F, 0.6F);
      var1.sendParticles(ParticleTypes.EXPLOSION_EMITTER, var2.x, var2.y, var2.z, 3, 2.0, 2.0, 2.0, 0.0);
      var1.sendParticles(ParticleTypes.FLASH, var2.x, var2.y, var2.z, 6, 4.0, 4.0, 4.0, 0.0);
      var1.sendParticles(ParticleTypes.LARGE_SMOKE, var2.x, var2.y, var2.z, 200, 3.0, 3.0, 3.0, 0.15);

      try {
         CameraShakeManager.addCameraShake(new CameraShakeData(var1, 60, var3, 120.0F));
      } catch (Throwable var13) {
      }

      AABB var4 = new AABB(var3, var3).inflate(40.0, 30.0, 40.0);

      for (Entity var6 : var1.getEntities((Entity)null, var4, var0 -> var0.isAlive() && !var0.isSpectator())) {
         Vec3 var7 = var6.position().subtract(var3);
         double var8 = Math.max(2.0, var7.horizontalDistance());
         double var10 = Math.max(0.0, 1.0 - var8 / 40.0) * 2.2;
         Vec3 var12 = new Vec3(var7.x, 0.0, var7.z).normalize();
         var6.push(var12.x * var10, 0.4 + 0.5 * var10, var12.z * var10);
         var6.hurtMarked = true;
      }
   }

   public void receiveKinetic(int var1) {
      if (var1 > 0) {
         this.energy.receiveEnergy(var1, false);
      }
   }

   public void redstone(boolean var1) {
      if (this.level instanceof ServerLevel var2 && var1 != this.lastSignal) {
         this.lastSignal = var1;
         if (var1 && this.state == RiftSpireBlockEntity.State.IDLE) {
            this.start(var2, null);
         } else if (!var1 && (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN)) {
            this.userSeal(var2, null);
         }
      }
   }

   private void pushPower(ServerLevel var1) {
      int var2 = (int)(((Integer)RiftConfig.get(RiftConfig.SPIRE_PORT_OUTPUT)).intValue() * THROTTLE_POWER[this.throttle]);
      if (var2 > 0 && !this.breakerOff) {
         for (BlockPos var4 : this.ports) {
            int var5 = var2;

            for (Direction var9 : Direction.values()) {
               if (var5 <= 0 || this.energy.getEnergyStored() <= 0) {
                  break;
               }

               BlockPos var10 = var4.relative(var9);
               if (!this.inRing(var10) && !var10.equals(this.worldPosition)) {
                  IEnergyStorage var11 = (IEnergyStorage)var1.getCapability(EnergyStorage.BLOCK, var10, var9.getOpposite());
                  if (var11 != null && var11.canReceive()) {
                     int var12 = var11.receiveEnergy(Math.min(var5, this.energy.getEnergyStored()), false);
                     if (var12 > 0) {
                        this.energy.set(this.energy.getEnergyStored() - var12);
                        var5 -= var12;
                     }
                  }
               }
            }
         }
      }
   }

   private void setState(RiftSpireBlockEntity.State var1, String var2) {
      this.state = var1;
      this.stateTicks = 0;
      this.status = var2;
      this.setChanged();
      this.sync();
   }

   /** 2.140: SEND on the desk: dispatch the nearest Courier Bay that belongs to this Spire. */
   /** 2.147: the loaded, formed Spire nearest to a spot in this level, preferring one whose tear is open. Any distance. */
   @Nullable
   public static RiftSpireBlockEntity nearestLoaded(Level var0, BlockPos var1) {
      Set var2 = (Set)LOADED.get(var0);
      if (var2 == null) {
         return null;
      }
      RiftSpireBlockEntity var3 = null;
      double var4 = Double.MAX_VALUE;
      synchronized (var2) {
         for (Object var7 : var2) {
            BlockPos var8 = (BlockPos)var7;
            if (var0.isLoaded(var8) && var0.getBlockEntity(var8) instanceof RiftSpireBlockEntity var9 && var9.formed) {
               double var10 = var8.distSqr(var1) + (var9.state == RiftSpireBlockEntity.State.OPEN && !var9.overloading() ? 0.0 : 1.0E12);
               if (var10 < var4) {
                  var4 = var10;
                  var3 = var9;
               }
            }
         }
      }
      return var3;
   }

   private void courierSend(ServerLevel var1) {
      RiftCourierBlockEntity var2 = null;
      double var3 = Double.MAX_VALUE;
      int var5 = this.worldPosition.getX(), var6 = this.worldPosition.getZ();
      for (int var7 = (var5 - 14) >> 4; var7 <= (var5 + 14) >> 4; var7++) {
         for (int var8 = (var6 - 14) >> 4; var8 <= (var6 + 14) >> 4; var8++) {
            net.minecraft.world.level.chunk.LevelChunk var9 = var1.getChunkSource().getChunkNow(var7, var8);
            if (var9 == null) {
               continue;
            }
            for (BlockEntity var11 : var9.getBlockEntities().values()) {
               if (var11 instanceof RiftCourierBlockEntity var12 && var12.spire() == this) {
                  double var13 = var11.getBlockPos().distSqr(this.worldPosition);
                  if (var13 < var3) {
                     var3 = var13;
                     var2 = var12;
                  }
               }
            }
         }
      }
      if (var2 == null) {
         this.tellNear("ui.riftwalk.courier.no_bay_here");
      } else {
         var2.dispatch(var1, null, false);
      }
   }

   /** 2.139: a Temporal Core went off nearby: whatever this Spire is doing, it shuts down. */
   public void knockOut(ServerLevel var1) {
      if (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN) {
         this.enterSeal(var1, 50, "ui.riftwalk.spire.status.estop");
      }
   }

   private void abort(ServerLevel var1, String var2) {
      if (this.state != RiftSpireBlockEntity.State.SEAL && this.state != RiftSpireBlockEntity.State.IDLE) {
         this.enterSeal(var1, this.openAmount(0.0F) > 0.01F ? 160 : 100, var2);
      } else {
         if (this.state == RiftSpireBlockEntity.State.IDLE) {
            this.setState(RiftSpireBlockEntity.State.IDLE, var2);
         }
      }
   }

   private void beginSeal(ServerLevel var1) {
      if (this.state != RiftSpireBlockEntity.State.SEAL && this.state != RiftSpireBlockEntity.State.IDLE) {
         this.enterSeal(var1, this.openAmount(0.0F) > 0.01F ? 160 : 100, "ui.riftwalk.spire.status.ready");
      }
   }

   private void enterSeal(ServerLevel var1, int var2, String var3) {
      this.overloadTicks = 0;
      this.strain = 0.0F;
      this.sealP = this.state == RiftSpireBlockEntity.State.RUNUP ? this.progress(0.0F) : 1.0F;
      this.sealFrom = Math.max(0.01F, this.openAmount(0.0F));
      this.sealLen = var2;
      this.setState(RiftSpireBlockEntity.State.SEAL, var3);
      Vec3 var4 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 39.06F, 0.0);

      for (ServerPlayer var6 : var1.players()) {
         if (!(var6.distanceToSqr(var4) > 90000.0)) {
            for (DeferredHolder var8 : List.of(ModSounds.SPIRE_SPINUP, ModSounds.SPIRE_CHARGE, ModSounds.SPIRE_FIRE, ModSounds.SPIRE_HUM)) {
               var6.connection.send(new ClientboundStopSoundPacket(((SoundEvent)var8.get()).getLocation(), SoundSource.BLOCKS));
            }
         }
      }

      var1.playSound(null, var4.x, var4.y, var4.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 8.0F, 0.5F);
      var1.playSound(null, var4.x, var4.y, var4.z, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.BLOCKS, 6.0F, 0.6F);
   }

   public void shutdownNow() {
      if (this.level instanceof ServerLevel var1) {
         this.forgetBoth(var1);
         removeStructure(var1, this.worldPosition);
         this.holdChunk(var1, false);
      }

      this.state = RiftSpireBlockEntity.State.IDLE;
      this.stateTicks = 0;
   }

   public void structureStale() {
      this.structureFresh = false;
   }

   private void forgetBoth(ServerLevel var1) {
      SkyRifts.forget(var1, this.riftId());
      ServerLevel var2 = this.targetDim == null ? null : var1.getServer().getLevel(this.targetDim);
      if (var2 != null) {
         SkyRifts.forget(var2, this.riftId() ^ 20823L);
      }

      SkyRifts.flush(var1.getServer());
   }

   private void holdChunk(ServerLevel var1, boolean var2) {
      if (var2 != this.chunkForced) {
         int var3 = this.worldPosition.getX() - 6 >> 4;
         int var4 = this.worldPosition.getX() + 6 >> 4;
         int var5 = this.worldPosition.getZ() - 6 >> 4;
         int var6 = this.worldPosition.getZ() + 6 >> 4;

         for (int var7 = var3; var7 <= var4; var7++) {
            for (int var8 = var5; var8 <= var6; var8++) {
               var1.setChunkForced(var7, var8, var2);
            }
         }

         this.chunkForced = var2;
         this.setChanged();
      }
   }

   public void openScreen(ServerPlayer var1) {
      this.openScreen(var1, false);
   }

   public void openScreen(ServerPlayer var1, boolean var2) {
      ArrayList var3 = new ArrayList();

      for (ServerLevel var5 : var1.server.getAllLevels()) {
         if (VisitedDimensions.isAllowedDestination(var1, var5.dimension())) {
            var3.add(var5.dimension().location());
         }
      }

      if (this.level instanceof ServerLevel var6) {
         this.checkRing(var6);
      }

      this.sync();
      PacketDistributor.sendToPlayer(var1, new SpirePayloads.Open(this.worldPosition, var3, var2), new CustomPacketPayload[0]);
   }

   public void handle(ServerPlayer var1, SpirePayloads.Action var2) {
      if (this.level instanceof ServerLevel var3 && !(var1.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) > 2304.0)) {
         switch (var2.action()) {
            case 0:
               if (this.state != RiftSpireBlockEntity.State.IDLE) {
                  return;
               }

               ResourceKey var8 = ResourceKey.create(Registries.DIMENSION, var2.dimension());
               ServerLevel var9 = var3.getServer().getLevel(var8);
               if (var9 != null && VisitedDimensions.isAllowedDestination(var1, var8)) {
                  if (!var9.getWorldBorder().isWithinBounds(new BlockPos(var2.x(), 64, var2.z()))) {
                     this.status = "ui.riftwalk.error.outside_border";
                  } else {
                     this.targetDim = var8;
                     this.tx = var2.x();
                     this.tz = var2.z();
                     this.hasTarget = true;
                     this.status = this.snapToAnchor(var9) ? "ui.riftwalk.spire.status.anchored" : "ui.riftwalk.spire.status.ready";
                  }
               } else {
                  this.status = "ui.riftwalk.spire.status.bad_dim";
               }

               this.setChanged();
               this.sync();
               break;
            case 1:
               this.start(var3, var1);
               break;
            case 2:
               if (this.state == RiftSpireBlockEntity.State.RUNUP || this.state == RiftSpireBlockEntity.State.OPEN) {
                  this.userSeal(var3, var1);
               }
               break;
            case 3:
               RiftProjectorBlockEntity var7 = this.linked();
               if (this.state == RiftSpireBlockEntity.State.IDLE && var7 != null && var7.getTarget() != null && var7.getTargetDim() != null) {
                  this.targetDim = var7.getTargetDim();
                  this.tx = Mth.floor(var7.getTarget().x);
                  this.tz = Mth.floor(var7.getTarget().z);
                  this.hasTarget = true;
                  this.status = "ui.riftwalk.spire.status.ready";
               } else {
                  this.status = "ui.riftwalk.spire.status.no_generator_target";
               }

               this.setChanged();
               this.sync();
               break;
            case 4:
               if (this.overloading()) {
                  this.refuse(var3, var1);
                  return;
               }

               int var6 = Mth.clamp(var2.x(), 0, 2);
               if (var6 != this.throttle) {
                  this.throttle = var6;
                  Vec3 var5 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 2.0, 0.0);
                  var3.playSound(
                     null,
                     var5.x,
                     var5.y,
                     var5.z,
                     var6 > 0 ? (SoundEvent)ModSounds.PROJECTOR_SURGE.get() : SoundEvents.BEACON_DEACTIVATE,
                     SoundSource.BLOCKS,
                     1.5F,
                     0.8F + 0.2F * var6
                  );
                  this.sync();
               }
         }
      }
   }

   private void start(ServerLevel var1, @Nullable ServerPlayer var2) {
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         if (!(Boolean)RiftConfig.get(RiftConfig.SPIRE_ENABLED)) {
            this.status = "ui.riftwalk.spire.status.disabled";
         } else if (this.burntTicks > 0) {
            this.status = "ui.riftwalk.spire.status.burnt";
         } else if (this.breakerOff) {
            this.status = "ui.riftwalk.spire.status.breaker";
         } else if (!this.formed) {
            this.status = "ui.riftwalk.spire.status.unformed";
         } else if (this.pylonCharge < 1.0F && this.overridePulled) {
            // 2.118: started on uncharged pylons with the override pulled: they dump across each other. Sparks from
            // all four, the breaker trips, and the tower takes the strain
            Vec3 base = Vec3.atBottomCenterOf(this.worldPosition);
            for (int i = 0; i < 4; i++) {
               var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, base.x + (i < 2 ? -6 : 6), base.y + 32.0, base.z + (i % 2 == 0 ? -6 : 6), 60, 0.6, 3.0, 0.6, 0.5);
            }
            var1.playSound(null, base.x, base.y + 30.0, base.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 6.0F, 1.5F);
            var1.playSound(null, base.x, base.y + 2.0, base.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.BLOCKS, 3.0F, 1.2F);
            this.pylonCharge = 0.0F;
            this.strain = Math.min(0.95F, this.strain + 0.45F);
            this.breakerOff = true;
            this.status = "ui.riftwalk.spire.status.pylon_discharge";
         } else if (this.pylonCharge < 1.0F) {
            this.status = "ui.riftwalk.spire.status.need_pylons";
         } else if (!this.irisOk()) {
            this.status = "ui.riftwalk.spire.status.need_iris";
         } else if (this.aligned && !this.armOk()) {
            this.status = "ui.riftwalk.spire.status.need_arm";
         } else if (!this.aligned && !this.overridePulled) {
            // 2.118: with the override pulled a misaligned lens still fires, at a price in strain (below)
            this.status = "ui.riftwalk.spire.status.need_align";
         } else if (this.hasTarget && this.targetDim != null) {
            if (this.energy.getEnergyStored() >= this.energy.getMaxEnergyStored()) {
               this.setState(RiftSpireBlockEntity.State.RUNUP, "ui.riftwalk.spire.status.ready");
               Vec3 var3 = Vec3.atBottomCenterOf(this.worldPosition).add(0.0, 30.0, 0.0);
               var1.playSound(null, var3.x, var3.y, var3.z, (SoundEvent)ModSounds.SPIRE_SPINUP.get(), SoundSource.BLOCKS, 10.0F, 1.0F);
               return;
            }

            this.status = "ui.riftwalk.spire.status.need_charge";
         } else {
            this.status = "ui.riftwalk.spire.status.need_target";
         }

         this.sync();
      }
   }

   public boolean hasPower() {
      return this.state != RiftSpireBlockEntity.State.IDLE || !this.breakerOff && this.energy.getEnergyStored() > 0;
   }

   public int inRate() {
      return this.inRate;
   }

   @Nullable
   public BlockPos getLink() {
      return this.link;
   }

   public Direction getFacing() {
      BlockState var1 = this.getBlockState();
      return var1.hasProperty(RiftSpireBlock.FACING) ? (Direction)var1.getValue(RiftSpireBlock.FACING) : Direction.SOUTH;
   }

   public RiftSpireBlockEntity.State getState() {
      return this.state;
   }

   public boolean isFormed() {
      return this.formed;
   }

   public int getRingCount() {
      return this.ringCount;
   }

   public int portCount() {
      return this.ports.size();
   }

   public String getStatus() {
      return this.status;
   }

   public IEnergyStorage getEnergy() {
      return this.energy;
   }

   public float energyFraction() {
      return this.energy.getMaxEnergyStored() <= 0 ? 0.0F : (float)this.energy.getEnergyStored() / this.energy.getMaxEnergyStored();
   }

   public boolean hasTarget() {
      return this.hasTarget && this.targetDim != null;
   }

   @Nullable
   public ResourceKey<Level> getTargetDim() {
      return this.targetDim;
   }

   public int targetX() {
      return this.tx;
   }

   public int targetZ() {
      return this.tz;
   }

   public void setOwner(UUID var1) {
      this.owner = var1;
      this.setChanged();
   }

   public float progress(float var1) {
      return switch (this.state) {
         case RUNUP -> Mth.clamp((this.stateTicks + var1) / this.startupTicks(), 0.0F, 1.0F);
         case OPEN, SEAL -> 1.0F;
         default -> 0.0F;
      };
   }

   private float sealLeft(float var1) {
      return this.state == RiftSpireBlockEntity.State.SEAL ? 1.0F - Mth.clamp((this.stateTicks + var1) / this.sealLen, 0.0F, 1.0F) : 1.0F;
   }

   public float door(float var1) {
      return Mth.lerp(var1, this.prevDoor, this.doorShown);
   }

   public float hatch(float var1) {
      return Mth.lerp(var1, this.prevHatch, this.hatchShown);
   }

   public float overrideLever(float var1) {
      return Mth.lerp(var1, this.prevOverride, this.overrideShown);
   }

   public float wreckAge(float var1) {
      if (!this.burntOut() || this.level == null) {
         return -1.0F;
      } else {
         return this.burntAt == Long.MIN_VALUE ? 2400 - this.burntTicks + var1 : Math.max(0.0F, (float)(this.level.getGameTime() - this.burntAt) + var1);
      }
   }

   public float wreckLeft(float var1) {
      if (!this.burntOut() || this.level == null) {
         return 0.0F;
      } else {
         return this.burntAt == Long.MIN_VALUE
            ? Math.max(0.0F, this.burntTicks - var1)
            : Math.max(0.0F, (float)(this.burntAt + 2400L - this.level.getGameTime()) - var1);
      }
   }

   public long getBurntAt() {
      return this.burntAt;
   }

   public boolean burntOut() {
      return this.burntTicks > 0;
   }

   public float lever(float var1) {
      return Mth.lerp(var1, this.prevLever, this.leverShown);
   }

   public float pressed(float var1) {
      return this.level == null ? 0.0F : Mth.clamp(1.0F - ((float)this.level.getGameTime() + var1 - (float)this.pressedAt) / 10.0F, 0.0F, 1.0F);
   }

   private static float ease(float var0) {
      var0 = Mth.clamp(var0, 0.0F, 1.0F);
      return var0 * var0 * (3.0F - 2.0F * var0);
   }

   public static float emerge(float var0) {
      float var1 = Mth.clamp((var0 - 0.45F) / 0.55F, 0.0F, 1.0F);
      return var1 * var1;
   }

   public float deploy(float var1) {
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         return 0.0F;
      } else {
         return this.state == RiftSpireBlockEntity.State.SEAL ? deployAt(this.sealP) * ease(this.sealLeft(var1) * 1.5F) : deployAt(this.progress(var1));
      }
   }

   private static float deployAt(float var0) {
      return ease(var0 / 0.22F);
   }

   public float spool(float var1) {
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         return 0.0F;
      } else {
         return this.state == RiftSpireBlockEntity.State.SEAL ? spoolAt(this.sealP) * this.sealLeft(var1) : spoolAt(this.progress(var1));
      }
   }

   private static float spoolAt(float var0) {
      return ease(var0 / 0.25F) * (1.0F + 0.6F * ease((var0 - 0.25F) / 0.3F));
   }

   public float charge(float var1) {
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         return 0.0F;
      } else {
         return this.state == RiftSpireBlockEntity.State.SEAL ? chargeAt(this.sealP) * this.sealLeft(var1) : chargeAt(this.progress(var1));
      }
   }

   private static float chargeAt(float var0) {
      return ease((var0 - 0.15F) / 0.4F);
   }

   public float beam(float var1) {
      if (this.state == RiftSpireBlockEntity.State.IDLE) {
         return 0.0F;
      } else {
         return this.state == RiftSpireBlockEntity.State.SEAL
            ? beamAt(this.sealP) * Mth.clamp(this.sealLeft(var1) * 2.0F - 1.0F, 0.0F, 1.0F)
            : beamAt(this.progress(var1));
      }
   }

   private static float beamAt(float var0) {
      return var0 < 0.55F ? 0.0F : (float)Math.pow(Mth.clamp((var0 - 0.55F) / 0.06999999F, 0.0F, 1.0F), 0.6);
   }

   public float arcs(float var1) {
      if (this.state == RiftSpireBlockEntity.State.RUNUP) {
         return arcsAt(this.progress(var1));
      } else if (this.state == RiftSpireBlockEntity.State.SEAL) {
         return (this.sealP >= 1.0F ? 0.25F : arcsAt(this.sealP)) * Mth.clamp(this.sealLeft(var1) * 3.0F - 2.0F, 0.0F, 1.0F);
      } else if (this.state == RiftSpireBlockEntity.State.OPEN && this.overloading()) {
         return Math.min(1.0F, 0.5F + 0.2F * this.throttle + 0.5F * this.overloadFraction());
      } else {
         return this.state == RiftSpireBlockEntity.State.OPEN ? 0.25F + 0.2F * this.throttle : 0.0F;
      }
   }

   public float pump(float var1) {
      if (this.overloading()) {
         return 1.0F;
      }

      return switch (this.state) {
         case RUNUP -> ease(Mth.clamp((this.progress(var1) - 0.25F) / 0.1F, 0.0F, 1.0F));
         case OPEN -> 1.0F;
         case SEAL -> Mth.clamp(this.sealLeft(var1) * 2.0F - 1.0F, 0.0F, 1.0F);
         default -> 0.0F;
      };
   }

   private static float arcsAt(float var0) {
      return var0 < 0.25F ? 0.0F : (var0 < 0.55F ? ease((var0 - 0.25F) / 0.08F) : 1.0F - ease((var0 - 0.55F) / 0.05F));
   }

   public float openAmount(float var1) {
      return switch (this.state) {
         case RUNUP -> ease((this.progress(var1) - 0.62F) / 0.38F);
         case OPEN -> 1.0F;
         case SEAL -> this.sealFrom * ease(this.sealLeft(var1));
         default -> 0.0F;
      };
   }

   public float built(float var1) {
      return !Double.isNaN(this.builtAt) && this.level != null
         ? (float)Mth.clamp(((float)this.level.getGameTime() + var1 - this.builtAt) / 160.0, 0.0, 1.0)
         : 1.0F;
   }

   public float ringAngle(int var1, float var2) {
      return Mth.lerp(var2, this.prevRings[var1], this.rings[var1]);
   }

   void reportHeat(Level var1) {
      double var2 = this.worldPosition.getX() + 0.5;
      double var4 = this.worldPosition.getZ() + 0.5;
      double var6 = this.worldPosition.getY();
      float var8 = this.charge(0.0F);
      double var9 = (this.state == RiftSpireBlockEntity.State.IDLE ? 0.25 * var8 : 0.35 + 0.45 * var8)
         + (this.overloading() ? 1.2 * this.overloadFraction() + 0.4 : 0.0);
      if (this.formed && (this.state != RiftSpireBlockEntity.State.IDLE || var8 > 0.05F)) {
         HeatSources.report(var1, this.worldPosition.asLong(), var2, var4, var6, var6 + 72.0, 14.0, var9);
      }

      float var11 = this.beam(0.0F);
      if (var11 > 0.01F) {
         double var12 = var6 + 71.2;
         double var14 = var12 + (this.riftHeight() - 71.2) * var11;
         HeatSources.report(var1, this.worldPosition.asLong() ^ 48807L, var2, var4, var12, var14, 16.0, (1.6 + 0.5 * this.throttle) * var11);
      }
   }

   public static void clientTick(Level var0, BlockPos var1, BlockState var2, RiftSpireBlockEntity var3) {
      var3.reportHeat(var0);
      if (var3.state != RiftSpireBlockEntity.State.IDLE) {
         var3.stateTicks++;
      }

      var3.prevLever = var3.leverShown;
      float var4 = var3.state != RiftSpireBlockEntity.State.RUNUP && var3.state != RiftSpireBlockEntity.State.OPEN ? 0.0F : 1.0F;
      var3.leverShown = var3.leverShown + Mth.clamp(var4 - var3.leverShown, -0.2F, 0.2F);
      var3.prevHatch = var3.hatchShown;
      var3.hatchShown = var3.hatchShown + Mth.clamp((var3.panelOpen ? 1.0F : 0.0F) - var3.hatchShown, -0.12F, 0.12F);
      var3.prevDoor = var3.doorShown;
      Direction var5 = var3.getFacing();
      double var6 = var1.getX() + 0.5 + var5.getStepX() * 3.8;
      double var8 = var1.getZ() + 0.5 + var5.getStepZ() * 3.8;
      boolean var10 = !var0.getEntitiesOfClass(Player.class, new AABB(var6 - 2.2, var1.getY() - 0.5, var8 - 2.2, var6 + 2.2, var1.getY() + 3, var8 + 2.2))
         .isEmpty();
      var3.doorShown = var3.doorShown + Mth.clamp((var10 ? 1.0F : 0.0F) - var3.doorShown, -0.1F, 0.14F);
      var3.prevBreaker = var3.breakerShown;
      var3.breakerShown = var3.breakerShown + Mth.clamp((var3.breakerOff ? 1.0F : 0.0F) - var3.breakerShown, -0.25F, 0.25F);
      var3.prevOverride = var3.overrideShown;
      var3.overrideShown = var3.overrideShown + Mth.clamp((var3.overridePulled ? 1.0F : 0.0F) - var3.overrideShown, -0.08F, 0.25F);
      float var11 = var3.spool(0.0F);
      boolean var12 = var3.hasPower();
      float[] var7 = new float[]{0.02F, 0.08F, 0.1F, 0.015F, 0.05F, 0.09F, 0.06F, 0.5F};

      for (int var13 = 0; var13 < 8; var13++) {
         var3.prevRings[var13] = var3.rings[var13];

         float var9 = switch (var13) {
            case 3 -> var12 ? 0.4F + 0.6F * var11 : 0.0F;
            default -> var11;
            case 6 -> var12 && var3.formed ? 1.0F : 0.0F;
            case 7 -> var12 ? 0.15F + 0.85F * var11 : 0.0F;
         };
         if (var3.overloading() && var13 != 0 && var13 != 3 && var13 != 7) {
            var9 *= 1.0F + 2.5F * var3.overloadFraction() + 0.4F * Mth.sin((float)var0.getGameTime() * 0.7F + var13);
         }

         var3.rings[var13] = var3.rings[var13] + var7[var13] * var9;
      }

      if (var3.seenFormed != null && !var3.seenFormed && var3.formed) {
         var3.builtAt = var0.getGameTime();
      }

      var3.seenFormed = var3.formed;
      if (!Double.isNaN(var3.builtAt)) {
         var8 = var0.getGameTime() - var3.builtAt;
         if (var8 > 180.0) {
            var3.builtAt = Double.NaN;
         } else if (var8 % 9.0 == 0.0 && var8 < 160.0) {
            var0.playLocalSound(
               var1.getX() + 0.5,
               var1.getY() + 4,
               var1.getZ() + 0.5,
               SoundEvents.NETHERITE_BLOCK_PLACE,
               SoundSource.BLOCKS,
               2.5F,
               0.5F + var0.random.nextFloat() * 0.2F,
               false
            );
         }
      }

      SpireClient.tick(var3);
      if (var3.burntOut()) {
         ClientHooks.spireWreck(var3);
      }
   }

   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putInt("Energy", this.energy.getEnergyStored());
      var1.putBoolean("Formed", this.formed);
      var1.putBoolean("Forced", this.chunkForced);
      var1.putInt("Ring", this.ringCount);
      var1.putInt("Ports", this.ports.size() + this.kinetic);
      var1.putString("State", this.state.name());
      var1.putInt("StateTicks", this.stateTicks);
      var1.putFloat("SealFrom", this.sealFrom);
      var1.putFloat("SealP", this.sealP);
      var1.putFloat("Strain", this.strain);
      var1.putInt("Overload", this.overloadTicks);
      var1.putInt("OverloadLen", this.overloadLen);
      var1.putInt("Burnt", this.burntTicks);
      if (this.burntAt != Long.MIN_VALUE) {
         var1.putLong("BurntAt", this.burntAt);
      }

      var1.putBoolean("Panel", this.panelOpen);
      var1.putBoolean("Override", this.overridePulled);
      var1.putBoolean("PylonsOn", this.pylonsOn);
      var1.putBoolean("Iris", this.irisOpen);
      var1.putBoolean("Priming", this.priming);
      var1.putBoolean("SpireArmed", this.spireArmed);
      var1.putFloat("IrisAt", this.iris);
      var1.putFloat("PylonCharge", this.pylonCharge);
      var1.putBoolean("Aligned", this.aligned);
      var1.putInt("AlignTicks", this.alignTicks);
      var1.putBoolean("Breaker", this.breakerOff);
      var1.putInt("Throttle", this.throttle);
      var1.putInt("SealLen", this.sealLen);
      var1.putLong("Pressed", this.pressedAt);
      var1.putInt("OpenAge", this.openAge);
      var1.putString("Status", this.status);
      if (this.hasTarget && this.targetDim != null) {
         var1.putString("TargetDim", this.targetDim.location().toString());
         var1.putInt("TX", this.tx);
         var1.putInt("TZ", this.tz);
         var1.putDouble("ExitY", this.exitY);
      }

      if (this.owner != null) {
         var1.putUUID("Owner", this.owner);
      }

      var1.putInt("InRate", this.inRate);
      if (this.link != null) {
         var1.putLong("Link", this.link.asLong());
      }

      var1.putBoolean("Signal", this.lastSignal);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.energy.set(var1.getInt("Energy"));
      this.formed = var1.getBoolean("Formed");
      this.chunkForced = var1.getBoolean("Forced");
      this.ringCount = var1.getInt("Ring");

      try {
         this.state = RiftSpireBlockEntity.State.valueOf(var1.getString("State"));
      } catch (IllegalArgumentException var4) {
         this.state = RiftSpireBlockEntity.State.IDLE;
      }

      this.stateTicks = var1.getInt("StateTicks");
      this.sealFrom = var1.contains("SealFrom") ? var1.getFloat("SealFrom") : 1.0F;
      this.sealP = var1.contains("SealP") ? var1.getFloat("SealP") : 1.0F;
      this.strain = var1.getFloat("Strain");
      this.overloadTicks = var1.getInt("Overload");
      this.overloadLen = Math.max(1, var1.getInt("OverloadLen"));
      this.burntTicks = var1.getInt("Burnt");
      this.burntAt = var1.contains("BurntAt") ? var1.getLong("BurntAt") : Long.MIN_VALUE;
      this.panelOpen = var1.getBoolean("Panel");
      this.overridePulled = var1.getBoolean("Override");
      this.pylonsOn = !var1.contains("PylonsOn") || var1.getBoolean("PylonsOn");
      this.irisOpen = var1.getBoolean("Iris");
      this.priming = var1.getBoolean("Priming");
      this.spireArmed = var1.getBoolean("SpireArmed");
      this.iris = var1.getFloat("IrisAt");
      this.pylonCharge = var1.contains("PylonCharge") ? var1.getFloat("PylonCharge") : 1.0F;
      this.aligned = !var1.contains("Aligned") || var1.getBoolean("Aligned");
      this.alignTicks = var1.getInt("AlignTicks");
      this.breakerOff = var1.getBoolean("Breaker");
      this.throttle = Mth.clamp(var1.getInt("Throttle"), 0, 2);
      this.sealLen = var1.contains("SealLen") ? Math.max(1, var1.getInt("SealLen")) : 160;
      this.pressedAt = var1.contains("Pressed") ? var1.getLong("Pressed") : -1000L;
      this.openAge = var1.getInt("OpenAge");
      this.status = var1.getString("Status").isEmpty() ? "ui.riftwalk.spire.status.ready" : var1.getString("Status");
      this.hasTarget = var1.contains("TargetDim");
      if (this.hasTarget) {
         ResourceLocation var3 = ResourceLocation.tryParse(var1.getString("TargetDim"));
         this.targetDim = var3 == null ? null : ResourceKey.create(Registries.DIMENSION, var3);
         this.tx = var1.getInt("TX");
         this.tz = var1.getInt("TZ");
         this.exitY = var1.getDouble("ExitY");
      }

      this.owner = var1.hasUUID("Owner") ? var1.getUUID("Owner") : null;
      this.inRate = var1.getInt("InRate");
      this.link = var1.contains("Link") ? BlockPos.of(var1.getLong("Link")) : null;
      this.lastSignal = var1.getBoolean("Signal");
      this.clientPorts = var1.getInt("Ports");
   }

   public int clientPortCount() {
      return this.level != null && this.level.isClientSide ? this.clientPorts : this.ports.size();
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = super.getUpdateTag(var1);
      this.saveAdditional(var2, var1);
      return var2;
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   private class Buffer extends net.neoforged.neoforge.energy.EnergyStorage {
      Buffer(int nullx, int nullxx) {
         super(nullx, nullxx, Integer.MAX_VALUE);
      }

      void set(int var1) {
         this.energy = Mth.clamp(var1, 0, this.capacity);
      }

      public boolean canExtract() {
         return RiftSpireBlockEntity.this.state == RiftSpireBlockEntity.State.OPEN;
      }

      public int extractEnergy(int var1, boolean var2) {
         return RiftSpireBlockEntity.this.state == RiftSpireBlockEntity.State.OPEN && !RiftSpireBlockEntity.this.breakerOff
            ? super.extractEnergy(var1, var2)
            : 0;
      }

      public boolean canReceive() {
         return !RiftSpireBlockEntity.this.breakerOff && super.canReceive();
      }

      public int receiveEnergy(int var1, boolean var2) {
         if (RiftSpireBlockEntity.this.breakerOff) {
            return 0;
         }

         int var3 = super.receiveEnergy(var1, var2);
         if (var3 > 0 && !var2) {
            RiftSpireBlockEntity.this.setChanged();
            RiftSpireBlockEntity.this.receivedThisSecond += var3;
         }

         if (RiftSpireBlockEntity.this.state == RiftSpireBlockEntity.State.OPEN && var1 > var3 && this.energy + (var2 ? var3 : 0) >= this.capacity) {
            if (var2) {
               RiftSpireBlockEntity.this.refusedAsked = Math.max(RiftSpireBlockEntity.this.refusedAsked, var1 - var3);
            } else {
               RiftSpireBlockEntity.this.refusedSent += var1 - var3;
            }
         }

         return var3;
      }
   }

   public enum State {
      IDLE,
      RUNUP,
      OPEN,
      SEAL;
   }
}
