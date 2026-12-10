package com.charmofsealing.network;

import com.charmofsealing.ModItems;
import com.charmofsealing.data.SealEntry;
import com.charmofsealing.item.CharmOfSealingItem;
import com.charmofsealing.seal.AttributeCatalog;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateSealsPayload(InteractionHand hand, Map<ResourceLocation, SealEntry> seals) implements CustomPacketPayload {
   public static final Type<UpdateSealsPayload> TYPE = new Type(ResourceLocation.fromNamespaceAndPath("charmofsealing", "update_caps"));
   public static final StreamCodec<RegistryFriendlyByteBuf, UpdateSealsPayload> STREAM_CODEC = StreamCodec.composite(
      handCodec(),
      UpdateSealsPayload::hand,
      ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, SealEntry.STREAM_CODEC, 512),
      UpdateSealsPayload::seals,
      UpdateSealsPayload::new
   );

   private static StreamCodec<RegistryFriendlyByteBuf, InteractionHand> handCodec() {
      return StreamCodec.of(
         (buf, hand) -> buf.writeBoolean(hand == InteractionHand.MAIN_HAND), buf -> buf.readBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND
      );
   }

   public Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(UpdateSealsPayload payload, IPayloadContext context) {
      context.enqueueWork(
         () -> {
            Player player = context.player();
            ItemStack stack = player.getItemInHand(payload.hand());
            if (stack.is((Item)ModItems.CHARM_OF_SEALING.get())) {
               Set<ResourceLocation> legal = new HashSet<>();
               Map<ResourceLocation, AttributeCatalog.Entry> byId = new HashMap<>();

               for (AttributeCatalog.Entry entry : AttributeCatalog.forPlayer(player)) {
                  legal.add(entry.id());
                  byId.put(entry.id(), entry);
               }

               Map<ResourceLocation, SealEntry> clean = new HashMap<>();
               payload.seals()
                  .forEach(
                     (id, seal) -> {
                        if (legal.contains(id) && !seal.isEmpty() && BuiltInRegistries.ATTRIBUTE.containsKey(id)) {
                           AttributeCatalog.Entry meta = byId.get(id);
                           SealEntry cleaned = new SealEntry(
                              seal.ceiling().map(v -> clamp(v, meta)),
                              seal.floor().map(v -> clamp(v, meta)),
                              seal.ratio().filter(Double::isFinite).map(r -> Math.max(0.01, Math.min(1.0, r)))
                           );
                           if (!cleaned.isEmpty()) {
                              clean.put(id, cleaned);
                           }
                        }
                     }
                  );
               CharmOfSealingItem.setProfile(stack, CharmOfSealingItem.profile(stack).withSeals(clean));
            }
         }
      );
   }

   private static double clamp(double value, AttributeCatalog.Entry meta) {
      return Math.max(meta.min(), Math.min(meta.max(), value));
   }
}
