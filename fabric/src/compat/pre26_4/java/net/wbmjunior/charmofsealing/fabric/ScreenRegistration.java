package net.wbmjunior.charmofsealing.fabric;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.MenuType;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/** Ties the menu to its screen. This copy is for 26.1 to 26.3, where MenuScreens keeps a map. */
final class ScreenRegistration {
    private ScreenRegistration() {}

    static void register(MenuType<SealingMenu> menu) {
        MenuScreens.register(menu, SealingScreen::new);
    }
}
