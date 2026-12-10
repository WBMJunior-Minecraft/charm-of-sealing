package com.charmofsealing.event;

import com.charmofsealing.ModItems;
import com.charmofsealing.compat.CuriosCompat;
import com.charmofsealing.data.SealEntry;
import com.charmofsealing.data.SealProfile;
import com.charmofsealing.item.CharmOfSealingItem;
import com.charmofsealing.seal.SealDefinitions;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent.Applicable.Result;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

@EventBusSubscriber(
   modid = "charmofsealing"
)
public final class SealingEnforcer {
   private static final Map<UUID, Map<ResourceLocation, Double>> APPLIED = new ConcurrentHashMap<>();
   private static final double EPSILON = 1.0E-9;

   @SubscribeEvent
   public static void onPlayerTick(Post event) {
      Player player = event.getEntity();
      if (!player.level().isClientSide) {
         Optional<ItemStack> charm = findActiveCharm(player);
         Map<ResourceLocation, Double> applied = APPLIED.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
         if (charm.isEmpty()) {
            if (!applied.isEmpty()) {
               clearAll(player, applied);
            }
         } else {
            SealProfile profile = CharmOfSealingItem.profile(charm.get());
            Set<ResourceLocation> wanted = new HashSet<>();
            profile.seals().forEach((attributeId, entry) -> {
               Holder<Attribute> holder = (Holder<Attribute>)BuiltInRegistries.ATTRIBUTE.getHolder(attributeId).orElse(null);
               if (holder != null) {
                  AttributeInstance instance = player.getAttribute(holder);
                  if (instance != null) {
                     wanted.add(attributeId);
                     enforce(instance, attributeId, entry, applied);
                  }
               }
            });
            applied.keySet().removeIf(id -> {
               if (wanted.contains(id)) {
                  return false;
               } else {
                  removeModifier(player, id);
                  return true;
               }
            });
            SealDefinitions.activeFor(profile)
               .forEach(
                  seal -> {
                     seal.effects().forEach(effectId -> BuiltInRegistries.MOB_EFFECT.getHolder(effectId).ifPresent(effect -> player.removeEffect(effect)));
                     if (seal.clampFlightAbility()
                        && !player.isCreative()
                        && !player.isSpectator()
                        && (player.getAbilities().mayfly || player.getAbilities().flying)) {
                        player.getAbilities().mayfly = false;
                        player.getAbilities().flying = false;
                        player.onUpdateAbilities();
                     }
                  }
               );
         }
      }
   }

   @SubscribeEvent
   public static void onEffectApplicable(Applicable event) {
      if (event.getEntity() instanceof Player player && !player.level().isClientSide) {
         Optional<ItemStack> charm = findActiveCharm(player);
         if (!charm.isEmpty()) {
            Holder<MobEffect> effect = event.getEffectInstance().getEffect();
            ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey((MobEffect)effect.value());
            if (id != null) {
               boolean blocked = SealDefinitions.activeFor(CharmOfSealingItem.profile(charm.get())).stream().anyMatch(seal -> seal.effects().contains(id));
               if (blocked) {
                  event.setResult(Result.DO_NOT_APPLY);
               }
            }
         }
      }
   }

   private static void enforce(AttributeInstance instance, ResourceLocation attributeId, SealEntry entry, Map<ResourceLocation, Double> applied) {
      ResourceLocation modifierId = modifierIdFor(attributeId);
      Double previous = applied.get(attributeId);
      if (previous != null) {
         instance.removeModifier(modifierId);
      }

      double raw = instance.getValue();
      Double target = null;
      Optional<Double> ceiling = entry.effectiveCeiling(raw);
      if (ceiling.isPresent() && raw > ceiling.get() + 1.0E-9) {
         target = ceiling.get();
      } else if (entry.floor().isPresent() && raw < entry.floor().get() - 1.0E-9) {
         target = entry.floor().get();
      }

      if (target == null) {
         applied.remove(attributeId);
      } else if (Math.abs(raw) < 1.0E-9) {
         instance.addTransientModifier(new AttributeModifier(modifierId, target, Operation.ADD_VALUE));
         applied.put(attributeId, target);
      } else {
         double amount = target / raw - 1.0;
         instance.addTransientModifier(new AttributeModifier(modifierId, amount, Operation.ADD_MULTIPLIED_TOTAL));
         double achieved = instance.getValue();
         if (Math.abs(achieved - target) > 1.0E-9 * Math.max(1.0, Math.abs(target))) {
            instance.removeModifier(modifierId);
            double observed = achieved / raw;
            if (Math.abs(observed) > 1.0E-9 && Math.abs(1.0 + amount) > 1.0E-9) {
               amount = (1.0 + amount) * (target / raw) / observed - 1.0;
            }

            instance.addTransientModifier(new AttributeModifier(modifierId, amount, Operation.ADD_MULTIPLIED_TOTAL));
         }

         applied.put(attributeId, amount);
      }
   }

   private static void clearAll(Player player, Map<ResourceLocation, Double> applied) {
      applied.keySet().forEach(id -> removeModifier(player, id));
      applied.clear();
   }

   private static void removeModifier(Player player, ResourceLocation attributeId) {
      BuiltInRegistries.ATTRIBUTE
         .getHolder(attributeId)
         .<AttributeInstance>map(player::getAttribute)
         .ifPresent(instance -> instance.removeModifier(modifierIdFor(attributeId)));
   }

   public static ResourceLocation modifierIdFor(ResourceLocation attributeId) {
      return ResourceLocation.fromNamespaceAndPath("charmofsealing", "seal_" + attributeId.toString().replace(':', '_').replace('/', '_'));
   }

   private static Optional<ItemStack> findActiveCharm(Player player) {
      for (ItemStack stack : player.getInventory().items) {
         if (stack.is((Item)ModItems.CHARM_OF_SEALING.get()) && CharmOfSealingItem.isActive(stack)) {
            return Optional.of(stack);
         }
      }

      return CuriosCompat.findCharm(player).filter(CharmOfSealingItem::isActive);
   }

   private SealingEnforcer() {
   }
}
