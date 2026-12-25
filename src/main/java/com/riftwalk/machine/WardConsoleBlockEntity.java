package com.riftwalk.machine;

import com.riftwalk.compat.controlling.ConsoleSync;
import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlockEntities;
import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;

/**
 * 2.153: the Ward Console (docs/references/ward_pylon.md, section 3). It runs every Ward Pylon within 48 blocks.
 *
 * In order, each step needing the one before and power: MAINS wakes the pylons one after another; LINK joins them
 * into a ring a second apart (three at least, neighbours no more than 32 blocks apart); with the ring closed each
 * layer is its own switch: RIFTS, TIME, FIELDS, and INTRUDERS under a guard, which gives three seconds of warning
 * before it is live. STRENGTH (1 to 5) makes every hit cost the ward less but costs more power and leaves each pylon
 * resting higher. STOP is the start-up backward.
 *
 * It looks after itself: a pylon that reaches full load trips, the ring closes round it (smaller), and it comes back
 * by itself after twenty seconds; a fourth trip inside five minutes locks it out until RESET. Only with the guarded
 * HOLD on does a pylon stay in past full load, and at 130% it burns out and throws its load on its neighbours.
 */
public class WardConsoleBlockEntity extends BlockEntity implements LinkHost {
   // 2.160 (owner: "raise limit"): 16 pylons (was 8), 64 between neighbours (was 32), reach 128 (was 48, then 96)
   public static final int REACH = 128, GAP = 64, MOST = 16, CAPACITY = 500000;
   private static final int COOL = 400, LOCK_WINDOW = 6000, BURN_WAIT = 1200, WARN = 60;

   private final class Store extends EnergyStorage {
      Store() {
         super(CAPACITY, 10000, 0);
      }

      @Override
      public int receiveEnergy(int var1, boolean var2) {
         int var3 = super.receiveEnergy(var1, var2);
         if (var3 > 0 && !var2) {
            WardConsoleBlockEntity.this.setChanged();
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

   private final Store energy = new Store();
   private Direction facing = Direction.NORTH;
   private boolean mainsOn, linkWant, closed, holdOn, stopping;
   private boolean rifts, time, fields, intruders;
   private long intrudersLiveAt = Long.MAX_VALUE;
   private int strength = 1, deadTicks;
   private final List<BlockPos> roster = new ArrayList<>();
   private long stepAt, hitSoundAt;
   private int shownIn, shownAll;
   private float shownLoad;
   private boolean fault;
   private final java.util.Set<BlockPos> barred = new java.util.HashSet<>();     // awake but too far from its neighbours to join: said once
   private final Map<java.util.UUID, Long> pushed = new java.util.HashMap<>();    // INTRUDERS: when each mob was first pushed
   private long layersAt, burnGate;
   private List<Vec3> lastRing = List.of();
   private int layersShown;
   private boolean intrudersWasLive;
   private final Map<java.util.UUID, double[]> pushedAt = new java.util.HashMap<>();   // INTRUDERS: where each mob was at its last push
   private boolean testLink;      // operators only (a /data command): press LINK. Used by the automated test

   public WardConsoleBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.WARD_CONSOLE.get(), var1, var2);
   }

   /** 2.155: from a Rift Kinetic Port touching the desk block. */
   public void receiveKinetic(int var1) {
      if (var1 > 0) {
         this.energy.set(this.energy.getEnergyStored() + var1);
      }
   }

   public int comparator() {
      return Math.round(15.0F * this.energy.getEnergyStored() / (float)CAPACITY);
   }

   /**
    * 2.155: the Ward Console a port block is touching (any of its six sides), or null. The ward has no platform for a
    * Rift Power Port or Rift Kinetic Port to sit in, so a port set against the desk block (or under it) is its port.
    */
   @Nullable
   public static WardConsoleBlockEntity beside(net.minecraft.world.level.Level var0, BlockPos var1) {
      for (Direction var3 : Direction.values()) {
         BlockPos var4 = var1.relative(var3);
         if (var0.isLoaded(var4) && var0.getBlockEntity(var4) instanceof WardConsoleBlockEntity var5) {
            return var5;
         }
      }
      return null;
   }

   /** The pylons this console runs (for the builder stick, which takes the whole ward away). */
   public List<BlockPos> rosterNow() {
      return List.copyOf(this.roster);
   }

   public EnergyStorage energy() {
      return this.energy;
   }

   // ---- the two consoles: WARD above the desk, LAYERS on a pedestal to its right
   void face(ServerLevel var1, Direction var2) {
      this.facing = var2.getAxis().isHorizontal() ? var2 : Direction.NORTH;
      this.setChanged();
      this.tendConsoles(var1);
   }

   private BlockPos spot(int var1) {
      return var1 == 0 ? this.worldPosition.above() : this.worldPosition.relative(this.facing.getClockWise()).above();
   }

   private void tendConsoles(ServerLevel var1) {
      if (ControllingConsoles.block() == null) {
         return;
      }
      BlockPos var2 = this.spot(1).below();
      BlockState var3 = var1.getBlockState(var2);
      if (!ModBlocks.isPedestal(var3) && var3.canBeReplaced()) {
         var1.setBlock(var2, ModBlocks.RIFT_PEDESTAL.get().defaultBlockState(), 3);
      }
      String[] var4 = {"ward_console", "ward_layers"};
      for (int var5 = 0; var5 < 2; var5++) {
         BlockPos var6 = this.spot(var5);
         BlockState var7 = var1.getBlockState(var6);
         boolean var8 = var5 == 0 || ModBlocks.isPedestal(var1.getBlockState(var6.below()));
         if (var8 && !ControllingConsoles.isConsole(var7) && var7.canBeReplaced()) {
            ControllingConsoles.place(var1, var6, this.facing, this.worldPosition, var4[var5]);
         }
      }
   }

   public static boolean isConsoleSpot(Level var0, BlockPos var1) {
      if (var0.getBlockEntity(var1.below()) instanceof WardConsoleBlockEntity) {
         return true;
      }
      for (Direction var3 : Direction.Plane.HORIZONTAL) {
         if (var0.getBlockEntity(var1.below().relative(var3)) instanceof WardConsoleBlockEntity var4 && var4.spot(1).equals(var1)) {
            return true;
         }
      }
      return false;
   }

   void dismantle(ServerLevel var1) {
      for (int var2 = 0; var2 < 2; var2++) {
         if (ControllingConsoles.isConsole(var1.getBlockState(this.spot(var2)))) {
            var1.removeBlock(this.spot(var2), false);
         }
      }
      if (ModBlocks.isPedestal(var1.getBlockState(this.spot(1).below()))) {
         var1.removeBlock(this.spot(1).below(), false);
      }
      CreateHook.dropLinks(var1, this.worldPosition);
      Wards.drop(var1, this.worldPosition);
      for (WardPylonBlockEntity var4 : this.pylons(var1)) {
         release(var4, var1.getGameTime());
      }
   }

