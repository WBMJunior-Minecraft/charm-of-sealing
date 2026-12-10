package com.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

public record PlayerSealingData(Map<ResourceLocation, Double> caps) {
   public static final Codec<PlayerSealingData> CODEC = RecordCodecBuilder.create(
      i -> i.group(Codec.unboundedMap(ResourceLocation.CODEC, Codec.DOUBLE).fieldOf("caps").forGetter(PlayerSealingData::caps))
         .apply(i, PlayerSealingData::new)
   );

   public PlayerSealingData() {
      this(Map.of());
   }

   public boolean isEmpty() {
      return this.caps.isEmpty();
   }
}
