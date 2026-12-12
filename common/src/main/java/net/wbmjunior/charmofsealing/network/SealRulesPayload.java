package net.wbmjunior.charmofsealing.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.SealRules;

/** Server to client: the server's charm rules, sent when a player opens a charm and when the config is reloaded. */
public record SealRulesPayload(SealRules rules) implements CustomPacketPayload {
    public static final Type<SealRulesPayload> TYPE = new Type<>(CharmOfSealing.id("seal_rules"));
    public static final StreamCodec<ByteBuf, SealRulesPayload> STREAM_CODEC =
            SealRules.STREAM_CODEC.map(SealRulesPayload::new, SealRulesPayload::rules);

    @Override
    public Type<SealRulesPayload> type() {
        return TYPE;
    }

    /** Runs on the client thread. Touches no client classes, so it can live in common code. */
    public static void handle(SealRulesPayload payload) {
        SealRules.setClient(payload.rules());
    }
}
