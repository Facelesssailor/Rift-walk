package com.riftwalk.compat.controlling.parts;

import dev.controlextras.part.KeypadElement;
import dev.mccastle91.createcontrolling.api.ConsoleApi;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;

/**
 * 3.1 (owner: a keypad as the code lock on the dangerous actions; "code is set first time you type on that machine,
 * then if it stops being a multiblock again you have to retype code because it resets"): Create: Control Extras'
 * keypad, smaller (4 x 6, to fit the machines' consoles) and starting with no code. The first code typed and entered
 * (#) on it becomes its code and opens it; after that only that code opens it. Open, it sends the machine's CARD
 * channel for a few seconds, which lets one dangerous action through (Rift Walk's second safety). The code lives in
 * the console: a machine taken apart takes its consoles with it, so its next consoles start with no code again.
 * Only loaded where Create: Control Extras is installed.
 */
public class RiftKeypad extends KeypadElement {
   public static PanelElementType<RiftKeypad> TYPE;
   private String entering = "";

   public RiftKeypad(PanelElementType<? extends RiftKeypad> type) {
      super(type);
      this.setTextOption("code", "");
   }

   public static void register() {
      if (TYPE == null) {
         TYPE = ConsoleApi.registerComponent("riftwalk:keypad", RiftKeypad::new, 4.0F, 6.0F, 0.75F);
         ConsoleApi.setCost(TYPE, "create:brass_sheet", 1, "minecraft:stone_button", 1);
      }
   }

   @Override
   public boolean press(char key) {
      if (key >= '0' && key <= '9') {
         if (this.entering.length() < 8) {
            this.entering = this.entering + key;
         }
      } else if (key == '*') {
         this.entering = "";
      } else if (key == '#') {
         // no code yet: what was typed becomes the code (then the ordinary check below opens it)
         if (this.code().isEmpty() && !this.entering.isEmpty()) {
            String set = this.entering;
            this.setTextOption("code", set);
            for (char c : set.toCharArray()) {
               super.press(c);
            }
         }
         this.entering = "";
      }
      return super.press(key);
   }
}
