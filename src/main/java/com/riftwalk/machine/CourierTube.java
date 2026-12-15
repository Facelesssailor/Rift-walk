package com.riftwalk.machine;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * 2.150: the Courier Bay's launch tube (docs/references/courier.md, section 3).
 *
 * A bay standing in the middle of a 7 x 7 platform forms into a vertical coil-gun tube. It has its own power and is
 * worked in order: POWER, pick a destination, LOAD (the outbox is slid into the breech as a canister and locked),
 * CHARGE (five collars, bottom to top), ARM (warning horn, the muzzle petals open), SEND. Arrivals are caught by the
 * same tube by itself. Every step needs the one before it and power; a switch thrown out of turn goes back off and
 * says why. It relieves itself: a charge held for thirty seconds bleeds off, ARM drops if the tear closes, and a send
 * that cannot go is a hangfire (nothing leaves, the canister comes back out). Only with the guarded OVERRIDE on will
 * it fire into a strained or closing tear, and then it misfires: the parcel scatters and the tube is wrecked until
 * it has cooled and been RESET.
 *
 * Everything the client draws is worked out from the stage and how long it has lasted, so the two cannot disagree.
 */
public final class CourierTube {
   public static final int HALF = 3, HEIGHT = 14;
   public static final int CAPACITY = 1000000, MAX_IN = 20000, CHARGE_COST = 50000, IDLE_COST = 10;
   public static final int T_LOAD = 100, T_CHARGE = 120, T_ARM = 60, T_DISARM = 30, T_DRAIN = 60, T_HOLD = 10, T_FLIGHT = 60, T_SAFE = 60, T_HANG = 200,
      T_UNLOAD = 100, T_OPEN = 50, T_FALL = 60, T_SEAT = 16, T_OUT = 80, T_MISFIRE = 60, T_BREAK = 40, T_COOL = 600, T_RESET = 100, RELIEF = 600;
   private static final TagKey<Block> FLOOR = BlockTags.create(RiftWalkMod.id("machine_floor"));

   public enum Stage {
      OFF, IDLE, LOADING, LOADED, CHARGING, CHARGED, ARMING, ARMED, HOLD, FLIGHT, SAFING, DISARMING, DRAINING, HANGWAIT, UNLOADING,
      CATCH_OPEN, CATCH_FALL, CATCH_SEAT, CATCH_OUT, MISFIRE, WRECK, RESETTING
   }

   private final class Store extends EnergyStorage {
      Store() {
         super(CAPACITY, MAX_IN, 0);
      }

