package com.charmofsealing;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod("charmofsealing")
public class CharmOfSealing {
   public static final String MODID = "charmofsealing";

   public CharmOfSealing(IEventBus modEventBus, ModContainer container) {
      ModItems.ITEMS.register(modEventBus);
      ModComponents.COMPONENTS.register(modEventBus);
      ModAttachments.ATTACHMENTS.register(modEventBus);
      ModMenus.MENUS.register(modEventBus);
      modEventBus.addListener(ModNetworking::register);
   }
}
