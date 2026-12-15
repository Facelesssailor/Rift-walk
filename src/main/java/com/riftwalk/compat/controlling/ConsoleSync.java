package com.riftwalk.compat.controlling;

import com.riftwalk.RiftWalkMod;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;

public final class ConsoleSync {
   private static final long GRACE = 30L;
   private static boolean broken;
   private static boolean ready;
   private static Method console;
   private static Method components;
   private static Method signal;
   private static Method setSignal;
   private static Method idOf;
   private static Method setLine;
   private static Method syncLines;
   private static final Map<String, Long> SINCE = new HashMap();
   private static final Map<String, String> SHOWN = new HashMap();

   private ConsoleSync() {
   }

   private static boolean init() {
      if (ready) {
         return true;
      }

      if (!broken && ControllingConsoles.addon() != null) {
         try {
            Class var0 = Class.forName("dev.mccastle91.createcontrolling.api.ConsoleApi");
            Class var1 = Class.forName("dev.mccastle91.createcontrolling.panel.PanelBlockEntity");
            Class var2 = Class.forName("dev.mccastle91.createcontrolling.panel.element.PanelElement");
            console = var0.getMethod("console", new Class[]{BlockGetter.class, BlockPos.class});
            components = var0.getMethod("components", new Class[]{var1});
            signal = var0.getMethod("signal", new Class[]{var2});
            setSignal = var0.getMethod("setSignal", new Class[]{var1, var2, int.class});
            idOf = var2.getMethod("id", new Class[0]);
            setLine = var1.getMethod("setDisplayLine", new Class[]{int.class, Component.class});
            syncLines = var1.getMethod("syncDisplayLines", new Class[0]);
            ready = true;
            return true;
         } catch (Throwable var3) {
            broken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: couldn't reach Create Controlling's console API; consoles won't follow their machines", var3);
            return false;
         }
      } else {
         return false;
      }
   }

   /**
    * 2.170: keep a machine's console in step, and every copy of that console stamped in a control room (any
    * dimension, any distance: see RemoteConsoles).
    */
   public static void sync(Level var0, BlockPos var1, BlockPos machine, String var2, Map<String, Integer> var3, String... var4) {
      ControllingConsoles.seen(var0, var1, machine, var2);
      if (var0 instanceof net.minecraft.server.level.ServerLevel msl) {
         mirror(msl, var1, machine, var2);
      }
      sync(var0, var1, var2, var3, var4);
      if (var0 instanceof net.minecraft.server.level.ServerLevel sl) {
         RemoteConsoles.copies(sl, machine, var2, (cl, cp) -> sync(cl, cp, var2, var3, var4));
      }
   }

   public static void sync(Level var0, BlockPos var1, String var2, Map<String, Integer> var3, String... var4) {
      if (var0.getBlockEntity(var1) instanceof com.riftwalk.machine.RiftControlDeskBlockEntity var30) {
         // 2.148: Rift Walk's own desk shows the machine's real switch positions and the same display lines
         var30.report(var3, var4);
         return;
      }
      if (init()) {
         try {
            Optional var5 = (Optional)console.invoke(null, new Object[]{var0, var1});
            if (var5.isEmpty()) {
               return;
            }

            Object var6 = var5.get();
            long var7 = var0.getGameTime();
            if (!var3.isEmpty()) {
               HashMap var9 = new HashMap();

               for (String var11 : var3.keySet()) {
                  var9.put(ControllingConsoles.id(var2, var11), var11);
               }

               for (Object var22 : (List)components.invoke(null, new Object[]{var6})) {
                  String var12 = (String)var9.get((UUID)idOf.invoke(var22, new Object[0]));
                  if (var12 != null) {
                     int var13 = (Integer)signal.invoke(null, new Object[]{var22});
                     int var14 = (Integer)var3.get(var12);
                     String var15 = var1.asLong() + ":" + var12;
                     if (var13 == var14) {
                        SINCE.remove(var15);
                     } else {
                        long var16 = (Long)SINCE.computeIfAbsent(var15, var2x -> var7);
                        if (var7 - var16 >= 30L) {
                           if (com.riftwalk.RiftConfig.logActivity())
                              RiftWalkMod.LOGGER.info("Rift Walk: console {} at {}: '{}' set from {} to {} to match the machine", var2, var1, var12, var13, var14);
                           setSignal.invoke(null, new Object[]{var6, var22, var14});
                           SINCE.remove(var15);
                        }
                     }
                  }
               }
            }

            String var19 = String.join("\n", var4);
            String var21 = var0.dimension().location() + "@" + var1.asLong();
            if (!var19.equals(SHOWN.get(var21))) {
               for (int var23 = 0; var23 < var4.length; var23++) {
                  // 2.167: readouts number the console's text lines from 1 (0 is "no line"): the machine's first line is line 1
                  setLine.invoke(var6, new Object[]{var23 + 1, Component.literal(var4[var23])});
               }

               syncLines.invoke(var6, new Object[0]);
               SHOWN.put(var21, var19);
            }
         } catch (Throwable var18) {
            broken = true;
            RiftWalkMod.LOGGER.warn("Rift Walk: couldn't keep a Create Controlling console in step; consoles won't follow their machines", var18);
         }
      }
   }

