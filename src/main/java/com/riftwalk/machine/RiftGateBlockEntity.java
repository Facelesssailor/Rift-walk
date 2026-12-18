package com.riftwalk.machine;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * 2.161: the Rift Gate, stage 1 (docs/references/rift_gate_function_sheet.md; the sequence is rift_gate.md 4.1 to 4.3).
 *
 * The controller is the centre block of a 15 x 7 Rift Frame platform. Formed, it stands a ring 11 wide with a
 * buttress each side, fills the ring's opening with unseen threshold cells, and stands a desk with two consoles.
 * It is worked in order, each step needing the one before and power: MAIN POWER (5 s), pick a DESTINATION, LINK
 * (12 s: both gates turn their index rings, drive six shoes home and pin them), FIELD up to the mark (a notch a
 * second), OPEN (12 s: the emitter arms unfold, charge and fire, the seam is struck, torn open and flooded; then a
 * second and a half for the booms). SEAL, FIELD down, LINK off and MAIN POWER off are the same steps backward;
 * STOP (and MAIN POWER off) walks down through all of them from wherever the gate is.
 *
 * A linked pair is one machine with two desks: what is done at one gate is done at both (the field, the safety, open,
 * seal, the link itself), and either can release it.
 *
 * How far each step has got is kept as real progress (power, link, open, clear: clip frames, one a tick), so a step
 * turned round part-way carries on from where it stands, and the client draws from the same numbers.
 *
 * While open, anything that passes through the plane (which side it was on last tick against which side now) is put
 * out of the other gate: the same place across the opening, the same height, its speed and heading turned by the
 * angle between the two gates. Traffic strains the gate. With SAFETY on it relieves itself (vents, eases, at the
 * limit seals itself and rests). With SAFETY off it does not, and at the limit it gives eight seconds of warning and
 * then breaks: nothing is destroyed, the link is lost, and the wreck needs a minute to cool and a RESET.
 */
public class RiftGateBlockEntity extends BlockEntity implements LinkHost {
   public static final int CAPACITY = 2000000, MAX_IN = 20000;
   /**
    * Ticks: the lengths of the clips the art contract fixes (20 frames a second, one frame a tick).
    * 2.163: the revamp's lengths (docs/references/rift_gate_revamp_sheet.md section 3); they were 40, 120, 100, 20, 60, 160.
    */
   public static final int T_POWER = 100, T_LINK = 240, T_OPEN = 240, T_CLEAR = 30, T_BREAK = 80, T_RECOVER = 200;
   /** 2.163: which set of clip lengths the saved progress values are in (a save without it is 2.161's, and is scaled when read). */
   private static final int CLIP_SET = 2;
   private static final float[] OLD_T = {40.0F, 120.0F, 100.0F, 20.0F};
   public static final int T_WARN = 160, T_EASE = 80, T_REST = 200, T_COOL = 1200, T_PLANE_WAIT = 100;
   /**
    * 2.170 (owner: "a slower, weightier opening" for the supersized gate): the supersized gate plays every clip this
    * many times slower: a frame of its clips is 1.5 ticks, so its power-up takes 7.5 s, its link and its opening 18 s
    * each, its barriers 2.25 s, its wreck's slam 2.25 s and its recovery 15 s. Why 1.5: the gate is 13/7 the size; a
    * motion that looks natural under gravity at 13/7 the size takes sqrt(13/7) = 1.36 times as long (Froude
    * scaling), and a drive whose power grows with the machine's mass covers 13/7 the travel with 13/7 cubed the mass
    * in (13/7)^(2/3) = 1.51 times as long. 1.5 is at the heavy end of the two. The progress values stay in clip
    * frames (both sizes share one timeline, so every frame named here holds for both); only the pace changes. Saving,
    * the states, the safety rules and the gameplay timers (T_WARN, T_EASE, T_REST, T_COOL, T_PLANE_WAIT) are the same
    * for both sizes. The small gate is exactly as it was (its rate is 1).
    */
   public static final float SLOW = 1.5F;
   /** FIELD has five positions, 0 to 4. The gate opens at the mark; past it is only obeyed with SAFETY off. */
   public static final int MARK = 3;
   public static final float VENT_AT = 0.6F, EASE_AT = 0.8F;
   /** Draw per tick. */
   public static final int DRAW_POWER = 10, DRAW_LINK = 40, DRAW_NOTCH = 60, DRAW_OPEN = 300;
   /**
    * The frame of its clip each sound is started on (the revamp sheet's sections 3 and 6: the hit inside each sound
    * then lands on the hit in the clip). The link: each pair of shoes drives in over twelve frames and its clack is
    * on frames 72, 148, 228 (the sound is started as the drive begins: its push runs up to its clack); its pins drop
    * four frames after the clack. A release is one sound for each pair, started as the link runs back through ten frames
    * after that pair's hit: its pins lift (0.3 s) and the shoe lets go on the hit frame (tools/synth_gate_sounds.py,
    * gate_unlink: release clack at 0.50 s).
    */
   static final int[] SHOE_HIT = {72, 148, 228}, SHOE_AT = {60, 136, 216}, PIN_AT = {76, 152, 232}, RELEASE_AT = {238, 158, 82};
   /**
    * The open clip: the arms begin to unfold, the tips charge, the beams fire, the seam is struck from the spark,
    * the seam is torn open, the sheet floods in. Sealing: the zip is heard as the seam begins to close (the tear has
    * narrowed back to it), the fold as the arms begin to fold (the open clip running back through the end of the unfold).
    */
   static final int UNFOLD_AT = 10, CHARGE_AT = 80, BEAM_AT = 120, SEAM_AT = 134, RIP_AT = 154, BILLOW_AT = 182, ZIP_AT = 154, FOLD_AT = 80;
   /** The frames of the open clip between which the seam is torn open out to the ring (its curve "rip"): how wide the crossing is. */
   static final int SPREAD_FROM = 154, SPREAD_TO = 184;
   private static final int[] FIELD_AT = {0, 4, 8, 11, 15};
   private static final TagKey<Block> FLOOR = BlockTags.create(RiftWalkMod.id("machine_floor"));
   /** Holds the other gate's chunk loaded while the pair is linked. It lapses by itself five seconds after a gate stops renewing it. */
   private static final TicketType<ChunkPos> PARTNER = TicketType.create("riftwalk_gate", Comparator.comparingLong(ChunkPos::toLong), 100);

   public enum State {
      OFF, POWERING, IDLE, LINKING, LINKED, OPENING, OPEN, EASING, SEALING, UNLINKING, POWERDOWN, WARNING, BROKEN, RECOVERING
   }

   private final class Store extends EnergyStorage {
      Store() {
         super(CAPACITY, MAX_IN, 0);
      }

      @Override
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = RiftGateBlockEntity.this.formed ? super.receiveEnergy(var1, var2) : 0;
         if (var3 > 0 && !var2) {
            RiftGateBlockEntity.this.setChanged();
         }
         return var3;
      }

      void set(int var1) {
         this.energy = Math.max(0, Math.min(this.capacity, var1));
      }