      @Override
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = CourierTube.this.formed ? super.receiveEnergy(var1, var2) : 0;
         if (var3 > 0 && !var2) {
            CourierTube.this.bay.setChanged();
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

   private final RiftCourierBlockEntity bay;
   private final Store energy = new Store();
   boolean formed;
   Direction deskSide = Direction.SOUTH;
   Stage stage = Stage.OFF;
   long stageAt;
   private String autoWhy;        // AUTO, loaded and waiting: the reason it last gave (said once per reason)
   boolean powerOn, chargeOn, armOn, catchOn = true, overrideOn, loadWant, hang, autoOnce, forceRoute;
   @Nullable
   GlobalPos onceDest;
   float chargeFrom;
   final List<ItemStack> chamber = new ArrayList<>(), incoming = new ArrayList<>();
   Vec3 tear = Vec3.ZERO;
   private int deadTicks;
   long powerAt = Long.MIN_VALUE;
   boolean blocked;
   private long humAt = Long.MIN_VALUE;
   private int lastComparator = -1;
   private boolean broke;
   // client copies
   boolean hasOut, hasIn;
   int energyShown;

   CourierTube(RiftCourierBlockEntity var1) {
      this.bay = var1;
   }

   public EnergyStorage energy() {
      return this.energy;
   }

   public void receiveKinetic(int var1) {
      if (this.formed && var1 > 0) {
         this.energy.set(this.energy.getEnergyStored() + var1);
         this.bay.setChanged();
      }
   }

   public int comparator() {
      return Math.round(15.0F * this.energy.getEnergyStored() / (float)CAPACITY);
   }

   // ---- geometry (authored with the desk on the south side; turned to the side the desk stands on)
   public static BlockPos turn(int var0, int var1, int var2, Direction var3) {
      return switch (var3) {
         case WEST -> new BlockPos(-var2, var1, var0);
         case NORTH -> new BlockPos(-var0, var1, -var2);
         case EAST -> new BlockPos(var2, var1, -var0);
         default -> new BlockPos(var0, var1, var2);
      };
   }

   /** Every cell of the tube's body except the bay block itself, the two desk plinths last. */
   static List<BlockPos> cells(Direction var0) {
      List<BlockPos> var1 = new ArrayList<>();
      for (int var2 = 1; var2 < HEIGHT; var2++) {
         var1.add(turn(0, var2, 0, var0));                       // the barrel
      }
      for (int var3 = 0; var3 <= 4; var3++) {                     // breech, lock collar and sleeve
         for (int var4 = -1; var4 <= 1; var4++) {
            for (int var5 = -1; var5 <= 1; var5++) {
               if (var4 != 0 || var5 != 0) {
                  var1.add(turn(var4, var3, var5, var0));
               }
            }
         }
      }
      for (int var6 = 0; var6 <= 9; var6++) {
         var1.add(turn(0, var6, -2, var0));                      // the gantry
      }
      for (int var7 = 0; var7 <= 1; var7++) {
         for (int var8 : new int[]{-2, -1, 1, 2}) {
            var1.add(turn(var8, var7, -2, var0));                // accumulator drums
         }
      }
      for (int var9 : new int[]{-3, -2, 2, 3}) {
         var1.add(turn(var9, 0, 0, var0));                       // the loading rail and its cradles
      }
      var1.add(turn(-1, 0, 2, var0));
      var1.add(turn(1, 0, 2, var0));
      return var1;
   }

   private boolean floorWhole(ServerLevel var1) {
      BlockPos.MutableBlockPos var2 = new BlockPos.MutableBlockPos();
      BlockPos var3 = this.bay.getBlockPos();
      for (int var4 = -HALF; var4 <= HALF; var4++) {
         for (int var5 = -HALF; var5 <= HALF; var5++) {
            var2.set(var3.getX() + var4, var3.getY() - 1, var3.getZ() + var5);
            // (review B7) a hopper may take a frame's place, so the inbox can be emptied from below any part of the body
            if (!var1.getBlockState(var2).is(FLOOR) && !var1.getBlockState(var2).is(Blocks.HOPPER)) {
               return false;
            }
         }
      }
      return true;
   }

   /** Is the body's space free (or already ours)? A bay that cannot stand its tube says so once. */
   private boolean roomFor(ServerLevel var1) {
      BlockPos var2 = this.bay.getBlockPos();
      for (BlockPos var4 : cells(this.deskSide)) {
         BlockState var5 = var1.getBlockState(var2.offset(var4));
         // (review D1) a structure block here before this tube has formed belongs to another machine
         if (!var5.canBeReplaced() && !ControllingConsoles.isConsole(var5) && !ModBlocks.isPedestal(var5)) {
            return false;
         }
      }
      return true;
   }

   void checkStructure(ServerLevel var1) {
      BlockPos var2 = this.bay.getBlockPos();
      boolean var20 = this.floorWhole(var1);
      boolean var3 = var20 && (this.formed || this.roomFor(var1));
      if (var20 && !var3 != this.blocked) {
         // (review C8) the platform is whole but something stands where the tube's body goes: say so, once
         this.blocked = var20 && !var3;
         if (this.blocked) {
            this.say(var1, "ui.riftwalk.courier.blocked");
         }
         this.bay.syncNow();
      } else if (!var20) {
         this.blocked = false;
      }
      if (var3) {
         BlockState var4 = ModBlocks.RIFT_STRUCTURE.get().defaultBlockState();
         for (BlockPos var6 : cells(this.deskSide)) {
            BlockPos var7 = var2.offset(var6);
            BlockState var8 = var1.getBlockState(var7);
            if (!var8.is(ModBlocks.RIFT_STRUCTURE.get()) && (var8.canBeReplaced() || ModBlocks.isPedestal(var8))) {
               var1.setBlock(var7, var4, 3);
            }
         }
         // 2.157 (owner: "old collisions on machines"): the tube's body is not the same on every side (gantry, drums,
         // desk plinths). Cells it stood for a desk on another side were never taken away when the desk moved
         List<BlockPos> var12 = cells(this.deskSide);
         for (Direction var13 : Direction.Plane.HORIZONTAL) {
            if (var13 == this.deskSide) {
               continue;
            }
            for (BlockPos var15 : cells(var13)) {
               BlockPos var16 = var2.offset(var15);
               if (!var12.contains(var15) && var1.getBlockState(var16).equals(var4) && !ControllingConsoles.isConsole(var1.getBlockState(var16.above()))) {
                  var1.setBlock(var16, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
               }
            }
         }
      }
      if (var3 != this.formed) {
         this.formed = var3;
         for (int var9 = -HALF; var9 <= HALF; var9++) {
            for (int var10 = -HALF; var10 <= HALF; var10++) {
               var1.invalidateCapabilities(var2.offset(var9, -1, var10));
            }
         }
         BlockState var11 = var1.getBlockState(var2);
         if (var11.hasProperty(RiftCourierBlock.FORMED) && var11.getValue(RiftCourierBlock.FORMED) != var3) {
            var1.setBlock(var2, var11.setValue(RiftCourierBlock.FORMED, var3), 3);
         }
         this.dropBodyCaps(var1);
         if (var3) {
            var1.playSound(null, var2, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2.0F, 0.8F);
            this.say(var1, "ui.riftwalk.courier.formed");
            this.placeConsoles(var1);
         } else {
            this.clearConsoles(var1);
            this.removeStructure(var1);
            this.giveBack(var1);
            this.powerOn = this.chargeOn = this.armOn = this.loadWant = this.hang = this.autoOnce = this.forceRoute = false;
            this.onceDest = null;
            this.hushAll(var1);
            if (this.stage != Stage.WRECK) {
               // (review B5) a wreck stays a wreck: taking a frame out and putting it back skipped the cool-down and RESET
               this.stage = Stage.OFF;
               this.stageAt = var1.getGameTime();
            }
         }
         this.bay.syncNow();
      } else if (var3 && var1.getGameTime() % 40L == 23L) {
         this.tendConsoles(var1);
      }
   }

   void removeStructure(ServerLevel var1) {
      BlockPos var2 = this.bay.getBlockPos();
      for (BlockPos var6 : cells(this.deskSide)) {
         BlockPos var7 = var2.offset(var6);
         if (var1.getBlockState(var7).is(ModBlocks.RIFT_STRUCTURE.get())) {
            var1.setBlock(var7, Blocks.AIR.defaultBlockState(), 3);
         }
      }
   }

   private static final Map<ResourceKey<net.minecraft.world.level.Level>, java.util.Set<BlockPos>> LOADED = new java.util.concurrent.ConcurrentHashMap<>(),
      LOADED_CLIENT = new java.util.concurrent.ConcurrentHashMap<>();

   /** Called by the bay as it loads and as it goes: the bays loaded on this side, by dimension. */
   static void track(net.minecraft.world.level.Level var0, BlockPos var1, boolean var2) {
      java.util.Set<BlockPos> var3 = (var0.isClientSide ? LOADED_CLIENT : LOADED).computeIfAbsent(var0.dimension(), var0x -> java.util.concurrent.ConcurrentHashMap.newKeySet());
      if (var2) {
         var3.add(var1.immutable());
      } else {
         var3.remove(var1);
      }
   }

   public static void forgetAll() {
      LOADED.clear();
   }

   /** The formed bay whose body this block is part of. */
   @Nullable
   public static RiftCourierBlockEntity bayAt(net.minecraft.world.level.Level var0, BlockPos var1) {
      java.util.Set<BlockPos> var2 = (var0.isClientSide ? LOADED_CLIENT : LOADED).get(var0.dimension());
      if (var2 == null) {
         return null;
      }
      for (BlockPos var6 : var2) {
         int var3 = var1.getY() - var6.getY();
         if (var3 >= 0 && var3 < HEIGHT && Math.abs(var1.getX() - var6.getX()) <= HALF && Math.abs(var1.getZ() - var6.getZ()) <= HALF
            && var0.getBlockEntity(var6) instanceof RiftCourierBlockEntity var7 && var7.tube.formed && cells(var7.tube.deskSide).contains(var1.subtract(var6))) {
            return var7;
         }
      }
      return null;
   }

   /** Pipes and hoppers on the body hold the bay's item handler: they let go when the tube forms, unforms or goes. */
   private void dropBodyCaps(ServerLevel var1) {
      BlockPos var2 = this.bay.getBlockPos();
      for (BlockPos var4 : cells(this.deskSide)) {
         var1.invalidateCapabilities(var2.offset(var4));
      }
   }

   /** The formed bay whose platform this block is part of. */
   @Nullable
   public static RiftCourierBlockEntity overFloor(net.minecraft.world.level.Level var0, BlockPos var1) {
      for (int var2 = -HALF; var2 <= HALF; var2++) {
         for (int var3 = -HALF; var3 <= HALF; var3++) {
            BlockPos var4 = var1.offset(var2, 1, var3);
            if (var0.isLoaded(var4) && var0.getBlockState(var4).is(ModBlocks.RIFT_COURIER.get()) && var0.getBlockEntity(var4) instanceof RiftCourierBlockEntity var5 && var5.tube.formed) {
               return var5;
            }
         }
      }
      return null;
   }

   // ---- consoles: DISPATCH on the left plinth, TRAFFIC on the right, the operator looking at the tube between them
   private static final String[] DESIGNS = {"courier_dispatch", "courier_traffic"};

   /** Where console 0 (DISPATCH, left) and 1 (TRAFFIC, right) stand: on the two plinths of the desk. */
   BlockPos spot(int var1) {
      return this.bay.getBlockPos().offset(turn(var1 == 0 ? -1 : 1, 1, 2, this.deskSide));
   }

   private void placeConsoles(ServerLevel var1) {
      this.bay.dropOldConsole(var1);
      this.tendConsoles(var1);
   }

   /** (review B9) each console is looked after on its own: one blocked spot no longer takes the other down and up again. */
   private void tendConsoles(ServerLevel var1) {
      if (ControllingConsoles.block() == null) {
         return;
      }
      for (int var2 = 0; var2 < 2; var2++) {
         BlockPos var3 = this.spot(var2);
         BlockState var4 = var1.getBlockState(var3);
         if (!ControllingConsoles.isConsole(var4) && var4.canBeReplaced()) {
            ControllingConsoles.place(var1, var3, this.deskSide.getOpposite(), this.bay.getBlockPos(), DESIGNS[var2]);
         }
      }
   }

   void clearConsoles(ServerLevel var1) {
      boolean var2 = false;
      for (int var3 = 0; var3 < 2; var3++) {
         if (ControllingConsoles.isConsole(var1.getBlockState(this.spot(var3)))) {
            var1.removeBlock(this.spot(var3), false);
            var2 = true;
         }
      }
      if (var2) {
         CreateHook.dropLinks(var1, this.bay.getBlockPos());
      }
   }

   boolean isConsole(BlockPos var1) {
      return this.formed && (var1.equals(this.spot(0)) || var1.equals(this.spot(1)));
   }

   /** (review B3) Powered and paid for this tick: a store that has just run dry does not start anything. */
   private boolean live() {
      return this.powerOn && this.deadTicks == 0;
   }

   private void hushAll(ServerLevel var1) {
      for (SoundEvent var3 : new SoundEvent[]{ModSounds.COURIER_HUM.get(), ModSounds.COURIER_LOAD.get(), ModSounds.COURIER_UNLOAD.get(), ModSounds.COURIER_CHARGE.get(),
         ModSounds.COURIER_HORN.get(), ModSounds.COURIER_PETALS.get(), ModSounds.COURIER_FIRE.get(), ModSounds.COURIER_CATCH.get(), ModSounds.COURIER_MISFIRE.get(),
         ModSounds.COURIER_RESET.get(), ModSounds.COURIER_VENT.get()}) {
         this.hush(var1, var3);
      }
   }

   // ---- what it says and plays
   private void say(ServerLevel var1, String var2, Object... var3) {
      this.bay.tell(var1, null, Component.translatable(var2, var3));
   }

   private Vec3 at(double var1) {
      return Vec3.atBottomCenterOf(this.bay.getBlockPos()).add(0.0, var1, 0.0);
   }

   private void play(ServerLevel var1, SoundEvent var2, double var3, float var5, float var6) {
      Vec3 var7 = this.at(var3);
      var1.playSound(null, var7.x, var7.y, var7.z, var2, SoundSource.BLOCKS, var5, var6);
   }

   private void hush(ServerLevel var1, SoundEvent var2) {
      ClientboundStopSoundPacket var3 = new ClientboundStopSoundPacket(var2.getLocation(), SoundSource.BLOCKS);
      Vec3 var4 = this.at(1.0);
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 128.0 * 128.0) {
            var6.connection.send(var3);
         }
      }
   }

