package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record ProjectorActionPayload(BlockPos pos, int action, ResourceLocation dimension, double x, double y, double z) implements CustomPacketPayload {
   public static final int SET_TARGET = 0;
   public static final int OPEN = 1;
   public static final int CLOSE = 2;
   public static final int CYCLE_REDSTONE = 3;
   public static final Type<ProjectorActionPayload> TYPE = new Type(RiftWalkMod.id("projector_action"));
   public static final StreamCodec<ByteBuf, ProjectorActionPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC,
      ProjectorActionPayload::pos,
      ByteBufCodecs.VAR_INT,
      ProjectorActionPayload::action,
      ResourceLocation.STREAM_CODEC,
      ProjectorActionPayload::dimension,
      ByteBufCodecs.DOUBLE,
      ProjectorActionPayload::x,
      ByteBufCodecs.DOUBLE,
      ProjectorActionPayload::y,
      ByteBufCodecs.DOUBLE,
      ProjectorActionPayload::z,
      ProjectorActionPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
