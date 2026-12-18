package com.riftwalk.machine;

import com.riftwalk.registry.ModBlocks;
import com.riftwalk.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/**
 * 2.140: the Courier Bay. Slots 0-8 are the outbox (fed from the top and sides), 9-17 the inbox (emptied from below).
 * A dispatch takes everything in the outbox, sends it up the Spire's beam, and it lands in the destination bay's inbox
 * a few seconds later. The Spire's tear must be open; a strained beam scatters the parcel round the destination.
 */
public class RiftCourierBlockEntity extends BaseContainerBlockEntity implements WorldlyContainer, LinkHost {
   static final int[] OUT = {0, 1, 2, 3, 4, 5, 6, 7, 8};
   static final int[] IN = {9, 10, 11, 12, 13, 14, 15, 16, 17};
   private static final int SPIRE_REACH = 14;
   NonNullList<ItemStack> items = NonNullList.withSize(18, ItemStack.EMPTY);
   @Nullable
   GlobalPos dest;
   // 2.150: the launch tube the bay forms into on its 7 x 7 platform (sequence, power, structure, consoles)
   public final CourierTube tube = new CourierTube(this);
   private boolean powered;
   private boolean forceSend;
   private long launchedAt = Long.MIN_VALUE;
   @Nullable
   private BlockPos consolePos;
   private boolean consoleTried;
   private int consoleRev;
   private boolean pedestal;
   boolean auto;
   // 2.149: the network. A bay has a name of its own; the screen lists every other bay by name
   private String bayName = "";
   // what the screen shows (worked out on the server, sent to the client when it changes)
   private String destName = "", destFar = "", why = "";
   private int flight = -1, inbound = -1;
   private String shown = "";
   private String testName = "";
   private boolean testRequest;

