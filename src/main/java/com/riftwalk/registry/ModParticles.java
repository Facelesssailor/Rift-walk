package com.riftwalk.registry;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModParticles {
   private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, "riftwalk");
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TEAR_LEAF = PARTICLES.register("tear_leaf", () -> new SimpleParticleType(false) {});
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TEAR_BLADE = PARTICLES.register("tear_blade", () -> new SimpleParticleType(false) {});
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TEAR_RAIN = PARTICLES.register("tear_rain", () -> new SimpleParticleType(false) {});

   private ModParticles() {
   }

   public static void register(IEventBus var0) {
      PARTICLES.register(var0);
   }
}