   /**
    * 3.5.1 (owner: "the local controls and the control room controls are fighting. So some things are leaving stuck on
    * or off", and "make sure local controls supersede control room controls"): every copy of a console sends on the
    * same channels, and a channel is on while any copy holds it on, so a switch turned off in one place was held on by
    * its copy elsewhere (then put back on to match the machine). Now the copies of a switch, knob or selector move
    * together: one changed at the machine's own console is copied to every control room copy (the machine's console
    * wins when both change at once); one changed in a control room is copied to the machine's console and the other
    * copies. A copy seen for the first time (a room just loaded) is set to the machine's console.
    */
   private static final Map<String, Integer> LAST = new HashMap<>();
   private static Class<?> switchEl, analogEl, latchEl, coveredEl;

   private static boolean latching(Object el) {
      try {
         if (switchEl == null) {
            String b = "dev.mccastle91.createcontrolling.panel.element.";
            switchEl = Class.forName(b + "SwitchElement");
            analogEl = Class.forName(b + "AnalogElement");
            latchEl = Class.forName(b + "LatchingButtonElement");
            coveredEl = Class.forName(b + "CoveredSwitchElement");
         }
      } catch (Throwable t) {
         return false;
      }
      // 3.6.5 (owner: the Spire's throttle "stuck at max ... in ctrl room and spire"): Control Extras' telegraph (the
      // Spire's throttle) and selector knob hold a position too. They were not kept in step, so the machine's console
      // and the room's copy both sent on the channel and the higher one always won
      String cn = el.getClass().getName();
      return switchEl.isInstance(el) || analogEl.isInstance(el) || latchEl.isInstance(el) || coveredEl.isInstance(el)
         || cn.equals("dev.controlextras.part.TelegraphElement") || cn.equals("dev.controlextras.part.SelectorElement");
   }

   private record Held(String key, Object panel, Object el, int signal, boolean locked) {
   }

   /** 3.5.2: one part's signal on a console (null if the console or the part is not there). */
   @javax.annotation.Nullable
   public static Integer signalOf(Level l, BlockPos p, UUID id) {
      if (!init()) {
         return null;
      }
      try {
         Optional<?> c = (Optional<?>)console.invoke(null, l, p);
         if (c.isEmpty()) {
            return null;
         }
         for (Object el : (List<?>)components.invoke(null, c.get())) {
            if (id.equals(idOf.invoke(el))) {
               return (Integer)signal.invoke(null, el);
            }
         }
      } catch (Throwable t) {
         return null;
      }
      return null;
   }

   /** 3.5.2: set one part on a console (a guard put back down, say). */
   public static void setSignalOf(Level l, BlockPos p, UUID id, int v) {
      if (!init()) {
         return;
      }
      try {
         Optional<?> c = (Optional<?>)console.invoke(null, l, p);
         if (c.isEmpty()) {
            return;
         }
         for (Object el : (List<?>)components.invoke(null, c.get())) {
            if (id.equals(idOf.invoke(el))) {
               setSignal.invoke(null, c.get(), el, v);
               return;
            }
         }
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't set a console part", t);
      }
   }

