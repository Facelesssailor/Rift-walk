package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;

public record OpenRiftScreenPayload(
   int maxRange, int manaPer1000, int crossDimMana, boolean freeMana, boolean grand, List<OpenRiftScreenPayload.DimOption> dimensions
) implements CustomPacketPayload {
   public static final Type<OpenRiftScreenPayload> TYPE = new Type(RiftWalkMod.id("open_rift_screen"));
   public static final StreamCodec<ByteBuf, OpenRiftScreenPayload> STREAM_CODEC = StreamCodec.composite(
      ByteBufCodecs.VAR_INT,
      OpenRiftScreenPayload::maxRange,
      ByteBufCodecs.VAR_INT,
      OpenRiftScreenPayload::manaPer1000,
      ByteBufCodecs.VAR_INT,
      OpenRiftScreenPayload::crossDimMana,
      ByteBufCodecs.BOOL,
      OpenRiftScreenPayload::freeMana,
      ByteBufCodecs.BOOL,
      OpenRiftScreenPayload::grand,
      OpenRiftScreenPayload.DimOption.STREAM_CODEC.apply(ByteBufCodecs.list()),
      OpenRiftScreenPayload::dimensions,
      OpenRiftScreenPayload::new
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public record DimOption(ResourceLocation id, double coordinateScale) {
      public static final StreamCodec<ByteBuf, OpenRiftScreenPayload.DimOption> STREAM_CODEC = StreamCodec.composite(
         ResourceLocation.STREAM_CODEC,
         OpenRiftScreenPayload.DimOption::id,
         ByteBufCodecs.DOUBLE,
         OpenRiftScreenPayload.DimOption::coordinateScale,
         OpenRiftScreenPayload.DimOption::new
      );
   }
}
