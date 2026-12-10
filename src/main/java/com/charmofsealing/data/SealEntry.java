package com.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public record SealEntry(Optional<Double> ceiling, Optional<Double> floor, Optional<Double> ratio) {
   public static final SealEntry EMPTY = new SealEntry(Optional.empty(), Optional.empty(), Optional.empty());
   public static final double MIN_RATIO = 0.01;
   public static final double MAX_RATIO = 1.0;
   public static final Codec<SealEntry> CODEC = RecordCodecBuilder.create(
      i -> i.group(
            Codec.DOUBLE.optionalFieldOf("ceiling").forGetter(SealEntry::ceiling),
            Codec.DOUBLE.optionalFieldOf("floor").forGetter(SealEntry::floor),
            Codec.DOUBLE.optionalFieldOf("ratio").forGetter(SealEntry::ratio)
         )
         .apply(i, SealEntry::new)
   );
   public static final StreamCodec<RegistryFriendlyByteBuf, SealEntry> STREAM_CODEC = StreamCodec.composite(
      ByteBufCodecs.optional(ByteBufCodecs.DOUBLE),
      SealEntry::ceiling,
      ByteBufCodecs.optional(ByteBufCodecs.DOUBLE),
      SealEntry::floor,
      ByteBufCodecs.optional(ByteBufCodecs.DOUBLE),
      SealEntry::ratio,
      SealEntry::new
   );

   public SealEntry(Optional<Double> ceiling, Optional<Double> floor) {
      this(ceiling, floor, Optional.empty());
   }

   public static SealEntry ofCeiling(double value) {
      return new SealEntry(Optional.of(value), Optional.empty(), Optional.empty());
   }

   public static SealEntry ofRatio(double value) {
      return new SealEntry(Optional.empty(), Optional.empty(), Optional.of(value));
   }

   public boolean isEmpty() {
      return this.ceiling.isEmpty() && this.floor.isEmpty() && this.ratio.isEmpty();
   }

   public SealEntry withCeiling(Optional<Double> value) {
      return new SealEntry(value, this.floor, this.ratio);
   }

   public SealEntry withFloor(Optional<Double> value) {
      return new SealEntry(this.ceiling, value, this.ratio);
   }

   public SealEntry withRatio(Optional<Double> value) {
      return new SealEntry(this.ceiling, this.floor, value);
   }

   public Optional<Double> effectiveCeiling(double unsealed) {
      Optional<Double> fromRatio = this.ratio.map(r -> unsealed * r);
      if (this.ceiling.isEmpty()) {
         return fromRatio;
      } else {
         return fromRatio.isEmpty() ? this.ceiling : Optional.of(Math.min(this.ceiling.get(), fromRatio.get()));
      }
   }
}
