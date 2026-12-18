package com.riftwalk.client;

import com.riftwalk.compat.controlling.PanelPart;
import com.riftwalk.machine.RiftControlDeskBlockEntity;
import com.riftwalk.machine.RiftControlDeskMenu;
import com.riftwalk.network.DeskActionPayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 2.148: the Rift Control Desk's screen. The same console the add-on would stand there, drawn flat: every part in
 * the place its design gives it on the 16 x 16 face, with its label under it.
 *   switch          click to throw it. It always shows the machine's real position, so a refused switch drops back
 *   guarded switch  first click lifts the red guard, second throws the switch; right-click shuts the guard
 *   button          click to press
 *   knob            click its right half to turn up, its left half to turn down (shift: five steps), or scroll
 *   lever, slider   press where the handle should go, or drag it; or scroll
 *   lamps, meters   read the machine
 * The machine's display lines are shown in the strip at the top.
 */
public class RiftControlDeskScreen extends AbstractContainerScreen<RiftControlDeskMenu> {
   private static final int U = 12;                 // screen pixels to a grid unit of the face
   private static final int FACE_X = 8, FACE_Y = 54;
   private static final Map<String, Integer> COLOURS = Map.ofEntries(
      Map.entry("cyan", 0x35E0E8), Map.entry("yellow", 0xFFD83A), Map.entry("light_blue", 0x6FC3FF), Map.entry("orange", 0xFF9A2E), Map.entry("red", 0xFF3B30),
      Map.entry("lime", 0x8CFF4A), Map.entry("green", 0x3FD45A), Map.entry("white", 0xF2F4F8), Map.entry("purple", 0xB06BFF), Map.entry("magenta", 0xFF5AD0),
      Map.entry("blue", 0x4A7DFF), Map.entry("pink", 0xFF9EC4), Map.entry("gray", 0x9AA0A8)
   );
   private final Set<String> guardOpen = new HashSet<>();
   private final Map<String, Long> pressedAt = new HashMap<>();

   public RiftControlDeskScreen(RiftControlDeskMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.imageWidth = 16 * U + 2 * FACE_X;
      this.imageHeight = FACE_Y + 16 * U + 8;
   }

   // ---- 0.3.7.9 (owner: "a feature in the original GUI ... when there isn't an add-on, to switch control panels
   // that are adjacent to it"): a tab for every desk standing in the same run as this one. A click on a tab opens
   // that desk's screen in place of this one, so a bank of desks is worked without stepping from one to the next.
   private static final int TAB_H = 14;
   private List<net.minecraft.core.BlockPos> tabs = List.of();
   private long tabsAt = Long.MIN_VALUE;

