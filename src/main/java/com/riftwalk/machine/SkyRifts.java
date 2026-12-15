package com.riftwalk.machine;

import com.riftwalk.network.SkyRiftSyncPayload;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "riftwalk")
public final class SkyRifts {
   public static final int SEGMENTS = 192;
   private static final double LEAN = Math.toRadians(80.0);
   private static final Map<ResourceKey<Level>, Map<Long, SkyRifts.Seen>> SERVER = new ConcurrentHashMap();
   private static final Set<ResourceKey<Level>> SENT = new HashSet();
   private static volatile List<SkyRifts.Rift> client = List.of();
   private static volatile ResourceKey<Level> clientDim;

   private SkyRifts() {
   }

   public static Vec3 normal(SkyRifts.Rift var0) {
      Vec3 var1 = var0.dir();
      Vec3 var2 = new Vec3(-var1.z, 0.0, var1.x).scale(-1.0);
      return var2.scale(Math.cos(LEAN)).add(0.0, -Math.sin(LEAN), 0.0).normalize();
   }

   public static Vec3 across(SkyRifts.Rift var0, Vec3 var1) {
      Vec3 var2 = normal(var0).cross(var1);
      return var2.lengthSqr() < 1.0E-9 ? new Vec3(0.0, 1.0, 0.0) : var2.normalize();
   }

   public static float facing(SkyRifts.Rift var0, Vec3 var1) {
      double var2 = Mth.clamp(var1.subtract(var0.centre()).dot(var0.dir()) / var0.length() + 0.5, 0.0, 1.0);
      Vec3 var4 = var1.subtract(axis(var0, var2));
      double var5 = var4.length();
      if (var5 < 0.001) {
         return 1.0F;
      }

      double var7 = var4.dot(normal(var0));
      return (float)Mth.clamp(Math.max((var7 + 0.5) / 3.0, (var7 / var5 + 0.03) / 0.12), 0.0, 1.0);
   }

   public static float hash(long var0, int var2) {
      long var3 = var0 * -7046029254386353131L + var2 * -4417276706812531889L;
      var3 ^= var3 >>> 31;
      var3 *= -4658895280553007687L;
      var3 ^= var3 >>> 29;
      return (float)(var3 >>> 40) / 1.6777216E7F;
   }

   public static Vec3 axis(SkyRifts.Rift var0, double var1) {
      Vec3 var3 = var0.dir();
      double var4 = (var1 - 0.5) * var0.length();
      double var6 = Math.sin(var1 * Math.PI) * var0.length() * 0.03;
      double var8 = Math.sin(var1 * Math.PI * 2.0 + var0.id() % 7L) * var0.length() * 0.025;
      return new Vec3(var0.x() + var3.x * var4 - var3.z * var8, var0.y() + var6, var0.z() + var3.z * var4 + var3.x * var8);
   }

   public static double halfWidth(SkyRifts.Rift var0, double var1) {
      if (!(var1 <= 0.0) && !(var1 >= 1.0)) {
         double var3 = Math.sin(Math.min(1.0, var1 / 0.2) * Math.PI / 2.0);
         double var5 = Math.sin(Math.min(1.0, (1.0 - var1) / 0.2) * Math.PI / 2.0);
         double var7 = Math.pow(var3 * var5, 1.1);
         double var9 = ragged(var0, var1);
         double var11 = 1.0 + 0.08 * Math.exp(-Math.pow((var1 - 0.52) / 0.1, 2.0));
         double var13 = Mth.clamp((var0.open() - 0.12) / 0.88, 0.0, 1.0);
         double var15 = Mth.clamp(var13 * 1.35 - Math.abs(var1 - 0.5) * 0.7, 0.0, 1.0);
         var15 = var15 * var15 * (3.0 - 2.0 * var15);
         return var0.width() * 0.5 * var7 * var9 * var11 * var15;
      } else {
         return 0.0;
      }
   }

   private static double ragged(SkyRifts.Rift var0, double var1) {
      double var3 = 1.0 - Math.abs(2.0 * smooth(var0.id() + 31L, var1 * 46.0) - 1.0);
      return 0.76 + 0.24 * smooth(var0.id(), var1 * 13.0) + 0.16 * var3 + 0.1 * (smooth(var0.id() + 17L, var1 * 95.0) - 0.5);
   }

   private static double smooth(long var0, double var2) {
      int var4 = (int)Math.floor(var2);
      double var5 = var2 - var4;
      double var7 = var5 * var5 * (3.0 - 2.0 * var5);
      return Mth.lerp(var7, hash(var0, var4), hash(var0, var4 + 1));
   }