   // ---- Create: funnels, chutes, packagers and the rest of its logistics. Whatever side they touch, they put into the
   // outbox and take from the inbox. (Vanilla hoppers keep the sided rule: in from the top and sides, out from below.)
   private final net.neoforged.neoforge.items.IItemHandler handler = new net.neoforged.neoforge.items.IItemHandler() {
      public int getSlots() {
         return 18;
      }

      public ItemStack getStackInSlot(int slot) {
         return RiftCourierBlockEntity.this.items.get(slot);
      }

      public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
         if (stack.isEmpty() || slot < 0 || slot >= 9 || !RiftCourierBlockEntity.this.tube.chamber.isEmpty()) {
            return stack;          // (2.150, review A1) nothing new into the outbox while a canister is in the breech
         }
         ItemStack have = RiftCourierBlockEntity.this.items.get(slot);
         int limit = Math.min(64, stack.getMaxStackSize());
         if (!have.isEmpty() && (!ItemStack.isSameItemSameComponents(have, stack) || have.getCount() >= limit)) {
            return stack;
         }
         int move = Math.min(stack.getCount(), limit - have.getCount());
         if (!simulate) {
            if (have.isEmpty()) {
               RiftCourierBlockEntity.this.items.set(slot, stack.copyWithCount(move));
            } else {
               have.grow(move);
            }
            RiftCourierBlockEntity.this.setChanged();
         }
         return move >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - move);
      }

      public ItemStack extractItem(int slot, int amount, boolean simulate) {
         if (slot < 9 || slot >= 18 || amount <= 0) {
            return ItemStack.EMPTY;
         }
         ItemStack have = RiftCourierBlockEntity.this.items.get(slot);
         if (have.isEmpty()) {
            return ItemStack.EMPTY;
         }
         int move = Math.min(amount, have.getCount());
         ItemStack out = have.copyWithCount(move);
         if (!simulate) {
            have.shrink(move);
            if (have.isEmpty()) {
               RiftCourierBlockEntity.this.items.set(slot, ItemStack.EMPTY);
            }
            RiftCourierBlockEntity.this.setChanged();
         }
         return out;
      }

      public int getSlotLimit(int slot) {
         return 64;
      }

      public boolean isItemValid(int slot, ItemStack stack) {
         return slot < 9;
      }
   };

   public net.neoforged.neoforge.items.IItemHandler handler() {
      return this.handler;
   }

   // ---- the bay's own console (2.141)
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
      return RiftChannels.COURIER_BAY;
   }

   public boolean outboxOpen() {
      return this.tube.chamber.isEmpty();
   }

   boolean inboxHasItems() {
      for (int var1 : IN) {
         if (!this.items.get(var1).isEmpty()) {
            return true;
         }
      }
      return false;
   }

   void syncNow() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   boolean outboxHasItems() {
      for (int var1 : OUT) {
         if (!this.items.get(var1).isEmpty()) {
            return true;
         }
      }
      return false;
   }

   public int linkOutput(LinkHost.Channel var1) {
      if (!(this.level instanceof ServerLevel var2)) {
         return 0;
      }
      int var9 = this.tube.output(var2, var1);
      if (var9 >= 0) {
         return var9;
      }
      if (var1 == RiftChannels.COURIER_FLIGHT) {
         // 2.150 (review D11): this bay's own parcel in the air. (It was also on for a parcel waiting to come in, which can now wait for ever: that is INBOUND.)
         return this.launchedAt != Long.MIN_VALUE ? 15 : 0;
      } else if (var1 == RiftChannels.COURIER_INBOX) {
         for (int var4 : IN) {
            if (!this.items.get(var4).isEmpty()) {
               return 15;
            }
         }
      }
      return 0;
   }

   public void linkInput(LinkHost.Channel var1, int var2, int var3, long var4) {
      if (!(this.level instanceof ServerLevel var6)) {
         return;
      }
      if (var1 == RiftChannels.COURIER_NEXT || var1 == RiftChannels.COURIER_PREV) {
         if (var2 == 0 && var3 > 0) {
            this.stepDestination(null, var1 == RiftChannels.COURIER_NEXT ? 1 : -1);
         }
      } else if (var1 == RiftChannels.COURIER_AUTO) {
         if (var3 > 0 != this.auto) {
            this.auto = var3 > 0;
            this.syncNow();
         }
      } else {
         this.tube.input(var6, var1, var2, var3);
      }
   }

   @Override
   public int linkSwitch(LinkHost.Channel var1) {
      return this.tube.switchAt(var1);
   }

   /** 2.150: the consoles stand on the tube's desk now. A console (and pedestal) stood beside the bay by 2.141 to 2.149 goes. */
   void dropOldConsole(ServerLevel var1) {
      if (this.consolePos != null) {
         this.removeConsole(var1);
         this.setChanged();
      }
   }

   /** The side the operator's desk stands on (the side the placer stood on). Only while the tube is not formed. */
   public void placeConsole(ServerLevel var1, @Nullable Direction var2) {
      this.consoleTried = true;
      if (var2 != null && var2.getAxis().isHorizontal() && !this.tube.formed) {
         this.tube.deskSide = var2;
         this.setChanged();
      }
      this.tube.checkStructure(var1);
   }

   /** Is this block the bay's console or the pedestal under it? (Neither may be mined: review A1, B16.) */
   public static boolean isConsoleSpot(Level var0, BlockPos var1) {
      for (int var2 = -2; var2 <= 2; var2++) {
         for (int var3 = -2; var3 <= 2; var3++) {
            if (var0.getBlockEntity(var1.offset(var2, -1, var3)) instanceof RiftCourierBlockEntity var4 && var4.tube.isConsole(var1)) {
               return true;
            }
         }
      }
      return false;
   }

   private void removeConsole(ServerLevel var1) {
      if (this.consolePos != null && com.riftwalk.compat.controlling.ControllingConsoles.isConsole(var1.getBlockState(this.consolePos))) {
         var1.removeBlock(this.consolePos, false);
      }
      if (this.consolePos != null && this.pedestal && (ModBlocks.isPedestal(var1.getBlockState(this.consolePos.below())) || var1.getBlockState(this.consolePos.below()).is(ModBlocks.RIFT_FRAME.get()))) {
         var1.removeBlock(this.consolePos.below(), false);
      }
      this.pedestal = false;
      this.consolePos = null;
      com.riftwalk.compat.create.CreateHook.dropLinks(var1, this.worldPosition);
   }

   public void onLoad() {
      super.onLoad();
      if (this.level != null) {
         CourierTube.track(this.level, this.worldPosition, true);
         ModelBody.track(this, this::bodySpec);
      }
   }

   /** 0.3.7.9: where the launch tube's model stands, for the blocks that make it solid (null: not formed). */
   public ModelBody.Spec bodySpec() {
      return this.tube.formed() ? new ModelBody.Spec(this.worldPosition, "courier_tube", Math.round(-this.tube.deskSide().toYRot())) : null;
   }

   public void setRemoved() {
      super.setRemoved();
      if (this.level != null) {
         CourierTube.track(this.level, this.worldPosition, false);
      }
   }

   public void onChunkUnloaded() {
      super.onChunkUnloaded();
      if (this.level instanceof ServerLevel var1) {
         com.riftwalk.compat.create.CreateHook.dropLinks(var1, this.worldPosition);
      }
   }

   public RiftCourierBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.RIFT_COURIER.get(), var1, var2);
   }

   // ---- container
   protected Component getDefaultName() {
      return Component.translatable("block.riftwalk.rift_courier");
   }

   protected NonNullList<ItemStack> getItems() {
      return this.items;
   }

   protected void setItems(NonNullList<ItemStack> var1) {
      this.items = var1;
   }

   protected AbstractContainerMenu createMenu(int var1, Inventory var2) {
      return new RiftCourierMenu(var1, var2, this, this.worldPosition, List.of());
   }

   public int getContainerSize() {
      return 18;
   }

   public int[] getSlotsForFace(Direction var1) {
      return var1 == Direction.DOWN ? IN : OUT;
   }

   public boolean canPlaceItemThroughFace(int var1, ItemStack var2, @Nullable Direction var3) {
      return var1 < 9 && this.tube.chamber.isEmpty();
   }

   public boolean canTakeItemThroughFace(int var1, ItemStack var2, Direction var3) {
      return var1 >= 9;
   }

   // ---- network
   GlobalPos me() {
      return GlobalPos.of(this.level.dimension(), this.worldPosition);
   }

   private String label() {
      if (!this.bayName.isEmpty()) {
         return this.bayName;
      }
      return this.hasCustomName() ? this.getCustomName().getString() : "Bay " + this.worldPosition.getX() + ", " + this.worldPosition.getZ();
   }

   public String bayName() {
      return this.level != null && this.level.isClientSide ? this.bayName : this.label();
   }

   public String destName() {
      return this.destName;
   }

   public String destFar() {
      return this.destFar;
   }

   public String why() {
      return this.why;
   }

   public int flight() {
      return this.flight;
   }

   public int inbound() {
      return this.inbound;
   }

   public boolean auto() {
      return this.auto;
   }

   @Nullable
   public GlobalPos dest() {
      return this.dest;
   }

   /** Every other bay, nearest first (other dimensions last): what the screen lists. */
   public List<CourierNetwork.Bay> others(ServerLevel var1) {
      GlobalPos var2 = this.me();
      List<CourierNetwork.Bay> var3 = new ArrayList<>();
      for (CourierNetwork.Bay var5 : CourierNetwork.of(var1.getServer()).bays()) {
         if (!var5.at().equals(var2)) {
            var3.add(var5);
         }
      }
      var3.sort(Comparator.comparingDouble((CourierNetwork.Bay b) -> (b.at().dimension().equals(var2.dimension()) ? 0.0 : 1.0E12) + b.at().pos().distSqr(var2.pos())));
      return var3;
   }

   public String farTo(GlobalPos var1) {
      return this.far(var1);
   }

   /** Name this bay. Names are kept different across the network (a number is added to a clash). */
   public void rename(ServerLevel var1, String var2) {
      String var3 = var2.strip();
      if (var3.length() > 24) {
         var3 = var3.substring(0, 24).strip();
      }
      if (var3.isEmpty() || var3.equals(this.label())) {
         return;
      }
      GlobalPos var4 = this.me();
      String var5 = var3;
      for (int var6 = 2; var6 < 100; var6++) {
         boolean var7 = false;
         for (CourierNetwork.Bay var9 : CourierNetwork.of(var1.getServer()).bays()) {
            var7 |= !var9.at().equals(var4) && var9.name().equalsIgnoreCase(var5);
         }
         if (!var7) {
            break;
         }
         var5 = var3 + " " + var6;
      }
      this.bayName = var5;
      this.enrol(var1);
      this.setChanged();
      var1.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.0F);
   }

   public void setDestination(ServerLevel var1, GlobalPos var2) {
      if (var2.equals(this.me()) || CourierNetwork.of(var1.getServer()).bay(var2) == null) {
         return;
      }
      this.dest = var2;
      this.setChanged();
      var1.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
   }

   public void setAuto(boolean var1) {
      if (var1 != this.auto) {
         this.auto = var1;
         this.setChanged();
      }
   }

   /**
    * 2.149: the other way round. Asks the chosen bay to send what is in ITS outbox here. That bay has to be loaded,
    * and it sends by its own rules (it needs a Spire tear to carry the parcel, like any send).
    */
   public void request(ServerLevel var1, @Nullable ServerPlayer var2) {
      this.request(var1, var2, false);
   }

   private void request(ServerLevel var1, @Nullable ServerPlayer var2, boolean force) {
      if (this.dest == null || CourierNetwork.of(var1.getServer()).bay(this.dest) == null) {
         this.tell(var1, var2, Component.translatable("ui.riftwalk.courier.no_dest"));
         return;
      }
      ServerLevel var3 = var1.getServer().getLevel(this.dest.dimension());
      if (var3 == null || !var3.isLoaded(this.dest.pos()) || !(var3.getBlockEntity(this.dest.pos()) instanceof RiftCourierBlockEntity var4)) {
         this.tell(var1, var2, Component.translatable("ui.riftwalk.courier.far_asleep"));
         var1.playSound(null, this.worldPosition, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
         return;
      }
      String var5 = var4.tube.runOnce(var3, this.me(), force);
      if (var5 != null) {
         this.tell(var1, var2, Component.translatable(var5.equals("ui.riftwalk.courier.empty") ? "ui.riftwalk.courier.far_empty" : (var5.equals("ui.riftwalk.courier.no_power") || var5.equals("ui.riftwalk.courier.unformed") || var5.equals("ui.riftwalk.courier.busy") ? "ui.riftwalk.courier.far_busy" : var5)));
         var1.playSound(null, this.worldPosition, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
         return;
      }
      this.tell(var1, var2, Component.translatable("ui.riftwalk.courier.requested", var4.label()));
      var1.playSound(null, this.worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.0F, 1.4F);
   }

   /** Keep the screen's facts current: sent to clients only when one of them changes. */
   private void refreshShown(ServerLevel var1) {
      CourierNetwork var2 = CourierNetwork.of(var1.getServer());
      CourierNetwork.Bay var3 = this.dest != null ? var2.bay(this.dest) : null;
      String var4 = var3 != null ? var3.name() : "";
      String var5 = var3 != null ? this.far(var3.at()) : "";
      // "" when one whole send can start now; otherwise a few words on what the tube is doing or what is missing
      String var6 = this.tube.stage() == CourierTube.Stage.IDLE && this.outboxHasItems() && this.tube.routeBlocker(var1) == null
         ? (this.tube.energy().getEnergyStored() >= CourierTube.CHARGE_COST ? null : "NO POWER FOR A CHARGE") : this.tube.readout(var1);
      long var7 = var2.nextFor(this.me(), var1.getServer().overworld().getGameTime());
      int var9 = this.launchedAt != Long.MIN_VALUE ? 1 : -1;
      int var10 = var7 < 0L ? -1 : (int)((var7 + 19L) / 20L);
      String var11 = this.label() + "|" + var4 + "|" + var5 + "|" + var6 + "|" + var9 + "|" + var10 + "|" + this.auto + "|" + this.outboxHasItems() + this.inboxHasItems()
         + "|" + this.tube.energy().getEnergyStored() / 20000;
      if (!var11.equals(this.shown)) {
         this.shown = var11;
         this.destName = var4;
         this.destFar = var5;
         this.why = var6 == null ? "" : var6;
         this.flight = var9;
         this.inbound = var10;
         var1.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = new CompoundTag();
      var2.putString("BayName", this.label());
      var2.putString("DestName", this.destName);
      var2.putString("DestFar", this.destFar);
      var2.putString("Why", this.why);
      var2.putInt("Flight", this.flight);
      var2.putInt("Inbound", this.inbound);
      var2.putBoolean("Auto", this.auto);
      var2.putBoolean("Shown", true);
      this.tube.saveShown(var2);
      return var2;
   }

   public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
      return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
   }

   public void enrol(ServerLevel var1) {
      CourierNetwork.of(var1.getServer()).register(this.me(), this.label());
   }

   public void resign(ServerLevel var1) {
      // 2.149 (review A3): parcels on their way here land on the ground where the bay stood
      for (ItemStack var3 : CourierNetwork.of(var1.getServer()).takeParcels(this.me())) {
         net.minecraft.world.Containers.dropItemStack(var1, this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.5, this.worldPosition.getZ() + 0.5, var3);
      }
      CourierNetwork.of(var1.getServer()).unregister(this.me());
      this.tube.spill(var1);
      this.removeConsole(var1);
   }

   void tell(ServerLevel var1, @Nullable ServerPlayer var2, Component var3) {
      if (var2 != null) {
         TimeBubble.bar(var2, var3);
         return;
      }
      Vec3 var4 = Vec3.atCenterOf(this.worldPosition);
      for (ServerPlayer var6 : var1.players()) {
         if (var6.distanceToSqr(var4) < 24.0 * 24.0) {
            TimeBubble.bar(var6, var3);
         }
      }
   }

   public void cycleDestination(ServerPlayer var1) {
      this.stepDestination(var1, 1);
   }

   public void stepDestination(@Nullable ServerPlayer var1, int step) {
      ServerLevel var2 = (ServerLevel)this.level;
      CourierNetwork var3 = CourierNetwork.of(var2.getServer());
      this.enrol(var2);
      GlobalPos var4 = this.me();
      List<CourierNetwork.Bay> var5 = new ArrayList<>();
      for (CourierNetwork.Bay var7 : var3.bays()) {
         if (!var7.at().equals(var4)) {
            var5.add(var7);
         }
      }
      if (var5.isEmpty()) {
         this.dest = null;
         this.tell(var2, var1, Component.translatable("ui.riftwalk.courier.no_bays"));
         return;
      }
      var5.sort(Comparator.comparingDouble((CourierNetwork.Bay b) -> (b.at().dimension().equals(var4.dimension()) ? 0.0 : 1.0E12) + b.at().pos().distSqr(var4.pos())));
      int var6 = -1;
      for (int var8 = 0; var8 < var5.size(); var8++) {
         if (var5.get(var8).at().equals(this.dest)) {
            var6 = var8;
         }
      }
      CourierNetwork.Bay var9 = var5.get(var6 < 0 ? 0 : Math.floorMod(var6 + step, var5.size()));
      this.dest = var9.at();
      this.syncNow();
      var2.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
      this.tell(var2, var1, Component.translatable("ui.riftwalk.courier.dest", var9.name(), this.far(var9.at())));
   }

   private String far(GlobalPos var1) {
      if (!var1.dimension().equals(this.level.dimension())) {
         return var1.dimension().location().getPath();
      }
      return (int)Math.sqrt(var1.pos().distSqr(this.worldPosition)) + " m";
   }

   /** The formed Spire this bay belongs to: the nearest one within reach, or null. */
   @Nullable
   /**
    * 2.147: the Spire that carries this bay's parcels. A bay does not need a Spire of its own: any formed Spire loaded
    * in the same dimension will do, the nearest with an open tear first. (It used to need one within 14 blocks.)
    */
   public RiftSpireBlockEntity spire() {
      if (!(this.level instanceof ServerLevel var1)) {
         return null;
      }
      RiftSpireBlockEntity var2 = this.nearSpire();
      if (var2 != null && var2.getState() == RiftSpireBlockEntity.State.OPEN && !var2.overloading()) {
         return var2;
      }
      RiftSpireBlockEntity var3 = RiftSpireBlockEntity.nearestLoaded(var1, this.worldPosition);
      return var3 != null ? var3 : var2;
   }

   /** The Spire this bay stands beside, if it stands beside one (for the parcel's flight to the beam, and the Spire's own SEND button). */
   public RiftSpireBlockEntity nearSpire() {
      if (!(this.level instanceof ServerLevel var1)) {
         return null;
      }
      RiftSpireBlockEntity var2 = null;
      double var3 = (double)SPIRE_REACH * SPIRE_REACH;
      int var5 = this.worldPosition.getX(), var6 = this.worldPosition.getZ();
      for (int var7 = (var5 - SPIRE_REACH) >> 4; var7 <= (var5 + SPIRE_REACH) >> 4; var7++) {
         for (int var8 = (var6 - SPIRE_REACH) >> 4; var8 <= (var6 + SPIRE_REACH) >> 4; var8++) {
            LevelChunk var9 = var1.getChunkSource().getChunkNow(var7, var8);
            if (var9 == null) {
               continue;
            }
            for (BlockEntity var11 : var9.getBlockEntities().values()) {
               if (var11 instanceof RiftSpireBlockEntity var12 && var12.isFormed()) {
                  double var13 = var11.getBlockPos().getX() - var5, var15 = var11.getBlockPos().getZ() - var6;
                  double var17 = var13 * var13 + var15 * var15;
                  if (var17 <= var3 && Math.abs(var11.getBlockPos().getY() - this.worldPosition.getY()) <= 8) {
                     var3 = var17;
                     var2 = var12;
                  }
               }
            }
         }
      }
      return var2;
   }

   public void redstone(ServerLevel var1, boolean var2) {
      if (var2 && !this.powered) {
         this.dispatch(var1, null, false, true);
      }
      if (var2 != this.powered) {
         this.powered = var2;
         this.setChanged();
      }
   }

   /** Send the outbox. Returns true if a parcel left. */
   public boolean dispatch(ServerLevel var1, @Nullable ServerPlayer var2, boolean var3) {
      return this.dispatch(var1, var2, var3, false);
   }

   /** One whole send by itself (the screen's SEND, a redstone pulse, the test hook). quiet: no line when it cannot. */
   public boolean dispatch(ServerLevel var1, @Nullable ServerPlayer var2, boolean var3, boolean quiet) {
      this.enrol(var1);
      String var6 = this.tube.runOnce(var1, null, var3);
      if (var6 != null) {
         if (!quiet) {
            this.tell(var1, var2, Component.translatable(var6));
            var1.playSound(null, this.worldPosition, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
         }
         return false;
      }
      return true;
   }

   Vec3 beamFoot(@Nullable RiftSpireBlockEntity var1) {
      return var1 != null ? Vec3.atBottomCenterOf(var1.getBlockPos()) : Vec3.atBottomCenterOf(this.worldPosition);
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftCourierBlockEntity var3) {
      ServerLevel var4 = (ServerLevel)var0;
      ModelBody.ensure(var3, var3.bodySpec(), null);
      long var5 = var4.getGameTime();
      if (var3.forceSend) {
         var3.forceSend = false;
         var3.dispatch(var4, null, true);
      }
      if (!var3.testName.isEmpty()) {
         var3.rename(var4, var3.testName);
         var3.testName = "";
      }
      if (var3.testRequest) {
         var3.testRequest = false;
         var3.request(var4, null, true);
      }
      com.riftwalk.compat.create.CreateHook.links(var4, var3, "courier");
      if (var5 % 10L == 6L) {
         var3.refreshShown(var4);
      }
      if (var3.launchedAt != Long.MIN_VALUE && var5 - var3.launchedAt > 60L) {
         var3.launchedAt = Long.MIN_VALUE;
      }
      if (var5 % 200L == 0L) {
         var3.enrol(var4);
      }
      // 2.150: the launch tube does the sending and the catching. A bay without its platform does neither: parcels for
      // it wait in the rift until it is built
      var3.tube.tick(var4, var5);
      if (!var3.tube.formed && var3.consolePos != null && var5 % 40L == 17L) {
         var3.dropOldConsole(var4);
      }
   }

   /** Would these stacks all go into the inbox as it stands? */
   boolean fits(List<ItemStack> var1) {
      List<ItemStack> var2 = new ArrayList<>();
      for (int var3 : IN) {
         var2.add(this.items.get(var3).copy());
      }
      for (ItemStack var5 : var1) {
         int var6 = var5.getCount();
         for (int var7 = 0; var7 < var2.size() && var6 > 0; var7++) {
            ItemStack var8 = var2.get(var7);
            if (var8.isEmpty()) {
               ItemStack var9 = var5.copyWithCount(var6);
               var2.set(var7, var9);
               var6 = 0;
            } else if (ItemStack.isSameItemSameComponents(var8, var5) && var8.getCount() < var8.getMaxStackSize()) {
               int var10 = Math.min(var6, var8.getMaxStackSize() - var8.getCount());
               var8.grow(var10);
               var6 -= var10;
            }
         }
         if (var6 > 0) {
            return false;
         }
      }
      return true;
   }

   /** Put what has arrived into the inbox; what does not fit is left on the IN cradle's side of the bay. */
   void shelve(ServerLevel var1, List<ItemStack> var2) {
      BlockPos var4 = this.worldPosition;
      for (ItemStack var13 : var2) {
         ItemStack var14 = var13.copy();
         for (int var15 : IN) {
            if (var14.isEmpty()) {
               break;
            }
            ItemStack var16 = this.items.get(var15);
            if (var16.isEmpty()) {
               this.items.set(var15, var14);
               var14 = ItemStack.EMPTY;
            } else if (ItemStack.isSameItemSameComponents(var16, var14) && var16.getCount() < var16.getMaxStackSize()) {
               int var17 = Math.min(var14.getCount(), var16.getMaxStackSize() - var16.getCount());
               var16.grow(var17);
               var14.shrink(var17);
            }
         }
         if (!var14.isEmpty()) {
            BlockPos var19 = var4.offset(CourierTube.turn(3, 1, 1, this.tube.deskSide));
            ItemEntity var18 = new ItemEntity(var1, var19.getX() + 0.5, var19.getY() + 0.2, var19.getZ() + 0.5, var14);
            var18.setDefaultPickUpDelay();
            var1.addFreshEntity(var18);
         }
      }
      this.syncNow();
   }

   /** Hand a parcel to the network. Returns the flight time in ticks. */
   int launch(ServerLevel var1, List<ItemStack> var7, @Nullable GlobalPos var2, boolean var11) {
      if (var2 == null || var7.isEmpty()) {
         return 0;
      }
      long var12 = var1.getServer().overworld().getGameTime();
      double var14 = var2.dimension().equals(var1.dimension()) ? Math.sqrt(var2.pos().distSqr(this.worldPosition)) : 4000.0;
      long var16 = 80L + Math.min(160L, (long)(var14 / 25.0));
      CourierNetwork.of(var1.getServer()).send(new CourierNetwork.Parcel(var2, var7, var12 + var16, var11));
      this.launchedAt = var1.getGameTime();
      this.setChanged();
      return (int)var16;
   }

   void land(ServerLevel var1, CourierNetwork.Parcel var2, Vec3 var3) {
      BlockPos var4 = this.worldPosition;
      if (var2.scatter()) {
         // the beam was strained: the parcel bursts overhead and rains down round the tower
         for (ItemStack var6 : var2.items()) {
            double var7 = var1.random.nextDouble() * Math.PI * 2.0, var9 = 3.0 + var1.random.nextDouble() * 9.0;
            ItemEntity var11 = new ItemEntity(var1, var3.x + Math.cos(var7) * var9, var3.y + 18.0 + var1.random.nextDouble() * 6.0, var3.z + Math.sin(var7) * var9, var6.copy());
            var11.setDefaultPickUpDelay();
            var1.addFreshEntity(var11);
         }
         var1.playSound(null, var3.x, var3.y + 18.0, var3.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 3.0F, 0.6F);
         var1.sendParticles(ParticleTypes.FIREWORK, var3.x, var3.y + 20.0, var3.z, 60, 1.0, 1.0, 1.0, 0.25);
         this.tell(var1, null, Component.translatable("ui.riftwalk.courier.scattered"));
         return;
      }
      this.shelve(var1, var2.items());
      this.tell(var1, null, Component.translatable("ui.riftwalk.courier.arrived"));
   }

   // ---- saving
   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      ContainerHelper.saveAllItems(var1, this.items, var2);
      var1.putBoolean("Powered", this.powered);
      var1.putBoolean("Auto", this.auto);
      var1.putString("BayName", this.bayName);
      this.tube.save(var1, var2);
      var1.putBoolean("ConsoleTried", this.consoleTried);
      var1.putInt("ConsoleRev", this.consoleRev);
      var1.putBoolean("Pedestal", this.pedestal);
      if (this.consolePos != null) {
         var1.putLong("ConsolePos", this.consolePos.asLong());
      }
      if (this.dest != null) {
         var1.putString("DestDim", this.dest.dimension().location().toString());
         var1.putLong("DestPos", this.dest.pos().asLong());
      }
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.items = NonNullList.withSize(18, ItemStack.EMPTY);
      ContainerHelper.loadAllItems(var1, this.items, var2);
      this.powered = var1.getBoolean("Powered");
      this.auto = var1.getBoolean("Auto");
      this.bayName = var1.getString("BayName");
      if (var1.getBoolean("Shown")) {
         // the client's copy: the facts for the screen
         this.destName = var1.getString("DestName");
         this.destFar = var1.getString("DestFar");
         this.why = var1.getString("Why");
         this.flight = var1.getInt("Flight");
         this.inbound = var1.getInt("Inbound");
         this.tube.loadShown(var1);
         return;
      }
      this.tube.load(var1, var2);
      this.consoleTried = var1.getBoolean("ConsoleTried");
      this.consoleRev = var1.getInt("ConsoleRev");
      this.pedestal = var1.getBoolean("Pedestal");
      this.consolePos = var1.contains("ConsolePos") ? BlockPos.of(var1.getLong("ConsolePos")) : null;
      this.dest = var1.contains("DestDim")
         ? GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(var1.getString("DestDim"))), BlockPos.of(var1.getLong("DestPos")))
         : null;
      // operators only (it takes a /data command): send regardless of the Spire's state. Used by the automated test.
      this.forceSend = var1.getBoolean("ForceSend");
      this.testName = var1.getString("TestName");
      this.testRequest = var1.getBoolean("TestRequest");
   }
}
