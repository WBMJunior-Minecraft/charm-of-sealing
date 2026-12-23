package net.wbmjunior.charmofsealing.event;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.AttributeIds;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.item.Charms;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies the seals of a player's switched-on charms every server tick. With several charms on, all of
 * their seals count and the strictest limit wins for each stat. Each sealed attribute gets one
 * transient modifier that pulls its value down to the ceiling (or up to a floor); the modifier is
 * checked each tick and recomputed when the rest of the stat changed, so the seal follows gear and
 * effects. Stats the config lists as unsealable are skipped, so their seals stop working as soon as
 * they're added to the list.
 */
public final class SealingEnforcer {
    private static final Map<UUID, Map<ResourceLocation, Applied>> APPLIED = new ConcurrentHashMap<>();

    private SealingEnforcer() {}

    public static void tick(Player player) {
        if (player.level().isClientSide()) return;
        SealProfile profile = activeProfile(player);
        Map<ResourceLocation, Applied> applied = APPLIED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        if (!profile.active()) {
            if (!applied.isEmpty()) clearAll(player, applied);
            return;
        }
        SealRules rules = SealRules.server();
        Set<ResourceLocation> wanted = new HashSet<>();
        profile.seals().forEach((attributeId, entry) -> {
            if (!rules.canSeal(attributeId)) return;
            Holder<Attribute> holder = AttributeIds.lookup(attributeId).orElse(null);
            if (holder == null) return;
            AttributeInstance instance = player.getAttribute(holder);
            if (instance == null) return;
            wanted.add(attributeId);
            enforce(instance, attributeId, entry, applied);
        });
        applied.keySet().removeIf(id -> {
            if (wanted.contains(id)) return false;
            removeModifier(player, id);
            return true;
        });
        // Lower health to a sealed max at once, rather than waiting for the game to notice the new max.
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
        SealDefinitions.activeFor(profile, rules).forEach(seal -> {
            seal.effects().forEach(effectId -> BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effect -> {
                if (player.hasEffect(effect)) player.removeEffect(effect);
            }));
            if (seal.clampFlightAbility() && !player.isCreative() && !player.isSpectator()
                    && (player.getAbilities().mayfly || player.getAbilities().flying)) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        });
    }

    /** Whether a mob effect may be applied to this entity. False when its active charm seals the effect. */
    public static boolean allowEffect(LivingEntity entity, MobEffectInstance effect) {
        if (!(entity instanceof Player player) || player.level().isClientSide()) return true;
        SealProfile profile = activeProfile(player);
        if (!profile.active()) return true;
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect.getEffect().value());
        if (id == null) return true;
        return SealDefinitions.activeFor(profile, SealRules.server()).stream()
                .noneMatch(seal -> seal.effects().contains(id));
    }

    /** The seals of every switched-on charm the player carries, combined. Off when there are none. */
    public static SealProfile activeProfile(Player player) {
        List<ItemStack> charms = Charms.findAllActive(player);
        return SealProfile.combine(charms.stream().map(CharmOfSealingItem::profile).toList());
    }

    /** Forgets a player who left. Their modifiers are transient, so nothing needs removing. */
    public static void forget(Player player) {
        APPLIED.remove(player.getUUID());
    }

    /**
     * What a seal was worked out from, the modifier it led to (null when the stat was within its limits) and
     * the stat's value with it.
     */
    private record Applied(AttributeInstance instance, double base, Set<AttributeModifier> others, SealEntry entry,
                           AttributeModifier modifier, double result) {}

    private static void enforce(AttributeInstance instance, ResourceLocation attributeId, SealEntry entry, Map<ResourceLocation, Applied> applied) {
        ResourceLocation modifierId = modifierIdFor(attributeId);
        AttributeModifier ours = instance.getModifier(modifierId);
        Set<AttributeModifier> others = new HashSet<>(instance.getModifiers());
        others.remove(ours);
        // Leave the stat alone while nothing about it changed. Touching a modifier makes the game send the
        // stat to every player nearby, and overwrites what the wearer's own game just did, like sprinting.
        Applied last = applied.get(attributeId);
        if (last != null && last.instance() == instance && last.base() == instance.getBaseValue()
                && Objects.equals(last.modifier(), ours) && last.entry().equals(entry) && last.others().equals(others)
                && last.result() == instance.getValue()) {
            return;
        }
        if (ours != null) instance.removeModifier(modifierId);
        AttributeModifier modifier = modifierFor(instance, modifierId, entry, others);
        if (modifier != null) instance.addTransientModifier(modifier);
        applied.put(attributeId, new Applied(instance, instance.getBaseValue(), others, entry, modifier, instance.getValue()));
    }

    /** The modifier that brings the attribute to the seal's limit, or null when none is needed. Ours must be off. */
    private static AttributeModifier modifierFor(AttributeInstance instance, ResourceLocation modifierId, SealEntry entry, Set<AttributeModifier> others) {
        Attribute attribute = instance.getAttribute().value();
        double raw = instance.getValue();
        Optional<Double> limit = entry.target(raw);
        if (limit.isEmpty()) return null;
        // A limit outside the attribute's range (only a hand-edited charm has one) stops at the end of the range.
        double target = attribute.sanitizeValue(limit.get());
        if (!Double.isFinite(target) || Math.abs(target - raw) <= SealEntry.EPSILON) return null;

        // The game adds everything up first and only then cuts the sum to the attribute's range, so the
        // modifier has to be worked out from the sum: 40 armor counts as 30, but halving it gives 20.
        double added = instance.getBaseValue();
        double ofBase = 1.0;
        double ofTotal = 1.0;
        for (AttributeModifier other : others) {
            switch (other.operation()) {
                case ADD_VALUE -> added += other.amount();
                case ADD_MULTIPLIED_BASE -> ofBase += other.amount();
                case ADD_MULTIPLIED_TOTAL -> ofTotal *= 1.0 + other.amount();
            }
        }
        double factor = ofBase * ofTotal;
        double sum = added * factor;
        // Another mod changed how this attribute adds up, so go by the value it gives.
        if (Math.abs(attribute.sanitizeValue(sum) - raw) > SealEntry.EPSILON * Math.max(1.0, Math.abs(raw))) {
            sum = raw;
            factor = 1.0;
        }
        if (Math.abs(sum) > SealEntry.EPSILON) {
            return new AttributeModifier(modifierId, target / sum - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }
        // A multiplier can't move zero, so add the difference, which the other multipliers then multiply.
        if (Math.abs(factor) <= SealEntry.EPSILON) return null;
        return new AttributeModifier(modifierId, target / factor, AttributeModifier.Operation.ADD_VALUE);
    }

    /** A copy of this attribute without the charm's modifier, or the attribute itself when it isn't sealed. */
    public static AttributeInstance withoutSeal(AttributeInstance instance, ResourceLocation attributeId) {
        ResourceLocation ours = modifierIdFor(attributeId);
        if (!instance.hasModifier(ours)) return instance;
        AttributeInstance copy = new AttributeInstance(instance.getAttribute(), i -> {});
        copy.setBaseValue(instance.getBaseValue());
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (!modifier.id().equals(ours)) copy.addTransientModifier(modifier);
        }
        return copy;
    }

    private static void clearAll(Player player, Map<ResourceLocation, Applied> applied) {
        applied.keySet().forEach(id -> removeModifier(player, id));
        applied.clear();
    }

    private static void removeModifier(Player player, ResourceLocation attributeId) {
        AttributeIds.lookup(attributeId)
                .map(player::getAttribute)
                .ifPresent(instance -> instance.removeModifier(modifierIdFor(attributeId)));
    }

    public static ResourceLocation modifierIdFor(ResourceLocation attributeId) {
        return CharmOfSealing.id("seal_" + attributeId.toString().replace(':', '_').replace('/', '_'));
    }
}
