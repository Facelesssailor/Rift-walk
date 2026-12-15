package com.riftwalk.client;

import com.riftwalk.compat.maps.MapMarkers;
import com.riftwalk.machine.RiftSpireBlockEntity;
import com.riftwalk.machine.RiftSpireBlockEntity.State;
import com.riftwalk.network.SpirePayloads.Action;
import com.riftwalk.network.SpirePayloads.Open;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

public class SpireScreen extends Screen {
   private static final int W = 340;
   private static final int H = 250;
   private static final int PAD = 10;
   private static final int CHECK_Y = 28;
   private static final int ROW = 14;
   private static final int MSG_Y = 92;
   private static final int LINK_Y = 106;
   private static final int DEST_Y = 124;
   private int scroll;
   private final BlockPos pos;
   private final List<ResourceLocation> dims;
   private int dimIndex;
   private EditBox xBox;
   private EditBox zBox;
   private Button dimButton;
   private Button savedButton;
   private Button setButton;
   private Button linkButton;
   private Button startButton;
   private Button stopButton;
   private Button throttleButton;
   private List<RiftFavorites.Fav> saved = List.of();
   private int savedIndex = -1;
   private int left;
   private int top;
   private boolean showInfo;
   private static final String[][] INFO = new String[][]{
      {"ui.riftwalk.spire.info.h1", "ui.riftwalk.spire.info.t1"},
      {"ui.riftwalk.spire.info.h2", "ui.riftwalk.spire.info.t2"},
      {"ui.riftwalk.spire.info.h3", "ui.riftwalk.spire.info.t3"},
      {"ui.riftwalk.spire.info.h4", "ui.riftwalk.spire.info.t4"},
      {"ui.riftwalk.spire.info.h5", "ui.riftwalk.spire.info.t5"},
      {"ui.riftwalk.spire.info.h6", "ui.riftwalk.spire.info.t6"},
      {"ui.riftwalk.spire.info.h7", "ui.riftwalk.spire.info.t7"},
      {"ui.riftwalk.spire.info.h8", "ui.riftwalk.spire.info.t8"},
      {"ui.riftwalk.spire.info.h9", "ui.riftwalk.spire.info.t9"},
      {"ui.riftwalk.spire.info.h10", "ui.riftwalk.spire.info.t10"},
      {"ui.riftwalk.spire.info.h11", "ui.riftwalk.spire.info.t11"},
      {"ui.riftwalk.spire.info.h12", "ui.riftwalk.spire.info.t12"}
   };
   private Button infoButton;
   private static final int DETAIL_X = 100;

   public SpireScreen(Open var1) {
      super(Component.translatable("ui.riftwalk.spire.title"));
      this.pos = var1.pos();
      this.dims = new ArrayList(var1.dimensions());
      this.showInfo = var1.info();
   }

   private RiftSpireBlockEntity be() {
      return this.minecraft != null && this.minecraft.level != null && this.minecraft.level.getBlockEntity(this.pos) instanceof RiftSpireBlockEntity var1
         ? var1
         : null;
   }

