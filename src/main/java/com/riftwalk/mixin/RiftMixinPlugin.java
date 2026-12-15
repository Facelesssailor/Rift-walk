package com.riftwalk.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public class RiftMixinPlugin implements IMixinConfigPlugin {
   public void onLoad(String var1) {
   }

   public String getRefMapperConfig() {
      return null;
   }

   public boolean shouldApplyMixin(String var1, String var2) {
      if (var2.startsWith("com.riftwalk.mixin.create.")) {
         LoadingModList var4 = LoadingModList.get();
         return var4 != null && var4.getModFileById("create") != null;
      }

      if (!var2.startsWith("com.riftwalk.mixin.lac.")) {
         return true;
      }

      LoadingModList var3 = LoadingModList.get();
      return var3 != null && var3.getModFileById("create") != null && var3.getModFileById("create_lac") != null;
   }

   public void acceptTargets(Set<String> var1, Set<String> var2) {
   }

   public List<String> getMixins() {
      return null;
   }

   public void preApply(String var1, ClassNode var2, String var3, IMixinInfo var4) {
   }

   public void postApply(String var1, ClassNode var2, String var3, IMixinInfo var4) {
   }
}
