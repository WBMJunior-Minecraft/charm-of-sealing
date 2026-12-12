package net.wbmjunior.charmofsealing.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;

/**
 * Server to client: the charm in this hand now holds this profile. Sent after the server switches a charm
 * on or off or saves its seals. The charm screen's menu has no slots, so while it is open the game sends
 * no inventory updates; without this the screen would show the old state until it was closed.
 */
public record CharmStatePayload(InteractionHand hand, SealProfile profile) implements CustomPacketPayload {
    public static final Type<CharmStatePayload> TYPE = new Type<>(CharmOfSealing.id("charm_state"));
    public static final StreamCodec<ByteBuf, CharmStatePayload> STREAM_CODEC = StreamCodec.composite(
            Hands.STREAM_CODEC, CharmStatePayload::hand,
            SealProfile.STREAM_CODEC, CharmStatePayload::profile,
            CharmStatePayload::new);

    @Override
    public Type<CharmStatePayload> type() {
        return TYPE;
    }

    /** Runs on the client thread with the client's own player. */
    public static void handle(CharmStatePayload payload, Player player) {
        if (player == null) return;
        ItemStack stack = player.getItemInHand(payload.hand());
        if (CharmOfSealingItem.isCharm(stack)) CharmOfSealingItem.setProfile(stack, payload.profile());
    }
}
