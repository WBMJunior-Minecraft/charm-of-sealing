package com.charmofsealing;

import com.charmofsealing.menu.SealingMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
   public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "charmofsealing");
   public static final DeferredHolder<MenuType<?>, MenuType<SealingMenu>> SEALING_MENU = MENUS.register(
      "sealing_menu", () -> IMenuTypeExtension.create(SealingMenu::fromNetwork)
   );

   private ModMenus() {
   }
}
