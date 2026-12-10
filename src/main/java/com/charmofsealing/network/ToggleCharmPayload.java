package com.charmofsealing.network;

import com.charmofsealing.ModItems;
import com.charmofsealing.data.SealProfile;
import com.charmofsealing.item.CharmOfSealingItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ToggleCharmPayload(InteractionHand hand) implements CustomPacketPayload {
   public static final Type<ToggleCharmPayload> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("charmofsealing", "toggle_charm"));
   public static final StreamCodec<RegistryFriendlyByteBuf, ToggleCharmPayload> STREAM_CODEC = StreamCodec.of(
      (buf, payload) -> buf.writeBoolean(payload.hand() == InteractionHand.MAIN_HAND),
      buf -> new ToggleCharmPayload(buf.readBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND)
   );

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(ToggleCharmPayload payload, IPayloadContext context) {
      context.enqueueWork(() -> {
         ItemStack stack = context.player().getItemInHand(payload.hand());
         if (stack.is((Item)ModItems.CHARM_OF_SEALING.get())) {
            SealProfile profile = CharmOfSealingItem.profile(stack);
            CharmOfSealingItem.setProfile(stack, profile.withActive(!profile.active()));
         }
      });
   }
}
