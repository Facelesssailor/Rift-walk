package com.riftwalk.client;

import com.riftwalk.network.OpenRiftScreenPayload;
import com.riftwalk.network.RiftDestinationPayload;
import com.riftwalk.network.OpenRiftScreenPayload.DimOption;
import com.riftwalk.travel.RiftCost;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class RiftCoordinateScreen extends Screen {
   private static final int PANEL_W = 260;
   private static final int PANEL_H = 214;
   private final int maxRange;
   private final int manaPer1000;
   private final int crossDimMana;
   private final boolean freeMana;
   private final boolean grand;
   private final List<DimOption> dims;
   private int dimIndex;
   private double hereScale = 1.0;
   private EditBox xBox;
   private EditBox yBox;
   private EditBox zBox;
   private Button dimButton;
   private Button openButton;
   private String[] autofill = new String[3];
   private boolean answered;
   private int ticks;

   public RiftCoordinateScreen(OpenRiftScreenPayload var1) {
      super(Component.translatable(var1.grand() ? "ui.riftwalk.screen.title_grand" : "ui.riftwalk.screen.title"));
      this.grand = var1.grand();
      this.maxRange = var1.maxRange();
      this.manaPer1000 = var1.manaPer1000();
      this.crossDimMana = var1.crossDimMana();
      this.freeMana = var1.freeMana();
      this.dims = new ArrayList(var1.dimensions());
   }

   private ResourceLocation currentDimId() {
      return this.minecraft.player.level().dimension().location();
   }

   private DimOption selected() {
      return (DimOption)this.dims.get(this.dimIndex);
   }

   private boolean isCrossDim() {
      return !this.selected().id().equals(this.currentDimId());
   }

   private Vec3 hereInSelected() {
      return RiftCost.convert(this.minecraft.player.position(), this.hereScale, this.selected().coordinateScale());
   }

   protected void init() {
      ResourceLocation var1 = this.currentDimId();
      int var2 = -1;

      for (int var3 = 0; var3 < this.dims.size(); var3++) {
         if (((DimOption)this.dims.get(var3)).id().equals(var1)) {
            var2 = var3;
         }
      }

      if (var2 < 0) {
         this.dims.add(0, new DimOption(var1, this.minecraft.player.level().dimensionType().coordinateScale()));
         var2 = 0;
      }

      this.hereScale = ((DimOption)this.dims.get(var2)).coordinateScale();
      if (this.xBox == null) {
         this.dimIndex = var2;
      }

      int var13 = (this.width - 260) / 2;
      int var4 = (this.height - 214) / 2;
      this.dimButton = (Button)this.addRenderableWidget(
         Button.builder(this.dimLabel(), var1x -> this.cycleDimension()).bounds(var13 + 30, var4 + 42, 200, 20).build()
      );
      this.dimButton.active = this.dims.size() > 1;
      int var5 = 66;
      int var6 = 10;
      int var7 = var13 + (260 - (var5 * 3 + var6 * 2)) / 2;
      int var8 = var4 + 86;
      String var9 = this.xBox != null ? this.xBox.getValue() : null;
      String var10 = this.yBox != null ? this.yBox.getValue() : null;
      String var11 = this.zBox != null ? this.zBox.getValue() : null;
      this.xBox = this.coordBox(var7, var8, var5, "X");
      this.yBox = this.coordBox(var7 + var5 + var6, var8, var5, "Y");
      this.zBox = this.coordBox(var7 + (var5 + var6) * 2, var8, var5, "Z");
      if (var9 != null) {
         this.xBox.setValue(var9);
         this.yBox.setValue(var10);
         this.zBox.setValue(var11);
      } else {
         this.fillCurrent();
      }

      this.setInitialFocus(this.xBox);
      int var12 = var4 + 214 - 30;
      this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.screen.here"), var1x -> this.fillCurrent()).bounds(var13 + 12, var12, 60, 20).build()
      );
      this.openButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.screen.open"), var1x -> this.submit()).bounds(var13 + 80, var12, 100, 20).build()
      );
      this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.screen.cancel"), var1x -> this.onClose()).bounds(var13 + 188, var12, 60, 20).build()
      );
   }

   private Component dimLabel() {
      return Component.translatable("ui.riftwalk.screen.dimension", new Object[]{dimName(this.selected().id())});
   }

   public static Component dimName(ResourceLocation var0) {
      String var1 = var0.getPath().replace('_', ' ');
      String var2 = var1.isEmpty() ? var0.toString() : Character.toUpperCase(var1.charAt(0)) + var1.substring(1);
      return Component.translatableWithFallback("dimension." + var0.getNamespace() + "." + var0.getPath(), var2);
   }

   private void cycleDimension() {
      boolean var1 = this.xBox.getValue().equals(this.autofill[0])
         && this.yBox.getValue().equals(this.autofill[1])
         && this.zBox.getValue().equals(this.autofill[2]);
      this.dimIndex = (this.dimIndex + 1) % this.dims.size();
      this.dimButton.setMessage(this.dimLabel());
      if (var1) {
         this.fillCurrent();
      }
   }

   private EditBox coordBox(int var1, int var2, int var3, String var4) {
      EditBox var5 = new EditBox(this.font, var1, var2, var3, 18, Component.literal(var4));
      var5.setMaxLength(12);
      var5.setFilter(var0 -> var0.matches("[~\\-0-9.]*"));
      this.addRenderableWidget(var5);
      return var5;
   }

   private void fillCurrent() {
      Vec3 var1 = this.hereInSelected();
      this.autofill = new String[]{Integer.toString(Mth.floor(var1.x)), Integer.toString(Mth.floor(var1.y)), Integer.toString(Mth.floor(var1.z))};
      this.xBox.setValue(this.autofill[0]);
      this.yBox.setValue(this.autofill[1]);
      this.zBox.setValue(this.autofill[2]);
   }

   private static OptionalDouble parse(String var0, double var1) {
      String var3 = var0.trim();
      if (var3.isEmpty()) {
         return OptionalDouble.empty();
      }

      try {
         if (var3.startsWith("~")) {
            String var4 = var3.substring(1);
            return OptionalDouble.of(var1 + (var4.isEmpty() ? 0.0 : Double.parseDouble(var4)));
         } else {
            return OptionalDouble.of(Double.parseDouble(var3));
         }
      } catch (NumberFormatException var5) {
         return OptionalDouble.empty();
      }
   }

   private Vec3 destination() {
      Vec3 var1 = this.hereInSelected();
      OptionalDouble var2 = parse(this.xBox.getValue(), Mth.floor(var1.x));
      OptionalDouble var3 = parse(this.yBox.getValue(), Mth.floor(var1.y));
      OptionalDouble var4 = parse(this.zBox.getValue(), Mth.floor(var1.z));
      return !var2.isEmpty() && !var3.isEmpty() && !var4.isEmpty() ? new Vec3(var2.getAsDouble(), var3.getAsDouble(), var4.getAsDouble()) : null;
   }

   private double distanceTo(Vec3 var1) {
      return RiftCost.distance(this.minecraft.player.position(), this.hereScale, this.selected().coordinateScale(), var1);
   }

   private int extraMana(double var1) {
      return RiftCost.extraMana(var1, this.isCrossDim(), this.manaPer1000, this.crossDimMana);
   }

   private boolean canAfford(int var1) {
      return this.freeMana || var1 <= 0 || ClientMagicData.getPlayerMana() >= var1;
   }

   private boolean valid() {
      Vec3 var1 = this.destination();
      if (var1 == null) {
         return false;
      }

      double var2 = this.distanceTo(var1);
      return var2 <= this.maxRange && this.canAfford(this.extraMana(var2));
   }

   private void submit() {
      if (this.valid()) {
         Vec3 var1 = this.destination();
         this.answered = true;
         PacketDistributor.sendToServer(new RiftDestinationPayload(true, this.selected().id(), var1.x, var1.y, var1.z), new CustomPacketPayload[0]);
         this.minecraft.setScreen(null);
      }
   }

   public void onClose() {
      this.sendCancelOnce();
      super.onClose();
   }

   public void removed() {
      this.sendCancelOnce();
      super.removed();
   }

   private void sendCancelOnce() {
      if (!this.answered) {
         this.answered = true;
         PacketDistributor.sendToServer(RiftDestinationPayload.cancel(), new CustomPacketPayload[0]);
      }
   }

   public boolean keyPressed(int var1, int var2, int var3) {
      if (var1 != 257 && var1 != 335) {
         return super.keyPressed(var1, var2, var3);
      }

      this.submit();
      return true;
   }

   public void tick() {
      super.tick();
      this.ticks++;
      boolean var1 = this.valid();
      this.openButton.active = var1;
      Vec3 var2 = this.destination();
      boolean var3 = var2 != null && this.distanceTo(var2) <= this.maxRange && !this.canAfford(this.extraMana(this.distanceTo(var2)));
      this.openButton.setMessage(Component.translatable(var3 ? "ui.riftwalk.screen.no_mana" : "ui.riftwalk.screen.open"));
   }

   public void renderBackground(GuiGraphics var1, int var2, int var3, float var4) {
      super.renderBackground(var1, var2, var3, var4);
      int var5 = (this.width - 260) / 2;
      int var6 = (this.height - 214) / 2;
      boolean var7 = this.dims.size() > this.dimIndex && this.isCrossDim();
      int var8 = this.grand ? -266464252 : (var7 ? -266205168 : -267122654);
      int var9 = this.grand ? (var7 ? -263579128 : -263900920) : (var7 ? -263580640 : -265679030);
      int var10 = this.grand ? 16765562 : (var7 ? 16747068 : 11554047);
      var1.fillGradient(var5, var6, var5 + 260, var6 + 214, var8, var9);
      int var11 = (int)(140.0 + 90.0 * Math.sin((this.ticks + var4) * 0.15));
      var1.renderOutline(var5, var6, 260, 214, var11 << 24 | var10);
      var1.renderOutline(var5 + 2, var6 + 2, 256, 210, 1610612736 | var10);
      drawSwirl(var1, var5 + 130, var6 + 18, this.ticks + var4, var10);
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      super.render(var1, var2, var3, var4);
      int var5 = (this.width - 260) / 2;
      int var6 = (this.height - 214) / 2;
      int var7 = var5 + 130;
      var1.drawCenteredString(this.font, this.title.copy().withStyle(var0 -> var0.withBold(true)), var7, var6 + 10, this.grand ? 16770984 : 15120639);
      var1.drawCenteredString(this.font, Component.translatable("ui.riftwalk.screen.subtitle"), var7, var6 + 25, 12166102);
      var1.drawCenteredString(this.font, "X", this.xBox.getX() + this.xBox.getWidth() / 2, this.xBox.getY() - 11, 16743129);
      var1.drawCenteredString(this.font, "Y", this.yBox.getX() + this.yBox.getWidth() / 2, this.yBox.getY() - 11, 16743129);
      var1.drawCenteredString(this.font, "Z", this.zBox.getX() + this.zBox.getWidth() / 2, this.zBox.getY() - 11, 16743129);
      Vec3 var8 = this.destination();
      int var9 = var6 + 114;
      if (var8 == null) {
         var1.drawCenteredString(this.font, Component.translatable("ui.riftwalk.screen.invalid"), var7, var9, 16736352);
      } else {
         double var10 = this.distanceTo(var8);
         int var12 = Mth.floor(var10);
         if (var12 > this.maxRange) {
            var1.drawCenteredString(this.font, Component.translatable("ui.riftwalk.screen.too_far", new Object[]{fmt(this.maxRange)}), var7, var9, 16736352);
         } else {
            var1.drawCenteredString(
               this.font, Component.translatable("ui.riftwalk.screen.distance", new Object[]{fmt(var12), fmt(this.maxRange)}), var7, var9, 9240500
            );
         }

         int var13 = this.extraMana(var10);
         MutableComponent var14;
         int var15;
         if (this.freeMana) {
            var14 = Component.translatable("ui.riftwalk.screen.mana_free");
            var15 = 9226495;
         } else if (var13 <= 0) {
            var14 = Component.translatable("ui.riftwalk.screen.mana_none");
            var15 = 9226495;
         } else {
            var14 = Component.translatable("ui.riftwalk.screen.mana", new Object[]{var13, ClientMagicData.getPlayerMana()});
            var15 = this.canAfford(var13) ? 9226495 : 16736352;
         }

         var1.drawCenteredString(this.font, var14, var7, var9 + 13, var15);
         if (this.isCrossDim()) {
            var1.drawCenteredString(
               this.font, Component.translatable("ui.riftwalk.screen.cross_dim", new Object[]{this.crossDimMana}), var7, var9 + 26, 16756848
            );
         }
      }

      var1.drawCenteredString(this.font, Component.translatable("ui.riftwalk.screen.hint"), var7, var6 + 214 - 46, 9271976);
   }

   private static String fmt(int var0) {
      return String.format("%,d", new Object[]{var0});
   }

   private static void drawSwirl(GuiGraphics var0, int var1, int var2, float var3, int var4) {
      for (int var5 = 0; var5 < 12; var5++) {
         float var6 = var3 * 0.08F + var5 * (float) (Math.PI / 6);
         int var7 = var1 + (int)(Mth.cos(var6) * 105.0F);
         int var8 = var2 + (int)(Mth.sin(var6) * 7.0F);
         int var9 = (int)(90.0F + 80.0F * Mth.sin(var3 * 0.2F + var5));
         var0.fill(var7 - 1, var8 - 1, var7 + 1, var8 + 1, var9 << 24 | var4);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }
}
