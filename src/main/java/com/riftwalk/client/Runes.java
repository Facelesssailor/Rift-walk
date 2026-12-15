package com.riftwalk.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Elder Futhark as line strokes, for the machines' inscription circles (2.100). Each rune is a set of
 * polylines in a box 0..0.6 wide and 0 (top) .. 1 (bottom) tall. Inscriptions are Old Norse written letter by
 * letter in these runes; the same letterforms are used by the browser labs.
 */
public final class Runes {
   /** Machine inscriptions. */
   public static final String LANCE = "spjot i gegnum heiminn : brenn til osku :";      // spear through the world, burn to ash
   public static final String SPIRE = "opna himininn : lat stjornu falla :";             // open the sky, let the star fall
   public static final String PROJECTOR = "ganga milli heima : opna dyrrnar :";          // walk between worlds, open the doors
   public static final String LOOM = "vefa timann : halda stundina :";                  // weave the time, hold the hour
   public static final String DESTABILIZER = "heimr brestr : brjot veggina :";           // the world cracks, break the walls

   public static final Map<String, float[][][]> GLYPHS = new HashMap<>();

   static {
      put("f", new float[][]{{0, 0, 0, 1}, {0, 0.5F, 0.55F, 0.22F}, {0, 0.25F, 0.55F, 0}});
      put("u", new float[][]{{0, 1, 0, 0, 0.55F, 0.35F, 0.55F, 1}});
      put("th", new float[][]{{0, 0, 0, 1}, {0, 0.25F, 0.45F, 0.5F, 0, 0.75F}});
      put("a", new float[][]{{0, 0, 0, 1}, {0, 0, 0.5F, 0.25F}, {0, 0.3F, 0.5F, 0.55F}});
      put("r", new float[][]{{0, 1, 0, 0, 0.5F, 0.25F, 0, 0.5F, 0.5F, 1}});
      put("k", new float[][]{{0.45F, 0.1F, 0, 0.35F, 0.45F, 0.6F}});
      put("g", new float[][]{{0, 0, 0.6F, 1}, {0.6F, 0, 0, 1}});
      put("w", new float[][]{{0, 1, 0, 0, 0.45F, 0.22F, 0, 0.44F}});
      put("h", new float[][]{{0, 0, 0, 1}, {0.55F, 0, 0.55F, 1}, {0, 0.3F, 0.55F, 0.6F}});
      put("n", new float[][]{{0.3F, 0, 0.3F, 1}, {0, 0.35F, 0.6F, 0.6F}});
      put("i", new float[][]{{0.1F, 0, 0.1F, 1}});
      put("j", new float[][]{{0.3F, 0, 0, 0.25F, 0.3F, 0.5F}, {0.3F, 0.5F, 0.6F, 0.75F, 0.3F, 1}});
      put("p", new float[][]{{0, 0, 0, 1}, {0, 0, 0.45F, 0.25F, 0.45F, 0.02F}, {0, 1, 0.45F, 0.75F, 0.45F, 0.98F}});
      put("ei", new float[][]{{0.25F, 0, 0.25F, 1}, {0.25F, 0, 0.55F, 0.25F}, {0.25F, 1, -0.05F, 0.75F}});
      put("z", new float[][]{{0.3F, 0, 0.3F, 1}, {0.3F, 0.55F, 0, 0.15F}, {0.3F, 0.55F, 0.6F, 0.15F}});
      put("s", new float[][]{{0.45F, 0, 0.05F, 0.45F, 0.5F, 0.55F, 0.1F, 1}});
      put("t", new float[][]{{0.3F, 0, 0.3F, 1}, {0, 0.3F, 0.3F, 0, 0.6F, 0.3F}});
      put("b", new float[][]{{0, 0, 0, 1}, {0, 0, 0.45F, 0.25F, 0, 0.5F, 0.45F, 0.75F, 0, 1}});
      put("e", new float[][]{{0, 0, 0, 1}, {0.6F, 0, 0.6F, 1}, {0, 0, 0.3F, 0.3F, 0.6F, 0}});
      put("m", new float[][]{{0, 0, 0, 1}, {0.6F, 0, 0.6F, 1}, {0, 0, 0.6F, 0.45F}, {0.6F, 0, 0, 0.45F}});
      put("l", new float[][]{{0, 0, 0, 1}, {0, 0, 0.45F, 0.3F}});
      put("ng", new float[][]{{0.3F, 0.2F, 0.6F, 0.5F, 0.3F, 0.8F, 0, 0.5F, 0.3F, 0.2F}});
      put("o", new float[][]{{0, 0.33F, 0.3F, 0, 0.6F, 0.33F}, {0, 0.33F, 0.6F, 1}, {0.6F, 0.33F, 0, 1}});
      put("d", new float[][]{{0, 0, 0, 1}, {0.6F, 0, 0.6F, 1}, {0, 0, 0.6F, 1}, {0.6F, 0, 0, 1}});
   }

   private Runes() {
   }

   private static void put(String k, float[][] lines) {
      float[][][] out = new float[lines.length][][];
      for (int i = 0; i < lines.length; i++) {
         float[] l = lines[i];
         out[i] = new float[l.length / 2][];
         for (int j = 0; j < l.length / 2; j++) {
            out[i][j] = new float[]{l[j * 2], l[j * 2 + 1]};
         }
      }
      GLYPHS.put(k, out);
   }

   /** Latin letters to rune keys, with "th" and "ng" as single runes; spaces become word dots, ':' a double dot. */
   public static List<String> keys(String text) {
      List<String> out = new ArrayList<>();
      String s = text.toLowerCase();
      for (int i = 0; i < s.length(); i++) {
         if (i + 1 < s.length()) {
            String two = s.substring(i, i + 2);
            if (two.equals("th") || two.equals("ng")) {
               out.add(two);
               i++;
               continue;
            }
         }
         char c = s.charAt(i);
         String k = switch (c) {
            case 'c', 'q', 'x' -> "k";
            case 'v' -> "w";
            case 'y' -> "u";
            case ' ' -> ".";
            case ':' -> ":";
            default -> String.valueOf(c);
         };
         if (GLYPHS.containsKey(k) || k.equals(".") || k.equals(":")) {
            out.add(k);
         }
      }
      return out;
   }

   /** Width a rune takes along the band, in rune heights. */
   public static float advance(String k) {
      return (k.equals("i") ? 0.35F : (k.equals(".") || k.equals(":") ? 0.45F : 0.75F)) + 0.25F;
   }
}
