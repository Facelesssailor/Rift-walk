package com.riftwalk.machine;

import com.riftwalk.registry.ModSounds;
import com.riftwalk.RiftWalkMod;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.BlockTags;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * 2.142: the Chrono Loom. A standing time field: stop, slow or race, out to a radius set on a dial, fuelled by power
 * and a Temporal Core that wears down. Players inside a stop are frozen unless they are on the Loom's allow list.
 *
 * <p>Start-up: seat a core, SPIN (takes five seconds), WEAVE (five more), then ENGAGE. Holding builds strain. With the
 * safety on the Loom eases off by itself at 85% and rests; with it off the strain runs to 100% and the field fails:
 * everything it held lurches forward at double speed, an uncontrolled bubble forms round the machine, and the core is
 * destroyed.
 */
public class RiftLoomBlockEntity extends BlockEntity implements LinkHost, MenuProvider {
   public enum State {
      OFF, SPINNING, SPUN, WEAVING, WOVEN, ENGAGED, REST, FAILED,
      /** 2.151: the run-down. Five seconds from SPIN off (or the power going) to standing still. */
      SPINDOWN
   }

   public static final int CORE_LIFE = 20 * 60 * 30;
   public static final float MIN_RADIUS = 32.0F, MAX_RADIUS = 256.0F;
   private static final int SPIN_START = 200 * 100, IDLE_COST = 40, WEAVE_COST = 400;
   private static final int SPIN_TICKS = 100, WEAVE_TICKS = 100, REST_TICKS = 20 * 60, FAIL_TICKS = 20 * 120;
   private static final int FAIL_BUBBLE_TICKS = 900;
   private static final float FAIL_BUBBLE_RADIUS = 48.0F;
   /** Power comes in from outside; only the Loom itself spends it. */
   private final class Store extends EnergyStorage {
      Store() {
         super(4000000, 200000, 0);
      }

      // 2.149 (review A4): power taken in is saved (the other machines did this; an idle Loom could lose a fill)
      @Override
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = super.receiveEnergy(var1, var2);
         if (var3 > 0 && !var2) {
            RiftLoomBlockEntity.this.setChanged();
         }
         return var3;
      }

      void set(int var1) {
         this.energy = Math.max(0, Math.min(this.capacity, var1));
      }

