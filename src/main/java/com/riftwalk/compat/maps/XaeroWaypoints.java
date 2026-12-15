package com.riftwalk.compat.maps;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.client.RiftFavorites.Fav;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.waypoint.set.WaypointSet;
import xaero.hud.minimap.waypoint.thirdparty.ThirdPartyWaypoints;
import xaero.hud.minimap.world.MinimapWorld;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.hud.minimap.world.container.MinimapWorldRootContainer;

final class XaeroWaypoints {
   private static final ResourceLocation ORIGIN = RiftWalkMod.id("machines");
   private static final Map<String, Set<String>> SHOWN = new HashMap();

   private XaeroWaypoints() {
   }

   @Nullable
   private static MinimapWorldRootContainer root() {
      return BuiltInHudModules.MINIMAP.getCurrentSession() instanceof MinimapSession var0 ? var0.getWorldManager().getAutoRootContainer() : null;
   }

   static void addTo(List<Fav> var0) {
      MinimapWorldRootContainer var1 = root();
      if (var1 != null) {
         for (MinimapWorldContainer var3 : var1.getSubContainers()) {
            ResourceKey var4 = var3.getEquivalentDimKey();
            if (var4 != null) {
               for (MinimapWorld var6 : var3.getWorlds()) {
                  for (WaypointSet var8 : var6.getIterableWaypointSets()) {
                     for (Waypoint var10 : var8.getWaypoints()) {
                        if (!var10.isTemporary()) {
                           var0.add(new Fav("⚑ " + var10.getName(), var4.location().toString(), var10.getX(), var10.getY(), var10.getZ()));
                        }
                     }
                  }
               }
            }
         }
      }
   }

   static void show(List<MapMarkers.Marker> var0) {
      MinimapWorldRootContainer var1 = root();
      if (var1 != null) {
         HashMap var2 = new HashMap();

         for (MapMarkers.Marker var4 : var0) {
            String var5 = var1.getSession().getDimensionHelper().getDimensionDirectoryName(var4.dim());
            MinimapWorldContainer var6 = var1.addSubContainer(var1.getPath().resolve(var5));
            ThirdPartyWaypoints var7 = var6.getThirdPartyWaypointManager().get(ORIGIN);

            WaypointColor var8 = switch (var4.kind()) {
               case MACHINE -> WaypointColor.DARK_PURPLE;
               case FIELD -> WaypointColor.MAGENTA;
               case RIFT_EXIT -> WaypointColor.AQUA;
            };

            String var9 = switch (var4.kind()) {
               case MACHINE -> "R";
               case FIELD -> "F";
               case RIFT_EXIT -> "X";
            };
            var7.add(var4.id(), new Waypoint(var4.x(), var4.y(), var4.z(), var4.name(), var9, var8, WaypointPurpose.NORMAL));
            ((Set)var2.computeIfAbsent(var5, var0x -> new HashSet())).add(var4.id());
         }

         for (Entry var11 : SHOWN.entrySet()) {
            Set var12 = (Set)var2.getOrDefault(var11.getKey(), Set.of());
            ThirdPartyWaypoints var13 = var1.addSubContainer(var1.getPath().resolve((String)var11.getKey())).getThirdPartyWaypointManager().get(ORIGIN);

            for (String var15 : (java.lang.Iterable<String>)(Object)((Set)var11.getValue())) {
               if (!var12.contains(var15)) {
                  var13.remove(var15);
               }
            }
         }

         SHOWN.clear();
         SHOWN.putAll(var2);
      }
   }
}
