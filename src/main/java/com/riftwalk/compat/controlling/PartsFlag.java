package com.riftwalk.compat.controlling;

import net.neoforged.fml.ModList;

/** 2.169: whether consoles may carry Rift Walk's own parts (no add-on: the desk draws them; with it: once they are added). */
public final class PartsFlag {
   public static volatile boolean registered;
   /** 3.1: Rift Walk's keypad (Create: Control Extras' keypad, starting with no code) has been added. */
   public static volatile boolean keypad;

   private PartsFlag() {
   }

   public static boolean ownParts() {
      return !ModList.get().isLoaded("create_controlling") || registered;
   }
}
