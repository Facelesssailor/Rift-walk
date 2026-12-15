package com.riftwalk.compat;

import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI.API;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

final class FtbChunksProvider implements RiftCompat.Provider {
   @Override
   public String name() {
      return "FTB Chunks";
   }

   @Override
   public boolean canEnter(ServerPlayer var1, ServerLevel var2, BlockPos var3, boolean var4) {
      API var5 = FTBChunksAPI.api();
      if (!var5.isManagerLoaded()) {
         return true;
      }

      ClaimedChunk var6 = var5.getManager().getChunk(new ChunkDimPos(var2.dimension(), var3.getX() >> 4, var3.getZ() >> 4));
      if (var6 == null) {
         return true;
      }

      ChunkTeamData var7 = var6.getTeamData();
      if (var7.isTeamMember(var1.getUUID())) {
         return true;
      }

      if (!var4) {
         return false;
      }

      try {
         return var7.isAlly(var1.getUUID());
      } catch (Throwable var9) {
         return false;
      }
   }
}