   /** 3.5.2: the ids of a console's controls (the parts that send). */
   static java.util.Set<UUID> senders(Level l, BlockPos p) {
      java.util.Set<UUID> out = new java.util.HashSet<>();
      if (!init()) {
         return out;
      }
      try {
         Optional<?> c = (Optional<?>)console.invoke(null, l, p);
         if (c.isEmpty()) {
            return out;
         }
         for (Object el : (List<?>)components.invoke(null, c.get())) {
            java.lang.reflect.Method tx = el.getClass().getMethod("isTransmitter");
            if ((Boolean)tx.invoke(el)) {
               out.add((UUID)idOf.invoke(el));
            }
         }
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't read a console's controls", t);
      }
      return out;
   }

   private static Map<UUID, Held> held(Level l, BlockPos p) throws Exception {
      Map<UUID, Held> out = new HashMap<>();
      Optional<?> c = (Optional<?>)console.invoke(null, l, p);
      if (c.isEmpty()) {
         return out;
      }
      Object panel = c.get();
      String where = l.dimension().location() + "@" + p.asLong() + ":";
      boolean locked = l instanceof net.minecraft.server.level.ServerLevel sl && RemoteConsoles.locked(sl, p);
      for (Object el : (List<?>)components.invoke(null, panel)) {
         if (latching(el)) {
            UUID id = (UUID)idOf.invoke(el);
            out.put(id, new Held(where + id, panel, el, (Integer)signal.invoke(null, el), locked));
         }
      }
      return out;
   }

   static void mirror(net.minecraft.server.level.ServerLevel ml, BlockPos local, BlockPos machine, String design) {
      if (!init() || !ml.isLoaded(local)) {
         return;
      }
      List<Map<UUID, Held>> rooms = new java.util.ArrayList<>();
      try {
         Map<UUID, Held> mine = held(ml, local);
         if (mine.isEmpty()) {
            return;
         }
         RemoteConsoles.copies(ml, machine, design, (cl, cp) -> {
            try {
               rooms.add(held(cl, cp));
            } catch (Exception e) {
               throw new RuntimeException(e);
            }
         });
         if (rooms.isEmpty()) {
            return;
         }
         for (Map.Entry<UUID, Held> e : mine.entrySet()) {
            Held m = e.getValue();
            Integer was = LAST.get(m.key());
            int v = m.signal();
            if (was != null && was == m.signal()) {
               // the machine's console is unchanged: a control room copy that was changed sets the value
               for (Map<UUID, Held> r : rooms) {
                  Held h = r.get(e.getKey());
                  // 3.5.2: a copy in a room whose master key is at LOCAL never leads (it is put back to the machine's)
                  if (h != null && !h.locked() && LAST.containsKey(h.key()) && LAST.get(h.key()) != h.signal() && h.signal() != v) {
                     v = h.signal();
                     break;
                  }
               }
            }
            if (v != m.signal()) {
               setSignal.invoke(null, m.panel(), m.el(), v);
            }
            LAST.put(m.key(), v);
            for (Map<UUID, Held> r : rooms) {
               Held h = r.get(e.getKey());
               if (h == null) {
                  continue;
               }
               if (h.signal() != v) {
                  setSignal.invoke(null, h.panel(), h.el(), v);
               }
               LAST.put(h.key(), v);
            }
         }
      } catch (Throwable t) {
         RiftWalkMod.LOGGER.warn("Rift Walk: couldn't keep a console's control room copies in step", t);
      }
   }

   public static String pct(String var0, int var1) {
      return pad(var0, Math.round(var1 * 100 / 15.0F) + "%");
   }

   public static String pad(String var0, String var1) {
      int var2 = Math.max(1, 12 - var0.length() - var1.length());
      return var0 + " ".repeat(var2) + var1;
   }
}
