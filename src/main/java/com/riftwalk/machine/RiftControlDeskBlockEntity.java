package com.riftwalk.machine;

import com.riftwalk.compat.controlling.ControllingConsoles;
import com.riftwalk.compat.controlling.PanelPart;
import com.riftwalk.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 2.148: what a Rift Control Desk knows: which console design it is, which machine it works, and the state of every
 * part on it. Switches the machine reports (through ConsoleSync, the same call that keeps the add-on's consoles in
 * step) always show the machine's real position; the rest (knobs) remember what they were last set to. Lamps and
 * meters read the machine's outputs. The values are only worked out while somebody has the screen open.
 */
public class RiftControlDeskBlockEntity extends BlockEntity implements MenuProvider {
   private String design = "";
   private String title = "";
   @Nullable
   private BlockPos controller;
   /** 2.170: the machine's dimension, for a desk in a control room (null: this desk's own). */
   @javax.annotation.Nullable
   private net.minecraft.resources.ResourceKey<Level> controllerDim;
   private List<PanelPart> parts = List.of();
   private int[] values = new int[0];
   private String[] lines = new String[0];
   private final Map<String, Integer> own = new HashMap<>();
   private final Map<String, Integer> truth = new HashMap<>();
   private final Map<String, Long> onSince = new HashMap<>();
   private boolean dirty;
   private int pendingFlip = -1, pendingGuard = -1;
   public int watchers;

   public RiftControlDeskBlockEntity(BlockPos var1, BlockState var2) {
      super(ModBlockEntities.RIFT_CONTROL_DESK.get(), var1, var2);
   }

   public String design() {
      return this.design;
   }

   public String title() {
      return this.title;
   }

   public List<PanelPart> parts() {
      return this.parts;
   }

   public int value(int var1) {
      return var1 >= 0 && var1 < this.values.length ? this.values[var1] : 0;
   }

   public String[] lines() {
      return this.lines;
   }

   /** Called by the machine when it stands or keeps this desk. */
   public void set(String var1, BlockPos var2) {
      this.set(var1, var2, null);
   }

   /** 2.170: a control-room copy: the machine may be in another dimension, at any distance. */
   public void set(String var1, BlockPos var2, @javax.annotation.Nullable net.minecraft.resources.ResourceKey<Level> var3) {
      if (var3 != null && this.level != null && var3.equals(this.level.dimension())) {
         var3 = null;
      }
      if (!java.util.Objects.equals(var3, this.controllerDim)) {
         this.controllerDim = var3;
         this.parts = new ArrayList<>();
      }
      if (!var1.equals(this.design) || !var2.equals(this.controller) || this.parts.isEmpty()) {
         this.design = var1;
         this.controller = var2.immutable();
         this.loadParts();
         this.sync();
      }
   }

   private void loadParts() {
      if (this.level == null || this.level.isClientSide || this.controller == null || this.design.isEmpty()) {
         return;
      }
      Level var9 = this.machineLevel();
      if (var9 == null) {
         return;
      }
      this.parts = ControllingConsoles.parts(var9, this.controller, this.design);
      this.title = ControllingConsoles.title(var9, this.controller, this.design);
      this.values = new int[this.parts.size()];
      this.dirty = true;       // 2.149 (review D2): a desk whose readings are all zero was never sent its parts
   }

   /** The machine's own report of where its switches stand, and what its display says. */
   public void report(Map<String, Integer> var1, String... var2) {
      for (Map.Entry<String, Integer> var4 : var1.entrySet()) {
         // 2.173: the machines report notched settings as the notch (for the selectors); the desk keeps its 0 to 15
         int var5 = var4.getValue();
         if (var4.getKey().equals("field") && var5 >= 0 && var5 <= 4) {
            var5 = new int[]{0, 4, 8, 11, 15}[var5];
         } else if ((var4.getKey().equals("drive") || var4.getKey().equals("mode")) && var5 >= 0 && var5 <= 2) {
            var5 = new int[]{0, 8, 15}[var5];
         }
         if (!Integer.valueOf(var5).equals(this.truth.put(var4.getKey(), var5))) {
            this.dirty = true;
         }
      }
      if (!Arrays.equals(var2, this.lines)) {
         this.lines = var2.clone();
         this.dirty = true;
      }
   }

   @Nullable
   private LinkHost host() {
      Level var2 = this.machineLevel();
      return var2 != null && this.controller != null && var2.isLoaded(this.controller) && var2.getBlockEntity(this.controller) instanceof LinkHost var1 && var1.linkAlive()
         ? var1
         : null;
   }

   /** The level the machine is in: this desk's own, or (a control-room copy) another dimension's. */
   @javax.annotation.Nullable
   private Level machineLevel() {
      if (this.controllerDim == null || this.level == null) {
         return this.level;
      }
      return this.level.getServer() == null ? null : this.level.getServer().getLevel(this.controllerDim);
   }

