package com.riftwalk.client;

/**
 * 2.118: how long each machine's renderer takes, so effects can be judged by cost. Each render call adds its time;
 * /rwfx perf reports the averages since it was last run.
 */
public final class Perf {
   public static final String[] NAMES = {"Rift Generator", "Rift Spire", "Rift Destabilizer"};
   private static final long[] NANOS = new long[3];
   private static final int[] CALLS = new int[3];
   private static long since = System.nanoTime();

   private Perf() {
   }

   public static void add(int which, long nanos) {
      NANOS[which] += nanos;
      CALLS[which]++;
   }

   /** One line per machine: average milliseconds per draw, and milliseconds per second of play. Resets the window. */
   public static String report() {
      double secs = Math.max(0.001, (System.nanoTime() - since) / 1.0e9);
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < 3; i++) {
         sb.append(NAMES[i]).append(": ");
         if (CALLS[i] == 0) {
            sb.append("not drawn");
         } else {
            sb.append(String.format("%.2f ms each, %.1f ms per second of play (%d draws)", NANOS[i] / 1.0e6 / CALLS[i], NANOS[i] / 1.0e6 / secs, CALLS[i]));
         }
         sb.append(i < 2 ? "\n" : "");
         NANOS[i] = 0L;
         CALLS[i] = 0;
      }
      since = System.nanoTime();
      return sb.toString();
   }
}
