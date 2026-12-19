package com.riftwalk.machine;

import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2.153: what one Ward Pylon is doing, as its console last told it. Everything the renderer draws comes from here:
 * the mode and when it began, the two neighbours its vanes point at, the layers on, the strength, the load.
 */
public class WardPylonBlockEntity extends BlockEntity {
   /** DEAD no power. AWAKE powered, out of the ring. IN linked. TRIPPED dropped out, will come back. LOCKED out until RESET. BURNT wrecked. */
   public static final int DEAD = 0, AWAKE = 1, IN = 2, TRIPPED = 3, LOCKED = 4, BURNT = 5;
   /** The link clip has 101 frames and runs at two a tick, so the sound (2.5 s) and the movement end together. */
   public static final int LINK_TICKS = 50;
   int mode;
   long modeAt = -100000L;
   float linkFrom;                // how far the link clip had got (0..100) when the mode last changed, so a change part-way carries on from there
   boolean wasIn;                 // AWAKE reached by a controlled unlink: the link clip runs backward
   @Nullable
   BlockPos n1, n2, console;
   int layers, strength = 1;
   float load;
   boolean hold;
   long hitAt = -100000L, warnUntil = -100000L;
   /** When it last tripped, newest first. All three inside the window and it trips again: locked out. */
   final long[] tripAt = {-1000000L, -1000000L, -1000000L};
   BlockPos cableTo;              // 2.159: the next pylon round the ring: a cable lies on the ground between the two feet
   /** 2.162: the veil. The middle of the ring this pylon is in (x, ground y, z) and how far its farthest pylon stands from it; 0 = none. */
   public double domeX, domeY, domeZ;
   public float domeR;
   boolean feeder;                // 2.159: the console's nearest pylon: the console's cable comes to this one
   boolean lit = true;            // LOCKED with the console's MAINS off: dark, but still locked out
   long mendAt = -100000L;        // RESET of a burnt pylon: the wreck is put right over two seconds
   long overAt = -1L;             // HOLD on and past 130%: when that began (it burns two seconds later)
   final java.util.List<BlockPos> body = new java.util.ArrayList<>();   // the unseen solid cells this pylon stood: its tower and its foot

   // ---- client only: what is on show, eased a little every tick so nothing comes on, goes off or turns in one frame
   public float curtain, curtainO;                                      // 2.161: the curtain of light under the lines, 0 (rolled up) to 1 (down to the ground)
   public float cable, cableO, feed, feedO, spin, spinO, spinRate;      // cables paid out 0..1; the crown's turn (radians) and its rate
   public Object cablePath, feedPath;                                   // the renderer's cached runs along the ground
   public float glow, glowO, holdK, holdKO, prong, prongO, yawLo = Mth.HALF_PI, yawLoO = Mth.HALF_PI, yawHi = -Mth.HALF_PI, yawHiO = -Mth.HALF_PI;
   public final float[] band = new float[4], bandO = new float[4], grade = new float[5], gradeO = new float[5], line = new float[2], lineO = new float[2];
   public final BlockPos[] shown = new BlockPos[2];
   private boolean eased;
   private int easedMode = -1;

