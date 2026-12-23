package net.wbmjunior.charmofsealing.config;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.wbmjunior.charmofsealing.data.AttributeIds;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The server's rules for charms: where a charm works, whether floors may be set, and which stats can't
 * be sealed. The server reads them from its config file and enforces them; each player gets a copy when
 * they open a charm, so the screen shows the same rules.
 */
public record SealRules(boolean charmSlotOnly, boolean allowFloors, Set<Identifier> unsealable) {
    public static final SealRules DEFAULT = new SealRules(false, false, Set.of());
    public static final StreamCodec<ByteBuf, SealRules> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SealRules::charmSlotOnly,
            ByteBufCodecs.BOOL, SealRules::allowFloors,
            Identifier.STREAM_CODEC.apply(ByteBufCodecs.list()), r -> List.<Identifier>copyOf(r.unsealable()),
            (slot, floors, ids) -> new SealRules(slot, floors, new LinkedHashSet<>(ids)));

    /** The copy the server last sent to this client. Only the client reads it. */
    private static volatile SealRules client = DEFAULT;

    public SealRules {
        // A config from before 1.21.2 may name stats the old way, like minecraft:generic.max_health.
        unsealable = unsealable.stream().map(AttributeIds::upgrade).collect(Collectors.toUnmodifiableSet());
    }

    /** The rules the server enforces, from its config file. */
    public static SealRules server() {
        return CharmConfig.get().rules();
    }

    /** The rules as the client knows them. */
    public static SealRules client() {
        return client;
    }

    public static void setClient(SealRules rules) {
        client = rules;
    }

    /** The server's rules on the server, the server's copy on a client. */
    public static SealRules of(Player player) {
        return player.level().isClientSide() ? client : server();
    }

    public boolean canSeal(Identifier stat) {
        return !unsealable.contains(stat);
    }
}
