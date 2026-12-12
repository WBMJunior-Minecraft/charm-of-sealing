package net.wbmjunior.charmofsealing.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;

/** Client to server: switch the charm in this hand on or off. */
public record ToggleCharmPayload(InteractionHand hand) implements CustomPacketPayload {
    public static final Type<ToggleCharmPayload> TYPE = new Type<>(CharmOfSealing.id("toggle_charm"));
    public static final StreamCodec<ByteBuf, ToggleCharmPayload> STREAM_CODEC =
            Hands.STREAM_CODEC.map(ToggleCharmPayload::new, ToggleCharmPayload::hand);

    @Override
    public Type<ToggleCharmPayload> type() {
        return TYPE;
    }

    /** Runs on the server thread. */
    public static void handle(ToggleCharmPayload payload, ServerPlayer player) {
        ItemStack stack = player.getItemInHand(payload.hand());
        if (!CharmOfSealingItem.isCharm(stack)) return;
        SealProfile profile = CharmOfSealingItem.profile(stack);
        SealProfile toggled = profile.withActive(!profile.active());
        CharmOfSealingItem.setProfile(stack, toggled);
        CharmOfSealing.sendCharmState(player, payload.hand(), toggled);
    }
}
