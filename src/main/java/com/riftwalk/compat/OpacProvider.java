package com.riftwalk.compat;

import com.riftwalk.compat.RiftCompat.Provider;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import xaero.pac.common.claims.player.api.IPlayerChunkClaimAPI;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.parties.party.api.IPartyManagerAPI;
import xaero.pac.common.server.parties.party.api.IServerPartyAPI;

final class OpacProvider implements Provider {
   public String name() {
      return "Open Parties and Claims";
   }

   public boolean canEnter(ServerPlayer var1, ServerLevel var2, BlockPos var3, boolean var4) {
      OpenPACServerAPI var5 = OpenPACServerAPI.get(var2.getServer());
      ResourceLocation var6 = var2.dimension().location();
      int var7 = var3.getX() >> 4;
      int var8 = var3.getZ() >> 4;
      IPlayerChunkClaimAPI var9 = var5.getServerClaimsManager().get(var6, var7, var8);
      if (var9 == null) {
         return true;
      }

      UUID var10 = var9.getPlayerId();
      if (var1.getUUID().equals(var10)) {
         return true;
      }

      IPartyManagerAPI var11 = var5.getPartyManager();
      IServerPartyAPI var12 = var11.getPartyByMember(var1.getUUID());
      IServerPartyAPI var13 = var10 == null ? null : var11.getPartyByMember(var10);
      return var12 != null && var13 != null ? var12.getId().equals(var13.getId()) || var4 && var13.isAlly(var12.getId()) : false;
   }

   public void givePass(MinecraftServer var1, UUID var2) {
      OpenPACServerAPI.get(var1).getChunkProtection().giveFullPass(var2);
   }

   public void removePass(MinecraftServer var1, UUID var2) {
      OpenPACServerAPI.get(var1).getChunkProtection().removeFullPass(var2);
   }

   public boolean areAllies(ServerPlayer var1, UUID var2) {
      IPartyManagerAPI var3 = OpenPACServerAPI.get(var1.getServer()).getPartyManager();
      IServerPartyAPI var4 = var3.getPartyByMember(var1.getUUID());
      IServerPartyAPI var5 = var3.getPartyByMember(var2);
      return var4 != null && var5 != null ? var4.getId().equals(var5.getId()) || var4.isAlly(var5.getId()) : false;
   }
}
