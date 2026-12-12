package net.wbmjunior.charmofsealing.seal;

import net.minecraft.network.chat.Component;

/** Friendly groups for stats, in the order the charm's screen lists them. */
public enum SealCategory {
    MOVEMENT("movement"),
    COMBAT("combat"),
    HEALTH("health"),
    MINING("mining"),
    ABILITIES("abilities"),
    MAGIC("magic"),
    OTHER("other");

    private final String key;

    SealCategory(String key) {
        this.key = key;
    }

    public String key() {
        return key;
    }

    public Component label() {
        return Component.translatable("charmofsealing.category." + key);
    }
}