   private void refuse(ServerLevel var1, String var2) {
      this.say(var1, var2);
      this.play(var1, SoundEvents.DISPENSER_FAIL, 1.5, 1.0F, 0.8F);
      this.bay.syncNow();
   }

   /** A parcel for this bay is in the rift and there is room for it: a catch is due. */
   private boolean arrivalWaiting(ServerLevel var1) {
      if (!this.catchOn) {
         return false;
      }
      CourierNetwork.Parcel var2 = CourierNetwork.of(var1.getServer()).peekOne(this.bay.me(), var1.getServer().overworld().getGameTime());
      return var2 != null && (var2.scatter() || this.bay.fits(var2.items()));
   }

   private void enter(ServerLevel var1, Stage var2) {
      if (var2 != Stage.LOADED) {
         this.autoWhy = null;
      }
      this.stage = var2;
      this.stageAt = var1.getGameTime();
      this.bay.syncNow();
   }

   public long age(long var1) {
      return var1 - this.stageAt;
   }

   /** Collars lit, 0..5, at this age of the present stage. */
   public float charge(float var1) {
      return switch (this.stage) {
         case CHARGING -> Math.min(5.0F, 5.0F * var1 / T_CHARGE);
         case CHARGED, ARMING, ARMED, HOLD, DISARMING, MISFIRE -> 5.0F;
         case DRAINING -> Math.max(0.0F, this.chargeFrom - 5.0F * var1 / T_DRAIN);
         default -> 0.0F;
      };
   }

   // ---- the route
   @Nullable
   GlobalPos target() {
      return this.onceDest != null ? this.onceDest : this.bay.dest;
   }

   /** Why a parcel cannot go now (a translation key), or null if it can. */
   @Nullable
   String routeBlocker(ServerLevel var1) {
      if (this.forceRoute) {
         return null;
      }
      RiftSpireBlockEntity var2 = this.bay.spire();
      GlobalPos var3 = this.target();
      if (var2 == null) {
         return "ui.riftwalk.courier.no_spire";
      } else if (var3 == null || CourierNetwork.of(var1.getServer()).bay(var3) == null) {
         return "ui.riftwalk.courier.no_dest";
      } else if (var2.overloading()) {
         return "ui.riftwalk.courier.overload";
      } else if (var2.getState() != RiftSpireBlockEntity.State.OPEN) {
         return "ui.riftwalk.courier.not_open";
      } else if (var2.strainFraction() > 0.5F) {
         return "ui.riftwalk.courier.strained";
      }
      return null;
   }

   /** With OVERRIDE on, these are fired into anyway (and misfire). No Spire or no destination can never be forced. */
   private static boolean forcible(String var0) {
      return var0.equals("ui.riftwalk.courier.overload") || var0.equals("ui.riftwalk.courier.not_open") || var0.equals("ui.riftwalk.courier.strained");
   }

   public boolean busy() {
      return this.stage != Stage.OFF && this.stage != Stage.IDLE;
   }

   // ---- controls
   public void setPower(ServerLevel var1, boolean var2) {
      if (var2 == this.powerOn) {
         return;
      }
      if (var2) {
         if (!this.formed) {
            this.refuse(var1, this.blocked ? "ui.riftwalk.courier.blocked" : "ui.riftwalk.courier.unformed");
            return;
         } else if (this.energy.getEnergyStored() < IDLE_COST * 20) {
            this.refuse(var1, "ui.riftwalk.courier.no_power");
            return;
         }
         this.powerOn = true;
         this.deadTicks = 0;
         this.powerAt = var1.getGameTime();
         this.play(var1, SoundEvents.PISTON_EXTEND, 1.0, 1.2F, 0.6F);
         if (this.stage == Stage.OFF) {
            this.enter(var1, Stage.IDLE);
         }
      } else {
         this.shutDown();
         this.play(var1, SoundEvents.PISTON_CONTRACT, 1.0, 1.2F, 0.6F);
      }
      this.bay.syncNow();
   }

   /** The ordinary shut-down: everything goes back, in order, at its own pace. */
   private void shutDown() {
      this.powerOn = false;
      this.chargeOn = false;
      this.armOn = false;
      this.loadWant = false;
      this.endCycle();
   }

   private void endCycle() {
      this.autoOnce = false;
      this.forceRoute = false;
      this.onceDest = null;
   }

   public void pressStop(ServerLevel var1) {
      if (this.powerOn) {
         this.shutDown();
         this.play(var1, SoundEvents.STONE_BUTTON_CLICK_ON, 1.5, 1.0F, 0.6F);
         this.say(var1, "ui.riftwalk.courier.stopping");
         this.bay.syncNow();
      }
   }

   public void pressLoad(ServerLevel var1, boolean var2) {
      if (!this.live()) {
         this.refuse(var1, "ui.riftwalk.courier.no_power");
      } else if (this.stage == Stage.WRECK) {
         this.refuse(var1, "ui.riftwalk.courier.need_reset");
      } else if (this.stage != Stage.IDLE) {
         this.refuse(var1, this.stage.ordinal() >= Stage.CATCH_OPEN.ordinal() && this.stage.ordinal() <= Stage.CATCH_OUT.ordinal() ? "ui.riftwalk.courier.inbound_wait" : "ui.riftwalk.courier.busy");
      } else if (!this.bay.outboxHasItems()) {
         if (!var2) {
            this.refuse(var1, "ui.riftwalk.courier.empty");
         }
      } else {
         for (int var6 : RiftCourierBlockEntity.OUT) {
            ItemStack var7 = this.bay.items.get(var6);
            if (!var7.isEmpty()) {
               this.chamber.add(var7.copy());
               this.bay.items.set(var6, ItemStack.EMPTY);
            }
         }
         this.loadWant = true;
         this.play(var1, ModSounds.COURIER_LOAD.get(), 1.5, 2.0F, 1.0F);
         this.enter(var1, Stage.LOADING);
      }
   }

