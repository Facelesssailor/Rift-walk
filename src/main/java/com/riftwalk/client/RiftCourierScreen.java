package com.riftwalk.client;

import com.riftwalk.machine.RiftCourierBlockEntity;
import com.riftwalk.machine.RiftCourierMenu;
import com.riftwalk.network.CourierActionPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * 2.149: the Courier Bay's screen. Left: this bay's name (type and press Enter to rename), the outbox row, the inbox
 * row, your inventory. Right: the network: every other bay by name with how far it is (click one to send there),
 * what the bay is waiting for, and SEND, REQUEST (have the chosen bay send its outbox here) and AUTO.
 */
public class RiftCourierScreen extends AbstractContainerScreen<RiftCourierMenu> {
   private static final int LEFT_W = 176, SIDE_X = 180, SIDE_W = 118, ROWS = 8, ROW_H = 12, LIST_Y = 18;
   private EditBox name;
   private Button send, request, auto;
   private int scroll;
   private String nameShown = "";

   public RiftCourierScreen(RiftCourierMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.imageWidth = SIDE_X + SIDE_W;
      this.imageHeight = 180;
   }

   private RiftCourierBlockEntity bay() {
      return this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.menu.getPos()) instanceof RiftCourierBlockEntity var1 ? var1 : null;
   }

   private void act(int action, long arg, String text) {
      PacketDistributor.sendToServer(new CourierActionPayload(this.menu.getPos(), action, arg, text));
   }

   @Override
   protected void init() {
      super.init();
      int x = this.leftPos, y = this.topPos;
      this.name = new EditBox(this.font, x + 8, y + 6, 118, 12, Component.translatable("ui.riftwalk.courier.gui.name"));
      this.name.setMaxLength(24);
      this.name.setBordered(true);
      RiftCourierBlockEntity bay = this.bay();
      this.nameShown = bay != null ? bay.bayName() : "";
      this.name.setValue(this.nameShown);
      this.addRenderableWidget(this.name);
      this.addRenderableWidget(Button.builder(Component.translatable("ui.riftwalk.courier.gui.rename"), b -> this.rename()).bounds(x + 130, y + 5, 38, 14).build());
      this.send = this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.courier.gui.send"), b -> this.act(CourierActionPayload.SEND, 0L, "")).bounds(x + SIDE_X + 4, y + 140, 52, 16).build());
      this.request = this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.courier.gui.request"), b -> this.act(CourierActionPayload.REQUEST, 0L, "")).bounds(x + SIDE_X + 60, y + 140, 54, 16).build());
      this.auto = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
         RiftCourierBlockEntity now = this.bay();
         this.act(CourierActionPayload.AUTO, now != null && now.auto() ? 0L : 1L, "");
      }).bounds(x + SIDE_X + 4, y + 159, 110, 16).build());
   }

   private void rename() {
      String v = this.name.getValue().strip();
      if (!v.isEmpty()) {
         this.act(CourierActionPayload.RENAME, 0L, v);
         this.name.setFocused(false);
      }
   }

   @Override
   public boolean keyPressed(int key, int scan, int mods) {
      if (this.name != null && this.name.isFocused()) {
         if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            this.rename();
            return true;
         }
         if (key != GLFW.GLFW_KEY_ESCAPE) {
            // typing a name must not close the screen on the inventory key
            this.name.keyPressed(key, scan, mods);
            return true;
         }
      }
      return super.keyPressed(key, scan, mods);
   }

   @Override
   public void render(GuiGraphics g, int mx, int my, float pt) {
      RiftCourierBlockEntity bay = this.bay();
      if (bay != null) {
         // the server may have changed the name (a clash gets a number): show what it settled on, unless typing
         if (!bay.bayName().equals(this.nameShown) && !this.name.isFocused()) {
            this.nameShown = bay.bayName();
            this.name.setValue(this.nameShown);
         }
         boolean hasDest = !bay.destName().isEmpty();
         this.send.active = bay.why().isEmpty();
         this.request.active = hasDest;
         this.auto.setMessage(Component.translatable(bay.auto() ? "ui.riftwalk.courier.gui.auto_on" : "ui.riftwalk.courier.gui.auto_off"));
      }
      super.render(g, mx, my, pt);
      this.renderTooltip(g, mx, my);
   }

   private static void slot(GuiGraphics g, int x, int y, int tint) {
      g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0C0E12);
      g.fill(x, y, x + 16, y + 16, tint);
   }

   @Override
   protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
      int x = this.leftPos, y = this.topPos;
      g.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF15181D);
      g.fill(x + 1, y + 1, x + this.imageWidth - 1, y + this.imageHeight - 1, 0xFF3A404A);
      g.fill(x + 3, y + 3, x + LEFT_W - 1, y + this.imageHeight - 3, 0xFF23272E);
      g.fill(x + LEFT_W + 1, y + 3, x + this.imageWidth - 3, y + this.imageHeight - 3, 0xFF1B1F25);
      for (int i = 0; i < 9; i++) {
         slot(g, x + RiftCourierMenu.SLOT_X + i * 18, y + RiftCourierMenu.OUT_Y, 0xFF3A3326);      // outbox: warm
         slot(g, x + RiftCourierMenu.SLOT_X + i * 18, y + RiftCourierMenu.IN_Y, 0xFF26323A);       // inbox: cool
         slot(g, x + RiftCourierMenu.SLOT_X + i * 18, y + RiftCourierMenu.INV_Y + 58, 0xFF30353D);
         for (int r = 0; r < 3; r++) {
            slot(g, x + RiftCourierMenu.SLOT_X + i * 18, y + RiftCourierMenu.INV_Y + r * 18, 0xFF30353D);
         }
      }
      // the destination list
      int lx = x + SIDE_X + 4, ly = y + LIST_Y, lw = SIDE_W - 8;
      g.fill(lx - 1, ly - 1, lx + lw + 1, ly + ROWS * ROW_H + 1, 0xFF05070A);
      g.fill(lx, ly, lx + lw, ly + ROWS * ROW_H, 0xFF0C1216);
      List<RiftCourierMenu.Entry> list = this.menu.entries();
      RiftCourierBlockEntity bay = this.bay();
      String dest = bay != null ? bay.destName() : "";
      this.scroll = Mth.clamp(this.scroll, 0, Math.max(0, list.size() - ROWS));
      for (int r = 0; r < ROWS && r + this.scroll < list.size(); r++) {
         RiftCourierMenu.Entry e = list.get(r + this.scroll);
         int ry = ly + r * ROW_H;
         boolean chosen = e.name().equals(dest);
         boolean hover = mx >= lx && mx < lx + lw && my >= ry && my < ry + ROW_H;
         if (chosen) {
            g.fill(lx, ry, lx + lw, ry + ROW_H, 0xFF5A4318);
            g.fill(lx, ry, lx + 2, ry + ROW_H, 0xFFF0C060);
         } else if (hover) {
            g.fill(lx, ry, lx + lw, ry + ROW_H, 0xFF1C2830);
         }
         String far = e.far();
         String nm = this.font.plainSubstrByWidth(e.name(), lw - 10 - this.font.width(far));
         g.drawString(this.font, nm, lx + 4, ry + 2, chosen ? 0xFFFFE9B0 : 0xFFD8DEE8, false);
         g.drawString(this.font, far, lx + lw - 3 - this.font.width(far), ry + 2, 0xFF7E8894, false);
      }
      if (list.isEmpty()) {
         g.drawString(this.font, I18n.get("ui.riftwalk.courier.gui.none"), lx + 4, ly + 3, 0xFF7E8894, false);
      }
      if (list.size() > ROWS) {
         int track = ROWS * ROW_H, bar = Math.max(8, track * ROWS / list.size());
         int by = ly + (track - bar) * this.scroll / (list.size() - ROWS);
         g.fill(lx + lw - 2, by, lx + lw, by + bar, 0xFFF0C060);
      }
   }

   @Override
   protected void renderLabels(GuiGraphics g, int mx, int my) {
      g.drawString(this.font, I18n.get("ui.riftwalk.courier.gui.outbox"), RiftCourierMenu.SLOT_X, RiftCourierMenu.OUT_Y - 10, 0xFFF0C060, false);
      g.drawString(this.font, I18n.get("ui.riftwalk.courier.gui.inbox"), RiftCourierMenu.SLOT_X, RiftCourierMenu.IN_Y - 10, 0xFF6FC3FF, false);
      g.drawString(this.font, I18n.get("ui.riftwalk.courier.gui.to"), SIDE_X + 4, 6, 0xFFF0C060, false);
      RiftCourierBlockEntity bay = this.bay();
      if (bay == null) {
         return;
      }
      // 2.150: the tube's own power, right of the heading (a charge takes a twentieth of a full store)
      String power = bay.tube.formed() ? I18n.get("ui.riftwalk.courier.gui.power", Integer.toString(Math.round(100.0F * bay.tube.energyShown() / com.riftwalk.machine.CourierTube.CAPACITY))) : I18n.get("ui.riftwalk.courier.gui.no_platform");
      g.drawString(this.font, power, SIDE_X + SIDE_W - 4 - this.font.width(power), 6, bay.tube.formed() && bay.tube.energyShown() >= com.riftwalk.machine.CourierTube.CHARGE_COST ? 0xFF58F0A0 : 0xFFFF8A60, false);
      int sy = LIST_Y + ROWS * ROW_H + 4;
      String why = bay.why();
      String line;
      int colour;
      if (bay.flight() > 0) {
         line = I18n.get("ui.riftwalk.courier.gui.away");
         colour = 0xFFFFD83A;
      } else if (why.isEmpty()) {
         line = I18n.get("ui.riftwalk.courier.gui.ready");
         colour = 0xFF58F0A0;
      } else {
         line = I18n.get(why);
         int cut = line.indexOf(": ");
         line = cut >= 0 && cut < 12 ? line.substring(cut + 2) : line;      // the action-bar lines start "Courier: "
         colour = 0xFFFF8A60;
      }
      int row = 0;
      for (net.minecraft.util.FormattedCharSequence part : this.font.split(Component.literal(line), SIDE_W - 8)) {
         if (row < 2) {
            g.drawString(this.font, part, SIDE_X + 4, sy + row * 9, colour, false);
         }
         row++;
      }
      if (bay.inbound() >= 0) {
         g.drawString(this.font, I18n.get("ui.riftwalk.courier.gui.inbound", Integer.toString(bay.inbound())), RiftCourierMenu.SLOT_X + 60, RiftCourierMenu.IN_Y - 10, 0xFF6FC3FF, false);
      }
   }

   @Override
   public boolean mouseClicked(double mx, double my, int button) {
      int lx = this.leftPos + SIDE_X + 4, ly = this.topPos + LIST_Y, lw = SIDE_W - 8;
      if (mx >= lx && mx < lx + lw && my >= ly && my < ly + ROWS * ROW_H) {
         int i = (int)((my - ly) / ROW_H) + this.scroll;
         List<RiftCourierMenu.Entry> list = this.menu.entries();
         if (i >= 0 && i < list.size()) {
            RiftCourierMenu.Entry e = list.get(i);
            this.act(CourierActionPayload.DEST, e.at().pos().asLong(), e.at().dimension().location().toString());
         }
         this.name.setFocused(false);
         return true;
      }
      return super.mouseClicked(mx, my, button);
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      if (mx >= this.leftPos + SIDE_X && sy != 0.0) {
         this.scroll = Mth.clamp(this.scroll - (int)Math.signum(sy), 0, Math.max(0, this.menu.entries().size() - ROWS));
         return true;
      }
      return super.mouseScrolled(mx, my, sx, sy);
   }
}
