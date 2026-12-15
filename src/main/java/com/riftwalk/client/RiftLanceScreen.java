package com.riftwalk.client;

import com.riftwalk.machine.RiftLanceMenu;
import com.riftwalk.network.LanceActionPayload;
import com.riftwalk.network.LanceStatePayload;
import com.riftwalk.network.LanceStatePayload.Entry;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class RiftLanceScreen extends AbstractContainerScreen<RiftLanceMenu> {
   private static final int W = 320;
   private static final int H = 216;
   private static final int MAP = 150;
   private static final int MX = 8;
   private static final int MY = 20;
   private static final int RX = 166;
   private static final int RW = 146;
   private static final int ROWS = 6;
   private static final int ROW_H = 14;
   private static final int LIST_Y = 37;
   private static final int HOLD_TICKS = 20;
   private static final int PIPS_Y = 136;
   private static final int BTN_Y = 146;
   private static final int FIRE_Y = 172;
   private static final int FIRE_H = 24;
   private LanceStatePayload st;
   private boolean creaturesTab;
   private Button tabPlayers;
   private Button tabCreatures;
   private Button seekButton;
   private Button armButton;
   private Button allButton;
   private Button prev;
   private Button next;
   private final Button[] rows = new Button[6];
   private final List<Entry> shown = new ArrayList();
   private int page;
   private boolean holding;
   private int held;
   private long stAt;
   private double blipX;
   private double blipZ;
   private double prevBlipX;
   private double prevBlipZ;
   private boolean blipKnown;

   public RiftLanceScreen(RiftLanceMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.imageWidth = 320;
      this.imageHeight = 216;
   }

   public void update(LanceStatePayload var1) {
      boolean var2 = var1.locked() && (this.st == null || !this.st.locked() || var1.lockAge() < this.st.lockAge());
      this.st = var1;
      this.stAt = this.minecraft != null && this.minecraft.level != null ? this.minecraft.level.getGameTime() : 0L;
      if (!var1.locked()) {
         this.blipKnown = false;
      } else if (!this.blipKnown || var2) {
         this.blipX = this.prevBlipX = var1.lockX();
         this.blipZ = this.prevBlipZ = var1.lockZ();
         this.blipKnown = true;
      }

      this.refresh();
   }

   private float sincePacket(float var1) {
      return this.minecraft.level == null ? 0.0F : (float)Math.max(0L, this.minecraft.level.getGameTime() - this.stAt) + var1;
   }

   protected void init() {
      super.init();
      int var1 = this.leftPos + 166;
      int var2 = this.topPos;
      this.tabPlayers = (Button)this.addRenderableWidget(Button.builder(Component.translatable("ui.riftwalk.lance.tab.players"), var1x -> {
         this.creaturesTab = false;
         this.page = 0;
         this.refresh();
      }).bounds(var1, var2 + 20, 72, 14).build());
      this.tabCreatures = (Button)this.addRenderableWidget(Button.builder(Component.translatable("ui.riftwalk.lance.tab.creatures"), var1x -> {
         this.creaturesTab = true;
         this.page = 0;
         this.refresh();
      }).bounds(var1 + 73 + 1, var2 + 20, 72, 14).tooltip(Tooltip.create(Component.translatable("ui.riftwalk.lance.tab.creatures.tip"))).build());

      for (int var3 = 0; var3 < 6; var3++) {
         int var4 = var3;
         this.rows[var3] = (Button)this.addRenderableWidget(
            Button.builder(Component.empty(), var2x -> this.pick(var4)).bounds(var1, var2 + 37 + var3 * 14, 146, 13).build()
         );
      }

      this.prev = (Button)this.addRenderableWidget(Button.builder(Component.literal("<"), var1x -> {
         this.page--;
         this.refresh();
      }).bounds(var1, var2 + 37 + 84 + 1, 16, 12).build());
      this.next = (Button)this.addRenderableWidget(Button.builder(Component.literal(">"), var1x -> {
         this.page++;
         this.refresh();
      }).bounds(var1 + 146 - 16, var2 + 37 + 84 + 1, 16, 12).build());
      this.seekButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.lance.seek"), var1x -> this.send(1, null))
            .bounds(var1, var2 + 146, 71, 18)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.lance.seek.tip")))
            .build()
      );
      this.armButton = (Button)this.addRenderableWidget(
         Button.builder(Component.empty(), var1x -> this.send(2, null)).bounds(var1 + 73 + 2, var2 + 146, 71, 18).build()
      );
      // 2.137: ALL. One shot, a beam for every creature on the scan list (allies and protected ones left out)
      this.allButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.lance.all"), var1x -> this.send(5, null))
            .bounds(var1 + 18, var2 + 37 + 84 + 1, 34, 12)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.lance.all.tip")))
            .build()
      );
      this.refresh();
   }

   private void pick(int var1) {
      int var2 = this.page * 6 + var1;
      if (var2 < this.shown.size() && !((Entry)this.shown.get(var2)).ally()) {
         this.send(0, ((Entry)this.shown.get(var2)).id());
      }
   }

   private void send(int var1, UUID var2) {
      PacketDistributor.sendToServer(
         new LanceActionPayload(((RiftLanceMenu)this.menu).getPos(), var1, var2 != null ? var2 : LanceActionPayload.NONE), new CustomPacketPayload[0]
      );
   }

   private static String dimName(String var0) {
      try {
         return RiftCoordinateScreen.dimName(ResourceLocation.parse(var0)).getString();
      } catch (Exception var2) {
         return var0;
      }
   }

   private String fit(String var1, int var2) {
      if (this.font.width(var1) <= var2) {
         return var1;
      }

      while (var1.length() > 1 && this.font.width(var1 + "...") > var2) {
         var1 = var1.substring(0, var1.length() - 1);
      }

      return var1 + "...";
   }

   private void refresh() {
      if (this.rows[0] != null) {
         this.shown.clear();
         if (this.st != null) {
            for (Entry var2 : this.st.players()) {
               if (var2.near().isEmpty() != this.creaturesTab) {
                  this.shown.add(var2);
               }
            }
         }

         int var10 = Math.max(1, (this.shown.size() + 6 - 1) / 6);
         this.page = Mth.clamp(this.page, 0, var10 - 1);
         this.tabPlayers.active = this.creaturesTab;
         this.tabCreatures.active = !this.creaturesTab;

         for (int var11 = 0; var11 < 6; var11++) {
            int var3 = this.page * 6 + var11;
            Entry var4 = var3 < this.shown.size() ? (Entry)this.shown.get(var3) : null;
            this.rows[var11].visible = var4 != null;
            if (var4 != null) {
               boolean var5 = this.st.selected().equals(var4.id());
               String var6 = var4.near().isEmpty() ? dimName(var4.dim()) : var4.dist() + " m";
               String var7 = this.fit((var5 ? "> " : "") + var4.name(), 134 - this.font.width(var6) - 8);
               this.rows[var11]
                  .setMessage(Component.literal(var7).withStyle(var4.ally() ? ChatFormatting.DARK_GRAY : (var5 ? ChatFormatting.RED : ChatFormatting.WHITE)));
               this.rows[var11].active = !var4.ally();
               MutableComponent var8 = Component.literal(var4.name())
                  .withStyle(ChatFormatting.AQUA)
                  .append("\n")
                  .append(Component.literal(dimName(var4.dim())).withStyle(ChatFormatting.GRAY));
               if (!var4.near().isEmpty()) {
                  boolean var9 = this.minecraft.player != null && var4.near().equals(this.minecraft.player.getGameProfile().getName());
                  var8 = var8.copy()
                     .append("\n")
                     .append(
                        (var9
                              ? Component.translatable("ui.riftwalk.lance.near_you", new Object[]{var4.dist()})
                              : Component.translatable("ui.riftwalk.lance.near", new Object[]{var4.near(), var4.dist()}))
                           .withStyle(ChatFormatting.GRAY)
                     );
               }

               if (var4.ally()) {
                  var8 = var8.copy()
                     .append("\n")
                     .append(
                        Component.translatable(var4.near().isEmpty() ? "ui.riftwalk.lance.ally" : "ui.riftwalk.lance.protected").withStyle(ChatFormatting.RED)
                     );
               }

               this.rows[var11].setTooltip(Tooltip.create(var8));
            }
         }

         this.prev.visible = this.next.visible = var10 > 1;
         this.prev.active = this.page > 0;
         this.next.active = this.page < var10 - 1;
         if (this.st != null) {
            boolean var12 = !this.st.selected().equals(LanceActionPayload.NONE);
            this.seekButton.active = this.st.linked() && var12 && this.st.sweep() < 4 && this.st.sweepProgress() < 0.0F;
            this.seekButton
               .setMessage(
                  this.st.sweepProgress() >= 0.0F
                     ? Component.translatable("ui.riftwalk.lance.seeking", new Object[]{Math.round(this.st.sweepProgress() * 100.0F)})
                     : Component.translatable(this.st.sweep() >= 4 ? "ui.riftwalk.lance.seek_done" : "ui.riftwalk.lance.seek")
               );
            this.armButton.setMessage(Component.translatable(this.st.armed() ? "ui.riftwalk.lance.disarm" : "ui.riftwalk.lance.arm"));
            if (this.allButton != null) {
               this.allButton.visible = this.creaturesTab;
               this.allButton.active = this.st.linked() && this.st.armed();
            }
         }
      }
   }

   private int fireX() {
      return this.leftPos + 166;
   }

   private int fireY() {
      return this.topPos + 172;
   }

   private boolean overFire(double var1, double var3) {
      return var1 >= this.fireX() && var1 < this.fireX() + 146 && var3 >= this.fireY() && var3 < this.fireY() + 24;
   }

   private boolean canFire() {
      return this.st != null && this.st.armed() && this.st.cooldown() <= 0 && this.st.linked();
   }

   public boolean mouseClicked(double var1, double var3, int var5) {
      if (var5 == 0 && this.overFire(var1, var3) && this.canFire()) {
         this.holding = true;
         this.held = 0;
         return true;
      } else {
         return super.mouseClicked(var1, var3, var5);
      }
   }

   public boolean mouseReleased(double var1, double var3, int var5) {
      this.holding = false;
      this.held = 0;
      return super.mouseReleased(var1, var3, var5);
   }

   protected void containerTick() {
      super.containerTick();
      if (this.st != null && this.blipKnown) {
         this.prevBlipX = this.blipX;
         this.prevBlipZ = this.blipZ;
         this.blipX = this.blipX + (this.st.lockX() - this.blipX) * 0.25;
         this.blipZ = this.blipZ + (this.st.lockZ() - this.blipZ) * 0.25;
      }

      if (this.holding) {
         if (!this.canFire()) {
            this.holding = false;
            this.held = 0;
         } else if (++this.held >= 20) {
            this.send(3, null);
            this.holding = false;
            this.held = 0;
         }
      }
   }

   protected void renderBg(GuiGraphics var1, float var2, int var3, int var4) {
      int var5 = this.leftPos;
      int var6 = this.topPos;
      var1.fillGradient(var5, var6, var5 + 320, var6 + 216, -233567220, -234224122);
      var1.renderOutline(var5, var6, 320, 216, -2602449);
      var1.renderOutline(var5 + 2, var6 + 2, 316, 212, 1617568790);
      var1.fill(var5 + 6, var6 + 16, var5 + 320 - 6, var6 + 17, -2140527594);
      this.drawMap(var1, var5 + 8, var6 + 20, var2);
      var1.fill(var5 + 166 - 1, var6 + 37 - 1, var5 + 166 + 146 + 1, var6 + 37 + 84, 1610612736);
      if (this.st != null) {
         int var7 = 35;

         for (int var8 = 0; var8 < 4; var8++) {
            int var9 = var5 + 166 + var8 * (var7 + 2);
            boolean var10 = var8 < this.st.sweep();
            boolean var11 = this.st.sweepProgress() >= 0.0F && var8 == this.st.sweep();
            var1.fill(var9, var6 + 136, var9 + var7, var6 + 136 + 5, -15062492);
            if (var10) {
               var1.fill(var9, var6 + 136, var9 + var7, var6 + 136 + 5, -12922502);
            } else if (var11) {
               var1.fill(var9, var6 + 136, var9 + (int)(var7 * this.st.sweepProgress()), var6 + 136 + 5, -13985190);
            }
         }
      }

      int var12 = this.fireX();
      int var13 = this.fireY();
      boolean var14 = this.canFire();

      for (int var15 = 0; var15 < 146; var15 += 6) {
         var1.fill(var12 + var15, var13 - 4, Math.min(var12 + 146, var12 + var15 + 3), var13 - 1, var14 ? -1525734 : -9807328);
      }

      var1.fill(var12, var13, var12 + 146, var13 + 24, var14 ? -11924472 : -14543852);
      var1.renderOutline(var12, var13, 146, 24, var14 ? -42438 : -10866640);
      if (var14 && !this.holding) {
         int var16 = (int)(40.0 + 30.0 * Math.sin(((float)this.minecraft.level.getGameTime() + var2) * 0.3));
         var1.fill(var12 + 1, var13 + 1, var12 + 146 - 1, var13 + 24 - 1, var16 << 24 | 16722458);
      }

      if (this.holding) {
         var1.fill(var12 + 1, var13 + 1, var12 + 1 + (int)(144.0F * Math.min(1.0F, (this.held + var2) / 20.0F)), var13 + 24 - 1, -1057015270);
      }
   }

   private void drawMap(GuiGraphics var1, int var2, int var3, float var4) {
      int var5 = var2 + 75;
      int var6 = var3 + 75;
      var1.fill(var2 - 1, var3 - 1, var2 + 150 + 1, var3 + 150 + 1, -14005702);
      var1.fill(var2, var3, var2 + 150, var3 + 150, -16578554);

      for (int var7 = 15; var7 < 150; var7 += 15) {
         var1.fill(var2 + var7, var3, var2 + var7 + 1, var3 + 150, 406903952);
         var1.fill(var2, var3 + var7, var2 + 150, var3 + var7 + 1, 406903952);
      }

      var1.enableScissor(var2, var3, var2 + 150, var3 + 150);
      if (this.st != null && this.st.sweep() != 0 && this.st.circles().length != 0) {
         float[] var36 = this.st.circles();
         int var37 = var36.length / 3 - 1;
         double var38;
         double var39;
         float var40;
         if (this.st.locked()) {
            var38 = this.st.anchorX();
            var39 = this.st.anchorZ();
            var40 = 24.0F;
         } else {
            var38 = var36[var37 * 3];
            var39 = var36[var37 * 3 + 1];
            var40 = Math.max(8.0F, var36[var37 * 3 + 2] * 1.6F);
         }

         float var14 = 69.0F / var40;
         if (!this.st.locked()) {
            for (int var15 = 0; var15 <= var37; var15++) {
               int var16 = var5 + Math.round((float)(var36[var15 * 3] - var38) * var14);
               int var17 = var6 + Math.round((float)(var36[var15 * 3 + 1] - var39) * var14);
               ring(var1, var16, var17, Math.round(var36[var15 * 3 + 2] * var14), var15 == var37 ? -520118182 : -1869981136);
            }
         }

         int var41 = var5 + Math.round((float)(this.st.machineX() - var38) * var14);
         int var42 = var6 + Math.round((float)(this.st.machineZ() - var39) * var14);
         if (var41 > var2 + 3 && var41 < var2 + 150 - 3 && var42 > var3 + 3 && var42 < var3 + 150 - 3) {
            var1.fill(var41 - 2, var42 - 2, var41 + 2, var42 + 2, -8391425);
         } else {
            double var43 = Math.atan2(this.st.machineZ() - var39, this.st.machineX() - var38);
            int var19 = var5 + (int)(Math.cos(var43) * 69.0);
            int var20 = var6 + (int)(Math.sin(var43) * 69.0);
            var1.fill(var19 - 2, var20 - 2, var19 + 2, var20 + 2, -8391425);
         }

         if (this.st.locked()) {
            double var44 = Mth.lerp(var4, this.prevBlipX, this.blipX);
            double var45 = Mth.lerp(var4, this.prevBlipZ, this.blipZ);
            int var21 = var5 + Math.round((float)(var44 - var38) * var14);
            int var22 = var6 + Math.round((float)(var45 - var39) * var14);
            float[] var23 = this.st.contacts();

            for (int var24 = 0; var24 + 1 < var23.length; var24 += 2) {
               int var25 = var5 + Math.round((float)(var44 + var23[var24] - var38) * var14);
               int var26 = var6 + Math.round((float)(var45 + var23[var24 + 1] - var39) * var14);
               var1.fill(var25 - 1, var26 - 1, var25 + 2, var26 + 2, -4158928);
            }

            var1.fill(var21 - 2, var22 - 2, var21 + 3, var22 + 3, -46534);
            float var46 = this.st.lockAge() + this.sincePacket(var4);
            float var47 = Math.min(1.0F, var46 / 16.0F);
            var47 = var47 * var47 * (3.0F - 2.0F * var47);
            int var49 = Math.round(var5 + (var21 - var5) * var47);
            int var27 = Math.round(var6 + (var22 - var6) * var47);
            int var28 = Math.round(
               Mth.lerp(var47, 30.0F, 7.0F) + (var47 >= 1.0F ? (float)Math.sin(((float)this.minecraft.level.getGameTime() + var4) * 0.4) : 0.0F)
            );
            int var29 = var47 < 1.0F ? -16288 : -46534;
            int var30 = Math.max(2, var28 / 2);

            for (int var31 = -1; var31 <= 1; var31 += 2) {
               for (int var32 = -1; var32 <= 1; var32 += 2) {
                  int var33 = var49 + var31 * var28;
                  int var34 = var27 + var32 * var28;
                  var1.fill(Math.min(var33, var33 - var31 * var30), var34, Math.max(var33, var33 - var31 * var30) + 1, var34 + 1, var29);
                  var1.fill(var33, Math.min(var34, var34 - var32 * var30), var33 + 1, Math.max(var34, var34 - var32 * var30) + 1, var29);
               }
            }

            if (var46 >= 16.0F && var46 < 28.0F) {
               ring(var1, var21, var22, Math.round(7.0F + (var46 - 16.0F) * 2.0F), -1593869734);
            }
         }

         if (this.st.sweepProgress() >= 0.0F) {
            this.sweepLine(var1, var5, var6, 72, var4);
         }

         var1.disableScissor();
      } else {
         ring(var1, var5, var6, 34, 809557136);
         ring(var1, var5, var6, 69, 809557136);
         if (this.st != null && this.st.linked() && this.st.local().length > 0 || this.st != null && this.st.sweepProgress() >= 0.0F) {
            this.sweepLine(var1, var5, var6, 72, var4);
         }

         if (this.st != null) {
            var1.fill(var5 - 2, var6 - 2, var5 + 2, var6 + 2, -8391425);
            float var35 = 1.4375F;
            float[] var8 = this.st.local();

            for (int var9 = 0; var9 + 2 < var8.length; var9 += 3) {
               int var10 = var5 + Math.round(var8[var9] * var35);
               int var11 = var6 + Math.round(var8[var9 + 1] * var35);
               int var12 = (int)var8[var9 + 2];
               int var13 = var12 == 0 ? -8391425 : (var12 == 1 ? -46534 : -10817398);
               if (var12 == 0) {
                  var1.fill(var10 - 3, var11, var10 + 4, var11 + 1, var13);
                  var1.fill(var10, var11 - 3, var10 + 1, var11 + 4, var13);
               } else {
                  var1.fill(var10 - 1, var11 - 1, var10 + 2, var11 + 2, var13);
               }
            }
         }

         var1.disableScissor();
      }
   }

   private void sweepLine(GuiGraphics var1, int var2, int var3, int var4, float var5) {
      float var6 = ((float)this.minecraft.level.getGameTime() + var5) * 0.15F;

      for (int var7 = 0; var7 < 4; var7++) {
         float var8 = var6 - var7 * 0.05F;
         int var9 = 144 - var7 * 32 << 24 | 6356896;

         for (int var10 = 0; var10 < var4; var10 += 2) {
            int var11 = var2 + (int)(Math.cos(var8) * var10);
            int var12 = var3 + (int)(Math.sin(var8) * var10);
            var1.fill(var11, var12, var11 + 1, var12 + 1, var9);
         }
      }
   }

   private static void ring(GuiGraphics var0, int var1, int var2, int var3, int var4) {
      if (var3 < 1) {
         var0.fill(var1, var2, var1 + 1, var2 + 1, var4);
      } else {
         int var5 = Math.min(720, Math.max(24, var3 * 3));

         for (int var6 = 0; var6 < var5; var6++) {
            if (var6 % 4 != 3) {
               double var7 = var6 * Math.PI * 2.0 / var5;
               int var9 = var1 + (int)Math.round(Math.cos(var7) * var3);
               int var10 = var2 + (int)Math.round(Math.sin(var7) * var3);
               var0.fill(var9, var10, var9 + 1, var10 + 1, var4);
            }
         }
      }
   }

   protected void renderLabels(GuiGraphics var1, int var2, int var3) {
      var1.drawString(this.font, this.title, 8, 6, 16751226, false);
      if (this.st == null) {
         var1.drawString(this.font, Component.translatable("ui.riftwalk.lance.connecting"), 166, 39, 8415840, false);
      } else {
         if (!this.st.linked()) {
            MutableComponent var4 = Component.translatable("ui.riftwalk.lance.status.no_projector");
            var1.drawString(this.font, var4, 312 - this.font.width(var4), 6, 16740448, false);
         } else {
            String var8 = this.st.cooldown() > 0
               ? Component.translatable("ui.riftwalk.lance.recharging", new Object[]{(this.st.cooldown() + 19) / 20}).getString()
               : Component.translatable(
                     "ui.riftwalk.lance.energy",
                     new Object[]{String.format("%,d", new Object[]{this.st.energyK()}), String.format("%,d", new Object[]{this.st.shotCostK()})}
                  )
                  .getString();
            int var5 = this.st.cooldown() > 0 ? 16756800 : (this.st.energyK() >= this.st.shotCostK() ? 9240512 : 16740448);
            var1.drawString(this.font, var8, 312 - this.font.width(var8), 6, var5, false);
         }

         for (int var9 = 0; var9 < 6; var9++) {
            int var13 = this.page * 6 + var9;
            if (var13 >= this.shown.size()) {
               break;
            }

            Entry var6 = (Entry)this.shown.get(var13);
            String var7 = var6.near().isEmpty() ? dimName(var6.dim()) : var6.dist() + " m";
            var1.drawString(this.font, var7, 307 - this.font.width(var7), 37 + var9 * 14 + 3, var6.ally() ? 5263440 : 7317696, false);
         }

         if (this.shown.isEmpty()) {
            MutableComponent var10 = Component.translatable(this.creaturesTab ? "ui.riftwalk.lance.no_creatures" : "ui.riftwalk.lance.nobody");
            Iterator var14 = this.font.split(var10, 138).iterator();
            if (var14.hasNext()) {
               FormattedCharSequence var18 = (FormattedCharSequence)var14.next();
               var1.drawString(this.font, var18, 170, 41, 6978176, false);
            }
         }

         if (this.prev.visible) {
            int var11 = Math.max(1, (this.shown.size() + 6 - 1) / 6);
            String var15 = this.page + 1 + "/" + var11;
            var1.drawString(this.font, var15, 239 - this.font.width(var15) / 2, 124, 9079434, false);
         }

         String var12;
         if (this.st.sweep() == 0) {
            var12 = Component.translatable("ui.riftwalk.lance.map.idle").getString();
         } else if (this.st.locked()) {
            var12 = Component.translatable(
                  "ui.riftwalk.lance.map.locked", new Object[]{this.st.distance() >= 0 ? String.format("%,d m", new Object[]{this.st.distance()}) : "?"}
               )
               .getString();
         } else if (this.st.circles().length >= 3) {
            var12 = Component.translatable(
                  "ui.riftwalk.lance.map.sweep", new Object[]{this.st.sweep(), Math.round(this.st.circles()[this.st.circles().length - 1])}
               )
               .getString();
         } else {
            var12 = "";
         }

         var1.drawString(this.font, this.fit(var12, 146), 8, 174, this.st.locked() ? 16738890 : 9234608, false);
         if (!this.st.targetDim().isEmpty()) {
            String var16 = this.fit(dimName(this.st.targetDim()), 146);
            var1.drawString(this.font, var16, 8, 184, 7317696, false);
         }

         MutableComponent var17 = Component.translatable(
            this.canFire()
               ? (this.st.locked() ? "ui.riftwalk.lance.fire" : "ui.riftwalk.lance.fire_nolock")
               : (this.st.cooldown() > 0 ? "ui.riftwalk.lance.fire_wait" : "ui.riftwalk.lance.fire_safe")
         );
         var1.drawString(this.font, var17, 239 - this.font.width(var17) / 2, 180, this.canFire() ? 16769232 : 8413280, false);
         if (!this.st.status().isEmpty()) {
            String var19 = this.fit(Component.translatable(this.st.status(), new Object[]{this.st.statusArg()}).getString(), 304);
            boolean var20 = this.st.status().endsWith(".locked") || this.st.status().endsWith(".fired");
            var1.drawString(this.font, var19, 8, 204, var20 ? 16738890 : 13152416, false);
         }
      }
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      super.render(var1, var2, var3, var4);
      if (this.overFire(var2, var3)) {
         var1.renderTooltip(this.font, Component.translatable("ui.riftwalk.lance.fire.tip"), var2, var3);
      } else {
         this.renderTooltip(var1, var2, var3);
      }
   }
}