   public void setCharge(ServerLevel var1, boolean var2) {
      if (!var2) {
         if (this.chargeOn || this.armOn) {
            this.chargeOn = false;
            this.armOn = false;
            this.bay.syncNow();
         }
      } else if (!this.chargeOn) {
         if (!this.powerOn) {
            this.refuse(var1, "ui.riftwalk.courier.no_power");
         } else if (this.hang || this.stage == Stage.DRAINING || this.stage == Stage.DISARMING || this.stage == Stage.HANGWAIT) {
            this.refuse(var1, "ui.riftwalk.courier.making_safe");
         } else if (this.stage != Stage.LOADED) {
            this.refuse(var1, "ui.riftwalk.courier.load_first");
         } else if (this.energy.getEnergyStored() < CHARGE_COST + IDLE_COST * 200) {
            this.refuse(var1, "ui.riftwalk.courier.no_charge_power");
         } else {
            this.chargeOn = true;
            this.bay.syncNow();
         }
      }
   }

   public void setArm(ServerLevel var1, boolean var2) {
      if (!var2) {
         if (this.armOn) {
            this.armOn = false;
            this.bay.syncNow();
         }
      } else if (!this.armOn) {
         String var3 = this.routeBlocker(var1);
         if (!this.live()) {
            this.refuse(var1, "ui.riftwalk.courier.no_power");
         } else if (this.stage == Stage.DISARMING || this.stage == Stage.ARMING) {
            this.refuse(var1, "ui.riftwalk.courier.making_safe");
         } else if (this.stage != Stage.CHARGED) {
            this.refuse(var1, "ui.riftwalk.courier.charge_first");
         } else if (var3 != null && !(this.overrideOn && forcible(var3))) {
            this.refuse(var1, var3);
         } else {
            this.armOn = true;
            this.bay.syncNow();
         }
      }
   }

   public void pressSend(ServerLevel var1) {
      if (this.stage != Stage.ARMED || !this.live()) {
         this.refuse(var1, !this.live() ? "ui.riftwalk.courier.no_power" : "ui.riftwalk.courier.arm_first");
      } else {
         this.hold(var1);
      }
   }

   /** The half second before the shot. (review C1) The launch sound has that half second built in, so it starts here. */
   private void hold(ServerLevel var1) {
      this.play(var1, ModSounds.COURIER_FIRE.get(), 12.0, 8.0F, 1.0F);
      this.enter(var1, Stage.HOLD);
   }

   public void setCatch(ServerLevel var1, boolean var2) {
      if (var2 != this.catchOn) {
         this.catchOn = var2;
         this.bay.syncNow();
      }
   }

   public void setOverride(ServerLevel var1, boolean var2) {
      if (var2 != this.overrideOn) {
         this.overrideOn = var2;
         this.play(var1, SoundEvents.IRON_TRAPDOOR_CLOSE, 3.6, 1.2F, var2 ? 0.7F : 1.1F);
         this.say(var1, var2 ? "ui.riftwalk.courier.override_on" : "ui.riftwalk.courier.override_off");
         this.bay.syncNow();
      }
   }

   public void pressReset(ServerLevel var1) {
      if (this.stage != Stage.WRECK) {
         return;
      }
      if (this.age(var1.getGameTime()) < T_COOL) {
         this.refuse(var1, "ui.riftwalk.courier.cooling");
      } else if (!this.powerOn || this.energy.getEnergyStored() < IDLE_COST * 20) {
         this.refuse(var1, "ui.riftwalk.courier.no_power");
      } else {
         this.play(var1, ModSounds.COURIER_RESET.get(), 6.0, 2.5F, 1.0F);
         this.enter(var1, Stage.RESETTING);
      }
   }

   /** One whole send by itself (the screen's SEND, a redstone pulse, a REQUEST from another bay, the test hook). */
   public String runOnce(ServerLevel var1, @Nullable GlobalPos var2, boolean var3) {
      if (!this.formed) {
         return "ui.riftwalk.courier.unformed";
      } else if (!this.powerOn) {
         if (!var3) {
            return "ui.riftwalk.courier.no_power";
         }
         this.energy.set(Math.max(this.energy.getEnergyStored(), CHARGE_COST * 2));
         this.powerOn = true;
         this.stage = Stage.IDLE;
         this.stageAt = var1.getGameTime();
      }
      if (this.stage != Stage.IDLE || this.autoOnce) {
         // (review B11) one send at a time: a second call inside the same second overwrote the first's destination
         return this.stage == Stage.WRECK ? "ui.riftwalk.courier.need_reset" : "ui.riftwalk.courier.busy";
      } else if (!this.bay.outboxHasItems()) {
         return "ui.riftwalk.courier.empty";
      }
      this.onceDest = var2;
      this.forceRoute = var3;
      String var4 = this.routeBlocker(var1);
      if (var4 != null) {
         this.endCycle();
         return var4;
      } else if (this.energy.getEnergyStored() < CHARGE_COST + IDLE_COST * 200) {
         this.endCycle();
         return "ui.riftwalk.courier.no_charge_power";
      }
      this.autoOnce = true;
      return null;
   }

