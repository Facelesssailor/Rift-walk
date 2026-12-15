package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;

/** 2.142: a click in the Chrono Loom's screen. */
public record LoomActionPayload(BlockPos pos, int action, UUID who, String name) implements CustomPacketPayload {
   public static final int TOGGLE_ALLOW = 0;
   public static final int EJECT_CORE = 1;
   public static final Type<LoomActionPayload> TYPE = new Type(RiftWalkMod.id("loom_action"));
   public static final StreamCodec<ByteBuf, LoomActionPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC,
      LoomActionPayload::pos,
      ByteBufCodecs.VAR_INT,
      LoomActionPayload::action,
      UUIDUtil.STREAM_CODEC,
      LoomActionPayload::who,
      ByteBufCodecs.STRING_UTF8,
      LoomActionPayload::name,
      LoomActionPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
