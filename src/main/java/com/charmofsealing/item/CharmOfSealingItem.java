package com.charmofsealing.item;

import com.charmofsealing.ModComponents;
import com.charmofsealing.data.SealProfile;
import com.charmofsealing.menu.SealingMenu;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.level.Level;

public class CharmOfSealingItem extends Item {
   public CharmOfSealingItem(Properties properties) {
      super(properties);
   }

   public static SealProfile profile(ItemStack stack) {
      return (SealProfile)stack.getOrDefault((DataComponentType)ModComponents.SEAL_PROFILE.get(), SealProfile.EMPTY);
   }

   public static void setProfile(ItemStack stack, SealProfile profile) {
      stack.set((DataComponentType)ModComponents.SEAL_PROFILE.get(), profile);
   }

   public static boolean isActive(ItemStack stack) {
      return profile(stack).active();
   }

   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
         MenuProvider provider = new SimpleMenuProvider((id, inv, p) -> new SealingMenu(id, p, hand), Component.translatable("charmofsealing.menu.title"));
         serverPlayer.openMenu(provider, buf -> buf.writeEnum(hand));
      }

      return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
   }

   public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      SealProfile profile = profile(stack);
      tooltip.add(
         profile.active()
            ? Component.translatable("charmofsealing.tooltip.active").withStyle(ChatFormatting.GREEN)
            : Component.translatable("charmofsealing.tooltip.inactive").withStyle(ChatFormatting.GRAY)
      );
      tooltip.add(Component.translatable("charmofsealing.tooltip.count", new Object[]{profile.seals().size()}).withStyle(ChatFormatting.DARK_GRAY));
      tooltip.add(Component.translatable("charmofsealing.tooltip.hint").withStyle(ChatFormatting.DARK_GRAY));
   }
}