   // ---- the tick
   void tick(ServerLevel var1, long var2) {
      if (var2 % 20L == 3L || var2 % 40L == 23L) {
         this.checkStructure(var1);
      }
      if (!this.formed) {
         return;
      }
      long var4 = this.age(var2);
      // power: an empty store for five seconds shuts it down, in order, and says so
      if (this.powerOn) {
         if (this.energy.pay(IDLE_COST)) {
            this.deadTicks = 0;
         } else if (++this.deadTicks >= 100) {
            this.shutDown();
            this.say(var1, "ui.riftwalk.courier.no_power");
            this.bay.syncNow();
         }
      }
      boolean var6 = this.powerOn && this.stage != Stage.OFF && this.stage != Stage.WRECK;
      if (var6 && (this.humAt == Long.MIN_VALUE || var2 - this.humAt >= 78L || var2 < this.humAt)) {
         this.humAt = var2;
         this.play(var1, ModSounds.COURIER_HUM.get(), 2.0, 1.0F, 1.0F);
      } else if (!var6 && this.humAt != Long.MIN_VALUE) {
         this.humAt = Long.MIN_VALUE;
         this.hush(var1, ModSounds.COURIER_HUM.get());
      }
      boolean var7 = (this.bay.auto || this.autoOnce) && !this.hang && this.powerOn;
      switch (this.stage) {
         case OFF:
            if (this.powerOn) {
               this.enter(var1, Stage.IDLE);
            }
            break;
         case IDLE:
            if (!this.powerOn) {
               this.enter(var1, Stage.OFF);
            } else if (var2 % 5L == 0L && this.tryCatch(var1)) {
               // an arrival is on its way down
            } else if (var7 && var4 >= 20L && var2 % 10L == 0L && this.bay.outboxHasItems()) {
               if (this.routeBlocker(var1) == null && this.energy.getEnergyStored() >= CHARGE_COST) {
                  this.pressLoad(var1, true);
               } else if (this.autoOnce) {
                  this.endCycle();
               } else if (!this.arrivalWaiting(var1)) {
                  // 2.156 (owner: "auto fire needs to auto load"): AUTO loads the canister by itself whether or not it
                  // can fire yet. It then waits loaded, says what it is waiting for, and goes on as soon as that clears
                  this.pressLoad(var1, true);
               }
            } else if (this.autoOnce && !this.bay.outboxHasItems()) {
               this.endCycle();
            }
            break;
         case LOADING:
            if (var4 >= T_LOAD) {
               this.enter(var1, Stage.LOADED);
            }
            break;
         case LOADED:
            if (this.hang) {
               this.enter(var1, Stage.HANGWAIT);
            } else if (!this.loadWant || !this.powerOn) {
               this.play(var1, ModSounds.COURIER_UNLOAD.get(), 1.5, 1.6F, 1.0F);
               this.enter(var1, Stage.UNLOADING);
            } else if (!var7 && !this.chargeOn && var4 >= RELIEF * 2L) {
               // (review B10) loaded and left for a minute: it unloads itself, so arrivals are not held up for ever
               this.loadWant = false;
               this.say(var1, "ui.riftwalk.courier.unloaded");
            } else if (this.chargeOn) {
               this.play(var1, ModSounds.COURIER_CHARGE.get(), 6.0, 2.5F, 1.0F);
               this.enter(var1, Stage.CHARGING);
            } else if (var7 && var4 >= 10L && var2 % 10L == 0L) {
               String var9 = this.routeBlocker(var1);
               if (var9 == null && this.energy.getEnergyStored() < CHARGE_COST + IDLE_COST * 200) {
                  var9 = "ui.riftwalk.courier.no_charge_power";
               }
               if (var9 == null) {
                  this.autoWhy = null;
                  this.chargeOn = true;
                  this.bay.syncNow();
               } else if (this.autoOnce) {
                  this.loadWant = false;
                  this.endCycle();
                  this.say(var1, var9);
               } else if (this.arrivalWaiting(var1)) {
                  // something is coming in: AUTO puts its load back so the tube can catch, and loads again afterwards
                  this.autoWhy = null;
                  this.loadWant = false;
               } else if (!var9.equals(this.autoWhy)) {
                  // AUTO waits, loaded, and says why once (and again if the reason changes). No charge is spent waiting
                  this.autoWhy = var9;
                  this.say(var1, var9);
                  this.bay.syncNow();
               }
            }
            break;
         case CHARGING:
            if (!this.chargeOn || !this.powerOn) {
               this.chargeFrom = this.charge(var4);
               this.hush(var1, ModSounds.COURIER_CHARGE.get());
               this.play(var1, ModSounds.COURIER_VENT.get(), 4.0, 1.5F, 1.0F);
               this.enter(var1, Stage.DRAINING);
            } else if (!this.energy.pay(CHARGE_COST / T_CHARGE)) {
               this.chargeOn = false;
               this.armOn = false;
               this.say(var1, "ui.riftwalk.courier.no_charge_power");
            } else if (var4 >= T_CHARGE) {
               this.enter(var1, Stage.CHARGED);
            }
            break;
         case CHARGED:
            if (!this.chargeOn || !this.powerOn) {
               this.chargeFrom = 5.0F;
               this.play(var1, ModSounds.COURIER_VENT.get(), 4.0, 1.5F, 1.0F);
               this.enter(var1, Stage.DRAINING);
            } else if (this.armOn) {
               this.play(var1, ModSounds.COURIER_HORN.get(), 9.0, 4.0F, 1.0F);
               this.enter(var1, Stage.ARMING);
            } else if (var7 && var4 >= 10L) {
               String var8 = this.routeBlocker(var1);
               if (var8 == null) {
                  this.armOn = true;
                  this.bay.syncNow();
               } else {
                  this.chargeOn = false;
                  this.loadWant = false;
                  this.endCycle();
                  this.say(var1, var8);
               }
            } else if (var4 >= RELIEF) {
               // self-relieving: a charge nobody uses bleeds off
               this.chargeOn = false;
               this.say(var1, "ui.riftwalk.courier.relief");
            }
            break;
         case ARMING:
            if (var4 == 30L) {
               this.play(var1, ModSounds.COURIER_PETALS.get(), 12.0, 2.0F, 1.0F);
            }
            if (var4 >= T_ARM) {
               this.enter(var1, Stage.ARMED);
            }
            break;
         case ARMED:
            if (!this.armOn || !this.chargeOn || !this.powerOn) {
               this.armOn = false;
               this.disarm(var1);
            } else if (var2 % 10L == 0L && this.lostRoute(var1)) {
               this.armOn = false;
               String var12 = this.routeBlocker(var1);
               if (var12 != null) {
                  this.say(var1, var12);
               }
               this.disarm(var1);
            } else if (var7 && var4 >= 10L) {
               this.hold(var1);
            } else if (var4 >= RELIEF) {
               this.armOn = false;
               this.chargeOn = false;
               this.say(var1, "ui.riftwalk.courier.relief");
               this.disarm(var1);
            }
            break;
         case HOLD:
            if (!this.powerOn || !this.armOn || !this.chargeOn) {
               // (review B1) STOP, a switch thrown back or a dead store inside the half second: no shot
               this.armOn = false;
               this.hush(var1, ModSounds.COURIER_FIRE.get());
               this.disarm(var1);
            } else if (var4 >= T_HOLD) {
               String var9 = this.routeBlocker(var1);
               if (var9 == null && this.target() == null) {
                  var9 = "ui.riftwalk.courier.no_dest";            // (review A5) never fire at nowhere, forced route or not
               }
               if (var9 == null) {
                  this.fire(var1);
               } else if (this.overrideOn && forcible(var9)) {
                  this.hush(var1, ModSounds.COURIER_FIRE.get());
                  this.play(var1, ModSounds.COURIER_MISFIRE.get(), 8.0, 5.0F, 1.0F);
                  this.broke = false;
                  this.enter(var1, Stage.MISFIRE);
               } else {
                  this.hush(var1, ModSounds.COURIER_FIRE.get());
                  // hangfire: nothing leaves. Make safe, wait, bring the canister back out
                  this.hang = true;
                  this.armOn = false;
                  this.chargeOn = false;
                  this.endCycle();
                  this.play(var1, ModSounds.COURIER_BUZZER.get(), 2.0, 2.5F, 1.0F);
                  this.say(var1, "ui.riftwalk.courier.hangfire");
                  this.disarm(var1);
               }
            }
            break;
         case FLIGHT:
            if (var4 >= T_FLIGHT) {
               this.play(var1, ModSounds.COURIER_PETALS.get(), 12.0, 2.0F, 0.9F);
               this.play(var1, ModSounds.COURIER_VENT.get(), 2.0, 1.5F, 1.0F);
               this.enter(var1, Stage.SAFING);
            }
            break;
         case SAFING:
            if (var4 >= T_SAFE) {
               this.enter(var1, Stage.IDLE);
            }
            break;
         case DISARMING:
            if (var4 >= T_DISARM) {
               this.enter(var1, Stage.CHARGED);
            }
            break;
         case DRAINING:
            if (var4 >= (long)Math.ceil(T_DRAIN * this.chargeFrom / 5.0F)) {
               this.enter(var1, Stage.LOADED);
            }
            break;
         case HANGWAIT:
            if (var4 % 20L == 0L) {
               this.play(var1, SoundEvents.NOTE_BLOCK_HAT.value(), 2.0, 1.0F, 0.7F);
            }
            if (var4 >= T_HANG) {
               this.hang = false;
               this.loadWant = false;
               this.enter(var1, Stage.LOADED);
            }
            break;
         case UNLOADING:
            if (var4 >= T_UNLOAD) {
               this.giveBack(var1);
               this.enter(var1, Stage.IDLE);
            }
            break;
         case CATCH_OPEN:
            if (var4 == 20L) {
               this.play(var1, ModSounds.COURIER_PETALS.get(), 12.0, 2.0F, 1.1F);
            }
            if (var4 >= T_OPEN) {
               this.enter(var1, Stage.CATCH_FALL);
            }
            break;
         case CATCH_FALL:
            if (var4 == 8L) {
               // (review C2) started here its thud lands on the seat, three seconds in
               this.play(var1, ModSounds.COURIER_CATCH.get(), 8.0, 4.0F, 1.0F);
            }
            if (var4 >= T_FALL) {
               Vec3 var10 = this.at(1.2);
               var1.sendParticles(ParticleTypes.CLOUD, var10.x, var10.y, var10.z, 14, 0.9, 0.2, 0.9, 0.02);
               this.enter(var1, Stage.CATCH_SEAT);
            }
            break;
         case CATCH_SEAT:
            if (var4 >= T_SEAT) {
               this.play(var1, ModSounds.COURIER_PETALS.get(), 12.0, 2.0F, 0.9F);
               this.enter(var1, Stage.CATCH_OUT);
            }
            break;
         case CATCH_OUT:
            if (var4 >= T_OUT) {
               this.bay.shelve(var1, this.incoming);
               this.incoming.clear();
               this.play(var1, ModSounds.COURIER_CHIME.get(), 1.5, 2.0F, 1.0F);
               this.say(var1, "ui.riftwalk.courier.arrived");
               this.enter(var1, Stage.IDLE);
            }
            break;
         case MISFIRE:
            if (!this.broke && var4 < T_BREAK && (!this.overrideOn || !this.powerOn)) {
               // (review B6) the two seconds of warning are the chance to stop it: shut the OVERRIDE guard or press STOP
               this.hush(var1, ModSounds.COURIER_MISFIRE.get());
               this.play(var1, ModSounds.COURIER_BUZZER.get(), 2.0, 2.5F, 1.0F);
               this.hang = true;
               this.armOn = false;
               this.chargeOn = false;
               this.endCycle();
               this.say(var1, "ui.riftwalk.courier.hangfire");
               this.disarm(var1);
               break;
            }
            if (var4 >= T_BREAK && !this.broke) {
               this.broke = true;
               this.burst(var1);
            }
            if (var4 >= T_MISFIRE) {
               this.shutDown();
               this.hang = false;
               this.say(var1, "ui.riftwalk.courier.misfire");
               this.enter(var1, Stage.WRECK);
            }
            break;
         case WRECK:
            if (var4 < T_COOL && var4 % 30L == 0L) {
               Vec3 var11 = this.at(9.0);
               var1.sendParticles(ParticleTypes.SMOKE, var11.x, var11.y, var11.z + 1.3, 6, 0.2, 0.4, 0.2, 0.01);
               this.play(var1, SoundEvents.LAVA_EXTINGUISH, 9.0, 0.3F, 1.8F);
            }
            break;
         case RESETTING:
            if (var4 >= T_RESET) {
               this.enter(var1, this.powerOn ? Stage.IDLE : Stage.OFF);
            }
      }
      if (var2 % 20L == 9L) {
         this.tellComparators(var1);
      }
      if (var2 % 10L == 4L) {
         this.syncConsoles(var1);
      }
   }

