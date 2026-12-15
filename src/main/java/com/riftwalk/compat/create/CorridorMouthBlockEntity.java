package com.riftwalk.compat.create;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 2.164 (owner: "gate needs to have a visual of the opening and the exit in the dimension where the trains go"):
 * a lane's end in the rift corridor shows the same rift as an open Rift Gate, standing in the plane where the train
 * comes out of it or goes into it. While the gates of its line are not both open it closes to a glowing seam.
 */
public class CorridorMouthBlockEntity extends BlockEntity {
   /** Server: are both gates of this lane's line open? Sent to the client. */
   boolean open;
   /** 2.166: the lane's line runs between two supersized gates: the rift is drawn that size. */
   public boolean big;
   /** Client: eased 0 (a seam) to 1 (open); and how fast it is moving (the embers follow it). */
   public float openK, openKO, moveK, moveKO;
   private boolean eased;

   public CorridorMouthBlockEntity(BlockPos pos, BlockState state) {
      super(CreateCompat.MOUTH_BE.get(), pos, state);
   }

   /** The west mouth (x 0) faces east, into its lane; the east mouth faces west. */
   public boolean west() {
      return this.worldPosition.getX() <= 0;
   }

   /** 0.3.7.0: the side rift in a walkway's wall (it stands off the lane's middle line), drawn small, facing the walk. */
   public boolean side() {
      return Math.floorMod(this.worldPosition.getZ(), RiftGateTracks.LANE_GAP) != RiftGateTracks.LANE_GAP / 2;
   }

   void serverTick() {
      if (!(this.level instanceof ServerLevel level) || level.getGameTime() % 10L != (this.worldPosition.asLong() & 7L)) {
         return;
      }
      GateLines.Line line = GateLines.get(level.getServer()).byLane(RiftGateTracks.laneOf(this.worldPosition));
      // 2.172: a walkway's rifts stand open while it is there
      WalkLanes.Lane walk = line == null ? WalkLanes.get(level.getServer()).byLane(RiftGateTracks.laneOf(this.worldPosition)) : null;
      boolean now = line != null ? RiftGateTracks.lineOpen(level.getServer(), line) : walk != null;
      boolean big = line != null ? line.big() : walk != null && walk.big();
      if (this.side()) {
         // open while either gate of the walkway has a train line in the corridor
         now = walk != null && !RiftGateTracks.sideLines(level.getServer(), walk).isEmpty();
         big = false;
      }
      if (now != this.open || big != this.big) {
         this.open = now;
         this.big = big;
         this.setChanged();
         level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   void clientTick() {
      float to = this.open ? 1.0F : 0.0F;
      if (!this.eased) {
         this.openK = this.openKO = to;
         this.eased = true;
         return;
      }
      this.openKO = this.openK;
      this.moveKO = this.moveK;
      // as long as the gates take to open and to seal (twelve seconds), but the seam is struck first
      float step = 1.0F / 140.0F;
      this.openK = Math.abs(to - this.openK) <= step ? to : this.openK + Math.signum(to - this.openK) * step;
      this.moveK = Mth.clamp(this.moveK + (this.openK != this.openKO ? 0.1F : -0.05F), 0.0F, 1.0F);
   }

   @Override
   protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.saveAdditional(tag, registries);
      tag.putBoolean("Open", this.open);
      tag.putBoolean("Big", this.big);
   }

   @Override
   protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
      super.loadAdditional(tag, registries);
      this.open = tag.getBoolean("Open");
      this.big = tag.getBoolean("Big");
   }

   @Override
   public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
      CompoundTag tag = new CompoundTag();
      tag.putBoolean("Open", this.open);
      tag.putBoolean("Big", this.big);
      return tag;
   }

   @Override
   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }
}
