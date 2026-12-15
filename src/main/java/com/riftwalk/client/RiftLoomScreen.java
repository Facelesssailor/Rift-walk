package com.riftwalk.client;

import com.riftwalk.machine.RiftLoomBlockEntity;
import com.riftwalk.machine.RiftLoomMenu;
import com.riftwalk.network.LoomActionPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** 2.142: the Chrono Loom's screen: what it is doing, its core, and who it does not freeze. */
public class RiftLoomScreen extends AbstractContainerScreen<RiftLoomMenu> {
   private static final int ROWS = 8;
   private final List<Button> rows = new ArrayList<>();
   private final List<UUID> rowIds = new ArrayList<>();
   private final List<String> rowNames = new ArrayList<>();
   private Button eject;
   private String shown = "";

   public RiftLoomScreen(RiftLoomMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.imageWidth = 220;
      this.imageHeight = 210;
   }

   private RiftLoomBlockEntity be() {
      return this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.menu.getPos()) instanceof RiftLoomBlockEntity var1 ? var1 : null;
   }

   protected void init() {
      super.init();
      this.rows.clear();
      for (int var1 = 0; var1 < ROWS; var1++) {
         int var2 = var1;
         Button var3 = Button.builder(Component.empty(), var2x -> this.clickRow(var2)).bounds(this.leftPos + 12, this.topPos + 74 + var1 * 15, 196, 14).build();
         this.rows.add(this.addRenderableWidget(var3));
      }
      this.eject = this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.loom.gui.eject"), var1x -> PacketDistributor.sendToServer(new LoomActionPayload(this.menu.getPos(), LoomActionPayload.EJECT_CORE, new UUID(0L, 0L), "")))
            .bounds(this.leftPos + 138, this.topPos + 30, 70, 14)
            .build()
      );
      this.shown = "";
   }

   private void clickRow(int var1) {
      if (var1 < this.rowIds.size()) {
         PacketDistributor.sendToServer(new LoomActionPayload(this.menu.getPos(), LoomActionPayload.TOGGLE_ALLOW, this.rowIds.get(var1), this.rowNames.get(var1)));
      }
   }

   /** Everyone online, then anyone allowed who is not online, each with a tick if the Loom leaves them alone. */
   private void refresh(RiftLoomBlockEntity var1) {
      LinkedHashMap<UUID, String> var2 = new LinkedHashMap<>();
      if (Minecraft.getInstance().getConnection() != null) {
         for (PlayerInfo var4 : Minecraft.getInstance().getConnection().getOnlinePlayers()) {
            var2.put(var4.getProfile().getId(), var4.getProfile().getName());
         }
      }
      for (Map.Entry<UUID, String> var6 : var1.allowed().entrySet()) {
         var2.putIfAbsent(var6.getKey(), var6.getValue());
      }
      StringBuilder var7 = new StringBuilder();
      for (Map.Entry<UUID, String> var9 : var2.entrySet()) {
         var7.append(var9.getKey()).append(var1.allowed().containsKey(var9.getKey())).append(';');
      }
      if (var7.toString().equals(this.shown)) {
         return;
      }
      this.shown = var7.toString();
      this.rowIds.clear();
      this.rowNames.clear();
      int var10 = 0;
      for (Map.Entry<UUID, String> var12 : var2.entrySet()) {
         if (var10 >= ROWS) {
            break;
         }
         this.rowIds.add(var12.getKey());
         this.rowNames.add(var12.getValue());
         Button var13 = this.rows.get(var10);
         var13.visible = true;
         var13.setMessage(Component.literal((var1.allowed().containsKey(var12.getKey()) ? "[x] " : "[  ] ") + var12.getValue()));
         var10++;
      }
      for (; var10 < ROWS; var10++) {
         this.rows.get(var10).visible = false;
      }
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      RiftLoomBlockEntity var5 = this.be();
      if (var5 != null) {
         this.refresh(var5);
         this.eject.active = var5.coreLife() > 0 && var5.getState() != RiftLoomBlockEntity.State.ENGAGED && var5.getState() != RiftLoomBlockEntity.State.WEAVING;
      }
      super.render(var1, var2, var3, var4);
      this.renderTooltip(var1, var2, var3);
   }

   protected void renderBg(GuiGraphics var1, float var2, int var3, int var4) {
      int var5 = this.leftPos, var6 = this.topPos;
      var1.fill(var5, var6, var5 + this.imageWidth, var6 + this.imageHeight, 0xF0181A22);
      var1.fill(var5 + 1, var6 + 1, var5 + this.imageWidth - 1, var6 + 2, 0xFFE0E4EC);
      var1.fill(var5 + 1, var6 + 16, var5 + this.imageWidth - 1, var6 + 17, 0xFFE88C34);
   }

   protected void renderLabels(GuiGraphics var1, int var2, int var3) {
      var1.drawString(this.font, this.title, 8, 5, 0xFFFFFF, false);
      RiftLoomBlockEntity var4 = this.be();
      if (var4 == null) {
         return;
      }
      String var5 = var4.mode() == 0 ? "STOP" : (var4.mode() == 1 ? "SLOW" : "RACE");
      var1.drawString(this.font, Component.translatable("ui.riftwalk.loom.gui.state", var4.getState().name() + (var4.safetyOff() ? "  (SAFETY OFF)" : "")), 12, 22, var4.safetyOff() ? 0xFF8040 : 0xE0E4EC, false);
      String var6 = var4.coreLife() <= 0
         ? Component.translatable("ui.riftwalk.loom.gui.none").getString()
         : Math.round(100.0F * var4.coreLife() / RiftLoomBlockEntity.CORE_LIFE) + "%";
      var1.drawString(this.font, Component.translatable("ui.riftwalk.loom.gui.core", var6), 12, 33, 0xFFD66E, false);
      var1.drawString(this.font, Component.translatable("ui.riftwalk.loom.gui.field", var5, Integer.toString(Math.round(var4.radius())), String.format("%,d", var4.holdCost())), 12, 44, 0xE0E4EC, false);
      var1.drawString(
         this.font,
         Component.translatable("ui.riftwalk.loom.gui.strain", Integer.toString(Math.round(var4.strain() * 100.0F)), Integer.toString(Math.round(var4.energyStored() / 40000.0F))),
         12, 55, var4.strain() > 0.7F ? 0xFF6040 : 0xE0E4EC, false
      );
      var1.drawString(this.font, Component.translatable("ui.riftwalk.loom.gui.allow"), 12, 65, 0xA0A8B8, false);
   }
}
