package com.riftwalk.network;

import com.riftwalk.RiftWalkMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 0.3.7.9: every machine set to a plain exterior (see PlainExterior), sent whole on login and on each change. */
public record PlainExteriorPayload(List<GlobalPos> machines) implements CustomPacketPayload {
   public static final Type<PlainExteriorPayload> TYPE = new Type<>(RiftWalkMod.id("plain_exterior"));
   public static final StreamCodec<FriendlyByteBuf, PlainExteriorPayload> STREAM_CODEC = StreamCodec.of(PlainExteriorPayload::write, PlainExteriorPayload::read);

   private static void write(FriendlyByteBuf buf, PlainExteriorPayload p) {
      buf.writeVarInt(p.machines.size());
      for (GlobalPos g : p.machines) {
         buf.writeGlobalPos(g);
      }
   }

   private static PlainExteriorPayload read(FriendlyByteBuf buf) {
      int n = Math.min(4096, buf.readVarInt());
      List<GlobalPos> out = new ArrayList<>(n);
      for (int i = 0; i < n; i++) {
         out.add(buf.readGlobalPos());
      }
      return new PlainExteriorPayload(out);
   }

   @Override
   public Type<PlainExteriorPayload> type() {
      return TYPE;
   }
}