   protected void init() {
      this.left = (this.width - 340) / 2;
      this.top = (this.height - 250) / 2;
      RiftSpireBlockEntity var1 = this.be();
      if (this.dims.isEmpty() && this.minecraft.level != null) {
         this.dims.add(this.minecraft.level.dimension().location());
      }

      this.dimIndex = 0;
      if (var1 != null && var1.hasTarget()) {
         int var2 = this.dims.indexOf(var1.getTargetDim().location());
         if (var2 >= 0) {
            this.dimIndex = var2;
         }
      }

      int var6 = this.top + 124 + 12;
      this.dimButton = (Button)this.addRenderableWidget(Button.builder(this.dimLabel(), var1x -> {
         this.dimIndex = (this.dimIndex + 1) % this.dims.size();
         var1x.setMessage(this.dimLabel());
      }).bounds(this.left + 10, var6, 120, 20).tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.dim.tip"))).build());
      this.xBox = new EditBox(this.font, this.left + 10 + 126, var6 + 2, 62, 16, Component.literal("X"));
      this.zBox = new EditBox(this.font, this.left + 10 + 194, var6 + 2, 62, 16, Component.literal("Z"));
      this.xBox.setHint(Component.literal("X").withStyle(ChatFormatting.DARK_GRAY));
      this.zBox.setHint(Component.literal("Z").withStyle(ChatFormatting.DARK_GRAY));
      this.xBox.setFilter(var0 -> var0.matches("-?\\d{0,8}"));
      this.zBox.setFilter(var0 -> var0.matches("-?\\d{0,8}"));
      if (var1 != null && var1.hasTarget()) {
         this.xBox.setValue(Integer.toString(var1.targetX()));
         this.zBox.setValue(Integer.toString(var1.targetZ()));
      }

      this.addRenderableWidget(this.xBox);
      this.addRenderableWidget(this.zBox);
      this.setButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.spire.set"), var1x -> this.sendTarget())
            .bounds(this.left + 10 + 262, var6, 58, 20)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.set.tip")))
            .build()
      );
      ArrayList var3 = new ArrayList(RiftFavorites.list());

      try {
         var3.addAll(MapMarkers.externalDestinations());
      } catch (Throwable var5) {
      }

      this.saved = var3;
      int var4 = 157;
      this.savedButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.spire.saved"), var1x -> this.nextSaved())
            .bounds(this.left + 10, var6 + 24, var4, 20)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.saved.tip")))
            .build()
      );
      this.savedButton.active = !this.saved.isEmpty();
      this.linkButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.spire.use_generator"), var1x -> this.send(3))
            .bounds(this.left + 10 + var4 + 6, var6 + 24, var4, 20)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.use_generator.tip")))
            .build()
      );
      this.throttleButton = (Button)this.addRenderableWidget(
         Button.builder(
               throttleLabel(var1 == null ? 0 : var1.throttle()),
               var1x -> {
                  RiftSpireBlockEntity var2x = this.be();
                  if (var2x != null) {
                     PacketDistributor.sendToServer(
                        new Action(this.pos, 4, (ResourceLocation)this.dims.get(this.dimIndex), (var2x.throttle() + 1) % 3, 0), new CustomPacketPayload[0]
                     );
                  }
               }
            )
            .bounds(this.left + 10, var6 + 48, 320, 20)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.throttle.tip")))
            .build()
      );
      this.startButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.spire.start").withStyle(ChatFormatting.LIGHT_PURPLE), var1x -> this.send(1))
            .bounds(this.left + 10, this.top + 250 - 30, var4, 22)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.spire.start.tip")))
            .build()
      );
      this.stopButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.spire.stop"), var1x -> this.send(2))
            .bounds(this.left + 10 + var4 + 6, this.top + 250 - 30, var4, 22)
            .build()
      );
      this.infoButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable(this.showInfo ? "ui.riftwalk.spire.back" : "ui.riftwalk.spire.info"), var1x -> {
            this.showInfo = !this.showInfo;
            this.scroll = 0;
            var1x.setMessage(Component.translatable(this.showInfo ? "ui.riftwalk.spire.back" : "ui.riftwalk.spire.info"));
         }).bounds(this.left + 340 - 10 - 44, this.top + 5, 44, 14).build()
      );
   }

   private static Component throttleLabel(int var0) {
      ChatFormatting var1 = var0 == 0 ? ChatFormatting.AQUA : (var0 == 1 ? ChatFormatting.GOLD : ChatFormatting.RED);
      return Component.translatable("ui.riftwalk.spire.throttle", new Object[]{Component.translatable("ui.riftwalk.spire.throttle." + var0).withStyle(var1)});
   }

   private Component dimLabel() {
      return (Component)(this.dims.isEmpty() ? Component.literal("-") : RiftCoordinateScreen.dimName((ResourceLocation)this.dims.get(this.dimIndex)));
   }

   private void nextSaved() {
      if (!this.saved.isEmpty()) {
         this.savedIndex = (this.savedIndex + 1) % this.saved.size();
         RiftFavorites.Fav var1 = (RiftFavorites.Fav)this.saved.get(this.savedIndex);
         int var2 = this.dims.indexOf(ResourceLocation.parse(var1.dim()));
         if (var2 >= 0) {
            this.dimIndex = var2;
            this.dimButton.setMessage(this.dimLabel());
         }

         this.xBox.setValue(Integer.toString(var1.x()));
         this.zBox.setValue(Integer.toString(var1.z()));
         this.savedButton.setMessage(Component.literal(var1.name()));
      }
   }

   private void sendTarget() {
      try {
         int var1 = Integer.parseInt(this.xBox.getValue());
         int var2 = Integer.parseInt(this.zBox.getValue());
         PacketDistributor.sendToServer(new Action(this.pos, 0, (ResourceLocation)this.dims.get(this.dimIndex), var1, var2), new CustomPacketPayload[0]);
      } catch (NumberFormatException | IndexOutOfBoundsException var3) {
      }
   }

   private void send(int var1) {
      if (!this.dims.isEmpty()) {
         PacketDistributor.sendToServer(new Action(this.pos, var1, (ResourceLocation)this.dims.get(this.dimIndex), 0, 0), new CustomPacketPayload[0]);
      }
   }

   public void tick() {
      RiftSpireBlockEntity var1 = this.be();
      if (var1 == null) {
         this.onClose();
      } else {
         boolean var2 = var1.getState() == State.IDLE;

         for (AbstractWidget var6 : new AbstractWidget[]{
            this.dimButton, this.xBox, this.zBox, this.setButton, this.savedButton, this.linkButton, this.startButton, this.stopButton, this.throttleButton
         }) {
            var6.visible = !this.showInfo;
         }

         this.startButton.active = var2 && var1.isFormed();
         this.stopButton.active = var1.getState() == State.RUNUP || var1.getState() == State.OPEN;
         this.throttleButton.setMessage(throttleLabel(var1.throttle()));
         this.throttleButton.active = !var1.overloading();
         this.dimButton.active = var2;
         this.setButton.active = var2;
         this.linkButton.active = var2 && var1.getLink() != null;
         this.xBox.setEditable(var2);
         this.zBox.setEditable(var2);
      }
   }

   private void check(GuiGraphics var1, int var2, boolean var3, Component var4, Component var5) {
      var1.drawString(this.font, var3 ? "✔" : "✖", this.left + 10 + 2, var2, var3 ? 7139466 : 16738922, false);
      var1.drawString(this.font, var4, this.left + 10 + 14, var2, 15262964, false);
      this.one(var1, var5, this.left + 100, var2, 230, var3 ? 10133688 : 16756848);
   }

   private void one(GuiGraphics var1, Component var2, int var3, int var4, int var5, int var6) {
      List var7 = this.font.split(var2, var5);
      if (!var7.isEmpty()) {
         var1.drawString(this.font, (FormattedCharSequence)var7.get(0), var3, var4, var6, false);
      }
   }

   public boolean mouseScrolled(double var1, double var3, double var5, double var7) {
      if (this.showInfo) {
         this.scroll = Math.max(0, this.scroll - (int)(var7 * 12.0));
         return true;
      } else {
         return super.mouseScrolled(var1, var3, var5, var7);
      }
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      super.render(var1, var2, var3, var4);
      RiftSpireBlockEntity var5 = this.be();
      if (var5 != null) {
         var1.drawString(this.font, this.title.copy().withStyle(ChatFormatting.LIGHT_PURPLE), this.left + 10, this.top + 8, 16777215, false);

         String var6 = switch (var5.getState()) {
            case IDLE -> "idle";
            case RUNUP -> {
               float var7 = var5.progress(var4);
               yield var7 < 0.25F ? "spool" : (var7 < 0.55F ? "charge" : (var7 < 0.62F ? "fire" : "tear"));
            }
            case OPEN -> "open";
            case SEAL -> "seal";
            default -> throw new MatchException(null, null);
         };
         MutableComponent var22 = Component.translatable("ui.riftwalk.spire.state." + var6).withStyle(ChatFormatting.AQUA);
         var1.drawString(this.font, var22, this.left + 340 - 10 - 52 - this.font.width(var22), this.top + 8, 16777215, false);
         if (this.showInfo) {
            int var23 = this.left + 10;
            int var27 = this.top + 26;
            int var28 = this.top + 250 - 8;
            ArrayList var29 = new ArrayList();

            for (String[] var39 : INFO) {
               var29.add(new Object[]{Component.translatable(var39[0]).withStyle(ChatFormatting.LIGHT_PURPLE).getVisualOrderText(), 16777215, 11});

               for (FormattedCharSequence var43 : this.font.split(Component.translatable(var39[1]), 314)) {
                  var29.add(new Object[]{var43, 13617887, 10});
               }

               var29.add(new Object[]{null, 0, 4});
            }

            int var31 = 0;

            for (Object[] var36 : (java.lang.Iterable<Object[]>)(Object)var29) {
               var31 += (Integer)var36[2];
            }

            this.scroll = Math.min(this.scroll, Math.max(0, var31 - (var28 - var27)));
            var1.enableScissor(var23, var27, this.left + 340 - 10, var28);
            int var34 = var27 - this.scroll;

            for (Object[] var40 : (java.lang.Iterable<Object[]>)(Object)var29) {
               if (var40[0] != null) {
                  var1.drawString(this.font, (FormattedCharSequence)var40[0], var23 + ((Integer)var40[2] == 10 ? 4 : 0), var34, (Integer)var40[1], false);
               }

               var34 += (Integer)var40[2];
            }

            var1.disableScissor();
            if (var31 > var28 - var27) {
               int var38 = Math.max(12, (var28 - var27) * (var28 - var27) / var31);
               int var41 = var27 + (var28 - var27 - var38) * this.scroll / Math.max(1, var31 - (var28 - var27));
               var1.fill(this.left + 340 - 6, var41, this.left + 340 - 4, var41 + var38, -9813840);
            }
         } else {
            boolean var8 = var5.isFormed();
            int var9 = this.top + 28;
            this.check(
               var1,
               var9,
               var8,
               Component.translatable("ui.riftwalk.spire.check.foundation"),
               var8
                  ? Component.translatable("ui.riftwalk.spire.check.foundation.ok")
                  : Component.translatable("ui.riftwalk.spire.check.foundation.missing", new Object[]{var5.getRingCount(), 169})
            );
            int var10 = var5.clientPortCount();
            boolean var11 = var5.energyFraction() >= 0.999F;
            boolean var12 = var10 > 0 && (var5.inRate() > 0 || var11 || var5.getState() == State.OPEN);
            var9 += 14;
            this.check(
               var1,
               var9,
               var12,
               Component.translatable("ui.riftwalk.spire.check.power"),
               var10 == 0
                  ? Component.translatable("ui.riftwalk.spire.check.power.no_port")
                  : (
                     var5.inRate() > 0
                        ? Component.translatable("ui.riftwalk.spire.check.power.in", new Object[]{String.format("%,d", new Object[]{var5.inRate()}), var10})
                        : (
                           var11
                              ? Component.translatable("ui.riftwalk.spire.check.power.full", new Object[]{var10})
                              : Component.translatable("ui.riftwalk.spire.check.power.none", new Object[]{var10})
                        )
                  )
            );
            var9 += 14;
            var1.drawString(this.font, var11 ? "✔" : "✖", this.left + 10 + 2, var9, var11 ? 7139466 : 16738922, false);
            var1.drawString(this.font, Component.translatable("ui.riftwalk.spire.check.charge"), this.left + 10 + 14, var9, 15262964, false);
            String var13 = (int)(var5.energyFraction() * 100.0F) + "%";
            var1.drawString(this.font, var13, this.left + 100, var9, var11 ? 10133688 : 16756848, false);
            int var14 = this.left + 100 + 30;
            int var15 = 200;
            var1.fill(var14, var9 + 1, var14 + var15, var9 + 7, -15068122);
            var1.fill(var14, var9 + 1, var14 + (int)(var15 * var5.energyFraction()), var9 + 7, var11 ? -5213953 : -9420608);
            var1.renderOutline(var14 - 1, var9, var15 + 2, 8, -12964776);
            if (var2 >= var14 && var2 < var14 + var15 && var3 >= var9 && var3 < var9 + 8) {
               var1.renderTooltip(
                  this.font,
                  Component.translatable(
                     "ui.riftwalk.spire.check.charge.fe",
                     new Object[]{
                        String.format("%,d", new Object[]{var5.getEnergy().getEnergyStored()}),
                        String.format("%,d", new Object[]{var5.getEnergy().getMaxEnergyStored()})
                     }
                  ),
                  var2,
                  var3
               );
            }

            var9 += 14;
            this.check(
               var1,
               var9,
               var5.hasTarget(),
               Component.translatable("ui.riftwalk.spire.check.target"),
               var5.hasTarget()
                  ? Component.translatable(
                     "ui.riftwalk.spire.target", new Object[]{var5.targetX(), var5.targetZ(), RiftCoordinateScreen.dimName(var5.getTargetDim().location())}
                  )
                  : Component.translatable("ui.riftwalk.spire.no_target")
            );
            String var16 = var5.getStatus();
            boolean var17 = var16.endsWith("starved")
               || var16.endsWith("need_charge")
               || var16.endsWith("need_target")
               || var16.endsWith("bad_dim")
               || var16.endsWith("claimed")
               || var16.endsWith("disabled")
               || var16.endsWith("no_generator_target")
               || var16.endsWith("outside_border")
               || var16.endsWith("estop")
               || var16.endsWith("ruptured")
               || var16.endsWith("burnt")
               || var16.endsWith("locked");
            boolean var18 = var8 && var11 && var5.hasTarget();
            if (var5.overloading()) {
               var17 = true;
               var16 = "ui.riftwalk.spire.status.overload";
            }

            MutableComponent var19 = var5.overloading()
               ? Component.translatable("ui.riftwalk.spire.board.overload", new Object[]{var5.overloadSecondsLeft()})
                  .append(" ")
                  .append(Component.translatable("ui.riftwalk.spire.status.locked"))
               : (
                  var5.burntOut() && var5.getState() == State.IDLE
                     ? Component.translatable("ui.riftwalk.spire.board.burnt", new Object[]{var5.burntSecondsLeft()})
                     : (
                        var17
                           ? Component.translatable(var16)
                           : (
                              var5.getState() == State.OPEN
                                 ? Component.translatable("ui.riftwalk.spire.status.strain", new Object[]{(int)(var5.strainFraction() * 100.0F)})
                                 : Component.translatable("ui.riftwalk.spire.check.start")
                           )
                     )
               );
            int var20 = var17 ? 16740464 : (!var18 && var5.getState() == State.IDLE ? 9078432 : 12118216);
            this.one(var1, var19, this.left + 10 + 2, this.top + 92, 316, var20);
            MutableComponent var21 = var5.getLink() != null
               ? Component.translatable("ui.riftwalk.spire.link", new Object[]{var5.getLink().getX(), var5.getLink().getY(), var5.getLink().getZ()})
               : Component.translatable("ui.riftwalk.spire.no_link", new Object[]{160});
            this.one(var1, var21, this.left + 10 + 2, this.top + 106, 316, var5.getLink() != null ? 8442111 : 9079456);
            var1.drawString(
               this.font,
               Component.translatable("ui.riftwalk.spire.section.destination").withStyle(ChatFormatting.GRAY),
               this.left + 10,
               this.top + 124,
               16777215,
               false
            );
         }
      }
   }

   public void renderBackground(GuiGraphics var1, int var2, int var3, float var4) {
      super.renderBackground(var1, var2, var3, var4);
      var1.fill(this.left, this.top, this.left + 340, this.top + 250, -301200876);
      var1.renderOutline(this.left, this.top, 340, 250, -9813840);
      var1.fill(this.left + 10, this.top + 21, this.left + 340 - 10, this.top + 22, -14016448);
      if (!this.showInfo) {
         var1.fill(this.left + 10, this.top + 92 - 5, this.left + 340 - 10, this.top + 92 - 4, -14016448);
         var1.fill(this.left + 10, this.top + 124 - 6, this.left + 340 - 10, this.top + 124 - 5, -14016448);
         var1.fill(this.left + 10, this.top + 250 - 37, this.left + 340 - 10, this.top + 250 - 36, -14016448);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }
}
