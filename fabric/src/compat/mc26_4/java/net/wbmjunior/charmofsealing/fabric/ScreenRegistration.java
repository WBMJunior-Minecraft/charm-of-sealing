package net.wbmjunior.charmofsealing.fabric;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/**
 * Ties the menu to its screen. This copy is for 26.4 and later, where screens live in a client
 * registry; Fabric keeps that registry open until client mods have initialized.
 */
final class ScreenRegistration {
    private ScreenRegistration() {}

    static void register(MenuType<SealingMenu> menu) {
        MenuScreens.ScreenConstructor<SealingMenu, SealingScreen> constructor = SealingScreen::new;
        Registry.register(BuiltInClientRegistries.MENU_SCREEN,
                ResourceKey.create(ClientRegistries.MENU_SCREEN, BuiltInRegistries.MENU.getKey(menu)), constructor);
    }
}
