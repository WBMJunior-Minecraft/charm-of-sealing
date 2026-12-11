package net.wbmjunior.charmofsealing.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

import java.util.function.Consumer;

public class CharmOfSealingItem extends Item {
    public CharmOfSealingItem(Properties properties) {
        super(properties);
    }

    public static boolean isCharm(ItemStack stack) {
        return !stack.isEmpty() && stack.is(CharmOfSealing.charm.get());
    }

    public static SealProfile profile(ItemStack stack) {
        return stack.getOrDefault(CharmOfSealing.sealProfile.get(), SealProfile.EMPTY);
    }

    public static void setProfile(ItemStack stack, SealProfile profile) {
        stack.set(CharmOfSealing.sealProfile.get(), profile);
    }

    public static boolean isActive(ItemStack stack) {
        return profile(stack).active();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            openMenu(serverPlayer, hand);
        }
        return InteractionResult.SUCCESS;
    }

    public static void openMenu(ServerPlayer player, InteractionHand hand) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SealingMenu(id, inventory, hand),
                Component.translatable("charmofsealing.menu.title")));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        SealProfile profile = profile(stack);
        tooltip.accept(profile.active()
                ? Component.translatable("charmofsealing.tooltip.active").withStyle(ChatFormatting.GREEN)
                : Component.translatable("charmofsealing.tooltip.inactive").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("charmofsealing.tooltip.count", profile.seals().size()).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("charmofsealing.tooltip.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
