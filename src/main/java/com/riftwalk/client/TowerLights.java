package com.riftwalk.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 2.109.1: obstruction lights on the tall machines, at the "tower_lights" points of a model ([x, y, z, kind] in model
 * space). Red lights (kind 0) glow up and down once every 1.5 s, all of a machine's red lights together, offset per
 * machine so neighbours don't pulse in step; the white strobe (kind 1) gives one sharp flash every 2 s. Each light is
 * a tight bright core and a wide soft halo, sized a little with distance so it still reads from far off.
 */
public final class TowerLights {
   private static final float[] RED = {1.0F, 0.12F, 0.08F};
   private static final float[] RED_HOT = {1.0F, 0.55F, 0.45F};
   private static final float[] WHITE = {1.0F, 1.0F, 1.0F};

   private static final java.util.ArrayList<float[]> MARKED = new java.util.ArrayList<>();

   private TowerLights() {
   }

   /** 2.110.1: lights now ride on the node they are mounted on. Call before drawing a machine's node tree. */
   public static void begin() {
      MARKED.clear();
   }

   /** From drawNode, once the node's own transform (and any clip or animation) is applied. */
   public static void mark(Matrix4f m, float[][] lights) {
      if (lights == null) {
         return;
      }
      for (float[] l : lights) {
         org.joml.Vector3f v = m.transformPosition(l[0], l[1], l[2], new org.joml.Vector3f());
         MARKED.add(new float[]{v.x, v.y, v.z, l.length > 3 ? l[3] : 0.0F});
      }
   }

   /** Like take, but leaves the marks in place for a second reader. */
   public static float[][] peek(Matrix4f drawWith) {
      java.util.ArrayList<float[]> keep = new java.util.ArrayList<>(MARKED);
      float[][] out = take(drawWith);
      MARKED.addAll(keep);
      return out;
   }

   /** The marked lights, brought into the space of the matrix the glow will be drawn with. */
   public static float[][] take(Matrix4f drawWith) {
      if (MARKED.isEmpty()) {
         return null;
      }
      Matrix4f inv = new Matrix4f(drawWith).invert();
      float[][] out = new float[MARKED.size()][];
      for (int i = 0; i < out.length; i++) {
         float[] p = MARKED.get(i);
         org.joml.Vector3f v = inv.transformPosition(p[0], p[1], p[2], new org.joml.Vector3f());
         out[i] = new float[]{v.x, v.y, v.z, p[3]};
      }
      MARKED.clear();
      return out;
   }

   public static void draw(VertexConsumer g, Matrix4f m, Vec3 cam, float[][] lights, float t, long seed) {
      if (lights == null) {
         return;
      }
      float off = Fx.hash(seed, 3) * 30.0F;
      float ph = ((t + off) % 30.0F) / 30.0F;
      // red: a soft pulse, on for about a third of the cycle
      float red = ph < 0.35F ? Mth.sin((float)Math.PI * ph / 0.35F) : 0.0F;
      float sp = ((t + off * 1.3F) % 40.0F);
      float white = sp < 1.5F ? 1.0F : (sp < 4.0F ? 1.0F - (sp - 1.5F) / 2.5F : 0.0F);
      if (com.riftwalk.machine.PlainExterior.on()) {
         return;       // 0.3.7.9: a machine set plain shows no obstruction lights
      }
      int slot = 300;
      for (float[] l : lights) {
         Vec3 p = new Vec3(l[0], l[1], l[2]);
         float d = (float)cam.distanceTo(p);
         float grow = 1.0F + Math.max(0.0F, d - 24.0F) / 60.0F;
         if (l[3] > 1.5F) {
            continue;   // kind 2: a charge point for StartupFx, not an obstruction light
         }
         // 0.3.7.9: a halo is no wider than the room the lamp has (a wall built beside it stops the glow there)
         float room = Math.max(0.3F, LightClip.room(p, 3.0F, slot++));
         if (l[3] < 0.5F) {
            if (red > 0.01F) {
               Fx.flare(g, m, cam, p, Math.min(1.8F * grow, room), RED, 0.35F * red);
               Fx.flare(g, m, cam, p, Math.min(0.4F * grow, room), RED_HOT, red);
            }
         } else if (white > 0.01F) {
            Fx.flare(g, m, cam, p, Math.min(3.0F * grow, room), WHITE, 0.3F * white);
            Fx.flare(g, m, cam, p, Math.min(0.55F * grow, room), WHITE, white);
         }
      }
   }
}
