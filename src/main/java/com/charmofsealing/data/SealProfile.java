package com.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record SealProfile(Map<ResourceLocation, SealEntry> seals, boolean active) {
   public static final SealProfile EMPTY = new SealProfile(Map.of(), false);
   public static final int MAX_SEALS = 512;
   public static final Codec<SealProfile> CODEC = RecordCodecBuilder.create(
      i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, SealEntry.CODEC).fieldOf("seals").forGetter(SealProfile::seals),
            Codec.BOOL.optionalFieldOf("active", false).forGetter(SealProfile::active)
         )
         .apply(i, SealProfile::new)
   );
   public static final StreamCodec<RegistryFriendlyByteBuf, SealProfile> STREAM_CODEC = StreamCodec.composite(
      ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, SealEntry.STREAM_CODEC, 512),
      SealProfile::seals,
      ByteBufCodecs.BOOL,
      SealProfile::active,
      SealProfile::new
   );

   public SealEntry entry(ResourceLocation attribute) {
      return this.seals.getOrDefault(attribute, SealEntry.EMPTY);
   }

   public Optional<Double> ceiling(ResourceLocation attribute) {
      return this.entry(attribute).ceiling();
   }

   public Optional<Double> floor(ResourceLocation attribute) {
      return this.entry(attribute).floor();
   }

   public SealProfile withActive(boolean value) {
      return new SealProfile(this.seals, value);
   }

   public SealProfile withSeals(Map<ResourceLocation, SealEntry> value) {
      Map<ResourceLocation, SealEntry> copy = new HashMap<>();
      value.forEach((id, entry) -> {
         if (!entry.isEmpty()) {
            copy.put(id, entry);
         }
      });
      return new SealProfile(Map.copyOf(copy), this.active);
   }

   public boolean hasSeals() {
      return !this.seals.isEmpty();
   }
}
