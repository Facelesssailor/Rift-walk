package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record RiftDestinationPayload(boolean confirmed, ResourceLocation dimension, double x, double y, double z) implements CustomPacketPayload {
   public static final Type<RiftDestinationPayload> TYPE = new Type(RiftWalkMod.id("rift_destination"));
   public static final StreamCodec<ByteBuf, RiftDestinationPayload> STREAM_CODEC = StreamCodec.composite(
      ByteBufCodecs.BOOL,
      RiftDestinationPayload::confirmed,
      ResourceLocation.STREAM_CODEC,
      RiftDestinationPayload::dimension,
      ByteBufCodecs.DOUBLE,
      RiftDestinationPayload::x,
      ByteBufCodecs.DOUBLE,
      RiftDestinationPayload::y,
      ByteBufCodecs.DOUBLE,
      RiftDestinationPayload::z,
      RiftDestinationPayload::new
   );

   public static RiftDestinationPayload cancel() {
      return new RiftDestinationPayload(false, ResourceLocation.withDefaultNamespace("overworld"), 0.0, 0.0, 0.0);
   }

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
