package com.riftwalk.client.parts;

import com.riftwalk.compat.controlling.parts.RiftParts;
import dev.mccastle91.createcontrolling.api.client.ComponentRenderer;
import dev.mccastle91.createcontrolling.api.client.ConsoleClientApi;
import dev.mccastle91.createcontrolling.api.client.PartRenderContext;
import dev.mccastle91.createcontrolling.client.ComponentPainter;
import dev.mccastle91.createcontrolling.client.StyleColor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * 2.169: how Rift Walk's console parts are drawn: boxes and plates with Create Controlling's own painter, its casing
 * trim (it follows the console's casing), its iron and its tintable plain texture, in its light, as its own parts are.
 * Units are the console face's sixteenths; z is height above the face.
 */
public final class RiftPartRenderers {
   private static final int FULL = ComponentPainter.FULL_BRIGHT;
   private static final int DARK = 0xFF0B0D10;
   private static final int IVORY = 0xFFE6DFC8;
   private static final int RED = 0xFFC41E1A;
   private static final int YELLOW = 0xFFE8C020;
   private static final int AMBER = 0xFFFFB040;
   private static final int GRIP = 0xFF1E1F22;

   private RiftPartRenderers() {
   }

   public static void register() {
      if (!RiftParts.ready()) {
         return;
      }
      ConsoleClientApi.registerRenderer(RiftParts.WHEEL, new Wheel());
      ConsoleClientApi.registerRenderer(RiftParts.DIAL, new Dial());
      ConsoleClientApi.registerRenderer(RiftParts.SCOPE, new Scope());
      ConsoleClientApi.registerRenderer(RiftParts.KEY, new Key());
      ConsoleClientApi.registerRenderer(RiftParts.MUSHROOM, new Mushroom());
      ConsoleClientApi.registerRenderer(RiftParts.BREAKER, new Breaker());
      ConsoleClientApi.registerRenderer(RiftParts.KNIFE, new Knife());
      ConsoleClientApi.registerRenderer(RiftParts.PLUNGER, new PlungerR());
      ConsoleClientApi.registerRenderer(RiftParts.SELECTOR, new SelectorR());
      ConsoleClientApi.registerRenderer(RiftParts.TELEGRAPH, new TelegraphR());
      ConsoleClientApi.registerRenderer(RiftParts.BEACON, new BeaconR());
      ConsoleClientApi.registerRenderer(RiftParts.COUNTER, new Counter());
   }

   /**
    * 2.170 (owner: "no animated movement"): every moving part eases to where it now stands instead of jumping: its
    * shown position (0..1, or a reading) moves toward the target at a rate, kept per part by its id.
    */
   private static final java.util.Map<java.util.UUID, float[]> ANIM = new java.util.concurrent.ConcurrentHashMap<>();

   /** One part on one console (a machine's console and its control-room copy share part ids). */
   static java.util.UUID k(dev.mccastle91.createcontrolling.panel.element.PanelElement e, PartRenderContext c) {
      return new java.util.UUID(e.id().getMostSignificantBits() ^ c.console().getBlockPos().asLong(), e.id().getLeastSignificantBits());
   }

   static float ease(java.util.UUID id, int slot, float target, float perSecond) {
      float[] a = ANIM.computeIfAbsent(id, k -> new float[]{Float.NaN, Float.NaN, Float.NaN, Float.NaN, 0.0F});
      long t = System.nanoTime();
      float dt = a[4] == 0.0F ? 0.0F : Math.min(0.25F, (t / 1.0E9F) - a[4]);
      a[4] = t / 1.0E9F;
      if (Float.isNaN(a[slot])) {
         a[slot] = target;
      }
      float step = perSecond * dt;
      a[slot] = Math.abs(target - a[slot]) <= step ? target : a[slot] + Math.signum(target - a[slot]) * step;
      return a[slot];
   }

   /** Smooth in and out for a 0..1 travel (a throw that starts and stops gently). */
   static float smooth(float k) {
      return k * k * (3.0F - 2.0F * k);
   }

   static float now(PartRenderContext c) {
      Minecraft mc = Minecraft.getInstance();
      return mc.level == null ? 0.0F : (mc.level.getGameTime() % 24000L) + c.partialTick();
   }

   static int shade(int argb, float k) {
      int r = Math.min(255, (int)((argb >> 16 & 0xFF) * k));
      int g = Math.min(255, (int)((argb >> 8 & 0xFF) * k));
      int b = Math.min(255, (int)((argb & 0xFF) * k));
      return argb & 0xFF000000 | r << 16 | g << 8 | b;
   }

   /** Text laid flat on the face, centred on x, fitted to a width. Face text is placed in face units, not part units. */
   static void text(PartRenderContext c, float px, float py, String s, float cx, float cy, float lift, float maxW, float lh, int argb, int light) {
      Font f = c.font();
      if (s.isEmpty()) {
         return;
      }
      float w = f.width(s) * lh / 9.0F;
      if (w > maxW) {
         lh *= maxW / w;
         w = maxW;
      }
      c.painter().faceText(f, s, px + cx - w / 2.0F, py + cy - lh * 0.4F, lift, lh, argb, light);
   }

   static void glyphBox(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
      g.fill(x0, y0, x1, y1, argb);
   }

   // ---- the destination wheel
   static final class Wheel implements ComponentRenderer<RiftParts.DestinationWheel> {
      @Override
      public void render(RiftParts.DestinationWheel e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         TextureAtlasSprite trim = c.trim(), iron = c.iron(), plain = c.plain();
         int L = c.light();
         float t = now(c);
         if (e.drawnValue != e.value()) {
            if (e.drawnValue >= 0) {
               int d = e.value() - e.drawnValue;
               e.turnDir = (d == 1 || d == -14) ? 1 : -1;
               e.turnedAt = (long)t;
            }
            e.drawnValue = e.value();
         }
         float turn = Mth.clamp((t - e.turnedAt) / 5.0F, 0.0F, 1.0F);      // a quarter of a second
         boolean turning = turn < 1.0F && e.turnedAt > 0;
         // iron base and the brass housing round the window and the thumbwheel
         p.box(0.0F, 0.0F, 0.0F, 6.0F, 4.0F, 0.25F, iron, -1, L);
         p.box(0.2F, 0.2F, 0.25F, 5.8F, 0.85F, 0.95F, trim, -1, L);
         p.box(0.2F, 3.15F, 0.25F, 5.8F, 3.8F, 0.95F, trim, -1, L);
         p.box(0.2F, 0.85F, 0.25F, 0.85F, 3.15F, 0.95F, trim, -1, L);
         p.box(4.35F, 0.85F, 0.25F, 4.75F, 3.15F, 0.95F, trim, -1, L);
         p.box(5.4F, 0.85F, 0.25F, 5.8F, 3.15F, 0.95F, trim, -1, L);
         // the window's well and the drum in it: three faces of a turning drum, the middle one towards the eye
         p.plate(0.85F, 0.85F, 4.35F, 3.15F, 0.3F, plain, DARK, L);
         float roll = turning ? (e.turnDir > 0 ? -1 : 1) * 0.75F * (1.0F - (float)Math.cos(turn * Math.PI)) / 2.0F : 0.0F;
         float[][] bands = {{0.95F, 1.5F, 0.55F, 0.62F}, {1.55F, 2.45F, 0.82F, 1.0F}, {2.5F, 3.05F, 0.55F, 0.62F}};
         for (float[] b : bands) {
            float y0 = Mth.clamp(b[0] + roll, 0.95F, 3.05F), y1 = Mth.clamp(b[1] + roll, 0.95F, 3.05F);
            if (y1 - y0 > 0.05F) {
               p.box(0.95F, y0, 0.3F, 4.25F, y1, b[2], plain, shade(IVORY, b[3]), L);
            }
         }
         // the seams between the drum's faces, rolling with it
         for (float s : new float[]{1.52F, 2.47F}) {
            float y = s + roll;
            if (y > 1.0F && y < 3.0F) {
               p.box(0.95F, y - 0.03F, 0.3F, 4.25F, y + 0.03F, 0.84F, plain, 0xFF3A342A, L);
            }
         }
         // where it leads, printed on the face of the drum (the console's first text line); it changes mid-turn
         if (!turning || turn > 0.55F) {
            String name = c.console().displayLine(1).getString().trim();
            if (name.startsWith("TO ")) {
               name = name.substring(3);
            }
            text(c, e.x(), e.y(), name.isEmpty() ? "- - -" : name, 2.6F, 2.0F + roll, 1.03F, 3.0F, 0.8F, StyleColor.MARKING.argb(), L);
         }
         // the knurled thumbwheel: ridges round a drum, turning with the drum
         p.plate(4.75F, 0.85F, 5.4F, 3.15F, 0.3F, plain, DARK, L);
         float phase = turning ? turn * (e.turnDir > 0 ? 1 : -1) * 0.3F : 0.0F;
         for (int i = 0; i < 9; i++) {
            float y = 0.95F + ((i * 0.25F + phase) % 2.25F + 2.25F) % 2.25F;
            float a = (y - 2.0F) / 1.15F;
            float h = 0.35F + 0.95F * (float)Math.sqrt(Math.max(0.0F, 1.0F - a * a));
            p.box(4.82F, y, 0.3F, 5.33F, y + 0.13F, h, iron, -1, L);
         }
         // which way each half turns it
         text(c, e.x(), e.y(), "<", 1.2F, 0.53F, 0.97F, 0.6F, 0.6F, StyleColor.MARKING.argb(), L);
         text(c, e.x(), e.y(), ">", 3.9F, 0.53F, 0.97F, 0.6F, 0.6F, StyleColor.MARKING.argb(), L);
         // glass over the window
         p.translucent(true);
         p.box(0.85F, 0.85F, 0.9F, 4.35F, 3.15F, 0.93F, plain, StyleColor.NIXIE_GLASS.argb(), L);
         p.translucent(false);
      }

      @Override
      public void designerGlyph(RiftParts.DestinationWheel e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + w / 8, y0 + h / 5, x0 + w * 3 / 4, y1 - h / 5, IVORY);
         glyphBox(g, x0 + w * 13 / 16, y0 + h / 5, x1 - w / 16, y1 - h / 5, 0xFF505660);
      }
   }

   // ---- the strain dial
   static final class Dial implements ComponentRenderer<RiftParts.StrainDial> {
      static float angle(float v) {
         return -60.0F + v / 15.0F * 120.0F;
      }

      @Override
      public void render(RiftParts.StrainDial e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = 6.0F, d = 5.0F, px = w / 2.0F, py = d - 1.0F;
         float s = ease(k(e, c), 0, e.shownStrength(), 12.0F);
         float t = now(c);
         // the tell-tale keeps the highest reading for ten seconds, then sinks back to the needle
         if (s >= e.peak || t < e.peakAt) {
            e.peak = s;
            e.peakAt = (long)t;
         } else if (t - e.peakAt > 200.0F) {
            e.peak = Math.max(s, e.peak - 0.02F);
         }
         p.box(0.0F, 0.0F, 0.0F, w, d, 0.5F, c.trim(), -1, L);
         p.plate(0.4F, 0.4F, w - 0.4F, d - 0.4F, 0.55F, c.plain(), StyleColor.DIAL_FACE.argb(), L);
         // the red band from 11 to 15, and the ticks
         for (int v = 11; v <= 15; v++) {
            p.push();
            p.translate(px, py, 0.0F);
            p.rotateZ(angle(v - 0.5F));
            p.plate(-0.28F, -2.75F, 0.28F, -2.2F, 0.57F, c.plain(), RED, L);
            p.pop();
         }
         for (int v = 0; v <= 15; v++) {
            boolean major = v % 5 == 0;
            p.push();
            p.translate(px, py, 0.0F);
            p.rotateZ(angle(v));
            p.plate(major ? -0.09F : -0.05F, -2.75F, major ? 0.09F : 0.05F, major ? -2.05F : -2.35F, 0.58F, c.plain(), StyleColor.MARKING.argb(), L);
            p.pop();
         }
         // the tell-tale (thin, pale) under the needle
         p.push();
         p.translate(px, py, 0.0F);
         p.rotateZ(angle(e.peak));
         p.box(-0.05F, -2.5F, 0.6F, 0.05F, 0.0F, 0.66F, c.plain(), StyleColor.POINTER.argb(), L);
         p.pop();
         // the needle
         p.push();
         p.translate(px, py, 0.0F);
         p.rotateZ(angle(s));
         p.box(-0.12F, -2.6F, 0.67F, 0.12F, 0.3F, 0.77F, c.plain(), StyleColor.NEEDLE.argb(), L);
         p.pop();
         p.box(px - 0.4F, py - 0.4F, 0.5F, px + 0.4F, py + 0.4F, 0.9F, c.trim(), -1, L);
         // the word on the dial and its glass
         text(c, e.x(), e.y(), "STRAIN", px, 3.0F, 0.6F, 2.4F, 0.55F, StyleColor.MARKING.argb(), L);
         p.translucent(true);
         p.box(0.4F, 0.4F, 0.86F, w - 0.4F, d - 0.4F, 0.88F, c.plain(), StyleColor.NIXIE_GLASS.argb(), L);
         p.translucent(false);
      }

      @Override
      public void designerGlyph(RiftParts.StrainDial e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xFFEDE4D4);
         glyphBox(g, x0 + w * 2 / 3, y0 + h / 4, x1 - 3, y0 + h / 2, RED);
         glyphBox(g, x0 + w / 2 - 1, y0 + h / 3, x0 + w / 2 + 1, y1 - 3, 0xFFB31E1E);
      }
   }

   // ---- the rift scope
   static final class Scope implements ComponentRenderer<RiftParts.RiftScope> {
      @Override
      public void render(RiftParts.RiftScope e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = 6.0F, d = 5.0F;
         int s = e.shownStrength();
         float t = now(c);
         p.box(0.0F, 0.0F, 0.0F, w, d, 0.5F, c.trim(), -1, L);
         p.plate(0.5F, 0.5F, w - 0.5F, d - 0.5F, 0.52F, c.plain(), 0xFF0A0804, L);
         // the graticule
         int grid = 0xFF2A1E0C;
         for (int i = 1; i < 5; i++) {
            float x = 0.5F + i * (w - 1.0F) / 5.0F;
            p.plate(x - 0.02F, 0.55F, x + 0.02F, d - 0.55F, 0.53F, c.plain(), grid, L);
         }
         for (int j = 1; j < 4; j++) {
            float y = 0.5F + j * (d - 1.0F) / 4.0F;
            p.plate(0.55F, y - 0.02F, w - 0.55F, y + 0.02F, 0.53F, c.plain(), grid, L);
         }
         // the trace: a sine that grows taller and more ragged with the reading
         float k = s / 15.0F;
         float amp = 0.25F + 1.2F * k;
         float mid = d / 2.0F;
         int n = 36;
         float x0 = 0.65F, x1 = w - 0.65F, dx = (x1 - x0) / n;
         int glow = s == 0 ? shade(AMBER, 0.45F) : AMBER;
         float prev = Float.NaN;
         for (int i = 0; i <= n; i++) {
            float x = x0 + i * dx;
            float ph = x * 2.3F + t * (0.25F + 0.35F * k);
            int seed = i * 73856093 ^ ((int)(t / 2.0F)) * 19349663;
            float jag = ((seed >>> 8 & 0xFF) / 255.0F - 0.5F) * 1.6F * k * k;
            float y = Mth.clamp(mid + amp * (float)Math.sin(ph) * 0.8F + jag, 0.62F, d - 0.62F);
            if (!Float.isNaN(prev)) {
               float lo = Math.min(prev, y), hi = Math.max(prev, y);
               p.plate(x - dx, lo - 0.05F, x - dx + Math.max(0.06F, dx * 0.35F), hi + 0.05F, 0.56F, c.plain(), glow, FULL);
               p.plate(x - dx, y - 0.05F, x + 0.02F, y + 0.05F, 0.56F, c.plain(), glow, FULL);
            }
            prev = y;
         }
         p.translucent(true);
         p.box(0.5F, 0.5F, 0.6F, w - 0.5F, d - 0.5F, 0.64F, c.plain(), 0x30FFC070, L);
         p.translucent(false);
      }

      @Override
      public void designerGlyph(RiftParts.RiftScope e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + 2, y0 + 2, x1 - 2, y1 - 2, 0xFF0A0804);
         for (int i = 0; i < w - 6; i++) {
            int y = y0 + h / 2 + (int)(Math.sin(i * 0.6) * h / 5);
            glyphBox(g, x0 + 3 + i, y, x0 + 4 + i, y + 1, AMBER);
         }
      }
   }

   // ---- the arming key
   static final class Key implements ComponentRenderer<RiftParts.ArmingKey> {
      @Override
      public void render(RiftParts.ArmingKey e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         boolean on = e.isOn();
         float turn = smooth(ease(k(e, c), 0, on ? 1.0F : 0.0F, 4.0F));
         // the escutcheon, the lock cylinder and its keyway
         p.box(0.25F, 0.25F, 0.0F, 2.75F, 2.75F, 0.3F, c.trim(), -1, L);
         p.box(0.85F, 0.85F, 0.3F, 2.15F, 2.15F, 0.75F, c.iron(), -1, L);
         // OFF at twelve (white), ON at three (red)
         p.plate(1.42F, 0.38F, 1.58F, 0.72F, 0.31F, c.plain(), 0xFFF0F0F0, L);
         p.plate(2.28F, 1.42F, 2.62F, 1.58F, 0.31F, c.plain(), RED, on ? FULL : L);
         // the key, turned a quarter when on
         p.push();
         p.translate(1.5F, 1.5F, 0.0F);
         p.rotateZ(90.0F * turn);
         p.plate(-0.06F, -0.4F, 0.06F, 0.4F, 0.76F, c.plain(), DARK, L);
         p.box(-0.1F, -0.1F, 0.75F, 0.1F, 0.1F, 1.15F, c.trim(), -1, L);
         p.box(-0.07F, -0.75F, 1.15F, 0.07F, -0.48F, 2.15F, c.trim(), -1, L);
         p.box(-0.07F, 0.48F, 1.15F, 0.07F, 0.75F, 2.15F, c.trim(), -1, L);
         p.box(-0.07F, -0.75F, 1.88F, 0.07F, 0.75F, 2.15F, c.trim(), -1, L);
         p.box(-0.07F, -0.48F, 1.15F, 0.07F, 0.48F, 1.3F, c.trim(), -1, L);
         p.pop();
      }

      @Override
      public void designerGlyph(RiftParts.ArmingKey e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + w / 3, y0 + h / 3, x1 - w / 3, y1 - h / 3, 0xFF505660);
         glyphBox(g, x0 + w / 2 - 1, y0 + 2, x0 + w / 2 + 1, y1 - 2, 0xFFE0C060);
      }
   }

   // ---- the mushroom stop
   static final class Mushroom implements ComponentRenderer<RiftParts.MushroomStop> {
      @Override
      public void render(RiftParts.MushroomStop e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         boolean in = e.isOn();
         // the yellow collar with its black ring, and the neck
         p.box(0.2F, 0.2F, 0.0F, 4.8F, 4.8F, 0.3F, c.plain(), YELLOW, L);
         p.plate(0.9F, 0.9F, 4.1F, 4.1F, 0.31F, c.plain(), GRIP, L);
         float neck = 1.35F - 0.6F * smooth(ease(k(e, c), 0, in ? 1.0F : 0.0F, 8.0F));
         p.box(1.85F, 1.85F, 0.3F, 3.15F, 3.15F, neck, c.iron(), -1, L);
         // the red head, stepped into a dome; pushed in, it sits lower and darker
         int red = in ? shade(RED, 0.75F) : RED;
         p.box(0.6F, 0.6F, neck, 4.4F, 4.4F, neck + 0.45F, c.plain(), red, L);
         p.box(0.9F, 0.9F, neck + 0.45F, 4.1F, 4.1F, neck + 0.8F, c.plain(), shade(red, 1.08F), L);
         p.box(1.45F, 1.45F, neck + 0.8F, 3.55F, 3.55F, neck + 1.0F, c.plain(), shade(red, 1.16F), L);
         // the twist arrows on its top, white
         p.plate(1.7F, 2.4F, 3.0F, 2.6F, neck + 1.01F, c.plain(), 0xFFF2F2F2, L);
         p.plate(2.8F, 2.1F, 3.0F, 2.6F, neck + 1.01F, c.plain(), 0xFFF2F2F2, L);
      }

      @Override
      public void designerGlyph(RiftParts.MushroomStop e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, YELLOW);
         glyphBox(g, x0 + w / 6, y0 + h / 6, x1 - w / 6, y1 - h / 6, RED);
      }
   }

   // ---- the breaker handle
   static final class Breaker implements ComponentRenderer<RiftParts.BreakerHandle> {
      @Override
      public void render(RiftParts.BreakerHandle e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         boolean on = e.isOn();
         // the iron back plate, its slot, the brass guides either side
         p.box(0.25F, 0.15F, 0.0F, 2.75F, 4.85F, 0.3F, c.iron(), -1, L);
         p.plate(1.25F, 0.75F, 1.75F, 4.25F, 0.31F, c.plain(), DARK, L);
         p.box(0.95F, 0.6F, 0.3F, 1.2F, 4.4F, 0.55F, c.trim(), -1, L);
         p.box(1.8F, 0.6F, 0.3F, 2.05F, 4.4F, 0.55F, c.trim(), -1, L);
         // ON at the top, OFF at the bottom (towards the operator), and the green lamp lit while ON (power flowing)
         text(c, e.x(), e.y(), "ON", 1.5F, 0.42F, 0.32F, 1.6F, 0.45F, 0xFFF0F0F0, L);
         text(c, e.x(), e.y(), "OFF", 1.5F, 4.58F, 0.32F, 1.6F, 0.45F, 0xFFF0F0F0, L);
         p.plate(2.25F, 4.3F, 2.6F, 4.65F, 0.31F, c.plain(), on ? 0xFF50E060 : 0xFF183A1C, on ? FULL : L);
         // the handle: a stem in the slot and a T-grip across it, pushed up for ON, pulled down for OFF
         float y = 1.25F + 2.5F * smooth(ease(k(e, c), 0, on ? 0.0F : 1.0F, 3.5F));
         p.box(1.3F, y - 0.18F, 0.3F, 1.7F, y + 0.18F, 1.6F, c.iron(), -1, L);
         p.box(0.45F, y - 0.28F, 1.6F, 2.55F, y + 0.28F, 2.2F, c.plain(), GRIP, L);
         p.box(0.45F, y - 0.28F, 1.6F, 0.75F, y + 0.28F, 2.2F, c.plain(), RED, L);
         p.box(2.25F, y - 0.28F, 1.6F, 2.55F, y + 0.28F, 2.2F, c.plain(), RED, L);
      }

      @Override
      public void designerGlyph(RiftParts.BreakerHandle e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFF505660);
         glyphBox(g, x0 + w / 2 - 1, y0 + 2, x0 + w / 2 + 1, y1 - 2, DARK);
         glyphBox(g, x0 + 2, y0 + h / 4 - 1, x1 - 2, y0 + h / 4 + 2, RED);
      }
   }

   // ---- 2.170: six more parts
   static final class Knife implements ComponentRenderer<RiftParts.KnifeSwitch> {
      @Override
      public void render(RiftParts.KnifeSwitch e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         int copper = 0xFFC8743C, slate = 0xFF2E3238;
         // a slate base, the brass hinge posts at the bottom and the jaws at the top
         p.box(0.2F, 0.2F, 0.0F, 2.8F, 3.8F, 0.35F, c.plain(), slate, L);
         p.box(0.55F, 2.9F, 0.35F, 0.95F, 3.5F, 1.1F, c.trim(), -1, L);
         p.box(2.05F, 2.9F, 0.35F, 2.45F, 3.5F, 1.1F, c.trim(), -1, L);
         p.box(0.5F, 0.5F, 0.35F, 1.0F, 1.0F, 1.0F, c.plain(), copper, L);
         p.box(2.0F, 0.5F, 0.35F, 2.5F, 1.0F, 1.0F, c.plain(), copper, L);
         // the blades and their handle, swung about the hinge: up into the jaws (on) or laid back towards the operator
         float k = smooth(ease(k(e, c), 0, e.isOn() ? 1.0F : 0.0F, 3.0F));
         // rotateX(+90) lays the blade (up its own z) flat towards the jaws; -50 leans it back towards the operator
         p.push();
         p.translate(0.0F, 3.2F, 0.75F);
         p.rotateX(-50.0F + 138.0F * k);
         p.box(0.65F, -0.06F, 0.0F, 0.85F, 0.06F, 2.5F, c.plain(), copper, L);
         p.box(2.15F, -0.06F, 0.0F, 2.35F, 0.06F, 2.5F, c.plain(), copper, L);
         p.box(0.55F, -0.1F, 2.35F, 2.45F, 0.1F, 2.55F, c.iron(), -1, L);
         p.box(1.2F, -0.18F, 2.55F, 1.8F, 0.18F, 3.0F, c.plain(), GRIP, L);
         p.pop();
      }

      @Override
      public void designerGlyph(RiftParts.KnifeSwitch e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0;
         glyphBox(g, x0, y0, x1, y1, 0xFF2E3238);
         glyphBox(g, x0 + w / 5, y0 + 2, x0 + w / 5 + 2, y1 - 2, 0xFFC8743C);
         glyphBox(g, x1 - w / 5 - 2, y0 + 2, x1 - w / 5, y1 - 2, 0xFFC8743C);
      }
   }

   static final class PlungerR implements ComponentRenderer<RiftParts.Plunger> {
      @Override
      public void render(RiftParts.Plunger e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         // a brass collar, the shaft, and the red T-handle, pushed in while it sends
         p.box(0.4F, 0.4F, 0.0F, 2.6F, 2.6F, 0.4F, c.trim(), -1, L);
         p.plate(0.8F, 0.8F, 2.2F, 2.2F, 0.41F, c.plain(), DARK, L);
         float k = smooth(ease(k(e, c), 0, e.isPressed() ? 1.0F : 0.0F, 10.0F));
         float top = 2.2F - 1.1F * k;
         p.box(1.3F, 1.3F, 0.4F, 1.7F, 1.7F, top - 0.35F, c.iron(), -1, L);
         p.box(0.45F, 1.15F, top - 0.35F, 2.55F, 1.85F, top, c.plain(), RED, L);
         p.box(0.45F, 1.15F, top - 0.36F, 0.7F, 1.85F, top + 0.05F, c.plain(), shade(RED, 0.8F), L);
         p.box(2.3F, 1.15F, top - 0.36F, 2.55F, 1.85F, top + 0.05F, c.plain(), shade(RED, 0.8F), L);
      }

      @Override
      public void designerGlyph(RiftParts.Plunger e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + 2, y0 + h / 3, x1 - 2, y0 + h * 2 / 3, RED);
      }
   }

   static class SelectorR implements ComponentRenderer<RiftParts.Selector> {
      @Override
      public void render(RiftParts.Selector e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = e.width(), r = w / 2.0F;
         int[] stops = e.stopsAt();
         // the brass dial plate with a tick and a marker at each position
         p.box(0.0F, 0.0F, 0.0F, w, w, 0.25F, c.trim(), -1, L);
         p.plate(0.3F, 0.3F, w - 0.3F, w - 0.3F, 0.26F, c.plain(), 0xFF1A1C20, L);
         for (int i = 0; i < stops.length; i++) {
            p.push();
            p.translate(r, r, 0.0F);
            p.rotateZ(angle(stops[i]));
            p.plate(-0.12F, -r + 0.35F, 0.12F, -r + 0.85F, 0.27F, c.plain(), i == e.position() ? AMBER : 0xFFE0E0E0, i == e.position() ? FULL : L);
            p.pop();
         }
         // the knob: a round body and a pointer bar across it, turning between positions
         float a = ease(k(e, c), 0, angle(stops[e.position()]), 540.0F);
         p.push();
         p.translate(r, r, 0.0F);
         p.rotateZ(a);
         float body = r - 0.95F;
         p.box(-body, -body, 0.25F, body, body, 0.85F, c.plain(), 0xFF26282C, L);
         p.box(-0.32F, -body - 0.15F, 0.85F, 0.32F, body + 0.15F, 1.55F, c.plain(), 0xFF101114, L);
         p.box(-0.1F, -body - 0.05F, 1.55F, 0.1F, -0.2F, 1.58F, c.plain(), 0xFFF0F0F0, L);
         p.pop();
      }

      static float angle(int v) {
         return -120.0F + v / 15.0F * 240.0F;
      }

      @Override
      public void designerGlyph(RiftParts.Selector e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + w / 4, y0 + h / 4, x1 - w / 4, y1 - h / 4, 0xFF26282C);
         glyphBox(g, x0 + w / 2 - 1, y0 + 2, x0 + w / 2 + 1, y1 - 2, 0xFF101114);
      }
   }

   static final class TelegraphR implements ComponentRenderer<RiftParts.Telegraph> {
      private static final String[] ORDERS = {"STOP", "SLOW", "HALF", "FULL", "MAX"};

      @Override
      public void render(RiftParts.Telegraph e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = e.width(), r = w / 2.0F, cx = r, cy = r - 0.2F;
         int[] stops = e.stopsAt();
         int at = e.position();
         // the brass drum standing on the face, its ivory dial with a tick for each order
         p.box(0.1F, 0.1F, 0.0F, w - 0.1F, w - 0.1F, 0.3F, c.iron(), -1, L);
         p.box(0.3F, 0.3F, 0.3F, w - 0.3F, w - 0.3F, 1.0F, c.trim(), -1, L);
         p.plate(0.55F, 0.55F, w - 0.55F, w - 0.55F, 1.01F, c.plain(), IVORY, L);
         for (int i = 0; i < stops.length; i++) {
            p.push();
            p.translate(cx, cy, 0.0F);
            p.rotateZ(-70.0F + i * 35.0F);
            boolean here = i == at;
            p.plate(-0.1F, -r + 0.7F, 0.1F, -r + (here ? 1.25F : 1.05F), 1.02F, c.plain(), here ? RED : 0xFF303030, here ? FULL : L);
            p.pop();
         }
         // the order given, in a window at the foot of the dial
         p.plate(cx - 1.25F, w - 1.2F, cx + 1.25F, w - 0.6F, 1.02F, c.plain(), DARK, L);
         text(c, e.x(), e.y(), at < ORDERS.length ? ORDERS[at] : "", cx, w - 0.9F, 1.03F, 2.3F, 0.45F, RED, FULL);
         // the handle swings over the dial to the order, with its brass pointer
         float a = ease(k(e, c), 0, -70.0F + at * 35.0F, 200.0F);
         p.push();
         p.translate(cx, cy, 0.0F);
         p.rotateZ(a);
         p.box(-0.1F, -r + 0.8F, 1.05F, 0.1F, 0.15F, 1.13F, c.trim(), -1, L);
         p.box(-0.15F, -r + 0.6F, 1.13F, 0.15F, -r + 0.9F, 2.5F, c.iron(), -1, L);
         p.box(-0.26F, -r + 0.5F, 2.4F, 0.26F, -r + 1.0F, 2.75F, c.plain(), GRIP, L);
         p.pop();
         p.box(cx - 0.3F, cy - 0.3F, 1.0F, cx + 0.3F, cy + 0.3F, 1.25F, c.trim(), -1, L);
      }

      @Override
      public void designerGlyph(RiftParts.Telegraph e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         glyphBox(g, x0 + 2, y0 + 2, x1 - 2, y1 - 2, IVORY);
         glyphBox(g, x0 + w / 2 - 1, y0 + 2, x0 + w / 2 + 1, y0 + h / 2 + 2, GRIP);
      }
   }

   static final class BeaconR implements ComponentRenderer<RiftParts.Beacon> {
      @Override
      public void render(RiftParts.Beacon e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = e.width(), r = w / 2.0F;
         boolean on = e.shownStrength() > 0;
         // an iron base, the reflector turning inside (a lit face sweeping round), an amber dome over it
         p.box(0.15F, 0.15F, 0.0F, w - 0.15F, w - 0.15F, 0.4F, c.iron(), -1, L);
         float spin = ease(k(e, c), 0, on ? 1.0F : 0.0F, 2.0F);
         float ang = (now(c) * 18.0F * spin) % 360.0F;
         p.push();
         p.translate(r, r, 0.0F);
         p.rotateZ(ang);
         p.box(-0.08F, -0.55F, 0.4F, 0.08F, 0.55F, 1.4F, c.plain(), 0xFFB0B4BA, L);
         p.box(0.08F, -0.5F, 0.45F, 0.12F, 0.5F, 1.35F, c.plain(), on ? AMBER : shade(AMBER, 0.35F), on ? FULL : L);
         p.pop();
         p.translucent(true);
         int dome = on ? 0xA0FFA020 : 0x70905010;
         p.box(0.35F, 0.35F, 0.4F, w - 0.35F, w - 0.35F, 1.6F, c.plain(), dome, on ? FULL : L);
         p.box(0.6F, 0.6F, 1.6F, w - 0.6F, w - 0.6F, 1.95F, c.plain(), dome, on ? FULL : L);
         p.translucent(false);
      }

      @Override
      public void designerGlyph(RiftParts.Beacon e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0, h = y1 - y0;
         glyphBox(g, x0, y0, x1, y1, 0xFF505660);
         glyphBox(g, x0 + w / 5, y0 + h / 5, x1 - w / 5, y1 - h / 5, AMBER);
      }
   }

   static final class Counter implements ComponentRenderer<RiftParts.DrumCounter> {
      @Override
      public void render(RiftParts.DrumCounter e, PartRenderContext c) {
         ComponentPainter p = c.painter();
         int L = c.light();
         float w = e.width(), d = e.depth();
         // a brass case with three number drums behind a window; the drums roll to the reading (0..100)
         p.box(0.0F, 0.0F, 0.0F, w, d, 0.5F, c.trim(), -1, L);
         p.plate(0.4F, 0.35F, w - 0.4F, d - 0.35F, 0.51F, c.plain(), DARK, L);
         float shown = ease(k(e, c), 0, e.shownStrength() * 100.0F / 15.0F, 60.0F);
         int value = Math.round(shown);
         String digits = String.format("%3d", Math.min(100, value));
         float cell = (w - 1.4F) / 4.0F;
         for (int i = 0; i < 3; i++) {
            float x0 = 0.5F + i * (cell + 0.1F);
            p.box(x0, 0.45F, 0.5F, x0 + cell, d - 0.45F, 0.75F, c.plain(), IVORY, L);
            String ch = digits.substring(i, i + 1);
            if (!ch.isBlank()) {
               text(c, e.x(), e.y(), ch, x0 + cell / 2.0F, d / 2.0F, 0.77F, cell, d - 0.9F, StyleColor.MARKING.argb(), L);
            }
         }
         float x3 = 0.5F + 3 * (cell + 0.1F);
         text(c, e.x(), e.y(), "%", x3 + cell / 2.0F, d / 2.0F, 0.53F, cell, d - 0.9F, IVORY, L);
         p.translucent(true);
         p.box(0.4F, 0.35F, 0.8F, w - 0.4F, d - 0.35F, 0.83F, c.plain(), StyleColor.NIXIE_GLASS.argb(), L);
         p.translucent(false);
      }

      @Override
      public void designerGlyph(RiftParts.DrumCounter e, GuiGraphics g, int x0, int y0, int x1, int y1) {
         int w = x1 - x0;
         glyphBox(g, x0, y0, x1, y1, 0xFFB08A3A);
         for (int i = 0; i < 3; i++) {
            glyphBox(g, x0 + 2 + i * w / 4, y0 + 2, x0 + (i + 1) * w / 4, y1 - 2, IVORY);
         }
      }
   }
}
