package net.wbmjunior.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Everything a charm carries: the seals by attribute id and whether the charm is switched on. It is
 * stored on the item as the {@code charmofsealing:seal_profile} data component, the same id and
 * layout as 2.0.3, so charms from older worlds keep their seals.
 */
public record SealProfile(Map<ResourceLocation, SealEntry> seals, boolean active) {
    public static final SealProfile EMPTY = new SealProfile(Map.of(), false);
    /** The most seals a player may save at once. A charm made by a command can hold more and must still reach its owner. */
    public static final int MAX_SEALS = 512;
    public static final Codec<SealProfile> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, SealEntry.CODEC).fieldOf("seals").forGetter(SealProfile::seals),
            Codec.BOOL.optionalFieldOf("active", false).forGetter(SealProfile::active)
    ).apply(i, (seals, active) -> new SealProfile(AttributeIds.upgradeKeys(seals), active)));
    public static final StreamCodec<ByteBuf, SealProfile> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, SealEntry.STREAM_CODEC), SealProfile::seals,
            ByteBufCodecs.BOOL, SealProfile::active,
            SealProfile::new);

    public SealProfile {
        seals = Map.copyOf(seals);
    }

    public SealEntry entry(ResourceLocation attribute) {
        return seals.getOrDefault(attribute, SealEntry.EMPTY);
    }

    public Optional<Double> ceiling(ResourceLocation attribute) {
        return entry(attribute).ceiling();
    }

    public Optional<Double> floor(ResourceLocation attribute) {
        return entry(attribute).floor();
    }

    public SealProfile withActive(boolean value) {
        return new SealProfile(seals, value);
    }

    public SealProfile withSeals(Map<ResourceLocation, SealEntry> value) {
        Map<ResourceLocation, SealEntry> copy = new HashMap<>();
        value.forEach((id, entry) -> {
            if (!entry.isEmpty()) copy.put(id, entry);
        });
        return new SealProfile(copy, active);
    }

    /**
     * Several switched-on charms as one: every stat any of them seals, at the strictest limit among
     * them. Switched on when the list isn't empty.
     */
    public static SealProfile combine(List<SealProfile> profiles) {
        if (profiles.isEmpty()) return EMPTY;
        if (profiles.size() == 1) return profiles.get(0).withActive(true);
        Map<ResourceLocation, SealEntry> merged = new HashMap<>();
        for (SealProfile profile : profiles) {
            profile.seals().forEach((id, entry) -> merged.merge(id, entry, SealEntry::strictest));
        }
        return new SealProfile(merged, true);
    }

    public boolean hasSeals() {
        return !seals.isEmpty();
    }
}
