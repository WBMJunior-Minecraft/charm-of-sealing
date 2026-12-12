package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/** Everything the mod registers on NeoForge. The ids match 2.0.3, so old worlds keep their charms. */
final class ModRegistries {
    private ModRegistries() {}

    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CharmOfSealing.MOD_ID);
    static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CharmOfSealing.MOD_ID);
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, CharmOfSealing.MOD_ID);
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, CharmOfSealing.MOD_ID);

    static final DeferredItem<CharmOfSealingItem> CHARM =
            ITEMS.registerItem(CharmOfSealing.CHARM_NAME, CharmOfSealingItem::new, new Item.Properties().stacksTo(1));
    static final DeferredHolder<DataComponentType<?>, DataComponentType<SealProfile>> SEAL_PROFILE =
            COMPONENTS.registerComponentType(CharmOfSealing.SEAL_PROFILE_NAME,
                    builder -> builder.persistent(SealProfile.CODEC).networkSynchronized(SealProfile.STREAM_CODEC));
    static final DeferredHolder<MenuType<?>, MenuType<SealingMenu>> MENU =
            MENUS.register(CharmOfSealing.MENU_NAME, () -> new MenuType<>(SealingMenu::new, FeatureFlags.VANILLA_SET));
    /** The per-player caps 2.0.3 kept. Only read once, to move them onto the player's charm. */
    static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerSealingData>> LEGACY_DATA =
            ATTACHMENTS.register(CharmOfSealing.LEGACY_DATA_NAME,
                    () -> AttachmentType.builder(() -> new PlayerSealingData()).serialize(PlayerSealingData.CODEC).build());

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        MENUS.register(modBus);
        ATTACHMENTS.register(modBus);
    }
}
