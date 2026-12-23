package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens.ScreenConstructor;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/**
 * Ties the menu to its screen. This copy is for 26.4 and later, where screens live in a client registry.
 * It uses the plain DeferredRegister, because NeoForge renamed its menu screen helper during the 26.4 beta
 * (26.4.0.4-beta) and a jar built with either name doesn't load on the other side of that change.
 */
final class ScreenRegistration {
    private ScreenRegistration() {}

    private static final DeferredRegister<ScreenConstructor<?, ?>> SCREENS =
            DeferredRegister.create(ClientRegistries.MENU_SCREEN, CharmOfSealing.MOD_ID);

    static void register(IEventBus modBus, DeferredHolder<MenuType<?>, MenuType<SealingMenu>> menu) {
        // The game finds a menu's screen by giving both the same id.
        ScreenConstructor<SealingMenu, SealingScreen> screen = SealingScreen::new;
        SCREENS.register(menu.getId().getPath(), () -> screen);
        SCREENS.register(modBus);
    }
}