   /** A pylon this console no longer runs: dark, and free for another console. A lock-out or a wreck stays as it is. */
   private static void release(WardPylonBlockEntity var0, long var1) {
      var0.n1 = var0.n2 = null;
      var0.cableTo = null;
      var0.feeder = false;
      var0.console = null;
      var0.layers = 0;
      var0.load = 0.0F;
      var0.hold = false;
      var0.overAt = -1L;
      if (var0.mode == WardPylonBlockEntity.LOCKED || var0.mode == WardPylonBlockEntity.BURNT) {
         var0.lit = false;
         var0.sync();
      } else {
         var0.set(WardPylonBlockEntity.DEAD, var1);
      }
   }

   // ---- words and sounds
   private void say(ServerLevel var1, String var2, Object... var3) {
      Vec3 var4 = Vec3.atCenterOf(this.worldPosition);
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 24.0 * 24.0) {
            TimeBubble.bar(var6, Component.translatable(var2, var3));
         }
      }
   }

   private void refuse(ServerLevel var1, String var2, Object... var3) {
      this.say(var1, var2, var3);
      var1.playSound(null, this.worldPosition.above(), SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
      this.sync();
   }

   private static void play(ServerLevel var0, BlockPos var1, SoundEvent var2, float var3, float var4) {
      var0.playSound(null, var1.getX() + 0.5, var1.getY() + 4.0, var1.getZ() + 0.5, var2, SoundSource.BLOCKS, var3, var4);
   }

   private void sync() {
      this.setChanged();
   }

   // ---- the pylons
   private List<WardPylonBlockEntity> pylons(ServerLevel var1) {
      List<WardPylonBlockEntity> var2 = new ArrayList<>();
      for (BlockPos var4 : this.roster) {
         if (var1.isLoaded(var4) && var1.getBlockEntity(var4) instanceof WardPylonBlockEntity var5) {
            var2.add(var5);
         }
      }
      return var2;
   }

   /** Every pylon within reach that is ours or nobody's, in order round the ring (by bearing from their middle). */
   private void muster(ServerLevel var1) {
      if (this.partial(var1)) {
         return;                // part of the ring is in chunks that are not loaded: it is not counted again until they are
      }
      List<WardPylonBlockEntity> var2 = new ArrayList<>();
      int var3 = this.worldPosition.getX(), var4 = this.worldPosition.getZ();
      for (int var5 = (var3 - REACH) >> 4; var5 <= (var3 + REACH) >> 4; var5++) {
         for (int var6 = (var4 - REACH) >> 4; var6 <= (var4 + REACH) >> 4; var6++) {
            LevelChunk var7 = var1.getChunkSource().getChunkNow(var5, var6);
            if (var7 == null) {
               continue;
            }
            for (BlockEntity var9 : var7.getBlockEntities().values()) {
               if (var9 instanceof WardPylonBlockEntity var10 && var10.getBlockPos().distSqr(this.worldPosition) <= (double)REACH * REACH) {
                  // another console's pylon stays its own (a console whose chunk is not loaded still owns it)
                  boolean var11 = var10.console == null || var10.console.equals(this.worldPosition)
                     || var1.isLoaded(var10.console) && !(var1.getBlockEntity(var10.console) instanceof WardConsoleBlockEntity);
                  if (var11) {
                     var2.add(var10);
                  }
               }
            }
         }
      }
      // no more than MOST: the nearest
      if (var2.size() > MOST) {
         var2.sort(Comparator.comparingDouble((WardPylonBlockEntity p) -> p.getBlockPos().distSqr(this.worldPosition)));
         var2.subList(MOST, var2.size()).clear();
      }
      double var12 = 0.0, var14 = 0.0;
      for (WardPylonBlockEntity var16 : var2) {
         var12 += var16.getBlockPos().getX();
         var14 += var16.getBlockPos().getZ();
      }
      final double var17 = var2.isEmpty() ? 0.0 : var12 / var2.size(), var19 = var2.isEmpty() ? 0.0 : var14 / var2.size();
      var2.sort(Comparator.comparingDouble((WardPylonBlockEntity p) -> Math.atan2(p.getBlockPos().getZ() - var19, p.getBlockPos().getX() - var17)));
      List<BlockPos> var21 = new ArrayList<>();
      for (WardPylonBlockEntity var23 : var2) {
         var21.add(var23.getBlockPos());
         if (!this.worldPosition.equals(var23.console)) {
            var23.console = this.worldPosition;
            var23.setChanged();
         }
      }
      // 2.159: the cables. One round the ring from each pylon to the next, and one from the console to its nearest pylon
      int var27 = -1;
      for (int var28 = 0; var28 < var2.size(); var28++) {
         if (var27 < 0 || var2.get(var28).getBlockPos().distSqr(this.worldPosition) < var2.get(var27).getBlockPos().distSqr(this.worldPosition)) {
            var27 = var28;
         }
      }
      for (int var29 = 0; var29 < var2.size(); var29++) {
         WardPylonBlockEntity var30 = var2.get(var29);
         // two pylons share one cable; three or more close the ring
         BlockPos var31 = var2.size() >= 3 || var2.size() == 2 && var29 == 0 ? var2.get((var29 + 1) % var2.size()).getBlockPos() : null;
         if (!java.util.Objects.equals(var31, var30.cableTo) || var30.feeder != (var29 == var27)) {
            var30.cableTo = var31;
            var30.feeder = var29 == var27;
            var30.sync();
         }
      }
      if (!var21.equals(this.roster)) {
         for (BlockPos var25 : this.roster) {
            if (!var21.contains(var25) && var1.isLoaded(var25) && var1.getBlockEntity(var25) instanceof WardPylonBlockEntity var26 && this.worldPosition.equals(var26.console)) {
               release(var26, var1.getGameTime());
            }
         }
         this.barred.retainAll(var21);
         this.roster.clear();
         this.roster.addAll(var21);
         this.setChanged();
      }
   }

   /** Some pylon of ours stands in a chunk that is not loaded (the player has walked off): the ring is left exactly as it was. */
   private boolean partial(ServerLevel var1) {
      for (BlockPos var3 : this.roster) {
         if (!var1.isLoaded(var3)) {
            return true;
         }
      }
      return false;
   }

   private static boolean settled(WardPylonBlockEntity var0, long var1) {
      return var0.mode == WardPylonBlockEntity.IN && var1 - var0.modeAt >= WardPylonBlockEntity.LINK_TICKS;
   }

   private float rest() {
      return 0.05F * (this.strength - 1);
   }

   private int liveLayers(long var1) {
      if (!this.closed) {
         return 0;
      }
      return (this.rifts ? Wards.RIFTS : 0) | (this.time ? Wards.TIME : 0) | (this.fields ? Wards.FIELDS : 0) | (this.intruders && var1 >= this.intrudersLiveAt ? Wards.INTRUDERS : 0);
   }

   /** Something the ward is set against pressed on it here: the two nearest pylons in the ring take the load. */
   void hit(Vec3 var1, float var2) {
      if (!(this.level instanceof ServerLevel var3) || !this.closed) {
         return;
      }
      long var4 = var3.getGameTime();
      WardPylonBlockEntity var6 = null, var7 = null;
      double var8 = Double.MAX_VALUE, var10 = Double.MAX_VALUE;
      for (WardPylonBlockEntity var13 : this.pylons(var3)) {
         if (!settled(var13, var4)) {
            continue;
         }
         double var14 = var13.getBlockPos().distToCenterSqr(var1.x, var13.getBlockPos().getY() + 0.5, var1.z);
         if (var14 < var8) {
            var7 = var6;
            var10 = var8;
            var6 = var13;
            var8 = var14;
         } else if (var14 < var10) {
            var7 = var13;
            var10 = var14;
         }
      }
      float var16 = var2 / (0.5F + 0.5F * this.strength);
      if (var6 != null) {
         var6.load += var16 * (var7 != null ? 0.7F : 1.0F);
         var6.hitAt = var4;
      }
      if (var7 != null) {
         var7.load += var16 * 0.3F;
         var7.hitAt = var4;
      }
      if (var4 - this.hitSoundAt >= 10L && var2 >= 0.01F) {
         this.hitSoundAt = var4;
         var3.playSound(null, var1.x, var1.y, var1.z, ModSounds.WARD_HIT.get(), SoundSource.BLOCKS, 2.0F, 0.9F + var3.random.nextFloat() * 0.2F);
         if (var6 != null && var6.load > 0.5F) {
            play(var3, var6.getBlockPos(), ModSounds.WARD_ARC.get(), 1.5F, 0.9F + var6.load * 0.3F);
         }
      }
   }

   private void trip(ServerLevel var1, WardPylonBlockEntity var2, long var3) {
      // locked out on the fourth trip inside five minutes: this one and the three before it
      boolean var5 = var3 - var2.tripAt[2] <= LOCK_WINDOW;
      var2.tripAt[2] = var2.tripAt[1];
      var2.tripAt[1] = var2.tripAt[0];
      var2.tripAt[0] = var3;
      var2.overAt = -1L;
      var2.load = 1.0F;
      play(var1, var2.getBlockPos(), ModSounds.WARD_TRIP.get(), 3.0F, 1.0F);
      if (var5) {
         play(var1, var2.getBlockPos(), ModSounds.WARD_BUZZER.get(), 2.0F, 1.0F);
         this.say(var1, "ui.riftwalk.ward.locked_out", this.roster.indexOf(var2.getBlockPos()) + 1);
      }
      var2.set(var5 ? WardPylonBlockEntity.LOCKED : WardPylonBlockEntity.TRIPPED, var3);
   }

   private void burn(ServerLevel var1, WardPylonBlockEntity var2, long var4) {
      for (BlockPos var7 : new BlockPos[]{var2.n1, var2.n2}) {
         if (var7 != null && var1.getBlockEntity(var7) instanceof WardPylonBlockEntity var8 && var8 != var2) {
            var8.load += 0.4F;
            var8.hitAt = var4;
         }
      }
      var2.load = 0.0F;
      var2.overAt = -1L;
      this.burnGate = var4 + 20L;
      play(var1, var2.getBlockPos(), ModSounds.WARD_BURN.get(), 5.0F, 1.0F);
      Vec3 var10 = Vec3.atBottomCenterOf(var2.getBlockPos());
      var1.sendParticles(ParticleTypes.ELECTRIC_SPARK, var10.x, var10.y + 0.6, var10.z, 30, 0.8, 0.3, 0.8, 0.2);
      var1.sendParticles(ParticleTypes.SMOKE, var10.x + 1.1, var10.y + 1.6, var10.z, 16, 0.1, 0.3, 0.1, 0.01);
      this.say(var1, "ui.riftwalk.ward.burnt", this.roster.indexOf(var2.getBlockPos()) + 1);
      var2.set(WardPylonBlockEntity.BURNT, var4);
   }

   // ---- the tick
   public static void serverTick(Level var0, BlockPos var1, BlockState var2, WardConsoleBlockEntity var3) {
      ServerLevel var4 = (ServerLevel)var0;
      long var5 = var4.getGameTime();
      CreateHook.links(var4, var3, "ward");
      if (var3.testLink) {
         var3.testLink = false;
         var3.linkInput(RiftChannels.WARD_LINK, 0, 15, 0L);
      }
      if (var5 % 40L == 13L) {
         var3.tendConsoles(var4);
      }
      if (var5 % 20L == 1L) {
         var3.muster(var4);
      }
      List<WardPylonBlockEntity> var7 = var3.pylons(var4);
      int var8 = 0, var9 = 0;
      for (WardPylonBlockEntity var11 : var7) {
         if (var11.mode == WardPylonBlockEntity.IN) {
            var8++;
         }
         if (var11.mode != WardPylonBlockEntity.DEAD) {
            var9++;
         }
      }
      // power: every pylon in the ring draws, more for each layer and each step of strength
      if (var3.mainsOn) {
         int var12 = Integer.bitCount(var3.liveLayers(var5));
         int var13 = 2 + var8 * (2 + 3 * var12) * var3.strength;
         if (var3.energy.pay(var13)) {
            // a feed smaller than the draw pays a tick now and then: that does not count as powered
            if (var3.energy.getEnergyStored() >= var13 * 20) {
               var3.deadTicks = 0;
            }
         } else if (++var3.deadTicks >= 20) {
            var3.cutOut(var4, var7, var5);
            var3.say(var4, "ui.riftwalk.ward.no_power");
         }
         if (var5 % 20L == 9L) {
            var3.setChanged();
         }
      }
      // the shut-down begins with the layers: last on first off, a second apart. The ring holds until they are off
      if (var3.stopping && var3.linkWant && var5 >= var3.stepAt) {
         if (var3.intruders) {
            var3.intruders = false;
            var3.intrudersLiveAt = Long.MAX_VALUE;
         } else if (var3.fields) {
            var3.fields = false;
         } else if (var3.time) {
            var3.time = false;
         } else if (var3.rifts) {
            var3.rifts = false;
         } else {
            var3.linkWant = false;
         }
         if (var3.linkWant) {
            var4.playSound(null, var1.above(), ModSounds.WARD_LAYER.get(), SoundSource.BLOCKS, 1.2F, 0.75F);
            var3.stepAt = var5 + (var3.rifts || var3.time || var3.fields || var3.intruders ? 20L : 10L);
         }
         var3.sync();
      }
      // MAINS: the pylons wake one after another, 0.4 s apart; without it (and once they are out of the ring) they go dark
      if (var5 >= var3.stepAt) {
         if (var3.mainsOn) {
            for (WardPylonBlockEntity var14 : var7) {
               if (var14.mode == WardPylonBlockEntity.DEAD) {
                  var14.load = 0.0F;
                  var14.set(WardPylonBlockEntity.AWAKE, var5);
                  play(var4, var14.getBlockPos(), ModSounds.WARD_WAKE.get(), 1.5F, 1.0F);
                  var3.stepAt = var5 + 8L;
                  break;
               }
            }
         }
      }
      if (var5 >= var3.stepAt) {
         if (var3.linkWant && var3.mainsOn) {
            // LINK: in ring order, a second apart
            for (WardPylonBlockEntity var16 : var7) {
               if (var3.stopping) {
                  break;
               }
               if (var16.mode == WardPylonBlockEntity.AWAKE && !var3.barred.contains(var16.getBlockPos()) && var5 - var16.mendAt >= 40L) {
                  if (!var3.fits(var7, var16)) {
                     // too far from the pylons it would stand between: it stays out, and the ring is left as it is
                     var3.barred.add(var16.getBlockPos());
                     var3.say(var4, "ui.riftwalk.ward.too_far");
                     continue;
                  }
                  var16.load = var3.rest();
                  var16.set(WardPylonBlockEntity.IN, var5);
                  play(var4, var16.getBlockPos(), ModSounds.WARD_LINK.get(), 2.0F, 1.0F);
                  var3.stepAt = var5 + 20L;
                  break;
               }
            }
         } else {
            // the shut-down: the start-up backward, last in first out, a second apart
            boolean var17 = false;
            for (int var18 = var7.size() - 1; var18 >= 0; var18--) {
               WardPylonBlockEntity var19 = var7.get(var18);
               if (var19.mode == WardPylonBlockEntity.IN) {
                  var19.layers = 0;
                  var19.load = 0.0F;
                  var19.overAt = -1L;
                  var19.set(WardPylonBlockEntity.AWAKE, var5);
                  play(var4, var19.getBlockPos(), ModSounds.WARD_UNLINK.get(), 2.0F, 1.0F);
                  var3.stepAt = var5 + 20L;
                  var17 = true;
                  break;
               }
            }
            if (!var17 && var8 == 0) {
               if (var3.stopping) {
                  var3.stopping = false;
                  var3.mainsOn = false;
                  var3.sync();
               }
               if (!var3.mainsOn) {
                  for (WardPylonBlockEntity var21 : var7) {
                     if (var21.mode == WardPylonBlockEntity.AWAKE && var5 - var21.modeAt >= (var21.wasIn ? WardPylonBlockEntity.LINK_TICKS : 0)) {
                        var21.set(WardPylonBlockEntity.DEAD, var5);
                        var3.stepAt = var5 + 8L;
                        break;
                     }
                  }
               }
            }
         }
      }
      // load, trips, coming back
      boolean var22 = false;
      float var23 = 0.0F;
      for (WardPylonBlockEntity var25 : var7) {
         long var26 = var5 - var25.modeAt;
         switch (var25.mode) {
            case WardPylonBlockEntity.IN:
               float var28 = var3.rest();
               if (var25.load >= 1.3F && var3.holdOn) {
                  // held past 130%: two seconds of arcing, then it burns (HOLD taken off in time and it trips instead). One at a time
                  if (var25.overAt < 0L) {
                     var25.overAt = var5;
                     var25.hitAt = var5;
                     play(var4, var25.getBlockPos(), ModSounds.WARD_ARC.get(), 3.0F, 1.5F);
                     var25.sync();
                  } else if (var5 - var25.overAt >= 40L && var5 >= var3.burnGate) {
                     var3.burn(var4, var25, var5);
                  } else if ((var5 - var25.overAt) % 10L == 0L) {
                     var25.hitAt = var5;
                     play(var4, var25.getBlockPos(), ModSounds.WARD_ARC.get(), 3.0F, 1.5F + 0.1F * (var5 - var25.overAt) / 10.0F);
                     var25.sync();
                  }
               } else if (var25.load >= 1.0F && !var3.holdOn) {
                  var3.trip(var4, var25, var5);
               } else {
                  var25.overAt = -1L;
                  var25.load = var25.load > var28 ? Math.max(var28, var25.load - 0.005F) : var28;
               }
               var23 = Math.max(var23, var25.load);
               break;
            case WardPylonBlockEntity.TRIPPED:
               var22 = true;
               var25.load = Math.max(0.0F, var25.load - 1.0F / COOL);
               if (var26 >= COOL && var3.linkWant && var3.mainsOn) {
                  // it comes back by itself
                  var25.load = var3.rest();
                  var25.set(WardPylonBlockEntity.IN, var5);
                  play(var4, var25.getBlockPos(), ModSounds.WARD_LINK.get(), 2.0F, 1.0F);
               } else if (!var3.mainsOn && var26 >= 40L) {
                  var25.load = 0.0F;
                  var25.set(WardPylonBlockEntity.DEAD, var5);
               } else if (var5 % 10L == 7L) {
                  var25.sync();          // the sheds draining
               }
               break;
            case WardPylonBlockEntity.LOCKED:
            case WardPylonBlockEntity.BURNT:
               var22 = true;
               if (var25.load != 0.0F || var25.lit != var3.mainsOn) {
                  var25.load = 0.0F;
                  var25.lit = var3.mainsOn;
                  var25.sync();
               }
         }
      }
      if (var3.partial(var4)) {
         // nothing is opened, closed or re-pointed on half a ring; a ward that was up stays up as it was last drawn
         if (var3.closed && !var3.lastRing.isEmpty()) {
            Wards.declare(var4, var3, var3.lastRing, var3.liveLayers(var5));
         }
         return;
      }
      // the ring: whether it is closed
      List<WardPylonBlockEntity> var29 = new ArrayList<>(), var30 = new ArrayList<>();
      for (WardPylonBlockEntity var32 : var7) {
         if (var32.mode == WardPylonBlockEntity.IN) {
            if (settled(var32, var5)) {
               var30.add(var32);
            }
         }
         // who points at whom is worked out over the pylons in the ring and those about to join it, so that each
         // one has its final two neighbours from the moment it starts to link
         if (var32.mode == WardPylonBlockEntity.IN || var32.mode == WardPylonBlockEntity.AWAKE && var3.linkWant && var3.mainsOn && !var3.stopping
            && !var3.barred.contains(var32.getBlockPos())) {
            var29.add(var32);
         }
      }
      boolean var33 = var3.linkWant && var3.mainsOn && var30.size() >= 3;
      for (int var34 = 0; var34 < var30.size() && var33; var34++) {
         if (var30.get(var34).getBlockPos().distSqr(var30.get((var34 + 1) % var30.size()).getBlockPos()) > (double)GAP * GAP) {
            var33 = false;
         }
      }
      if (var33 != var3.closed) {
         var3.closed = var33;
         if (var33) {
            var4.playSound(null, var1.above(), ModSounds.WARD_READY.get(), SoundSource.BLOCKS, 2.0F, 1.0F);
            var3.say(var4, "ui.riftwalk.ward.closed", var30.size());
            if (var3.intruders) {
               // INTRUDERS never comes on without its warning, the ring closing again included
               var3.intrudersLiveAt = var5 + WARN;
               var4.playSound(null, var1.above(), ModSounds.WARD_WARN.get(), SoundSource.BLOCKS, 4.0F, 1.0F);
            }
         } else if (var3.linkWant && var3.mainsOn && !var3.stopping) {
            var3.say(var4, "ui.riftwalk.ward.open");
         }
         var3.sync();
      }
      int var35 = var3.liveLayers(var5);
      boolean var47 = (var35 & Wards.INTRUDERS) != 0;
      if (var47 && !var3.intrudersWasLive) {
         var4.playSound(null, var1.above(), ModSounds.WARD_LAYER.get(), SoundSource.BLOCKS, 2.0F, 1.89F);
      }
      var3.intrudersWasLive = var47;
      // on show: the switches as set once the ring is closed (INTRUDERS only when live). A change runs round the ring, pylon after pylon
      int var48 = var3.closed ? var35 : 0;
      if (var48 != var3.layersShown) {
         var3.layersShown = var48;
         var3.layersAt = var5;
      }
      long var41 = var3.intruders && var3.closed && var5 < var3.intrudersLiveAt ? var3.intrudersLiveAt : -100000L;
      // 2.162: the veil closes over the ring: every pylon in it is told the ring's middle and its reach
      double var51 = 0.0, var52 = 0.0, var53 = 0.0;
      float var54 = 0.0F;
      if (var29.size() >= 3) {
         for (WardPylonBlockEntity var55 : var29) {
            var51 += var55.getBlockPos().getX() + 0.5;
            var52 += var55.getBlockPos().getY();
            var53 += var55.getBlockPos().getZ() + 0.5;
         }
         var51 /= var29.size();
         var52 /= var29.size();
         var53 /= var29.size();
         for (WardPylonBlockEntity var55 : var29) {
            var54 = Math.max(var54, (float)Math.sqrt((var55.getBlockPos().getX() + 0.5 - var51) * (var55.getBlockPos().getX() + 0.5 - var51) + (var55.getBlockPos().getZ() + 0.5 - var53) * (var55.getBlockPos().getZ() + 0.5 - var53)));
         }
      }
      for (int var36 = 0; var36 < var7.size(); var36++) {
         WardPylonBlockEntity var37 = var7.get(var36);
         if (var37.mode == WardPylonBlockEntity.DEAD) {
            continue;
         }
         int var49 = var29.indexOf(var37);
         BlockPos var38 = var37.n1, var39 = var37.n2;
         if (var49 >= 0 && var3.linkWant && !var3.stopping && (var37.domeR != var54 || var37.domeX != var51 || var37.domeY != var52 || var37.domeZ != var53)) {
            var37.domeX = var51;
            var37.domeY = var52;
            var37.domeZ = var53;
            var37.domeR = var54;
            var37.sync();
         }
         // while the ring is being taken down nobody is re-pointed: each pylon draws its own lines in as it leaves
         if (var49 >= 0 && var3.linkWant && !var3.stopping) {
            var38 = var29.size() >= 2 ? var29.get(Math.floorMod(var49 - 1, var29.size())).getBlockPos() : null;
            var39 = var29.size() >= 3 ? var29.get((var49 + 1) % var29.size()).getBlockPos() : null;
         }
         int var40 = var37.mode != WardPylonBlockEntity.IN ? 0 : (var5 >= var3.layersAt + 4L * Math.max(0, var49) ? var48 : var37.layers);
         long var50 = var37.mode == WardPylonBlockEntity.IN ? var41 : -100000L;
         boolean var43 = !java.util.Objects.equals(var37.n1, var38) || !java.util.Objects.equals(var37.n2, var39) || var37.layers != var40 || var37.strength != var3.strength
            || var37.hold != var3.holdOn || var37.warnUntil != var50;
         if (var43) {
            var37.n1 = var38;
            var37.n2 = var39;
            var37.layers = var40;
            var37.strength = var3.strength;
            var37.hold = var3.holdOn;
            var37.warnUntil = var50;
            var37.sync();
         } else if (var5 % 10L == 7L && var37.mode == WardPylonBlockEntity.IN) {
            var37.syncLoad();          // the load and the last hit, for the sheds' colour and the arcs
         }
      }
      if (var3.closed && var35 != 0 && var5 % 20L == 11L) {
         var3.quench(var4, var30, var35);
      }
      if (var3.closed) {
         List<Vec3> var44 = new ArrayList<>();
         for (WardPylonBlockEntity var46 : var30) {
            var44.add(Vec3.atBottomCenterOf(var46.getBlockPos()));
         }
         Wards.declare(var4, var3, var44, var35);
         var3.lastRing = var44;
         if ((var35 & Wards.INTRUDERS) != 0 && var5 % 5L == 0L) {
            var3.repel(var4, var44);
         }
      } else {
         Wards.drop(var4, var1);
      }
      var3.fault = var22;
      var3.shownIn = var30.size();
      var3.shownAll = var7.size();
      var3.shownLoad = var23;
      if (var5 % 10L == 4L) {
         var3.syncConsoles(var4);
      }
   }

   /**
    * INTRUDERS: hostile mobs inside the ward are pushed out, away from its middle. It pushes; it does not kill. A mob
    * that cannot get out (in a cave under the ring, in a cell) stops loading the ward after three seconds of pushing.
    */
   private void repel(ServerLevel var1, List<Vec3> var2) {
      double var3 = Double.MAX_VALUE, var5 = Double.MAX_VALUE, var7 = -Double.MAX_VALUE, var9 = -Double.MAX_VALUE, var11 = 0.0, var13 = 0.0;
      double var15 = Double.MAX_VALUE, var17 = -Double.MAX_VALUE;
      for (Vec3 var18 : var2) {
         var3 = Math.min(var3, var18.x);
         var5 = Math.min(var5, var18.z);
         var7 = Math.max(var7, var18.x);
         var9 = Math.max(var9, var18.z);
         var15 = Math.min(var15, var18.y);
         var17 = Math.max(var17, var18.y);
         var11 += var18.x / var2.size();
         var13 += var18.z / var2.size();
      }
      long var19 = var1.getGameTime();
      java.util.Set<java.util.UUID> var28 = new java.util.HashSet<>();
      for (Mob var20 : var1.getEntitiesOfClass(Mob.class, new AABB(var3, var15 - 8.0, var5, var7, var17 + Wards.HEIGHT, var9), var0 -> var0 instanceof Enemy && var0.isAlive())) {
         Vec3 var21 = var20.position();
         if (Wards.covers(var1, var21, Wards.INTRUDERS)) {
            double var22 = var21.x - var11, var24 = var21.z - var13, var26 = Math.max(0.2, Math.sqrt(var22 * var22 + var24 * var24));
            // 0.3.7.17: a mob pushed straight at a corner pylon was held against it (a pylon is solid where it is drawn
            // since 0.3.7.15). One that has not moved since the last push is sent round whatever it is against
            double[] was = this.pushedAt.get(var20.getUUID());
            boolean stuck = was != null && (was[0] - var21.x) * (was[0] - var21.x) + (was[1] - var21.z) * (was[1] - var21.z) < 0.01;
            this.pushedAt.put(var20.getUUID(), new double[]{var21.x, var21.z});
            if (stuck) {
               double side = (var20.getUUID().getLeastSignificantBits() & 1L) == 0L ? 1.0 : -1.0;
               double sx = -var24 / var26 * side, sz = var22 / var26 * side;
               var22 = var22 * 0.35 + sx * var26;
               var24 = var24 * 0.35 + sz * var26;
               var26 = Math.max(0.2, Math.sqrt(var22 * var22 + var24 * var24));
            }
            var20.setDeltaMovement(var22 / var26 * 0.9, 0.3, var24 / var26 * 0.9);
            var20.hurtMarked = true;
            var28.add(var20.getUUID());
            if (var19 - this.pushed.computeIfAbsent(var20.getUUID(), k -> var19) < 60L) {
               this.hit(var21, 0.03F);
            }
         }
      }
      this.pushed.keySet().retainAll(var28);
      this.pushedAt.keySet().retainAll(var28);
   }

   /**
    * 2.159 (owner: "make pylons be able to turn of active machine"): a machine standing inside the ward and doing what
    * a live layer keeps out is shut down, by its own ordinary shut-down (the same as its switch being thrown off).
    * RIFTS: a Rift Generator charging, firing or holding a rift; a Rift Spire running up or open; (2.161) a Rift Gate
    * that is linking, linked or open. TIME: a Chrono Loom
    * that is turning. FIELDS: a Rift Destabilizer with its mains on. It costs the ward a third of a pylon's capacity
    * each time. A machine in an overload it cannot leave is not stopped by this either.
    */
   private void quench(ServerLevel var1, List<WardPylonBlockEntity> var2, int var3) {
      int var4 = Integer.MAX_VALUE, var5 = Integer.MAX_VALUE, var6 = Integer.MIN_VALUE, var7 = Integer.MIN_VALUE;
      for (WardPylonBlockEntity var9 : var2) {
         var4 = Math.min(var4, var9.getBlockPos().getX());
         var5 = Math.min(var5, var9.getBlockPos().getZ());
         var6 = Math.max(var6, var9.getBlockPos().getX());
         var7 = Math.max(var7, var9.getBlockPos().getZ());
      }
      for (int var10 = var4 >> 4; var10 <= var6 >> 4; var10++) {
         for (int var11 = var5 >> 4; var11 <= var7 >> 4; var11++) {
            LevelChunk var12 = var1.getChunkSource().getChunkNow(var10, var11);
            if (var12 == null) {
               continue;
            }
            for (BlockEntity var14 : new ArrayList<>(var12.getBlockEntities().values())) {
               Vec3 var15 = Vec3.atCenterOf(var14.getBlockPos());
               String var16 = null;
               if ((var3 & Wards.RIFTS) != 0 && var14 instanceof RiftProjectorBlockEntity var17 && var17.getState() != RiftProjectorBlockEntity.State.IDLE
                  && var17.getState() != RiftProjectorBlockEntity.State.CLOSING && Wards.covers(var1, var15, Wards.RIFTS)) {
                  var17.linkInput(RiftChannels.OPEN, 15, 0, 100L);
                  var16 = "block.riftwalk.rift_projector";
               } else if ((var3 & Wards.RIFTS) != 0 && var14 instanceof RiftSpireBlockEntity var18
                  && (var18.getState() == RiftSpireBlockEntity.State.RUNUP || var18.getState() == RiftSpireBlockEntity.State.OPEN) && Wards.covers(var1, var15, Wards.RIFTS)) {
                  var18.linkInput(RiftChannels.OPEN, 15, 0, 100L);
                  var16 = "block.riftwalk.rift_spire";
               } else if ((var3 & Wards.RIFTS) != 0 && var14 instanceof RiftGateBlockEntity var21 && var21.wardCanStop() && Wards.covers(var1, var15, Wards.RIFTS)) {
                  var21.wardShut(var1);                                      // 2.161: sealed, then its link cut, by its own ordinary steps
                  var16 = "block.riftwalk.rift_gate";
               } else if ((var3 & Wards.TIME) != 0 && var14 instanceof RiftLoomBlockEntity var19 && var19.getState() != RiftLoomBlockEntity.State.OFF
                  && var19.getState() != RiftLoomBlockEntity.State.SPINDOWN && var19.getState() != RiftLoomBlockEntity.State.FAILED
                  && var19.getState() != RiftLoomBlockEntity.State.REST && Wards.covers(var1, var15, Wards.TIME)) {
                  var19.linkInput(RiftChannels.LOOM_ENGAGE, 15, 0, 100L);
                  var19.linkInput(RiftChannels.LOOM_SPIN, 15, 0, 100L);
                  var16 = "block.riftwalk.chrono_loom";
               } else if ((var3 & Wards.FIELDS) != 0 && var14 instanceof RiftDestabilizerBlockEntity var20 && var20.wardCanStop() && Wards.covers(var1, var15, Wards.FIELDS)) {
                  var20.linkInput(RiftChannels.IGNITE, 15, 0, 100L);        // its run switch thrown off
                  var16 = "block.riftwalk.rift_destabilizer";
               }
               if (var16 != null) {
                  this.hit(var15, 0.35F);
                  this.say(var1, "ui.riftwalk.ward.quenched", Component.translatable(var16));
                  var1.playSound(null, var14.getBlockPos(), ModSounds.WARD_ARC.get(), SoundSource.BLOCKS, 3.0F, 0.7F);
               }
            }
         }
      }
   }

   /** Would this awake pylon be within reach of the two it would stand between? */
   private boolean fits(List<WardPylonBlockEntity> var1, WardPylonBlockEntity var2) {
      List<WardPylonBlockEntity> var3 = new ArrayList<>();
      for (WardPylonBlockEntity var5 : var1) {
         if (var5 == var2 || var5.mode == WardPylonBlockEntity.IN || var5.mode == WardPylonBlockEntity.TRIPPED
            || var5.mode == WardPylonBlockEntity.AWAKE && !this.barred.contains(var5.getBlockPos())) {
            var3.add(var5);
         }
      }
      int var6 = var3.indexOf(var2);
      if (var3.size() < 2) {
         return true;
      }
      BlockPos var7 = var3.get(Math.floorMod(var6 - 1, var3.size())).getBlockPos(), var8 = var3.get((var6 + 1) % var3.size()).getBlockPos();
      return var2.getBlockPos().distSqr(var7) <= (double)GAP * GAP && var2.getBlockPos().distSqr(var8) <= (double)GAP * GAP;
   }

   /** Power gone, or a core's blast: no orderly shut-down. Every pylon in the ring drops out as in a trip (it is not counted as one). */
   private void cutOut(ServerLevel var1, List<WardPylonBlockEntity> var2, long var3) {
      boolean var5 = false;
      for (WardPylonBlockEntity var7 : var2) {
         if (var7.mode == WardPylonBlockEntity.IN) {
            var7.load = 0.0F;
            var7.layers = 0;
            var7.overAt = -1L;
            var7.set(WardPylonBlockEntity.TRIPPED, var3);
            var5 = true;
         }
      }
      if (var5) {
         var1.playSound(null, this.worldPosition.above(), ModSounds.WARD_TRIP.get(), SoundSource.BLOCKS, 4.0F, 0.9F);
      }
      this.shutDown();
   }

   /** A Temporal Core's blast reached the console. */
   public void knockOut(ServerLevel var1) {
      if (this.mainsOn) {
         this.cutOut(var1, this.pylons(var1), var1.getGameTime());
      }
   }

   private void shutDown() {
      this.mainsOn = false;
      this.linkWant = false;
      this.stopping = false;
      this.rifts = this.time = this.fields = this.intruders = false;
      this.intrudersLiveAt = Long.MAX_VALUE;
      this.barred.clear();
      this.sync();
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
      return RiftChannels.WARD;
   }

   public int linkOutput(LinkHost.Channel var1) {
      if (var1 == RiftChannels.WARD_ON) {
         return this.mainsOn ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_RING) {
         return this.closed ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_LIVE) {
         return this.level != null && this.liveLayers(this.level.getGameTime()) != 0 ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_LOAD) {
         return Math.min(15, Math.round(this.shownLoad * 15.0F));
      } else if (var1 == RiftChannels.FAULT) {
         return this.fault ? 15 : 0;
      } else if (var1 == RiftChannels.ENERGY) {
         return Math.round(15.0F * this.energy.getEnergyStored() / (float)CAPACITY);
      }
      return 0;
   }

   public int linkSwitch(LinkHost.Channel var1) {
      if (var1 == RiftChannels.WARD_MAINS) {
         return this.mainsOn && !this.stopping ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_RIFTS) {
         return this.rifts ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_TIME) {
         return this.time ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_FIELDS) {
         return this.fields ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_INTRUDERS) {
         return this.intruders ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_HOLD) {
         return this.holdOn ? 15 : 0;
      } else if (var1 == RiftChannels.WARD_STRENGTH) {
         return STRENGTH_AT[this.strength - 1];
      }
      return -1;
   }

   private static final int[] STRENGTH_AT = {0, 4, 8, 11, 15};

   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (!(this.level instanceof ServerLevel var6)) {
         return;
      }
      long var7 = var6.getGameTime();
      boolean var9 = var2 == 0 && var3 > 0, var10 = var3 > 0;
      if (var1 == RiftChannels.WARD_MAINS) {
         if (var10 && !this.mainsOn) {
            if (this.energy.getEnergyStored() < 200) {
               this.refuse(var6, "ui.riftwalk.ward.no_power");
            } else {
               this.mainsOn = true;
               this.stopping = false;
               this.deadTicks = 0;
               this.sync();
            }
         } else if (!var10 && this.mainsOn && !this.stopping) {
            this.stop();
         } else if (var10 && this.stopping) {
            this.refuse(var6, "ui.riftwalk.ward.stopping");
         }
      } else if (var1 == RiftChannels.WARD_LINK) {
         if (var9) {
            boolean var11 = false;
            boolean var12 = false;
            List<WardPylonBlockEntity> var13 = this.pylons(var6);
            List<WardPylonBlockEntity> var14 = new ArrayList<>();
            for (WardPylonBlockEntity var16 : var13) {
               var11 |= var16.mode == WardPylonBlockEntity.DEAD;
               if (var16.mode == WardPylonBlockEntity.AWAKE || var16.mode == WardPylonBlockEntity.IN) {
                  var14.add(var16);
               }
            }
            for (int var17 = 0; var17 < var14.size(); var17++) {
               var12 |= var14.get(var17).getBlockPos().distSqr(var14.get((var17 + 1) % var14.size()).getBlockPos()) > (double)GAP * GAP;
            }
            if (!this.mainsOn || this.stopping) {
               this.refuse(var6, "ui.riftwalk.ward.no_power");
            } else if (var11) {
               this.refuse(var6, "ui.riftwalk.ward.waking");
            } else if (var14.size() < 3) {
               this.refuse(var6, "ui.riftwalk.ward.need_three", var14.size());
            } else if (var12) {
               this.refuse(var6, "ui.riftwalk.ward.too_far");
            } else if (!this.linkWant) {
               this.linkWant = true;
               this.barred.clear();
               this.sync();
            }
         }
      } else if (var1 == RiftChannels.WARD_RIFTS || var1 == RiftChannels.WARD_TIME || var1 == RiftChannels.WARD_FIELDS || var1 == RiftChannels.WARD_INTRUDERS) {
         boolean var18 = var1 == RiftChannels.WARD_RIFTS ? this.rifts : (var1 == RiftChannels.WARD_TIME ? this.time : (var1 == RiftChannels.WARD_FIELDS ? this.fields : this.intruders));
         if (var10 == var18) {
            return;
         }
         if (var10 && !this.closed) {
            this.refuse(var6, this.mainsOn ? "ui.riftwalk.ward.ring_open" : "ui.riftwalk.ward.no_power");
            return;
         }
         int var19 = var1 == RiftChannels.WARD_RIFTS ? 0 : (var1 == RiftChannels.WARD_TIME ? 1 : (var1 == RiftChannels.WARD_FIELDS ? 2 : 3));
         if (var19 == 0) {
            this.rifts = var10;
         } else if (var19 == 1) {
            this.time = var10;
         } else if (var19 == 2) {
            this.fields = var10;
         } else {
            this.intruders = var10;
            // never live without its three seconds of warning
            this.intrudersLiveAt = var10 ? var7 + WARN : Long.MAX_VALUE;
            if (var10) {
               var6.playSound(null, this.worldPosition.above(), ModSounds.WARD_WARN.get(), SoundSource.BLOCKS, 4.0F, 1.0F);
            }
         }
         if (var10 && var19 != 3) {      // INTRUDERS has its note when it goes live, after the warning
            var6.playSound(null, this.worldPosition.above(), ModSounds.WARD_LAYER.get(), SoundSource.BLOCKS, 2.0F, new float[]{1.0F, 1.26F, 1.5F, 1.89F}[var19]);
         }
         this.sync();
      } else if (var1 == RiftChannels.WARD_STRENGTH) {
         int var20 = 1;
         for (int var21 = 1; var21 < 5; var21++) {
            if (var3 >= (STRENGTH_AT[var21 - 1] + STRENGTH_AT[var21] + 1) / 2) {
               var20 = var21 + 1;
            }
         }
         if (var20 != this.strength) {
            this.strength = var20;
            this.say(var6, "ui.riftwalk.ward.strength", var20);
            this.sync();
         }
      } else if (var1 == RiftChannels.WARD_HOLD) {
         if (var10 && !this.holdOn && !this.mainsOn) {
            this.refuse(var6, "ui.riftwalk.ward.no_power");
         } else if (var10 != this.holdOn) {
            this.holdOn = var10;
            var6.playSound(null, this.worldPosition.above(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1.2F, var10 ? 0.7F : 1.1F);
            this.say(var6, var10 ? "ui.riftwalk.ward.hold_on" : "ui.riftwalk.ward.hold_off");
            this.sync();
         }
      } else if (var1 == RiftChannels.WARD_RESET) {
         if (var9) {
            if (!this.mainsOn || this.stopping) {
               this.refuse(var6, "ui.riftwalk.ward.no_power");
               return;
            }
            boolean var22 = false;
            String var23 = null;
            long var25 = 0L;
            for (WardPylonBlockEntity var24 : this.pylons(var6)) {
               if (var24.mode == WardPylonBlockEntity.LOCKED) {
                  java.util.Arrays.fill(var24.tripAt, -1000000L);
                  var24.set(WardPylonBlockEntity.AWAKE, var7);
                  var22 = true;
               } else if (var24.mode == WardPylonBlockEntity.BURNT) {
                  if (this.holdOn) {
                     var23 = "ui.riftwalk.ward.reset_hold";
                  } else if (var7 - var24.modeAt < BURN_WAIT) {
                     var23 = var23 == null ? "ui.riftwalk.ward.cooling" : var23;
                     var25 = Math.max(var25, (BURN_WAIT - (var7 - var24.modeAt) + 19L) / 20L);
                  } else {
                     java.util.Arrays.fill(var24.tripAt, -1000000L);
                     var24.mendAt = var7;
                     var24.set(WardPylonBlockEntity.AWAKE, var7);
                     var22 = true;
                  }
               }
            }
            if (var22) {
               var6.playSound(null, this.worldPosition.above(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1.0F, 1.2F);
            }
            if (var23 != null) {
               this.refuse(var6, var23, var25);
            }
         }
      } else if (var1 == RiftChannels.ESTOP) {
         if (var9 && this.mainsOn) {
            this.stop();
            this.say(var6, "ui.riftwalk.ward.stopping");
         }
      }
   }

   /** The ordinary shut-down, the start-up backward: the layers off one by one (in the tick), the pylons out of the ring one by one, then MAINS. */
   private void stop() {
      this.stopping = true;
      if (!this.closed || !this.linkWant) {
         // no ward up: nothing to take down in turn
         this.linkWant = false;
         this.rifts = this.time = this.fields = this.intruders = false;
         this.intrudersLiveAt = Long.MAX_VALUE;
      }
      this.sync();
   }

   private void syncConsoles(ServerLevel var1) {
      String var2 = !this.mainsOn ? "MAINS OFF" : (this.stopping ? "SHUTTING DOWN" : (this.closed ? "RING CLOSED" : (this.linkWant ? "LINKING" : "READY TO LINK")));
      ConsoleSync.sync(var1, this.spot(0), this.worldPosition, "ward_console", Map.of("mains", this.mainsOn && !this.stopping ? 15 : 0, "hold", this.holdOn ? 15 : 0, "strength", STRENGTH_AT[this.strength - 1]),
         var2, "PYLONS " + this.shownIn + "/" + this.shownAll + "  STR " + this.strength, ConsoleSync.pct("POWER", this.linkOutput(RiftChannels.ENERGY)));
      ConsoleSync.sync(var1, this.spot(1), this.worldPosition, "ward_layers",
         Map.of("rifts", this.rifts ? 15 : 0, "time", this.time ? 15 : 0, "fields", this.fields ? 15 : 0, "intruders", this.intruders ? 15 : 0),
         this.closed ? "WARD UP" : "WARD DOWN", ConsoleSync.pct("LOAD", Math.min(15, Math.round(this.shownLoad * 15.0F))), this.holdOn ? "HOLD ON" : (this.fault ? "PYLON FAULT" : ""));
      com.riftwalk.compat.MachineLines.put(var1, this.worldPosition, "WARD", var2, "PYLONS " + this.shownIn + "/" + this.shownAll + "  STR " + this.strength,
         ConsoleSync.pct("POWER", this.linkOutput(RiftChannels.ENERGY)), this.closed ? "WARD UP" : "WARD DOWN",
         ConsoleSync.pct("LOAD", Math.min(15, Math.round(this.shownLoad * 15.0F))));
   }

   // ---- saving
   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putInt("Energy", this.energy.getEnergyStored());
      var1.putInt("Facing", this.facing.get2DDataValue());
      var1.putBoolean("Mains", this.mainsOn);
      var1.putBoolean("LinkWant", this.linkWant);
      var1.putBoolean("Stopping", this.stopping);
      var1.putBoolean("Hold", this.holdOn);
      var1.putBoolean("Rifts", this.rifts);
      var1.putBoolean("Time", this.time);
      var1.putBoolean("Fields", this.fields);
      var1.putBoolean("Intruders", this.intruders);
      var1.putLong("IntrudersLiveAt", this.intrudersLiveAt);
      var1.putInt("Strength", this.strength);
      var1.putBoolean("Closed", this.closed);
      var1.putBoolean("TestLink", this.testLink);
      long[] var3 = new long[this.roster.size()];
      for (int var4 = 0; var4 < var3.length; var4++) {
         var3[var4] = this.roster.get(var4).asLong();
      }
      var1.putLongArray("Roster", var3);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.energy.set(var1.getInt("Energy"));
      this.facing = Direction.from2DDataValue(var1.getInt("Facing"));
      this.mainsOn = var1.getBoolean("Mains");
      this.linkWant = var1.getBoolean("LinkWant");
      this.stopping = var1.getBoolean("Stopping");
      this.holdOn = var1.getBoolean("Hold");
      this.rifts = var1.getBoolean("Rifts");
      this.time = var1.getBoolean("Time");
      this.fields = var1.getBoolean("Fields");
      this.intruders = var1.getBoolean("Intruders");
      this.intrudersLiveAt = var1.contains("IntrudersLiveAt") ? var1.getLong("IntrudersLiveAt") : Long.MAX_VALUE;
      this.strength = Math.max(1, Math.min(5, var1.getInt("Strength")));
      this.closed = var1.getBoolean("Closed");
      this.testLink = var1.getBoolean("TestLink");
      this.roster.clear();
      for (long var6 : var1.getLongArray("Roster")) {
         this.roster.add(BlockPos.of(var6));
      }
   }
}
