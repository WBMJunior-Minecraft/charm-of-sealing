package net.wbmjunior.charmofsealing.menu;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;

/**
 * The open settings screen of a charm held in one hand. It has no slots; the screen reads the charm
 * from the hand and sends its changes back as payloads.
 */
public class SealingMenu extends AbstractContainerMenu {
    private final Player player;
    private final InteractionHand hand;

    /** On the server, for the hand the charm was used from. */
    public SealingMenu(int containerId, Inventory inventory, InteractionHand hand) {
        super(CharmOfSealing.menu.get(), containerId);
        this.player = inventory.player;
        this.hand = hand;
    }

    /**
     * On the client. A charm opens from the main hand whenever the main hand holds one (the game tries
     * the main hand first), so the hand is the main hand when it holds a charm, else the off hand.
     */
    public SealingMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, CharmOfSealingItem.isCharm(inventory.player.getMainHandItem())
                ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    public InteractionHand hand() {
        return hand;
    }

    public ItemStack charm() {
        return player.getItemInHand(hand);
    }

    public SealProfile profile() {
        return CharmOfSealingItem.profile(charm());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return CharmOfSealingItem.isCharm(player.getItemInHand(hand));
    }
}
