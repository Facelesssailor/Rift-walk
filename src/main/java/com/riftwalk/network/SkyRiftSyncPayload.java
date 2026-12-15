package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.machine.SkyRifts.Rift;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record SkyRiftSyncPayload(ResourceLocation dimension, List<Rift> rifts) implements CustomPacketPayload {
   public static final Type<SkyRiftSyncPayload> TYPE = new Type(RiftWalkMod.id("sky_rifts"));
   public static final StreamCodec<FriendlyByteBuf, SkyRiftSyncPayload> STREAM_CODEC = CustomPacketPayload.codec(
      SkyRiftSyncPayload::write, SkyRiftSyncPayload::read
   );

   private void write(FriendlyByteBuf var1) {
      var1.writeResourceLocation(this.dimension);
      var1.writeVarInt(this.rifts.size());

      for (Rift var3 : this.rifts) {
         var1.writeLong(var3.id());
         var1.writeDouble(var3.x());
         var1.writeDouble(var3.y());
         var1.writeDouble(var3.z());
         var1.writeFloat(var3.yaw());
         var1.writeFloat(var3.length());
         var1.writeFloat(var3.width());
         var1.writeFloat(var3.open());
         var1.writeVarInt(var3.age());
         var1.writeBoolean(var3.exit());
      }
   }

   private static SkyRiftSyncPayload read(FriendlyByteBuf var0) {
      ResourceLocation var1 = var0.readResourceLocation();
      int var2 = Math.min(var0.readVarInt(), 64);
      ArrayList var3 = new ArrayList(var2);

      for (int var4 = 0; var4 < var2; var4++) {
         var3.add(
            new Rift(
               var0.readLong(),
               var0.readDouble(),
               var0.readDouble(),
               var0.readDouble(),
               var0.readFloat(),
               var0.readFloat(),
               var0.readFloat(),
               var0.readFloat(),
               var0.readVarInt(),
               var0.readBoolean()
            )
         );
      }

      return new SkyRiftSyncPayload(var1, var3);
   }

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