   @Nullable
   private static LinkHost.Channel channel(LinkHost var0, String var1) {
      for (LinkHost.Channel var3 : var0.linkChannels()) {
         if (var3.key().equals(var1)) {
            return var3;
         }
      }
      return null;
   }

   private int current(PanelPart var1) {
      Integer var2 = this.truth.get(var1.id());
      if (var2 != null) {
         return var2;
      }
      // 2.149 (review B1, B3): switches the machine does not report through ConsoleSync (the breakers' TRIP, the
      // Lance's KEY) are asked for directly, so they cannot show a position the machine is not in
      LinkHost var3 = this.host();
      if (var3 != null && !var1.channel().isEmpty()) {
         LinkHost.Channel var4 = channel(var3, var1.channel());
         int var5 = var4 != null ? var3.linkSwitch(var4) : -1;
         if (var5 >= 0) {
            return var5;
         }
      }
      return this.own.getOrDefault(var1.id(), 0);
   }

   /** Knobs whose machine has three positions (it reports 0, 7 or 8, 15): one click is one position. */
   private static final java.util.Set<String> NOTCHED = java.util.Set.of("throttle", "drive", "mode");

   /** Work out every part's value now and send them if anything changed. */
   public void refresh() {
      if (this.parts.isEmpty()) {
         this.loadParts();
      }
      LinkHost var1 = this.host();
      int[] var2 = new int[this.parts.size()];
      for (int var3 = 0; var3 < var2.length; var3++) {
         PanelPart var4 = this.parts.get(var3);
         if (var4.isInput()) {
            var2[var3] = var4.isButton() ? 0 : this.current(var4);
         } else if (var1 != null && !var4.channel().isEmpty()) {
            LinkHost.Channel var5 = channel(var1, var4.channel());
            var2[var3] = var5 != null ? Math.max(0, Math.min(15, var1.linkOutput(var5))) : 0;
            // 0.3.7.11 (owner: the breaker's "open and close light will activate if the breaker's off, but it won't
            // turn on either of them if the breaker is closed"): a lamp marked Inverted (the red CLOSED) is lit while
            // its channel is quiet. Only Create Controlling's own part did that; the built-in desk lit both together
            if (var4.inverted() && var5 != null) {
               var2[var3] = var2[var3] > 0 ? 0 : 15;
            }
         }
      }
      if (!Arrays.equals(var2, this.values) || this.dirty) {
         this.values = var2;
         this.dirty = false;
         this.sync();
      }
   }

   /** A click on a part in the screen (or the start-up test's hook). value is only used by knobs. */
   public void press(int var1, int var2) {
      LinkHost var3 = this.host();
      if (var3 == null || var1 < 0 || var1 >= this.parts.size() || !(this.level instanceof ServerLevel var4)) {
         return;
      }
      PanelPart var5 = this.parts.get(var1);
      LinkHost.Channel var6 = channel(var3, var5.channel());
      if (var6 == null || !var6.input()) {
         return;
      }
      long var7 = var4.getGameTime();
      if (var5.isButton()) {
         var4.playSound(null, this.worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 0.7F);
         var3.linkInput(var6, 0, 15, 0L);
         var3.linkInput(var6, 15, 0, 10L);
      } else {
         int var9 = this.current(var5);
         int var10 = var5.isSwitch() ? (var9 > 0 ? 0 : 15) : Math.max(0, Math.min(15, var2));
         if (!var5.isSwitch() && (var5.id().equals("strength") || var5.id().equals("field")) && var10 != var9) {
            // 2.153: the Ward Console's STRENGTH has five positions (0, 4, 8, 11, 15). 2.161: so has the Rift Gate's FIELD
            int[] var22 = {0, 4, 8, 11, 15};
            int var23 = 0;
            for (int var24 = 0; var24 < 5; var24++) {
               if (Math.abs(var22[var24] - var9) < Math.abs(var22[var23] - var9)) {
                  var23 = var24;
               }
            }
            var10 = var22[Math.max(0, Math.min(4, var23 + (var10 > var9 ? 1 : -1)))];
         } else if (!var5.isSwitch() && NOTCHED.contains(var5.id()) && var10 != var9) {
            // 2.149 (review B4): a single step of sixteen did not change the machine's position, so its next report
            // put the knob straight back. A click now goes to the next position
            int var20 = var9 < 5 ? 0 : (var9 < 11 ? 1 : 2);
            int var21 = Math.max(0, Math.min(2, var20 + (var10 > var9 ? 1 : -1)));
            var10 = var21 == 0 ? 0 : (var21 == 1 ? 8 : 15);
         }
         if (var10 == var9) {
            return;
         }
         var4.playSound(null, this.worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, var10 > 0 ? 1.2F : 0.8F);
         long var11 = 0L;
         if (var9 == 0) {
            this.onSince.put(var5.id(), var7);
         } else if (var10 == 0) {
            var11 = var7 - this.onSince.getOrDefault(var5.id(), var7 - 100L);
         }
         this.own.put(var5.id(), var10);
         if (this.truth.containsKey(var5.id())) {
            // shown at once; the machine's next report puts it back if it refused
            this.truth.put(var5.id(), var10);
         }
         if (var5.id().equals("field")) {
            // 2.173: the gate takes FIELD as its notch (0 to 4); the desk turns its knob in 0 to 15
            var3.linkInput(var6, RiftChannels.field5(var9 == 4 ? 5 : var9), RiftChannels.field5(var10 == 4 ? 5 : var10), var11);
         } else {
            var3.linkInput(var6, var9, var10, var11);
         }
         this.setChanged();
      }
      this.dirty = true;
      this.refresh();
   }

