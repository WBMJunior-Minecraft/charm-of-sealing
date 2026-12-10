package com.charmofsealing.data;

import com.charmofsealing.ModAttachments;
import com.charmofsealing.ModComponents;
import com.charmofsealing.ModItems;
import com.charmofsealing.compat.CuriosCompat;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;

@EventBusSubscriber(
   modid = "charmofsealing"
)
public final class LegacyMigration {
   private static final String LEGACY_ACTIVE_TAG = "Sealing_Active";

   @SubscribeEvent
   public static void onLogin(PlayerLoggedInEvent event) {
      Player player = event.getEntity();
      PlayerSealingData legacy = (PlayerSealingData)player.getData(ModAttachments.SEALING_DATA);
      if (!legacy.isEmpty()) {
         Optional<ItemStack> charm = findCharm(player);
         if (!charm.isEmpty()) {
            ItemStack stack = charm.get();
            SealProfile profile = (SealProfile)stack.getOrDefault((DataComponentType)ModComponents.SEAL_PROFILE.get(), SealProfile.EMPTY);
            Map<LegacyMigration.ResourceLocationKey, Boolean> unused = new HashMap<>();
            Map<ResourceLocation, SealEntry> merged = new HashMap<>(profile.seals());
            legacy.caps()
               .forEach(
                  (id, cap) -> merged.merge(
                     id, new SealEntry(Optional.of(cap), Optional.empty()), (existing, fresh) -> (SealEntry)(existing.ceiling().isPresent() ? existing : fresh)
                  )
               );
            boolean active = legacy.caps().isEmpty() ? profile.active() : readLegacyActive(stack, profile.active());
            stack.set((DataComponentType)ModComponents.SEAL_PROFILE.get(), profile.withSeals(merged).withActive(active));
            player.setData(ModAttachments.SEALING_DATA, new PlayerSealingData());
            unused.clear();
         }
      }
   }

   private static boolean readLegacyActive(ItemStack stack, boolean fallback) {
      CustomData custom = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
      if (custom == null) {
         return fallback;
      } else {
         CompoundTag tag = custom.copyTag();
         return tag.contains("Sealing_Active") ? tag.getBoolean("Sealing_Active") : fallback;
      }
   }

   private static Optional<ItemStack> findCharm(Player player) {
      for (ItemStack stack : player.getInventory().items) {
         if (stack.is((Item)ModItems.CHARM_OF_SEALING.get())) {
            return Optional.of(stack);
         }
      }

      return CuriosCompat.findCharm(player);
   }

   private LegacyMigration() {
   }

   private record ResourceLocationKey(String value) {
   }
}
