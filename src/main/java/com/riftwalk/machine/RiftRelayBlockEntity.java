package com.riftwalk.machine;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.compat.MachineLines;
import com.riftwalk.compat.create.CreateHook;
import com.riftwalk.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

/** 2.170: a Rift Relay: which machine it is bound to, and its tick (see RiftRelayBlock). */
public class RiftRelayBlockEntity extends BlockEntity {
   /** The relays keep their machines' chunks loaded. Tickets left from before a restart are dropped; relays put theirs back. */
   public static final TicketController TICKETS = new TicketController(RiftWalkMod.id("relay"), (level, helper) -> {
      for (BlockPos owner : new java.util.ArrayList<>(helper.getBlockTickets().keySet())) {
         helper.removeAllTickets(owner);
      }
   });

   @Nullable
   private ResourceKey<Level> dim;
   @Nullable
   private BlockPos machine;
   private String kind = "";
   /** Where the chunk ticket is held (level and chunk), so it can be let go. */
   @Nullable
   private ResourceKey<Level> ticketDim;
   private long ticketChunk = Long.MIN_VALUE;

   public RiftRelayBlockEntity(BlockPos p, BlockState s) {
      super(ModBlockEntities.RIFT_RELAY.get(), p, s);
   }

   @EventBusSubscriber(modid = "riftwalk", bus = EventBusSubscriber.Bus.MOD)
   public static final class Events {
      @SubscribeEvent
      public static void tickets(RegisterTicketControllersEvent e) {
         e.register(TICKETS);
      }
   }

   @Nullable
   public BlockPos machinePos() {
      return this.machine;
   }

   @Nullable
   public ResourceKey<Level> machineDim() {
      return this.dim;
   }

   public String kind() {
      return this.kind;
   }

   @Nullable
   public ServerLevel machineLevel() {
      if (this.dim == null || this.level == null || this.level.getServer() == null) {
         return null;
      }
      return this.level.getServer().getLevel(this.dim);
   }

   /** The bound machine, if its chunk is loaded and it is whole. */
   @Nullable
   public LinkHost host() {
      ServerLevel ml = this.machineLevel();
      if (ml == null || this.machine == null || !ml.isLoaded(this.machine)) {
         return null;
      }
      return ml.getBlockEntity(this.machine) instanceof LinkHost h && h.linkAlive() ? h : null;
   }

