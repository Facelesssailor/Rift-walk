package com.riftwalk.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.riftwalk.RiftWalkMod;
import java.io.BufferedReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MachineModel {
   public static final ResourceLocation GENERATOR = RiftWalkMod.id("machine/rift_generator.json");
   public static final float TILE = 0.25F;
   public static final float TILE_V = 0.125F;
   public static final float INSET = 0.002F;
   private static final float[][] FACES = new float[][]{
      {0.0F, 1.0F, 0.0F, -0.5F, 0.5F, -0.5F, -0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, 0.5F, -0.5F},
      {0.0F, -1.0F, 0.0F, -0.5F, -0.5F, 0.5F, -0.5F, -0.5F, -0.5F, 0.5F, -0.5F, -0.5F, 0.5F, -0.5F, 0.5F},
      {0.0F, 0.0F, -1.0F, 0.5F, 0.5F, -0.5F, 0.5F, -0.5F, -0.5F, -0.5F, -0.5F, -0.5F, -0.5F, 0.5F, -0.5F},
      {0.0F, 0.0F, 1.0F, -0.5F, 0.5F, 0.5F, -0.5F, -0.5F, 0.5F, 0.5F, -0.5F, 0.5F, 0.5F, 0.5F, 0.5F},
      {-1.0F, 0.0F, 0.0F, -0.5F, 0.5F, -0.5F, -0.5F, -0.5F, -0.5F, -0.5F, -0.5F, 0.5F, -0.5F, 0.5F, 0.5F},
      {1.0F, 0.0F, 0.0F, 0.5F, 0.5F, 0.5F, 0.5F, -0.5F, 0.5F, 0.5F, -0.5F, -0.5F, 0.5F, 0.5F, -0.5F}
   };
   public final List<float[]> wrecks = new ArrayList();
   public final MachineModel.Node root;
   public final int glowFrom;
   public final float headY;
   public float[] head = new float[]{0.0F, 5.6F, 0.0F};
   public float[] rift = new float[]{0.0F, 8.02F, -7.0F};
   public float surgeTop = 7.2F;
   public float[][] arcs = new float[0][];
   public float[][] ladders = new float[0][];
   public float[] collars = new float[0];
   public float[] run = new float[]{5.5F, 2.75F, -2.95F};
   public float[] chamber;
   public float lens = 1.42F;
   public float[] guides = new float[0];
   public float[][] beacons = new float[0][];
   public float[][] floods = new float[0][];
   private static MachineModel cached;
   private static boolean failed;
   public static final ResourceManagerReloadListener RELOADER = var0 -> {
      cached = null;
      failed = false;
      MachineModel.AUX.clear();
      Clips.clear();
      BubbleLens.reset();
   };
   private static final Map<ResourceLocation, Optional<MachineModel.Aux>> AUX = new HashMap();

   static float[] buildMesh(float var0, float var1, float var2, int var3) {
      return buildMesh(var0, var1, var2, var3, 0);
   }

   static float[] buildMesh(float var0, float var1, float var2, int var3, int var4) {
      return buildMesh(var0, var1, var2, var3, var4, false);
   }

   static float[] buildMesh(float var0, float var1, float var2, int var3, int var4, boolean var5) {
      float[] var6 = new float[]{var0, var1, var2};
      float var7 = var3 % 4 * 0.25F;
      float var8 = var3 / 4 * 0.125F;
      ArrayList var9 = new ArrayList();

      for (int var10 = 0; var10 < FACES.length; var10++) {
         if ((var4 & 1 << var10) == 0) {
            float[] var11 = FACES[var10];
            float[] var12 = new float[]{var11[3], var11[4], var11[5]};
            float[] var13 = new float[]{var11[6] - var11[3], var11[7] - var11[4], var11[8] - var11[5]};
            float[] var14 = new float[]{var11[12] - var11[3], var11[13] - var11[4], var11[14] - var11[5]};
            float var15 = var6[axis(var14)];
            float var16 = var6[axis(var13)];
            float var17 = Math.min(var15, var16) < 0.5F ? 4.0F : 1.0F;
            int var18 = var5 ? 1 : Math.max(1, (int)Math.ceil(var15 / var17 - 0.001F));
            int var19 = var5 ? 1 : Math.max(1, (int)Math.ceil(var16 / var17 - 0.001F));
            float var20 = Math.min(1.0F, var15 / var18) * 0.25F - 0.004F;
            float var21 = Math.min(1.0F, var16 / var19) * 0.125F - 0.004F;
            float var22 = var7 + 0.002F;
            float var23 = var8 + 0.002F;

            for (int var24 = 0; var24 < var18; var24++) {
               for (int var25 = 0; var25 < var19; var25++) {
                  float var26 = (float)var24 / var18;
                  float var27 = (float)(var24 + 1) / var18;
                  float var28 = (float)var25 / var19;
                  float var29 = (float)(var25 + 1) / var19;
                  float[] var30 = new float[32];
                  float[][] var31 = new float[][]{
                     {var26, var28, 0.0F, 0.0F}, {var26, var29, 0.0F, 1.0F}, {var27, var29, 1.0F, 1.0F}, {var27, var28, 1.0F, 0.0F}
                  };

                  for (int var32 = 0; var32 < 4; var32++) {
                     int var33 = var32 * 8;

                     for (int var34 = 0; var34 < 3; var34++) {
                        var30[var33 + var34] = var12[var34] + var14[var34] * var31[var32][0] + var13[var34] * var31[var32][1];
                     }

                     var30[var33 + 3] = var22 + var20 * var31[var32][2];
                     var30[var33 + 4] = var23 + var21 * var31[var32][3];
                     var30[var33 + 5] = var11[0];
                     var30[var33 + 6] = var11[1];
                     var30[var33 + 7] = var11[2];
                  }

                  var9.add(var30);
               }
            }
         }
      }

      float[] var35 = new float[var9.size() * 32];

      for (int var36 = 0; var36 < var9.size(); var36++) {
         System.arraycopy(var9.get(var36), 0, var35, var36 * 32, 32);
      }

      return var35;
   }

   private static int axis(float[] var0) {
      return Math.abs(var0[0]) > 0.5F ? 0 : (Math.abs(var0[1]) > 0.5F ? 1 : 2);
   }

   public static float wreckFall(float[] var0) {
      return 6.0F + 5.0F * (float)Math.sqrt(Math.abs(var0[4]) + 0.3F);
   }

   public static float wreckAmount(float[] var0, float var1, float var2, float var3) {
      float var4 = var1 - var0[9];
      float var5;
      if (var4 <= 0.0F) {
         var5 = 0.0F;
      } else {
         float var6 = wreckFall(var0);
         if (var4 < var6) {
            float var7 = var4 / var6;
            var5 = var7 * var7;
         } else {
            float var9 = var4 - var6;
            var5 = 1.0F - 0.07F * Math.abs((float)Math.sin(var9 * 0.45F)) * (float)Math.exp(-var9 / 5.0F);
         }
      }

      float var8 = Math.min(1.0F, var0[9] / 24.0F) * 0.4F * var3;
      float var10 = Math.max(0.0F, Math.min(1.0F, (var2 - var8) / (0.6F * var3)));
      return Math.min(var5, var10 * var10 * (3.0F - 2.0F * var10));
   }

   private static void collectWrecks(MachineModel.Node var0, List<float[]> var1) {
      if (var0.wreck != null && !var1.contains(var0.wreck)) {
         var1.add(var0.wreck);
      }

      for (MachineModel.Node var3 : var0.children) {
         collectWrecks(var3, var1);
      }
   }

   private static boolean tiny(MachineModel.Box var0) {
      return Math.max(var0.w(), Math.max(var0.h(), var0.d())) < 0.09F;
   }

   private static int sizeClass(MachineModel.Box var0) {
      float var1 = Math.max(var0.w(), Math.max(var0.h(), var0.d()));
      return var1 < 0.09F ? 3 : (var1 < 0.3F ? 2 : (var1 < 1.0F ? 1 : 0));
   }

   private static void bake(MachineModel.Node var0) {
      ArrayList<MachineModel.Box> var1 = new ArrayList<>(var0.boxes);
      var1.sort((var0x, var1x) -> Integer.compare(sizeClass(var0x), sizeClass(var1x)));
      var0.boxes.clear();
      var0.boxes.addAll(var1);
      Object[] var2 = bakeMeshes(var0, false);
      Object[] var3 = bakeMeshes(var0, true);
      var0.baked = (float[])var2[0];
      var0.quadBox = (int[])var2[1];
      var0.detailFrom = (Integer)var2[2];
      var0.smallFrom = (Integer)var2[3];
      var0.coarse = (float[])var3[0];
      var0.coarseBox = (int[])var3[1];
      var0.coarseDetailFrom = (Integer)var3[2];
      var0.coarseSmallFrom = (Integer)var3[3];
      var0.coarseMediumFrom = (Integer)var3[4];

      for (MachineModel.Node var5 : var0.children) {
         bake(var5);
      }
   }

   private static Object[] bakeMeshes(MachineModel.Node var0, boolean var1) {
      int var2 = 0;

      for (MachineModel.Box var4 : var0.boxes) {
         var2 += (var1 ? var4.coarse() : var4.mesh()).length / 32;
      }

      float[] var14 = new float[var2 * 32];
      int[] var15 = new int[var2];
      int var5 = 0;
      Matrix4f var6 = new Matrix4f();
      Matrix3f var7 = new Matrix3f();
      Vector3f var8 = new Vector3f();

      for (int var9 = 0; var9 < var0.boxes.size(); var9++) {
         MachineModel.Box var10 = (MachineModel.Box)var0.boxes.get(var9);
         var7.rotationXYZ(var10.rx(), var10.ry(), var10.rz());
         var6.translation(var10.cx(), var10.cy(), var10.cz()).rotateXYZ(var10.rx(), var10.ry(), var10.rz()).scale(var10.w(), var10.h(), var10.d());
         float[] var11 = var1 ? var10.coarse() : var10.mesh();

         for (int var12 = 0; var12 < var11.length; var12 += 8) {
            int var13 = var5 * 32 + var12 % 32;
            var6.transformPosition(var8.set(var11[var12], var11[var12 + 1], var11[var12 + 2]));
            var14[var13] = var8.x;
            var14[var13 + 1] = var8.y;
            var14[var13 + 2] = var8.z;
            var14[var13 + 3] = var11[var12 + 3];
            var14[var13 + 4] = var11[var12 + 4];
            var7.transform(var8.set(var11[var12 + 5], var11[var12 + 6], var11[var12 + 7]));
            var14[var13 + 5] = var8.x;
            var14[var13 + 6] = var8.y;
            var14[var13 + 7] = var8.z;
            if (var12 % 32 == 24) {
               var15[var5++] = var9;
            }
         }
      }

      int var16 = var15.length;
      int var17 = var15.length;
      int var18 = var15.length;

      for (int var19 = var15.length - 1; var19 >= 0; var19--) {
         int var20 = sizeClass((MachineModel.Box)var0.boxes.get(var15[var19]));
         if (var20 >= 3) {
            var16 = var19;
         }

         if (var20 >= 2) {
            var17 = var19;
         }

         if (var20 >= 1) {
            var18 = var19;
         }
      }

      return new Object[]{var14, var15, var16, var17, var18};
   }

   private MachineModel(MachineModel.Node var1, int var2, float var3) {
      this.root = var1;
      this.glowFrom = var2;
      this.headY = var3;
   }

   private static float[] floats(JsonArray var0) {
      float[] var1 = new float[var0.size()];

      for (int var2 = 0; var2 < var1.length; var2++) {
         var1[var2] = var0.get(var2).getAsFloat();
      }

      return var1;
   }

   public static MachineModel get() {
      if (cached == null && !failed) {
         try {
            cached = load(Minecraft.getInstance().getResourceManager());
         } catch (Exception var1) {
            failed = true;
            RiftWalkMod.LOGGER.error("Rift Walk: couldn't load the field generator model", var1);
         }
      }

      return cached;
   }

   @Nullable
   public static MachineModel.Aux aux(ResourceLocation var0) {
      return (MachineModel.Aux)((Optional)AUX.computeIfAbsent(
            var0,
            var0x -> {
               try {
                  BufferedReader var1 = Minecraft.getInstance().getResourceManager().openAsReader(var0x);

                  Optional var10;
                  try {
                     JsonObject var2 = JsonParser.parseReader(var1).getAsJsonObject();
                     MachineModel.Node var3 = node(var2.getAsJsonObject("root"));
                     bake(var3);
                     JsonArray var4 = var2.getAsJsonArray("tips");
                     float[][] var5 = new float[var4.size()][];

                     for (int var6 = 0; var6 < var5.length; var6++) {
                        var5[var6] = floats(var4.get(var6).getAsJsonArray());
                     }

                     var10 = Optional.of(
                        new MachineModel.Aux(
                           var3,
                           var2.get("glow_from").getAsInt(),
                           floats(var2.getAsJsonArray("core")),
                           floats(var2.getAsJsonArray("lens")),
                           var5,
                           var2.has("ring") ? var2.get("ring").getAsFloat() : 1.6F
                        )
                     );
                  } catch (Throwable var8) {
                     if (var1 != null) {
                        try {
                           var1.close();
                        } catch (Throwable var7) {
                           var8.addSuppressed(var7);
                        }
                     }

                     throw var8;
                  }

                  if (var1 != null) {
                     var1.close();
                  }

                  return var10;
               } catch (Exception var9) {
                  RiftWalkMod.LOGGER.error("Rift Walk: couldn't load the machine model {}", var0x, var9);
                  return Optional.empty();
               }
            }
         ))
         .orElse(null);
   }

   private static MachineModel load(ResourceManager var0) throws Exception {
      BufferedReader var1 = var0.openAsReader(GENERATOR);

      MachineModel var12;
      try {
         JsonObject var2 = JsonParser.parseReader(var1).getAsJsonObject();
         MachineModel.Node var3 = node(var2.getAsJsonObject("root"));
         bake(var3);
         MachineModel var4 = new MachineModel(var3, var2.get("glow_from").getAsInt(), var2.get("head_y").getAsFloat());
         collectWrecks(var3, var4.wrecks);
         if (var2.has("head")) {
            var4.head = floats(var2.getAsJsonArray("head"));
         } else {
            var4.head = new float[]{0.0F, var4.headY, 0.0F};
         }

         if (var2.has("rift")) {
            var4.rift = floats(var2.getAsJsonArray("rift"));
         }

         if (var2.has("surge_top")) {
            var4.surgeTop = var2.get("surge_top").getAsFloat();
         }

         if (var2.has("ladders")) {
            JsonArray var5 = var2.getAsJsonArray("ladders");
            var4.ladders = new float[var5.size()][];

            for (int var6 = 0; var6 < var5.size(); var6++) {
               var4.ladders[var6] = floats(var5.get(var6).getAsJsonArray());
            }
         }

         if (var2.has("collars")) {
            var4.collars = floats(var2.getAsJsonArray("collars"));
         }

         if (var2.has("run")) {
            var4.run = floats(var2.getAsJsonArray("run"));
         }

         if (var2.has("chamber")) {
            var4.chamber = floats(var2.getAsJsonArray("chamber"));
         }

         if (var2.has("lens")) {
            var4.lens = var2.get("lens").getAsFloat();
         }

         if (var2.has("guides")) {
            var4.guides = floats(var2.getAsJsonArray("guides"));
         }

         if (var2.has("floods")) {
            JsonArray var9 = var2.getAsJsonArray("floods");
            var4.floods = new float[var9.size()][];

            for (int var13 = 0; var13 < var9.size(); var13++) {
               var4.floods[var13] = floats(var9.get(var13).getAsJsonArray());
            }
         }

         if (var2.has("beacons")) {
            JsonArray var10 = var2.getAsJsonArray("beacons");
            var4.beacons = new float[var10.size()][];

            for (int var14 = 0; var14 < var10.size(); var14++) {
               var4.beacons[var14] = floats(var10.get(var14).getAsJsonArray());
            }
         }

         if (var2.has("arcs")) {
            JsonArray var11 = var2.getAsJsonArray("arcs");
            var4.arcs = new float[var11.size()][];

            for (int var15 = 0; var15 < var11.size(); var15++) {
               var4.arcs[var15] = floats(var11.get(var15).getAsJsonArray());
            }
         }

         var12 = var4;
      } catch (Throwable var8) {
         if (var1 != null) {
            try {
               var1.close();
            } catch (Throwable var7) {
               var8.addSuppressed(var7);
            }
         }

         throw var8;
      }

      if (var1 != null) {
         var1.close();
      }

      return var12;
   }

   private static MachineModel.Node node(JsonObject var0) {
      MachineModel.Node var1 = new MachineModel.Node();
      JsonArray var2 = var0.getAsJsonArray("pos");
      JsonArray var3 = var0.getAsJsonArray("rot");
      var1.px = var2.get(0).getAsFloat();
      var1.py = var2.get(1).getAsFloat();
      var1.pz = var2.get(2).getAsFloat();
      var1.rx = var3.get(0).getAsFloat();
      var1.ry = var3.get(1).getAsFloat();
      var1.rz = var3.get(2).getAsFloat();
      if (var0.has("name")) {
         var1.name = var0.get("name").getAsString();
      }
      if (var0.has("anim")) {
         String var4 = var0.get("anim").getAsString();
         if (var4.equals("aim_yaw")) {
            var1.anim = MachineModel.Anim.AIM_YAW;
         } else if (var4.equals("aim_pitch")) {
            var1.anim = MachineModel.Anim.AIM_PITCH;
         } else if (var4.startsWith("petal")) {
            var1.anim = MachineModel.Anim.PETAL;
            String[] var5 = var4.split(":");
            var1.lift = var5.length > 1 ? Float.parseFloat(var5[1]) : 0.0F;
         } else if (var4.startsWith("spin")) {
            String[] var14 = var4.split(":");
            var1.anim = MachineModel.Anim.SPIN;
            var1.spinSpeed = Float.parseFloat(var14[1]);
            if (var14.length > 2) {
               var1.spinAxis = var14[2].equals("x") ? 0 : (var14[2].equals("y") ? 1 : 2);
            }

            if (var14.length > 3) {
               var1.stage = Integer.parseInt(var14[3]);
            }
         } else if (var4.startsWith("breaker")) {
            var1.anim = MachineModel.Anim.BREAKER;
            var1.lift = Float.parseFloat(var4.split(":")[1]);
         } else if (var4.startsWith("emerge")) {
            var1.anim = MachineModel.Anim.EMERGE;
            var1.lift = Float.parseFloat(var4.split(":")[1]);
         } else if (var4.startsWith("strain")) {
            var1.anim = MachineModel.Anim.STRAIN;
            var1.lift = Float.parseFloat(var4.split(":")[1]);
         } else if (var4.startsWith("gauge")) {
            var1.anim = MachineModel.Anim.GAUGE;
            var1.lift = Float.parseFloat(var4.split(":")[1]);
         } else if (!var4.startsWith("burst") && !var4.startsWith("lever") && !var4.startsWith("press")) {
            if (!var4.startsWith("hatch") && !var4.startsWith("override") && !var4.startsWith("slide")) {
               if (var4.startsWith("recoil")) {
                  var1.anim = MachineModel.Anim.RECOIL;
                  var1.lift = Float.parseFloat(var4.split(":")[1]);
               } else if (var4.startsWith("extend")) {
                  var1.anim = MachineModel.Anim.EXTEND;
                  var1.lift = Float.parseFloat(var4.split(":")[1]);
               } else if (var4.startsWith("lift") || var4.startsWith("rise")) {
                  var1.anim = var4.startsWith("lift") ? MachineModel.Anim.LIFT : MachineModel.Anim.RISE;
                  var1.lift = Float.parseFloat(var4.split(":")[1]);
               }
            } else {
               var1.anim = var4.startsWith("hatch")
                  ? MachineModel.Anim.HATCH
                  : (var4.startsWith("override") ? MachineModel.Anim.OVERRIDE : MachineModel.Anim.SLIDE);
               var1.lift = Float.parseFloat(var4.split(":")[1]);
            }
         } else {
            var1.anim = var4.startsWith("burst") ? MachineModel.Anim.BURST : (var4.startsWith("lever") ? MachineModel.Anim.LEVER : MachineModel.Anim.PRESS);
            var1.lift = Float.parseFloat(var4.split(":")[1]);
         }
      }

      if (var0.has("order")) {
         var1.order = var0.get("order").getAsFloat();
      }

      if (var0.has("wreck")) {
         var1.wreck = floats(var0.getAsJsonArray("wreck"));
      }

      var1.wreckOnly = var0.has("show") && var0.get("show").getAsString().equals("wreck");
      if (var0.has("lights")) {
         JsonArray la = var0.getAsJsonArray("lights");
         var1.lights = new float[la.size()][];
         for (int li = 0; li < la.size(); li++) {
            var1.lights[li] = floats(la.get(li).getAsJsonArray());
         }
      }

      for (String var7 : new String[]{"show", "hide"}) {
         if (var0.has(var7) && var0.get(var7).getAsString().startsWith("addon:")) {
            var1.addonKey = var0.get(var7).getAsString().substring(6);
            var1.addonShow = var7.equals("show");
         }
      }

      for (JsonElement var16 : var0.getAsJsonArray("boxes")) {
         JsonArray var18 = var16.getAsJsonArray();
         float var19 = var18.get(3).getAsFloat();
         float var8 = var18.get(4).getAsFloat();
         float var9 = var18.get(5).getAsFloat();
         int var10 = var18.get(9).getAsInt();
         var1.boxes
            .add(
               new MachineModel.Box(
                  var18.get(0).getAsFloat(),
                  var18.get(1).getAsFloat(),
                  var18.get(2).getAsFloat(),
                  var19,
                  var8,
                  var9,
                  var18.get(6).getAsFloat(),
                  var18.get(7).getAsFloat(),
                  var18.get(8).getAsFloat(),
                  var10,
                  var18.size() > 10 ? var18.get(10).getAsFloat() : var18.get(1).getAsFloat(),
                  buildMesh(var19, var8, var9, var10, var18.size() > 11 ? var18.get(11).getAsInt() : 0),
                  buildMesh(var19, var8, var9, var10, var18.size() > 11 ? var18.get(11).getAsInt() : 0, true)
               )
            );
      }

      for (JsonElement var17 : var0.getAsJsonArray("children")) {
         var1.children.add(node(var17.getAsJsonObject()));
      }

      return var1;
   }

   public enum Anim {
      NONE,
      AIM_YAW,
      AIM_PITCH,
      SPIN,
      PETAL,
      LIFT,
      RISE,
      GAUGE,
      EXTEND,
      RECOIL,
      BURST,
      LEVER,
      PRESS,
      HATCH,
      OVERRIDE,
      SLIDE,
      STRAIN,
      EMERGE,
      BREAKER;
   }

   public record Aux(MachineModel.Node root, int glowFrom, float[] core, float[] lens, float[][] tips, float ring) {
   }

   public record Box(float cx, float cy, float cz, float w, float h, float d, float rx, float ry, float rz, int mat, float wy, float[] mesh, float[] coarse) {
   }

   public static final class Node {
      public float px;
      public float py;
      public float pz;
      public float rx;
      public float ry;
      public float rz;
      public MachineModel.Anim anim = MachineModel.Anim.NONE;
      public String name;
      public float spinSpeed;
      public int spinAxis = 2;
      public float lift;
      public final List<MachineModel.Box> boxes = new ArrayList();
      public final List<MachineModel.Node> children = new ArrayList();
      public float[] wreck;
      /** 2.110.1: obstruction lights mounted on this node, [x, y, z, kind] in its local space. */
      public float[][] lights;
      public int stage = -1;
      public float order = -1.0F;
      public boolean wreckOnly;
      public String addonKey;
      public boolean addonShow;
      public float[] baked = new float[0];
      public float[] coarse = new float[0];
      public int[] coarseBox = new int[0];
      public int coarseDetailFrom;
      public int coarseSmallFrom;
      public int coarseMediumFrom;
      public int[] quadBox = new int[0];
      public int detailFrom;
      public int smallFrom;

      public boolean shownWith(Set<String> var1) {
         return this.addonKey == null || var1.contains(this.addonKey) == this.addonShow;
      }
   }
}