      void use(int var1) {
         this.energy = Math.max(0, this.energy - var1);
      }
   }

   private final Store energy = new Store();
   private State state = State.OFF;
   private int stateTicks;
   private boolean spinOn, engageOn, safetyOff;
   private int mode;                       // 0 stop, 1 slow, 2 race
   private float radius = 64.0F;
   private float strain;
   private int coreLife;                   // ticks of holding left in the seated core; 0 = no core
   private boolean destabNear;
   private long failBubbleAt = Long.MIN_VALUE, failBubbleUntil = Long.MIN_VALUE;
   private final LinkedHashMap<UUID, String> allow = new LinkedHashMap<>();
   private final List<BlockPos> consoles = new ArrayList<>();
   private boolean consolesTried;
   private String note = "";
   // 2.145: the full-size machine
   private boolean formed;
   private int consoleRev;
   private boolean powered;
   /** The last failure tore the frame (a true failure, not a knock-out): the wreck pose shows until it has recovered. */
   private boolean tore;
   @Nullable
   private Direction consoleSide;
   public static final int HEIGHT = 23;
   private static final TagKey<Block> FLOOR = BlockTags.create(RiftWalkMod.id("machine_floor"));
   // client-side animation state
   public float spinNow, spinPrev, weaveNow, weavePrev, engageNow, engagePrev;
   public float ringA, ringPrev, escA, escPrev, seatNow, seatPrev;
   public long stateAt = Long.MIN_VALUE, engagedAt = Long.MIN_VALUE;
   private State seenState;

   public RiftLoomBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.RIFT_LOOM.get(), var1, var2);
   }

   // ---- what the screen and the renderer read
   public EnergyStorage getEnergy() {
      return this.energy;
   }

   public State getState() {
      return this.state;
   }

   public int mode() {
      return this.mode;
   }

   public float radius() {
      return this.radius;
   }

   public float strain() {
      return this.strain;
   }

   public int coreLife() {
      return this.coreLife;
   }

   public boolean safetyOff() {
      return this.safetyOff;
   }

   public Map<UUID, String> allowed() {
      return this.allow;
   }

   public String note() {
      return this.note;
   }

   public boolean tore() {
      return this.tore;
   }

   public boolean isFormed() {
      return this.formed;
   }

   public int stateTicks() {
      return this.stateTicks;
   }

   public boolean failBubble(long var1) {
      return this.failBubbleUntil != Long.MIN_VALUE && var1 < this.failBubbleUntil;
   }

   /** Where the invisible solid blocks of the machine stand, relative to the controller. */
   private static List<BlockPos> cells() {
      List<BlockPos> var0 = new ArrayList<>();
      for (int var1 = 0; var1 < HEIGHT; var1++) {
         for (int var2 = -5; var2 <= 5; var2 += 10) {
            for (int var3 = -5; var3 <= 5; var3 += 10) {
               var0.add(new BlockPos(var2, var1, var3));
            }
         }
         if (var1 > 0) {
            var0.add(new BlockPos(0, var1, 0));
         }
      }
      for (int var4 = -1; var4 <= 1; var4++) {
         for (int var5 = -1; var5 <= 1; var5++) {
            if (var4 != 0 || var5 != 0) {
               var0.add(new BlockPos(var4, 0, var5));
            }
         }
      }
      return var0;
   }

   private static final List<BlockPos> CELLS = cells();
   public static final int HALF = 6;

   /** The control desk: three blocks on the platform, one in from the edge, on the side the builder stood. */
   private static List<BlockPos> deskCells(Direction var0) {
      List<BlockPos> var1 = new ArrayList<>();
      for (int var2 = -1; var2 <= 1; var2++) {
         var1.add(BlockPos.ZERO.relative(var0, HALF - 1).relative(var0.getClockWise(), var2));
      }
      return var1;
   }

   private static List<BlockPos> lookup() {
      List<BlockPos> var0 = new ArrayList<>(CELLS);
      for (Direction var2 : Direction.Plane.HORIZONTAL) {
         var0.addAll(deskCells(var2));
      }
      return var0;
   }

   private static final List<BlockPos> LOOKUP = lookup();

   public Direction deskSide() {
      return this.consoleSide != null ? this.consoleSide : Direction.NORTH;
   }

   public boolean powered() {
      return this.powered;
   }

   /** A Rift Kinetic Port in the platform turning under load. */
   public void receiveKinetic(int var1) {
      if (var1 > 0) {
         this.energy.set(this.energy.getEnergyStored() + var1);
         this.setChanged();
      }
   }

   public int comparator() {
      return Math.round(15.0F * this.energy.getEnergyStored() / (float)this.energy.getMaxEnergyStored());
   }
   private static final Map<net.minecraft.resources.ResourceKey<Level>, java.util.Set<BlockPos>> LOADED = new java.util.concurrent.ConcurrentHashMap<>();

   // 2.149 (review B12): the client keeps its own list. On a dedicated server the client's was empty, so the goggles
   // on a Kinetic Port under a Loom read "unlinked"
   private static final Map<net.minecraft.resources.ResourceKey<Level>, java.util.Set<BlockPos>> LOADED_CLIENT = new java.util.concurrent.ConcurrentHashMap<>();

   public static void forgetAll() {
      LOADED.clear();
   }

   private static Map<net.minecraft.resources.ResourceKey<Level>, java.util.Set<BlockPos>> loaded(Level var0) {
      return var0.isClientSide ? LOADED_CLIENT : LOADED;
   }

   public void onLoad() {
      super.onLoad();
      if (this.level != null) {
         loaded(this.level).computeIfAbsent(this.level.dimension(), var0 -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(this.worldPosition.immutable());
         ModelBody.track(this, this::bodySpec);
      }
   }

   /** 0.3.7.9: where the Loom's model stands, for the blocks that make its tower solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      if (!this.isFormed()) {
         return null;
      }
      // 0.3.7.16: with its own desk (no console add-ons), the body that has the desk on the side it stands on
      int d = ((Math.round(-this.deskSide().toYRot()) % 360) + 360) % 360;
      return new ModelBody.Spec(this.worldPosition, com.riftwalk.compat.AddonControls.cc() ? "chrono_loom" : "chrono_loom_d" + d, 0);
   }

   public void setRemoved() {
      super.setRemoved();
      if (this.level != null) {
         java.util.Set<BlockPos> var1 = loaded(this.level).get(this.level.dimension());
         if (var1 != null) {
            var1.remove(this.worldPosition);
         }
         this.dropCaps();
      }
   }

   /** 2.149 (review B17): a pipe holding this Loom's power handler lets go when the Loom goes or unloads. */
   private void dropCaps() {
      if (this.level instanceof ServerLevel var1 && this.formed) {
         for (int var2 = -HALF; var2 <= HALF; var2++) {
            for (int var3 = -HALF; var3 <= HALF; var3++) {
               BlockPos var4 = this.worldPosition.offset(var2, -1, var3);
               if (var1.isLoaded(var4)) {
                  var1.invalidateCapabilities(var4);
               }
            }
         }
      }
   }

   /** 2.149 (review B13): comparators on the platform's Power Ports are told when the reading changes. */
   private int lastComparator = -1;

   private void tellComparators(ServerLevel var1) {
      int var2 = this.comparator();
      if (var2 != this.lastComparator) {
         this.lastComparator = var2;
         for (int var3 = -HALF; var3 <= HALF; var3++) {
            for (int var4 = -HALF; var4 <= HALF; var4++) {
               BlockPos var5 = this.worldPosition.offset(var3, -1, var4);
               BlockState var6 = var1.getBlockState(var5);
               if (var6.is(ModBlocks.RIFT_POWER_PORT.get())) {
                  var1.updateNeighbourForOutputSignal(var5, var6.getBlock());
               }
            }
         }
      }
   }

   /** Stop one of the Loom's sounds for everyone who can hear it (a weave that was lost, a hum after shut-down). */
   private void hush(ServerLevel var1, net.minecraft.sounds.SoundEvent var2) {
      net.minecraft.network.protocol.game.ClientboundStopSoundPacket var3 = new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(var2.getLocation(), SoundSource.BLOCKS);
      Vec3 var4 = this.centre();
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 96.0 * 96.0) {
            var6.connection.send(var3);
         }
      }
   }

   private long humAt = Long.MIN_VALUE;

   /** The formed Loom whose platform this block is part of (a Rift Power Port in the platform feeds it). */
   @Nullable
   public static RiftLoomBlockEntity overFloor(Level var0, BlockPos var1) {
      java.util.Set<BlockPos> var2 = loaded(var0).get(var0.dimension());
      if (var2 == null) {
         return null;
      }
      for (BlockPos var4 : var2) {
         if (var4.getY() - 1 == var1.getY() && Math.abs(var4.getX() - var1.getX()) <= HALF && Math.abs(var4.getZ() - var1.getZ()) <= HALF
            && var0.getBlockEntity(var4) instanceof RiftLoomBlockEntity var5 && var5.formed) {
            return var5;
         }
      }
      return null;
   }

   /** The Loom a structure block belongs to, if any. */
   @Nullable
   public static RiftLoomBlockEntity at(Level var0, BlockPos var1) {
      for (BlockPos var3 : LOOKUP) {
         BlockPos var4 = var1.subtract(var3);
         if (var0.isLoaded(var4) && var0.getBlockState(var4).is(ModBlocks.CHRONO_LOOM.get()) && var0.getBlockEntity(var4) instanceof RiftLoomBlockEntity var5 && var5.formed) {
            return var5;
         }
      }
      return null;
   }

   private boolean floorWhole(ServerLevel var1) {
      BlockPos.MutableBlockPos var2 = new BlockPos.MutableBlockPos();
      for (int var3 = -HALF; var3 <= HALF; var3++) {
         for (int var4 = -HALF; var4 <= HALF; var4++) {
            var2.set(this.worldPosition.getX() + var3, this.worldPosition.getY() - 1, this.worldPosition.getZ() + var4);
            if (!var1.getBlockState(var2).is(FLOOR)) {
               return false;
            }
         }
      }
      return true;
   }

   private void checkStructure(ServerLevel var1) {
      boolean var2 = this.floorWhole(var1);
      if (var2) {
         BlockState var3 = ModBlocks.RIFT_STRUCTURE.get().defaultBlockState();
         for (BlockPos var5 : CELLS) {
            BlockPos var6 = this.worldPosition.offset(var5);
            BlockState var7 = var1.getBlockState(var6);
            if (!var7.is(ModBlocks.RIFT_STRUCTURE.get()) && var7.canBeReplaced()) {
               var1.setBlock(var6, var3, 3);
            }
         }
         if (this.consoleSide == null) {
            this.consoleSide = Direction.NORTH;
         }
         // the desk: a block high, so the consoles stand a block off the floor; the operator stands on the platform edge and looks in
         BlockState var14 = var3;
         for (BlockPos var15 : deskCells(this.consoleSide)) {
            BlockPos var16 = this.worldPosition.offset(var15);
            BlockState var17 = var1.getBlockState(var16);
            if (!var17.equals(var14) && (var17.canBeReplaced() || var17.is(ModBlocks.RIFT_STRUCTURE.get()))) {
               var1.setBlock(var16, var14, 3);
            }
         }
         // 2.158 (owner: "old collisions ... both on loom"): the Loom only ever added its unseen solid cells. A Loom
         // that was first built to an older shape (the 11 x 11 one had its columns at 4, not 5), or whose desk has
         // moved to another side, kept the old cells. Every few seconds anything of that kind inside its own space
         // that is not part of its present body is taken away
         if (this.pruneIn-- <= 0) {
            this.pruneIn = 4;
            this.sweepBox(var1, true);
         }
      }
      if (var2 != this.formed) {
         this.formed = var2;
         for (int var12 = -HALF; var12 <= HALF; var12++) {
            for (int var13 = -HALF; var13 <= HALF; var13++) {
               var1.invalidateCapabilities(this.worldPosition.offset(var12, -1, var13));
            }
         }
         if (var2) {
            var1.playSound(null, this.worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.7F);
            this.say(var1, "ui.riftwalk.loom.formed");
            this.clearConsoles(var1);
            this.placeConsoles(var1, this.consoleSide);
         } else {
            this.clearConsoles(var1);
            this.removeStructure(var1);
            this.dropField(var1);
            this.spinOn = false;
            this.engageOn = false;
            if (this.state != State.FAILED) {
               this.state = State.OFF;
               this.stateTicks = 0;
            }
         }
         this.sync();
      }
   }

   private void clearConsoles(ServerLevel var1) {
      for (BlockPos var3 : this.consoles) {
         if (ControllingConsoles.isConsole(var1.getBlockState(var3))) {
            var1.removeBlock(var3, false);
         }
      }
      if (!this.consoles.isEmpty()) {
         CreateHook.dropLinks(var1, this.worldPosition);
      }
      this.consoles.clear();
   }

   /** 2.158: everything of the Loom's body goes, whatever shape it was first built to: its whole space is swept, not only the present cells. */
   private void removeStructure(ServerLevel var1) {
      this.sweepBox(var1, false);
   }

   /** The space over the platform, up to the top of the crown. */
   public static final int BOX_TOP = 29;
   private int pruneIn;

   /**
    * Take away unseen solid cells in the Loom's own space (over its 13 x 13 platform). keepBody: leave the cells of
    * its present body and desk and take only what is left over from an older shape; otherwise take them all.
    */
   private void sweepBox(ServerLevel var1, boolean var2) {
      java.util.Set<BlockPos> var3 = new java.util.HashSet<>();
      if (var2) {
         var3.addAll(CELLS);
         var3.addAll(deskCells(this.deskSide()));
      }
      BlockPos.MutableBlockPos var4 = new BlockPos.MutableBlockPos();
      for (int var5 = 0; var5 <= BOX_TOP; var5++) {
         for (int var6 = -HALF; var6 <= HALF; var6++) {
            for (int var7 = -HALF; var7 <= HALF; var7++) {
               var4.set(this.worldPosition.getX() + var6, this.worldPosition.getY() + var5, this.worldPosition.getZ() + var7);
               if (var1.getBlockState(var4).is(ModBlocks.RIFT_STRUCTURE.get()) && !var3.contains(new BlockPos(var6, var5, var7))) {
                  var1.setBlock(var4, Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
      }
   }

   public int energyStored() {
      return this.energy.getEnergyStored();
   }

   private Vec3 centre() {
      return Vec3.atCenterOf(this.worldPosition);
   }

   private int phase() {
      return this.mode == 0 ? TimeBubble.STOP : (this.mode == 1 ? TimeBubble.SLOW : TimeBubble.RACE);
   }

   /** Power per tick to hold the field: rises with the square of the range; slowing and racing cost less than stopping. */
   public int holdCost() {
      float var1 = 400.0F + this.radius * this.radius * 0.05F;
      return Math.round(var1 * (this.mode == 0 ? 1.0F : (this.mode == 1 ? 0.5F : 0.8F)));
   }

   // ---- menu
   public Component getDisplayName() {
      return Component.translatable("block.riftwalk.chrono_loom");
   }

   public AbstractContainerMenu createMenu(int var1, Inventory var2, Player var3) {
      return new RiftLoomMenu(var1, var2, this.worldPosition);
   }

   public void allow(UUID var1, String var2, boolean var3) {
      if (var3) {
         this.allow.put(var1, var2);
      } else {
         this.allow.remove(var1);
      }
      this.sync();
   }

   public void toggleAllow(UUID var1, String var2) {
      this.allow(var1, var2, !this.allow.containsKey(var1));
   }

   private void say(ServerLevel var1, String var2, Object... var3) {
      Vec3 var4 = this.centre();
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 32.0 * 32.0) {
            TimeBubble.bar(var6, Component.translatable(var2, var3));
         }
      }
   }

   public boolean seatCore(ServerPlayer var1) {
      if (!(this.level instanceof ServerLevel var2)) {
         return false;
      }
      if (this.coreLife > 0) {
         TimeBubble.bar(var1, Component.translatable("ui.riftwalk.core.full"));
         return false;
      }
      if (this.state == State.FAILED) {
         TimeBubble.bar(var1, Component.translatable("ui.riftwalk.loom.failed"));
         return false;
      }
      this.coreLife = CORE_LIFE;
      var2.playSound(null, this.worldPosition, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.5F, 0.9F);
      TimeBubble.bar(var1, Component.translatable("ui.riftwalk.loom.core_in"));
      this.sync();
      return true;
   }

   /** The core comes out (only a fresh one is worth returning; a worn one is spent). */
   public void ejectCore(ServerPlayer var1) {
      if (!(this.level instanceof ServerLevel var2) || this.coreLife <= 0 || this.state == State.ENGAGED || this.state == State.WEAVING) {
         return;
      }
      boolean var3 = this.coreLife >= CORE_LIFE;
      this.coreLife = 0;
      if (this.state == State.WOVEN) {
         this.enter(State.SPUN);
      }
      if (var3) {
         ItemStack var4 = new ItemStack(ModBlocks.TEMPORAL_CORE.get());
         if (!var1.getInventory().add(var4)) {
            var1.drop(var4, false);
         }
      }
      TimeBubble.bar(var1, Component.translatable(var3 ? "ui.riftwalk.core.out" : "ui.riftwalk.loom.core_spent"));
      var2.playSound(null, this.worldPosition, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.5F, 0.8F);
      this.sync();
   }

   // ---- link host (the two consoles)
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
      return RiftChannels.LOOM;
   }

   public int linkOutput(LinkHost.Channel var1) {
      if (var1 == RiftChannels.STRAIN) {
         return Math.round(this.strain * 15.0F);
      } else if (var1 == RiftChannels.ENERGY) {
         return Math.round(15.0F * this.energy.getEnergyStored() / (float)this.energy.getMaxEnergyStored());
      } else if (var1 == RiftChannels.LOOM_WEAR) {
         return this.coreLife <= 0 ? 0 : Math.max(1, Math.round(15.0F * this.coreLife / (float)CORE_LIFE));
      } else if (var1 == RiftChannels.LOOM_SPUN) {
         return this.state.ordinal() >= State.SPUN.ordinal() && this.state.ordinal() <= State.ENGAGED.ordinal() ? 15 : 0;
      } else if (var1 == RiftChannels.READY) {
         return this.state == State.WOVEN ? 15 : 0;
      } else if (var1 == RiftChannels.LOOM_HOLD) {
         return this.state == State.ENGAGED ? 15 : 0;
      } else if (var1 == RiftChannels.LOOM_REST) {
         return this.state == State.REST ? 15 : 0;
      } else if (var1 == RiftChannels.FAULT) {
         return this.state == State.FAILED ? 15 : 0;
      }
      return 0;
   }

   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (!(this.level instanceof ServerLevel var6)) {
         return;
      }
      if (var1 == RiftChannels.LOOM_SPIN) {
         this.spinOn = var3 > 0;
      } else if (var1 == RiftChannels.LOOM_WEAVE) {
         if (var2 == 0 && var3 > 0) {
            this.pressWeave(var6);
         }
      } else if (var1 == RiftChannels.LOOM_ENGAGE) {
         this.engageOn = var3 > 0;
      } else if (var1 == RiftChannels.LOOM_SAFETY) {
         if (var3 > 0 != this.safetyOff) {
            this.safetyOff = var3 > 0;
            this.say(var6, this.safetyOff ? "ui.riftwalk.loom.safety_off" : "ui.riftwalk.loom.safety_on");
         }
      } else if (var1 == RiftChannels.LOOM_MODE) {
         int var7 = RiftChannels.notch3(var3);
         if (var7 != this.mode) {
            this.mode = var7;
            this.say(var6, "ui.riftwalk.loom.mode." + var7);
         }
      } else if (var1 == RiftChannels.LOOM_RANGE) {
         float var8 = MIN_RADIUS + (MAX_RADIUS - MIN_RADIUS) * var3 / 15.0F;
         if (Math.abs(var8 - this.radius) > 0.5F) {
            this.radius = var8;
            this.say(var6, "ui.riftwalk.loom.range", Integer.toString(Math.round(var8)), String.format("%,d", this.holdCost()));
         }
      } else if (var1 == RiftChannels.ESTOP) {
         if (var2 == 0 && var3 > 0) {
            this.spinOn = false;
            this.engageOn = false;
         }
      } else {
         return;
      }
      this.sync();
   }

   private void pressWeave(ServerLevel var1) {
      if (this.state != State.SPUN) {
         this.say(var1, this.state == State.OFF || this.state == State.SPINNING ? "ui.riftwalk.loom.need_spin" : "ui.riftwalk.loom.busy");
      } else if (this.coreLife <= 0) {
         this.say(var1, "ui.riftwalk.loom.need_core");
      } else if (this.energy.getEnergyStored() < WEAVE_COST * 10) {
         // 2.149 (review B8): it started for one tick and played the whole weave sound for a weave that never happened
         this.say(var1, "ui.riftwalk.loom.no_power");
      } else {
         this.enter(State.WEAVING);
         var1.playSound(null, this.worldPosition, ModSounds.LOOM_WEAVE.get(), SoundSource.BLOCKS, 2.5F, 1.0F);
      }
   }

   /**
    * 2.152: for the debug command. Shuts down every Loom loaded in this dimension: off does the ordinary run-down;
    * reset also clears a rest, a failure and its bubble at once. Returns how many it found.
    */
   public static int debugShutdown(ServerLevel var0, boolean var1) {
      java.util.Set<BlockPos> var2 = LOADED.get(var0.dimension());
      int var3 = 0;
      if (var2 != null) {
         for (BlockPos var5 : new ArrayList<>(var2)) {
            if (var0.getBlockEntity(var5) instanceof RiftLoomBlockEntity var6) {
               var3++;
               var6.spinOn = false;
               var6.engageOn = false;
               var6.dropField(var0);
               if (var1) {
                  var6.strain = 0.0F;
                  var6.tore = false;
                  var6.failBubbleUntil = Long.MIN_VALUE;
                  var6.failBubbleAt = Long.MIN_VALUE;
                  var6.enter(State.OFF);
               } else if (var6.state.ordinal() >= State.SPINNING.ordinal() && var6.state.ordinal() <= State.ENGAGED.ordinal()) {
                  var6.runDown(var0);
               }
               var6.sync();
            }
         }
      }
      return var3;
   }

   /** 2.151: the shut-down. The field has been dropped; the weave lets go and the rings run down over five seconds. */
   private void runDown(ServerLevel var1) {
      Vec3 var2 = this.centre();
      var1.playSound(null, var2.x, var2.y + 11.0, var2.z, ModSounds.LOOM_SPINDOWN.get(), SoundSource.BLOCKS, 4.0F, 1.0F);
      this.hush(var1, ModSounds.LOOM_WEAVE.get());
      this.enter(State.SPINDOWN);
   }

   private void enter(State var1) {
      this.state = var1;
      this.stateTicks = 0;
      this.sync();
   }

   private void dropField(ServerLevel var1) {
      TimeBubble.end(var1, this.worldPosition);
   }

   /** A Temporal Core went off with this Loom inside its bubble. */
   public void knockOut(ServerLevel var1) {
      if (this.state == State.OFF) {
         return;
      }
      this.dropField(var1);
      this.strain = 0.0F;
      // 2.149 (review B9): its switches go off with it, so it has nothing to announce afterwards
      this.spinOn = false;
      this.engageOn = false;
      this.hush(var1, ModSounds.LOOM_HUM.get());
      this.hush(var1, ModSounds.LOOM_WEAVE.get());
      this.enter(State.FAILED);
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 12.0, this.worldPosition.getZ() + 0.5, 60, 0.6, 0.6, 0.6, 0.4);
   }

   private void fail(ServerLevel var1) {
      // 7c: the snap-back, then a small uncontrolled bubble
      TimeBubble.snapBack(var1, this.worldPosition);
      this.coreLife = 0;
      this.strain = 0.0F;
      this.failBubbleAt = var1.getGameTime();
      this.failBubbleUntil = this.failBubbleAt + FAIL_BUBBLE_TICKS;
      Vec3 var2 = this.centre();
      // 2.145: the failure has its own sound and animation (the frame racks, the shuttles are thrown, it snaps back at 3.9 s)
      var1.playSound(null, var2.x, var2.y + 12.0, var2.z, ModSounds.LOOM_FAIL.get(), SoundSource.BLOCKS, 6.0F, 1.0F);
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var2.x, var2.y + 12.0, var2.z, 120, 2.5, 5.0, 2.5, 0.5);
      this.say(var1, "ui.riftwalk.loom.fail");
      this.tore = true;
      this.enter(State.FAILED);
   }

   public static void clientTick(Level var0, BlockPos var1, BlockState var2, RiftLoomBlockEntity var3) {
      long var4 = var0.getGameTime();
      if (var3.seenState != var3.state) {
         // a state seen for the first time on load is treated as long settled, so nothing replays
         var3.stateAt = var3.seenState == null ? var4 - var3.stateTicks : var4;
         if (var3.state == State.ENGAGED) {
            var3.engagedAt = var3.stateAt;
         }
         if (var3.seenState == null) {
            boolean var6 = var3.state.ordinal() >= State.SPUN.ordinal() && var3.state.ordinal() <= State.ENGAGED.ordinal();
            var3.spinNow = var6 ? 1.0F : 0.0F;
            var3.weaveNow = var3.state == State.WOVEN || var3.state == State.ENGAGED ? 1.0F : 0.0F;
            var3.engageNow = var3.state == State.ENGAGED ? 1.0F : 0.0F;
            var3.seatNow = var3.coreLife > 0 ? 1.0F : 0.0F;
         }
         var3.seenState = var3.state;
      }
      var3.spinPrev = var3.spinNow;
      var3.weavePrev = var3.weaveNow;
      var3.engagePrev = var3.engageNow;
      var3.ringPrev = var3.ringA;
      var3.escPrev = var3.escA;
      var3.seatPrev = var3.seatNow;
      var3.seatNow += Mth.clamp((var3.coreLife > 0 ? 1.0F : 0.0F) - var3.seatNow, -0.1F, 0.05F);
      // 2.147: the animation follows what the machine has actually done. Spinning up shows its real progress, a
      // resting, failed, unformed or unpowered Loom stands still, and the weave only shows while it is being woven or held
      float var8 = 0.0F;
      if (var3.formed) {
         if (var3.state == State.SPINNING) {
            var8 = Mth.clamp((var4 - var3.stateAt) / 100.0F, 0.0F, 1.0F);
         } else if (var3.state == State.SPUN || var3.state == State.WEAVING || var3.state == State.WOVEN || var3.state == State.ENGAGED) {
            var8 = 1.0F;
         } else if (var3.state == State.REST && var3.powered && var3.spinOn) {
            var8 = 0.3F;   // resting with SPIN still on: it idles, ready to come back up
         }
      }
      float var9 = var3.state == State.FAILED ? 0.04F : (var3.state == State.REST ? 0.02F : 0.01F);
      var3.spinNow += Mth.clamp(var8 - var3.spinNow, -var9, 0.02F);
      float var10 = !var3.formed ? 0.0F : (var3.state == State.WOVEN || var3.state == State.ENGAGED ? 1.0F : (var3.state == State.WEAVING ? Math.min(1.0F, (var4 - var3.stateAt) / 100.0F) : 0.0F));
      var3.weaveNow += Mth.clamp(var10 - var3.weaveNow, -0.03F, 0.02F);
      var3.engageNow += Mth.clamp((var3.formed && var3.state == State.ENGAGED ? 1.0F : 0.0F) - var3.engageNow, -0.05F, 0.025F);
      com.riftwalk.client.ClientHooks.loomHum(var3);
      var3.ringA += 0.11F * var3.spinNow * (1.0F + 0.6F * var3.engageNow);
      var3.escA += var3.spinNow * (1.0F + var3.engageNow) / 8.0F;
      if (var3.ringA > 1000.0F) {
         var3.ringA -= 200.0F * Mth.TWO_PI;
         var3.ringPrev -= 200.0F * Mth.TWO_PI;
      }
      if (var3.state == State.ENGAGED) {
         BubbleZones.reportField(var1.asLong(), var3.centre(), var3.radius, var3.phase(), var4);
      } else if (var3.failBubbleUntil != Long.MIN_VALUE && var4 < var3.failBubbleUntil) {
         BubbleZones.reportField(var1.asLong(), var3.centre(), FAIL_BUBBLE_RADIUS, TimeBubble.phase(var4 - var3.failBubbleAt), var4);
      }
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftLoomBlockEntity var3) {
      ServerLevel var4 = (ServerLevel)var0;
      ModelBody.ensure(var3, var3.bodySpec(), null);
      long var5 = var4.getGameTime();
      CreateHook.links(var4, var3, "loom");
      if (var5 % 20L == 3L) {
         var3.checkStructure(var4);
      }
      if (var3.formed && var3.consoleRev < 2) {
         var3.clearConsoles(var4);
         var3.checkStructure(var4);
         var3.placeConsoles(var4, var3.consoleSide);
      }
      boolean var20 = var3.energy.getEnergyStored() >= 200;
      if (var20 != var3.powered) {
         var3.powered = var20;
         var3.sync();
      }
      if (!var3.formed) {
         if (var3.spinOn || var3.engageOn) {
            var3.spinOn = false;
            var3.engageOn = false;
            var3.say(var4, "ui.riftwalk.loom.unformed");
            var3.sync();
         }
         if (var3.state != State.FAILED) {
            return;
         }
      }
      // 2.147: every step needs the one before it, and power. A switch thrown out of turn goes back by itself
      if (var3.spinOn && var3.state == State.OFF && var3.energy.getEnergyStored() < SPIN_START) {
         var3.spinOn = false;
         var3.say(var4, "ui.riftwalk.loom.no_power");
         var3.sync();
      }
      if (var3.spinOn && (var3.state == State.FAILED || var3.state == State.REST && var3.energy.getEnergyStored() < IDLE_COST)) {
         var3.spinOn = false;
         var3.say(var4, var3.state == State.REST ? "ui.riftwalk.loom.no_power" : "ui.riftwalk.loom.failed");
         var3.sync();
      }
      if (var5 % 20L == 9L) {
         var3.tellComparators(var4);
      }
      if (var5 % 40L == 23L && var3.formed) {
         var3.tendConsoles(var4);
      }
      if (var3.engageOn && var3.state != State.WOVEN && var3.state != State.ENGAGED) {
         var3.engageOn = false;
         var3.say(var4, "ui.riftwalk.loom.need_weave");
         var3.sync();
      }
      // 2.151: the hum is a loop played by each client and tied to how fast the rings are turning (ClientHooks.loomHum).
      // It was a four-second sound sent again and again from here, and only to players within 25 blocks at that moment,
      // so it cut off for anyone who had walked away and come back
      State var7 = var3.state;
      float var8 = var3.strain;
      var3.stateTicks++;
      String var9 = "";
      switch (var3.state) {
         case OFF:
            if (var3.spinOn) {
               var3.enter(State.SPINNING);
               var4.playSound(null, var1, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.6F);
            }
            break;
         case SPINNING:
            if (!var3.spinOn) {
               var3.runDown(var4);
            } else if (var3.energy.getEnergyStored() < 200) {
               // out of power part-way: it runs down, it does not sit there turning
               var3.spinOn = false;
               var3.runDown(var4);
               var9 = "ui.riftwalk.loom.no_power";
            } else {
               var3.energy.use(200);
               if (var3.stateTicks >= SPIN_TICKS) {
                  var3.enter(State.SPUN);
                  var4.playSound(null, var1, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 2.0F, 1.0F);
               }
            }
            break;
         case SPUN:
            if (!var3.spinOn) {
               var3.runDown(var4);
            } else if (var3.energy.getEnergyStored() < IDLE_COST) {
               var3.spinOn = false;
               var3.runDown(var4);
               var9 = "ui.riftwalk.loom.no_power";
            } else {
               var3.energy.use(IDLE_COST);
            }
            break;
         case WEAVING:
            if (!var3.spinOn) {
               var3.hush(var4, ModSounds.LOOM_WEAVE.get());
               var3.runDown(var4);
            } else if (var3.coreLife <= 0 || var3.energy.getEnergyStored() < WEAVE_COST) {
               // the weave is lost if the core comes out or the power drops
               var3.hush(var4, ModSounds.LOOM_WEAVE.get());
               var3.enter(State.SPUN);
               var9 = var3.coreLife <= 0 ? "ui.riftwalk.loom.need_core" : "ui.riftwalk.loom.no_power";
            } else if (var3.stateTicks >= WEAVE_TICKS) {
               var3.enter(State.WOVEN);
               var4.playSound(null, var1, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 2.0F, 1.4F);
            } else if (var3.stateTicks % 10 == 0) {
               var3.energy.use(WEAVE_COST * 10);
               var4.sendParticles(ParticleTypes.END_ROD, var1.getX() + 0.5, var1.getY() + 12.0, var1.getZ() + 0.5, 8, 1.5, 3.0, 1.5, 0.02);
            }
            break;
         case WOVEN:
            if (!var3.spinOn) {
               var3.runDown(var4);
            } else if (var3.coreLife <= 0) {
               var3.enter(State.SPUN);
            } else if (var3.energy.getEnergyStored() < IDLE_COST) {
               var3.spinOn = false;
               var3.runDown(var4);
               var9 = "ui.riftwalk.loom.no_power";
            } else if (var3.engageOn) {
               if (Wards.blocks(var4, var3.centre(), Wards.TIME, 0.2F)) {
                  // 2.153 (Loom stage 3): standing inside a ward that keeps time fields out, it cannot send one out
                  var3.engageOn = false;
                  var9 = "ui.riftwalk.loom.warded";
               } else if (var3.energy.getEnergyStored() < var3.holdCost() * 20) {
                  var3.engageOn = false;
                  var9 = "ui.riftwalk.loom.no_power";
               } else {
                  var3.enter(State.ENGAGED);
                  var4.playSound(null, var1, ModSounds.LOOM_ENGAGE.get(), SoundSource.BLOCKS, 5.0F, 1.0F);
               }
            }
            break;
         case ENGAGED:
            int var10 = var3.holdCost();
            if (!var3.spinOn || !var3.engageOn) {
               var3.dropField(var4);
               if (var3.spinOn) {
                  var3.enter(State.WOVEN);
               } else {
                  var3.runDown(var4);
               }
            } else if (var3.energy.getEnergyStored() < var10) {
               var3.dropField(var4);
               var3.engageOn = false;
               var3.enter(State.WOVEN);
               var3.say(var4, "ui.riftwalk.loom.no_power");
            } else {
               var3.energy.use(var10);
               var3.coreLife--;
               if (var5 % 40L == 0L) {
                  var3.destabNear = var3.destabilizerRunning(var4);
               }
               // strain: four minutes of a full stop at the widest range; slower for slow and race and for small fields
               float var11 = (var3.mode == 0 ? 1.0F : (var3.mode == 1 ? 0.5F : 0.8F)) * (0.6F + 0.4F * var3.radius / MAX_RADIUS) * (var3.destabNear ? 1.5F : 1.0F);
               var3.strain = Math.min(1.0F, var3.strain + var11 / (20.0F * 60.0F * 4.0F));
               TimeBubble.field(var4, var1, var3.centre(), var3.radius, var3.phase(), var3.allow.keySet(), true, false);
               if (var3.coreLife <= 0) {
                  var3.dropField(var4);
                  var3.say(var4, "ui.riftwalk.loom.core_spent");
                  var3.enter(State.SPUN);
               } else if (var3.strain >= 1.0F) {
                  var3.fail(var4);
               } else if (var3.strain >= 0.85F && !var3.safetyOff) {
                  // 8a: self-relieving
                  var3.dropField(var4);
                  var3.say(var4, "ui.riftwalk.loom.relief");
                  var4.playSound(null, var1, ModSounds.LOOM_RELIEF.get(), SoundSource.BLOCKS, 3.0F, 1.0F);
                  var3.enter(State.REST);
               } else if (var3.strain >= 0.7F && var5 % 40L == 0L) {
                  var4.playSound(null, var1, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2.0F, 0.6F + var3.strain);
                  var9 = var3.safetyOff ? "ui.riftwalk.loom.strain_unsafe" : "ui.riftwalk.loom.strain";
               }
            }
            break;
         case SPINDOWN:
            if (var3.stateTicks >= SPIN_TICKS) {
               var3.enter(State.OFF);
            }
            break;
         case REST:
            if (var3.stateTicks >= REST_TICKS && var3.strain <= 0.2F) {
               // 2.149 (review B7): back to OFF. With SPIN still on it spins up again the proper way (five seconds
               // and the start-up charge); it used to come out of the rest already spun
               var3.enter(State.OFF);
            }
            break;
         case FAILED:
            if (var3.stateTicks == 78 && var3.tore) {
               var4.sendParticles(ParticleTypes.FLASH, var1.getX() + 0.5, var1.getY() + 12.0, var1.getZ() + 0.5, 2, 0.5, 0.5, 0.5, 0.0);
               var4.sendParticles(ParticleTypes.END_ROD, var1.getX() + 0.5, var1.getY() + 12.0, var1.getZ() + 0.5, 160, 2.0, 5.0, 2.0, 0.5);
            }
            if (var3.stateTicks >= FAIL_TICKS) {
               var3.tore = false;
               var3.enter(State.OFF);
            }
      }
      if (var3.state != State.ENGAGED && var3.strain > 0.0F) {
         var3.strain = Math.max(0.0F, var3.strain - 1.0F / (20.0F * 90.0F));
      }
      if (var3.failBubbleUntil != Long.MIN_VALUE) {
         if (var5 < var3.failBubbleUntil) {
            TimeBubble.field(var4, var1, var3.centre(), FAIL_BUBBLE_RADIUS, TimeBubble.phase(var5 - var3.failBubbleAt), java.util.Set.of(), false, true);
         } else {
            TimeBubble.end(var4, var1);
            var3.failBubbleUntil = Long.MIN_VALUE;
            var3.failBubbleAt = Long.MIN_VALUE;
            var3.sync();
         }
      }
      if (!var9.equals(var3.note)) {
         var3.note = var9;
         if (!var9.isEmpty()) {
            var3.say(var4, var9);
         }
         var3.sync();
      }
      if (var5 % 20L == 0L && (var7 != var3.state || Math.abs(var8 - var3.strain) > 0.0F || var3.state == State.ENGAGED)) {
         var3.sync();
      }
      if (var5 % 10L == 4L) {
         for (int var12 = 0; var12 < var3.consoles.size(); var12++) {
            if (var12 == 0) {
               ConsoleSync.sync(var4, var3.consoles.get(0), var3.worldPosition, "loom_control",
                  // 2.149 (review B15): the knobs show what the Loom is set to (they read 0 on a new desk)
                  Map.of("spin", var3.spinOn ? 15 : 0, "engage", var3.engageOn ? 15 : 0, "safety", var3.safetyOff ? 15 : 0,
                     "mode", var3.mode,
                     "range", Math.round(15.0F * (var3.radius - MIN_RADIUS) / (MAX_RADIUS - MIN_RADIUS))),
                  var3.state.name(), "R " + Math.round(var3.radius) + "  " + (var3.mode == 0 ? "STOP" : (var3.mode == 1 ? "SLOW" : "RACE")));
               com.riftwalk.compat.MachineLines.put(var4, var3.worldPosition, "CHRONO LOOM", var3.state.name(), "R " + Math.round(var3.radius) + "  " + (var3.mode == 0 ? "STOP" : (var3.mode == 1 ? "SLOW" : "RACE")),
                  ConsoleSync.pct("STRAIN", var3.linkOutput(RiftChannels.STRAIN)));
            }
         }
      }
      // a relieved or failed Loom lets go of ENGAGE so it cannot re-engage by itself
      if ((var3.state == State.REST || var3.state == State.FAILED) && var3.engageOn) {
         var3.engageOn = false;
      }
   }

   private boolean destabilizerRunning(ServerLevel var1) {
      int var2 = (int)Math.min(this.radius, 96.0F);
      int var3 = this.worldPosition.getX(), var4 = this.worldPosition.getZ();
      for (int var5 = (var3 - var2) >> 4; var5 <= (var3 + var2) >> 4; var5++) {
         for (int var6 = (var4 - var2) >> 4; var6 <= (var4 + var2) >> 4; var6++) {
            LevelChunk var7 = var1.getChunkSource().getChunkNow(var5, var6);
            if (var7 == null) {
               continue;
            }
            for (BlockEntity var9 : var7.getBlockEntities().values()) {
               if (var9 instanceof RiftDestabilizerBlockEntity var10 && var10.isOn()) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   // ---- consoles
   /** 2.149 (review B16): a console that has gone is stood again (every two seconds while formed). */
   /**
    * 2.151: each console is looked after on its own, by where it belongs (the two outer cells of the desk), every two
    * seconds. The old check only looked at the positions it had on record, so a Loom that had lost a console before
    * 2.149, or had only ever stood one, never got it back.
    */
   private void tendConsoles(ServerLevel var1) {
      if (ControllingConsoles.block() == null) {
         return;
      }
      Direction var2 = this.deskSide();
      List<BlockPos> var3 = deskCells(var2);
      String[] var4 = {"loom_control", "loom_status"};
      BlockPos[] var5 = {this.worldPosition.offset(var3.get(0)).above(), this.worldPosition.offset(var3.get(2)).above()};
      boolean var6 = false;
      for (int var7 = 0; var7 < 2; var7++) {
         BlockState var8 = var1.getBlockState(var5[var7]);
         if (!ControllingConsoles.isConsole(var8) && (var8.canBeReplaced() || var8.is(ModBlocks.RIFT_STRUCTURE.get()))) {
            if (var8.is(ModBlocks.RIFT_STRUCTURE.get())) {
               var1.removeBlock(var5[var7], false);
            }
            ControllingConsoles.place(var1, var5[var7], var2.getOpposite(), this.worldPosition, var4[var7]);
            var6 = true;
         }
      }
      if (var6 || this.consoles.size() != 2 || !this.consoles.get(0).equals(var5[0]) || !this.consoles.get(1).equals(var5[1])) {
         // a console on record somewhere else (an older layout) goes
         for (BlockPos var10 : this.consoles) {
            if (!var10.equals(var5[0]) && !var10.equals(var5[1]) && ControllingConsoles.isConsole(var1.getBlockState(var10))) {
               var1.removeBlock(var10, false);
            }
         }
         this.consoles.clear();
         this.consoles.add(var5[0]);
         this.consoles.add(var5[1]);
         this.consoleRev = 2;
         this.setChanged();
      }
   }

   public static boolean isConsoleSpot(Level var0, BlockPos var1) {
      java.util.Set<BlockPos> var2 = loaded(var0).get(var0.dimension());
      if (var2 != null) {
         for (BlockPos var4 : var2) {
            if (Math.abs(var4.getX() - var1.getX()) <= HALF + 1 && Math.abs(var4.getZ() - var1.getZ()) <= HALF + 1
               && var0.getBlockEntity(var4) instanceof RiftLoomBlockEntity var5 && var5.consoles.contains(var1)) {
               return true;
            }
         }
      }
      return false;
   }

   public void placeConsoles(ServerLevel var1, @Nullable Direction var2) {
      this.consolesTried = true;
      if (!this.consoles.isEmpty() || ControllingConsoles.block() == null) {
         return;
      }
      List<Direction> var3 = new ArrayList<>();
      if (var2 != null && var2.getAxis().isHorizontal()) {
         var3.add(var2);
         var3.add(var2.getClockWise());
         var3.add(var2.getCounterClockWise());
         var3.add(var2.getOpposite());
      } else {
         for (Direction var5 : Direction.Plane.HORIZONTAL) {
            var3.add(var5);
         }
      }
      if (var2 != null && var2.getAxis().isHorizontal()) {
         this.consoleSide = var2;
      }
      if (!this.formed) {
         // 2.145: the consoles stand on the edge of the platform, so they wait for it
         this.setChanged();
         return;
      }
      // 2.147: on the desk, one in from the platform edge. A console's facing is the way its operator looks, so it
      // is the way in to the machine (2.145 had them the other way round, facing out)
      Direction var8 = this.deskSide();
      List<BlockPos> var9 = deskCells(var8);
      String[] var6 = {"loom_control", "loom_status"};
      BlockPos[] var10 = {this.worldPosition.offset(var9.get(0)).above(), this.worldPosition.offset(var9.get(2)).above()};
      for (int var14 = 0; var14 < 2; var14++) {
         if (var1.getBlockState(var10[var14]).canBeReplaced() && ControllingConsoles.place(var1, var10[var14], var8.getOpposite(), this.worldPosition, var6[var14])) {
            this.consoles.add(var10[var14]);
         }
      }
      this.consoleRev = 2;
      this.setChanged();
   }

   public void dismantle(ServerLevel var1) {
      TimeBubble.end(var1, this.worldPosition);
      this.removeStructure(var1);
      for (BlockPos var3 : this.consoles) {
         if (ControllingConsoles.isConsole(var1.getBlockState(var3))) {
            var1.removeBlock(var3, false);
         }
      }
      this.consoles.clear();
      CreateHook.dropLinks(var1, this.worldPosition);
      if (this.coreLife >= CORE_LIFE) {
         var1.addFreshEntity(new ItemEntity(var1, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5, new ItemStack(ModBlocks.TEMPORAL_CORE.get())));
      }
   }

   public void onChunkUnloaded() {
      super.onChunkUnloaded();
      if (this.level instanceof ServerLevel var1) {
         CreateHook.dropLinks(var1, this.worldPosition);
         TimeBubble.end(var1, this.worldPosition);
         this.dropCaps();
      }
   }

   // ---- saving and sync
   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   public CompoundTag getUpdateTag(Provider var1) {
      return this.saveWithoutMetadata(var1);
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putInt("Energy", this.energy.getEnergyStored());
      var1.putString("State", this.state.name());
      var1.putInt("StateTicks", this.stateTicks);
      var1.putBoolean("Spin", this.spinOn);
      var1.putBoolean("Engage", this.engageOn);
      var1.putBoolean("SafetyOff", this.safetyOff);
      var1.putInt("Mode", this.mode);
      var1.putFloat("Radius", this.radius);
      var1.putFloat("Strain", this.strain);
      var1.putInt("CoreLife", this.coreLife);
      var1.putLong("FailBubbleAt", this.failBubbleAt);
      var1.putLong("FailBubbleUntil", this.failBubbleUntil);
      var1.putBoolean("ConsolesTried", this.consolesTried);
      var1.putBoolean("Formed", this.formed);
      var1.putInt("ConsoleRev", this.consoleRev);
      var1.putBoolean("Powered", this.powered);
      var1.putBoolean("Tore", this.tore);
      if (this.consoleSide != null) {
         var1.putString("ConsoleSide", this.consoleSide.getName());
      }
      var1.putString("Note", this.note);
      ListTag var3 = new ListTag();
      for (Map.Entry<UUID, String> var5 : this.allow.entrySet()) {
         CompoundTag var6 = new CompoundTag();
         var6.putUUID("Id", var5.getKey());
         var6.putString("Name", var5.getValue());
         var3.add(var6);
      }
      var1.put("Allow", var3);
      long[] var7 = new long[this.consoles.size()];
      for (int var8 = 0; var8 < var7.length; var8++) {
         var7[var8] = this.consoles.get(var8).asLong();
      }
      var1.putLongArray("Consoles", var7);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.energy.set(var1.getInt("Energy"));
      try {
         this.state = State.valueOf(var1.getString("State"));
      } catch (IllegalArgumentException var9) {
         this.state = State.OFF;
      }
      this.stateTicks = var1.getInt("StateTicks");
      this.spinOn = var1.getBoolean("Spin");
      this.engageOn = var1.getBoolean("Engage");
      this.safetyOff = var1.getBoolean("SafetyOff");
      this.mode = Math.max(0, Math.min(2, var1.getInt("Mode")));
      this.radius = var1.contains("Radius") ? Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, var1.getFloat("Radius"))) : 64.0F;
      this.strain = var1.getFloat("Strain");
      this.coreLife = var1.getInt("CoreLife");
      this.failBubbleAt = var1.contains("FailBubbleAt") ? var1.getLong("FailBubbleAt") : Long.MIN_VALUE;
      this.failBubbleUntil = var1.contains("FailBubbleUntil") ? var1.getLong("FailBubbleUntil") : Long.MIN_VALUE;
      this.consolesTried = var1.getBoolean("ConsolesTried");
      this.formed = var1.getBoolean("Formed");
      this.consoleRev = var1.getInt("ConsoleRev");
      this.powered = var1.getBoolean("Powered");
      this.tore = var1.getBoolean("Tore");
      this.consoleSide = var1.contains("ConsoleSide") ? Direction.byName(var1.getString("ConsoleSide")) : null;
      this.note = var1.getString("Note");
      this.allow.clear();
      ListTag var5 = var1.getList("Allow", 10);
      for (int var6 = 0; var6 < var5.size(); var6++) {
         CompoundTag var7 = var5.getCompound(var6);
         if (var7.hasUUID("Id")) {
            this.allow.put(var7.getUUID("Id"), var7.getString("Name"));
         }
      }
      this.consoles.clear();
      for (long var8 : var1.getLongArray("Consoles")) {
         this.consoles.add(BlockPos.of(var8));
      }
   }
}
