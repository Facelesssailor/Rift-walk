package com.riftwalk.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.riftwalk.RiftWalkMod;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Rift Lance kills (2.100): the beam goes through and the body comes apart outward from the wound.
 * The creature's own model is redrawn face by face. Faces on the beam's line vanish at once (the pierce),
 * the rest go dark in the glare, heat white-hot as a front spreads out from the wound, then tear away,
 * spin, fly outward and cool to ash. Embers stream from the front and sparks blow out behind.
 */
@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class Disintegrate {
   /** How fast the front spreads, blocks per tick. */
   private static final float SPEED = 0.085F;
   private static final int LIFE = 80;
   private static final float FLY = 26.0F;

   private static final Map<Integer, Candidate> CANDIDATES = new HashMap<>();
   private static final Map<Integer, Ghost> GHOSTS = new HashMap<>();
   private static boolean drawing;

   private Disintegrate() {
   }

   private record Candidate(Vec3 a, Vec3 dir, long until) {
   }

   private static final class Ghost {
      final LivingEntity e;
      final Vec3 pos;
      final Vec3 hole;
      final Vec3 dir;
      final float body, head, pitch;
      final long seed;
      int age;

      Ghost(LivingEntity e, Vec3 hole, Vec3 dir) {
         this.e = e;
         this.pos = e.position();
         this.hole = hole;
         this.dir = dir;
         this.body = e.yBodyRot;
         this.head = e.yHeadRot;
         this.pitch = e.getXRot();
         this.seed = e.getId() * 0x9E3779B97F4A7C15L;
      }
   }

   /** Called when a lance beam lands: remember every creature on its path, in case it dies. */
   public static void consider(ClientLevel level, Vec3 a, Vec3 b) {
      Vec3 d = b.subtract(a);
      double len = d.length();
      if (len < 0.01) {
         return;
      }
      Vec3 dir = d.scale(1.0 / len);
      long until = level.getGameTime() + 30;
      for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(2.0))) {
         Vec3 c = e.getBoundingBox().getCenter();
         double along = Mth.clamp(c.subtract(a).dot(dir), 0.0, len + 1.5);
         double off = c.distanceTo(a.add(dir.scale(along)));
         if (off < e.getBbWidth() * 0.5 + 1.2) {
            CANDIDATES.put(e.getId(), new Candidate(a, dir, until));
         }
      }
   }

   @SubscribeEvent
   public static void onTick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null) {
         CANDIDATES.clear();
         GHOSTS.clear();
         return;
      }
      long gt = level.getGameTime();
      Iterator<Map.Entry<Integer, Candidate>> it = CANDIDATES.entrySet().iterator();
      while (it.hasNext()) {
         Map.Entry<Integer, Candidate> en = it.next();
         Candidate cd = en.getValue();
         Entity ent = level.getEntity(en.getKey());
         if (gt > cd.until() || ent == null) {
            it.remove();
            continue;
         }
         if (ent instanceof LivingEntity le && le.isDeadOrDying() && !GHOSTS.containsKey(le.getId())) {
            if (le == mc.player && !mc.gameRenderer.getMainCamera().isDetached()) {
               it.remove();
               continue;
            }
            Vec3 c = le.getBoundingBox().getCenter().add(0.0, le.getBbHeight() * 0.1, 0.0);
            double along = c.subtract(cd.a()).dot(cd.dir());
            Vec3 hole = cd.a().add(cd.dir().scale(along));
            // keep the wound inside the body
            AABB bb = le.getBoundingBox();
            hole = new Vec3(Mth.clamp(hole.x, bb.minX, bb.maxX), Mth.clamp(hole.y, bb.minY, bb.maxY), Mth.clamp(hole.z, bb.minZ, bb.maxZ));
            GHOSTS.put(le.getId(), new Ghost(le, hole, cd.dir()));
            it.remove();
         }
      }
      Iterator<Ghost> gi = GHOSTS.values().iterator();
      while (gi.hasNext()) {
         Ghost g = gi.next();
         g.age++;
         if (g.age > LIFE) {
            gi.remove();
            continue;
         }
         // embers off the spreading front, sparks blown out behind along the beam
         float front = g.age * SPEED;
         double size = Math.max(g.e.getBbWidth(), g.e.getBbHeight());
         if (front < size * 1.3) {
            for (int i = 0; i < 4; i++) {
               Vec3 rd = randomDir(g.seed + g.age * 31L + i);
               Vec3 p = g.hole.add(rd.scale(front));
               LanceImpact.spark(p, rd.scale(0.06 + 0.1 * Fx.hash(g.seed, g.age * 7 + i)).add(0.0, 0.03, 0.0), false);
            }
         }
         if (g.age < 12) {
            for (int i = 0; i < 6; i++) {
               Vec3 rd = randomDir(g.seed * 3 + g.age * 17L + i).scale(0.25);
               LanceImpact.spark(g.hole, g.dir.add(rd).normalize().scale(0.35 + 0.4 * Fx.hash(g.seed, 500 + g.age * 7 + i)), true);
            }
         }
      }
   }

   private static Vec3 randomDir(long s) {
      double u = Fx.hash(s, 1) * 2.0 - 1.0, a = Fx.hash(s, 2) * Math.PI * 2.0, r = Math.sqrt(1.0 - u * u);
      return new Vec3(r * Math.cos(a), u, r * Math.sin(a));
   }

   /** Hide the normal rendering (and death fall) of a creature that is coming apart; we draw it ourselves. */
   @SubscribeEvent
   public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
      if (!drawing && GHOSTS.containsKey(event.getEntity().getId())) {
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public static void onStage(RenderLevelStageEvent event) {
      if (event.getStage() != Stage.AFTER_ENTITIES || GHOSTS.isEmpty()) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return;
      }
      float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
      Vec3 cam = event.getCamera().getPosition();
      EntityRenderDispatcher erd = mc.getEntityRenderDispatcher();
      BufferSource base = mc.renderBuffers().bufferSource();
      VertexConsumer glow = LateGlow.glow();
      List<Integer> failed = new ArrayList<>();
      for (Ghost g : GHOSTS.values()) {
         try {
            LivingEntity e = g.e;
            e.deathTime = 0;
            e.hurtTime = 0;
            e.yBodyRot = e.yBodyRotO = g.body;
            e.yHeadRot = e.yHeadRotO = g.head;
            e.setXRot(g.pitch);
            e.xRotO = g.pitch;
            float age = g.age + pt;
            Vec3 rel = g.pos.subtract(cam);
            Dissolver d = new Dissolver(g, g.hole.subtract(cam), age, glow);
            MultiBufferSource wrap = rt -> d.wrap(base.getBuffer(rt));
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(g.pos.add(0.0, 0.5, 0.0)));
            drawing = true;
            erd.render(e, rel.x, rel.y, rel.z, g.body, 0.0F, new PoseStack(), wrap, light);
         } catch (Throwable t) {
            RiftWalkMod.LOGGER.warn("Rift Walk: a creature's disintegration failed to draw", t);
            failed.add(g.e.getId());
         } finally {
            drawing = false;
         }
      }
      base.endBatch();
      failed.forEach(GHOSTS::remove);
   }

   /** Decides, face by face, what happens to the model this frame. */
   private static final class Dissolver {
      final Ghost g;
      final Vec3 hole;
      final float age;
      final VertexConsumer glow;
      final float beam;

      Dissolver(Ghost g, Vec3 hole, float age, VertexConsumer glow) {
         this.g = g;
         this.hole = hole;
         this.age = age;
         this.glow = glow;
         this.beam = 1.0F - Mth.clamp((age - 18.0F) / 10.0F, 0.0F, 1.0F);
      }

      VertexConsumer wrap(VertexConsumer d) {
         return new Faces(d, this);
      }

      void quad(VertexConsumer out, float[] q) {
         float cx = 0, cy = 0, cz = 0;
         for (int i = 0; i < 4; i++) {
            cx += q[i * 11] * 0.25F;
            cy += q[i * 11 + 1] * 0.25F;
            cz += q[i * 11 + 2] * 0.25F;
         }
         Vec3 c = new Vec3(cx, cy, cz);
         Vec3 rel = c.subtract(hole);
         long key = ((long)Math.floor(cx * 8 + 1000) * 73856093L) ^ ((long)Math.floor(cy * 8 + 1000) * 19349663L) ^ ((long)Math.floor(cz * 8 + 1000) * 83492791L);
         float n = Fx.hash(g.seed ^ key, 1), n2 = Fx.hash(g.seed ^ key, 2);
         // the pierce: faces right on the beam's line are gone the moment it lands
         double along = rel.dot(g.dir);
         double across = rel.subtract(g.dir.scale(along)).length();
         if (across < 0.16 + 0.06 * n && age > 1.0F) {
            return;
         }
         float dist = (float)rel.length() * (0.8F + 0.4F * n);
         float detach = dist / SPEED + 1.0F;
         float[] o = q.clone();
         float heat;
         float tint;
         if (age < detach) {
            heat = Mth.clamp(1.0F - (dist - age * SPEED) / 0.32F, 0.0F, 1.0F);
            tint = 1.0F - 0.62F * beam * (1.0F - heat);           // dark against the glare
         } else {
            float ft = age - detach;
            float shrink = 1.0F - ft / FLY;
            if (shrink <= 0.0F) {
               return;
            }
            Vec3 outDir = rel.lengthSqr() < 1.0E-6 ? g.dir : rel.normalize();
            Vec3 vel = outDir.scale(0.05 + 0.08 * n2).add(g.dir.scale(0.035 + 0.04 * n));
            Vec3 off = vel.scale(ft).add(0.0, -0.0025 * ft * ft, 0.0);
            Quaternionf rot = new Quaternionf().rotateAxis(ft * (0.15F + 0.25F * n) * (n2 < 0.5F ? -1 : 1),
               new Vector3f((float)outDir.z, 0.3F, (float)-outDir.x).normalize());
            for (int i = 0; i < 4; i++) {
               Vector3f p = new Vector3f(q[i * 11] - cx, q[i * 11 + 1] - cy, q[i * 11 + 2] - cz).mul(shrink);
               rot.transform(p);
               o[i * 11] = cx + p.x + (float)off.x;
               o[i * 11 + 1] = cy + p.y + (float)off.y;
               o[i * 11 + 2] = cz + p.z + (float)off.z;
            }
            heat = Math.max(0.0F, 1.0F - ft / 11.0F);
            tint = Mth.lerp(Mth.clamp(ft / 14.0F, 0.0F, 1.0F), 1.0F, 0.2F);   // cools to ash
         }
         for (int i = 0; i < 4; i++) {
            int col = Float.floatToRawIntBits(q[i * 11 + 3]);
            int a = col >>> 24 & 255, r = col >> 16 & 255, gr = col >> 8 & 255, b = col & 255;
            float hr = Mth.lerp(heat * 0.5F, tint, 1.0F), hg = Mth.lerp(heat * 0.5F, tint, 0.85F), hb = Mth.lerp(heat * 0.5F, tint, 0.7F);
            int nc = a << 24 | (int)(r * hr) << 16 | (int)(gr * hg) << 8 | (int)(b * hb);
            out.addVertex(o[i * 11], o[i * 11 + 1], o[i * 11 + 2], nc, o[i * 11 + 4], o[i * 11 + 5],
               Float.floatToRawIntBits(o[i * 11 + 6]), Float.floatToRawIntBits(o[i * 11 + 7]), o[i * 11 + 8], o[i * 11 + 9], o[i * 11 + 10]);
         }
         if (heat > 0.02F) {
            float[] hc = LanceImpact.heat(0.45F + 0.55F * heat);
            float nx = o[8], ny = o[9], nz = o[10];
            for (int i = 0; i < 4; i++) {
               glow.addVertex(o[i * 11] + nx * 0.01F, o[i * 11 + 1] + ny * 0.01F, o[i * 11 + 2] + nz * 0.01F).setColor(hc[0], hc[1], hc[2], 0.85F * heat);
            }
         }
      }
   }

   /** Catches each face of the model (four vertices) and hands it to the dissolver; anything else passes straight through. */
   private static final class Faces implements VertexConsumer {
      final VertexConsumer d;
      final Dissolver dis;
      final float[] q = new float[44];
      int n;

      Faces(VertexConsumer d, Dissolver dis) {
         this.d = d;
         this.dis = dis;
      }

      @Override
      public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
         int b = this.n * 11;
         this.q[b] = x;
         this.q[b + 1] = y;
         this.q[b + 2] = z;
         this.q[b + 3] = Float.intBitsToFloat(color);
         this.q[b + 4] = u;
         this.q[b + 5] = v;
         this.q[b + 6] = Float.intBitsToFloat(overlay);
         this.q[b + 7] = Float.intBitsToFloat(light);
         this.q[b + 8] = nx;
         this.q[b + 9] = ny;
         this.q[b + 10] = nz;
         if (++this.n == 4) {
            this.n = 0;
            this.dis.quad(this.d, this.q);
         }
      }

      @Override
      public VertexConsumer addVertex(float x, float y, float z) {
         return this.d.addVertex(x, y, z);
      }

      @Override
      public VertexConsumer setColor(int r, int g, int b, int a) {
         return this.d.setColor(r, g, b, a);
      }

      @Override
      public VertexConsumer setUv(float u, float v) {
         return this.d.setUv(u, v);
      }

      @Override
      public VertexConsumer setUv1(int u, int v) {
         return this.d.setUv1(u, v);
      }

      @Override
      public VertexConsumer setUv2(int u, int v) {
         return this.d.setUv2(u, v);
      }

      @Override
      public VertexConsumer setNormal(float x, float y, float z) {
         return this.d.setNormal(x, y, z);
      }
   }
}
