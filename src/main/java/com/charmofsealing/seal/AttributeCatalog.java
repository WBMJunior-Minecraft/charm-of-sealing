package com.charmofsealing.seal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;

public final class AttributeCatalog {
   private static final Set<String> DENY = Set.of("minecraft:generic.follow_range", "minecraft:zombie.spawn_reinforcements", "minecraft:generic.flying_speed");

   public static List<AttributeCatalog.Entry> forPlayer(Player player) {
      List<AttributeCatalog.Entry> out = new ArrayList<>();

      for (Reference<Attribute> holder : BuiltInRegistries.ATTRIBUTE.holders().toList()) {
         ResourceLocation id = holder.key().location();
         if (!DENY.contains(id.toString())) {
            AttributeInstance instance = player.getAttribute(holder);
            if (instance != null) {
               out.add(new AttributeCatalog.Entry(holder, id, categorize(id)));
            }
         }
      }

      out.sort(Comparator.<AttributeCatalog.Entry, Integer>comparing(e -> e.category().ordinal()).thenComparing(e -> e.id().toString()));
      return out;
   }

   public static SealCategory categorize(ResourceLocation id) {
      String path = id.getPath().toLowerCase(Locale.ROOT);
      String ns = id.getNamespace();
      if (contains(
         path,
         "health",
         "armor",
         "absorption",
         "resist",
         "knockback_resistance",
         "toughness",
         "burning_time",
         "fall_damage",
         "oxygen",
         "life_steal",
         "healing",
         "overheal",
         "ghost",
         "dodge"
      )) {
         return SealCategory.SURVIVABILITY;
      } else if (contains(path, "attack", "damage", "crit", "pierce", "shred", "arrow", "draw_speed", "projectile")) {
         return SealCategory.OFFENSE;
      } else if (contains(path, "movement", "speed", "swim", "step_height", "jump", "gravity", "flight", "flying", "sneaking")) {
         return SealCategory.MOVEMENT;
      } else if (ns.contains("spellbook") || ns.contains("spell") || contains(path, "mana", "spell", "magic", "cast_time", "cooldown")) {
         return SealCategory.MAGIC;
      } else {
         return contains(path, "luck", "mining", "block_break", "reach", "interaction_range", "experience", "nametag")
            ? SealCategory.UTILITY
            : SealCategory.OTHER;
      }
   }

   private static boolean contains(String haystack, String... needles) {
      for (String n : needles) {
         if (haystack.contains(n)) {
            return true;
         }
      }

      return false;
   }

   private AttributeCatalog() {
   }

   public record Entry(Holder<Attribute> holder, ResourceLocation id, SealCategory category) {
      public Component displayName() {
         return Component.translatable(((Attribute)this.holder.value()).getDescriptionId());
      }

      public Component formatted(double value) {
         return ((Attribute)this.holder.value()).toValueComponent(null, value, TooltipFlag.NORMAL);
      }

      public boolean isBoolean() {
         return ((Attribute)this.holder.value()).getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("boolean");
      }

      public double min() {
         return this.holder.value() instanceof RangedAttribute r ? r.getMinValue() : -Double.MAX_VALUE;
      }

      public double max() {
         return this.holder.value() instanceof RangedAttribute r ? r.getMaxValue() : Double.MAX_VALUE;
      }
   }
}
