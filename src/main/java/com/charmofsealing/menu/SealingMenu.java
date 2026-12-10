package com.charmofsealing.menu;

import com.charmofsealing.ModItems;
import com.charmofsealing.ModMenus;
import com.charmofsealing.data.SealProfile;
import com.charmofsealing.item.CharmOfSealingItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class SealingMenu extends AbstractContainerMenu {
   private final Player player;
   private final InteractionHand hand;

   public SealingMenu(int containerId, Player player, InteractionHand hand) {
      super((MenuType)ModMenus.SEALING_MENU.get(), containerId);
      this.player = player;
      this.hand = hand;
   }

   public static SealingMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
      InteractionHand hand = (InteractionHand)buf.readEnum(InteractionHand.class);
      return new SealingMenu(containerId, inventory.player, hand);
   }

   public InteractionHand hand() {
      return this.hand;
   }

   public ItemStack charm() {
      return this.player.getItemInHand(this.hand);
   }

   public SealProfile profile() {
      return CharmOfSealingItem.profile(this.charm());
   }

   public ItemStack quickMoveStack(Player player, int index) {
      return ItemStack.EMPTY;
   }

   public boolean stillValid(Player player) {
      return player.getItemInHand(this.hand).is((Item)ModItems.CHARM_OF_SEALING.get());
   }
}
