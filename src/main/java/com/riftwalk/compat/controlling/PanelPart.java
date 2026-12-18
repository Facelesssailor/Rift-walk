package com.riftwalk.compat.controlling;

import net.minecraft.nbt.CompoundTag;

/**
 * 2.148: one part of a console design in a neutral form: what it is, where it sits on the 16 x 16 face, which of the
 * machine's channels it works, and how it is labelled. The Rift Control Desk's screen is drawn from these.
 */
public record PanelPart(String id, String type, float x, float y, String channel, String color, String text, int textColor, float width, int size, int lines, int line, boolean inverted) {
   public CompoundTag save() {
      CompoundTag t = new CompoundTag();
      t.putString("Id", this.id);
      t.putString("Type", this.type);
      t.putFloat("X", this.x);
      t.putFloat("Y", this.y);
      t.putString("Channel", this.channel);
      t.putString("Color", this.color);
      t.putString("Text", this.text);
      t.putInt("TextColor", this.textColor);
      t.putFloat("Width", this.width);
      t.putInt("Size", this.size);
      t.putInt("Lines", this.lines);
      t.putInt("Line", this.line);
      t.putBoolean("Inverted", this.inverted);
      return t;
   }

   public static PanelPart load(CompoundTag t) {
      return new PanelPart(t.getString("Id"), t.getString("Type"), t.getFloat("X"), t.getFloat("Y"), t.getString("Channel"), t.getString("Color"), t.getString("Text"),
         t.getInt("TextColor"), t.getFloat("Width"), t.getInt("Size"), t.getInt("Lines"), t.getInt("Line"), t.getBoolean("Inverted"));
   }

   /**
    * 2.167: the kind of part it is drawn and worked as on the Rift Control Desk: a latching button works like a switch,
    * a large button like a button, a lever or slider like a knob (0 to 15), a large lamp like a lamp.
    */
   public String kind() {
      return switch (this.type) {
         case "latching_button" -> "latching_button";
         case "large_button" -> "button";
         case "analog_lever", "slider_h", "slider_v" -> "knob";
         case "large_lamp" -> "lamp";
         // 2.169: Rift Walk's own parts, on the desk
         case "riftwalk:destination_wheel" -> "knob";
         case "riftwalk:strain_dial", "riftwalk:rift_scope" -> "needle_meter";
         case "riftwalk:arming_key", "riftwalk:breaker_handle" -> "toggle_switch";
         case "riftwalk:mushroom_stop" -> "latching_button";
         case "riftwalk:knife_switch", "knife_switch", "key_switch", "rocker_switch", "pull_handle", "selector_switch" -> "toggle_switch";
         case "emergency_stop", "large_latching_button" -> "latching_button";
         case "handwheel", "rotary_selector", "thumbwheel", "t_lever", "bar_lever", "t_slider", "bar_slider" -> "knob";
         case "beacon", "create_control_extras:annunciator" -> "lamp";
         // 3.1: Create Controlling's start-stop pair works like a switch; its segmented readouts show text like a strip
         case "start_stop" -> "toggle_switch";
         case "segment_readout", "segment_display" -> "nixie_strip";
         case "riftwalk:plunger" -> "button";
         case "riftwalk:selector", "riftwalk:telegraph" -> "knob";
         case "riftwalk:beacon" -> "lamp";
         case "riftwalk:drum_counter" -> "bar_meter";
         default -> this.type;
      };
   }

   public boolean isInput() {
      String k = this.kind();
      return k.equals("toggle_switch") || k.equals("covered_switch") || k.equals("latching_button") || k.equals("button") || k.equals("knob");
   }

   public boolean isSwitch() {
      String k = this.kind();
      return k.equals("toggle_switch") || k.equals("covered_switch") || k.equals("latching_button");
   }

   public boolean isButton() {
      return this.kind().equals("button");
   }

   /** Width and height on the face, in grid units (Create Controlling's own part sizes). */
   public float w() {
      return switch (this.type) {
         case "button", "latching_button", "analog_lever" -> 3.0F;
         case "large_button", "riftwalk:mushroom_stop" -> 5.0F;
         case "riftwalk:destination_wheel", "riftwalk:strain_dial", "riftwalk:rift_scope" -> 6.0F;
         case "riftwalk:arming_key", "riftwalk:breaker_handle", "riftwalk:knife_switch", "riftwalk:plunger" -> 3.0F;
         case "riftwalk:selector", "riftwalk:telegraph" -> 4.0F;
         case "riftwalk:beacon" -> 2.5F;
         case "riftwalk:drum_counter" -> 6.0F;
         case "handwheel" -> 5.0F;
         case "emergency_stop", "rotary_selector" -> 4.0F;
         case "beacon", "knife_switch" -> 3.0F;
         case "key_switch" -> 2.0F;
         case "toggle_switch", "covered_switch", "lamp", "bar_meter_v" -> 2.0F;
         case "knob", "large_lamp" -> 4.0F;
         case "needle_meter", "bar_meter", "nixie" -> 6.0F;
         case "slider_h" -> 8.0F;
         case "slider_v" -> 1.5F;
         case "nixie_strip" -> 0.5F + 2.5F * Math.max(2, this.size);
         case "segment_readout", "segment_display" -> 2.0F * Math.max(2, this.size) + 1.0F;
         case "start_stop", "pull_handle" -> 3.0F;
         case "t_lever" -> 4.0F;
         case "display_board" -> Math.max(12, this.size);
         default -> Math.max(1.0F, this.width);
      };
   }

   public float h() {
      return switch (this.type) {
         case "button", "latching_button", "toggle_switch", "covered_switch" -> 3.0F;
         case "knob", "nixie", "analog_lever", "large_lamp", "nixie_strip", "segment_readout", "segment_display", "t_lever" -> 4.0F;
         case "start_stop" -> 5.0F;
         case "pull_handle" -> 3.0F;
         case "large_button", "riftwalk:mushroom_stop", "riftwalk:breaker_handle", "riftwalk:strain_dial", "riftwalk:rift_scope" -> 5.0F;
         case "riftwalk:destination_wheel" -> 4.0F;
         case "riftwalk:arming_key", "riftwalk:plunger" -> 3.0F;
         case "riftwalk:knife_switch", "riftwalk:selector", "riftwalk:telegraph" -> 4.0F;
         case "riftwalk:beacon" -> 2.5F;
         case "riftwalk:drum_counter" -> 2.0F;
         case "handwheel" -> 5.0F;
         case "knife_switch" -> 6.0F;
         case "emergency_stop", "rotary_selector" -> 4.0F;
         case "beacon" -> 3.0F;
         case "key_switch" -> 2.0F;
         case "lamp", "bar_meter" -> 2.0F;
         case "needle_meter" -> 5.0F;
         case "bar_meter_v", "display_board" -> 6.0F;
         case "slider_h" -> 1.5F;
         case "slider_v" -> 8.0F;
         default -> 1.0F;
      };
   }
}
