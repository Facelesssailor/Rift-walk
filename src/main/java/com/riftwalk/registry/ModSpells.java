package com.riftwalk.registry;

import com.riftwalk.spell.GrandRiftSpell;
import com.riftwalk.spell.RiftWalkSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.util.function.Supplier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSpells {
   private static final DeferredRegister<AbstractSpell> SPELLS = DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, "riftwalk");
   public static final Supplier<AbstractSpell> RIFT_WALK = SPELLS.register("rift_walk", RiftWalkSpell::new);
   public static final Supplier<AbstractSpell> GRAND_RIFT = SPELLS.register("grand_rift", GrandRiftSpell::new);

   public static void register(IEventBus var0) {
      SPELLS.register(var0);
   }
}
