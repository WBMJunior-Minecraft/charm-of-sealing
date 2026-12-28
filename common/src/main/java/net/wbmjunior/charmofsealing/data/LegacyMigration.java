package net.wbmjunior.charmofsealing.data;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.item.Charms;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Versions before 2.0 kept caps on the player and the on/off switch in the charm's custom data. When
 * such a player joins with a charm, the old caps move onto the charm as ceilings (seals already on the
 * charm win) and the old switch carries over. The player's old data is then cleared.
 */
public final class LegacyMigration {
    public static final String LEGACY_ACTIVE_TAG = "Sealing_Active";

    private LegacyMigration() {}

    public static void onLogin(Player player) {
        if (CharmOfSealing.platform == null) return;
        Optional<PlayerSealingData> data = CharmOfSealing.platform.legacyData(player);
        if (data.isEmpty() || data.get().isEmpty()) return;
        // Any charm that was on put the caps in force, so they go onto that one when there are several.
        Optional<ItemStack> charm = Charms.find(player, stack -> readLegacyActive(stack, CharmOfSealingItem.isActive(stack)))
                .or(() -> Charms.find(player));
        if (charm.isEmpty()) return;
        PlayerSealingData legacy = data.get();
        ItemStack stack = charm.get();
        SealProfile profile = CharmOfSealingItem.profile(stack);
        Map<ResourceLocation, SealEntry> merged = new HashMap<>(profile.seals());
        legacy.caps().forEach((id, cap) -> merged.merge(AttributeIds.upgrade(id), SealEntry.ofCeiling(cap),
                (existing, fresh) -> existing.ceiling().isPresent() ? existing : existing.withCeiling(fresh.ceiling())));
        boolean active = readLegacyActive(stack, profile.active());
        CharmOfSealingItem.setProfile(stack, profile.withSeals(merged).withActive(active));
        CharmOfSealing.platform.clearLegacyData(player);
        CharmOfSealing.LOG.info("Moved {} old seal(s) from {} onto their charm", legacy.caps().size(), player.getName().getString());
    }

    private static boolean readLegacyActive(ItemStack stack, boolean fallback) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return fallback;
        CompoundTag tag = custom.copyTag();
        return tag.contains(LEGACY_ACTIVE_TAG) ? tag.getBoolean(LEGACY_ACTIVE_TAG) : fallback;
    }
}
