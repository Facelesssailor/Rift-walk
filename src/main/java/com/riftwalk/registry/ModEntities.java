package com.riftwalk.registry;

import com.riftwalk.RiftWalkMod;
import com.riftwalk.entity.LanceTearEntity;
import com.riftwalk.entity.RiftEntity;
import com.riftwalk.entity.RiftRuptureEntity;
import com.riftwalk.entity.StableRiftEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
   private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, "riftwalk");
   public static final DeferredHolder<EntityType<?>, EntityType<RiftEntity>> RIFT = ENTITIES.register(
      "rift",
      () -> Builder.of(RiftEntity::new, MobCategory.MISC)
         .sized(3.0F, 5.5F)
         .clientTrackingRange(10)
         .updateInterval(1)
         .noSave()
         .noSummon()
         .build(RiftWalkMod.id("rift").toString())
   );
   public static final DeferredHolder<EntityType<?>, EntityType<StableRiftEntity>> STABLE_RIFT = ENTITIES.register(
      "stable_rift",
      () -> Builder.of(StableRiftEntity::new, MobCategory.MISC)
         .sized(3.0F, 13.5F)
         .clientTrackingRange(16)
         .updateInterval(20)
         .noSummon()
         .fireImmune()
         .build(RiftWalkMod.id("stable_rift").toString())
   );
   public static final DeferredHolder<EntityType<?>, EntityType<LanceTearEntity>> LANCE_TEAR = ENTITIES.register(
      "lance_tear",
      () -> Builder.of(LanceTearEntity::new, MobCategory.MISC)
         .sized(0.5F, 0.5F)
         .clientTrackingRange(16)
         .updateInterval(2)
         .noSave()
         .noSummon()
         .fireImmune()
         .build(RiftWalkMod.id("lance_tear").toString())
   );
   public static final DeferredHolder<EntityType<?>, EntityType<RiftRuptureEntity>> RIFT_RUPTURE = ENTITIES.register(
      "rift_rupture",
      () -> Builder.of(RiftRuptureEntity::new, MobCategory.MISC)
         .sized(1.0F, 1.0F)
         .clientTrackingRange(16)
         .updateInterval(20)
         .noSummon()
         .fireImmune()
         .build(RiftWalkMod.id("rift_rupture").toString())
   );

   public static void register(IEventBus var0) {
      ENTITIES.register(var0);
   }
}
