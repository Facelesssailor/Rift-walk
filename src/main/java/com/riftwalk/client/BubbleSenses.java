package com.riftwalk.client;

import com.riftwalk.RiftConfig;
import com.riftwalk.machine.Bubbles;
import com.riftwalk.machine.Bubbles.Bubble;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

@EventBusSubscriber(modid = "riftwalk", value = Dist.CLIENT)
public final class BubbleSenses {
   private BubbleSenses() {
   }

   @SubscribeEvent
   public static void onSound(PlaySoundEvent var0) {
      SoundInstance var1 = var0.getSound();
      Minecraft var2 = Minecraft.getInstance();
      if (var1 != null
         && var2.level != null
         && !var1.isRelative()
         && !(var1 instanceof TickableSoundInstance)
         && !(var1 instanceof BubbleSenses.Muffled)
         && var1.getAttenuation() != Attenuation.NONE
         // 2.107.1: the Destabilizer's own sounds (and every Rift Walk machine sound) are never muffled by a field;
         // they play from its core, inside the field, and were coming out at half volume to anyone standing outside
         && !"riftwalk".equals(var1.getLocation().getNamespace())
         && RiftConfig.<Boolean>get(RiftConfig.DESTABILIZER_MUFFLE)) {
         Vec3 var3 = var2.gameRenderer.getMainCamera().getPosition();

         for (Bubble var5 : Bubbles.active(var2.level)) {
            if (var5.inside(var3.x, var3.y, var3.z) != var5.inside(var1.getX(), var1.getY(), var1.getZ())) {
               var0.setSound(new BubbleSenses.Muffled(var1));
               return;
            }
         }
      }
   }

   public static void registerInstruments() {
      wrap(Items.COMPASS, "angle", 0.045F);
      wrap(Items.RECOVERY_COMPASS, "angle", 0.05F);
      wrap(Items.CLOCK, "time", 0.02F);
   }

   private static void wrap(Item var0, String var1, float var2) {
      ResourceLocation var3 = ResourceLocation.withDefaultNamespace(var1);
      ItemPropertyFunction var4 = ItemProperties.getProperty(new ItemStack(var0), var3);
      if (var4 != null) {
         ItemProperties.register(var0, var3, (var2x, var3x, var4x, var5) -> {
            net.minecraft.world.entity.Entity var6 = var4x != null ? var4x : var2x.getEntityRepresentation();
            Level var7 = var3x != null ? var3x : (var6 != null ? var6.level() : null);
            if (var6 != null && var7 != null && Bubbles.covered((Level)var7, var6.getX(), var6.getY() + var6.getBbHeight() * 0.5, var6.getZ())) {
               float var8 = (float)var7.getGameTime() + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
               float var9 = 0.18F * Mth.sin(var8 * 0.07F + var6.getId()) + 0.08F * Mth.sin(var8 * 0.19F);
               return Mth.positiveModulo(var8 * var2 + var9, 1.0F);
            } else {
               return var4.call(var2x, var3x, var4x, var5);
            }
         });
      }
   }

   private record Muffled(SoundInstance of) implements SoundInstance {
      public ResourceLocation getLocation() {
         return this.of.getLocation();
      }

      public WeighedSoundEvents resolve(SoundManager var1) {
         return this.of.resolve(var1);
      }

      public Sound getSound() {
         return this.of.getSound();
      }

      public SoundSource getSource() {
         return this.of.getSource();
      }

      public boolean isLooping() {
         return this.of.isLooping();
      }

      public boolean isRelative() {
         return this.of.isRelative();
      }

      public int getDelay() {
         return this.of.getDelay();
      }

      public float getVolume() {
         return this.of.getVolume() * 0.65F;
      }

      public float getPitch() {
         return this.of.getPitch() * 0.9F;
      }

      public double getX() {
         return this.of.getX();
      }

      public double getY() {
         return this.of.getY();
      }

      public double getZ() {
         return this.of.getZ();
      }

      public Attenuation getAttenuation() {
         return this.of.getAttenuation();
      }

      public boolean canStartSilent() {
         return this.of.canStartSilent();
      }

      public boolean canPlaySound() {
         return this.of.canPlaySound();
      }
   }
}
