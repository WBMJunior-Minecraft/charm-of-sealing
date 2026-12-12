package net.wbmjunior.charmofsealing.data;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Minecraft 1.21.2 dropped the {@code generic.}, {@code player.} and {@code zombie.} prefixes from its
 * attribute ids, so {@code minecraft:generic.movement_speed} became {@code minecraft:movement_speed}.
 * Charms saved by 2.0.3 on 1.21.1 still use the old ids; this maps them to the new ones when they load.
 *
 * <p>On 1.21.1 the game itself still uses the old ids. The mod names every stat by its new id anyway, on
 * charms, in the config and over the network, so a charm or config moves to 26.x unchanged. Only the
 * lookups in the game's attribute registry go through {@link #lookup} and {@link #of}, which translate.
 */
public final class AttributeIds {
    private static final String[] OLD_PREFIXES = {"generic.", "player.", "zombie."};

    private AttributeIds() {}

    /** The attribute a new-style id names in this game, whose own id may still carry an old prefix. */
    public static Optional<Holder.Reference<Attribute>> lookup(ResourceLocation id) {
        Optional<Holder.Reference<Attribute>> direct = BuiltInRegistries.ATTRIBUTE.getHolder(id);
        if (direct.isPresent() || !id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return direct;
        for (String prefix : OLD_PREFIXES) {
            Optional<Holder.Reference<Attribute>> old = BuiltInRegistries.ATTRIBUTE.getHolder(
                    ResourceLocation.withDefaultNamespace(prefix + id.getPath()));
            if (old.isPresent()) return old;
        }
        return Optional.empty();
    }

    /** The new-style id of an attribute in this game. */
    public static ResourceLocation of(Holder<Attribute> attribute) {
        return upgrade(attribute.unwrapKey().orElseThrow().location());
    }

    public static ResourceLocation upgrade(ResourceLocation id) {
        if (!id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return id;
        for (String prefix : OLD_PREFIXES) {
            if (id.getPath().startsWith(prefix)) {
                return ResourceLocation.withDefaultNamespace(id.getPath().substring(prefix.length()));
            }
        }
        return id;
    }

    /** The same map with old attribute ids renamed. When both spellings are present, the new one wins. */
    public static <V> Map<ResourceLocation, V> upgradeKeys(Map<ResourceLocation, V> map) {
        boolean any = false;
        for (ResourceLocation id : map.keySet()) {
            if (!upgrade(id).equals(id)) {
                any = true;
                break;
            }
        }
        if (!any) return map;
        Map<ResourceLocation, V> out = new HashMap<>();
        map.forEach((id, value) -> {
            if (upgrade(id).equals(id)) out.put(id, value);
        });
        map.forEach((id, value) -> out.putIfAbsent(upgrade(id), value));
        return out;
    }
}
