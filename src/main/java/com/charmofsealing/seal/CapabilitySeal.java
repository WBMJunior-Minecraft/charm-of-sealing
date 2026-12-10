package com.charmofsealing.seal;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public record CapabilitySeal(String id, List<ResourceLocation> attributes, List<ResourceLocation> effects, boolean clampFlightAbility) {
   public Component label() {
      return Component.translatable("charmofsealing.capability." + this.id);
   }

   public Component description() {
      return Component.translatable("charmofsealing.capability." + this.id + ".desc");
   }
}
