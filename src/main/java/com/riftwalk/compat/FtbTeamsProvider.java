package com.riftwalk.compat;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.TeamManager;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI.API;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

final class FtbTeamsProvider implements RiftCompat.Provider {
   @Override
   public String name() {
      return "FTB Teams";
   }

   @Override
   public boolean areAllies(ServerPlayer var1, UUID var2) {
      API var3 = FTBTeamsAPI.api();
      if (!var3.isManagerLoaded()) {
         return false;
      }

      TeamManager var4 = var3.getManager();
      if (var4.arePlayersInSameTeam(var1.getUUID(), var2)) {
         return true;
      }

      Team var5 = (Team)var4.getTeamForPlayerID(var1.getUUID()).orElse(null);
      return var5 != null && var5.getRankForPlayer(var2).isAllyOrBetter();
   }
}
