package net.wbmjunior.charmofsealing.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.config.SealRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/** Finds a player's charms: the main inventory and hotbar first, then the off hand, then Curios slots. */
public final class Charms {
    private Charms() {}

    /** Any charm the player carries, wherever it is. */
    public static Optional<ItemStack> find(Player player) {
        return find(player, stack -> true, false);
    }

    /** The first charm the player carries that this accepts, wherever it is. */
    public static Optional<ItemStack> find(Player player, Predicate<ItemStack> filter) {
        return find(player, filter, false);
    }

    /**
     * Every switched-on charm in a place where charms work. All of their seals apply together, the
     * strictest limit winning for each stat. With the config's charmWorksFrom set to "charm_slot", only
     * the Curios charm slot counts, or the off hand when Curios isn't installed.
     */
    public static List<ItemStack> findAllActive(Player player) {
        List<ItemStack> found = new ArrayList<>();
        collect(player, CharmOfSealingItem::isActive, SealRules.of(player).charmSlotOnly(), found, false);
        return found;
    }

    private static Optional<ItemStack> find(Player player, Predicate<ItemStack> filter, boolean charmSlotOnly) {
        List<ItemStack> found = new ArrayList<>(1);
        collect(player, filter, charmSlotOnly, found, true);
        return found.stream().findFirst();
    }

    private static void collect(Player player, Predicate<ItemStack> filter, boolean charmSlotOnly, List<ItemStack> found, boolean firstOnly) {
        boolean curios = CuriosAccess.available();
        if (!charmSlotOnly) {
            for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
                if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) {
                    found.add(stack);
                    if (firstOnly) return;
                }
            }
        }
        if (!charmSlotOnly || !curios) {
            ItemStack offhand = player.getOffhandItem();
            if (CharmOfSealingItem.isCharm(offhand) && filter.test(offhand)) {
                found.add(offhand);
                if (firstOnly) return;
            }
        }
        for (CuriosAccess.SlotRef slot : CuriosAccess.slots(player)) {
            if (charmSlotOnly && !slot.type().equals("charm")) continue;
            ItemStack stack = slot.get();
            if (CharmOfSealingItem.isCharm(stack) && filter.test(stack)) {
                found.add(stack);
                if (firstOnly) return;
            }
        }
    }
}
