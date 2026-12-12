package net.wbmjunior.charmofsealing.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.seal.AttributeCatalog;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Client to server: replace every seal on the charm in this hand. The server checks each value. */
public record UpdateSealsPayload(InteractionHand hand, Map<ResourceLocation, SealEntry> seals) implements CustomPacketPayload {
    public static final Type<UpdateSealsPayload> TYPE = new Type<>(CharmOfSealing.id("update_caps"));
    public static final StreamCodec<ByteBuf, UpdateSealsPayload> STREAM_CODEC = StreamCodec.composite(
            Hands.STREAM_CODEC, UpdateSealsPayload::hand,
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, SealEntry.STREAM_CODEC, SealProfile.MAX_SEALS), UpdateSealsPayload::seals,
            UpdateSealsPayload::new);

    @Override
    public Type<UpdateSealsPayload> type() {
        return TYPE;
    }

    /**
     * Runs on the server thread. Drops unknown attributes and the ones the config says can't be sealed,
     * clamps values to each attribute's range, and drops new or changed floors unless the config allows them
     * (a floor already on the charm from an older version is kept as it is).
     */
    public static void handle(UpdateSealsPayload payload, ServerPlayer player) {
        ItemStack stack = player.getItemInHand(payload.hand());
        if (!CharmOfSealingItem.isCharm(stack)) return;
        SealRules rules = SealRules.server();
        SealProfile before = CharmOfSealingItem.profile(stack);
        Map<ResourceLocation, AttributeCatalog.Entry> legal = new HashMap<>();
        for (AttributeCatalog.Entry entry : AttributeCatalog.forPlayer(player)) {
            legal.put(entry.id(), entry);
        }
        Map<ResourceLocation, SealEntry> clean = new HashMap<>();
        payload.seals().forEach((id, seal) -> {
            AttributeCatalog.Entry meta = legal.get(id);
            if (meta == null || seal.isEmpty()) return;
            Optional<Double> floor = seal.floor().filter(Double::isFinite).map(v -> clamp(v, meta));
            if (!rules.allowFloors() && !floor.equals(before.floor(id))) floor = Optional.empty();
            SealEntry cleaned = new SealEntry(
                    seal.ceiling().filter(Double::isFinite).map(v -> clamp(v, meta)),
                    floor,
                    seal.ratio().filter(Double::isFinite).map(r -> Math.max(SealEntry.MIN_RATIO, Math.min(SealEntry.MAX_RATIO, r))));
            if (!cleaned.isEmpty()) clean.put(id, cleaned);
        });
        SealProfile after = before.withSeals(clean);
        CharmOfSealingItem.setProfile(stack, after);
        CharmOfSealing.sendCharmState(player, payload.hand(), after);
    }

    private static double clamp(double value, AttributeCatalog.Entry meta) {
        return Math.max(meta.min(), Math.min(meta.max(), value));
    }
}