   public static void serverTick(Level var0, BlockPos var1, BlockState var2, RiftControlDeskBlockEntity var3) {
      if (var3.pendingFlip >= 0 || var3.pendingGuard >= 0) {
         // the start-up test's hooks: set every plain switch, or every guarded switch, on this desk
         var3.refresh();
         for (int var4 = 0; var4 < var3.parts.size(); var4++) {
            PanelPart var5 = var3.parts.get(var4);
            int var6 = var5.type().equals("toggle_switch") || var5.type().equals("latching_button") || var5.type().equals("riftwalk:breaker_handle") || var5.type().equals("riftwalk:knife_switch") || var5.type().equals("knife_switch") || var5.type().equals("key_switch") ? var3.pendingFlip : (var5.type().equals("covered_switch") ? var3.pendingGuard : -1);
            if (var6 >= 0 && (var3.current(var5) > 0) != (var6 > 0)) {
               var3.press(var4, 0);
            }
         }
         var3.pendingFlip = -1;
         var3.pendingGuard = -1;
      }
      if (var3.watchers > 0 && var0.getGameTime() % 4L == 0L || var3.dirty && var3.watchers > 0) {
         var3.refresh();
      }
   }

   // ---- menu
   public Component getDisplayName() {
      return Component.literal(this.title.isEmpty() ? "Rift Control Desk" : this.title);
   }

   public AbstractContainerMenu createMenu(int var1, Inventory var2, Player var3) {
      return new RiftControlDeskMenu(var1, var2, this.worldPosition, this);
   }

   // ---- saving and sync
   private void sync() {
      this.setChanged();
      if (this.level != null && !this.level.isClientSide) {
         this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
      }
   }

   public CompoundTag getUpdateTag(Provider var1) {
      CompoundTag var2 = this.saveWithoutMetadata(var1);
      ListTag var3 = new ListTag();
      for (PanelPart var5 : this.parts) {
         var3.add(var5.save());
      }
      var2.put("Parts", var3);
      var2.putIntArray("Values", this.values);
      ListTag var6 = new ListTag();
      for (String var8 : this.lines) {
         var6.add(StringTag.valueOf(var8));
      }
      var2.put("Lines", var6);
      var2.putString("Title", this.title);
      return var2;
   }

   public Packet<ClientGamePacketListener> getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   protected void saveAdditional(CompoundTag var1, Provider var2) {
      super.saveAdditional(var1, var2);
      var1.putString("Design", this.design);
      if (this.controller != null) {
         var1.putLong("Controller", this.controller.asLong());
      }
      if (this.controllerDim != null) {
         var1.putString("ControllerDim", this.controllerDim.location().toString());
      }
      CompoundTag var3 = new CompoundTag();
      for (Map.Entry<String, Integer> var5 : this.own.entrySet()) {
         var3.putInt(var5.getKey(), var5.getValue());
      }
      var1.put("Own", var3);
   }

   protected void loadAdditional(CompoundTag var1, Provider var2) {
      super.loadAdditional(var1, var2);
      this.design = var1.getString("Design");
      this.controller = var1.contains("Controller") ? BlockPos.of(var1.getLong("Controller")) : null;
      this.controllerDim = var1.contains("ControllerDim")
         ? net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(var1.getString("ControllerDim")))
         : null;
      this.own.clear();
      CompoundTag var3 = var1.getCompound("Own");
      for (String var5 : var3.getAllKeys()) {
         this.own.put(var5, var3.getInt(var5));
      }
      if (var1.contains("Parts")) {
         ListTag var6 = var1.getList("Parts", 10);
         List<PanelPart> var7 = new ArrayList<>();
         for (int var8 = 0; var8 < var6.size(); var8++) {
            var7.add(PanelPart.load(var6.getCompound(var8)));
         }
         this.parts = var7;
         this.values = var1.getIntArray("Values");
         ListTag var9 = var1.getList("Lines", 8);
         this.lines = new String[var9.size()];
         for (int var10 = 0; var10 < this.lines.length; var10++) {
            this.lines[var10] = var9.getString(var10);
         }
         this.title = var1.getString("Title");
      }
      if (var1.contains("TestFlip")) {
         this.pendingFlip = var1.getBoolean("TestFlip") ? 15 : 0;
      }
      if (var1.contains("TestGuard")) {
         this.pendingGuard = var1.getBoolean("TestGuard") ? 15 : 0;
      }
   }
}
