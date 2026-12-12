package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.registries.DeferredClientRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/** Ties the menu to its screen. This copy is for 26.4 and later, where screens live in a client registry. */
final class ScreenRegistration {
    private ScreenRegistration() {}

    private static final DeferredClientRegister.MenuScreen SCREENS = new DeferredClientRegister.MenuScreen(CharmOfSealing.MOD_ID);

    static void register(IEventBus modBus, DeferredHolder<MenuType<?>, MenuType<SealingMenu>> menu) {
        SCREENS.registerScreen(menu, SealingScreen::new);
        SCREENS.register(modBus);
    }
}
