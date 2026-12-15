package com.riftwalk.compat.voice;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Position;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.EntitySound;
import de.maxhenkel.voicechat.api.events.ClientReceiveSoundEvent.LocationalSound;
import net.neoforged.fml.loading.FMLEnvironment;

@ForgeVoicechatPlugin
public final class RiftVoicePlugin implements VoicechatPlugin {
   public String getPluginId() {
      return "riftwalk";
   }

   public void registerEvents(EventRegistration var1) {
      var1.registerEvent(EntitySound.class, var0 -> {
         if (FMLEnvironment.dist.isClient()) {
            var0.setRawAudio(VoiceMuffle.entity(var0.getId(), var0.getEntityId(), var0.getRawAudio()));
         }
      });
      var1.registerEvent(LocationalSound.class, var0 -> {
         if (FMLEnvironment.dist.isClient()) {
            Position var1x = var0.getPosition();
            var0.setRawAudio(VoiceMuffle.at(var0.getId(), var1x.getX(), var1x.getY(), var1x.getZ(), var0.getRawAudio()));
         }
      });
   }
}
