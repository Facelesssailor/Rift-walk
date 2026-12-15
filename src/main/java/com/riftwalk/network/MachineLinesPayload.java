package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 2.167: a machine's status lines, for the goggles readout (sent to players near it when they change). */
public record MachineLinesPayload(BlockPos pos, List<String> lines) implements CustomPacketPayload {
   public static final Type<MachineLinesPayload> TYPE = new Type<>(RiftWalkMod.id("machine_lines"));
   public static final StreamCodec<ByteBuf, MachineLinesPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC, MachineLinesPayload::pos, ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), MachineLinesPayload::lines, MachineLinesPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
