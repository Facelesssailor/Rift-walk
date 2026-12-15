package com.riftwalk.compat.create;

import com.riftwalk.compat.MachineLines;
import com.riftwalk.machine.LinkHost;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 2.167: every Rift Walk machine can be read by a Create Display Link: point one at any part of the machine (its body,
 * floor, ports or controller) and choose what to show. The words are the ones its consoles show.
 */
public final class MachineDisplaySources {
   private MachineDisplaySources() {
   }

   static LinkHost machine(DisplayLinkContext c) {
      return MachineLines.find(c.level(), c.getSourcePos());
   }

   /** The machine's status lines (title first), one to a display line. */
   public static class Status extends DisplaySource {
      @Override
      public List<MutableComponent> provideText(DisplayLinkContext c, DisplayTargetStats stats) {
         LinkHost h = machine(c);
         if (h == null) {
            return List.of(Component.translatable("display.riftwalk.offline"));
         }
         String[] lines = MachineLines.get(h.linkLevel(), h.linkPos());
         List<MutableComponent> out = new ArrayList<>();
         for (String l : lines) {
            if (!l.isEmpty()) {
               out.add(Component.literal(l));
            }
         }
         return out.isEmpty() ? List.of(Component.translatable("display.riftwalk.offline")) : out;
      }

      @Override
      protected String getTranslationKey() {
         return "machine_status";
      }
   }

   /** 2.170: the machine's state alone (its first line after the title): short enough for a sign or a nixie row. */
   public static class State extends SingleLineDisplaySource {
      @Override
      protected MutableComponent provideLine(DisplayLinkContext c, DisplayTargetStats stats) {
         LinkHost h = machine(c);
         String[] lines = h == null ? new String[0] : MachineLines.get(h.linkLevel(), h.linkPos());
         return lines.length > 1 ? Component.literal(lines[1]) : Component.translatable("display.riftwalk.offline");
      }

      @Override
      protected String getTranslationKey() {
         return "machine_state";
      }

      @Override
      protected boolean allowsLabeling(DisplayLinkContext c) {
         return true;
      }
   }

   /** 2.170: every machine on the network, one to a line: for a control room's big Create Display Board. */
   public static class Network extends DisplaySource {
      @Override
      public List<MutableComponent> provideText(DisplayLinkContext c, DisplayTargetStats stats) {
         if (!(c.level() instanceof net.minecraft.server.level.ServerLevel sl)) {
            return EMPTY;
         }
         List<MutableComponent> out = new ArrayList<>();
         for (String l : MachineLines.network(sl)) {
            out.add(Component.literal(l));
         }
         return out.isEmpty() ? List.of(Component.translatable("display.riftwalk.offline")) : out;
      }

      @Override
      protected String getTranslationKey() {
         return "network";
      }
   }

   /** One reading as a percentage: power held, or strain. */
   public static class Reading extends SingleLineDisplaySource {
      private final String channel;
      private final String key;

      public Reading(String channel, String key) {
         this.channel = channel;
         this.key = key;
      }

      @Override
      protected MutableComponent provideLine(DisplayLinkContext c, DisplayTargetStats stats) {
         LinkHost h = machine(c);
         int pct = h == null ? -1 : MachineLines.percent(h, this.channel);
         return pct < 0 ? EMPTY_LINE : Component.literal(pct + "%");
      }

      @Override
      protected String getTranslationKey() {
         return this.key;
      }

      @Override
      protected boolean allowsLabeling(DisplayLinkContext c) {
         return true;
      }
   }
}
