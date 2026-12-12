package net.wbmjunior.charmofsealing.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;

/** A hand as one boolean on the wire (true = main hand), as in 2.0.3. */
final class Hands {
    static final StreamCodec<ByteBuf, InteractionHand> STREAM_CODEC = StreamCodec.of(
            (buf, hand) -> buf.writeBoolean(hand == InteractionHand.MAIN_HAND),
            buf -> buf.readBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);

    private Hands() {}
}
