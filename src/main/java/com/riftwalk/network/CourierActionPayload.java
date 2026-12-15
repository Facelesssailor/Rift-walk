package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 2.149: a click in the Courier Bay's screen. SEND and REQUEST take nothing; AUTO takes arg 0/1; DEST takes the
 * target bay (arg = its block position, text = its dimension); RENAME takes the new name in text.
 */
public record CourierActionPayload(BlockPos pos, int action, long arg, String text) implements CustomPacketPayload {
   public static final int SEND = 0, REQUEST = 1, AUTO = 2, DEST = 3, RENAME = 4;
   public static final Type<CourierActionPayload> TYPE = new Type(RiftWalkMod.id("courier_action"));
   public static final StreamCodec<ByteBuf, CourierActionPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC, CourierActionPayload::pos, ByteBufCodecs.VAR_INT, CourierActionPayload::action, ByteBufCodecs.VAR_LONG, CourierActionPayload::arg,
      ByteBufCodecs.stringUtf8(128), CourierActionPayload::text, CourierActionPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
