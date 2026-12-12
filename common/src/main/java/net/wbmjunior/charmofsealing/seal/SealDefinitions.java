package net.wbmjunior.charmofsealing.seal;

import net.minecraft.resources.ResourceLocation;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealProfile;

import java.util.List;

/**
 * The presets. Attributes from mods that aren't installed are simply skipped, so the lists can name
 * NeoForge, Apothic Attributes and Caelus attributes without depending on them.
 */
public final class SealDefinitions {
    public static final CapabilitySeal SWIMMING = new CapabilitySeal("swimming",
            List.of(mc("water_movement_efficiency"), id("neoforge", "swim_speed"), mc("movement_speed")),
            List.of(mc("dolphins_grace"), mc("conduit_power")),
            false);
    public static final CapabilitySeal FLIGHT = new CapabilitySeal("flight",
            List.of(id("neoforge", "creative_flight"), id("apothic_attributes", "elytra_flight"), id("caelus", "fall_flying")),
            List.of(),
            true);
    public static final CapabilitySeal REACH = new CapabilitySeal("reach",
            List.of(mc("block_interaction_range"), mc("entity_interaction_range")),
            List.of(),
            false);
    public static final CapabilitySeal MINING = new CapabilitySeal("mining",
            List.of(mc("block_break_speed"), mc("submerged_mining_speed"), id("apothic_attributes", "mining_speed")),
            List.of(mc("haste"), mc("conduit_power")),
            false);
    public static final CapabilitySeal MELEE = new CapabilitySeal("melee",
            List.of(mc("attack_damage"), mc("attack_speed"),
                    id("apothic_attributes", "crit_chance"), id("apothic_attributes", "crit_damage"), id("apothic_attributes", "life_steal")),
            List.of(mc("strength")),
            false);
    public static final List<CapabilitySeal> ALL = List.of(SWIMMING, FLIGHT, REACH, MINING, MELEE);

    private SealDefinitions() {}

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    /** The presets in force: the charm is on and at least one of the preset's attributes is sealed. */
    public static List<CapabilitySeal> activeFor(SealProfile profile) {
        return activeFor(profile, SealRules.DEFAULT);
    }

    /** The presets in force, counting only stats these rules allow to be sealed. */
    public static List<CapabilitySeal> activeFor(SealProfile profile, SealRules rules) {
        if (!profile.active()) return List.of();
        return sealedIn(profile, rules);
    }

    /** The presets this charm's seals touch, whether or not the charm is on. */
    public static List<CapabilitySeal> sealedIn(SealProfile profile, SealRules rules) {
        return ALL.stream()
                .filter(seal -> seal.attributes().stream().anyMatch(a -> rules.canSeal(a) && !profile.entry(a).isEmpty()))
                .toList();
    }
}