   /** A tuned shard used on the relay: bind it to that machine. */
   public void bind(ServerPlayer player, ItemStack shard) {
      CustomData cd = shard.get(DataComponents.CUSTOM_DATA);
      if (cd == null) {
         return;
      }
      CompoundTag t = cd.copyTag();
      if (!t.contains("RiftMachine")) {
         return;
      }
      this.bindTo(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("RiftDim"))), BlockPos.of(t.getLong("RiftMachine")), t.getString("RiftKind"));
      this.level.playSound(null, this.worldPosition, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.1F);
      TimeBubble.bar(player, Component.translatable("ui.riftwalk.relay.bound", this.title(), this.where()));
   }

   public void bindTo(ResourceKey<Level> d, BlockPos m, String k) {
      if (this.level instanceof ServerLevel sl) {
         this.release(sl);
      }
      this.dim = d;
      this.machine = m.immutable();
      this.kind = k;
      this.setChanged();
   }

   private String title() {
      ServerLevel ml = this.machineLevel();
      String[] lines = ml == null || this.machine == null ? new String[0] : MachineLines.get(ml, this.machine);
      return lines.length > 0 ? lines[0] : this.kind.toUpperCase(java.util.Locale.ROOT);
   }

   private String where() {
      if (this.machine == null || this.dim == null) {
         return "";
      }
      if (this.level != null && this.dim.equals(this.level.dimension())) {
         return (int)Math.sqrt(this.machine.distSqr(this.worldPosition)) + " m";
      }
      return this.dim.location().getPath();
   }

   /** Right-click with an empty hand: what it is bound to, and whether it hears it. */
   public void tell(ServerPlayer player) {
      if (this.machine == null) {
         TimeBubble.bar(player, Component.translatable("ui.riftwalk.relay.unbound"));
      } else {
         TimeBubble.bar(player, Component.translatable(this.host() != null ? "ui.riftwalk.relay.live" : "ui.riftwalk.relay.silent", this.title(), this.where()));
      }
   }

   public static void serverTick(Level l, BlockPos p, BlockState s, RiftRelayBlockEntity be) {
      if (!(l instanceof ServerLevel sl)) {
         return;
      }
      ServerLevel ml = be.machineLevel();
      boolean live = false;
      if (ml != null && be.machine != null) {
         be.holdChunk(ml);
         LinkHost h = be.host();
         if (h != null) {
            CreateHook.relay(sl, p, ml, h, be.kind);
            live = true;
         } else {
            CreateHook.unrelay(sl, p);
         }
      }
      if (s.getValue(RiftRelayBlock.LIT) != live && l.getGameTime() % 10L == 0L) {
         l.setBlock(p, s.setValue(RiftRelayBlock.LIT, live), 3);
      }
   }

   /** Keep the machine's chunk loaded (and ticking) while this relay stands and is loaded. */
   private void holdChunk(ServerLevel ml) {
      long chunk = ChunkPos.asLong(this.machine);
      if (chunk == this.ticketChunk && ml.dimension().equals(this.ticketDim)) {
         return;
      }
      if (this.level instanceof ServerLevel sl) {
         this.dropTicket(sl);
      }
      ChunkPos cp = new ChunkPos(this.machine);
      TICKETS.forceChunk(ml, this.worldPosition, cp.x, cp.z, true, true);
      this.ticketChunk = chunk;
      this.ticketDim = ml.dimension();
   }

   private void dropTicket(ServerLevel sl) {
      if (this.ticketDim != null && this.ticketChunk != Long.MIN_VALUE && sl.getServer() != null) {
         ServerLevel tl = sl.getServer().getLevel(this.ticketDim);
         if (tl != null) {
            ChunkPos cp = new ChunkPos(this.ticketChunk);
            TICKETS.forceChunk(tl, this.worldPosition, cp.x, cp.z, false, true);
         }
      }
      this.ticketDim = null;
      this.ticketChunk = Long.MIN_VALUE;
   }

   /** Unbound, broken or unloaded: links off the network, the machine's chunk let go. */
   public void release(ServerLevel sl) {
      CreateHook.unrelay(sl, this.worldPosition);
      this.dropTicket(sl);
   }

   @Override
   public void setRemoved() {
      if (this.level instanceof ServerLevel sl) {
         CreateHook.unrelay(sl, this.worldPosition);
      }
      super.setRemoved();
   }

   @Override
   protected void saveAdditional(CompoundTag t, Provider r) {
      super.saveAdditional(t, r);
      if (this.machine != null && this.dim != null) {
         t.putLong("BoundPos", this.machine.asLong());
         t.putString("BoundDim", this.dim.location().toString());
         t.putString("Kind", this.kind);
      }
   }

   @Override
   protected void loadAdditional(CompoundTag t, Provider r) {
      super.loadAdditional(t, r);
      if (t.contains("BoundPos")) {
         BlockPos m = BlockPos.of(t.getLong("BoundPos"));
         ResourceKey<Level> d = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("BoundDim")));
         String k = t.getString("Kind");
         if (!m.equals(this.machine) || !d.equals(this.dim) || !k.equals(this.kind)) {
            if (this.level instanceof ServerLevel sl) {
               this.release(sl);
            }
            this.machine = m;
            this.dim = d;
            this.kind = k;
         }
      }
      if (t.contains("TestStamp") && this.level instanceof ServerLevel) {
         // the start-up test's hook: stamp the console beside (or above) with one of the machine's designs
         for (net.minecraft.core.Direction d : new net.minecraft.core.Direction[]{net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.WEST,
            net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.UP}) {
            BlockPos at = this.worldPosition.relative(d);
            if (com.riftwalk.compat.controlling.ControllingConsoles.isConsole(this.level.getBlockState(at))) {
               com.riftwalk.compat.controlling.RemoteConsoles.stamp((ServerLevel)this.level, at, this, t.getString("TestStamp"));
               break;
            }
         }
      }
   }
}
