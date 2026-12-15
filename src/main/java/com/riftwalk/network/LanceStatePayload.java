package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

public record LanceStatePayload(
   BlockPos pos,
   List<LanceStatePayload.Entry> players,
   UUID selected,
   int sweep,
   float sweepProgress,
   float[] circles,
   boolean locked,
   double lockX,
   double lockZ,
   int distance,
   String targetDim,
   double machineX,
   double machineZ,
   boolean armed,
   int cooldown,
   int energyK,
   int shotCostK,
   boolean linked,
   boolean hidden,
   String status,
   String statusArg,
   double anchorX,
   double anchorZ,
   int lockAge,
   float[] contacts,
   float[] local
) implements CustomPacketPayload {
   public static final Type<LanceStatePayload> TYPE = new Type(RiftWalkMod.id("lance_state"));
   public static final StreamCodec<FriendlyByteBuf, LanceStatePayload> STREAM_CODEC = StreamCodec.of(LanceStatePayload::write, LanceStatePayload::read);

   private static void write(FriendlyByteBuf var0, LanceStatePayload var1) {
      var0.writeBlockPos(var1.pos);
      var0.writeVarInt(var1.players.size());

      for (LanceStatePayload.Entry var3 : var1.players) {
         UUIDUtil.STREAM_CODEC.encode(var0, var3.id);
         var0.writeUtf(var3.name, 64);
         var0.writeUtf(var3.dim, 256);
         var0.writeBoolean(var3.ally);
         var0.writeUtf(var3.near, 64);
         var0.writeVarInt(var3.dist);
      }

      UUIDUtil.STREAM_CODEC.encode(var0, var1.selected);
      var0.writeVarInt(var1.sweep);
      var0.writeFloat(var1.sweepProgress);
      var0.writeVarInt(var1.circles.length);

      for (float var5 : var1.circles) {
         var0.writeFloat(var5);
      }

      var0.writeBoolean(var1.locked);
      var0.writeDouble(var1.lockX);
      var0.writeDouble(var1.lockZ);
      var0.writeVarInt(var1.distance);
      var0.writeUtf(var1.targetDim, 256);
      var0.writeDouble(var1.machineX);
      var0.writeDouble(var1.machineZ);
      var0.writeBoolean(var1.armed);
      var0.writeVarInt(var1.cooldown);
      var0.writeVarInt(var1.energyK);
      var0.writeVarInt(var1.shotCostK);
      var0.writeBoolean(var1.linked);
      var0.writeBoolean(var1.hidden);
      var0.writeUtf(var1.status, 256);
      var0.writeUtf(var1.statusArg, 256);
      var0.writeDouble(var1.anchorX);
      var0.writeDouble(var1.anchorZ);
      var0.writeVarInt(var1.lockAge);
      var0.writeVarInt(var1.contacts.length);

      for (float var14 : var1.contacts) {
         var0.writeFloat(var14);
      }

      var0.writeVarInt(var1.local.length);

      for (float var15 : var1.local) {
         var0.writeFloat(var15);
      }
   }

   private static LanceStatePayload read(FriendlyByteBuf var0) {
      BlockPos var1 = var0.readBlockPos();
      int var2 = var0.readVarInt();
      ArrayList var3 = new ArrayList(var2);

      for (int var4 = 0; var4 < var2; var4++) {
         var3.add(
            new LanceStatePayload.Entry(
               (UUID)UUIDUtil.STREAM_CODEC.decode(var0), var0.readUtf(64), var0.readUtf(256), var0.readBoolean(), var0.readUtf(64), var0.readVarInt()
            )
         );
      }

      UUID var38 = (UUID)UUIDUtil.STREAM_CODEC.decode(var0);
      int var5 = var0.readVarInt();
      float var6 = var0.readFloat();
      int var7 = var0.readVarInt();
      float[] var8 = new float[var7];

      for (int var9 = 0; var9 < var7; var9++) {
         var8[var9] = var0.readFloat();
      }

      boolean var39 = var0.readBoolean();
      double var10 = var0.readDouble();
      double var12 = var0.readDouble();
      int var14 = var0.readVarInt();
      String var15 = var0.readUtf(256);
      double var16 = var0.readDouble();
      double var18 = var0.readDouble();
      boolean var20 = var0.readBoolean();
      int var21 = var0.readVarInt();
      int var22 = var0.readVarInt();
      int var23 = var0.readVarInt();
      boolean var24 = var0.readBoolean();
      boolean var25 = var0.readBoolean();
      String var26 = var0.readUtf(256);
      String var27 = var0.readUtf(256);
      double var28 = var0.readDouble();
      double var30 = var0.readDouble();
      int var32 = var0.readVarInt();
      int var33 = var0.readVarInt();
      float[] var34 = new float[var33];

      for (int var35 = 0; var35 < var33; var35++) {
         var34[var35] = var0.readFloat();
      }

      int var40 = Math.min(var0.readVarInt(), 192);
      float[] var36 = new float[var40];

      for (int var37 = 0; var37 < var40; var37++) {
         var36[var37] = var0.readFloat();
      }

      return new LanceStatePayload(
         var1,
         var3,
         var38,
         var5,
         var6,
         var8,
         var39,
         var10,
         var12,
         var14,
         var15,
         var16,
         var18,
         var20,
         var21,
         var22,
         var23,
         var24,
         var25,
         var26,
         var27,
         var28,
         var30,
         var32,
         var34,
         var36
      );
   }

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public record Entry(UUID id, String name, String dim, boolean ally, String near, int dist) {
   }
}
