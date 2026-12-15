package com.riftwalk.client.parts;

import com.riftwalk.compat.controlling.parts.RiftKeypad;
import dev.mccastle91.createcontrolling.api.client.ComponentRenderer;
import dev.mccastle91.createcontrolling.api.client.ConsoleClientApi;
import dev.mccastle91.createcontrolling.api.client.PartRenderContext;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import net.minecraft.client.gui.GuiGraphics;

/** 3.1: Rift Walk's keypad is drawn by Create: Control Extras' own keypad renderer (it sizes its keys to the part). */
public final class RiftKeypadRenderer implements ComponentRenderer<RiftKeypad> {
   public static void register() {
      if (RiftKeypad.TYPE != null) {
         ConsoleClientApi.registerRenderer(RiftKeypad.TYPE, new RiftKeypadRenderer());
      }
   }

   private static ComponentRenderer<PanelElement> theirs() {
      return ConsoleClientApi.rendererFor(dev.controlextras.ExtraParts.KEYPAD);
   }

   @Override
   public void render(RiftKeypad e, PartRenderContext c) {
      ComponentRenderer<PanelElement> r = theirs();
      if (r != null) {
         r.render(e, c);
      }
   }

   @Override
   public int designerColor(RiftKeypad e) {
      ComponentRenderer<PanelElement> r = theirs();
      return r != null ? r.designerColor(e) : 0;
   }

   @Override
   public void designerGlyph(RiftKeypad e, GuiGraphics g, int x0, int y0, int x1, int y1) {
      ComponentRenderer<PanelElement> r = theirs();
      if (r != null) {
         r.designerGlyph(e, g, x0, y0, x1, y1);
      }
   }
}
