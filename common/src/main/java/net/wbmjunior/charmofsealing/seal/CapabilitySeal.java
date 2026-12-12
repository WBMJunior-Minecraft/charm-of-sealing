package net.wbmjunior.charmofsealing.seal;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** A preset: a named group of attributes and mob effects that the charm seals together. */
public record CapabilitySeal(String id, List<ResourceLocation> attributes, List<ResourceLocation> effects, boolean clampFlightAbility) {
    public Component label() {
        return Component.translatable("charmofsealing.capability." + id);
    }

    public Component description() {
        return Component.translatable("charmofsealing.capability." + id + ".desc");
    }
}