   private void disarm(ServerLevel var1) {
      this.play(var1, ModSounds.COURIER_PETALS.get(), 12.0, 2.0F, 0.9F);
      this.enter(var1, Stage.DISARMING);
   }

   /** Armed, and the way has gone (the tear shut, the Spire is straining): ARM drops by itself, unless OVERRIDE holds it. */
   private boolean lostRoute(ServerLevel var1) {
      String var2 = this.routeBlocker(var1);
      return var2 != null && !(this.overrideOn && forcible(var2));
   }

   private Vec3 tearPoint() {
      RiftSpireBlockEntity var1 = this.bay.spire();
      if (var1 == null) {
         return this.at(HEIGHT + 60.0);
      }
      return Vec3.atBottomCenterOf(var1.getBlockPos()).add(0.0, var1.riftHeight(), 0.0);
   }

   private void fire(ServerLevel var1) {
      GlobalPos var2 = this.target();
      this.tear = this.tearPoint();
      int var3 = this.bay.launch(var1, new ArrayList<>(this.chamber), var2, false);
      this.chamber.clear();
      this.chargeOn = false;
      this.armOn = false;
      this.loadWant = false;
      this.endCycle();
      Vec3 var4 = this.at(12.4);
      var1.sendParticles(ParticleTypes.CLOUD, var4.x, var4.y, var4.z, 20, 0.5, 0.1, 0.5, 0.04);
      CourierNetwork.Bay var5 = var2 != null ? CourierNetwork.of(var1.getServer()).bay(var2) : null;
      this.say(var1, "ui.riftwalk.courier.sent", var5 != null ? var5.name() : "?", Integer.toString((var3 + T_OPEN + T_FALL + T_SEAT + T_OUT + 19) / 20));
      this.enter(var1, Stage.FLIGHT);
   }

   /** The misfire's break: the parcel scatters round the far tower or, one time in four, bursts short over this bay. */
   private void burst(ServerLevel var1) {
      GlobalPos var2 = this.target();
      this.tear = this.tearPoint();
      if (var1.random.nextInt(4) == 0 || var2 == null || CourierNetwork.of(var1.getServer()).bay(var2) == null) {      // (review A3) never addressed to a bay that is gone
         Vec3 var3 = this.at(26.0);
         for (ItemStack var5 : this.chamber) {
            double var6 = var1.random.nextDouble() * Math.PI * 2.0, var8 = 2.0 + var1.random.nextDouble() * 8.0;
            ItemEntity var10 = new ItemEntity(var1, var3.x + Math.cos(var6) * var8, var3.y + var1.random.nextDouble() * 6.0, var3.z + Math.sin(var6) * var8, var5.copy());
            var10.setDefaultPickUpDelay();
            var1.addFreshEntity(var10);
         }
         var1.playSound(null, var3.x, var3.y, var3.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 4.0F, 0.6F);
         var1.sendParticles(ParticleTypes.FIREWORK, var3.x, var3.y, var3.z, 60, 1.0, 1.0, 1.0, 0.25);
      } else {
         this.bay.launch(var1, new ArrayList<>(this.chamber), var2, true);
      }
      this.chamber.clear();
      Vec3 var11 = this.at(9.0);
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var11.x, var11.y, var11.z + 1.3, 40, 0.3, 2.0, 0.3, 0.3);
      var1.sendParticles(ParticleTypes.LARGE_SMOKE, var11.x, var11.y + 3.5, var11.z, 20, 0.4, 0.3, 0.4, 0.02);
   }

   /** A parcel is due and the tube is free: take one and bring it down. */
   private boolean tryCatch(ServerLevel var1) {
      if (!this.catchOn || this.autoOnce) {
         return false;
      }
      CourierNetwork var2 = CourierNetwork.of(var1.getServer());
      long var7 = var1.getServer().overworld().getGameTime();
      CourierNetwork.Parcel var8 = var2.peekOne(this.bay.me(), var7);
      if (var8 == null || !var8.scatter() && !this.bay.fits(var8.items())) {
         // (review A2) no room in the inbox: the parcel waits in the rift; it used to be caught and thrown on the floor
         return false;
      }
      CourierNetwork.Parcel var3 = var2.takeOne(this.bay.me(), var7);
      if (var3 == null) {
         return false;
      }
      if (var3.scatter()) {
         this.bay.land(var1, var3, this.bay.beamFoot(this.bay.nearSpire()));
         return false;
      }
      this.incoming.clear();
      for (ItemStack var5 : var3.items()) {
         this.incoming.add(var5.copy());
      }
      this.tear = this.tearPoint();
      this.play(var1, ModSounds.COURIER_BELL.get(), 9.0, 3.0F, 1.0F);
      this.enter(var1, Stage.CATCH_OPEN);
      return true;
   }

   /** Whatever is in the chamber goes back to the outbox, an arrival into the inbox; what does not fit is dropped. */
   void giveBack(ServerLevel var1) {
      for (ItemStack var3 : this.chamber) {
         // (review A1) merged into the outbox like any stack; the outbox takes nothing new while a canister is in the
         // breech, so there is always room. Anything that still does not fit is put down beside the OUT cradle
         ItemStack var4 = var3.copy();
         for (int var5 : RiftCourierBlockEntity.OUT) {
            ItemStack var6 = this.bay.items.get(var5);
            if (var4.isEmpty()) {
               break;
            } else if (var6.isEmpty()) {
               this.bay.items.set(var5, var4);
               var4 = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(var6, var4) && var6.getCount() < var6.getMaxStackSize()) {
               int var7 = Math.min(var4.getCount(), var6.getMaxStackSize() - var6.getCount());
               var6.grow(var7);
               var4.shrink(var7);
            }
         }
         if (!var4.isEmpty()) {
            BlockPos var8 = this.bay.getBlockPos().offset(turn(-3, 1, 1, this.deskSide));
            net.minecraft.world.Containers.dropItemStack(var1, var8.getX() + 0.5, var8.getY() + 0.2, var8.getZ() + 0.5, var4);
         }
      }
      this.chamber.clear();
      if (!this.incoming.isEmpty()) {
         this.bay.shelve(var1, this.incoming);
         this.incoming.clear();
      }
      this.bay.setChanged();
   }

