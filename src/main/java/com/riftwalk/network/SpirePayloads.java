package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public final class SpirePayloads {
   private SpirePayloads() {
   }

   public record Action(BlockPos pos, int action, ResourceLocation dimension, int x, int z) implements CustomPacketPayload {
      public static final int SET_TARGET = 0;
      public static final int START = 1;
      public static final int STOP = 2;
      public static final int USE_GENERATOR = 3;
      public static final int THROTTLE = 4;
      public static final Type<SpirePayloads.Action> TYPE = new Type(RiftWalkMod.id("spire_action"));
      public static final StreamCodec<ByteBuf, SpirePayloads.Action> STREAM_CODEC = StreamCodec.composite(
         BlockPos.STREAM_CODEC,
         SpirePayloads.Action::pos,
         ByteBufCodecs.VAR_INT,
         SpirePayloads.Action::action,
         ResourceLocation.STREAM_CODEC,
         SpirePayloads.Action::dimension,
         ByteBufCodecs.VAR_INT,
         SpirePayloads.Action::x,
         ByteBufCodecs.VAR_INT,
         SpirePayloads.Action::z,
         SpirePayloads.Action::new
      );

      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record Open(BlockPos pos, List<ResourceLocation> dimensions, boolean info) implements CustomPacketPayload {
      public static final Type<SpirePayloads.Open> TYPE = new Type(RiftWalkMod.id("spire_open"));
      public static final StreamCodec<ByteBuf, SpirePayloads.Open> STREAM_CODEC = StreamCodec.composite(
         BlockPos.STREAM_CODEC,
         SpirePayloads.Open::pos,
         ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(64)),
         SpirePayloads.Open::dimensions,
         ByteBufCodecs.BOOL,
         SpirePayloads.Open::info,
         SpirePayloads.Open::new
      );

      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }
}
