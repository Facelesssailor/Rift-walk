package com.riftwalk.travel;

public enum RiftStyle {
   NORMAL(0, 36, 30, 26, 22, 0, 4.5, 2.8, 0.06, 0.15, 0.05, false),
   GRAND(50, 100, 50, 60, 40, 80, 14.0, 10.0, 0.06, 0.08, 0.025, true);

   public final int gatherTicks;
   public final int riseTicks;
   public final int pullMaxTicks;
   public final int transitTicks;
   public final int ejectHoldTicks;
   public final int aftermathTicks;
   public final double forward;
   public final double heightAboveFeet;
   public final double riseAccel;
   public final double pullBase;
   public final double pullAccel;
   public final boolean grand;

   RiftStyle(
      int nullxx,
      int nullxxx,
      int nullxxxx,
      int nullxxxxx,
      int nullxxxxxx,
      int nullxxxxxxx,
      double nullxxxxxxxx,
      double nullxxxxxxxxx,
      double nullxxxxxxxxxx,
      double nullxxxxxxxxxxx,
      double nullxxxxxxxxxxxx,
      boolean nullxxxxxxxxxxxxx
   ) {
      this.gatherTicks = nullxx;
      this.riseTicks = nullxxx;
      this.pullMaxTicks = nullxxxx;
      this.transitTicks = nullxxxxx;
      this.ejectHoldTicks = nullxxxxxx;
      this.aftermathTicks = nullxxxxxxx;
      this.forward = nullxxxxxxxx;
      this.heightAboveFeet = nullxxxxxxxxx;
      this.riseAccel = nullxxxxxxxxxx;
      this.pullBase = nullxxxxxxxxxxx;
      this.pullAccel = nullxxxxxxxxxxxx;
      this.grand = nullxxxxxxxxxxxxx;
   }
}