   /** The bay is being broken: nothing held inside is lost. */
   void spill(ServerLevel var1) {
      BlockPos var2 = this.bay.getBlockPos();
      for (ItemStack var4 : this.chamber) {
         net.minecraft.world.Containers.dropItemStack(var1, var2.getX() + 0.5, var2.getY() + 0.5, var2.getZ() + 0.5, var4);
      }
      for (ItemStack var6 : this.incoming) {
         net.minecraft.world.Containers.dropItemStack(var1, var2.getX() + 0.5, var2.getY() + 0.5, var2.getZ() + 0.5, var6);
      }
      this.chamber.clear();
      this.incoming.clear();
      this.clearConsoles(var1);
      this.hushAll(var1);
      if (this.formed) {
         this.removeStructure(var1);
         this.dropBodyCaps(var1);
         for (int var8 = -HALF; var8 <= HALF; var8++) {
            for (int var9 = -HALF; var9 <= HALF; var9++) {
               var1.invalidateCapabilities(var2.offset(var8, -1, var9));
            }
         }
      }
   }

   private void tellComparators(ServerLevel var1) {
      int var2 = this.comparator();
      if (var2 != this.lastComparator) {
         this.lastComparator = var2;
         for (int var3 = -HALF; var3 <= HALF; var3++) {
            for (int var4 = -HALF; var4 <= HALF; var4++) {
               BlockPos var5 = this.bay.getBlockPos().offset(var3, -1, var4);
               BlockState var6 = var1.getBlockState(var5);
               if (var6.is(ModBlocks.RIFT_POWER_PORT.get())) {
                  var1.updateNeighbourForOutputSignal(var5, var6.getBlock());
               }
            }
         }
         this.bay.syncNow();
      }
   }

   // ---- link host
   public int output(ServerLevel var1, LinkHost.Channel var2) {
      long var3 = this.age(var1.getGameTime());
      if (var2 == RiftChannels.COURIER_ON) {
         return this.powerOn ? 15 : 0;
      } else if (var2 == RiftChannels.COURIER_ROUTE || var2 == RiftChannels.READY) {
         return this.powerOn && this.routeBlocker(var1) == null ? 15 : 0;
      } else if (var2 == RiftChannels.COURIER_LOADED) {
         return this.stage.ordinal() >= Stage.LOADED.ordinal() && this.stage.ordinal() <= Stage.HOLD.ordinal() || this.stage.ordinal() >= Stage.DISARMING.ordinal() && this.stage.ordinal() <= Stage.HANGWAIT.ordinal() ? 15 : 0;
      } else if (var2 == RiftChannels.COURIER_LEVEL) {
         return Math.round(this.charge(var3) * 3.0F);
      } else if (var2 == RiftChannels.COURIER_ARMED) {
         return this.stage == Stage.ARMED || this.stage == Stage.HOLD ? 15 : 0;
      } else if (var2 == RiftChannels.COURIER_INBOUND) {
         boolean var5 = this.stage.ordinal() >= Stage.CATCH_OPEN.ordinal() && this.stage.ordinal() <= Stage.CATCH_OUT.ordinal();
         long var6 = CourierNetwork.of(var1.getServer()).nextFor(this.bay.me(), var1.getServer().overworld().getGameTime());
         return var5 || var6 >= 0L && var6 <= 60L ? 15 : 0;
      } else if (var2 == RiftChannels.FAULT) {
         return this.hang || this.stage == Stage.MISFIRE || this.stage == Stage.WRECK ? 15 : 0;
      } else if (var2 == RiftChannels.ENERGY) {
         return this.comparator();
      }
      return -1;
   }

   public boolean input(ServerLevel var1, LinkHost.Channel var2, int var3, int var4) {
      boolean var5 = var3 == 0 && var4 > 0;
      if (var2 == RiftChannels.COURIER_POWER) {
         this.setPower(var1, var4 > 0);
      } else if (var2 == RiftChannels.COURIER_LOAD) {
         if (var5) {
            this.pressLoad(var1, false);
         }
      } else if (var2 == RiftChannels.COURIER_CHARGE) {
         this.setCharge(var1, var4 > 0);
      } else if (var2 == RiftChannels.COURIER_ARM) {
         this.setArm(var1, var4 > 0);
      } else if (var2 == RiftChannels.COURIER) {
         if (var5) {
            this.pressSend(var1);
         }
      } else if (var2 == RiftChannels.COURIER_CATCH) {
         this.setCatch(var1, var4 > 0);
      } else if (var2 == RiftChannels.COURIER_OVERRIDE) {
         this.setOverride(var1, var4 > 0);
      } else if (var2 == RiftChannels.COURIER_RESET) {
         if (var5) {
            this.pressReset(var1);
         }
      } else if (var2 == RiftChannels.ESTOP) {
         if (var5) {
            this.pressStop(var1);
         }
      } else {
         return false;
      }
      return true;
   }

   public int switchAt(LinkHost.Channel var1) {
      if (var1 == RiftChannels.COURIER_POWER) {
         return this.powerOn ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_CHARGE) {
         return this.chargeOn ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_ARM) {
         return this.armOn ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_CATCH) {
         return this.catchOn ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_OVERRIDE) {
         return this.overrideOn ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_AUTO) {
         return this.bay.auto ? 15 : 0;
      }
      return -1;
   }

   /** A few words for the console and the screen: what the tube is doing, or what is missing. */
   public String readout(ServerLevel var1) {
      switch (this.stage) {
         case OFF:
            return this.formed ? "POWER OFF" : (this.blocked ? "BODY BLOCKED" : "NO PLATFORM");
         case LOADING:
            return "LOADING";
         case LOADED:
            return "LOADED";
         case CHARGING:
            return "CHARGING";
         case CHARGED:
            return "CHARGED";
         case ARMING:
            return "ARMING";
         case ARMED:
            return "ARMED";
         case HOLD:
            return "FIRING";
         case FLIGHT:
            return "PARCEL AWAY";
         case SAFING:
         case DISARMING:
         case DRAINING:
            return "MAKING SAFE";
         case HANGWAIT:
            return "HANGFIRE WAIT";
         case UNLOADING:
            return "UNLOADING";
         case CATCH_OPEN:
         case CATCH_FALL:
         case CATCH_SEAT:
         case CATCH_OUT:
            return "CATCHING";
         case MISFIRE:
            return "MISFIRE";
         case WRECK:
            return this.age(var1.getGameTime()) < T_COOL ? "COOLING " + (T_COOL - this.age(var1.getGameTime()) + 19L) / 20L + "s" : "PRESS RESET";
         case RESETTING:
            return "RESETTING";
         default:
            String var2 = this.routeBlocker(var1);
            if (var2 == null) {
               return this.bay.outboxHasItems() ? "READY TO LOAD" : "OUTBOX EMPTY";
            }
            return switch (var2) {
               case "ui.riftwalk.courier.no_spire" -> "NO SPIRE";
               case "ui.riftwalk.courier.overload" -> "SPIRE OVERLOAD";
               case "ui.riftwalk.courier.not_open" -> "TEAR CLOSED";
               case "ui.riftwalk.courier.strained" -> "SPIRE STRAINED";
               default -> "NO TARGET";
            };
      }
   }

