package com.riftwalk;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * Diagnostics only (2.106.1, sampling since 2.109): the doom instance can stall for minutes on "Saving worlds" when
 * leaving a world. One thread dump showed the server thread busy finishing chunk unloads but not whose code was
 * doing the work, so if stopping takes longer than 8 seconds this samples the server thread twice a second until
 * it finishes (up to three minutes) and logs:
 *  - how many chunks each dimension still had loaded, at the start and at the end;
 *  - a count of the deepest non-JDK frames seen, which names the mod or vanilla step doing the work;
 *  - three full sample stacks.
 * It never interrupts or changes anything.
 */
@EventBusSubscriber(modid = "riftwalk")
public final class StopWatchdog {
   private static volatile boolean stopped;
   private static volatile long stoppedAt;

   private StopWatchdog() {
   }

   private static String chunks(MinecraftServer server) {
      StringBuilder sb = new StringBuilder();
      try {
         for (ServerLevel l : server.getAllLevels()) {
            sb.append(l.dimension().location()).append('=').append(l.getChunkSource().getLoadedChunksCount()).append(' ');
         }
      } catch (Throwable t) {
         sb.append("(couldn't count: ").append(t).append(')');
      }
      return sb.toString();
   }

   private static ThreadInfo serverThread() {
      for (ThreadInfo ti : ManagementFactory.getThreadMXBean().dumpAllThreads(false, false)) {
         if ("Server thread".equals(ti.getThreadName())) {
            return ti;
         }
      }
      return null;
   }

   private static String where(StackTraceElement e) {
      String cls = e.getClassName();
      String mod = e.getModuleName() != null ? e.getModuleName() : "?";
      return mod + " " + cls.substring(cls.lastIndexOf('.') + 1) + "." + e.getMethodName() + ":" + e.getLineNumber();
   }

   @SubscribeEvent
   public static void stopping(ServerStoppingEvent e) {
      stopped = false;
      long start = System.currentTimeMillis();
      MinecraftServer server = e.getServer();
      Thread t = new Thread(() -> {
         try {
            Thread.sleep(8000L);
         } catch (InterruptedException ex) {
            return;
         }
         if (stopped) {
            return;
         }
         String before = chunks(server);
         Map<String, Integer> deepest = new HashMap<>();
         Map<String, Integer> topMine = new HashMap<>();
         List<String> keep = new java.util.ArrayList<>();
         int samples = 0;
         while (!stopped && System.currentTimeMillis() - start < 188000L) {
            ThreadInfo ti = serverThread();
            if (ti != null) {
               samples++;
               StackTraceElement[] st = ti.getStackTrace();
               // the deepest frame that is not plain JDK machinery: who is actually doing the work
               for (StackTraceElement f : st) {
                  String c = f.getClassName();
                  if (!c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("sun.")) {
                     deepest.merge(where(f), 1, Integer::sum);
                     break;
                  }
               }
               // and the deepest frame from any mod (not vanilla, not the JDK)
               for (StackTraceElement f : st) {
                  String c = f.getClassName();
                  if (!c.startsWith("java.") && !c.startsWith("jdk.") && !c.startsWith("sun.") && !c.startsWith("net.minecraft.")
                     && !c.startsWith("com.mojang.") && !c.startsWith("it.unimi.")) {
                     topMine.merge(where(f), 1, Integer::sum);
                     break;
                  }
               }
               if (samples == 2 || samples == 20 || samples == 60) {
                  StringBuilder sb = new StringBuilder("sample ").append(samples).append(" (").append(ti.getThreadState()).append(")\n");
                  for (int i = 0; i < Math.min(st.length, 70); i++) {
                     sb.append("    at ").append(st[i]).append('\n');
                  }
                  keep.add(sb.toString());
               }
            }
            try {
               Thread.sleep(500L);
            } catch (InterruptedException ex) {
               break;
            }
         }
         long took = (stopped ? stoppedAt : System.currentTimeMillis()) - start;
         StringBuilder out = new StringBuilder("[riftwalk] slow world exit: ").append(took / 1000L).append(" s, ").append(samples)
            .append(" samples of the server thread").append(stopped ? "" : " (still stopping when sampling gave up)").append('\n');
         out.append("  chunks loaded when sampling began: ").append(before).append('\n');
         out.append("  chunks loaded at the end: ").append(chunks(server)).append('\n');
         out.append("  busiest frames (deepest non-JDK):\n");
         deepest.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(15)
            .forEach(en -> out.append("    ").append(en.getValue()).append("x ").append(en.getKey()).append('\n'));
         out.append("  busiest mod frames (deepest not vanilla or JDK):\n");
         topMine.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(15)
            .forEach(en -> out.append("    ").append(en.getValue()).append("x ").append(en.getKey()).append('\n'));
         out.append(keep.stream().collect(Collectors.joining()));
         RiftWalkMod.LOGGER.warn(out.toString());
      }, "riftwalk-stop-watchdog");
      t.setDaemon(true);
      t.start();
   }

   @SubscribeEvent
   public static void stopped(ServerStoppedEvent e) {
      // 2.149 (review D8): nothing from this world is carried into the next one opened in the same session
      com.riftwalk.machine.TimeBubble.forgetAll();
      com.riftwalk.machine.RiftLoomBlockEntity.forgetAll();
      com.riftwalk.machine.CourierTube.forgetAll();
      com.riftwalk.machine.Wards.forgetAll();
      com.riftwalk.machine.RiftGateBlockEntity.forgetAll();
      stoppedAt = System.currentTimeMillis();
      stopped = true;
   }
}
