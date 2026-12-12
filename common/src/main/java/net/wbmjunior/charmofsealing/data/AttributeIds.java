package net.wbmjunior.charmofsealing.data;

import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * Minecraft 1.21.2 dropped the {@code generic.}, {@code player.} and {@code zombie.} prefixes from its
 * attribute ids, so {@code minecraft:generic.movement_speed} became {@code minecraft:movement_speed}.
 * Charms saved by 2.0.3 on 1.21.1 still use the old ids; this maps them to the new ones when they load.
 */
public final class AttributeIds {
    private static final String[] OLD_PREFIXES = {"generic.", "player.", "zombie."};

    private AttributeIds() {}

    public static Identifier upgrade(Identifier id) {
        if (!id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) return id;
        for (String prefix : OLD_PREFIXES) {
            if (id.getPath().startsWith(prefix)) {
                return Identifier.withDefaultNamespace(id.getPath().substring(prefix.length()));
            }
        }
        return id;
    }

    /** The same map with old attribute ids renamed. When both spellings are present, the new one wins. */
    public static <V> Map<Identifier, V> upgradeKeys(Map<Identifier, V> map) {
        boolean any = false;
        for (Identifier id : map.keySet()) {
            if (!upgrade(id).equals(id)) {
                any = true;
                break;
            }
        }
        if (!any) return map;
        Map<Identifier, V> out = new HashMap<>();
        map.forEach((id, value) -> {
            if (upgrade(id).equals(id)) out.put(id, value);
        });
        map.forEach((id, value) -> out.putIfAbsent(upgrade(id), value));
        return out;
    }
}
