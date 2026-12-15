package com.riftwalk.spell;

import com.riftwalk.RiftConfig;
import com.riftwalk.RiftWalkMod;
import com.riftwalk.travel.RiftTravelManager;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public class RiftWalkSpell extends AbstractSpell {
   private final ResourceLocation spellId = RiftWalkMod.id("rift_walk");
   private final DefaultConfig defaultConfig = new DefaultConfig()
      .setMinRarity(SpellRarity.RARE)
      .setSchoolResource(SchoolRegistry.ENDER_RESOURCE)
      .setMaxLevel(5)
      .setCooldownSeconds(45.0)
      .build();

   public RiftWalkSpell() {
      this.baseManaCost = 60;
      this.manaCostPerLevel = 10;
      this.baseSpellPower = 4;
      this.spellPowerPerLevel = 4;
      this.castTime = 0;
   }

   public int getRange(int var1, @Nullable Entity var2) {
      int var3 = (Integer)RiftConfig.get(RiftConfig.RANGE_PER_SPELL_POWER);
      return Math.max(16, Math.round(this.getSpellPower(var1, var2) * var3));
   }

   public List<MutableComponent> getUniqueInfo(int var1, LivingEntity var2) {
      return List.of(
         Component.translatable("ui.riftwalk.rift_range", new Object[]{String.format("%,d", new Object[]{this.getRange(var1, var2)})}),
         Component.translatable("ui.riftwalk.distance_cost", new Object[]{RiftConfig.get(RiftConfig.MANA_PER_1000_BLOCKS)}),
         Component.translatable("ui.riftwalk.dimension_cost", new Object[]{RiftConfig.get(RiftConfig.CROSS_DIMENSION_MANA)})
      );
   }

   public CastType getCastType() {
      return CastType.INSTANT;
   }

   public DefaultConfig getDefaultConfig() {
      return this.defaultConfig;
   }

   public ResourceLocation getSpellResource() {
      return this.spellId;
   }

   public boolean checkPreCastConditions(Level var1, int var2, LivingEntity var3, MagicData var4) {
      if (var3 instanceof ServerPlayer var5 && RiftTravelManager.isBusy(var5)) {
         var5.displayClientMessage(Component.translatable("ui.riftwalk.already_travelling").withStyle(ChatFormatting.RED), true);
         return false;
      } else if (!(var3 instanceof ServerPlayer var7)) {
         return false;
      } else {
         boolean var6 = !var7.isCreative() || (Boolean)ServerConfigs.CREATIVE_MANA_COST.get();
         if (var6 && var4.getMana() < this.getManaCost(var2)) {
            var7.displayClientMessage(
               Component.translatable("ui.irons_spellbooks.cast_error_mana", new Object[]{this.getDisplayName(var7)}).withStyle(ChatFormatting.RED), true
            );
            return false;
         } else {
            return true;
         }
      }
   }

   public Optional<SoundEvent> getCastStartSound() {
      return Optional.empty();
   }

   public Optional<SoundEvent> getCastFinishSound() {
      return Optional.of((SoundEvent)SoundRegistry.ENDER_CAST.get());
   }

   public AnimationHolder getCastStartAnimation() {
      return SpellAnimations.SELF_CAST_ANIMATION;
   }

   public void onCast(Level var1, int var2, LivingEntity var3, CastSource var4, MagicData var5) {
      if (var3 instanceof ServerPlayer var6) {
         RiftTravelManager.beginDestinationPrompt(var6, this, var2, var4, this.getRange(var2, var6));
      }

      super.onCast(var1, var2, var3, var4, var5);
   }
}
