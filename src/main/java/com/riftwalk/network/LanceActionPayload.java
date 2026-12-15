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

public record LanceActionPayload(BlockPos pos, int action, UUID target) implements CustomPacketPayload {
   public static final int SELECT = 0;
   public static final int SEEK = 1;
   public static final int ARM = 2;
   public static final int FIRE = 3;
   public static final UUID NONE = new UUID(0L, 0L);
   public static final Type<LanceActionPayload> TYPE = new Type(RiftWalkMod.id("lance_action"));
   public static final StreamCodec<ByteBuf, LanceActionPayload> STREAM_CODEC = StreamCodec.composite(
      BlockPos.STREAM_CODEC,
      LanceActionPayload::pos,
      ByteBufCodecs.VAR_INT,
      LanceActionPayload::action,
      UUIDUtil.STREAM_CODEC,
      LanceActionPayload::target,
      LanceActionPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }
}
