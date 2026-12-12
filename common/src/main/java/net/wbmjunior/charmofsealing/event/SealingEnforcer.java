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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Applies the seals of a player's switched-on charms every server tick. With several charms on, all of
 * their seals count and the strictest limit wins for each stat. Each sealed attribute gets one
 * transient modifier that pulls its value down to the ceiling (or up to a floor); the modifier is
 * recomputed each tick from the value without it, so the seal follows gear and effects. Stats the config
 * lists as unsealable are skipped, so their seals stop working as soon as they're added to the list.
 */
public final class SealingEnforcer {
    private static final Map<UUID, Map<ResourceLocation, Double>> APPLIED = new ConcurrentHashMap<>();
    private static final double EPSILON = 1.0E-9;

    private SealingEnforcer() {}

    public static void tick(Player player) {
        if (player.level().isClientSide()) return;
        SealProfile profile = activeProfile(player);
        Map<ResourceLocation, Double> applied = APPLIED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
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

    private static void enforce(AttributeInstance instance, ResourceLocation attributeId, SealEntry entry, Map<ResourceLocation, Double> applied) {
        ResourceLocation modifierId = modifierIdFor(attributeId);
        if (instance.hasModifier(modifierId)) instance.removeModifier(modifierId);

        double raw = instance.getValue();
        Double target = null;
        Optional<Double> ceiling = entry.effectiveCeiling(raw);
        if (ceiling.isPresent() && raw > ceiling.get() + EPSILON) {
            target = ceiling.get();
        } else if (entry.floor().isPresent() && raw < entry.floor().get() - EPSILON) {
            target = entry.floor().get();
        }

        if (target == null) {
            applied.remove(attributeId);
        } else if (Math.abs(raw) < EPSILON) {
            // A multiplier can't move zero, so add the difference instead.
            instance.addTransientModifier(new AttributeModifier(modifierId, target, AttributeModifier.Operation.ADD_VALUE));
            applied.put(attributeId, target);
        } else {
            double amount = target / raw - 1.0;
            instance.addTransientModifier(new AttributeModifier(modifierId, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            double achieved = instance.getValue();
            if (Math.abs(achieved - target) > EPSILON * Math.max(1.0, Math.abs(target))) {
                // The attribute's range clamped the result; correct once using what was observed.
                instance.removeModifier(modifierId);
                double observed = achieved / raw;
                if (Math.abs(observed) > EPSILON && Math.abs(1.0 + amount) > EPSILON) {
                    amount = (1.0 + amount) * (target / raw) / observed - 1.0;
                }
                instance.addTransientModifier(new AttributeModifier(modifierId, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            applied.put(attributeId, amount);
        }
    }

    private static void clearAll(Player player, Map<ResourceLocation, Double> applied) {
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
