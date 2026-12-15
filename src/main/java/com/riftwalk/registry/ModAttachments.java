package com.riftwalk.registry;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModAttachments {
   private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "riftwalk");
   private static final Codec<HashSet<ResourceLocation>> DIM_SET_CODEC = ResourceLocation.CODEC.listOf().xmap(HashSet::new, ArrayList::new);
   public static final Supplier<AttachmentType<HashSet<ResourceLocation>>> VISITED_DIMENSIONS = ATTACHMENTS.register(
      "visited_dimensions", () -> AttachmentType.<HashSet<ResourceLocation>>builder(() -> new HashSet<>()).serialize(DIM_SET_CODEC).copyOnDeath().build()
   );

   public static void register(IEventBus var0) {
      ATTACHMENTS.register(var0);
   }
}
