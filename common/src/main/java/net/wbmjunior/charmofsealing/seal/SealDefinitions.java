package net.wbmjunior.charmofsealing.seal;

import net.wbmjunior.charmofsealing.data.AttributeIds;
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

    /** The presets in force: the charm is on and every one of the preset's stats is sealed. */
    public static List<CapabilitySeal> activeFor(SealProfile profile) {
        return activeFor(profile, SealRules.DEFAULT);
    }

    /** The presets in force, counting only stats these rules allow to be sealed. */
    public static List<CapabilitySeal> activeFor(SealProfile profile, SealRules rules) {
        if (!profile.active()) return List.of();
        return sealedIn(profile, rules);
    }

    /**
     * The presets this charm seals in full, whether or not the charm is on. A preset counts only when
     * every one of its stats that exists here (and that these rules allow) is sealed, so sealing one
     * stat that happens to be in a preset doesn't switch on the rest of it, like its blocked effects.
     */
    public static List<CapabilitySeal> sealedIn(SealProfile profile, SealRules rules) {
        return ALL.stream().filter(seal -> fullySealed(seal, profile, rules)).toList();
    }

    /** Whether the charm seals every stat of this preset that exists here and these rules allow. */
    public static boolean fullySealed(CapabilitySeal preset, SealProfile profile, SealRules rules) {
        List<ResourceLocation> stats = sealableStats(preset, rules);
        return !stats.isEmpty() && stats.stream().allMatch(a -> !profile.entry(a).isEmpty());
    }

    /** The preset's stats that exist in this game and these rules allow to be sealed. */
    public static List<ResourceLocation> sealableStats(CapabilitySeal preset, SealRules rules) {
        return preset.attributes().stream().filter(a -> rules.canSeal(a) && exists(a)).toList();
    }

    private static boolean exists(ResourceLocation attribute) {
        return AttributeIds.lookup(attribute).isPresent();
    }
}