   public static double overhead(SkyRifts.Rift var0, double var1, double var3, double var5) {
      Vec3 var7 = var0.dir();
      double var8 = ((var1 - var0.x()) * var7.x + (var3 - var0.z()) * var7.z) / var0.length() + 0.5;
      if (!(var8 <= 0.02) && !(var8 >= 0.98)) {
         double var10 = halfWidth(var0, var8);
         if (var10 < 1.0) {
            return Double.NaN;
         }

         Vec3 var12 = axis(var0, var8);
         Vec3 var13 = axis(var0, Math.min(1.0, var8 + 0.01)).subtract(axis(var0, Math.max(0.0, var8 - 0.01))).normalize();
         Vec3 var14 = across(var0, var13);
         double var15 = var14.x * var14.x + var14.z * var14.z;
         if (var15 < 1.0E-6) {
            return Double.NaN;
         }

         double var17 = ((var1 - var12.x) * var14.x + (var3 - var12.z) * var14.z) / var15;
         return Math.abs(var17) > var10 * var5 ? Double.NaN : var12.y + var17 * var14.y;
      } else {
         return Double.NaN;
      }
   }

   public static float under(SkyRifts.Rift var0, double var1, double var3) {
      if (var0.open() < 0.05F) {
         return 0.0F;
      }

      Vec3 var5 = var0.dir();
      double var6 = ((var1 - var0.x()) * var5.x + (var3 - var0.z()) * var5.z) / var0.length() + 0.5;
      Vec3 var8 = axis(var0, Mth.clamp(var6, 0.03, 0.97));
      double var9 = Math.hypot(var1 - var8.x, var3 - var8.z);
      double var11 = var0.width() * 1.6;
      double var13 = Mth.clamp(1.0 - var9 / var11, 0.0, 1.0);
      var13 = var13 * var13 * (3.0 - 2.0 * var13);
      return (float)(var13 * Mth.clamp((var0.open() - 0.05) / 0.5, 0.0, 1.0));
   }

   public static float under(List<SkyRifts.Rift> var0, double var1, double var3, SkyRifts.Rift[] var5) {
      float var6 = 0.0F;

      for (SkyRifts.Rift var8 : var0) {
         float var9 = under(var8, var1, var3);
         if (var9 > var6) {
            var6 = var9;
            if (var5 != null) {
               var5[0] = var8;
            }
         }
      }

      return var6;
   }

   public static Vec3 underLine(SkyRifts.Rift var0, double var1, double var3, double var5) {
      Vec3 var7 = var0.dir();
      double var8 = Mth.clamp(((var1 - var0.x()) * var7.x + (var5 - var0.z()) * var7.z) / var0.length() + 0.5, 0.03, 0.97);
      Vec3 var10 = axis(var0, var8);
      return new Vec3(var10.x, var3, var10.z);
   }

   public static double[] locate(SkyRifts.Rift var0, Vec3 var1) {
      Vec3 var2 = var0.dir();
      double var3 = var1.subtract(var0.centre()).dot(var2) / var0.length() + 0.5;
      if (!(var3 <= 0.0) && !(var3 >= 1.0)) {
         double var5 = halfWidth(var0, var3);
         if (var5 < 0.3) {
            return null;
         }

         Vec3 var7 = var1.subtract(axis(var0, var3));
         Vec3 var8 = axis(var0, Math.min(1.0, var3 + 0.01)).subtract(axis(var0, Math.max(0.0, var3 - 0.01))).normalize();
         return Math.abs(var7.dot(normal(var0))) > 3.5 ? null : new double[]{var3, Math.abs(var7.dot(across(var0, var8))) / var5};
      } else {
         return null;
      }
   }

   // 2.109.1: a rift nobody holds open any more doesn't vanish: it heals. It narrows quickly for a few seconds, then
   // knits shut slowly from both ends over HEAL_TICKS, starting from at least a quarter of the widest it was lately.
   public static final int HEAL_TICKS = 3600;
   private static final Map<ResourceKey<Level>, Map<Long, SkyRifts.Healing>> HEALING = new ConcurrentHashMap<>();

   private record Healing(SkyRifts.Rift rift, long from, float open) {
   }

   public static void report(ServerLevel var0, SkyRifts.Rift var1) {
      Map<Long, SkyRifts.Seen> m = SERVER.computeIfAbsent(var0.dimension(), var0x -> new ConcurrentHashMap());
      SkyRifts.Seen prev = m.get(var1.id());
      float peak = Math.max(var1.open(), prev == null ? 0.0F : prev.peak() * 0.9995F);
      m.put(var1.id(), new SkyRifts.Seen(var1, var0.getServer().getTickCount(), peak));
      Map<Long, SkyRifts.Healing> h = HEALING.get(var0.dimension());
      if (h != null) {
         h.remove(var1.id());
      }
   }

   private static void startHealing(ServerLevel lv, SkyRifts.Seen seen) {
      // capped below 0.6 so a healing scar never carries anyone through (anchors need 0.6+)
      float from = Math.min(0.55F, Math.max(seen.rift().open(), 0.25F * seen.peak()));
      if (from > 0.01F) {
         HEALING.computeIfAbsent(lv.dimension(), k -> new ConcurrentHashMap<>())
            .put(seen.rift().id(), new SkyRifts.Healing(seen.rift(), lv.getServer().getTickCount(), from));
      }
   }

   public static void forget(ServerLevel var0, long var1) {
      Map<Long, SkyRifts.Seen> var3 = SERVER.get(var0.dimension());
      if (var3 != null) {
         SkyRifts.Seen seen = var3.remove(var1);
         if (seen != null) {
            startHealing(var0, seen);
         }
      }
   }

