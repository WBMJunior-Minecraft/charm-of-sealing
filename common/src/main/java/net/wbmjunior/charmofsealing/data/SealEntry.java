package net.wbmjunior.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * One sealed attribute: a ceiling (a fixed value), a ratio (a share of the unsealed value) and,
 * from charms made before 2.0, a floor. Any of the three may be missing.
 */
public record SealEntry(Optional<Double> ceiling, Optional<Double> floor, Optional<Double> ratio) {
    public static final SealEntry EMPTY = new SealEntry(Optional.empty(), Optional.empty(), Optional.empty());
    /** Values closer than this count as equal. */
    public static final double EPSILON = 1.0E-9;
    public static final double MIN_RATIO = 0.01;
    public static final double MAX_RATIO = 1.0;
    public static final Codec<SealEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.optionalFieldOf("ceiling").forGetter(SealEntry::ceiling),
            Codec.DOUBLE.optionalFieldOf("floor").forGetter(SealEntry::floor),
            Codec.DOUBLE.optionalFieldOf("ratio").forGetter(SealEntry::ratio)
    ).apply(i, SealEntry::new));
    public static final StreamCodec<ByteBuf, SealEntry> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ByteBufCodecs.DOUBLE), SealEntry::ceiling,
            ByteBufCodecs.optional(ByteBufCodecs.DOUBLE), SealEntry::floor,
            ByteBufCodecs.optional(ByteBufCodecs.DOUBLE), SealEntry::ratio,
            SealEntry::new);

    public SealEntry(Optional<Double> ceiling, Optional<Double> floor) {
        this(ceiling, floor, Optional.empty());
    }

    public static SealEntry ofCeiling(double value) {
        return new SealEntry(Optional.of(value), Optional.empty(), Optional.empty());
    }

    public static SealEntry ofRatio(double value) {
        return new SealEntry(Optional.empty(), Optional.empty(), Optional.of(value));
    }

    public static SealEntry ofFloor(double value) {
        return new SealEntry(Optional.empty(), Optional.of(value), Optional.empty());
    }

    public boolean isEmpty() {
        return ceiling.isEmpty() && floor.isEmpty() && ratio.isEmpty();
    }

    public SealEntry withCeiling(Optional<Double> value) {
        return new SealEntry(value, floor, ratio);
    }

    public SealEntry withFloor(Optional<Double> value) {
        return new SealEntry(ceiling, value, ratio);
    }

    public SealEntry withRatio(Optional<Double> value) {
        return new SealEntry(ceiling, floor, value);
    }

    /**
     * This seal and another on the same stat taken together: the lower ceiling, the lower percentage and
     * the higher floor, so each charm's limit still holds.
     */
    public SealEntry strictest(SealEntry other) {
        return new SealEntry(lower(ceiling, other.ceiling), higher(floor, other.floor), lower(ratio, other.ratio));
    }

    private static Optional<Double> lower(Optional<Double> a, Optional<Double> b) {
        if (a.isEmpty()) return b;
        return b.isEmpty() ? a : Optional.of(Math.min(a.get(), b.get()));
    }

    private static Optional<Double> higher(Optional<Double> a, Optional<Double> b) {
        if (a.isEmpty()) return b;
        return b.isEmpty() ? a : Optional.of(Math.max(a.get(), b.get()));
    }

    /**
     * Where this seal moves an attribute whose value without the charm is {@code unsealed}, or empty when the
     * value is already within the limits. A floor above the ceiling only lifts the value as far as the ceiling.
     */
    public Optional<Double> target(double unsealed) {
        Optional<Double> cap = effectiveCeiling(unsealed);
        if (cap.isPresent() && unsealed > cap.get() + EPSILON) return cap;
        Optional<Double> lift = floor.map(f -> cap.isPresent() ? Math.min(f, cap.get()) : f);
        return lift.isPresent() && unsealed < lift.get() - EPSILON ? lift : Optional.empty();
    }

    /** The lowest ceiling that applies to an attribute whose value without the charm is {@code unsealed}. */
    public Optional<Double> effectiveCeiling(double unsealed) {
        Optional<Double> fromRatio = ratio.map(r -> unsealed * r);
        if (ceiling.isEmpty()) return fromRatio;
        return fromRatio.isEmpty() ? ceiling : Optional.of(Math.min(ceiling.get(), fromRatio.get()));
    }
}
