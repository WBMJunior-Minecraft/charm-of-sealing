package com.charmofsealing.seal;

import com.charmofsealing.data.SealProfile;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public final class SealDefinitions {
   public static final CapabilitySeal SWIMMING = new CapabilitySeal(
      "swimming",
      List.of(mc("generic.water_movement_efficiency"), id("neoforge", "swim_speed"), mc("generic.movement_speed")),
      List.of(mc("dolphins_grace"), mc("conduit_power")),
      false
   );
   public static final CapabilitySeal FLIGHT = new CapabilitySeal(
      "flight", List.of(id("neoforge", "creative_flight"), id("apothic_attributes", "elytra_flight"), id("caelus", "fall_flying")), List.of(), true
   );
   public static final CapabilitySeal REACH = new CapabilitySeal(
      "reach", List.of(mc("player.block_interaction_range"), mc("player.entity_interaction_range")), List.of(), false
   );
   public static final CapabilitySeal MINING = new CapabilitySeal(
      "mining",
      List.of(mc("player.block_break_speed"), mc("player.submerged_mining_speed"), id("apothic_attributes", "mining_speed")),
      List.of(mc("haste"), mc("conduit_power")),
      false
   );
   public static final CapabilitySeal MELEE = new CapabilitySeal(
      "melee",
      List.of(
         mc("generic.attack_damage"),
         mc("generic.attack_speed"),
         id("apothic_attributes", "crit_chance"),
         id("apothic_attributes", "crit_damage"),
         id("apothic_attributes", "life_steal")
      ),
      List.of(mc("strength")),
      false
   );
   public static final List<CapabilitySeal> ALL = List.of(SWIMMING, FLIGHT, REACH, MINING, MELEE);

   private static ResourceLocation mc(String path) {
      return ResourceLocation.withDefaultNamespace(path);
   }

   private static ResourceLocation id(String namespace, String path) {
      return ResourceLocation.fromNamespaceAndPath(namespace, path);
   }

   public static List<CapabilitySeal> activeFor(SealProfile profile) {
      return !profile.active()
         ? List.of()
         : ALL.stream()
            .filter(seal -> !seal.attributes().isEmpty())
            .filter(seal -> seal.attributes().stream().anyMatch(a -> !profile.entry(a).isEmpty()))
            .toList();
   }

   private SealDefinitions() {
   }
}
