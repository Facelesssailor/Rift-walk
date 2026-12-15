package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.client.RiftFavorites.Fav;
import com.riftwalk.compat.maps.MapMarkers;
import com.riftwalk.machine.RiftProjectorBlockEntity;
import com.riftwalk.machine.RiftProjectorMenu;
import com.riftwalk.machine.RiftProjectorBlockEntity.State;
import com.riftwalk.network.ProjectorActionPayload;
import com.riftwalk.network.OpenRiftScreenPayload.DimOption;
import com.riftwalk.travel.RiftCost;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public class RiftProjectorScreen extends AbstractContainerScreen<RiftProjectorMenu> {
   private static final int BAR_X = 10;
   private static final int BAR_Y = 28;
   private static final int BAR_W = 12;
   private static final int BAR_H = 74;
   private final List<DimOption> dims;
   private int dimIndex;
   private EditBox xBox;
   private EditBox yBox;
   private EditBox zBox;
   private Button setButton;
   private Button dimButton;
   private Button openButton;
   private Button redstoneButton;
   private static final int FAV_W = 124;
   private static final int FAV_ROWS = 7;
   private EditBox favName;
   private Button favSave;
   private Button favPrev;
   private Button favNext;
   private final Button[] favGo = new Button[7];
   private final Button[] favDel = new Button[7];
   private int favPage;
   private List<Fav> external = List.of();
   private boolean spreading;
   private float shownNeed = -1.0F;

   public RiftProjectorScreen(RiftProjectorMenu var1, Inventory var2, Component var3) {
      super(var1, var2, var3);
      this.imageWidth = 250;
      this.imageHeight = 222;
      this.inventoryLabelX = 44;
      this.inventoryLabelY = 129;
      this.dims = new ArrayList(var1.getDims());
   }

   private RiftProjectorBlockEntity be() {
      return ((RiftProjectorMenu)this.menu).getBlockEntity();
   }

   private ResourceLocation hereDim() {
      return this.minecraft.player.level().dimension().location();
   }

   private double scaleOf(ResourceLocation var1) {
      for (DimOption var3 : this.dims) {
         if (var3.id().equals(var1)) {
            return var3.coordinateScale();
         }
      }

      return 1.0;
   }

   protected void init() {
      super.init();
      this.leftPos = Math.max(2, (this.width - this.imageWidth - 124 - 4) / 2);
      if (this.dims.stream().noneMatch(var1x -> var1x.id().equals(this.hereDim()))) {
         this.dims.add(0, new DimOption(this.hereDim(), this.minecraft.player.level().dimensionType().coordinateScale()));
      }

      RiftProjectorBlockEntity var1 = this.be();
      ResourceLocation var2 = var1 != null && var1.getTargetDim() != null ? var1.getTargetDim().location() : this.hereDim();
      this.dimIndex = 0;

      for (int var3 = 0; var3 < this.dims.size(); var3++) {
         if (((DimOption)this.dims.get(var3)).id().equals(var2)) {
            this.dimIndex = var3;
         }
      }

      int var5 = this.leftPos + 34;
      this.dimButton = (Button)this.addRenderableWidget(Button.builder(this.dimLabel(), var1x -> {
         this.dimIndex = (this.dimIndex + 1) % this.dims.size();
         var1x.setMessage(this.dimLabel());
      }).bounds(var5, this.topPos + 28, 206, 18).build());
      this.dimButton.active = this.dims.size() > 1;
      Vec3 var4 = var1 != null && var1.getTarget() != null ? var1.getTarget() : this.minecraft.player.position();
      this.xBox = this.box(var5, "X", var4.x);
      this.yBox = this.box(var5 + 72, "Y", var4.y);
      this.zBox = this.box(var5 + 144, "Z", var4.z);
      this.setButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("ui.riftwalk.projector.set_target"), var1x -> this.lockIn())
            .bounds(var5, this.topPos + 106, 58, 20)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.projector.set_target.tip")))
            .build()
      );
      this.openButton = (Button)this.addRenderableWidget(Button.builder(Component.empty(), var1x -> {
         RiftProjectorBlockEntity var2x = this.be();
         this.send(var2x != null && var2x.getState() != State.IDLE ? 2 : 1);
      }).bounds(var5 + 62, this.topPos + 106, 68, 20).build());
      this.redstoneButton = (Button)this.addRenderableWidget(
         Button.builder(Component.empty(), var1x -> this.send(3)).bounds(var5 + 134, this.topPos + 106, 72, 20).build()
      );
      this.initFavorites();
      this.refreshButtons();
   }

   private int favX() {
      return this.leftPos + this.imageWidth + 4;
   }

   private void initFavorites() {
      int var1 = this.favX();
      int var2 = this.topPos;
      this.favName = new EditBox(this.font, var1 + 5, var2 + 22, 92, 16, Component.translatable("ui.riftwalk.favorites.name_hint"));
      this.favName.setMaxLength(24);
      this.favName.setHint(Component.translatable("ui.riftwalk.favorites.name_hint").withStyle(ChatFormatting.DARK_GRAY));
      this.addRenderableWidget(this.favName);
      this.favSave = (Button)this.addRenderableWidget(
         Button.builder(Component.literal("+"), var1x -> this.saveFavorite())
            .bounds(var1 + 124 - 24, var2 + 21, 20, 18)
            .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.favorites.save.tip")))
            .build()
      );

      for (int var3 = 0; var3 < 7; var3++) {
         int var4 = var3;
         this.favGo[var3] = (Button)this.addRenderableWidget(
            Button.builder(Component.empty(), var2x -> this.useFavorite(var4)).bounds(var1 + 4, var2 + 44 + var3 * 21, 98, 19).build()
         );
         this.favDel[var3] = (Button)this.addRenderableWidget(
            Button.builder(Component.literal("x"), var2x -> this.deleteFavorite(var4))
               .bounds(var1 + 124 - 21, var2 + 44 + var3 * 21, 17, 19)
               .tooltip(Tooltip.create(Component.translatable("ui.riftwalk.favorites.delete.tip")))
               .build()
         );
      }

      this.favPrev = (Button)this.addRenderableWidget(Button.builder(Component.literal("<"), var1x -> {
         this.favPage--;
         this.refreshFavorites();
      }).bounds(var1 + 4, var2 + this.imageHeight - 24, 20, 18).build());
      this.favNext = (Button)this.addRenderableWidget(Button.builder(Component.literal(">"), var1x -> {
         this.favPage++;
         this.refreshFavorites();
      }).bounds(var1 + 124 - 24, var2 + this.imageHeight - 24, 20, 18).build());
      this.external = MapMarkers.externalDestinations();
      this.refreshFavorites();
   }

   private List<Fav> shownFavorites() {
      if (this.external.isEmpty()) {
         return RiftFavorites.list();
      }

      ArrayList var1 = new ArrayList(RiftFavorites.list());
      var1.addAll(this.external);
      return var1;
   }

   private Fav favAt(int var1) {
      List var2 = this.shownFavorites();
      int var3 = this.favPage * 7 + var1;
      return var3 >= 0 && var3 < var2.size() ? (Fav)var2.get(var3) : null;
   }

   private int dimIndexOf(String var1) {
      for (int var2 = 0; var2 < this.dims.size(); var2++) {
         if (((DimOption)this.dims.get(var2)).id().toString().equals(var1)) {
            return var2;
         }
      }

      return -1;
   }

   private void refreshFavorites() {
      if (this.favGo[0] != null) {
         int var1 = Math.max(1, (this.shownFavorites().size() + 7 - 1) / 7);
         this.favPage = Mth.clamp(this.favPage, 0, var1 - 1);
         RiftProjectorBlockEntity var2 = this.be();
         boolean var3 = var2 == null || var2.getState() == State.IDLE;

         for (int var4 = 0; var4 < 7; var4++) {
            Fav var5 = this.favAt(var4);
            this.favGo[var4].visible = this.favDel[var4].visible = var5 != null;
            if (var5 != null) {
               if (this.external.contains(var5) && !RiftFavorites.list().contains(var5)) {
                  this.favDel[var4].visible = false;
               }

               String var6 = var5.name();

               while (this.font.width(var6) > 90 && var6.length() > 1) {
                  var6 = var6.substring(0, var6.length() - 1);
               }

               if (!var6.equals(var5.name())) {
                  var6 = var6.substring(0, Math.max(1, var6.length() - 1)) + "…";
               }

               this.favGo[var4].setMessage(Component.literal(var6));
               boolean var7 = this.dimIndexOf(var5.dim()) >= 0;
               this.favGo[var4].active = var3 && var7;
               MutableComponent var8 = Component.translatable(
                  "ui.riftwalk.favorites.where", new Object[]{var5.x(), var5.y(), var5.z(), RiftCoordinateScreen.dimName(ResourceLocation.parse(var5.dim()))}
               );
               MutableComponent var9 = !var7
                  ? Component.translatable("ui.riftwalk.favorites.unreachable").withStyle(ChatFormatting.RED)
                  : (
                     !var3
                        ? Component.translatable("ui.riftwalk.projector.locked_active").withStyle(ChatFormatting.GOLD)
                        : Component.translatable("ui.riftwalk.favorites.go.tip").withStyle(ChatFormatting.GRAY)
                  );
               this.favGo[var4]
                  .setTooltip(Tooltip.create(Component.literal(var5.name()).withStyle(ChatFormatting.AQUA).append("\n").append(var8).append("\n").append(var9)));
            }
         }

         this.favPrev.visible = this.favNext.visible = var1 > 1;
         this.favPrev.active = this.favPage > 0;
         this.favNext.active = this.favPage < var1 - 1;
         Vec3 var10 = this.typedTarget();
         this.favSave.active = var10 != null;
      }
   }

   private void saveFavorite() {
      Vec3 var1 = this.typedTarget();
      if (var1 != null) {
         String var2 = this.favName.getValue().trim();
         if (var2.isEmpty()) {
            var2 = Component.translatable("ui.riftwalk.favorites.default_name", new Object[]{RiftFavorites.list().size() + 1}).getString();
         }

         RiftFavorites.add(new Fav(var2, ((DimOption)this.dims.get(this.dimIndex)).id().toString(), Mth.floor(var1.x), Mth.floor(var1.y), Mth.floor(var1.z)));
         this.favName.setValue("");
         this.favPage = (RiftFavorites.list().size() - 1) / 7;
         this.refreshFavorites();
      }
   }

   private void useFavorite(int var1) {
      Fav var2 = this.favAt(var1);
      if (var2 != null) {
         RiftProjectorBlockEntity var3 = this.be();
         if (var3 == null || var3.getState() == State.IDLE) {
            int var4 = this.dimIndexOf(var2.dim());
            if (var4 >= 0) {
               this.dimIndex = var4;
               this.dimButton.setMessage(this.dimLabel());
               this.spreading = true;
               this.xBox.setValue(Integer.toString(var2.x()));
               this.yBox.setValue(Integer.toString(var2.y()));
               this.zBox.setValue(Integer.toString(var2.z()));
               this.spreading = false;
               this.lockIn();
            }
         }
      }
   }

   private void deleteFavorite(int var1) {
      Fav var2 = this.favAt(var1);
      if (var2 != null) {
         RiftFavorites.remove(var2);
         this.refreshFavorites();
      }
   }

   private EditBox box(int var1, String var2, double var3) {
      EditBox var5 = new EditBox(this.font, var1, this.topPos + 52, 62, 16, Component.literal(var2));
      var5.setMaxLength(40);
      var5.setFilter(var0 -> var0.matches("[~\\-0-9., ]*"));
      var5.setValue(Integer.toString(Mth.floor(var3)));
      var5.setHint(Component.literal(var2).withStyle(ChatFormatting.DARK_GRAY));
      var5.setResponder(var2x -> this.spread(var5, var2x));
      this.addRenderableWidget(var5);
      return var5;
   }

   private void spread(EditBox var1, String var2) {
      if (!this.spreading && this.xBox != null && this.yBox != null && this.zBox != null) {
         String[] var3 = var2.trim().split("[ ,]+");
         if (var3.length < 2) {
            if (var2.contains(" ") || var2.contains(",")) {
               this.spreading = true;
               var1.setValue(var2.replaceAll("[ ,]", ""));
               this.spreading = false;
            }
         } else {
            EditBox[] var4 = new EditBox[]{this.xBox, this.yBox, this.zBox};
            int var5 = var1 == this.xBox ? 0 : (var1 == this.yBox ? 1 : 2);
            this.spreading = true;

            for (int var6 = 0; var6 < var3.length && var5 + var6 < 3; var6++) {
               var4[var5 + var6].setValue(var3[var6]);
            }

            this.spreading = false;
            EditBox var7 = var4[Math.min(2, var5 + var3.length - 1)];
            this.setFocused(var7);
            var7.moveCursorToEnd(false);
         }
      }
   }

   private void lockIn() {
      RiftProjectorBlockEntity var1 = this.be();
      if (var1 == null || var1.getState() == State.IDLE) {
         Vec3 var2 = this.typedTarget();
         if (var2 != null) {
            this.spreading = true;
            this.xBox.setValue(Integer.toString(Mth.floor(var2.x)));
            this.yBox.setValue(Integer.toString(Mth.floor(var2.y)));
            this.zBox.setValue(Integer.toString(Mth.floor(var2.z)));
            this.spreading = false;
            this.send(0);
         }
      }
   }

   private Component dimLabel() {
      return Component.translatable("ui.riftwalk.screen.dimension", new Object[]{RiftCoordinateScreen.dimName(((DimOption)this.dims.get(this.dimIndex)).id())});
   }

   private static OptionalDouble parse(String var0, double var1) {
      String var3 = var0.trim();
      if (var3.isEmpty()) {
         return OptionalDouble.empty();
      }

      try {
         return var3.startsWith("~")
            ? OptionalDouble.of(var1 + (var3.length() == 1 ? 0.0 : Double.parseDouble(var3.substring(1))))
            : OptionalDouble.of(Double.parseDouble(var3));
      } catch (NumberFormatException var5) {
         return OptionalDouble.empty();
      }
   }

   private Vec3 typedTarget() {
      Vec3 var1 = RiftCost.convert(this.minecraft.player.position(), this.scaleOf(this.hereDim()), ((DimOption)this.dims.get(this.dimIndex)).coordinateScale());
      OptionalDouble var2 = parse(this.xBox.getValue(), Mth.floor(var1.x));
      OptionalDouble var3 = parse(this.yBox.getValue(), Mth.floor(var1.y));
      OptionalDouble var4 = parse(this.zBox.getValue(), Mth.floor(var1.z));
      return !var2.isEmpty() && !var3.isEmpty() && !var4.isEmpty() ? new Vec3(var2.getAsDouble(), var3.getAsDouble(), var4.getAsDouble()) : null;
   }

   private double typedDistance() {
      Vec3 var1 = this.typedTarget();
      return var1 == null
         ? -1.0
         : RiftCost.distance(
            Vec3.atCenterOf(((RiftProjectorMenu)this.menu).getPos()),
            this.scaleOf(this.hereDim()),
            ((DimOption)this.dims.get(this.dimIndex)).coordinateScale(),
            var1
         );
   }

   private boolean typedCross() {
      return !((DimOption)this.dims.get(this.dimIndex)).id().equals(this.hereDim());
   }

   private int typedCostK() {
      double var1 = this.typedDistance();
      return !(var1 < 0.0) && !RiftProjectorBlockEntity.isBeyondLimit(var1) ? RiftProjectorBlockEntity.computeCost(var1, this.typedCross()) / 1000 : -1;
   }

   private boolean typedOverload() {
      double var1 = this.typedDistance();
      return var1 >= 0.0 && RiftProjectorBlockEntity.isOverloadDistance(var1) && !RiftProjectorBlockEntity.isBeyondLimit(var1);
   }

   private static boolean blink() {
      return System.currentTimeMillis() / 400L % 2L == 0L;
   }

   private void send(int var1) {
      Vec3 var2 = this.typedTarget();
      if (var2 != null || var1 != 0 && var1 != 1) {
         if (var2 == null) {
            var2 = Vec3.ZERO;
         }

         PacketDistributor.sendToServer(
            new ProjectorActionPayload(((RiftProjectorMenu)this.menu).getPos(), var1, ((DimOption)this.dims.get(this.dimIndex)).id(), var2.x, var2.y, var2.z),
            new CustomPacketPayload[0]
         );
      }
   }

   private void refreshButtons() {
      RiftProjectorBlockEntity var1 = this.be();
      State var2 = var1 != null ? var1.getState() : State.IDLE;
      String var3 = var2 == State.IDLE ? "ui.riftwalk.projector.use_console" : "ui.riftwalk.projector.close";
      this.openButton.setMessage(Component.translatable(var3));
      this.openButton.setTooltip(Tooltip.create(Component.translatable(var3 + ".tip")));
      this.openButton.active = var2 != State.IDLE && var2 != State.CLOSING;
      boolean var4 = var2 == State.IDLE;

      for (EditBox var8 : new EditBox[]{this.xBox, this.yBox, this.zBox}) {
         var8.setEditable(var4);
         var8.setTextColor(var4 ? 14737632 : 7370880);
      }

      this.dimButton.active = var4 && this.dims.size() > 1;
      this.setButton.active = var4;
      this.setButton.setTooltip(Tooltip.create(Component.translatable(var4 ? "ui.riftwalk.projector.set_target.tip" : "ui.riftwalk.projector.locked_active")));
      String var9 = var1 != null ? var1.getRedstoneMode().name().toLowerCase() : "level";
      this.redstoneButton.setMessage(Component.translatable("ui.riftwalk.projector.redstone." + var9));
      this.redstoneButton.setTooltip(Tooltip.create(Component.translatable("ui.riftwalk.projector.redstone." + var9 + ".tip")));
   }

   protected void containerTick() {
      super.containerTick();
      this.refreshButtons();
      this.refreshFavorites();
   }

   public boolean keyPressed(int var1, int var2, int var3) {
      if (this.getFocused() != this.favName || !this.favName.isFocused() || var1 != 257 && var1 != 335) {
         if (this.getFocused() instanceof EditBox var4 && var4.isFocused() && (var1 == 257 || var1 == 335)) {
            this.lockIn();
            return true;
         } else {
            return this.getFocused() instanceof EditBox var6 && var6.isFocused() && var1 != 256
               ? var6.keyPressed(var1, var2, var3) || var6.canConsumeInput()
               : super.keyPressed(var1, var2, var3);
         }
      } else {
         this.saveFavorite();
         return true;
      }
   }

   protected void renderBg(GuiGraphics var1, float var2, int var3, int var4) {
      int var5 = this.leftPos;
      int var6 = this.topPos;
      var1.fillGradient(var5, var6, var5 + this.imageWidth, var6 + this.imageHeight, -267380704, -267907048);
      var1.renderOutline(var5, var6, this.imageWidth, this.imageHeight, -13653800);
      var1.renderOutline(var5 + 2, var6 + 2, this.imageWidth - 4, this.imageHeight - 4, 1614203135);
      var1.fill(var5 + 30, var6 + 22, var5 + this.imageWidth - 6, var6 + 23, 1614203135);
      float var7 = Mth.clamp((float)((RiftProjectorMenu)this.menu).energyK() / ((RiftProjectorMenu)this.menu).capacityK(), 0.0F, 1.0F);
      int var8 = var5 + 10;
      int var9 = var6 + 28;
      var1.fill(var8 - 1, var9 - 1, var8 + 12 + 1, var9 + 74 + 1, -13653800);
      var1.fill(var8, var9, var8 + 12, var9 + 74, -16447476);
      int var10 = Math.round(74.0F * var7);
      float var11 = Mth.clamp(
         RiftProjectorBlockEntity.safeLimitCost(this.typedCross()) / 1000.0F / Math.max(1, ((RiftProjectorMenu)this.menu).capacityK()), 0.0F, 1.0F
      );
      int var12 = var9 + 74 - Math.round(74.0F * var11);

      for (int var13 = var9; var13 < var12; var13++) {
         if ((var13 - var9) / 2 % 2 == 0) {
            var1.fill(var8, var13, var8 + 12, var13 + 1, 1090461744);
         }
      }

      var1.fillGradient(var8, var9 + 74 - var10, var8 + 12, var9 + 74, -8391425, -14913576);
      if (var10 > var9 + 74 - var12) {
         var1.fillGradient(var8, var9 + 74 - var10, var8 + 12, var12, -34208, -4181936);
      }

      var1.fill(var8 - 4, var12, var8, var12 + 1, -49072);
      if (((RiftProjectorMenu)this.menu).openCostK() > 0) {
         int var20 = var9
            + 74
            - Math.round(74.0F * Mth.clamp((float)((RiftProjectorMenu)this.menu).openCostK() / ((RiftProjectorMenu)this.menu).capacityK(), 0.0F, 1.0F));
         var1.fill(var8 - 2, var20, var8 + 12 + 2, var20 + 1, -1056980928);
      }

      int var21 = this.typedCostK();
      if (var21 >= 0) {
         float var14 = Mth.clamp((float)var21 / Math.max(1, ((RiftProjectorMenu)this.menu).capacityK()), 0.0F, 1.0F);
         this.shownNeed = this.shownNeed < 0.0F ? var14 : Mth.lerp(0.25F, this.shownNeed, var14);
         int var15 = var9 + 74 - Math.round(74.0F * this.shownNeed);
         boolean var16 = var21 <= ((RiftProjectorMenu)this.menu).energyK();
         boolean var17 = var21 > ((RiftProjectorMenu)this.menu).capacityK();
         int var18 = var17 ? -49088 : (var16 ? -10420320 : -26064);
         if (this.typedOverload()) {
            var18 = blink() ? -53168 : -28512;
         }

         var1.fill(var8 - 1, var15, var8 + 12 + 1, var15 + 1, var18);

         for (int var19 = 0; var19 < 4; var19++) {
            var1.fill(var8 + 12 + 2 + var19, var15 - 3 + var19, var8 + 12 + 3 + var19, var15 + 4 - var19, var18);
         }

         if (!var16) {
            int var27 = var9 + 74 - var10;
            if (var15 < var27) {
               var1.fill(var8, var15 + 1, var8 + 12, var27, 1358928432);
            }
         }
      } else {
         this.shownNeed = -1.0F;
      }

      int var22 = this.favX();
      var1.fillGradient(var22, var6, var22 + 124, var6 + this.imageHeight, -267380704, -267907048);
      var1.renderOutline(var22, var6, 124, this.imageHeight, -13653800);
      var1.drawString(this.font, Component.translatable("ui.riftwalk.favorites.title"), var22 + 6, var6 + 8, 8382719, false);
      if (this.shownFavorites().isEmpty()) {
         List var23 = this.font.split(Component.translatable("ui.riftwalk.favorites.empty"), 112);

         for (int var25 = 0; var25 < var23.size(); var25++) {
            var1.drawString(this.font, (FormattedCharSequence)var23.get(var25), var22 + 6, var6 + 48 + var25 * 10, 7317696, false);
         }
      }

      slotFrame(var1, var5 + 9, var6 + 110, -13653800);

      for (int var24 = 0; var24 < 4; var24++) {
         for (int var26 = 0; var26 < 9; var26++) {
            slotFrame(var1, var5 + 44 + var26 * 18, var6 + (var24 < 3 ? 140 + var24 * 18 : 198), -13615028);
         }
      }
   }

   private static void slotFrame(GuiGraphics var0, int var1, int var2, int var3) {
      var0.fill(var1 - 1, var2 - 1, var1 + 17, var2 + 17, var3);
      var0.fill(var1, var2, var1 + 16, var2 + 16, -16051688);
   }

   protected void renderLabels(GuiGraphics var1, int var2, int var3) {
      var1.drawString(this.font, this.title, 8, 8, 8382719, false);
      var1.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 7317696, false);
      var1.drawString(this.font, Component.translatable("ui.riftwalk.projector.fuel"), 4, 100, 7317696, false);
      RiftProjectorBlockEntity var4 = this.be();
      State var5 = var4 != null ? var4.getState() : State.IDLE;

      int var6 = switch (var5) {
         case IDLE -> 10466496;
         case CHARGING, FIRING -> 16765024;
         case OPEN -> 6356912;
         case CLOSING -> 16748640;
         default -> throw new MatchException(null, null);
      };
      MutableComponent var7 = Component.translatable("ui.riftwalk.projector.state." + var5.name().toLowerCase());
      if (var4 != null && var4.isOverloading()) {
         int var19 = Math.max(0, (RiftProjectorBlockEntity.overloadLimitTicks() - var4.getOverloadTicks()) / 20);
         var7 = Component.translatable(var4.isCascade() ? "ui.riftwalk.projector.cascade_badge" : "ui.riftwalk.projector.overload_badge", new Object[]{var19});
         var6 = blink() ? 16728128 : 16756912;
      } else if (var4 != null && var4.isBrownout()) {
         int var8 = Math.max(0, (RiftProjectorBlockEntity.brownoutLimitTicks() - var4.getBrownoutTicks() + 19) / 20);
         var7 = Component.translatable("ui.riftwalk.projector.power_loss_badge", new Object[]{var8});
         var6 = blink() ? 16728128 : 16756912;
      } else if (var4 != null && var4.isRuptured() && var5 == State.IDLE) {
         var7 = Component.translatable("ui.riftwalk.projector.ruptured_badge", new Object[]{mmss(var4.getRuptureUntil() - var4.getLevel().getGameTime())});
         var6 = blink() ? 16728128 : 16756912;
      } else if (var4 != null && !var4.hasField() && var5 == State.IDLE) {
         var7 = Component.translatable("ui.riftwalk.projector.no_field_badge", new Object[]{Math.round(var4.getField() * 100.0F)});
         var6 = var4.getField() > 0.0F ? (blink() ? 13148415 : 9466048) : 16751152;
      } else if (var4 != null && var4.isOverloadTarget() && var5 == State.IDLE) {
         var7 = Component.translatable("ui.riftwalk.projector.unsafe_badge");
         var6 = 16751152;
      }

      var1.drawString(this.font, var7, this.imageWidth - 8 - this.font.width(var7), 8, var6, false);
      int var20 = 34;
      Vec3 var9 = this.typedTarget();
      if (var9 == null) {
         var1.drawString(this.font, Component.translatable("ui.riftwalk.screen.invalid"), var20, 74, 16736352, false);
      } else {
         double var10 = this.scaleOf(this.hereDim());
         double var12 = ((DimOption)this.dims.get(this.dimIndex)).coordinateScale();
         double var14 = RiftCost.distance(Vec3.atCenterOf(((RiftProjectorMenu)this.menu).getPos()), var10, var12, var9);
         boolean var16 = !((DimOption)this.dims.get(this.dimIndex)).id().equals(this.hereDim());
         int var17 = RiftProjectorBlockEntity.computeCost(var14, var16) / 1000;
         boolean var18 = RiftProjectorBlockEntity.isOverloadDistance(var14);
         if (RiftProjectorBlockEntity.isBeyondLimit(var14)) {
            var1.drawString(
               this.font,
               Component.translatable(
                  "ui.riftwalk.projector.beyond_limit_short", new Object[]{String.format("%,d", new Object[]{RiftConfig.get(RiftConfig.PROJECTOR_HARD_LIMIT)})}
               ),
               var20,
               74,
               16732240,
               false
            );
            var18 = false;
         } else {
            var1.drawString(
               this.font,
               Component.translatable(
                  "ui.riftwalk.projector.preview",
                  new Object[]{String.format("%,d", new Object[]{Mth.floor(var14)}), String.format("%,d", new Object[]{var17})}
               ),
               var20,
               74,
               var18 ? 16736368 : (var17 <= ((RiftProjectorMenu)this.menu).energyK() ? 9240544 : 16756832),
               false
            );
         }

         if (var18 && (var4 == null || var4.getStatus().isEmpty())) {
            var1.drawString(this.font, Component.translatable("ui.riftwalk.projector.past_safe"), var20, 96, blink() ? 16728144 : 16751264, false);
         }
      }

      if (var4 != null && var4.getTarget() != null && var4.getTargetDim() != null) {
         Vec3 var21 = var4.getTarget();
         var1.drawString(
            this.font,
            Component.translatable(
               "ui.riftwalk.projector.linked",
               new Object[]{Mth.floor(var21.x), Mth.floor(var21.y), Mth.floor(var21.z), RiftCoordinateScreen.dimName(var4.getTargetDim().location())}
            ),
            var20,
            86,
            7317696,
            false
         );
      }

      boolean var22 = var9 != null
         && RiftProjectorBlockEntity.isOverloadDistance(
            RiftCost.distance(
               Vec3.atCenterOf(((RiftProjectorMenu)this.menu).getPos()),
               this.scaleOf(this.hereDim()),
               ((DimOption)this.dims.get(this.dimIndex)).coordinateScale(),
               var9
            )
         );
      if (var4 != null && var4.getTarget() != null && var4.hasSurvey() && var4.getStatus().isEmpty() && !var22) {
         int var11 = var4.landIsDangerous() ? 16736352 : (var4.getLandFlags() == 0 ? 6356912 : 16760896);
         MutableComponent var25 = Component.translatable(
            "survey.riftwalk.gui", new Object[]{Component.translatable(var4.landVerdictKey(), new Object[]{var4.getLandFall(), var4.getLandShift()})}
         );
         var1.drawString(this.font, var25, var20, 96, var11, false);
      }

      if (var4 != null && !var4.getStatus().isEmpty()) {
         boolean var23 = "ui.riftwalk.projector.status.surveying".equals(var4.getStatus());
         boolean var26 = "ui.riftwalk.projector.status.meltdown_wreck".equals(var4.getStatus()) && var4.isWrecked();
         var1.drawString(
            this.font,
            var26
               ? Component.translatable("ui.riftwalk.projector.status.meltdown_wreck.timed", new Object[]{(int)Math.ceil(var4.wreckLeft(0.0F) / 20.0F)})
               : Component.translatable(var4.getStatus()),
            var20,
            96,
            var23 ? (blink() ? 16765024 : 12619840) : 16740464,
            false
         );
      }

      if (var4 != null && var4.isBrownout()) {
         int var24 = Math.max(0, (RiftProjectorBlockEntity.brownoutLimitTicks() - var4.getBrownoutTicks() + 19) / 20);
         MutableComponent var27 = Component.translatable("ui.riftwalk.projector.power_loss_banner", new Object[]{var24});
         boolean var13 = blink();
         var1.pose().pushPose();
         var1.pose().translate(0.0F, 0.0F, 300.0F);
         var1.fill(4, 20, this.imageWidth - 4, 36, var13 ? -255846376 : -264239096);
         var1.renderOutline(4, 20, this.imageWidth - 8, 16, var13 ? -8096 : -44976);
         var1.drawCenteredString(this.font, var27, this.imageWidth / 2, 24, var13 ? 16777215 : 16761024);
         var1.pose().popPose();
      }
   }

   private static String mmss(long var0) {
      long var2 = Math.max(0L, var0 / 20L);
      return String.format("%d:%02d", new Object[]{var2 / 60L, var2 % 60L});
   }

   public void render(GuiGraphics var1, int var2, int var3, float var4) {
      super.render(var1, var2, var3, var4);
      int var5 = this.leftPos + 10;
      int var6 = this.topPos + 28;
      if (var2 >= var5 && var2 < var5 + 12 && var3 >= var6 && var3 < var6 + 74) {
         ArrayList var7 = new ArrayList();
         var7.add(
            Component.translatable(
               "ui.riftwalk.projector.energy",
               new Object[]{
                  String.format("%,d", new Object[]{((RiftProjectorMenu)this.menu).energyK()}),
                  String.format("%,d", new Object[]{((RiftProjectorMenu)this.menu).capacityK()})
               }
            )
         );
         RiftProjectorBlockEntity var8 = this.be();
         if (var8 != null && var8.getKineticPerTick() > 0) {
            var7.add(
               Component.translatable("ui.riftwalk.projector.create_input", new Object[]{String.format("%,d", new Object[]{var8.getKineticPerTick()})})
                  .withStyle(ChatFormatting.AQUA)
            );
         }

         int var9 = this.typedCostK();
         if (var9 >= 0) {
            if (var9 > ((RiftProjectorMenu)this.menu).capacityK()) {
               var7.add(
                  Component.translatable("ui.riftwalk.projector.need_too_far", new Object[]{String.format("%,d", new Object[]{var9})})
                     .withStyle(ChatFormatting.RED)
               );
            } else if (var9 > ((RiftProjectorMenu)this.menu).energyK()) {
               var7.add(
                  Component.translatable(
                        "ui.riftwalk.projector.need_more",
                        new Object[]{
                           String.format("%,d", new Object[]{var9}), String.format("%,d", new Object[]{var9 - ((RiftProjectorMenu)this.menu).energyK()})
                        }
                     )
                     .withStyle(ChatFormatting.GOLD)
               );
            } else {
               var7.add(
                  Component.translatable("ui.riftwalk.projector.need_ok", new Object[]{String.format("%,d", new Object[]{var9})})
                     .withStyle(ChatFormatting.GREEN)
               );
            }
         }

         var7.add(Component.translatable("ui.riftwalk.projector.energy_hint").withStyle(ChatFormatting.GRAY));
         var1.renderTooltip(this.font, ((List<Component>)var7).stream().map(Component::getVisualOrderText).toList(), var2, var3);
      }

      this.renderTooltip(var1, var2, var3);
   }
}