   /** The healing scars in this level right now, as rifts with their opening, length and width easing down. */
   private static final Map<Long, Integer> SPARKED = new java.util.HashMap<>();

   private static List<SkyRifts.Rift> healing(ServerLevel lv) {
      Map<Long, SkyRifts.Healing> h = HEALING.get(lv.dimension());
      if (h == null || h.isEmpty()) {
         return List.of();
      }
      int now = lv.getServer().getTickCount();
      h.values().removeIf(x -> now - x.from() > HEAL_TICKS || now < x.from());
      ArrayList<SkyRifts.Rift> out = new ArrayList<>();
      for (SkyRifts.Healing x : h.values()) {
         float s = (now - x.from()) / 20.0F;
         float f = Mth.clamp((now - x.from()) / (float)HEAL_TICKS, 0.0F, 1.0F);
         // quick narrowing for eight seconds, then the long slow knit
         float early = s < 8.0F ? 1.0F - 0.6F * (s / 8.0F) * (s / 8.0F) * (3.0F - 2.0F * s / 8.0F) : 0.4F;
         float open = x.open() * early * (float)Math.pow(1.0F - f, 1.3);
         SkyRifts.Rift r = x.rift();
         out.add(new SkyRifts.Rift(r.id(), r.x(), r.y(), r.z(), r.yaw(), r.length() * (0.35F + 0.65F * (1.0F - f)), r.width() * (0.5F + 0.5F * (1.0F - f)),
            Math.max(0.004F, open), r.age() + (now - (int)x.from()), r.exit()));
         // 2.112: the scar spits sparks as it knits, fewer as it closes. Sent long-range so it shows from the ground
         if (now % 12 == 0 && SPARKED.put(r.id(), now) != (Integer)now) {
            float len = r.length() * (0.35F + 0.65F * (1.0F - f)) * 0.3F;
            int count = 2 + (int)(10.0F * (1.0F - f));
            for (net.minecraft.server.level.ServerPlayer pl : lv.players()) {
               if (pl.distanceToSqr(r.x(), pl.getY(), r.z()) < 300.0 * 300.0) {
                  lv.sendParticles(pl, net.minecraft.core.particles.ParticleTypes.END_ROD, true, r.x(), r.y(), r.z(), count, len, 0.6, len, 0.05);
                  lv.sendParticles(pl, net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, true, r.x(), r.y(), r.z(), count, len, 0.4, len, 0.3);
               }
            }
         }
      }
      return out;
   }

   public static List<SkyRifts.Rift> server(ServerLevel var0) {
      Map<Long, SkyRifts.Seen> var1 = SERVER.get(var0.dimension());
      if (var1 != null && !var1.isEmpty()) {
         int var2 = var0.getServer().getTickCount();
         var1.values().removeIf(var1x -> {
            boolean gone = var2 - var1x.at() > 40L || var2 < var1x.at();
            if (gone) {
               startHealing(var0, var1x);
            }
            return gone;
         });
         ArrayList var3 = new ArrayList(var1.size());

         for (SkyRifts.Seen var5 : (java.lang.Iterable<SkyRifts.Seen>)(Object)(var1.values())) {
            var3.add(var5.rift());
         }

         var3.addAll(healing(var0));
         return var3;
      } else {
         return healing(var0);
      }
   }

   @SubscribeEvent
   public static void onServerStarting(ServerStartingEvent var0) {
      SERVER.clear();
      HEALING.clear();
      SENT.clear();
   }

   @SubscribeEvent
   public static void onServerTick(Post var0) {
      if (var0.getServer().getTickCount() % 10 == 0) {
         flush(var0.getServer());
      }
   }

   public static void flush(MinecraftServer var0) {
      for (ServerLevel var2 : var0.getAllLevels()) {
         List var3 = server(var2);
         boolean var4 = SENT.contains(var2.dimension());
         if (!var3.isEmpty() || var4) {
            PacketDistributor.sendToPlayersInDimension(var2, new SkyRiftSyncPayload(var2.dimension().location(), var3), new CustomPacketPayload[0]);
            if (var3.isEmpty()) {
               SENT.remove(var2.dimension());
            } else {
               SENT.add(var2.dimension());
            }
         }
      }
   }

   public static void clientSet(ResourceKey<Level> var0, List<SkyRifts.Rift> var1) {
      clientDim = var0;
      client = List.copyOf(var1);
   }

   public static List<SkyRifts.Rift> client(Level var0) {
      return var0.dimension().equals(clientDim) ? client : List.of();
   }

   public record Rift(long id, double x, double y, double z, float yaw, float length, float width, float open, int age, boolean exit) {
      public Vec3 centre() {
         return new Vec3(this.x, this.y, this.z);
      }

      public Vec3 dir() {
         double var1 = Math.toRadians(this.yaw);
         return new Vec3(-Math.sin(var1), 0.0, Math.cos(var1));
      }
   }

   private record Seen(SkyRifts.Rift rift, long at, float peak) {
   }
}
