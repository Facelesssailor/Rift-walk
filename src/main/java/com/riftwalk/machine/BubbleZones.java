package com.riftwalk.machine;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.phys.Vec3;

/** 2.139: where the client knows time bubbles to be (reported each client tick by the Generators that own them). No client classes here. */
public final class BubbleZones {
   /** fixedPhase: -1 for a core's cycling bubble, else the TimeBubble phase a Loom is holding. */
   public record Zone(Vec3 centre, long startedAt, long until, long seen, float radius, int fixedPhase) {
      public int phase(long now) {
         return this.fixedPhase >= 0 ? this.fixedPhase : TimeBubble.phase(now - this.startedAt);
      }
   }

   private static final Map<Long, Zone> ZONES = new HashMap<>();

   private BubbleZones() {
   }

   public static void report(long key, Vec3 centre, long startedAt, long until, long now) {
      ZONES.put(key, new Zone(centre, startedAt, until, now, TimeBubble.RADIUS, -1));
   }

   public static void reportField(long key, Vec3 centre, float radius, int phase, long now) {
      ZONES.put(key, new Zone(centre, now, now + 40L, now, radius, phase));
   }

   /** The bubble this point is inside right now, or null. */
   public static Zone at(Vec3 p, long now) {
      ZONES.values().removeIf(z -> now - z.seen() > 40L || now >= z.until());
      for (Zone z : ZONES.values()) {
         if (p.distanceToSqr(z.centre()) <= z.radius() * z.radius()) {
            return z;
         }
      }
      return null;
   }
}