      boolean pay(int var1) {
         if (this.energy < var1) {
            return false;
         }
         this.energy -= var1;
         return true;
      }
   }

   /** An arrival: not sent straight back for ten ticks, and where it came from, so a break can put it back there. */
   private record Mark(long until, ResourceKey<Level> dim, Vec3 from) {
   }

   private final Store energy = new Store();
   private boolean formed, blocked;
   private State state = State.OFF;
   private long stateAt;
   // the switches, as the machine holds them
   private boolean powerOn, linkOn, safetyOff;
   /**
    * 2.165, trains (owner): TRACK on (the default): the bottom row of the opening is a train portal while the pair is
    * linked, and track laid up to it is joined through on its own; off: no line, and track up to the gate is left as it
    * is. AUTO: the gate opens itself for a train held at it and seals once it has gone. autoOpened: it was AUTO that opened it.
    */
   private boolean trackMode = true, autoTrains, autoOpened;
   private long autoQuietSince = -1L;
   // 3.1: AUTO's own links, made for a train's schedule (only these does AUTO let go of again), and when it last asked
   private boolean autoLinked, autoAsking;
   private long autoRouteAt, autoLinkQuiet = -1L;
   /** Create track that stood in the opening's bottom row before the gate stood: column -> its block, put back when the gate goes. */
   private final java.util.Map<Integer, BlockState> planeRails = new java.util.HashMap<>();
   private int knob;
   /** STOP or MAIN POWER off: the whole shut-down is walked through. cutLink: only as far as the link (a ward, a lost partner). */
   private boolean stopping, cutLink;
   /** Not saved: has this gate asked for the other gate's chunk since it was loaded or powered? */
   private boolean heldOnce;
   /** Power was lost with the gate open: it seals on what it has and then goes dark, the link left made. */
   private boolean darkAfterSeal;
   /** The gate sealed itself at the strain limit: it rests before it will open again. */
   private boolean restAfterSeal;
   private boolean easeUp;
   // how far each movement has got, in clip frames; and which way each went this tick (for the client)
   private float pPower, pLink, pOpen, pClear;
   private int dPower, dLink, dOpen, dClear;
   /** The field, in twentieths of a notch (it moves a notch a second), and where it is going. */
   private int fieldSteps, fieldTo;
   private float strain, creep;
   private boolean venting, traffic, creeping;
   @Nullable
   private GlobalPos dest, partner;
   private String gateName = "", destName = "", destFar = "", partnerName = "";
   private float bearing;
   private long restUntil = Long.MIN_VALUE, planeWaitFrom = -1L, lastCrossAt = Long.MIN_VALUE;
   private int deadTicks, lastComparator = -1, sweepIn;
   private boolean saidBlockedExit, saidNoCrossPower, saidNeedsPlatform;
   /** The unseen solid cells this gate stood (body and desk), so that only those are taken away with it. */
   private final List<BlockPos> body = new ArrayList<>();
   // the watch on the plane (not saved: a reload starts it again from where things stand)
   private Map<Integer, double[]> watch = new HashMap<>();
   private final Map<UUID, Mark> marks = new HashMap<>();
   private final Set<UUID> transit = new HashSet<>();
   /** The last four crossings, for the ripples: when, and where on the membrane (across, up). */
   private final long[] rippleAt = {Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE, Long.MIN_VALUE};
   private final float[] rippleA = new float[4], rippleH = new float[4];
   private int rippleNext;
   // operators only (a /data command), used by the automated test: press a control. Cleared when acted on
   private String testPress = "";
   private int testField = -1;

   // ---- client only: what is on show. The progress values are worked out from what the server last sent and the
   // time since; everything that is switched (not driven by progress) is eased a step a tick here, so nothing comes
   // on, goes off or turns in one frame. The first tick after loading goes straight to the state
   private long syncAt;
   public float fieldC, fieldCO, strainC, strainCO, safeK, safeKO, ventK, ventKO, bandK, bandKO, heatK, heatKO, lobeK, lobeKO;
   public float pump, pumpO, pumpRate;
   /** 2.163: the cooling fans in the buttresses: their angle, and how fast they turn (0..1: the power clip's curve "fan", eased). */
   public float fan, fanO, fanRate;
   /**
    * 2.163: how much the portal's torn edge is on the move (0..1): up while the open progress runs through the seam,
    * the tear and the flood (either way) and while a break tears the sheet, down again when it stands. The embers come
    * off the edge by this, so they thin out and stop rather than vanish.
    */
   public float edgeK, edgeKO;
   public long linkedAt = Long.MIN_VALUE;
   private boolean eased;
   private State seenState;

   public RiftGateBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.RIFT_GATE.get(), var1, var2);
   }

   // ---- where it stands
   public Direction facing() {
      BlockState var1 = this.getBlockState();
      return var1.hasProperty(RiftGateBlock.FACING) ? var1.getValue(RiftGateBlock.FACING) : Direction.SOUTH;
   }

   /** 2.170: how far a progress value moves in a tick (clip frames): 1 for the small gate, 1 / SLOW for the supersized one. */
   public float rate() {
      return this.shape().large ? 1.0F / SLOW : 1.0F;
   }

   /** 2.170: how many ticks a time-driven clip of this many frames lasts on this gate (break, recover). */
   public int ticks(int var1) {
      return this.shape().large ? Math.round(var1 * SLOW) : var1;
   }

   /** 2.170: the sound for this gate's size: the supersized gate has its own, deeper and slower (gate_large_*). */
   private SoundEvent sfx(net.neoforged.neoforge.registries.DeferredHolder<SoundEvent, SoundEvent> var1) {
      return ModSounds.gate(var1, this.shape().large);
   }

   /**
    * 2.170: has a progress value that moved from var1 to var2 this tick reached frame var3 (going either way)? For the
    * small gate this is the test the gate has always made (the value is a whole frame after the move); the supersized
    * gate's values move by less than a frame, so a frame is reached once, as it is crossed.
    */
   private boolean reached(float var1, float var2, int var3) {
      if (!this.shape().large) {
         return (int)var2 == var3;
      }
      return var2 >= var1 ? var1 < var3 && var3 <= var2 : var2 <= var3 && var3 < var1;
   }

   /** 2.166: which size of gate this is (the supersized gate is its own block). */
   public GateShape shape() {
      return GateShape.of(this.getBlockState().is(ModBlocks.RIFT_GATE_LARGE.get()));
   }

   private BlockPos cell(BlockPos var1) {
      return this.worldPosition.offset(GateShape.turn(var1.getX(), var1.getY(), var1.getZ(), this.facing()));
   }

   /** The middle of the sill: the point the opening's places are measured from, on both gates of a pair. */
   private Vec3 sill() {
      return new Vec3(this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 1.0, this.worldPosition.getZ() + 0.5);
   }

   private Vec3 normal() {
      Direction var1 = this.facing();
      return new Vec3(var1.getStepX(), 0.0, var1.getStepZ());
   }

   private Vec3 along() {
      BlockPos var1 = GateShape.turn(1, 0, 0, this.facing());
      return new Vec3(var1.getX(), 0.0, var1.getZ());
   }

   private Vec3 middle() {
      return this.sill().add(0.0, this.shape().midHeight(), 0.0);
   }

   // ---- 2.164: what the train side (compat/create/RiftGateTracks) needs to know of a gate
   public GlobalPos gatePos() {
      return this.me();
   }

   public Direction gateFacing() {
      return this.facing();
   }

   /** The gate this one is linked to, for laying a line of track through: only once the link is made and holding. */
   @Nullable
   public RiftGateBlockEntity trackPartner(ServerLevel var1) {
      if (this.partner == null || this.cutLink || this.pLink < T_LINK || this.state == State.UNLINKING || this.state == State.BROKEN || this.state == State.RECOVERING) {
         return null;
      }
      return this.partnerNow(var1);
   }

   @Nullable
   public GlobalPos partnerPos() {
      return this.partner;
   }

   /** Does this gate's link to that gate still stand (made or being made, not being let go)? A train line through the pair lasts as long as it does. */
   public boolean lineHolds(GlobalPos var1) {
      return this.formed && this.partner != null && this.partner.equals(var1) && !this.cutLink && this.state != State.UNLINKING;
   }

   /** Trains go through only while the gate stands open; anything else holds them short of the plane. */
   public boolean letsTrainsThrough() {
      return this.formed && this.state == State.OPEN;
   }

   /** The gate at a place, if its chunk is loaded (no chunk is loaded to look). */
   @Nullable
   public static RiftGateBlockEntity loadedAt(ServerLevel var0, @Nullable GlobalPos var1) {
      return gateAt(var0, var1, false);
   }

   GlobalPos me() {
      return GlobalPos.of(this.level.dimension(), this.worldPosition);
   }

   // ---- the gates loaded on each side, by dimension: the port blocks, the builder stick and the body's cells ask here
   private static final Map<ResourceKey<Level>, Set<BlockPos>> LOADED = new ConcurrentHashMap<>(), LOADED_CLIENT = new ConcurrentHashMap<>();

   public static void forgetAll() {
      LOADED.clear();
   }

   private static Map<ResourceKey<Level>, Set<BlockPos>> loaded(Level var0) {
      return var0.isClientSide ? LOADED_CLIENT : LOADED;
   }

   public void onLoad() {
      super.onLoad();
      if (this.level != null) {
         loaded(this.level).computeIfAbsent(this.level.dimension(), var0 -> ConcurrentHashMap.newKeySet()).add(this.worldPosition.immutable());
         ModelBody.track(this, this::bodySpec);
      }
   }

   /** 0.3.7.9: where the gate's model stands, for the blocks that make its frame solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      return this.formed ? new ModelBody.Spec(this.worldPosition.above(), (this.shape().large ? "rift_gate_large" : "rift_gate") + (this.bodyOn() ? "_on" : ""), Math.round(-this.facing().toYRot())) : null;
   }

   /** Powered: the capacitor banks stand raised, and the body that can be touched is the one drawn that way. */
   private boolean bodyOn() {
      return this.state != State.OFF && this.state != State.POWERING && this.state != State.POWERDOWN;
   }

   /** The way through stays open: every cell in line with the opening, at any depth. */
   private boolean bodySkip(BlockPos off) {
      return this.shape().inOpening(GateShape.local(off, this.facing())[0], off.getY());
   }

   public void setRemoved() {
      super.setRemoved();
      if (this.level != null) {
         Set<BlockPos> var1 = loaded(this.level).get(this.level.dimension());
         if (var1 != null) {
            var1.remove(this.worldPosition);
         }
         this.dropCaps();
      }
   }

   public void onChunkUnloaded() {
      super.onChunkUnloaded();
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
         this.dropCaps();
      }
   }

   /** The formed gate that has this cell in its own space or its platform (y = 0), or null. Never loads a chunk. */
   @Nullable
   private static RiftGateBlockEntity owner(Level var0, BlockPos var1, boolean var2) {
      Set<BlockPos> var3 = loaded(var0).get(var0.dimension());
      if (var3 == null) {
         return null;
      }
      for (BlockPos var5 : var3) {
         int var6 = var1.getY() - var5.getY();
         if ((var2 ? var6 != 0 : var6 < 1 || var6 > GateShape.LARGE.height) || Math.abs(var1.getX() - var5.getX()) > GateShape.LARGE.halfAlong
            || Math.abs(var1.getZ() - var5.getZ()) > GateShape.LARGE.halfAlong) {
            continue;
         }
         if (var0.isLoaded(var5) && var0.getBlockEntity(var5) instanceof RiftGateBlockEntity var7 && var7.formed) {
            int[] var8 = GateShape.local(var1.subtract(var5), var7.facing());
            GateShape var9 = var7.shape();
            if ((var2 || var6 <= var9.height) && Math.abs(var8[0]) <= var9.halfAlong && Math.abs(var8[2]) <= var9.halfDeep) {
               return var7;
            }
         }
      }
      return null;
   }

   /** The formed gate whose platform this block is part of (a port in the platform feeds it). */
   @Nullable
   public static RiftGateBlockEntity overFloor(Level var0, BlockPos var1) {
      return owner(var0, var1, true);
   }

   /** The formed gate this cell belongs to: anything in the space over its platform. */
   @Nullable
   public static RiftGateBlockEntity at(Level var0, BlockPos var1) {
      return owner(var0, var1, false);
   }

   public static boolean isConsoleSpot(Level var0, BlockPos var1) {
      RiftGateBlockEntity var2 = at(var0, var1);
      return var2 != null && (var1.equals(var2.cell(var2.shape().console(0))) || var1.equals(var2.cell(var2.shape().console(1))) || var1.equals(var2.cell(var2.shape().console(2))));
   }

   // ---- power
   public EnergyStorage energy() {
      return this.energy;
   }

   /** A Rift Kinetic Port in the platform turning under load. */
   public void receiveKinetic(int var1) {
      if (this.formed && var1 > 0) {
         this.energy.set(this.energy.getEnergyStored() + var1);
         this.setChanged();
      }
   }

   public int comparator() {
      return Math.round(15.0F * this.energy.getEnergyStored() / (float)CAPACITY);
   }

   /** Comparators on the platform's Power Ports are told when the reading changes. */
   private void tellComparators(ServerLevel var1) {
      int var2 = this.comparator();
      if (var2 != this.lastComparator) {
         this.lastComparator = var2;
         for (BlockPos var4 : this.floorCells()) {
            BlockState var5 = var1.getBlockState(var4);
            if (var5.is(ModBlocks.RIFT_POWER_PORT.get())) {
               var1.updateNeighbourForOutputSignal(var4, var5.getBlock());
            }
         }
      }
   }

   /** A pipe or port holding this gate's power handler lets go when the gate forms, unforms, goes or unloads. */
   private void dropCaps() {
      if (this.level instanceof ServerLevel var1) {
         for (BlockPos var3 : this.floorCells()) {
            if (var1.isLoaded(var3)) {
               var1.invalidateCapabilities(var3);
            }
         }
      }
   }

   private int draw() {
      if (!this.powerOn) {
         return 0;
      }
      return DRAW_POWER + (this.partner != null ? DRAW_LINK : 0) + DRAW_NOTCH * this.fieldSteps / 20 + (this.membrane() ? DRAW_OPEN : 0);
   }

   /** Can the store cover a second of this draw? ("Powered" is never a single tick that happened to be paid.) */
   private boolean affords(int var1) {
      return this.energy.getEnergyStored() >= var1 * 20;
   }

   // ---- structure
   private List<BlockPos> floorCells() {
      List<BlockPos> var1 = new ArrayList<>();
      Direction var2 = this.facing();
      for (int var3 = -this.shape().halfAlong; var3 <= this.shape().halfAlong; var3++) {
         for (int var4 = -this.shape().halfDeep; var4 <= this.shape().halfDeep; var4++) {
            var1.add(this.worldPosition.offset(GateShape.turn(var3, 0, var4, var2)));
         }
      }
      return var1;
   }

   private boolean floorWhole(ServerLevel var1) {
      for (BlockPos var3 : this.floorCells()) {
         if (!var1.getBlockState(var3).is(FLOOR)) {
            return false;
         }
      }
      return true;
   }

   /** Is the space the body, the desk, the consoles and the opening need free (or already ours)? */
   private boolean roomFor(ServerLevel var1) {
      List<BlockPos> var2 = new ArrayList<>(this.shape().body());
      var2.addAll(this.shape().desk());
      var2.addAll(this.shape().opening());
      var2.add(this.shape().console(0));
      var2.add(this.shape().console(1));
      var2.add(this.shape().console(2));
      for (BlockPos var4 : var2) {
         BlockState var5 = var1.getBlockState(this.cell(var4));
         // a structure cell here before this gate has formed belongs to another machine
         // 2.165: Create track in the opening's bottom row is the owner's line through the gate: the gate stands over it
         if (!var5.canBeReplaced() && !ControllingConsoles.isConsole(var5) && !ModBlocks.isThreshold(var5) && !(var4.getY() == 1 && this.shape().threshold(var4) && CreateHook.isTrack(var5))) {
            return false;
         }
      }
      return true;
   }

   /** Set down by hand or by the builder stick: its name (from a renamed item), and a word at once if it cannot form. */
   void placed(ServerLevel var1, String var2, @Nullable ServerPlayer var3) {
      if (!var2.isBlank()) {
         this.gateName = var2.strip().substring(0, Math.min(24, var2.strip().length()));
      }
      this.checkStructure(var1);
      if (!this.formed && !this.blocked && var3 != null) {
         TimeBubble.bar(var3, Component.translatable("ui.riftwalk.gate.unformed"));
         this.saidNeedsPlatform = true;
      }
   }

   void checkStructure(ServerLevel var1) {
      boolean var2 = this.floorWhole(var1);
      boolean var3 = var2 && (this.formed || this.roomFor(var1));
      if (var2 && !var3 != this.blocked) {
         // the platform is whole but something stands where the gate goes: say so, once
         this.blocked = !var3;
         if (this.blocked) {
            this.say(var1, "ui.riftwalk.gate.blocked");
         }
         this.sync();
      } else if (!var2) {
         this.blocked = false;
      }
      if (var3) {
         this.standBody(var1);
         // every few seconds anything unseen in its own space that is not part of its present shape is taken away
         // (a cell left by an older shape of the model, or by a desk that stood somewhere else)
         if (this.sweepIn-- <= 0) {
            this.sweepIn = 4;
            this.sweepSpace(var1, true);
         }
      }
      if (var3 != this.formed) {
         this.formed = var3;
         this.dropCaps();
         if (var3) {
            var1.playSound(null, this.worldPosition.above(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.6F);
            this.enrol(var1);
            this.say(var1, "ui.riftwalk.gate.formed", this.label());
            this.tendConsoles(var1);
         } else {
            this.unform(var1);
         }
         this.sync();
      } else if (var3 && var1.getGameTime() % 40L == 25L) {
         this.tendConsoles(var1);
      }
   }

   /** The body, the desk and the opening: set wherever the world lets it, and every solid cell it sets is written down. */
   private void standBody(ServerLevel var1) {
      BlockState var2 = ModBlocks.RIFT_STRUCTURE.get().defaultBlockState();
      List<BlockPos> var3 = new ArrayList<>(this.shape().body());
      var3.addAll(this.shape().desk());
      boolean var4 = false;
      for (BlockPos var6 : var3) {
         BlockPos var7 = this.cell(var6);
         BlockState var8 = var1.getBlockState(var7);
         if (!var8.is(ModBlocks.RIFT_STRUCTURE.get()) && var8.canBeReplaced()) {
            var1.setBlock(var7, var2, 3);
            if (!this.body.contains(var7)) {
               this.body.add(var7.immutable());
               var4 = true;
            }
         }
      }
      BlockState var9 = ModBlocks.RIFT_GATE_THRESHOLD.get().defaultBlockState();
      for (BlockPos var11 : this.shape().opening()) {
         BlockPos var12 = this.cell(var11);
         BlockState var13 = var1.getBlockState(var12);
         if (var11.getY() == 1 && CreateHook.isTrack(var13)) {
            // 2.165: a track the gate was built over: kept (drawn in the opening while the gate stands, put back when it goes)
            this.planeRails.put(var11.getX(), var13);
            var1.removeBlockEntity(var12);
            var1.setBlock(var12, var9, 2);
            var4 = true;
         } else if (!ModBlocks.isThreshold(var13) && var13.canBeReplaced()) {
            var1.setBlock(var12, var9, 3);
         }
      }
      if (var4) {
         this.setChanged();
      }
   }

   /**
    * Take away unseen cells in the gate's own space (over its 15 x 7 platform, 14 high). keep: leave the cells of its
    * present body, desk and opening and take only what is left over; otherwise take them all.
    */
   private void sweepSpace(ServerLevel var1, boolean var2) {
      Direction var3 = this.facing();
      BlockPos.MutableBlockPos var4 = new BlockPos.MutableBlockPos();
      for (int var5 = 1; var5 <= this.shape().height; var5++) {
         for (int var6 = -this.shape().halfAlong; var6 <= this.shape().halfAlong; var6++) {
            for (int var7 = -this.shape().halfDeep; var7 <= this.shape().halfDeep; var7++) {
               BlockPos var8 = GateShape.turn(var6, var5, var7, var3);
               var4.set(this.worldPosition.getX() + var8.getX(), this.worldPosition.getY() + var8.getY(), this.worldPosition.getZ() + var8.getZ());
               BlockState var9 = var1.getBlockState(var4);
               BlockPos var10 = new BlockPos(var6, var5, var7);
               boolean var11 = var9.is(ModBlocks.RIFT_STRUCTURE.get()) && !(var2 && this.shape().solid(var10))
                  || ModBlocks.isThreshold(var9) && !(var2 && this.shape().threshold(var10));
               if (var11 && var2 && var9.is(ModBlocks.RIFT_STRUCTURE.get()) && RiftDebugCommands.claimedNotGate(var1, var4)) {
                  var11 = false;       // (review C7) another machine's cell standing on this platform (a Ward Pylon's foot): not the gate's to take
               }
               if (var11) {
                  var1.setBlock(var4, Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
      }
   }

   private void removeStructure(ServerLevel var1) {
      for (BlockPos var3 : this.body) {
         if (var1.getBlockState(var3).is(ModBlocks.RIFT_STRUCTURE.get())) {
            var1.setBlock(var3, Blocks.AIR.defaultBlockState(), 3);
         }
      }
      this.body.clear();
      // and its whole space, whatever shape it was first built to
      this.sweepSpace(var1, false);
      // 2.165: the track it was built over goes back where it was
      for (java.util.Map.Entry<Integer, BlockState> var4 : this.planeRails.entrySet()) {
         BlockPos var5 = this.cell(new BlockPos(var4.getKey(), 1, 0));
         if (var1.getBlockState(var5).canBeReplaced()) {
            var1.setBlock(var5, var4.getValue(), 3);
         }
      }
      this.planeRails.clear();
   }

   private void clearConsoles(ServerLevel var1) {
      for (int var2 = 0; var2 < DESIGNS.length; var2++) {
         BlockPos var3 = this.cell(this.shape().console(var2));
         if (ControllingConsoles.isConsole(var1.getBlockState(var3))) {
            var1.removeBlock(var3, false);
         }
      }
      if (com.riftwalk.compat.lac.LightsControls.active()) {
         com.riftwalk.compat.lac.GateSigns.clear(var1, this.worldPosition, this.facing(), this.shape());
      }
      CreateHook.dropLinks(var1, this.worldPosition);
   }

   private static final String[] DESIGNS = {"gate_control", "gate_route", "gate_trains"};

   /** Each console is looked after on its own, by where it belongs: on the two outer cells of the desk, the operator looking at the gate's front. */
   private void tendConsoles(ServerLevel var1) {
      if (com.riftwalk.compat.lac.LightsControls.active()) {
         // 2.167: the boards over the opening and the lights on the buttresses (Lights & Controls)
         String var5 = this.partner != null ? this.partnerName : this.destName;
         String var6 = this.partner != null ? this.far(this.partner) : this.destFar;
         com.riftwalk.compat.lac.GateSigns.tend(var1, this.worldPosition, this.facing(), this.shape(), fit(this.label()),
            var5.isEmpty() ? "NO GATE SET" : fit("TO " + var5), this.state == State.OPEN ? "OPEN" : fit(var6));
      }
      if (ControllingConsoles.block() == null) {
         return;
      }
      for (int var2 = 0; var2 < DESIGNS.length; var2++) {
         BlockPos var3 = this.cell(this.shape().console(var2));
         BlockState var4 = var1.getBlockState(var3);
         if (!ControllingConsoles.isConsole(var4) && var4.canBeReplaced() && var1.getBlockState(var3.below()).is(ModBlocks.RIFT_STRUCTURE.get())) {
            ControllingConsoles.place(var1, var3, this.facing().getOpposite(), this.worldPosition, DESIGNS[var2]);
         }
      }
   }

   /** The platform is no longer whole: everything the gate stood goes, and whatever it was doing stops here. */
   private void unform(ServerLevel var1) {
      RiftGateBlockEntity var2 = this.partnerNow(var1);
      this.clearConsoles(var1);
      this.removeStructure(var1);
      this.resign(var1);
      this.drop();
      if (var2 != null) {
         var2.partnerLost((ServerLevel)var2.level);
      }
   }

   /** Everything off and at rest, at once. A wreck stays a wreck. */
   private void drop() {
      this.released(this.partner);
      this.powerOn = this.linkOn = this.stopping = this.cutLink = this.darkAfterSeal = this.restAfterSeal = this.venting = this.traffic = this.creeping = false;
      this.partner = null;
      this.partnerName = "";
      this.fieldSteps = this.fieldTo = 0;
      this.knob = 0;
      this.watch.clear();
      this.transit.clear();
      this.marks.clear();
      if (this.state != State.BROKEN) {
         this.pPower = this.pLink = this.pOpen = this.pClear = 0.0F;
         this.state = State.OFF;
         this.stateAt = this.level != null ? this.level.getGameTime() : 0L;
      }
   }

   /** The controller is being taken away. */
   void dismantle(ServerLevel var1) {
      CreateHook.gateGone(var1, this.me());      // 2.164: its train lines are taken up first (their track binds to the opening)
      RiftGateBlockEntity var2 = this.partnerNow(var1);
      this.clearConsoles(var1);
      this.removeStructure(var1);
      this.resign(var1);
      this.formed = false;
      this.drop();
      this.dropCaps();
      if (var2 != null) {
         var2.partnerLost((ServerLevel)var2.level);
      }
   }

   /**
    * 3.1: renamed with a name tag. Up to 24 letters; if another gate already has the name, the first free number is
    * put after it (as when a gate is first set down). Gates linked or set to this one see the new name.
    */
   public boolean rename(ServerLevel var1, String var2, @Nullable ServerPlayer var3) {
      String var4 = var2 == null ? "" : var2.strip();
      if (var4.isEmpty()) {
         return false;
      }
      this.gateName = var4.substring(0, Math.min(24, var4.length()));
      this.enrol(var1);
      this.setChanged();
      this.sync();
      var1.playSound(null, this.worldPosition, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.2F);
      if (var3 != null) {
         TimeBubble.bar(var3, Component.translatable("ui.riftwalk.gate.renamed", this.label()));
      }
      return true;
   }

   // ---- the network
   private String label() {
      return this.gateName.isEmpty() ? "Gate" : this.gateName;
   }

   private void enrol(ServerLevel var1) {
      GateNetwork var2 = GateNetwork.of(var1.getServer());
      String var3 = var2.freeName(this.me(), this.label());
      if (!var3.equals(this.gateName)) {
         this.gateName = var3;
         this.setChanged();
      }
      var2.register(this.me(), var3, this.facing());
   }

   private void resign(ServerLevel var1) {
      GateNetwork.of(var1.getServer()).unregister(this.me());
   }

   private String far(GlobalPos var1) {
      if (!var1.dimension().equals(this.level.dimension())) {
         return var1.dimension().location().getPath();
      }
      return (int)Math.sqrt(var1.pos().distSqr(this.worldPosition)) + " m";
   }

   /** PREV and NEXT: step through the other gates, nearest first (other dimensions after this one). */
   private void stepDestination(ServerLevel var1, int var2) {
      GateNetwork var3 = GateNetwork.of(var1.getServer());
      this.enrol(var1);
      GlobalPos var4 = this.me();
      List<GateNetwork.Gate> var5 = new ArrayList<>();
      for (GateNetwork.Gate var7 : var3.gates()) {
         if (!var7.at().equals(var4)) {
            var5.add(var7);
         }
      }
      if (var5.isEmpty()) {
         this.dest = null;
         this.refuse(var1, "ui.riftwalk.gate.no_gates");
         return;
      }
      var5.sort(Comparator.comparingDouble((GateNetwork.Gate g) -> (g.at().dimension().equals(var4.dimension()) ? 0.0 : 1.0E12) + g.at().pos().distSqr(var4.pos())));
      int var8 = -1;
      for (int var9 = 0; var9 < var5.size(); var9++) {
         if (var5.get(var9).at().equals(this.dest)) {
            var8 = var9;
         }
      }
      GateNetwork.Gate var10 = var5.get(var8 < 0 ? (var2 > 0 ? 0 : var5.size() - 1) : Math.floorMod(var8 + var2, var5.size()));
      this.dest = var10.at();
      var1.playSound(null, this.worldPosition.above(2), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
      this.say(var1, "ui.riftwalk.gate.dest", var10.name(), this.far(var10.at()));
      this.sync();
   }

   // ---- the other gate
   /** The gate standing at a place. load: bring its chunk in if it is not (LINK does; nothing else may). */
   @Nullable
   private static RiftGateBlockEntity gateAt(ServerLevel var0, @Nullable GlobalPos var1, boolean var2) {
      if (var1 == null) {
         return null;
      }
      ServerLevel var3 = var0.getServer().getLevel(var1.dimension());
      if (var3 == null) {
         return null;
      }
      if (var2) {
         hold(var3, var1.pos());
      } else if (!var3.isLoaded(var1.pos())) {
         return null;
      }
      return var3.getBlockEntity(var1.pos()) instanceof RiftGateBlockEntity var4 && !var4.isRemoved() ? var4 : null;
   }

   private static void hold(ServerLevel var0, BlockPos var1) {
      ChunkPos var2 = new ChunkPos(var1);
      // radius 3 (what a vanilla portal holds): the gate's own chunk and the ones round it tick entities, so an arrival is not left frozen
      var0.getChunkSource().addRegionTicket(PARTNER, var2, 3, var2);
   }

   /** The gate this one is linked to, if its chunk is loaded and it still stands linked to this one. */
   @Nullable
   private RiftGateBlockEntity partnerNow(ServerLevel var1) {
      RiftGateBlockEntity var2 = gateAt(var1, this.partner, false);
      return var2 != null && var2.formed && this.me().equals(var2.partner) ? var2 : null;
   }

   /**
    * 3.1: this gate is letting go of the gate it was linked to. If that gate is out of loading range it cannot be told,
    * so the gate network notes it, and that gate lets go of its side when it is next loaded or asked to link.
    */
   private void released(@Nullable GlobalPos var1) {
      if (this.level instanceof ServerLevel var2) {
         GateNetwork var3 = GateNetwork.of(var2.getServer());
         var3.clearLetGo(this.me());
         if (var1 != null && !var1.equals(this.me())) {
            if (var3.gate(var1) != null && gateAt(var2, var1, false) == null) {
               // not loaded: noted for when it is (a loaded gate is told by the release itself, or sees it on its tick)
               var3.letGo(var1, this.me());
            }
         }
      }
   }

   /** 3.1: the gate this one is linked to let go of it while this one was out of loading range. */
   private boolean letGoOf(ServerLevel var1) {
      return this.partner != null && GateNetwork.of(var1.getServer()).wasLetGo(this.me(), this.partner);
   }

   /**
    * 3.1: asked to link with this gate, which still holds an old link. Is that link real? The gate it names is looked
    * at (its chunk brought in for a moment if it has to be): if that gate let go, is gone, or is linked elsewhere, the
    * old link is stale and this gate starts letting go of it. True if it was stale.
    */
   boolean clearStaleLink(ServerLevel var1, GlobalPos var2) {
      if (this.partner == null || this.cutLink || this.state == State.UNLINKING) {
         return false;
      }
      boolean var3 = this.letGoOf(var1) || this.partner.equals(var2);
      if (!var3) {
         RiftGateBlockEntity var4 = gateAt(var1, this.partner, true);
         var3 = var4 == null || !var4.formed || !this.me().equals(var4.partner);
      }
      if (var3) {
         if (RiftConfig.logActivity()) {
            RiftWalkMod.LOGGER.info("[Rift Walk] gate {} let go of a stale link to {}", this.label(), this.partnerName);
         }
         this.partnerLost(var1);
      }
      return var3;
   }

   /** Is the other gate's chunk loaded? While it is not, nothing about the pair is decided. */
   private boolean partnerLoaded(ServerLevel var1) {
      if (this.partner == null) {
         return false;
      }
      ServerLevel var2 = var1.getServer().getLevel(this.partner.dimension());
      return var2 != null && var2.isLoaded(this.partner.pos());
   }

   /** How far the index ring's gold mark is parked from the pointer at the crown (radians; the model's "mark" is measured from level). */
   private static final float MARK_TO_POINTER = 0.589F;

   /**
    * How far LINK turns the index ring (radians, counter-clockwise seen from the front). A gate straight ahead brings
    * the gold mark under the pointer at the crown; one off to the right or left leaves it that much to the right or
    * left of the pointer. (A gate in another dimension has a fixed bearing of its own.) It is always most of a
    * radian at least, and up to a turn more, so the ring is seen to turn whatever the bearing.
    */
   private float bearingTo(GlobalPos var1) {
      double var2 = (var1.dimension().location().hashCode() & 0xFF) / 256.0 * Math.PI * 2.0 - Math.PI;
      if (var1.dimension().equals(this.level.dimension())) {
         BlockPos var4 = var1.pos().subtract(this.worldPosition);
         int[] var5 = GateShape.local(new BlockPos(var4.getX(), 0, var4.getZ()), this.facing());
         if (var5[0] != 0 || var5[2] != 0) {
            var2 = Math.atan2(var5[0], var5[2]);
         }
      }
      double var6 = MARK_TO_POINTER - var2;
      while (var6 < 0.9) {
         var6 += Math.PI * 2.0;
      }
      while (var6 >= 0.9 + Math.PI * 2.0) {
         var6 -= Math.PI * 2.0;
      }
      return (float)var6;
   }

   // ---- words and sounds
   private void say(ServerLevel var1, String var2, Object... var3) {
      Vec3 var4 = this.middle();
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 24.0 * 24.0) {
            TimeBubble.bar(var6, Component.translatable(var2, var3));
         }
      }
   }

   /** A control thrown out of turn: it goes back (the consoles are told where the switches really stand) and says why. */
   private void refuse(ServerLevel var1, String var2, Object... var3) {
      if (this.autoAsking) {
         return;          // 3.1: AUTO asking for a link on a train's behalf is not told off out loud each time it is turned down
      }
      this.say(var1, var2, var3);
      var1.playSound(null, this.worldPosition.above(2), SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
      this.sync();
   }

   private void play(ServerLevel var1, SoundEvent var2, float var3, float var4) {
      // 3.3 (owner: "gates sound are loud and a little annoying"): scaled by the config's gateVolume (0.5 by default)
      float var6 = var3 * RiftConfig.gateVolume();
      if (var6 <= 0.0F) {
         return;
      }
      Vec3 var5 = this.middle();
      var1.playSound(null, var5.x, var5.y, var5.z, var2, SoundSource.BLOCKS, var6, var4);
   }

   /** What it is doing, for whoever right-clicks the controller, the body or a port in the platform. */
   public void tellStatus(ServerPlayer var1) {
      if (!this.formed) {
         TimeBubble.bar(var1, Component.translatable(this.blocked ? "ui.riftwalk.gate.blocked" : "ui.riftwalk.gate.unformed"));
         return;
      }
      TimeBubble.bar(var1, Component.translatable("ui.riftwalk.gate.status", this.label(), Component.translatable("ui.riftwalk.gate.state." + this.state.name().toLowerCase(java.util.Locale.ROOT)),
         Math.round(100.0F * this.energy.getEnergyStored() / CAPACITY)));
   }

   private void enter(State var1) {
      if (this.level instanceof ServerLevel var2 && var1 != this.state) {
         this.turnSounds(var2, var1);
      }
      this.state = var1;
      this.stateAt = this.level != null ? this.level.getGameTime() : 0L;
      this.sync();
   }

   /**
    * (review 2.163 C1) A step turned round part-way: the sounds of the way it was going that are still playing are
    * stopped, and the sound of a part the way back has already passed the start of (the seam zipping shut, the arms
    * folding, a pair of shoes letting go) is played at once rather than missed.
    */
   private void turnSounds(ServerLevel var1, State var2) {
      if (var2 == State.SEALING) {
         float o = this.pOpen;
         this.stopSounds(var1, o < UNFOLD_AT + 72 ? this.sfx(ModSounds.GATE_UNFOLD) : null, o >= CHARGE_AT && o < BEAM_AT + 4 ? this.sfx(ModSounds.GATE_CHARGE) : null,
            o >= BEAM_AT && o < BEAM_AT + 48 ? this.sfx(ModSounds.GATE_BEAM) : null, o >= RIP_AT && o < RIP_AT + 30 ? this.sfx(ModSounds.GATE_RIP) : null,
            o >= BILLOW_AT && o < BILLOW_AT + 30 ? this.sfx(ModSounds.GATE_BILLOW) : null);
         if (o > SEAM_AT && o <= ZIP_AT) {
            this.play(var1, this.sfx(ModSounds.GATE_ZIP), 3.0F, 1.0F);
         } else if (o > UNFOLD_AT && o <= FOLD_AT) {
            this.play(var1, this.sfx(ModSounds.GATE_FOLD), 2.5F, 1.0F);
         }
      } else if (var2 == State.UNLINKING) {
         for (int v = 0; v < 3; v++) {
            if (this.pLink > SHOE_HIT[2 - v] && this.pLink <= RELEASE_AT[v]) {
               this.play(var1, this.sfx(ModSounds.GATE_UNLINK), 2.5F, 1.06F - 0.06F * v);
               break;
            }
         }
      }
   }

   private void stopSounds(ServerLevel var1, @Nullable SoundEvent... var2) {
      Vec3 var3 = this.middle();
      for (SoundEvent var4 : var2) {
         if (var4 == null) {
            continue;
         }
         net.minecraft.network.protocol.game.ClientboundStopSoundPacket var5 = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(var4.getLocation(), SoundSource.BLOCKS);
         for (ServerPlayer var6 : var1.players()) {
            if (var6.distanceToSqr(var3) < 64.0 * 64.0) {
               var6.connection.send(var5);
            }
         }
      }
   }

   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   /** The strain and the ripples, to whoever is watching; not worth marking the chunk for saving. */
   private void syncSoft() {
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 2);
      }
   }

   /** Is the gate at work on its opening (anywhere from the arms unfolding to the seam zipped shut again)? It draws its opening power then. */
   private boolean membrane() {
      return this.pOpen > 0.0F && (this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.SEALING || this.state == State.WARNING);
   }

   /**
    * 2.163: is there something in the opening that a thing can meet: the seam, the tear or the sheet? Until the seam
    * is struck (the arms are still unfolding and charging) the opening is air, and what passes passes.
    */
   private boolean seamUp() {
      return this.membrane() && this.pOpen >= SEAM_AT;
   }

   // ---- the controls
   private void setPower(ServerLevel var1, boolean var2) {
      if (var2) {
         if (this.powerOn && this.stopping) {
            this.refuse(var1, "ui.riftwalk.gate.stopping");
         } else if (!this.powerOn) {
            if (this.state == State.POWERDOWN || this.state == State.SEALING || this.state == State.UNLINKING) {
               this.refuse(var1, "ui.riftwalk.gate.stopping");
            } else if (!this.affords(DRAW_POWER)) {
               this.refuse(var1, "ui.riftwalk.gate.no_power");
            } else {
               this.powerOn = true;
               this.deadTicks = 0;
               if (this.state == State.OFF) {
                  this.play(var1, this.sfx(ModSounds.GATE_POWER_ON), 2.0F, 1.0F);
                  this.enter(State.POWERING);
               } else {
                  this.sync();
               }
            }
         }
      } else if (this.powerOn && !this.stopping) {
         if (this.heldByLane(var1)) {
            return;
         }
         this.stop(var1);
      }
   }

   /** The ordinary shut-down, from wherever it is: seal, the field down, the link released, the power off. In order, at the same pace. */
   private void stop(ServerLevel var1) {
      switch (this.state) {
         case OFF:
            this.powerOn = false;
            this.sync();
            return;
         case BROKEN:
         case RECOVERING:
            // a wreck is not run down: its power is switched off and it stays as it stands
            this.powerOn = false;
            this.sync();
            return;
         case POWERING:
         case IDLE:
            this.stopping = true;
            this.play(var1, this.sfx(ModSounds.GATE_POWER_OFF), 2.0F, 1.0F);
            this.enter(State.POWERDOWN);
            break;
         case LINKING:
            this.stopping = true;
            this.beginUnlink(var1, true);
            break;
         case OPENING:
         case OPEN:
         case EASING:
         case WARNING:
            this.stopping = true;
            this.beginSeal(var1, true, null);
            break;
         default:
            // LINKED: the tick takes the field down and then releases the link. SEALING, UNLINKING, POWERDOWN: it carries on down
            this.stopping = true;
            this.sync();
      }
      this.say(var1, "ui.riftwalk.gate.stopping");
   }

   private void setLink(ServerLevel var1, boolean var2) {
      if (var2) {
         if (this.linkOn && !this.cutLink && this.state != State.UNLINKING) {
            return;
         }
         if (this.state == State.BROKEN || this.state == State.RECOVERING) {
            this.refuse(var1, "ui.riftwalk.gate.need_reset");
         } else if (this.stopping || this.cutLink || this.state == State.UNLINKING || this.state == State.POWERDOWN) {
            this.refuse(var1, "ui.riftwalk.gate.stopping");
         } else if (!this.powerOn || this.state == State.OFF) {
            this.refuse(var1, "ui.riftwalk.gate.no_power");
         } else if (this.state == State.POWERING) {
            this.refuse(var1, "ui.riftwalk.gate.powering");
         } else if (this.state != State.IDLE) {
            this.refuse(var1, "ui.riftwalk.gate.busy");
         } else if (this.dest == null || GateNetwork.of(var1.getServer()).gate(this.dest) == null) {
            this.refuse(var1, "ui.riftwalk.gate.no_dest");
         } else if (!this.affords(DRAW_POWER + DRAW_LINK)) {
            this.refuse(var1, "ui.riftwalk.gate.no_power");
         } else {
            // the other gate's chunk is brought in for this, and held while the pair is linked
            RiftGateBlockEntity var3 = gateAt(var1, this.dest, true);
            if (var3 == null || !var3.formed || var3 == this) {
               if (var3 == null) {
                  // the list still had a gate that is no longer in the world: it is struck off
                  GateNetwork.of(var1.getServer()).unregister(this.dest);
                  this.dest = null;
               }
               this.refuse(var1, "ui.riftwalk.gate.partner_gone");
            } else if (!var3.powerOn || var3.state == State.OFF || var3.state == State.POWERING || var3.state == State.POWERDOWN) {
               this.refuse(var1, "ui.riftwalk.gate.partner_off");
            } else if (var3.partner != null && var3.clearStaleLink((ServerLevel)var3.level, this.me())) {
               // 3.1: it was holding an old link nobody holds the other end of (it was out of loading range when that
               // gate let go). It is letting go of it now
               this.refuse(var1, "ui.riftwalk.gate.partner_clearing");
            } else if (var3.state != State.IDLE || var3.partner != null || var3.stopping) {
               this.refuse(var1, "ui.riftwalk.gate.partner_busy");
            } else if (Wards.blocks(var1, this.middle(), Wards.RIFTS, 0.35F)) {
               // (review C6) the wards are asked last, when the link is about to be made: a LINK refused for another reason costs them nothing
               this.refuse(var1, "ui.riftwalk.gate.warded");
            } else if (Wards.blocks(var3.level, var3.middle(), Wards.RIFTS, 0.35F)) {
               this.refuse(var1, "ui.riftwalk.gate.partner_warded");
            } else {
               // one operator runs the pair: the other gate takes this one's field and safety settings
               var3.knob = this.knob;
               var3.safetyOff = this.safetyOff;
               this.beginLink(var1, var3, true);
               var3.beginLink((ServerLevel)var3.level, this, false);
            }
         }
      } else if (this.linkOn) {
         if (this.stopping || this.cutLink) {
            // it is letting go already. (The consoles are told the switch stands at off as soon as a shut-down begins,
            // and pass that back as a switch thrown: that is not a second request)
         } else if (this.membrane() || this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING || this.state == State.SEALING) {
            this.refuse(var1, "ui.riftwalk.gate.seal_first");
         } else if (!this.powerOn || this.state == State.OFF) {
            // (review C3) no step is started by its own switch without power. (A dark gate does let go when the
            // other gate of the pair releases: its shoes are held by the link, not by its own power)
            this.refuse(var1, "ui.riftwalk.gate.no_power");
         } else if (this.state != State.UNLINKING && !this.cutLink) {
            this.beginUnlink(var1, true);
         }
      }
   }

   private void beginLink(ServerLevel var1, RiftGateBlockEntity var2, boolean var3) {
      GateNetwork.of(var1.getServer()).clearLetGo(this.me());
      this.partner = var2.me();
      this.partnerName = var2.label();
      this.linkOn = true;
      this.cutLink = false;
      this.bearing = this.bearingTo(this.partner);
      this.restUntil = Long.MIN_VALUE;
      hold((ServerLevel)var2.level, var2.worldPosition);
      this.say(var1, var3 ? "ui.riftwalk.gate.linking" : "ui.riftwalk.gate.joined", var2.label());
      this.enter(State.LINKING);
   }

   /** The link is released: at once if it was still being made, after the field has come down if it was made. Both gates. */
   private void beginUnlink(ServerLevel var1, boolean var2) {
      RiftGateBlockEntity var3 = var2 ? this.partnerNow(var1) : null;
      if (this.state == State.LINKED) {
         this.cutLink = true;
         this.sync();
      } else if (this.state == State.LINKING || this.state == State.OFF && this.partner != null) {
         this.enter(State.UNLINKING);
      } else if (this.partner != null && this.state != State.UNLINKING && this.state != State.BROKEN && this.state != State.RECOVERING) {
         // (review B6) busy with something else (sealing, powering up or down): it lets go when that step is done
         this.cutLink = true;
         if (this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING) {
            this.beginSeal(var1, false, null);
         }
         this.sync();
      }
      if (var3 != null) {
         var3.beginUnlink((ServerLevel)var3.level, false);
      }
   }

   private void turnKnob(ServerLevel var1, int var2, boolean var3) {
      int var4 = Mth.clamp(var2, 0, 4);
      if (var4 > MARK && !this.safetyOff) {
         // past the mark is only obeyed with SAFETY off: the knob goes back to the mark
         var4 = MARK;
         if (var3) {
            this.refuse(var1, "ui.riftwalk.gate.field_past");
         }
      }
      if (var3 && var4 > this.knob && !(this.powerOn && !this.stopping && !this.cutLink && (this.state == State.LINKED || this.passable() || this.state == State.SEALING))) {
         // (review C4) the field is raised on a made link, not before it and not on the way down: the knob goes back
         this.refuse(var1, this.state == State.BROKEN || this.state == State.RECOVERING ? "ui.riftwalk.gate.need_reset"
            : !this.powerOn || this.state == State.OFF ? "ui.riftwalk.gate.no_power" : this.stopping || this.cutLink ? "ui.riftwalk.gate.stopping" : "ui.riftwalk.gate.field_link");
         return;
      }
      if (var3 && var4 < this.knob && var4 < MARK && this.heldByLane(var1)) {
         return;           // 0.3.7.9: the field is not taken from under a train or a walker in the lane: the knob goes back
      }
      if (var4 != this.knob) {
         this.knob = var4;
         if (var3) {
            var1.playSound(null, this.worldPosition.above(2), SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.7F, 0.8F + 0.15F * var4);
            this.say(var1, "ui.riftwalk.gate.field", var4, MARK);
         }
         this.sync();
      }
      RiftGateBlockEntity var5 = var3 ? this.partnerNow(var1) : null;
      if (var5 != null) {
         var5.turnKnob((ServerLevel)var5.level, var4, false);
      }
   }

   private void setSafety(ServerLevel var1, boolean var2, boolean var3) {
      if (var2 == this.safetyOff) {
         return;
      }
      // switching back to safe is always allowed; taking the safety off needs power
      if (var2 && var3 && !this.powerOn) {
         this.refuse(var1, "ui.riftwalk.gate.no_power");
         return;
      }
      // 2.167: with a card reader tuned to the gate, SAFE OFF needs a card swiped first
      if (var2 && var3 && !com.riftwalk.compat.CardLock.ok(var1, this)) {
         this.refuse(var1, "ui.riftwalk.card.swipe");
         return;
      }
      this.safetyOff = var2;
      if (!var2 && this.knob > MARK) {
         this.knob = MARK;
      }
      var1.playSound(null, this.worldPosition.above(2), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.2F, var2 ? 0.7F : 1.1F);
      if (var3) {
         this.say(var1, var2 ? "ui.riftwalk.gate.safety_off" : "ui.riftwalk.gate.safety_on");
      }
      this.sync();
      RiftGateBlockEntity var4 = var3 ? this.partnerNow(var1) : null;
      if (var4 != null) {
         var4.setSafety((ServerLevel)var4.level, var2, false);
      }
   }

   private void pressOpen(ServerLevel var1) {
      long var2 = var1.getGameTime();
      if (this.state == State.BROKEN || this.state == State.RECOVERING) {
         this.refuse(var1, "ui.riftwalk.gate.need_reset");
      } else if (this.stopping || this.cutLink || this.state == State.UNLINKING || this.state == State.POWERDOWN) {
         this.refuse(var1, "ui.riftwalk.gate.stopping");
      } else if (!this.powerOn || this.state == State.OFF) {
         this.refuse(var1, "ui.riftwalk.gate.no_power");
      } else if (this.state == State.OPEN || this.state == State.OPENING || this.state == State.EASING) {
         this.refuse(var1, "ui.riftwalk.gate.already_open");
      } else if (this.state == State.SEALING || this.state == State.WARNING) {
         this.refuse(var1, "ui.riftwalk.gate.sealing");
      } else if (this.state != State.LINKED) {
         this.refuse(var1, "ui.riftwalk.gate.link_first");
      } else if (var2 < this.restUntil) {
         this.refuse(var1, "ui.riftwalk.gate.resting", (this.restUntil - var2 + 19L) / 20L);
      } else if (this.fieldSteps < MARK * 20) {
         this.refuse(var1, "ui.riftwalk.gate.field_low", this.fieldSteps / 20, MARK);
      } else {
         RiftGateBlockEntity var4 = this.partnerNow(var1);
         if (var4 == null || var4.state != State.LINKED || !var4.powerOn || var4.stopping || var4.cutLink || var4.fieldSteps < MARK * 20 || var2 < var4.restUntil) {
            this.refuse(var1, "ui.riftwalk.gate.partner_unready");
         } else if (!this.affords(this.draw() + DRAW_OPEN)) {
            this.refuse(var1, "ui.riftwalk.gate.no_power");
         } else if (Wards.blocks(var1, this.middle(), Wards.RIFTS, 0.35F)) {
            // asked again here: the ward may have come up since the link was made
            this.refuse(var1, "ui.riftwalk.gate.warded");
         } else if (Wards.blocks(var4.level, var4.middle(), Wards.RIFTS, 0.35F)) {
            this.refuse(var1, "ui.riftwalk.gate.partner_warded");
         } else {
            this.beginOpen(var1);
            var4.beginOpen((ServerLevel)var4.level);
         }
      }
   }

   private void beginOpen(ServerLevel var1) {
      this.transit.clear();
      this.play(var1, this.sfx(ModSounds.GATE_CHIME), 2.5F, 1.0F);
      this.say(var1, "ui.riftwalk.gate.opening");
      this.enter(State.OPENING);
   }

   /**
    * 0.3.7.9 (owner: "gates close when trains and people are in lane"): what is in the corridor between this gate and
    * its partner. 0 nothing, 1 a train, 2 someone on foot. The operator's own ways of closing (SEAL, POWER off, the
    * FIELD knob turned down) are refused while it is not 0. The emergency stop and a failing field still close it.
    */
   private int laneBusy(ServerLevel var1) {
      RiftGateBlockEntity var2 = this.partnerNow(var1);
      if (CreateHook.trainInLane(var1, this) || var2 != null && CreateHook.trainInLane((ServerLevel)var2.level, var2)) {
         return 1;
      }
      return CreateHook.playerInLane(var1, this) || var2 != null && CreateHook.playerInLane((ServerLevel)var2.level, var2) ? 2 : 0;
   }

   /** Refuse an operator's close with the lane in use. True if it was refused. */
   private boolean heldByLane(ServerLevel var1) {
      if (!this.passable()) {
         return false;
      }
      int var2 = this.laneBusy(var1);
      if (var2 == 0) {
         return false;
      }
      this.refuse(var1, var2 == 1 ? "ui.riftwalk.gate.train_in_lane" : "ui.riftwalk.gate.people_in_lane");
      return true;
   }

   private void pressSeal(ServerLevel var1) {
      if (this.heldByLane(var1)) {
         return;
      }
      if (this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING) {
         this.beginSeal(var1, true, "ui.riftwalk.gate.sealing");
      } else if (this.state == State.SEALING) {
         this.say(var1, "ui.riftwalk.gate.sealing");
      } else {
         this.refuse(var1, "ui.riftwalk.gate.not_open");
      }
   }

   /** The ordinary seal: barriers up, wait for the plane to clear, the membrane narrows to the seam, the seam zips shut. Both gates. */
   private void beginSeal(ServerLevel var1, boolean var2, @Nullable String var3) {
      RiftGateBlockEntity var4 = var2 ? this.partnerNow(var1) : null;
      if (this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING) {
         this.noteTransit(var1);
         this.planeWaitFrom = -1L;
         if (this.pClear > 0.0F) {
            this.play(var1, this.sfx(ModSounds.GATE_BARRIER), 2.0F, 1.0F);
         }
         if (var3 != null) {
            this.say(var1, var3);
         }
         this.enter(State.SEALING);
      }
      if (var4 != null) {
         var4.restAfterSeal |= this.restAfterSeal;
         var4.beginSeal((ServerLevel)var4.level, false, var3);
      }
   }

   private void pressReset(ServerLevel var1) {
      long var2 = var1.getGameTime();
      if (this.state != State.BROKEN) {
         this.refuse(var1, "ui.riftwalk.gate.reset_nothing");
      } else if (this.safetyOff) {
         this.refuse(var1, "ui.riftwalk.gate.reset_safety");
      } else if (!this.powerOn || !this.affords(DRAW_POWER)) {
         this.refuse(var1, "ui.riftwalk.gate.no_power");
      } else if (var2 - this.stateAt < T_COOL) {
         this.refuse(var1, "ui.riftwalk.gate.cooling", (T_COOL - (var2 - this.stateAt) + 19L) / 20L);
      } else {
         this.play(var1, this.sfx(ModSounds.GATE_RESET), 2.5F, 1.0F);
         this.say(var1, "ui.riftwalk.gate.recovering");
         this.enter(State.RECOVERING);
      }
   }

   // ---- what happens to it
   /** The store cannot cover the draw: whatever it is doing stops, in order, on what it has, and it goes dark. A made link stays made. */
   private void powerFail(ServerLevel var1) {
      this.powerOn = false;
      this.stopping = false;
      switch (this.state) {
         case POWERING:
         case IDLE:
         case LINKED:
            this.play(var1, this.sfx(ModSounds.GATE_POWER_OFF), 2.0F, 1.0F);
            this.enter(State.POWERDOWN);
            break;
         case LINKING:
            this.beginUnlink(var1, true);
            break;
         case OPENING:
         case OPEN:
         case EASING:
         case WARNING:
            this.darkAfterSeal = true;
            this.beginSeal(var1, true, null);
            break;
         case SEALING:
            this.darkAfterSeal = true;
            this.sync();
            break;
         default:
            this.sync();
      }
   }

   /** A Temporal Core's blast reached the gate: its power is cut. It seals if it was open and goes dark. */
   public void knockOut(ServerLevel var1) {
      if (this.powerOn && this.state != State.BROKEN && this.state != State.RECOVERING) {
         this.powerFail(var1);
      }
   }

   /** May a ward with RIFTS on shut this gate? Anything from linking to open, once. */
   public boolean wardCanStop() {
      return this.formed && !this.cutLink && !this.stopping
         && (this.state == State.LINKING || this.state == State.LINKED || this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING);
   }

   /** A ward standing round this gate keeps rifts out: the gate is sealed and its link released, by its own ordinary steps. */
   public void wardShut(ServerLevel var1) {
      this.cutDown(var1);
   }

   /** Down to powered and unlinked by the ordinary steps: seal if open, then the field, then the link. Both gates follow. */
   private void cutDown(ServerLevel var1) {
      if (this.state == State.LINKING) {
         this.beginUnlink(var1, true);
      } else if (this.state == State.LINKED) {
         this.beginUnlink(var1, true);
      } else if (this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING || this.state == State.SEALING) {
         RiftGateBlockEntity var2 = this.partnerNow(var1);
         this.cutLink = true;
         if (var2 != null) {
            var2.cutLink = true;
         }
         this.beginSeal(var1, true, "ui.riftwalk.gate.sealing");
      }
   }

   /** The other gate is gone (broken, its platform taken apart): this one seals if it was open and lets the link go. */
   void partnerLost(ServerLevel var1) {
      if (this.partner == null || this.cutLink || this.state == State.UNLINKING) {
         return;          // nothing to lose, or it is letting go already
      }
      if (this.state == State.BROKEN || this.state == State.RECOVERING) {
         this.released(this.partner);
         this.partner = null;
         this.linkOn = false;
         this.sync();
         return;
      }
      this.say(var1, "ui.riftwalk.gate.partner_lost");
      if (this.state == State.LINKING || this.state == State.LINKED || this.state == State.OFF) {
         this.beginUnlink(var1, false);
      } else {
         // open, opening or sealing: the seal first, then the link. Powering down with a link left made: the link goes when it is dark
         this.cutLink = true;
         this.beginSeal(var1, false, null);
         this.sync();
      }
   }

   // ---- the tick
   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftGateBlockEntity var3) {
      ServerLevel var4 = (ServerLevel)var0;
      ModelBody.ensure(var3, var3.bodySpec(), var3::bodySkip);
      long var5 = var4.getGameTime();
      CreateHook.links(var4, var3, "gate");
      if (var5 % 20L == 5L) {
         var3.checkStructure(var4);
      }
      if (var5 % 20L == 13L) {
         CreateHook.gateLines(var4, var3);      // 2.164: train lines through a gate that is no longer linked to their far end are let go
      }
      if (var5 % 10L == 4L && var3.autoTrains) {
         var3.autoTick(var4, var5);
      }
      if (!var3.testPress.isEmpty() || var3.testField >= 0) {
         var3.testHooks(var4);
      }
      if (!var3.formed) {
         return;
      }
      if (var5 % 200L == 31L) {
         var3.enrol(var4);
      }
      var3.run(var4, var5);
      var3.tellComparators(var4);
      if (var5 % 10L == 4L) {
         var3.refreshDest(var4);
         var3.syncConsoles(var4);
      }
   }

   /** The test's hooks: a control pressed by name, the FIELD knob set to a position. */
   private void testHooks(ServerLevel var1) {
      String var2 = this.testPress;
      int var3 = this.testField;
      this.testPress = "";
      this.testField = -1;
      this.setChanged();
      if (var3 >= 0) {
         this.linkInput(RiftChannels.GATE_FIELD, this.knob, Mth.clamp(var3, 0, 4), 0L);
      }
      switch (var2) {
         case "power_on" -> this.linkInput(RiftChannels.GATE_POWER, 0, 15, 0L);
         case "power_off" -> this.linkInput(RiftChannels.GATE_POWER, 15, 0, 100L);
         case "link_on" -> this.linkInput(RiftChannels.GATE_LINK, 0, 15, 0L);
         case "link_off" -> this.linkInput(RiftChannels.GATE_LINK, 15, 0, 100L);
         case "safety_off" -> this.linkInput(RiftChannels.GATE_SAFETY, 0, 15, 0L);
         case "card" -> this.linkInput(RiftChannels.CARD, 0, 15, 0L);
         case "safety_on" -> this.linkInput(RiftChannels.GATE_SAFETY, 15, 0, 100L);
         case "open" -> this.linkInput(RiftChannels.GATE_OPEN, 0, 15, 0L);
         case "seal" -> this.linkInput(RiftChannels.GATE_SEAL, 0, 15, 0L);
         case "prev" -> this.linkInput(RiftChannels.GATE_PREV, 0, 15, 0L);
         case "next" -> this.linkInput(RiftChannels.GATE_NEXT, 0, 15, 0L);
         case "reset" -> this.linkInput(RiftChannels.GATE_RESET, 0, 15, 0L);
         case "lane" -> this.linkInput(RiftChannels.GATE_LANE, 0, 15, 0L);
         case "rename" -> {
            if (this.level instanceof ServerLevel sl) {
               this.rename(sl, "Renamed Gate", null);
            }
         }
         case "stale_probe" -> {
            // 3.1 test: the gate this one would link to holds a link to a gate far out of range that it has not looked at
            // yet (as when it has just been loaded by this LINK), and LINK is pressed in the same tick
            if (this.level instanceof ServerLevel sl && this.dest != null) {
               RiftGateBlockEntity d = gateAt(sl, this.dest, false);
               if (d != null && d.partner == null && d.state == State.IDLE) {
                  d.partner = GlobalPos.of(sl.dimension(), d.worldPosition.offset(40000, 0, 0));
                  d.partnerName = "Far";
                  d.linkOn = true;
                  d.pLink = T_LINK;
                  d.enter(State.LINKED);
                  this.setLink(sl, true);
               }
            }
         }
         case "graphs" -> {
            if (this.level instanceof ServerLevel sl) {
               RiftWalkMod.LOGGER.info("Rift Walk: test graphs at {}: {}", this.label(), CreateHook.testGraphs(sl, this));
            }
         }
         case "stale_far", "stale_letgo" -> {
            // 3.1 test: as if this gate had been linked to a gate far out of loading range (and, for stale_letgo, that
            // gate had let go of it meanwhile). A position 40000 blocks off stands in for the far gate
            if (this.level instanceof ServerLevel sl && this.partner == null && this.state == State.IDLE) {
               GlobalPos far = GlobalPos.of(sl.dimension(), this.worldPosition.offset(40000, 0, 0));
               this.partner = far;
               this.partnerName = "Far";
               this.linkOn = true;
               this.pLink = T_LINK;
               GateNetwork net = GateNetwork.of(sl.getServer());
               if (var2.equals("stale_letgo")) {
                  net.letGo(this.me(), far);
               }
               this.enter(State.LINKED);
            }
         }
         case "rename_back" -> {
            if (this.level instanceof ServerLevel sl) {
               this.rename(sl, "Gate", null);
            }
         }
         case "walkway" -> {
            if (this.level instanceof ServerLevel sl) {
               RiftWalkMod.LOGGER.info("Rift Walk: test walkway at {}: lane {}", this.worldPosition, CreateHook.testWalkway(sl, this));
               // 0.3.7.0: its side rift, and how many train lanes it leads to (-1: none there)
               RiftWalkMod.LOGGER.info("Rift Walk: test walkway side rift at {}: {} train lanes", this.worldPosition, CreateHook.testSide(sl, this));
            }
         }
         case "track_on" -> this.linkInput(RiftChannels.GATE_TRACK, 0, 15, 0L);
         case "track_off" -> this.linkInput(RiftChannels.GATE_TRACK, 15, 0, 100L);
         case "auto_on" -> this.linkInput(RiftChannels.GATE_AUTO, 0, 15, 0L);
         case "auto_off" -> this.linkInput(RiftChannels.GATE_AUTO, 15, 0, 100L);
         case "stop" -> this.linkInput(RiftChannels.ESTOP, 0, 15, 0L);
         default -> {
         }
      }
   }

   private void run(ServerLevel var1, long var2) {
      float var4 = this.pPower, var5 = this.pLink, var6 = this.pOpen, var7 = this.pClear;
      // power: the draw is paid every tick. Twenty unpaid ticks and it stops; the count is only cleared by a store that covers a second
      if (this.powerOn) {
         int var8 = this.draw();
         if (this.energy.pay(var8)) {
            if (this.affords(var8)) {
               this.deadTicks = 0;
            }
         } else if (++this.deadTicks >= 20) {
            this.deadTicks = 0;
            this.say(var1, "ui.riftwalk.gate.power_lost");
            this.powerFail(var1);
         }
         if (var2 % 20L == 9L) {
            this.setChanged();
         }
      }
      // the other gate: its chunk is held loaded while the pair is linked. If it is gone, this one lets go. While
      // its chunk is not loaded (just after a restart) nothing about the pair is decided
      RiftGateBlockEntity var9 = null;
      if (this.partner != null) {
         // (review C1) only a powered gate holds the other one loaded: a pair left dark with its link made lets both
         // places unload. (review C2) asked for on the first tick after loading too, not up to two seconds later
         if (this.powerOn && (var2 % 40L == 3L || !this.heldOnce)) {
            this.heldOnce = true;
            ServerLevel var10 = var1.getServer().getLevel(this.partner.dimension());
            if (var10 != null) {
               hold(var10, this.partner.pos());
            }
         } else if (!this.powerOn) {
            this.heldOnce = false;
         }
         var9 = this.partnerNow(var1);
         // 3.1: or it let go of this gate while this gate was out of loading range
         if (var9 == null && (this.partnerLoaded(var1) || this.letGoOf(var1))) {
            this.partnerLost(var1);
         }
      }
      // the field follows the knob at a notch a second, while there is a link to hold it on
      boolean var11 = this.state == State.LINKED && !this.stopping && !this.cutLink || this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING
         || this.state == State.SEALING || this.state == State.WARNING;
      int var12 = var11 ? Math.min(this.knob, this.safetyOff ? 4 : MARK) * 20 : 0;
      if (var12 != this.fieldTo) {
         this.fieldTo = var12;
         this.sync();
      }
      if (this.fieldSteps != this.fieldTo) {
         this.fieldSteps += this.fieldSteps < this.fieldTo ? 1 : -1;
      }
      // strain: shed through the vanes with SAFETY on (faster while venting); held, with SAFETY off, and a field past the mark adds to it
      float var13 = this.strain;
      if (!this.safetyOff) {
         this.strain = Math.max(0.0F, this.strain - (this.venting ? 0.004F : 0.002F));
      } else if (this.fieldSteps > MARK * 20 && this.membrane()) {
         this.strain = Math.min(1.0F, this.strain + 0.002F * (this.fieldSteps - MARK * 20) / 20.0F);
      }
      boolean var14 = !this.safetyOff && (this.state == State.OPEN || this.state == State.EASING) && this.strain >= (this.venting ? VENT_AT - 0.1F : VENT_AT);
      if (var14 != this.venting) {
         this.venting = var14;
         if (var14) {
            this.play(var1, this.sfx(ModSounds.GATE_VENT), 2.0F, 1.0F);
         }
         this.sync();
      } else if (this.strain != var13 && var2 % 10L == 7L) {
         this.syncSoft();
      }
      this.creeping = false;
      this.traffic = false;
      long var15 = var2 - this.stateAt;
      switch (this.state) {
         case POWERING:
            this.pPower = Math.min(T_POWER, this.pPower + this.rate());
            if (this.pPower >= T_POWER) {
               // a link left made when the power went is still made. Its FIELD knob went back to nothing with the
               // power; if the other gate is still holding the pair's field, this one takes that setting again
               if (this.partner != null && this.pLink >= T_LINK && var9 != null && var9.powerOn && var9.state != State.OFF && var9.state != State.POWERDOWN) {
                  this.knob = var9.knob;
               }
               this.enter(this.partner != null && this.pLink >= T_LINK ? State.LINKED : State.IDLE);
            }
            break;
         case IDLE:
            if (this.stopping) {
               this.play(var1, this.sfx(ModSounds.GATE_POWER_OFF), 2.0F, 1.0F);
               this.enter(State.POWERDOWN);
            }
            break;
         case LINKING:
            float linkWas = this.pLink;
            this.pLink = Math.min(T_LINK, this.pLink + this.rate());
            for (int var17 = 0; var17 < 3; var17++) {
               if (this.reached(linkWas, this.pLink, SHOE_AT[var17])) {
                  this.play(var1, this.sfx(ModSounds.GATE_SHOE), 2.5F, 0.94F + 0.06F * var17);        // each pair pitched a little apart
               } else if (this.reached(linkWas, this.pLink, PIN_AT[var17])) {
                  this.play(var1, this.sfx(ModSounds.GATE_PIN), 2.0F, 0.96F + 0.04F * var17);         // 2.163: its two locking pins drop home
               }
            }
            if (this.pLink >= T_LINK) {
               this.play(var1, this.sfx(ModSounds.GATE_LINKED), 3.0F, 1.0F);
               this.say(var1, "ui.riftwalk.gate.linked", this.partnerName);
               this.enter(State.LINKED);
            }
            break;
         case LINKED:
            if (this.stopping && !this.cutLink) {
               this.beginUnlink(var1, true);           // the shut-down has got as far as the link: the other gate lets go with this one
            }
            if (this.cutLink && this.fieldSteps <= 0) {
               // the field is down: the shoes release
               this.enter(State.UNLINKING);
            }
            break;
         case OPENING:
            if (this.pOpen < T_OPEN) {
               float openWas = this.pOpen;
               // 2.170: the supersized gate's value is kept to the clip (its steps are not whole frames)
               this.pOpen = this.shape().large ? Math.min(T_OPEN, this.pOpen + this.rate()) : this.pOpen + 1.0F;
               // 2.163: each sound on the frame its part of the open clip begins
               if (this.reached(openWas, this.pOpen, UNFOLD_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_UNFOLD), 2.5F, 1.0F);
               } else if (this.reached(openWas, this.pOpen, CHARGE_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_CHARGE), 2.5F, 1.0F);
               } else if (this.reached(openWas, this.pOpen, BEAM_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_BEAM), 3.0F, 1.0F);
               } else if (this.reached(openWas, this.pOpen, SEAM_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_SEAM), 3.0F, 1.0F);
               } else if (this.reached(openWas, this.pOpen, RIP_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_RIP), 3.0F, 1.0F);
               } else if (this.reached(openWas, this.pOpen, BILLOW_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_BILLOW), 3.0F, 1.0F);
               }
            } else if (this.pClear < T_CLEAR) {
               if (this.pClear <= 0.0F) {
                  this.play(var1, this.sfx(ModSounds.GATE_BARRIER), 2.0F, 1.0F);
               }
               this.pClear = this.shape().large ? Math.min(T_CLEAR, this.pClear + this.rate()) : this.pClear + 1.0F;
            } else {
               // 2.164 (owner: "no message that gate is open"): the open gate and the raised booms say it
               this.enter(State.OPEN);
            }
            break;
         case OPEN:
            this.creeping = true;
            this.creep += Mth.TWO_PI / 1200.0F;         // the index ring creeps one turn a minute
            if (this.creep > Mth.TWO_PI) {
               this.creep -= Mth.TWO_PI;
            }
            if (var9 != null && !var9.passable()) {
               // (review C2) the other gate sealed or went dark while this one was not loaded: this one follows it
               this.beginSeal(var1, false, "ui.riftwalk.gate.sealing");
            } else if (this.fieldSteps < MARK * 20) {
               this.beginSeal(var1, true, "ui.riftwalk.gate.field_drop");
            } else if (this.safetyOff) {
               if (this.strain >= 1.0F) {
                  this.beginWarning(var1, true);
               }
            } else if (this.strain >= 1.0F) {
               this.restAfterSeal = true;
               this.beginSeal(var1, true, "ui.riftwalk.gate.self_seal");
            } else if (this.strain >= EASE_AT) {
               this.beginEase(var1, true);
            }
            break;
         case EASING:
            this.creeping = true;
            this.creep += Mth.TWO_PI / 1200.0F;
            if (!this.easeUp) {
               this.pClear = Math.max(0.0F, this.pClear - this.rate());
               if (var15 >= T_EASE && this.pClear <= 0.0F) {
                  this.easeUp = true;
                  this.play(var1, this.sfx(ModSounds.GATE_BARRIER), 2.0F, 1.0F);
               }
            } else {
               this.pClear = Math.min(T_CLEAR, this.pClear + this.rate());
               if (this.pClear >= T_CLEAR) {
                  this.transit.clear();
                  this.enter(State.OPEN);
               }
            }
            if (this.fieldSteps < MARK * 20) {
               this.beginSeal(var1, true, "ui.riftwalk.gate.field_drop");
            }
            break;
         case SEALING:
            if (this.pClear > 0.0F) {
               this.pClear = this.shape().large ? Math.max(0.0F, this.pClear - this.rate()) : this.pClear - 1.0F;
            } else if (this.pOpen >= T_OPEN && this.planeBusy(var1, var9, var2)) {
               this.traffic = true;                     // the request is held while anything is in the plane
            } else if (this.pOpen > 0.0F) {
               float sealWas = this.pOpen;
               this.pOpen = this.shape().large ? Math.max(0.0F, this.pOpen - this.rate()) : this.pOpen - 1.0F;
               if (this.reached(sealWas, this.pOpen, ZIP_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_ZIP), 3.0F, 1.0F);
               } else if (this.reached(sealWas, this.pOpen, FOLD_AT)) {
                  this.play(var1, this.sfx(ModSounds.GATE_FOLD), 2.5F, 1.0F);      // 2.163: the arms begin to fold
               }
            } else {
               this.transit.clear();
               this.watch.clear();
               this.settleCreep();
               if (this.restAfterSeal) {
                  this.restAfterSeal = false;
                  this.restUntil = var2 + T_REST;
               }
               if (this.darkAfterSeal) {
                  this.darkAfterSeal = false;
                  this.play(var1, this.sfx(ModSounds.GATE_POWER_OFF), 2.0F, 1.0F);
                  this.enter(State.POWERDOWN);
               } else {
                  this.say(var1, "ui.riftwalk.gate.sealed");
                  this.enter(State.LINKED);
               }
            }
            break;
         case UNLINKING:
            float unlinkWas = this.pLink;
            this.pLink = Math.max(0.0F, this.pLink - this.rate());
            for (int var22 = 0; var22 < 3; var22++) {
               if (this.reached(unlinkWas, this.pLink, RELEASE_AT[var22])) {
                  this.play(var1, this.sfx(ModSounds.GATE_UNLINK), 2.5F, 1.06F - 0.06F * var22);       // the pairs let go in reverse order
               }
            }
            if (this.pLink <= 0.0F) {
               this.released(this.partner);
               this.partner = null;
               this.partnerName = "";
               this.linkOn = false;
               this.cutLink = false;
               this.knob = 0;              // (review C4) the FIELD knob goes back with the link: the next link starts from nothing
               this.creep = 0.0F;          // the ring is back on its parked mark
               this.say(var1, "ui.riftwalk.gate.unlinked");
               if (!this.powerOn && this.pPower > 0.0F) {
                  this.play(var1, this.sfx(ModSounds.GATE_POWER_OFF), 2.0F, 1.0F);
               }
               this.enter(this.powerOn ? State.IDLE : (this.pPower > 0.0F ? State.POWERDOWN : State.OFF));
            }
            break;
         case POWERDOWN:
            this.pPower = Math.max(0.0F, this.pPower - this.rate());
            if (this.pPower <= 0.0F) {
               this.powerOn = false;
               this.stopping = false;
               if (this.cutLink && this.partner != null) {
                  // it went dark with a link made and the other gate has gone since: the shoes let go
                  this.enter(State.UNLINKING);
               } else {
                  this.cutLink = false;
                  this.knob = 0;           // (review C4) a knob left up is not obeyed when the power comes back
                  this.enter(State.OFF);
               }
            }
            break;
         case WARNING:
            this.pClear = Math.max(0.0F, this.pClear - this.rate());
            if (var15 > 0L && var15 < T_WARN && var15 % 40L == 0L) {
               this.play(var1, this.sfx(ModSounds.GATE_HORN), 4.0F, 1.0F);
            }
            if (!this.safetyOff) {
               // SAFETY back on in time: it relieves itself the ordinary way
               this.restAfterSeal = true;
               this.beginSeal(var1, true, "ui.riftwalk.gate.self_seal");
            } else if (this.fieldSteps < MARK * 20) {
               this.beginSeal(var1, true, "ui.riftwalk.gate.field_drop");
            } else if (var15 >= T_WARN) {
               this.doBreak(var1, true);
            }
            break;
         case BROKEN:
            if (var15 == this.ticks(T_BREAK) || var15 > this.ticks(T_BREAK) && var15 < T_COOL && var15 % 300L == 0L) {
               this.play(var1, this.sfx(ModSounds.GATE_COOL), 1.5F, 1.0F);
            }
            break;
         case RECOVERING:
            if (var15 >= this.ticks(T_RECOVER)) {
               this.pLink = this.pOpen = this.pClear = 0.0F;
               this.pPower = T_POWER;
               this.creep = 0.0F;
               this.say(var1, "ui.riftwalk.gate.recovered");
               this.enter(this.powerOn ? State.IDLE : State.POWERDOWN);
            }
            break;
         default:
      }
      if (this.seamUp()) {
         this.watchPlane(var1, this.partnerNow(var1), var2);
      } else if (!this.watch.isEmpty()) {
         this.watch.clear();
      }
      if (var2 % 20L == 11L && !this.marks.isEmpty()) {
         this.marks.values().removeIf(m -> var2 >= m.until() + 40L);
      }
      // which way each movement went this tick: the client carries on from the numbers it was last sent
      int var18 = (int)Math.signum(this.pPower - var4), var19 = (int)Math.signum(this.pLink - var5), var20 = (int)Math.signum(this.pOpen - var6), var21 = (int)Math.signum(this.pClear - var7);
      if (var18 != this.dPower || var19 != this.dLink || var20 != this.dOpen || var21 != this.dClear) {
         this.dPower = var18;
         this.dLink = var19;
         this.dOpen = var20;
         this.dClear = var21;
         this.sync();
      }
   }

   private void beginEase(ServerLevel var1, boolean var2) {
      RiftGateBlockEntity var3 = var2 ? this.partnerNow(var1) : null;
      if (this.state == State.OPEN) {
         this.noteTransit(var1);
         this.easeUp = false;
         this.play(var1, this.sfx(ModSounds.GATE_BARRIER), 2.0F, 1.0F);
         this.say(var1, "ui.riftwalk.gate.easing");
         this.enter(State.EASING);
      }
      if (var3 != null) {
         var3.beginEase((ServerLevel)var3.level, false);
      }
   }

   private void beginWarning(ServerLevel var1, boolean var2) {
      RiftGateBlockEntity var3 = var2 ? this.partnerNow(var1) : null;
      if (this.state == State.OPEN || this.state == State.EASING) {
         this.noteTransit(var1);
         if (this.pClear > 0.0F) {
            this.play(var1, this.sfx(ModSounds.GATE_BARRIER), 2.0F, 1.0F);      // (review D3) only if the barriers have somewhere to go
         }
         this.play(var1, this.sfx(ModSounds.GATE_HORN), 4.0F, 1.0F);
         this.say(var1, "ui.riftwalk.gate.warning");
         this.enter(State.WARNING);
      }
      if (var3 != null) {
         var3.strain = Math.max(var3.strain, 1.0F);
         var3.beginWarning((ServerLevel)var3.level, false);
      }
   }

   /**
    * The break. Nothing is destroyed and nothing is cut in half: whatever came through in the last half second is put
    * back where it came from, whatever stands in the plane is pushed to the side it is on, and everything near both
    * faces is pushed away. The link is lost. Both gates.
    */
   private void doBreak(ServerLevel var1, boolean var2) {
      RiftGateBlockEntity var3 = var2 ? this.partnerNow(var1) : null;
      long var4 = var1.getGameTime();
      for (Map.Entry<UUID, Mark> var7 : this.marks.entrySet()) {
         Mark var8 = var7.getValue();
         Entity var9 = var4 < var8.until() ? var1.getEntity(var7.getKey()) : null;
         ServerLevel var10 = var9 != null ? var1.getServer().getLevel(var8.dim()) : null;
         if (var10 != null && var9.isAlive()) {
            this.move(var9, var10, var8.from(), Vec3.ZERO, var9.getYRot());
         }
      }
      this.marks.clear();
      Vec3 var11 = this.sill(), var12 = this.normal(), var13 = this.middle();
      for (Entity var15 : var1.getEntities((Entity)null, new AABB(var13, var13).inflate(8.0), var0 -> var0.isAlive() && !var0.isSpectator() && !var0.isPassenger())) {
         if (!(var15 instanceof LivingEntity) && !(var15 instanceof net.minecraft.world.entity.item.ItemEntity) && !(var15 instanceof VehicleEntity)
            && !(var15 instanceof net.minecraft.world.entity.projectile.Projectile)) {
            continue;
         }
         double var16 = var15.position().subtract(var11).dot(var12);
         double var18 = Math.sqrt(var15.distanceToSqr(var13));
         if (var18 < 8.0) {
            double var20 = (var16 >= 0.0 ? 1.0 : -1.0) * (0.3 + 1.2 * (1.0 - var18 / 8.0));
            var15.push(var12.x * var20, 0.3, var12.z * var20);
            var15.hurtMarked = true;
         }
      }
      this.settleCreep();
      this.released(this.partner);
      this.partner = null;
      this.partnerName = "";
      this.linkOn = false;
      this.cutLink = this.stopping = this.darkAfterSeal = this.restAfterSeal = this.venting = false;
      this.fieldSteps = this.fieldTo = 0;
      this.knob = 0;
      this.strain = 0.0F;
      this.transit.clear();
      this.watch.clear();
      // the wreck's pose is the break clip held on the link made and the opening wide: recovery clears them
      this.pPower = T_POWER;
      this.pLink = T_LINK;
      this.pOpen = T_OPEN;
      this.pClear = 0.0F;
      this.play(var1, this.sfx(ModSounds.GATE_BREAK), 5.0F, 1.0F);
      this.say(var1, "ui.riftwalk.gate.broke");
      this.enter(State.BROKEN);
      if (var3 != null) {
         var3.doBreak((ServerLevel)var3.level, false);
      }
   }

   // ---- the crossing
   /** How far the tear has opened, 0 (only the seam) to 1 (out to the ring): the open clip's "rip", from the same frames. */
   private double spread() {
      double var1 = Mth.clamp((this.pOpen - SPREAD_FROM) / (double)(SPREAD_TO - SPREAD_FROM), 0.0, 1.0);
      return 0.5 - 0.5 * Math.cos(Math.PI * var1);
   }

   private static double skipOf(Entity var0) {
      // a minecart leaves its rail at the edge of the opening's cell and would stop in it: it is carried from the
      // last rail before the plane to the first after it, so the whole cell is skipped
      return var0 instanceof AbstractMinecart ? 0.5 : 0.0;
   }

   /** The space the plane is watched in: the opening, and far enough either side to see a fast shot once before it passes. */
   private AABB watchBox(double var1) {
      Vec3 var3 = this.sill(), var4 = this.along(), var5 = this.normal();
      float var8 = this.shape().openHalfWidth();
      Vec3 var6 = var3.add(var4.scale(-var8)).add(var5.scale(-var1)), var7 = var3.add(var4.scale(var8)).add(var5.scale(var1)).add(0.0, this.shape().openHeight(), 0.0);
      return new AABB(var6, var7);
   }

   /** Things that were in the plane when the barriers went up: they may still finish their crossing. */
   private void noteTransit(ServerLevel var1) {
      this.transit.clear();
      for (Entity var3 : var1.getEntities((Entity)null, this.watchBox(0.5), var0 -> var0.isAlive() && !var0.isSpectator())) {
         this.transit.add(var3.getUUID());
      }
   }

   private boolean inPlane(ServerLevel var1) {
      return !var1.getEntities((Entity)null, this.watchBox(0.5), var0 -> var0.isAlive() && !var0.isSpectator() && !CreateHook.isTrain(var0)).isEmpty();
   }

   /** SEAL waits while anything is in the plane of either gate; something that never leaves stops counting after five seconds. */
   private boolean planeBusy(ServerLevel var1, @Nullable RiftGateBlockEntity var2, long var3) {
      // 2.164: a train part-way through either gate: SEAL waits for it however long it takes (it is moving; it cannot be left half through)
      if (CreateHook.trainInPlane(var1, this) || var2 != null && CreateHook.trainInPlane((ServerLevel)var2.level, var2)) {
         if (this.planeWaitFrom < 0L) {
            this.planeWaitFrom = var3;
            this.say(var1, "ui.riftwalk.gate.sealing_train");
         }
         return true;
      }
      if (!this.inPlane(var1) && (var2 == null || !var2.inPlane((ServerLevel)var2.level))) {
         return false;
      }
      if (this.planeWaitFrom < 0L) {
         this.planeWaitFrom = var3;
         this.say(var1, "ui.riftwalk.gate.sealing_wait");
      }
      return var3 - this.planeWaitFrom < T_PLANE_WAIT;
   }

   /**
    * Each tick, everything in and round the opening: where it was last tick against where it is now. What has passed
    * through the plane inside the opening is carried to the other gate if the way is clear (the gate is open, or the
    * thing was already in the plane when the barriers rose); otherwise it does not get through the membrane and is
    * set back on the side it came from.
    */
   private void watchPlane(ServerLevel var1, @Nullable RiftGateBlockEntity var2, long var3) {
      Vec3 var5 = this.sill(), var6 = this.normal(), var7 = this.along();
      Map<Integer, double[]> var8 = new HashMap<>();
      // 2.164: a Create train's carriages are carried by Create along its own track through the gate, never by this
      for (Entity var10 : var1.getEntities((Entity)null, this.watchBox(8.0), var0 -> var0.isAlive() && !var0.isSpectator() && !var0.isPassenger() && !CreateHook.isTrain(var0))) {
         Vec3 var11 = var10.position();
         double var12 = var11.subtract(var5).dot(var6);
         double[] var14 = this.watch.get(var10.getId());
         var8.put(var10.getId(), new double[]{var11.x, var11.y, var11.z, var12});
         if (var14 == null) {
            continue;
         }
         double var15 = skipOf(var10);
         int var17 = var14[3] > var15 && var12 <= var15 ? -1 : (var14[3] < -var15 && var12 >= -var15 ? 1 : 0);
         if (var17 == 0) {
            continue;
         }
         // where it passed through
         double var18 = (var14[3] - (var17 < 0 ? var15 : -var15)) / (var14[3] - var12);
         Vec3 var20 = new Vec3(Mth.lerp(var18, var14[0], var11.x), Mth.lerp(var18, var14[1], var11.y), Mth.lerp(var18, var14[2], var11.z)).subtract(var5);
         double var21 = var20.dot(var7), var23 = var20.y;
         int var30 = Math.max(0, (int)Math.floor(var23 + 1.0E-4));
         if (var23 < -0.6 || !this.shape().inOpening((int)Math.floor(var21 + 0.5), var30)) {
            continue;
         }
         // only as wide as the membrane is now: while it is still parting (or narrowing), what passes beside it passes through air
         // (review 2.163 C4) the narrowest the drawn tear can be at this height (its ragged edge and its lagging ends
         // taken at their worst, no noise), so nothing is turned back by air; full width once it has reached the ring
         double var31 = this.pOpen >= SPREAD_TO ? 1.0 : Mth.clamp(this.spread() * 1.9 - 0.35 * Math.min(1.0, Math.abs(var23 - this.shape().midHeight()) / this.shape().midHeight()) - 0.55, 0.0, 1.0);
         if (var31 <= 0.0 || Math.abs(var21) > var31 * (this.shape().openHalf[var30] + 0.5) + 0.3 * var31) {
            continue;
         }
         Mark var25 = this.marks.get(var10.getUUID());
         if (var25 != null && var3 < var25.until()) {
            continue;          // it has only just arrived here: it is not sent straight back
         }
         Vec3 var26 = new Vec3(var14[0], var14[1], var14[2]);
         // 2.170: a pair of two sizes opens at two paces (the supersized gate is SLOW times slower): what reaches the
         // faster gate's open sheet waits until the other gate's opening has finished too, as a train does
         boolean var27 = (this.state == State.OPEN || this.pOpen >= T_OPEN && this.transit.contains(var10.getUUID())) && var2 != null
            && (var2.shape() == this.shape() || var2.state != State.OPENING);
         if (var27 && this.send(var1, var2, var10, var11, var26, var12 + (var17 < 0 ? -2.0 * var15 : 2.0 * var15), var21, var23, var3)) {
            var8.remove(var10.getId());
            continue;
         }
         // back to the side it came from, with a nudge that way
         Vec3 var28 = var10.getDeltaMovement();
         Vec3 var29 = var28.subtract(var6.scale(var28.dot(var6))).add(var6.scale(var17 < 0 ? 0.15 : -0.15));
         this.move(var10, var1, var26, var29, var10.getYRot());
         var8.put(var10.getId(), var14);
      }
      this.watch = var8;
   }

   /**
    * Put one thing out of the other gate: the same place across the opening (counted from the desk end), the same
    * height above the sill, the same depth past the plane; its speed and the way it looks turned by the angle between
    * the two gates. 2.172 (owner: "make the portal come in and out of the console side area. I want to make that side
    * the front"): in at a gate's front, out of the other gate's front, facing away from it (and back in, back out), so
    * the depth past the plane and the speed through it are turned round at the far gate.
    */
   private boolean send(ServerLevel var1, RiftGateBlockEntity var2, Entity var3, Vec3 var4, Vec3 var5, double var6, double var8, double var10, long var12) {
      ServerLevel var14 = (ServerLevel)var2.level;
      Vec3 var15 = var4.subtract(this.sill());
      // 2.166: between a supersized gate and a small one, the place across the opening is scaled (the middle to the
      // middle, the edge to the edge); height is kept, unless the far opening is lower
      double var27 = var2.shape().scale / this.shape().scale;
      Vec3 var16 = var2.sill().add(var2.along().scale(var15.dot(this.along()) * var27)).add(0.0, var27 < 1.0 ? var15.y * var27 : var15.y, 0.0).add(var2.normal().scale(-var6));
      if (var14 != var1 && !var3.canChangeDimensions(var1, var14)) {
         return false;
      }
      // blocked by a block on the far side: it is not sent
      AABB var17 = var3.getBoundingBox().move(var16.subtract(var4)).deflate(0.02);
      if (var14.getBlockCollisions(null, var17).iterator().hasNext()) {
         if (!this.saidBlockedExit) {
            this.saidBlockedExit = true;
            this.say(var1, "ui.riftwalk.gate.exit_blocked");
         }
         return false;
      }
      boolean var18 = var3 instanceof VehicleEntity, var19 = var3 instanceof LivingEntity;
      int var20 = var18 ? 4000 : (var19 ? 2000 : 200);
      if (!this.energy.pay(var20)) {
         if (!this.saidNoCrossPower) {
            this.saidNoCrossPower = true;
            this.say(var1, "ui.riftwalk.gate.no_cross_power");
         }
         return false;
      }
      // a player's speed is what it moved this tick (the server does not carry it); anything else knows its own
      Vec3 var21 = var3 instanceof ServerPlayer ? var4.subtract(var5) : var3.getDeltaMovement();
      Vec3 var22 = var2.along().scale(var21.dot(this.along())).add(0.0, var21.y, 0.0).add(var2.normal().scale(-var21.dot(this.normal())));
      // the way it looks, the same: along the opening kept, through it turned round
      Vec3 var28 = Vec3.directionFromRotation(0.0F, var3.getYRot());
      Vec3 var29 = var2.along().scale(var28.dot(this.along())).add(var2.normal().scale(-var28.dot(this.normal())));
      float var23 = (float)(Mth.atan2(-var29.x, var29.z) * 180.0 / Math.PI);
      UUID var24 = var3.getUUID();
      Entity var25 = this.move(var3, var14, var16, var22, var23);
      if (var25 == null) {
         this.energy.set(this.energy.getEnergyStored() + var20);
         return false;
      }
      this.saidBlockedExit = false;
      this.saidNoCrossPower = false;
      var2.marks.put(var24, new Mark(var12 + 10L, var1.dimension(), var5));
      var2.watch.remove(var25.getId());
      float var26 = var18 ? 0.08F : (var19 ? 0.04F : 0.004F);
      this.crossed(var1, (float)var8, (float)var10, var26, var18, var12);
      var2.crossed(var14, (float)(var8 * var27), (float)(var27 < 1.0 ? var10 * var27 : var10), var26, var18, var12);
      return true;
   }

   /**
    * The ring has stopped creeping: whole turns are dropped from what it has crept (they cannot be seen), so that
    * releasing the link, or recovering a wreck, never has to roll it back more than LINK turned it.
    */
   private void settleCreep() {
      while (this.bearing + this.creep >= 0.9F + Mth.TWO_PI) {
         this.creep -= Mth.TWO_PI;
      }
   }

   /** One crossing, at each gate of the pair: its strain, a ripple on the membrane at that spot, its sound. */
   private void crossed(ServerLevel var1, float var2, float var3, float var4, boolean var5, long var6) {
      this.strain = Math.min(1.0F, this.strain + var4);
      this.rippleAt[this.rippleNext] = var6;
      this.rippleA[this.rippleNext] = var2;
      this.rippleH[this.rippleNext] = var3;
      this.rippleNext = (this.rippleNext + 1) % 4;
      if (var6 - this.lastCrossAt >= 3L) {
         this.lastCrossAt = var6;
         Vec3 var8 = this.sill().add(this.along().scale(var2)).add(0.0, var3, 0.0);
         var1.playSound(null, var8.x, var8.y, var8.z, this.sfx(ModSounds.GATE_CROSS), SoundSource.BLOCKS, (var5 ? 2.5F : 1.6F) * RiftConfig.gateVolume(), var5 ? 0.7F : 0.95F + var1.random.nextFloat() * 0.1F);
      }
      this.syncSoft();
   }

   /** Move a thing, in this dimension or to another, riders and all. Returns it as it stands afterwards, or null if it would not go. */
   @Nullable
   private Entity move(Entity var1, ServerLevel var2, Vec3 var3, Vec3 var4, float var5) {
      if (var1 instanceof ServerPlayer var6) {
         if (var6.level() == var2) {
            // 2.165 (owner: no stop on the way through): inside one dimension the move is sent to the client as relative,
            // so it keeps the speed it has; the new heading and the turned speed follow at once. 2.170 (owner: walking
            // through "teleported me to almost the origin"): the server takes the place itself, not the step to it
            // (ServerGamePacketListenerImpl.teleport moves the player to x, y, z and only sends the client the difference)
            var6.teleportTo(var2, var3.x, var3.y, var3.z,
               java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X, net.minecraft.world.entity.RelativeMovement.Y, net.minecraft.world.entity.RelativeMovement.Z,
                  net.minecraft.world.entity.RelativeMovement.X_ROT),
               var5, var6.getXRot());
         } else {
            var6.teleportTo(var2, var3.x, var3.y, var3.z, var5, var6.getXRot());
         }
         var6.setDeltaMovement(var4);
         var6.hurtMarked = true;          // its client is sent the speed, so the player keeps its momentum
         return var6;
      }
      // 2.165: a mob walking somewhere keeps walking the same way out of the other gate, instead of stopping dead
      boolean var9 = var1 instanceof Mob var10 && var10.getNavigation().isInProgress();
      Entity var7;
      if (var1.level() == var2) {
         // inside one dimension: a plain move (its riders go with it), then its heading and its speed
         var1.teleportTo(var3.x, var3.y, var3.z);
         var1.setYRot(var5);
         var1.setYHeadRot(var5);
         var1.setDeltaMovement(var4);
         var7 = var1;
      } else {
         // to another dimension: 1.21.1's changeDimension carries the riders and sets the speed
         var7 = var1.changeDimension(new DimensionTransition(var2, var3, var4, var5, var1.getXRot(), DimensionTransition.DO_NOTHING));
      }
      if (var7 != null) {
         var7.hurtMarked = true;
         if (var7 instanceof Mob var8) {
            var8.getNavigation().stop();
            if (var9) {
               Vec3 var11 = new Vec3(-Mth.sin(var5 * Mth.DEG_TO_RAD), 0.0, Mth.cos(var5 * Mth.DEG_TO_RAD)).scale(5.0).add(var3);
               var8.getNavigation().moveTo(var11.x, var11.y, var11.z, 1.0);
            }
         }
      }
      return var7;
   }

   // ---- link host
   public Level linkLevel() {
      return this.level;
   }

   public BlockPos linkPos() {
      return this.worldPosition;
   }

   public boolean linkAlive() {
      return !this.isRemoved();
   }

   public List<LinkHost.Channel> linkChannels() {
      return RiftChannels.GATE;
   }

   private static int blink(long var0) {
      return var0 / 5L % 2L == 0L ? 15 : 0;
   }

   public int linkOutput(LinkHost.Channel var1) {
      long var2 = this.level != null ? this.level.getGameTime() : 0L;
      if (var1 == RiftChannels.GATE_ON) {
         return this.powerOn && this.pPower > 0.0F && this.state != State.POWERDOWN ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_LINKED) {
         return this.state == State.BROKEN || this.state == State.RECOVERING || this.partner == null ? 0 : (this.pLink >= T_LINK ? 15 : blink(var2));
      } else if (var1 == RiftChannels.GATE_MARK) {
         return this.fieldSteps >= MARK * 20 ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_PASS) {
         return this.state == State.OPEN ? 15 : (this.membrane() ? blink(var2) : 0);
      } else if (var1 == RiftChannels.GATE_TRAFFIC) {
         return this.traffic ? blink(var2) : (this.state == State.EASING || this.state == State.SEALING && this.pClear > 0.0F ? 15 : 0);
      } else if (var1 == RiftChannels.FAULT) {
         return this.state == State.BROKEN ? 15 : (this.state == State.WARNING || this.state == State.RECOVERING ? blink(var2) : 0);
      } else if (var1 == RiftChannels.GATE_WARN) {
         return this.state == State.WARNING ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_HELD) {
         return this.level instanceof ServerLevel var3 && CreateHook.trainWaiting(var3, this) ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_LINE) {
         return this.level instanceof ServerLevel var3 && CreateHook.hasLine(var3, this) ? (this.letsTrainsThrough() ? 15 : blink(var2)) : 0;
      } else if (var1 == RiftChannels.STRAIN) {
         return RiftChannels.level(this.strain);
      } else if (var1 == RiftChannels.ENERGY) {
         return this.comparator();
      }
      return 0;
   }

   public int linkSwitch(LinkHost.Channel var1) {
      if (var1 == RiftChannels.GATE_POWER) {
         return this.powerOn && !this.stopping ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_LINK) {
         return this.linkShown() ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_FIELD) {
         return this.knob;          // 2.173: the notch, 0 to 4, as the FIELD selector shows it
      } else if (var1 == RiftChannels.GATE_SAFETY) {
         return this.safetyOff ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_TRACK) {
         return this.trackMode ? 15 : 0;
      } else if (var1 == RiftChannels.GATE_AUTO) {
         return this.autoTrains ? 15 : 0;
      }
      return -1;
   }

   /** Open, or on its way there or holding at the limit: a state in which the other gate of the pair may stand open. */
   private boolean passable() {
      return this.state == State.OPENING || this.state == State.OPEN || this.state == State.EASING || this.state == State.WARNING;
   }

   private boolean linkShown() {
      return this.linkOn && !this.cutLink && !this.stopping && this.state != State.UNLINKING;
   }

   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (!(this.level instanceof ServerLevel var6)) {
         return;
      }
      boolean var7 = var2 == 0 && var3 > 0, var8 = var3 > 0;
      if (!this.formed) {
         if ((var7 || var8 && var1 != RiftChannels.GATE_FIELD) && !this.saidNeedsPlatform) {
            this.saidNeedsPlatform = true;
            this.say(var6, "ui.riftwalk.gate.unformed");
         }
         return;
      }
      if (var1 == RiftChannels.GATE_POWER) {
         this.setPower(var6, var8);
      } else if (var1 == RiftChannels.GATE_LINK) {
         this.setLink(var6, var8);
      } else if (var1 == RiftChannels.GATE_FIELD) {
         int var9 = RiftChannels.field5(var3);
         if (var9 != this.knob) {
            this.turnKnob(var6, var9, true);
         }
      } else if (var1 == RiftChannels.GATE_OPEN) {
         if (var7) {
            this.pressOpen(var6);
         }
      } else if (var1 == RiftChannels.GATE_SEAL) {
         if (var7) {
            this.pressSeal(var6);
         }
      } else if (var1 == RiftChannels.GATE_PREV || var1 == RiftChannels.GATE_NEXT) {
         if (var7) {
            if (this.partner != null) {
               this.refuse(var6, "ui.riftwalk.gate.dest_linked");
            } else {
               this.stepDestination(var6, var1 == RiftChannels.GATE_NEXT ? 1 : -1);
            }
         }
      } else if (var1 == RiftChannels.GATE_DIAL) {
         // 2.169: the wheel turned: the steps it moved (round 1..15) are destinations on (or back)
         if (var2 > 0 && var3 > 0 && var2 != var3) {
            int var9 = var3 - var2;
            if (var9 > 7) {
               var9 -= 15;
            } else if (var9 < -7) {
               var9 += 15;
            }
            if (this.partner != null) {
               this.refuse(var6, "ui.riftwalk.gate.dest_linked");
            } else {
               for (int var10 = 0; var10 < Math.abs(var9); var10++) {
                  this.stepDestination(var6, var9 > 0 ? 1 : -1);
               }
            }
         }
      } else if (var1 == RiftChannels.CARD) {
         if (var7) {
            com.riftwalk.compat.CardLock.swiped(var6, this);
         }
      } else if (var1 == RiftChannels.GATE_SAFETY) {
         this.setSafety(var6, var8, true);
      } else if (var1 == RiftChannels.GATE_RESET) {
         if (var7) {
            this.pressReset(var6);
         }
      } else if (var1 == RiftChannels.GATE_LANE) {
         if (var7) {
            this.pressLane(var6);
         }
      } else if (var1 == RiftChannels.GATE_TRACK) {
         this.setTrackMode(var6, var8);
      } else if (var1 == RiftChannels.GATE_AUTO) {
         if (var8 != this.autoTrains) {
            this.autoTrains = var8;
            this.autoOpened = false;
            this.autoQuietSince = -1L;
            this.say(var6, var8 ? "ui.riftwalk.gate.auto_on" : "ui.riftwalk.gate.auto_off");
            this.sync();
         }
      } else if (var1 == RiftChannels.ESTOP) {
         if (var7 && this.powerOn && !this.stopping) {
            this.stop(var6);
         }
      }
   }

   public boolean trackMode() {
      return this.trackMode;
   }

   /** The track the gate was built over, column by column (the client draws it in the opening). */
   public java.util.Map<Integer, BlockState> planeRails() {
      return this.planeRails;
   }

   /** TRACK: lines through the gate on or off. Off lets every line through it go (the track is left in place, as plain track). */
   private void setTrackMode(ServerLevel var1, boolean var2) {
      if (var2 == this.trackMode) {
         return;
      }
      this.trackMode = var2;
      RiftGateBlockEntity var3 = this.partnerNow(var1);
      if (var3 != null && var3.trackMode != var2 && var3.partner != null && var3.partner.equals(this.me())) {
         var3.trackMode = var2;          // one operator runs the pair
         var3.sync();
      }
      this.say(var1, var2 ? "ui.riftwalk.gate.track_on" : "ui.riftwalk.gate.track_off");
      CreateHook.gateLines(var1, this);
      if (var3 != null) {
         CreateHook.gateLines((ServerLevel)var3.level, var3);
      }
      this.sync();
   }

   /**
    * AUTO (every half second): a train held at this gate or its partner while the pair is linked and powered: the
    * FIELD is turned to the mark and, once it stands there on both gates, the gate opens. Once AUTO has opened it and no
    * train has been near either gate for five seconds, it seals again (the field stays up, ready for the next).
    */
   private void autoTick(ServerLevel var1, long var2) {
      if (!this.powerOn || this.stopping || this.cutLink) {
         return;
      }
      this.autoRoute(var1, var2);
      RiftGateBlockEntity var4 = this.partnerNow(var1);
      boolean var5 = CreateHook.trainWaiting(var1, this) || var4 != null && CreateHook.trainWaiting((ServerLevel)var4.level, var4);
      if (this.state == State.LINKED && var4 != null && var4.state == State.LINKED && var5) {
         if (this.knob < MARK) {
            this.turnKnob(var1, MARK, true);
         } else if (this.fieldSteps >= MARK * 20 && var4.fieldSteps >= MARK * 20 && var2 >= this.restUntil && var2 >= var4.restUntil && var4.powerOn) {
            this.pressOpen(var1);
            this.autoOpened = this.state == State.OPENING;
            this.autoQuietSince = -1L;
         }
      } else if (this.state == State.OPEN && this.autoOpened) {
         boolean var6 = CreateHook.trainNear(var1, this) || var4 != null && CreateHook.trainNear((ServerLevel)var4.level, var4);
         var6 |= CreateHook.playerInLane(var1, this) || var4 != null && CreateHook.playerInLane((ServerLevel)var4.level, var4);
         if (var6) {
            this.autoQuietSince = -1L;
         } else if (this.autoQuietSince < 0L) {
            this.autoQuietSince = var2;
         } else if (var2 - this.autoQuietSince >= 100L) {
            this.autoOpened = false;
            this.autoQuietSince = -1L;
            this.pressSeal(var1);
         }
      } else if (this.state != State.OPENING && this.state != State.OPEN && this.state != State.EASING) {
         this.autoOpened = false;
      }
   }

   /**
    * 3.1 (owner: "integrate it with the schedule so a gate can open and auto destination to the station that it
    * needs"): with AUTO and TRACK on and no link, every five seconds the gate asks whether a scheduled train on its side
    * needs to get to a station only another gate reaches (CreateHook.scheduledGate); if so it picks that gate and links.
    * A link AUTO made is let go once it has been sealed for ten seconds with no train waiting, near, or heading through.
    */
   private void autoRoute(ServerLevel var1, long var2) {
      if (!this.trackMode) {
         return;
      }
      if (this.state == State.IDLE && this.partner == null && !this.linkOn) {
         if (var2 < this.autoRouteAt) {
            return;
         }
         this.autoRouteAt = var2 + 100L;
         GlobalPos var4 = CreateHook.scheduledGate(var1, this);
         if (var4 != null && !var4.equals(this.me())) {
            this.dest = var4;
            this.autoAsking = true;
            try {
               this.setLink(var1, true);
            } finally {
               this.autoAsking = false;
            }
            if (this.partner != null) {
               this.autoLinked = true;
               this.autoLinkQuiet = -1L;
               this.say(var1, "ui.riftwalk.gate.auto_route", this.partnerName);
               this.sync();
            }
         }
      } else if (this.autoLinked && this.state == State.LINKED && this.partner != null && !this.autoOpened) {
         RiftGateBlockEntity var5 = this.partnerNow(var1);
         boolean var6 = CreateHook.trainWaiting(var1, this) || CreateHook.trainNear(var1, this)
            || var5 != null && (CreateHook.trainWaiting((ServerLevel)var5.level, var5) || CreateHook.trainNear((ServerLevel)var5.level, var5))
            || CreateHook.headingThrough(var1, this, this.partner)
            || var5 != null && CreateHook.headingThrough((ServerLevel)var5.level, var5, this.me());
         if (var6) {
            this.autoLinkQuiet = -1L;
         } else if (this.autoLinkQuiet < 0L) {
            this.autoLinkQuiet = var2;
         } else if (var2 - this.autoLinkQuiet >= 200L) {
            this.autoLinkQuiet = -1L;
            this.autoLinked = false;
            this.setLink(var1, false);
         }
      } else if (this.partner == null && this.state != State.LINKING) {
         this.autoLinked = false;
      }
   }

   /**
    * 2.164: LANE puts whoever stands at the desk on the walk of a corridor lane through this gate (to see to a train
    * stuck in there). It needs power, like every step, and costs what a crossing does.
    */
   private void pressLane(ServerLevel var1) {
      BlockPos var2 = this.worldPosition.offset(GateShape.turn(-this.shape().halfAlong + 1, 1, this.shape().halfDeep + 1, this.facing()));
      Player var3 = var1.getNearestPlayer(var2.getX() + 0.5, var2.getY() + 0.5, var2.getZ() + 0.5, 4.5, false);
      // 3.0 (owner: "When I press lane, it says go stand at the desk. What's the desk?"): whoever pressed it, wherever:
      // the operator at the desk's step, else someone at one of the gate's own consoles, else someone at a control-room
      // copy of its consoles (in any dimension)
      for (int var6 = 0; var3 == null && var6 < DESIGNS.length; var6++) {
         BlockPos var7 = this.cell(this.shape().console(var6));
         var3 = var1.getNearestPlayer(var7.getX() + 0.5, var7.getY() + 0.5, var7.getZ() + 0.5, 4.0, false);
      }
      if (var3 == null) {
         Player[] var8 = new Player[1];
         for (String var9 : com.riftwalk.compat.controlling.RemoteConsoles.designs("gate")) {
            com.riftwalk.compat.controlling.RemoteConsoles.copies(var1, this.worldPosition, var9, (cl, cp) -> {
               if (var8[0] == null) {
                  var8[0] = cl.getNearestPlayer(cp.getX() + 0.5, cp.getY() + 0.5, cp.getZ() + 0.5, 4.0, false);
               }
            });
         }
         var3 = var8[0];
      }
      if (!this.powerOn || this.state == State.OFF || this.state == State.POWERING || this.state == State.POWERDOWN) {
         this.refuse(var1, "ui.riftwalk.gate.no_power");
      } else if (!(var3 instanceof ServerPlayer var4)) {
         this.refuse(var1, "ui.riftwalk.gate.lane_desk");
      } else if (this.energy.getEnergyStored() < 2000) {
         this.refuse(var1, "ui.riftwalk.gate.lane_power");
      } else {
         String var5 = CreateHook.gateLane(var1, this, var4);
         if (var5 != null) {
            this.refuse(var1, var5);
         } else {
            this.energy.pay(2000);
            this.play(var1, this.sfx(ModSounds.GATE_CROSS), 1.5F, 0.8F);
         }
      }
   }

   /** The destination's name and distance, kept current for the console (a gate can be renamed, or go). */
   private void refreshDest(ServerLevel var1) {
      GateNetwork.Gate var2 = this.dest != null ? GateNetwork.of(var1.getServer()).gate(this.dest) : null;
      if (var2 == null && this.dest != null && this.partner == null) {
         this.dest = null;
         this.setChanged();
      }
      this.destName = var2 != null ? var2.name() : "";
      this.destFar = var2 != null ? this.far(var2.at()) : "";
   }

   private static String fit(String var0) {
      return var0.length() > 12 ? var0.substring(0, 12) : var0;
   }

   /** A word for the state, and a few for what is missing or what it waits for. */
   private String[] readout(long var1) {
      String var3 = switch (this.state) {
         case OFF -> this.partner != null ? "DARK, LINKED" : "POWER OFF";
         case POWERING -> "POWERING UP";
         case IDLE -> "READY";
         case LINKING -> "LINKING";
         case LINKED -> "LINKED";
         case OPENING -> "OPENING";
         case OPEN -> "OPEN";
         case EASING -> "EASING";
         case SEALING -> "SEALING";
         case UNLINKING -> "UNLINKING";
         case POWERDOWN -> "POWER DOWN";
         case WARNING -> "AT LIMIT";
         case BROKEN -> "BROKEN";
         case RECOVERING -> "RECOVERING";
      };
      String var4 = "";
      if (this.stopping || this.cutLink) {
         var4 = "SHUTTING DOWN";
      } else if (this.state == State.OFF) {
         var4 = this.affords(DRAW_POWER) ? "" : "NO POWER";
      } else if (this.state == State.IDLE) {
         var4 = this.dest == null ? "NO DESTINATION" : "LINK";
      } else if (this.state == State.LINKED) {
         var4 = var1 < this.restUntil ? "REST " + (this.restUntil - var1 + 19L) / 20L + " s" : (this.fieldSteps < MARK * 20 ? "FIELD " + this.fieldSteps / 20 + "/" + MARK : "READY TO OPEN");
      } else if (this.state == State.SEALING && this.traffic) {
         var4 = "TRAFFIC";
      } else if (this.state == State.EASING) {
         var4 = "WAIT";
      } else if (this.state == State.WARNING) {
         var4 = "SEAL NOW";
      } else if (this.state == State.BROKEN) {
         long var5 = T_COOL - (var1 - this.stateAt);
         var4 = var5 > 0L ? "COOLING " + (var5 + 19L) / 20L + " s" : (this.safetyOff ? "SAFETY ON" : "RESET");
      }
      return new String[]{var3, var4};
   }

   private void syncConsoles(ServerLevel var1) {
      long var2 = var1.getGameTime();
      String[] var4 = this.readout(var2);
      ConsoleSync.sync(var1, this.cell(this.shape().console(0)), this.worldPosition, "gate_control",
         Map.of("power", this.powerOn && !this.stopping ? 15 : 0, "link", this.linkShown() ? 15 : 0, "field", this.knob),
         var4[0], var4[1], ConsoleSync.pct("POWER", this.comparator()));
      String var5 = this.partner != null ? this.partnerName : this.destName;
      String var6 = this.partner != null ? this.far(this.partner) : this.destFar;
      ConsoleSync.sync(var1, this.cell(this.shape().console(2)), this.worldPosition, "gate_trains", Map.of("track", this.trackMode ? 15 : 0, "auto", this.autoTrains ? 15 : 0),
         this.trackMode ? "TRACK THROUGH" : "NO TRACK", this.autoTrains ? (this.autoLinked ? "AUTO: ROUTED FOR A TRAIN" : "AUTO: ROUTES AND OPENS") : "TRAINS WAIT", var1.getGameTime() % 40L < 20L && CreateHook.trainWaiting(var1, this) ? "TRAIN WAITING" : "");
      ConsoleSync.sync(var1, this.cell(this.shape().console(1)), this.worldPosition, "gate_route", Map.of("safety", this.safetyOff ? 15 : 0),
         var5.isEmpty() ? "NO GATE SET" : fit(var5), var6, this.safetyOff ? "SAFETY OFF" : ConsoleSync.pct("STRAIN", RiftChannels.level(this.strain)));
      // 2.167: the same words for the Display Link sources and the goggles
      com.riftwalk.compat.MachineLines.put(var1, this.worldPosition, this.shape().large ? "SUPERSIZED RIFT GATE" : "RIFT GATE", (var4[0] + "  " + var4[1]).trim(),
         var5.isEmpty() ? "NO GATE SET" : ("TO " + fit(var5) + "  " + var6).trim(), ConsoleSync.pct("POWER", this.comparator()),
         this.safetyOff ? "SAFETY OFF" : ConsoleSync.pct("STRAIN", RiftChannels.level(this.strain)), this.trackMode ? "TRACK THROUGH" : "NO TRACK");
   }

   // ---- saving and sync
   /** What both the save and the client need. Everything in it is as of this tick. */
   private void writeShown(CompoundTag var1) {
      var1.putBoolean("Formed", this.formed);
      var1.putString("State", this.state.name());
      var1.putLong("StateAt", this.stateAt);
      var1.putFloat("Power", this.pPower);
      var1.putFloat("Link", this.pLink);
      var1.putFloat("Open", this.pOpen);
      var1.putFloat("Clear", this.pClear);
      var1.putInt("ClipSet", CLIP_SET);
      var1.putInt("Field", this.fieldSteps);
      var1.putInt("FieldTo", this.fieldTo);
      var1.putInt("Knob", this.knob);
      var1.putBoolean("SafetyOff", this.safetyOff);
      var1.putFloat("Strain", this.strain);
      var1.putFloat("Creep", this.creep);
      var1.putFloat("Bearing", this.bearing);
      var1.putBoolean("Venting", this.venting);
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      this.writeShown(var1);
      var1.putInt("Energy", this.energy.getEnergyStored());
      var1.putBoolean("Blocked", this.blocked);
      var1.putBoolean("PowerOn", this.powerOn);
      var1.putBoolean("LinkOn", this.linkOn);
      var1.putBoolean("Stopping", this.stopping);
      var1.putBoolean("CutLink", this.cutLink);
      var1.putBoolean("DarkAfterSeal", this.darkAfterSeal);
      var1.putBoolean("RestAfterSeal", this.restAfterSeal);
      var1.putBoolean("EaseUp", this.easeUp);
      var1.putLong("RestUntil", this.restUntil);
      var1.putString("GateName", this.gateName);
      var1.putString("PartnerName", this.partnerName);
      if (this.dest != null) {
         var1.putString("DestDim", this.dest.dimension().location().toString());
         var1.putLong("DestPos", this.dest.pos().asLong());
      }
      if (this.partner != null) {
         var1.putString("PartnerDim", this.partner.dimension().location().toString());
         var1.putLong("PartnerPos", this.partner.pos().asLong());
      }
      long[] var3 = new long[this.body.size()];
      for (int var4 = 0; var4 < var3.length; var4++) {
         var3[var4] = this.body.get(var4).asLong();
      }
      var1.putLongArray("Body", var3);
      var1.putBoolean("TrackMode", this.trackMode);
      var1.putBoolean("AutoTrains", this.autoTrains);
      var1.putBoolean("AutoLinked", this.autoLinked);
      var1.putBoolean("AutoOpened", this.autoOpened);
      net.minecraft.nbt.CompoundTag var8 = new net.minecraft.nbt.CompoundTag();
      for (java.util.Map.Entry<Integer, BlockState> var9 : this.planeRails.entrySet()) {
         var8.put(Integer.toString(var9.getKey()), net.minecraft.nbt.NbtUtils.writeBlockState(var9.getValue()));
      }
      var1.put("PlaneRails", var8);
      var1.putString("TestPress", this.testPress);
      var1.putInt("TestField", this.testField);
   }

   private static State stateOf(String var0) {
      try {
         return State.valueOf(var0);
      } catch (IllegalArgumentException var2) {
         return State.OFF;
      }
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.formed = var1.getBoolean("Formed");
      this.state = stateOf(var1.getString("State"));
      this.stateAt = var1.getLong("StateAt");
      this.pPower = var1.getFloat("Power");
      this.pLink = var1.getFloat("Link");
      this.pOpen = var1.getFloat("Open");
      this.pClear = var1.getFloat("Clear");
      if (var1.getInt("ClipSet") < CLIP_SET) {
         // 2.163: a gate saved by 2.161 counted its steps in the old clips' frames (40, 120, 100, 20). Each is carried
         // over as the same fraction of the new clip, so a gate that was powered, linked or open still is, and one
         // caught part-way through a step carries on from the same place in it
         this.pPower = Math.min(T_POWER, this.pPower * T_POWER / OLD_T[0]);
         this.pLink = Math.min(T_LINK, this.pLink * T_LINK / OLD_T[1]);
         this.pOpen = Math.min(T_OPEN, this.pOpen * T_OPEN / OLD_T[2]);
         this.pClear = Math.min(T_CLEAR, this.pClear * T_CLEAR / OLD_T[3]);
      }
      this.fieldSteps = var1.getInt("Field");
      this.fieldTo = var1.getInt("FieldTo");
      this.knob = Mth.clamp(var1.getInt("Knob"), 0, 4);
      this.safetyOff = var1.getBoolean("SafetyOff");
      this.strain = var1.getFloat("Strain");
      this.creep = var1.getFloat("Creep");
      this.bearing = var1.getFloat("Bearing");
      this.venting = var1.getBoolean("Venting");
      if (var1.contains("SyncAt")) {
         // the client's copy: the numbers above are as of then, and each is still moving this way
         this.syncAt = var1.getLong("SyncAt");
         this.dPower = var1.getInt("DPower");
         this.dLink = var1.getInt("DLink");
         this.dOpen = var1.getInt("DOpen");
         this.dClear = var1.getInt("DClear");
         this.creeping = var1.getBoolean("Creeping");
         long[] var3 = var1.getLongArray("Ripples");
         for (int var4 = 0; var4 < 4; var4++) {
            long var5 = var4 < var3.length ? var3[var4] : 0L;
            this.rippleAt[var4] = var5 == 0L ? Long.MIN_VALUE : var5 >> 20;
            this.rippleA[var4] = ((var5 >> 10 & 1023L) - 512L) / 64.0F;
            this.rippleH[var4] = (var5 & 1023L) / 64.0F;
         }
         return;
      }
      this.energy.set(var1.getInt("Energy"));
      this.blocked = var1.getBoolean("Blocked");
      this.powerOn = var1.getBoolean("PowerOn");
      this.linkOn = var1.getBoolean("LinkOn");
      this.stopping = var1.getBoolean("Stopping");
      this.cutLink = var1.getBoolean("CutLink");
      this.darkAfterSeal = var1.getBoolean("DarkAfterSeal");
      this.restAfterSeal = var1.getBoolean("RestAfterSeal");
      this.easeUp = var1.getBoolean("EaseUp");
      this.restUntil = var1.contains("RestUntil") ? var1.getLong("RestUntil") : Long.MIN_VALUE;
      this.gateName = var1.getString("GateName");
      this.partnerName = var1.getString("PartnerName");
      this.dest = var1.contains("DestPos") ? GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(var1.getString("DestDim"))), BlockPos.of(var1.getLong("DestPos"))) : null;
      this.partner = var1.contains("PartnerPos")
         ? GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(var1.getString("PartnerDim"))), BlockPos.of(var1.getLong("PartnerPos")))
         : null;
      this.body.clear();
      for (long var9 : var1.getLongArray("Body")) {
         this.body.add(BlockPos.of(var9));
      }
      this.trackMode = !var1.contains("TrackMode") || var1.getBoolean("TrackMode");
      this.autoTrains = var1.getBoolean("AutoTrains");
      this.autoLinked = var1.getBoolean("AutoLinked");
      this.autoOpened = var1.getBoolean("AutoOpened");
      this.planeRails.clear();
      net.minecraft.nbt.CompoundTag var11 = var1.getCompound("PlaneRails");
      for (String var12 : var11.getAllKeys()) {
         try {
            this.planeRails.put(Integer.parseInt(var12), net.minecraft.nbt.NbtUtils.readBlockState(net.minecraft.core.registries.BuiltInRegistries.BLOCK.asLookup(), var11.getCompound(var12)));
         } catch (NumberFormatException var13) {
         }
      }
      this.testPress = var1.getString("TestPress");
      this.testField = var1.contains("TestField") ? var1.getInt("TestField") : -1;
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = new CompoundTag();
      this.writeShown(var2);
      var2.putLong("SyncAt", this.level != null ? this.level.getGameTime() : 0L);
      var2.putInt("DPower", this.dPower);
      var2.putInt("DLink", this.dLink);
      var2.putInt("DOpen", this.dOpen);
      var2.putInt("DClear", this.dClear);
      var2.putBoolean("Creeping", this.state == State.OPEN || this.state == State.EASING);   // (review B2) what the state says, not last tick's flag
      long[] var3 = new long[4];
      for (int var4 = 0; var4 < 4; var4++) {
         var3[var4] = this.rippleAt[var4] == Long.MIN_VALUE
            ? 0L
            : this.rippleAt[var4] << 20 | (long)Mth.clamp(Math.round(this.rippleA[var4] * 64.0F) + 512, 0, 1023) << 10 | (long)Mth.clamp(Math.round(this.rippleH[var4] * 64.0F), 0, 1023);
      }
      var2.putLongArray("Ripples", var3);
      return var2;
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   // ---- client
   private static float toward(float var0, float var1, float var2) {
      return var0 + Mth.clamp(var1 - var0, -var2, var2);
   }

   private float since(float var1) {
      return this.level == null ? 0.0F : Math.max(0.0F, (float)(this.level.getGameTime() - this.syncAt) + var1);
   }

   /** How far each movement has got now (clip frames): the number last sent, carried on the way it was going. */
   public float power(float var1) {
      return Mth.clamp(this.pPower + this.dPower * this.rate() * this.since(var1), 0.0F, T_POWER);
   }

   public float link(float var1) {
      return Mth.clamp(this.pLink + this.dLink * this.rate() * this.since(var1), 0.0F, T_LINK);
   }

   public float open(float var1) {
      return Mth.clamp(this.pOpen + this.dOpen * this.rate() * this.since(var1), 0.0F, T_OPEN);
   }

   public float clear(float var1) {
      return Mth.clamp(this.pClear + this.dClear * this.rate() * this.since(var1), 0.0F, T_CLEAR);
   }

   /** The index ring's creep while open (radians): one turn a minute, stopped where it stands when the gate seals. */
   public float creep(float var1) {
      return this.creep + (this.creeping ? this.since(var1) * Mth.TWO_PI / 1200.0F : 0.0F);
   }

   /** The field the server has now, in notches. */
   private float fieldNow() {
      float var1 = this.since(0.0F);
      return (this.fieldSteps < this.fieldTo ? Math.min(this.fieldTo, this.fieldSteps + var1) : Math.max(this.fieldTo, this.fieldSteps - var1)) / 20.0F;
   }

   /**
    * Client, once a tick: move everything that is switched one step toward where the gate's state says it should be.
    * The first tick after the gate is loaded goes straight there (nothing replays when you come back to it).
    */
   public void clientTick() {
      if (this.level == null) {
         return;
      }
      boolean var1 = !this.eased;
      float var2 = var1 ? 999.0F : this.rate();       // 2.170: the safety and vent clips at the gate's own pace
      boolean var3 = this.state == State.BROKEN, var4 = this.state != State.OFF && !var3 && this.state != State.RECOVERING;
      this.fieldCO = this.fieldC;
      this.strainCO = this.strainC;
      this.safeKO = this.safeK;
      this.ventKO = this.ventK;
      this.bandKO = this.bandK;
      this.heatKO = this.heatK;
      this.pumpO = this.pump;
      this.fieldC = toward(this.fieldC, this.fieldNow(), var1 ? 99.0F : 0.25F);
      this.strainC = toward(this.strainC, this.strain, var1 ? 99.0F : 0.012F);
      // the locking bars: across the vanes with SAFETY off (the safety clip, a frame a tick); a wreck holds them across until it has recovered
      this.safeK = toward(this.safeK, this.safetyOff || var3 ? 10.0F : 0.0F, var2);
      this.ventK = toward(this.ventK, this.venting ? 20.0F : 0.0F, var2);
      this.bandK = toward(this.bandK, var4 && this.pLink >= T_LINK && this.dLink == 0 ? 1.0F : 0.0F, var1 ? 99.0F : 0.05F);
      // the dump bars' heat: dull while the vanes vent, climbing to white through the warning, cooling over the wreck's minute
      long var5 = this.level.getGameTime() - this.stateAt;
      float var6 = var3 ? Mth.clamp(1.0F - var5 / (float)T_COOL, 0.0F, 1.0F) : (this.state == State.WARNING ? 0.55F + 0.45F * Mth.clamp(var5 / (float)T_WARN, 0.0F, 1.0F) : (this.venting ? 0.5F : 0.0F));
      this.heatK = toward(this.heatK, var6, var1 ? 99.0F : 0.03F);
      // (review B5) the warning's lobes: the membrane's edge pulls off the ring over three seconds and goes back as slowly when the warning is called off
      this.lobeKO = this.lobeK;
      this.lobeK = toward(this.lobeK, this.state == State.WARNING || var3 ? 1.0F : 0.0F, var1 ? 99.0F : 1.0F / 60.0F);
      // the pump shafts run up with the power and run down with it
      this.pumpRate = toward(this.pumpRate, var3 ? 0.0F : this.power(0.0F) / T_POWER, var1 ? 99.0F : 0.02F);
      this.pump += 0.3F * this.pumpRate * this.rate();        // 2.170: the supersized gate's larger shafts turn slower
      if (this.pump > Mth.TWO_PI * 64.0F) {
         this.pump -= Mth.TWO_PI * 64.0F;
         this.pumpO -= Mth.TWO_PI * 64.0F;
      }
      // 2.163: the fans run up with the power clip's own curve (they start after the capacitors have begun to rise),
      // run faster while the gate vents or warns, and run down in a wreck: eased, so they never start or stop in a frame
      this.fanO = this.fan;
      float var7 = var3 ? 0.0F : com.riftwalk.client.ClientHooks.gateFan(this) * (this.state == State.WARNING ? 1.6F : (this.venting ? 1.3F : 1.0F));
      this.fanRate = toward(this.fanRate, var7, var1 ? 99.0F : 0.02F);
      this.fan += 0.55F * this.fanRate * this.rate();
      if (this.fan > Mth.TWO_PI * 64.0F) {
         this.fan -= Mth.TWO_PI * 64.0F;
         this.fanO -= Mth.TWO_PI * 64.0F;
      }
      this.edgeKO = this.edgeK;
      float var8 = this.open(0.0F);
      boolean var9 = var3 ? var5 < 40L : this.dOpen != 0 && var8 >= SEAM_AT && var8 <= 214.0F;
      this.edgeK = toward(this.edgeK, var9 ? 1.0F : 0.0F, var1 ? 99.0F : 0.08F);
      if (this.seenState != this.state) {
         // the gold band runs once round the ring when the last shoe latches (not when you walk back to a linked gate)
         if (this.state == State.LINKED && this.seenState == State.LINKING) {
            this.linkedAt = this.level.getGameTime();
         }
         this.seenState = this.state;
      }
      if (var1) {
         this.fieldCO = this.fieldC;
         this.strainCO = this.strainC;
         this.safeKO = this.safeK;
         this.ventKO = this.ventK;
         this.bandKO = this.bandK;
         this.heatKO = this.heatK;
         this.lobeKO = this.lobeK;
         this.fanO = this.fan;
         this.edgeKO = this.edgeK;
         this.eased = true;
      }
      com.riftwalk.client.ClientHooks.gateClient(this);
   }

   public boolean formed() {
      return this.formed;
   }

   public State state() {
      return this.state;
   }

   public long stateAt() {
      return this.stateAt;
   }

   public boolean safetyOff() {
      return this.safetyOff;
   }

   public boolean venting() {
      return this.venting;
   }

   public float bearing() {
      return this.bearing;
   }

   public float strain() {
      return this.strain;
   }

   public int knob() {
      return this.knob;
   }

   public long rippleAt(int var1) {
      return this.rippleAt[var1];
   }

   public float rippleA(int var1) {
      return this.rippleA[var1];
   }

   public float rippleH(int var1) {
      return this.rippleH[var1];
   }
}
