package net.wbmjunior.charmofsealing.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;

import java.util.Optional;
import java.util.function.Predicate;

/** Finds a player's charm: the main inventory and hotbar first, then the off hand, then Curios slots. */
public final class Charms {
    private Charms() {}

    public static Optional<ItemStack> find(Player player) {
        return find(player, stack -> true);
    }

    /** The first switched-on charm. That one's seals apply. */
    public static Optional<ItemStack> findActive(Player player) {
        return find(player, CharmOfSealingItem::isActive);
    }

    private static Optional<ItemStack> find(Player player, Predicate<ItemStack> filter) {
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) return Optional.of(stack);
        }
        ItemStack offhand = player.getOffhandItem();
        if (CharmOfSealingItem.isCharm(offhand) && filter.test(offhand)) return Optional.of(offhand);
        for (CuriosAccess.SlotRef slot : CuriosAccess.slots(player)) {
            ItemStack stack = slot.get();
            if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) return Optional.of(stack);
        }
        return Optional.empty();
    }
}
