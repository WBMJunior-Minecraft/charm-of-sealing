package net.wbmjunior.charmofsealing.item;

import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.seal.CapabilitySeal;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;
import net.wbmjunior.charmofsealing.seal.SealText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            openMenu(serverPlayer, hand);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
    }

    public static void openMenu(ServerPlayer player, InteractionHand hand) {
        CharmOfSealing.sendRules(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SealingMenu(id, inventory, hand),
                Component.translatable("charmofsealing.menu.title")));
        if (player.containerMenu instanceof SealingMenu menu) menu.sendHiddenStats();
    }

    /** How many seal lines the tooltip shows before it asks for Shift. */
    public static final int TOOLTIP_LINES = 4;

    /**
     * On or off, then what the charm seals in plain words: whole abilities first ("Swimming: sealed"),
     * then each stat with its limit ("Movement Speed: at most 0.1"). Long lists are cut to a few lines
     * with a line saying to hold Shift for the rest.
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        tooltipLines(stack, lines::add);
    }

    private static void tooltipLines(ItemStack stack, Consumer<Component> tooltip) {
        SealProfile profile = profile(stack);
        tooltip.accept(profile.active()
                ? Component.translatable("charmofsealing.tooltip.on").withStyle(ChatFormatting.GREEN)
                : Component.translatable("charmofsealing.tooltip.off").withStyle(ChatFormatting.GRAY));
        List<Component> lines = sealLines(profile);
        if (lines.isEmpty()) {
            tooltip.accept(Component.translatable("charmofsealing.tooltip.empty").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            boolean all = lines.size() <= TOOLTIP_LINES + 1 || CharmOfSealing.shiftDown.getAsBoolean();
            int shown = all ? lines.size() : TOOLTIP_LINES;
            for (int i = 0; i < shown; i++) tooltip.accept(lines.get(i));
            if (!all) {
                tooltip.accept(Component.translatable("charmofsealing.tooltip.shift", lines.size()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
        tooltip.accept(Component.translatable("charmofsealing.tooltip.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** The tooltip's seal lines, abilities first, then stats by name. */
    public static List<Component> sealLines(SealProfile profile) {
        List<Component> out = new ArrayList<>();
        for (CapabilitySeal preset : SealDefinitions.sealedIn(profile, SealRules.DEFAULT)) {
            out.add(Component.translatable("charmofsealing.rule.line", preset.label(), Component.translatable("charmofsealing.rule.sealed"))
                    .withStyle(ChatFormatting.GOLD));
        }
        List<Map.Entry<ResourceLocation, SealEntry>> seals = new ArrayList<>(profile.seals().entrySet());
        seals.sort(Comparator.comparing(e -> SealText.statName(e.getKey()).getString()));
        for (Map.Entry<ResourceLocation, SealEntry> e : seals) {
            out.add(SealText.line(e.getKey(), e.getValue()).copy().withStyle(ChatFormatting.GRAY));
        }
        return out;
    }
}
