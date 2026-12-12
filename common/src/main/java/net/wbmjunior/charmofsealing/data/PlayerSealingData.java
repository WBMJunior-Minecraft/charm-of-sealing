package net.wbmjunior.charmofsealing.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * The per-player caps that versions before 2.0 kept on the player instead of the charm. Only
 * {@link LegacyMigration} reads it, to move old caps onto the player's charm. Stored as the player
 * attachment {@code charmofsealing:sealing_data}, as before.
 */
public record PlayerSealingData(Map<ResourceLocation, Double> caps) {
    public static final MapCodec<PlayerSealingData> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.DOUBLE).fieldOf("caps").forGetter(PlayerSealingData::caps)
    ).apply(i, caps -> new PlayerSealingData(AttributeIds.upgradeKeys(caps))));
    public static final Codec<PlayerSealingData> CODEC = MAP_CODEC.codec();

    public PlayerSealingData {
        caps = Map.copyOf(caps);
    }

    public PlayerSealingData() {
        this(Map.of());
    }

    public boolean isEmpty() {
        return caps.isEmpty();
    }
}
