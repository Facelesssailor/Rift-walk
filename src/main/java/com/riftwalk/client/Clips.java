package com.riftwalk.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * 2.109: machine animation authored in Blender (tools/clip_author.py). A model's "clips" hold, per named section,
 * six baked channels per frame (dx dy dz drx dry drz, applied after the node's own transform in its local space) and
 * plain named curves. A renderer picks a clip and a frame (fractional frames blend) with {@link #begin}, draws its
 * node tree calling {@link #apply} for each node, then calls {@link #end}. Effects code reads curves with
 * {@link #curve}. Loaded lazily per model and dropped on resource reload with the rest of the model cache.
 */
public final class Clips {
   public record Clip(int frames, String drive, Map<String, float[]> tracks, Map<String, float[]> curves) {
   }

   private static final Map<ResourceLocation, Map<String, Clip>> CACHE = new HashMap<>();
   private static final Map<ResourceLocation, float[][]> LIGHTS = new HashMap<>();
   private static Clip active;
   private static float frame;

   private Clips() {
   }

   public static void clear() {
      CACHE.clear();
      LIGHTS.clear();
   }

   /** A model's "tower_lights" ([x, y, z, kind] in model space), or null. */
   public static float[][] lights(ResourceLocation model) {
      if (!LIGHTS.containsKey(model)) {
         CACHE.computeIfAbsent(model, Clips::load);
      }
      return LIGHTS.get(model);
   }

   public static Clip get(ResourceLocation model, String name) {
      Map<String, Clip> m = CACHE.computeIfAbsent(model, Clips::load);
      return m.get(name);
   }

   private static Map<String, Clip> load(ResourceLocation model) {
      Map<String, Clip> out = new HashMap<>();
      try (Reader r = Minecraft.getInstance().getResourceManager().openAsReader(model)) {
         JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
         if (o.has("tower_lights")) {
            JsonArray a = o.getAsJsonArray("tower_lights");
            float[][] l = new float[a.size()][];
            for (int i = 0; i < l.length; i++) {
               l[i] = floats(a.get(i).getAsJsonArray());
            }
            LIGHTS.put(model, l);
         } else {
            LIGHTS.put(model, null);
         }
         if (o.has("clips")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("clips").entrySet()) {
               JsonObject c = e.getValue().getAsJsonObject();
               Map<String, float[]> tracks = new HashMap<>(), curves = new HashMap<>();
               for (Map.Entry<String, JsonElement> t : c.getAsJsonObject("tracks").entrySet()) {
                  tracks.put(t.getKey(), floats(t.getValue().getAsJsonArray()));
               }
               if (c.has("curves")) {
                  for (Map.Entry<String, JsonElement> t : c.getAsJsonObject("curves").entrySet()) {
                     curves.put(t.getKey(), floats(t.getValue().getAsJsonArray()));
                  }
               }
               out.put(e.getKey(), new Clip(c.get("frames").getAsInt(), c.has("drive") ? c.get("drive").getAsString() : "time", tracks, curves));
            }
         }
      } catch (Throwable t) {
         com.riftwalk.RiftWalkMod.LOGGER.warn("Rift Walk: couldn't read the animation clips in {} ({})", model, t.toString());
      }
      return out;
   }

   private static float[] floats(JsonArray a) {
      float[] f = new float[a.size()];
      for (int i = 0; i < f.length; i++) {
         f[i] = a.get(i).getAsFloat();
      }
      return f;
   }

   // 2.114: clips layer. begin() starts a pose with one clip; add() puts more on top, each with a weight. A node's
   // offsets from every layer are summed.
   // 2.161: ten layers (was six): the Rift Gate holds seven at once in its wreck (power, link, open, clear, vent, safety, break)
   private static final Clip[] L_CLIP = new Clip[10];
   private static final float[] L_FRAME = new float[10];
   private static final float[] L_WEIGHT = new float[10];
   private static int layers;

   /** Play this clip at this (fractional) frame for the nodes drawn until {@link #end}. */
   public static void begin(Clip clip, float atFrame) {
      layers = 0;
      add(clip, atFrame, 1.0F);
   }

   /** Layer another clip on the current pose. loop: wrap the frame instead of clamping it. */
   public static void add(Clip clip, float atFrame, float weight) {
      if (clip == null || weight <= 0.0F || layers >= L_CLIP.length) {
         return;
      }
      L_CLIP[layers] = clip;
      L_FRAME[layers] = Mth.clamp(atFrame, 0.0F, clip.frames() - 1);
      L_WEIGHT[layers] = weight;
      layers++;
   }

   /** A looping layer: the frame wraps round the clip's length (author the last frame equal to the first). */
   public static void loop(Clip clip, float atFrame, float weight) {
      if (clip != null) {
         add(clip, atFrame % (clip.frames() - 1), weight);
      }
   }

   public static void end() {
      layers = 0;
   }

   /** Apply the active layers' summed pose for this node. */
   public static void apply(String node, PoseStack ps) {
      if (layers == 0 || node == null) {
         return;
      }
      float dx = 0.0F, dy = 0.0F, dz = 0.0F, rx = 0.0F, ry = 0.0F, rz = 0.0F;
      for (int i = 0; i < layers; i++) {
         float[] t = L_CLIP[i].tracks().get(node);
         if (t == null) {
            continue;
         }
         float frame = L_FRAME[i], w = L_WEIGHT[i];
         int f0 = (int)frame, f1 = Math.min(L_CLIP[i].frames() - 1, f0 + 1);
         float k = frame - f0;
         dx += w * Mth.lerp(k, t[f0 * 6], t[f1 * 6]);
         dy += w * Mth.lerp(k, t[f0 * 6 + 1], t[f1 * 6 + 1]);
         dz += w * Mth.lerp(k, t[f0 * 6 + 2], t[f1 * 6 + 2]);
         rx += w * Mth.lerp(k, t[f0 * 6 + 3], t[f1 * 6 + 3]);
         ry += w * Mth.lerp(k, t[f0 * 6 + 4], t[f1 * 6 + 4]);
         rz += w * Mth.lerp(k, t[f0 * 6 + 5], t[f1 * 6 + 5]);
      }
      if (dx != 0.0F || dy != 0.0F || dz != 0.0F) {
         ps.translate(dx, dy, dz);
      }
      if (rx != 0.0F || ry != 0.0F || rz != 0.0F) {
         ps.mulPose(new Quaternionf().rotationXYZ(rx, ry, rz));
      }
   }

   /** A named curve of a clip at a (fractional) frame, or fallback if the clip or curve is missing. */
   public static float curve(Clip clip, String name, float atFrame, float fallback) {
      if (clip == null) {
         return fallback;
      }
      float[] c = clip.curves().get(name);
      if (c == null || c.length == 0) {
         return fallback;
      }
      float f = Mth.clamp(atFrame, 0.0F, c.length - 1);
      int f0 = (int)f, f1 = Math.min(c.length - 1, f0 + 1);
      return Mth.lerp(f - f0, c[f0], c[f1]);
   }
}
