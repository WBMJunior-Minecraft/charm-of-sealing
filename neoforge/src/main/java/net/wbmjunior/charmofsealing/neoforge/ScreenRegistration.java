package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.menu.SealingMenu;

/** Ties the menu to its screen. */
final class ScreenRegistration {
    private ScreenRegistration() {}

    static void register(IEventBus modBus, DeferredHolder<MenuType<?>, MenuType<SealingMenu>> menu) {
        modBus.addListener(RegisterMenuScreensEvent.class, event -> event.register(menu.get(), SealingScreen::new));
    }
}
