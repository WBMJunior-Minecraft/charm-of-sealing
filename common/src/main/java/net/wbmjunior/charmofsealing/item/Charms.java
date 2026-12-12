package net.wbmjunior.charmofsealing.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.config.SealRules;

import java.util.Optional;
import java.util.function.Predicate;

/** Finds a player's charm: the main inventory and hotbar first, then the off hand, then Curios slots. */
public final class Charms {
    private Charms() {}

    /** Any charm the player carries, wherever it is. */
    public static Optional<ItemStack> find(Player player) {
        return find(player, stack -> true, false);
    }

    /**
     * The first switched-on charm in a place where charms work. That one's seals apply. With the
     * config's charmWorksFrom set to "charm_slot", only the Curios charm slot counts, or the off hand
     * when Curios isn't installed.
     */
    public static Optional<ItemStack> findActive(Player player) {
        return find(player, CharmOfSealingItem::isActive, SealRules.of(player).charmSlotOnly());
    }

    private static Optional<ItemStack> find(Player player, Predicate<ItemStack> filter, boolean charmSlotOnly) {
        boolean curios = CuriosAccess.available();
        if (!charmSlotOnly) {
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) return Optional.of(stack);
            }
        }
        if (!charmSlotOnly || !curios) {
            ItemStack offhand = player.getOffhandItem();
            if (CharmOfSealingItem.isCharm(offhand) && filter.test(offhand)) return Optional.of(offhand);
        }
        for (CuriosAccess.SlotRef slot : CuriosAccess.slots(player)) {
            if (charmSlotOnly && !slot.type().equals("charm")) continue;
            ItemStack stack = slot.get();
            if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) return Optional.of(stack);
        }
        return Optional.empty();
    }
}