   private void syncConsoles(ServerLevel var1) {
      CourierNetwork.Bay var2 = this.bay.dest != null ? CourierNetwork.of(var1.getServer()).bay(this.bay.dest) : null;
      String var3 = this.readout(var1);
      ConsoleSync.sync(var1, this.spot(0), this.bay.getBlockPos(), "courier_dispatch",
         Map.of("power", this.powerOn ? 15 : 0, "charge", this.chargeOn ? 15 : 0, "arm", this.armOn ? 15 : 0),
         var3, ConsoleSync.pct("POWER", this.comparator()), "CHARGE " + Math.round(this.charge(this.age(var1.getGameTime()))) + "/5");
      ConsoleSync.sync(var1, this.spot(1), this.bay.getBlockPos(), "courier_traffic",
         Map.of("auto", this.bay.auto ? 15 : 0, "catch", this.catchOn ? 15 : 0, "override", this.overrideOn ? 15 : 0),
         "TO " + (var2 != null ? var2.name() : "(none)"), var3, this.overrideOn ? "OVERRIDE ON" : "");
      com.riftwalk.compat.MachineLines.put(var1, this.bay.getBlockPos(), "COURIER BAY", var3, "TO " + (var2 != null ? var2.name() : "(none)"), ConsoleSync.pct("POWER", this.comparator()),
         "CHARGE " + Math.round(this.charge(this.age(var1.getGameTime()))) + "/5");
   }

   // ---- saving and sync
   void save(CompoundTag var1, Provider var2) {
      CompoundTag var3 = new CompoundTag();
      var3.putBoolean("Formed", this.formed);
      var3.putInt("Desk", this.deskSide.get2DDataValue());
      var3.putString("Stage", this.stage.name());
      var3.putLong("StageAt", this.stageAt);
      var3.putInt("Energy", this.energy.getEnergyStored());
      var3.putBoolean("PowerOn", this.powerOn);
      var3.putBoolean("ChargeOn", this.chargeOn);
      var3.putBoolean("ArmOn", this.armOn);
      var3.putBoolean("CatchOn", this.catchOn);
      var3.putBoolean("OverrideOn", this.overrideOn);
      var3.putBoolean("LoadWant", this.loadWant);
      var3.putBoolean("Hang", this.hang);
      var3.putBoolean("AutoOnce", this.autoOnce);
      var3.putBoolean("Broke", this.broke);
      var3.putFloat("ChargeFrom", this.chargeFrom);
      var3.putDouble("TearX", this.tear.x);
      var3.putDouble("TearY", this.tear.y);
      var3.putDouble("TearZ", this.tear.z);
      if (this.onceDest != null) {
         var3.putString("OnceDim", this.onceDest.dimension().location().toString());
         var3.putLong("OncePos", this.onceDest.pos().asLong());
      }
      var3.put("Chamber", stacks(this.chamber, var2));
      var3.put("Incoming", stacks(this.incoming, var2));
      var3.putLong("PowerAt", this.powerAt);
      var1.put("Tube", var3);
   }

   void load(CompoundTag var1, Provider var2) {
      CompoundTag var3 = var1.getCompound("Tube");
      this.formed = var3.getBoolean("Formed");
      this.deskSide = Direction.from2DDataValue(var3.getInt("Desk"));
      try {
         this.stage = Stage.valueOf(var3.getString("Stage"));
      } catch (IllegalArgumentException var9) {
         this.stage = Stage.OFF;
      }
      this.stageAt = var3.getLong("StageAt");
      this.energy.set(var3.getInt("Energy"));
      this.powerOn = var3.getBoolean("PowerOn");
      this.chargeOn = var3.getBoolean("ChargeOn");
      this.armOn = var3.getBoolean("ArmOn");
      this.catchOn = !var3.contains("CatchOn") || var3.getBoolean("CatchOn");
      this.overrideOn = var3.getBoolean("OverrideOn");
      this.loadWant = var3.getBoolean("LoadWant");
      this.hang = var3.getBoolean("Hang");
      this.autoOnce = var3.getBoolean("AutoOnce");
      this.broke = var3.getBoolean("Broke");
      this.chargeFrom = var3.getFloat("ChargeFrom");
      this.tear = new Vec3(var3.getDouble("TearX"), var3.getDouble("TearY"), var3.getDouble("TearZ"));
      this.onceDest = var3.contains("OnceDim")
         ? GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(var3.getString("OnceDim"))), BlockPos.of(var3.getLong("OncePos")))
         : null;
      unstack(this.chamber, var3.getList("Chamber", 10), var2);
      unstack(this.incoming, var3.getList("Incoming", 10), var2);
      this.powerAt = var3.contains("PowerAt") ? var3.getLong("PowerAt") : Long.MIN_VALUE;
   }

   /** What the client needs to draw the tube. */
   void saveShown(CompoundTag var1) {
      var1.putBoolean("TFormed", this.formed);
      var1.putInt("TDesk", this.deskSide.get2DDataValue());
      var1.putInt("TStage", this.stage.ordinal());
      var1.putLong("TStageAt", this.stageAt);
      var1.putBoolean("TPower", this.powerOn);
      var1.putBoolean("TOverride", this.overrideOn);
      var1.putBoolean("THang", this.hang);
      var1.putLong("TPowerAt", this.powerAt);
      var1.putBoolean("TBlocked", this.blocked);
      var1.putFloat("TChargeFrom", this.chargeFrom);
      var1.putBoolean("THasOut", this.bay.outboxHasItems());
      var1.putBoolean("THasIn", this.bay.inboxHasItems());
      var1.putInt("TEnergy", this.energy.getEnergyStored());
      var1.putDouble("TTearX", this.tear.x);
      var1.putDouble("TTearY", this.tear.y);
      var1.putDouble("TTearZ", this.tear.z);
   }

   void loadShown(CompoundTag var1) {
      this.formed = var1.getBoolean("TFormed");
      this.deskSide = Direction.from2DDataValue(var1.getInt("TDesk"));
      this.stage = Stage.values()[Math.max(0, Math.min(Stage.values().length - 1, var1.getInt("TStage")))];
      this.stageAt = var1.getLong("TStageAt");
      this.powerOn = var1.getBoolean("TPower");
      this.overrideOn = var1.getBoolean("TOverride");
      this.hang = var1.getBoolean("THang");
      this.powerAt = var1.contains("TPowerAt") ? var1.getLong("TPowerAt") : Long.MIN_VALUE;
      this.blocked = var1.getBoolean("TBlocked");
      this.chargeFrom = var1.getFloat("TChargeFrom");
      this.hasOut = var1.getBoolean("THasOut");
      this.hasIn = var1.getBoolean("THasIn");
      this.energyShown = var1.getInt("TEnergy");
      this.tear = new Vec3(var1.getDouble("TTearX"), var1.getDouble("TTearY"), var1.getDouble("TTearZ"));
   }

   private static ListTag stacks(List<ItemStack> var0, Provider var1) {
      ListTag var2 = new ListTag();
      for (ItemStack var4 : var0) {
         if (!var4.isEmpty()) {
            var2.add(var4.save(var1));
         }
      }
      return var2;
   }

   private static void unstack(List<ItemStack> var0, ListTag var1, Provider var2) {
      var0.clear();
      for (int var3 = 0; var3 < var1.size(); var3++) {
         ItemStack.parse(var2, var1.getCompound(var3)).ifPresent(var0::add);
      }
   }

   // ---- for the renderer and the screen
   public boolean formed() {
      return this.formed;
   }

   public Direction deskSide() {
      return this.deskSide;
   }

   public Stage stage() {
      return this.stage;
   }

   public long stageAt() {
      return this.stageAt;
   }

   public boolean powered() {
      return this.powerOn;
   }

   public boolean override() {
      return this.overrideOn;
   }

   public long powerAt() {
      return this.powerAt;
   }

   public boolean hang() {
      return this.hang;
   }

   public boolean hasOut() {
      return this.hasOut;
   }

   public boolean hasIn() {
      return this.hasIn;
   }

   public Vec3 tear() {
      return this.tear;
   }

   public int energyShown() {
      return this.energyShown;
   }
}