   public WardPylonBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.WARD_PYLON.get(), var1, var2);
   }

   /** How far linked it shows now, 0..100: counted up from linkFrom while in the ring, down while out of it by a controlled unlink. */
   public float linkShown(float var1) {
      float var2 = Math.max(0.0F, var1);
      return switch (this.mode) {
         case IN -> Math.min(100.0F, this.linkFrom + 2.0F * var2);
         case AWAKE -> this.wasIn ? Math.max(0.0F, this.linkFrom - 2.0F * var2) : 0.0F;
         default -> 0.0F;
      };
   }

   void set(int var1, long var2) {
      float var4 = this.linkShown((float)(var2 - this.modeAt));
      this.linkFrom = var1 == IN || var1 == AWAKE && this.mode == IN ? var4 : 0.0F;
      this.wasIn = var1 == AWAKE && this.mode == IN;
      this.mode = var1;
      this.modeAt = var2;
      this.sync();
   }

   void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   /** The load and the last hit, to whoever is watching; not worth marking the chunk for saving. */
   void syncLoad() {
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 2);
      }
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putInt("Mode", this.mode);
      var1.putLong("ModeAt", this.modeAt);
      var1.putBoolean("WasIn", this.wasIn);
      var1.putFloat("LinkFrom", this.linkFrom);
      var1.putInt("Layers", this.layers);
      var1.putInt("Strength", this.strength);
      var1.putFloat("Load", this.load);
      var1.putBoolean("Hold", this.hold);
      var1.putLong("HitAt", this.hitAt);
      var1.putLong("WarnUntil", this.warnUntil);
      if (this.cableTo != null) {
         var1.putLong("CableTo", this.cableTo.asLong());
      }
      var1.putBoolean("Feeder", this.feeder);
      var1.putDouble("DomeX", this.domeX);
      var1.putDouble("DomeY", this.domeY);
      var1.putDouble("DomeZ", this.domeZ);
      var1.putFloat("DomeR", this.domeR);
      var1.putLongArray("TripAt", this.tripAt);
      var1.putBoolean("Lit", this.lit);
      var1.putLong("MendAt", this.mendAt);
      var1.putLong("OverAt", this.overAt);
      long[] var3 = new long[this.body.size()];
      for (int var4 = 0; var4 < var3.length; var4++) {
         var3[var4] = this.body.get(var4).asLong();
      }
      var1.putLongArray("Body", var3);
      if (this.n1 != null) {
         var1.putLong("N1", this.n1.asLong());
      }
      if (this.n2 != null) {
         var1.putLong("N2", this.n2.asLong());
      }
      if (this.console != null) {
         var1.putLong("Console", this.console.asLong());
      }
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.mode = var1.getInt("Mode");
      this.modeAt = var1.getLong("ModeAt");
      this.wasIn = var1.getBoolean("WasIn");
      this.linkFrom = var1.contains("LinkFrom") ? var1.getFloat("LinkFrom") : (this.wasIn ? 100.0F : 0.0F);
      this.layers = var1.getInt("Layers");
      this.strength = Math.max(1, var1.getInt("Strength"));
      this.load = var1.getFloat("Load");
      this.hold = var1.getBoolean("Hold");
      this.hitAt = var1.getLong("HitAt");
      this.warnUntil = var1.getLong("WarnUntil");
      this.cableTo = var1.contains("CableTo") ? BlockPos.of(var1.getLong("CableTo")) : null;
      this.feeder = var1.getBoolean("Feeder");
      this.domeX = var1.getDouble("DomeX");
      this.domeY = var1.getDouble("DomeY");
      this.domeZ = var1.getDouble("DomeZ");
      this.domeR = var1.getFloat("DomeR");
      long[] var3 = var1.getLongArray("TripAt");
      for (int var4 = 0; var4 < 3; var4++) {
         this.tripAt[var4] = var4 < var3.length ? var3[var4] : -1000000L;
      }
      this.lit = !var1.contains("Lit") || var1.getBoolean("Lit");
      this.mendAt = var1.contains("MendAt") ? var1.getLong("MendAt") : -100000L;
      this.overAt = var1.contains("OverAt") ? var1.getLong("OverAt") : -1L;
      this.body.clear();
      for (long var7 : var1.getLongArray("Body")) {
         this.body.add(BlockPos.of(var7));
      }
      this.n1 = var1.contains("N1") ? BlockPos.of(var1.getLong("N1")) : null;
      this.n2 = var1.contains("N2") ? BlockPos.of(var1.getLong("N2")) : null;
      this.console = var1.contains("Console") ? BlockPos.of(var1.getLong("Console")) : null;
   }

   public CompoundTag getUpdateTag(Provider var1) {
      return this.saveWithoutMetadata(var1);
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   // ---- for the renderer
   @Nullable
   public BlockPos console() {
      return this.console;
   }

   @Nullable
   public BlockPos cableTo() {
      return this.cableTo;
   }

   public boolean feeder() {
      return this.feeder && this.console != null;
   }

   public boolean lit() {
      return this.lit;
   }

   public long mendAt() {
      return this.mendAt;
   }

   /** Powered, as far as its lights go. */
   public boolean powered() {
      return this.mode != DEAD && this.mode != BURNT && (this.mode != LOCKED || this.lit);
   }

   /** The turn about Y that points a vane (it lies along +x) at a neighbour. */
   public static float bearing(BlockPos var0, BlockPos var1) {
      return (float)Math.atan2(-(var1.getZ() - var0.getZ()), var1.getX() - var0.getX());
   }

   private static float toward(float var0, float var1, float var2) {
      return var0 + Mth.clamp(var1 - var0, -var2, var2);
   }

   private static float turn(float var0, float var1, float var2) {
      return var0 + Mth.clamp(Mth.wrapDegrees((var1 - var0) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD, -var2, var2);
   }

   /**
    * Client, once a tick: move everything on show one step toward where the pylon's state says it should be. The
    * first tick after the pylon is loaded goes straight there (nothing replays when you come back to it).
    */
   // 0.3.7.15 (owner: "pylons need collision rework badly"): the pylon is solid where it is drawn, like the machines.
   // Its old unseen cells (a one-block column and a three-wide foot) take the drawn shape; the rest of what is drawn
   // (the shoulders, the arms, the crown) gets body blocks
   public ModelBody.Spec bodySpec() {
      return this.isRemoved() ? null : new ModelBody.Spec(this.worldPosition, "ward_pylon", 0);
   }

   @Override
   public void onLoad() {
      super.onLoad();
      ModelBody.track(this, this::bodySpec);
   }

   public void serverTick() {
      ModelBody.ensure(this, this.bodySpec(), null);
   }

   public void clientTick() {
      if (this.level == null) {
         return;
      }
      long var1 = this.level.getGameTime();
      boolean var3 = this.mode == IN, var4 = this.powered();
      float var5 = (float)(var1 - this.modeAt);
      float var6 = this.mode == IN || this.mode == AWAKE ? this.linkShown(var5) : 0.0F;
      boolean var7 = !this.eased;
      // 2.161 (owner: "i want the lines to curtain down and up"): with any layer on, a curtain is let down from the
      // lines to the ground; with the last layer off it is drawn up again.
      // 2.162 (owner: "curtain should look like this reaching the sky"): it also climbs from the lines to the sky and
      // closes over the ward, so the whole way takes five seconds each way (a second and a half with no ring to close over)
      this.curtainO = this.curtain;
      this.curtain = toward(this.curtain, var3 && this.layers != 0 ? 1.0F : 0.0F, var7 ? 9.0F : (this.domeR > 0.0F ? 0.01F : 0.033F));
      // cables are paid out over a couple of seconds when the console takes the pylon, and drawn in when it lets go
      this.cableO = this.cable;
      this.feedO = this.feed;
      this.cable = toward(this.cable, this.cableTo != null ? 1.0F : 0.0F, var7 ? 9.0F : 0.025F);
      this.feed = toward(this.feed, this.feeder() ? 1.0F : 0.0F, var7 ? 9.0F : 0.025F);
      // in the ring the crown turns: slowly, quicker at a higher STRENGTH, quicker still under load. It runs up and runs down
      this.spinO = this.spin;
      float var19 = var3 ? 0.035F + 0.012F * this.strength + 0.12F * Mth.clamp(this.load, 0.0F, 1.3F) : 0.0F;
      this.spinRate = toward(this.spinRate, var19, 0.004F);
      this.spin += this.spinRate;
      if (this.spin > Mth.TWO_PI * 64.0F) {
         this.spin -= Mth.TWO_PI * 64.0F;
         this.spinO -= Mth.TWO_PI * 64.0F;
      }
      this.glowO = this.glow;
      this.holdKO = this.holdK;
      this.prongO = this.prong;
      this.yawLoO = this.yawLo;
      this.yawHiO = this.yawHi;
      this.glow = toward(this.glow, var4 ? 1.0F : 0.0F, var7 ? 9.0F : 0.05F);
      this.holdK = toward(this.holdK, this.hold && this.mode != DEAD ? 1.0F : 0.0F, var7 ? 9.0F : 0.1F);
      this.prong = toward(this.prong, var3 && ((this.layers & Wards.INTRUDERS) != 0 || var1 < this.warnUntil) ? 1.0F : 0.0F, var7 ? 9.0F : 0.05F);
      for (int var8 = 0; var8 < 4; var8++) {
         this.bandO[var8] = this.band[var8];
         this.band[var8] = toward(this.band[var8], var3 && (this.layers & 1 << var8) != 0 ? 1.0F : 0.0F, var7 ? 9.0F : 0.07F);
      }
      // the grading rings come on from the bottom, one after another, and go off from the top
      for (int var9 = 0; var9 < 5; var9++) {
         this.gradeO[var9] = this.grade[var9];
         boolean var10 = var3 && var9 < this.strength;
         boolean var11 = var10 ? var9 == 0 || this.grade[var9 - 1] > 0.6F : var9 == 4 || this.grade[var9 + 1] < 0.4F;
         if (var11 || var7) {
            this.grade[var9] = toward(this.grade[var9], var10 ? 1.0F : 0.0F, var7 ? 9.0F : 0.12F);
         }
      }
      // the two lines: each is drawn to the neighbour it was last strung to. A new neighbour: draw the old one in, then string the new
      BlockPos[] var12 = {this.n1, this.n2 != null && this.n2.equals(this.n1) ? null : this.n2};
      boolean var13 = this.mode == IN || this.mode == AWAKE && this.wasIn || this.mode == TRIPPED || this.mode == LOCKED;
      for (int var14 = 0; var14 < 2; var14++) {
         this.lineO[var14] = this.line[var14];
         BlockPos var15 = var13 ? var12[var14] : null;
         if (var7) {
            this.shown[var14] = var15;
            this.line[var14] = var15 != null ? 1.0F : 0.0F;
         } else if (!java.util.Objects.equals(var15, this.shown[var14])) {
            this.line[var14] = this.shown[var14] == null ? 0.0F : toward(this.line[var14], 0.0F, 0.1F);
            if (this.line[var14] <= 0.0F) {
               this.shown[var14] = var15;
            }
         } else {
            this.line[var14] = toward(this.line[var14], var15 != null ? 1.0F : 0.0F, 0.04F);
         }
      }
      // the vanes: across the pylon until it is in the ring, then turned to whoever its lines are strung to.
      // A trip throws them half a radian (the clip does that); they are then let back to rest, so nothing jumps when it rejoins
      if (this.easedMode != this.mode && !var7) {
         if ((this.easedMode == TRIPPED || this.easedMode == LOCKED) && var5 < 4.0F) {
            this.yawLo += 0.5F;       // the clip's throw is gone with the mode: keep the vane where it stands
            this.yawHi -= 0.5F;
            this.yawLoO = this.yawLo;
            this.yawHiO = this.yawHi;
         }
      }
      this.easedMode = this.mode;
      float var16 = Mth.clamp((var6 - 30.0F) / 40.0F, 0.0F, 1.0F);
      var16 = var16 * var16 * (3.0F - 2.0F * var16);
      float var17 = Mth.HALF_PI, var18 = -Mth.HALF_PI;
      if (this.mode == TRIPPED || this.mode == LOCKED) {
         if (var5 < 40.0F) {
            var17 = this.yawLo;
            var18 = this.yawHi;
         } else {
            var17 -= 0.5F;
            var18 += 0.5F;
         }
      } else if (this.mode == BURNT) {
         var17 = this.yawLo;
         var18 = this.yawHi;
      } else {
         if (this.shown[0] != null) {
            var17 += Mth.wrapDegrees((bearing(this.worldPosition, this.shown[0]) - var17) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * var16;
         }
         if (this.shown[1] != null) {
            var18 += Mth.wrapDegrees((bearing(this.worldPosition, this.shown[1]) - var18) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * var16;
         }
      }
      this.yawLo = turn(this.yawLo, var17, var7 ? 9.0F : 0.1F);
      this.yawHi = turn(this.yawHi, var18, var7 ? 9.0F : 0.1F);
      if (var7) {
         this.glowO = this.glow;
         this.holdKO = this.holdK;
         this.prongO = this.prong;
         this.yawLoO = this.yawLo;
         this.yawHiO = this.yawHi;
         System.arraycopy(this.band, 0, this.bandO, 0, 4);
         System.arraycopy(this.grade, 0, this.gradeO, 0, 5);
         System.arraycopy(this.line, 0, this.lineO, 0, 2);
         this.cableO = this.cable;
         this.feedO = this.feed;
         this.curtainO = this.curtain;
         this.eased = true;
      }
      com.riftwalk.client.ClientHooks.wardHum(this);
   }

   public int mode() {
      return this.mode;
   }

   public long modeAt() {
      return this.modeAt;
   }

   public boolean wasIn() {
      return this.wasIn;
   }

   @Nullable
   public BlockPos n1() {
      return this.n1;
   }

   @Nullable
   public BlockPos n2() {
      return this.n2;
   }

   public int layers() {
      return this.layers;
   }

   public int strength() {
      return this.strength;
   }

   public float load() {
      return this.load;
   }

   public boolean hold() {
      return this.hold;
   }

   public long hitAt() {
      return this.hitAt;
   }

   public long warnUntil() {
      return this.warnUntil;
   }
}