   /** The desks in this one's run (touching, at most eight), left to right as the operator sees them. This desk is among them. */
   private List<net.minecraft.core.BlockPos> tabs() {
      if (this.minecraft == null || this.minecraft.level == null) {
         return List.of();
      }
      long now = this.minecraft.level.getGameTime();
      if (now - this.tabsAt < 10L && now >= this.tabsAt) {
         return this.tabs;
      }
      this.tabsAt = now;
      net.minecraft.core.BlockPos start = this.menu.getPos();
      java.util.ArrayList<net.minecraft.core.BlockPos> found = new java.util.ArrayList<>();
      java.util.ArrayDeque<net.minecraft.core.BlockPos> open = new java.util.ArrayDeque<>();
      open.add(start);
      found.add(start);
      while (!open.isEmpty() && found.size() < 8) {
         net.minecraft.core.BlockPos at = open.poll();
         for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            net.minecraft.core.BlockPos n = at.relative(d);
            if (found.size() < 8 && !found.contains(n) && n.distManhattan(start) <= 8 && this.minecraft.level.getBlockEntity(n) instanceof RiftControlDeskBlockEntity) {
               found.add(n);
               open.add(n);
            }
         }
      }
      net.minecraft.world.level.block.state.BlockState st = this.minecraft.level.getBlockState(start);
      net.minecraft.core.Direction look = st.hasProperty(com.riftwalk.machine.RiftControlDeskBlock.FACING) ? st.getValue(com.riftwalk.machine.RiftControlDeskBlock.FACING)
         : net.minecraft.core.Direction.NORTH;
      net.minecraft.core.Direction right = look.getClockWise();
      found.sort(java.util.Comparator.<net.minecraft.core.BlockPos>comparingInt(q -> (q.getX() - start.getX()) * right.getStepX() + (q.getZ() - start.getZ()) * right.getStepZ())
         .thenComparingInt(q -> -q.getY()));
      this.tabs = found;
      return found;
   }

   private String tabName(net.minecraft.core.BlockPos q) {
      String t = this.minecraft.level.getBlockEntity(q) instanceof RiftControlDeskBlockEntity d ? d.title() : "";
      if (t.isEmpty()) {
         t = "Desk";
      }
      return this.font.width(t) > 70 ? this.font.plainSubstrByWidth(t, 64) + "\u2026" : t;
   }

   /** Which tab the pointer is on (an index into tabs()), or -1. Tabs sit in a row on top of the casing. */
   private int tabAt(double mx, double my) {
      List<net.minecraft.core.BlockPos> all = this.tabs();
      if (all.size() < 2 || my < this.topPos - TAB_H || my >= this.topPos) {
         return -1;
      }
      int x = this.leftPos + 2;
      for (int i = 0; i < all.size(); i++) {
         int w = this.font.width(this.tabName(all.get(i))) + 10;
         if (mx >= x && mx < x + w) {
            return i;
         }
         x += w + 2;
      }
      return -1;
   }

   private void drawTabs(GuiGraphics g, int mx, int my) {
      List<net.minecraft.core.BlockPos> all = this.tabs();
      if (all.size() < 2) {
         return;
      }
      int x = this.leftPos + 2, y = this.topPos - TAB_H, over = this.tabAt(mx, my);
      for (int i = 0; i < all.size(); i++) {
         String name = this.tabName(all.get(i));
         int w = this.font.width(name) + 10;
         boolean here = all.get(i).equals(this.menu.getPos());
         g.fill(x, y + (here ? 0 : 2), x + w, y + TAB_H + (here ? 2 : 0), 0xFF15181D);
         g.fill(x + 1, y + (here ? 1 : 3), x + w - 1, y + TAB_H + (here ? 2 : 0), here ? 0xFF3A404A : (i == over ? 0xFF2F343C : 0xFF1E2228));
         if (here) {
            g.fill(x + 1, y + 1, x + w - 1, y + 3, 0xFFF0C060);       // gold along the top of the tab that is open
         }
         g.drawString(this.font, name, x + 5, y + (here ? 4 : 5), here ? 0xF0C060 : (i == over ? 0xE8E8E8 : 0x9AA2AE), false);
         x += w + 2;
      }
   }

   private RiftControlDeskBlockEntity desk() {
      return this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.menu.getPos()) instanceof RiftControlDeskBlockEntity var1 ? var1 : null;
   }

   private static int colour(String name) {
      return COLOURS.getOrDefault(name, 0xFF9A2E);
   }

   private static int dim(int rgb, float k) {
      int r = (int)((rgb >> 16 & 255) * k), g = (int)((rgb >> 8 & 255) * k), b = (int)((rgb & 255) * k);
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private int px(float units) {
      return Math.round(units * U);
   }

   @Override
   public void render(GuiGraphics g, int mx, int my, float pt) {
      super.render(g, mx, my, pt);
   }

   @Override
   protected void renderLabels(GuiGraphics g, int mx, int my) {
      // the title and labels are drawn with the face, in renderBg
   }

   @Override
   protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
      int x0 = this.leftPos, y0 = this.topPos;
      this.drawTabs(g, mx, my);
      // the casing: dark iron with a lighter rim, the display strip, the face plate
      g.fill(x0, y0, x0 + this.imageWidth, y0 + this.imageHeight, 0xFF15181D);
      g.fill(x0 + 1, y0 + 1, x0 + this.imageWidth - 1, y0 + this.imageHeight - 1, 0xFF3A404A);
      g.fill(x0 + 3, y0 + 3, x0 + this.imageWidth - 3, y0 + this.imageHeight - 3, 0xFF23272E);
      RiftControlDeskBlockEntity desk = this.desk();
      String title = desk != null && !desk.title().isEmpty() ? desk.title() : this.title.getString();
      g.drawString(this.font, title, x0 + 8, y0 + 7, 0xF0C060, false);
      g.fill(x0 + 7, y0 + 18, x0 + this.imageWidth - 7, y0 + 51, 0xFF05070A);
      g.fill(x0 + 8, y0 + 19, x0 + this.imageWidth - 8, y0 + 50, 0xFF0C1A1C);
      if (desk != null) {
         String[] lines = desk.lines();
         for (int i = 0; i < Math.min(3, lines.length); i++) {      // all three: the third says why it will not go
            g.drawString(this.font, lines[i], x0 + 12, y0 + 21 + i * 10, 0x58F0D8, false);
         }
      }
      int fx = x0 + FACE_X, fy = y0 + FACE_Y;
      g.fill(fx, fy, fx + 16 * U, fy + 16 * U, 0xFF0E1014);
      g.fill(fx + 1, fy + 1, fx + 16 * U - 1, fy + 16 * U - 1, 0xFF2B3038);
      for (int i = 0; i < 4; i++) {                    // a screw in each corner of the plate
         int sx = fx + (i % 2 == 0 ? 4 : 16 * U - 7), sy = fy + (i < 2 ? 4 : 16 * U - 7);
         g.fill(sx, sy, sx + 3, sy + 3, 0xFF6B7380);
         g.fill(sx + 1, sy + 1, sx + 2, sy + 2, 0xFF1A1D22);
      }
      if (desk == null) {
         return;
      }
      long now = this.minecraft.level.getGameTime();
      List<PanelPart> parts = desk.parts();
      for (int i = 0; i < parts.size(); i++) {
         PanelPart p = parts.get(i);
         int x = fx + this.px(p.x()), y = fy + this.px(p.y()), w = this.px(p.w()), h = this.px(p.h());
         int v = i == this.dragPart && this.dragTarget >= 0 ? this.dragTarget : desk.value(i);
         boolean hover = p.isInput() && mx >= x && mx < x + w && my >= y && my < y + h;
         String[] shown = desk.lines();
         switch (p.kind()) {
            case "label" -> {
               g.pose().pushPose();
               float s = U / 9.0F;
               float cx = x + this.px(p.width()) / 2.0F;
               g.pose().translate(cx, y, 0.0F);
               g.pose().scale(s, s, 1.0F);
               g.drawString(this.font, p.text(), -this.font.width(p.text()) / 2, 0, 0xFF000000 | p.textColor(), false);
               g.pose().popPose();
            }
            case "lamp" -> {
               int c = colour(p.color());
               g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF0A0B0E);
               // 0.3.7.11 (owner: "Make it more obvious that things are on or off"): an unlit lamp is nearly black with
               // a grey rim; a lit one is full colour with a white rim and a glow out past its bezel
               g.fill(x + 4, y + 4, x + w - 4, y + h - 4, v > 0 ? dim(c, 1.0F) : dim(c, 0.1F));
               if (v > 0) {
                  g.fill(x + 6, y + 6, x + w / 2, y + h / 2, 0xFFFFFFFF);
                  g.fill(x - 2, y - 2, x + w + 2, y + h + 2, (0x38 << 24) | c);
                  g.fill(x + 1, y + 1, x + w - 1, y + h - 1, (0x50 << 24) | c);
                  g.renderOutline(x + 3, y + 3, w - 6, h - 6, 0xFFFFFFFF);
               } else {
                  g.renderOutline(x + 3, y + 3, w - 6, h - 6, 0xFF3A404A);
               }
            }
            case "toggle_switch", "covered_switch" -> {
               boolean on = v > 0;
               int c = colour(p.color().isEmpty() ? "orange" : p.color());
               g.fill(x + 3, y + 2, x + w - 3, y + h - 2, 0xFF0A0B0E);
               g.fill(x + 5, y + 4, x + w - 5, y + h - 4, 0xFF1C2026);
               int ky = on ? y + 5 : y + h - 5 - 12;
               g.fill(x + 6, ky, x + w - 6, ky + 12, on ? dim(c, 1.0F) : 0xFF707884);
               g.fill(x + 6, ky, x + w - 6, ky + 2, on ? 0xFFFFFFFF : 0xFFA8B0BC);
               g.fill(x + w - 5, y + 5, x + w - 3, y + 8, on ? 0xFF40FF60 : 0xFF143018);     // the "on" pip beside the slot
               // 0.3.7.11: the handle says which way it is thrown, and an on switch has a green edge all round its slot
               {
                  String word = on ? "ON" : "OFF";
                  g.pose().pushPose();
                  g.pose().translate(x + w / 2.0F, ky + 3.5F, 0.0F);
                  g.pose().scale(0.6F, 0.6F, 1.0F);
                  g.drawString(this.font, word, -this.font.width(word) / 2, 0, on ? 0xFF101010 : 0xFF202428, false);
                  g.pose().popPose();
                  g.renderOutline(x + 3, y + 2, w - 6, h - 4, on ? 0xFF40FF60 : 0xFF3A404A);
               }
               if (p.type().equals("covered_switch") && !this.guardOpen.contains(p.id())) {
                  g.fill(x + 2, y + 1, x + w - 2, y + h - 1, 0xC8B01818);
                  g.fill(x + 2, y + 1, x + w - 2, y + 3, 0xFFFF5040);
                  for (int k = 0; k < 3; k++) {
                     g.fill(x + 4, y + 8 + k * 8, x + w - 4, y + 10 + k * 8, 0xFFE8C020);
                  }
               }
               if (hover) {
                  g.fill(x + 1, y, x + w - 1, y + 1, 0xFFFFFFFF);
                  g.fill(x + 1, y + h - 1, x + w - 1, y + h, 0xFFFFFFFF);
               }
            }
            case "button" -> {
               int c = colour(p.color());
               boolean down = now - this.pressedAt.getOrDefault(p.id(), -100L) < 6L;
               g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF0A0B0E);
               int in = down ? 7 : 5;
               g.fill(x + in, y + in, x + w - in, y + h - in, dim(c, down ? 0.6F : (hover ? 1.0F : 0.85F)));
               if (!down) {
                  g.fill(x + in, y + in, x + w - in, y + in + 2, dim(c, 1.0F) | 0xFF000000);
                  g.fill(x + in + 2, y + in + 2, x + in + 8, y + in + 5, 0x90FFFFFF);
               }
            }
            case "knob" -> {
               if (!p.type().equals("knob")) {
                  // 2.167: an analog lever or a slider: a slot with a handle that moves along it
                  boolean across = p.type().equals("slider_h");
                  int c = colour(p.color().isEmpty() ? "orange" : p.color());
                  g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF0A0B0E);
                  if (across) {
                     int hx = x + 4 + (w - 16) * v / 15;
                     g.fill(x + 4, y + h / 2 - 1, x + w - 4, y + h / 2 + 1, 0xFF4A515C);
                     g.fill(hx, y + 3, hx + 8, y + h - 3, hover ? dim(c, 1.0F) : dim(c, 0.85F));
                  } else {
                     int hy = y + h - 12 - (h - 16) * v / 15;
                     g.fill(x + w / 2 - 1, y + 4, x + w / 2 + 1, y + h - 4, 0xFF4A515C);
                     g.fill(x + 4, hy, x + w - 4, hy + 8, hover ? dim(c, 1.0F) : dim(c, 0.85F));
                  }
                  String num = Integer.toString(v);
                  g.drawString(this.font, num, x + 3, y + 3, 0xFFFFFFFF, false);
                  break;
               }
               int cx = x + w / 2, cy = y + h / 2, r = w / 2 - 5;
               g.fill(cx - r - 2, cy - r - 2, cx + r + 2, cy + r + 2, 0xFF0A0B0E);
               g.fill(cx - r, cy - r, cx + r, cy + r, hover ? 0xFF59616E : 0xFF4A515C);
               g.fill(cx - r + 3, cy - r + 3, cx + r - 3, cy + r - 3, 0xFF2A2F37);
               float a = (-225.0F + 270.0F * v / 15.0F) * Mth.DEG_TO_RAD;      // seven o'clock round to five o'clock
               for (int k = 3; k <= r; k++) {
                  int dx = Math.round(Mth.cos(a) * k), dy = Math.round(Mth.sin(a) * k);
                  g.fill(cx + dx - 1, cy + dy - 1, cx + dx + 1, cy + dy + 1, 0xFFFF9A2E);
               }
               for (int k = 0; k <= 15; k += 5) {                              // ticks at 0, 5, 10, 15
                  float ta = (-225.0F + 270.0F * k / 15.0F) * Mth.DEG_TO_RAD;
                  int dx = Math.round(Mth.cos(ta) * (r + 4)), dy = Math.round(Mth.sin(ta) * (r + 4));
                  g.fill(cx + dx - 1, cy + dy - 1, cx + dx + 1, cy + dy + 1, 0xFFC8CED8);
               }
               String num = Integer.toString(v);
               g.drawString(this.font, num, cx - this.font.width(num) / 2, cy - 4, 0xFFFFFFFF, false);
            }
            case "latching_button" -> {
               int c = colour(p.color().isEmpty() ? "orange" : p.color());
               g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF0A0B0E);
               g.fill(x + 6, y + 6, x + w - 6, y + h - 6, v > 0 ? dim(c, 1.0F) : dim(c, hover ? 0.5F : 0.3F));
               if (v > 0) {
                  g.fill(x + 6, y + 6, x + w - 6, y + 8, 0xFFFFFFFF);
                  g.fill(x, y, x + w, y + h, (0x30 << 24) | c);
                  g.renderOutline(x + 3, y + 3, w - 6, h - 6, 0xFFFFFFFF);
               }
            }
            case "bar_meter_v" -> {
               int c = colour(p.color());
               g.fill(x + 5, y + 2, x + w - 5, y + h - 2, 0xFF0A0B0E);
               g.fill(x + 7, y + 4, x + w - 7, y + h - 4, 0xFF14181C);
               int full = h - 8;
               g.fill(x + 7, y + h - 4 - full * v / 15, x + w - 7, y + h - 4, dim(c, 1.0F));
            }
            case "nixie_strip", "display_board" -> {
               // 2.167: the readouts show the machine's own text lines (line 1 is the first line it reports)
               boolean nixie = p.kind().equals("nixie_strip");
               g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF0A0B0E);
               g.fill(x + 4, y + 4, x + w - 4, y + h - 4, nixie ? 0xFF1A0E06 : 0xFF0C1A1C);
               int rows = nixie ? 1 : Math.max(1, p.lines());
               for (int r = 0; r < rows; r++) {
                  int li = p.line() + r - 1;
                  String t = li >= 0 && li < shown.length ? shown[li] : "";
                  if (nixie) {
                     t = t.replaceAll("\\s", "");
                     t = t.length() > p.size() ? t.substring(t.length() - p.size()) : t;
                  }
                  g.drawString(this.font, t, x + 6, y + 6 + r * 11, nixie ? 0xFFFF8A30 : 0xFF58F0D8, false);
               }
            }
            case "bar_meter" -> {
               int c = colour(p.color());
               g.fill(x + 2, y + 5, x + w - 2, y + h - 5, 0xFF0A0B0E);
               g.fill(x + 4, y + 7, x + w - 4, y + h - 7, 0xFF14181C);
               int full = w - 8;
               g.fill(x + 4, y + 7, x + 4 + full * v / 15, y + h - 7, dim(c, 1.0F));
               for (int k = 1; k < 5; k++) {
                  g.fill(x + 4 + full * k / 5, y + 7, x + 5 + full * k / 5, y + h - 7, 0xFF0A0B0E);
               }
            }
            case "needle_meter" -> {
               g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF0A0B0E);
               g.fill(x + 4, y + 4, x + w - 4, y + h - 4, 0xFFE8E2CC);
               // 2.149 (review D1): radius and sweep chosen so the needle and the end ticks stay on the pale face
               int cx = x + w / 2, cy = y + h - 9, r = Math.min(h - 18, w / 2 - 8);
               for (int k = 0; k <= 15; k += 3) {
                  float ta = (-150.0F + 120.0F * k / 15.0F) * Mth.DEG_TO_RAD;
                  int dx = Math.round(Mth.cos(ta) * r), dy = Math.round(Mth.sin(ta) * r);
                  g.fill(cx + dx - 1, cy + dy - 1, cx + dx + 1, cy + dy + 1, k >= 12 ? 0xFFD02020 : 0xFF202428);
               }
               float a = (-150.0F + 120.0F * v / 15.0F) * Mth.DEG_TO_RAD;
               for (int k = 0; k < r - 2; k++) {
                  int dx = Math.round(Mth.cos(a) * k), dy = Math.round(Mth.sin(a) * k);
                  g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 1, 0xFFB01010);
               }
               g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFF202428);
            }
            case "nixie" -> {
               g.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF0A0B0E);
               g.fill(x + 4, y + 4, x + w - 4, y + h - 4, 0xFF1A0E06);
               String num = Math.round(v * 100 / 15.0F) + "%";
               g.pose().pushPose();
               g.pose().translate(x + w / 2.0F, y + h / 2.0F - 8, 0.0F);
               g.pose().scale(2.0F, 2.0F, 1.0F);
               g.drawString(this.font, num, -this.font.width(num) / 2, 0, 0xFFFF8A30, false);
               g.pose().popPose();
            }
            default -> {
            }
         }
      }
   }

   // 0.3.7.11 (owner: "he can't drag the throttle. And for the vertical one, you have to click left or right for it to
   // go up or down"): a lever or slider is set by where it is pressed and follows the mouse while the button is held
   private int dragPart = -1, dragTarget = -1;
   private long dragSentAt;

   /** A lever or slider (drawn as a slot with a handle), not a round knob. */
   private static boolean slides(PanelPart p) {
      return p.kind().equals("knob") && !p.type().equals("knob");
   }

   /** The positions a part's machine has: a click or drag lands on the nearest. */
   private static int snap(PanelPart p, int v) {
      int[] at = p.id().equals("field") ? new int[]{0, 4, 8, 11, 15} : (p.id().equals("throttle") || p.id().equals("drive") || p.id().equals("mode") ? new int[]{0, 8, 15} : null);
      if (at == null) {
         return v;
      }
      int best = at[0];
      for (int a : at) {
         if (Math.abs(a - v) < Math.abs(best - v)) {
            best = a;
         }
      }
      return best;
   }

   /** The value (0 to 15) a slot's handle has under the mouse. */
   private int slideValue(PanelPart p, double mx, double my) {
      int x = this.leftPos + FACE_X + this.px(p.x()), y = this.topPos + FACE_Y + this.px(p.y()), w = this.px(p.w()), h = this.px(p.h());
      double f = p.type().equals("slider_h") ? (mx - (x + 8)) / Math.max(1, w - 16) : ((y + h - 8) - my) / Math.max(1, h - 16);
      return snap(p, Mth.clamp((int)Math.round(f * 15.0), 0, 15));
   }

   /** Ask the machine for the dragged position. A notched machine moves one position a message, so it is asked again until it is there. */
   private void dragSend(RiftControlDeskBlockEntity desk) {
      if (this.dragPart < 0 || this.dragPart >= desk.parts().size() || this.dragTarget < 0) {
         return;
      }
      long now = this.minecraft.level.getGameTime();
      if (snap(desk.parts().get(this.dragPart), desk.value(this.dragPart)) != this.dragTarget && now - this.dragSentAt >= 3L) {
         this.dragSentAt = now;
         PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), this.dragPart, this.dragTarget));
      }
   }

   @Override
   public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
      RiftControlDeskBlockEntity desk = this.desk();
      if (button == 0 && this.dragPart >= 0 && desk != null && this.dragPart < desk.parts().size()) {
         this.dragTarget = this.slideValue(desk.parts().get(this.dragPart), mx, my);
         this.dragSend(desk);
         return true;
      }
      return super.mouseDragged(mx, my, button, dx, dy);
   }

   @Override
   public boolean mouseReleased(double mx, double my, int button) {
      if (button == 0 && this.dragPart >= 0) {
         this.dragPart = -1;        // the last position asked for is still sent until the machine is there (containerTick)
         return true;
      }
      return super.mouseReleased(mx, my, button);
   }

   private int settlePart = -1, settleTarget = -1, settleTries;

   @Override
   protected void containerTick() {
      super.containerTick();
      RiftControlDeskBlockEntity desk = this.desk();
      if (desk == null) {
         return;
      }
      if (this.dragPart >= 0) {
         this.settlePart = this.dragPart;
         this.settleTarget = this.dragTarget;
         this.settleTries = 12;
         this.dragSend(desk);
      } else if (this.settlePart >= 0 && this.settleTries-- > 0 && this.settlePart < desk.parts().size()) {
         // a few more asks after letting go, so a three-position lever dragged end to end gets there; a machine that
         // refuses (no power, interlock) is left alone after that
         int keepPart = this.dragPart, keepTarget = this.dragTarget;
         this.dragPart = this.settlePart;
         this.dragTarget = this.settleTarget;
         this.dragSend(desk);
         this.dragPart = keepPart;
         this.dragTarget = keepTarget;
      } else {
         this.settlePart = -1;
      }
   }

   private int hit(RiftControlDeskBlockEntity desk, double mx, double my) {
      int fx = this.leftPos + FACE_X, fy = this.topPos + FACE_Y;
      List<PanelPart> parts = desk.parts();
      for (int i = 0; i < parts.size(); i++) {
         PanelPart p = parts.get(i);
         if (!p.isInput()) {
            continue;
         }
         int x = fx + this.px(p.x()), y = fy + this.px(p.y());
         if (mx >= x && mx < x + this.px(p.w()) && my >= y && my < y + this.px(p.h())) {
            return i;
         }
      }
      return -1;
   }

   private void click(float pitch) {
      this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
   }

   @Override
   public boolean mouseClicked(double mx, double my, int button) {
      int tab = button == 0 ? this.tabAt(mx, my) : -1;
      if (tab >= 0) {
         net.minecraft.core.BlockPos to = this.tabs().get(tab);
         if (!to.equals(this.menu.getPos())) {
            this.click(1.0F);
            PacketDistributor.sendToServer(new DeskActionPayload(to, DeskActionPayload.OPEN, 0));
         }
         return true;
      }
      RiftControlDeskBlockEntity desk = this.desk();
      int i = desk == null ? -1 : this.hit(desk, mx, my);
      if (i < 0) {
         return super.mouseClicked(mx, my, button);
      }
      PanelPart p = desk.parts().get(i);
      if (button != 0 && !(button == 1 && p.type().equals("covered_switch"))) {
         return true;        // 2.149 (review D9): only the left button works a control (right shuts a guard)
      }
      switch (p.kind()) {
         case "covered_switch" -> {
            if (button == 1) {
               this.guardOpen.remove(p.id());
               this.click(0.8F);
            } else if (!this.guardOpen.contains(p.id())) {
               this.guardOpen.add(p.id());
               this.click(1.4F);
            } else {
               PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), i, 0));
            }
         }
         case "knob" -> {
            if (slides(p)) {
               this.dragPart = i;
               this.dragTarget = this.slideValue(p, mx, my);
               this.dragSentAt = 0L;
               this.click(1.0F);
               this.dragSend(desk);
               return true;
            }
            int x = this.leftPos + FACE_X + this.px(p.x());
            boolean up = mx >= x + this.px(p.w()) / 2.0;
            int step = (Screen.hasShiftDown() ? 5 : 1) * (up ? 1 : -1);
            PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), i, Mth.clamp(desk.value(i) + step, 0, 15)));
         }
         case "button" -> {
            this.pressedAt.put(p.id(), this.minecraft.level.getGameTime());
            PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), i, 15));
         }
         default -> PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), i, 0));
      }
      return true;
   }

   @Override
   public boolean mouseScrolled(double mx, double my, double sx, double sy) {
      RiftControlDeskBlockEntity desk = this.desk();
      int i = desk == null ? -1 : this.hit(desk, mx, my);
      if (i >= 0 && desk.parts().get(i).kind().equals("knob") && sy != 0.0) {
         PacketDistributor.sendToServer(new DeskActionPayload(this.menu.getPos(), i, Mth.clamp(desk.value(i) + (sy > 0.0 ? 1 : -1), 0, 15)));
         return true;
      }
      return super.mouseScrolled(mx, my, sx, sy);
   }
}
