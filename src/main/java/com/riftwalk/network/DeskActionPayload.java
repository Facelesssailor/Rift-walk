package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 2.148: a click on a part of a Rift Control Desk's screen (value is the new setting, for knobs). */
public record DeskActionPayload(BlockPos pos, int part, int value) implements CustomPacketPayload {
   /** 0.3.7.9: as part, with pos a neighbouring desk: open that desk's screen in place of the one that is open. */
   public static final int OPEN = -1;
   public static final Type<DeskActionPayload> TYPE = new Type(RiftWalkMod.id("desk_action"));
   public static final StreamCodec<ByteBuf, DeskActionPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC, DeskActionPayload::pos, ByteBufCodecs.INT, DeskActionPayload::part, ByteBufCodecs.VAR_INT, DeskActionPayload::value, DeskActionPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
