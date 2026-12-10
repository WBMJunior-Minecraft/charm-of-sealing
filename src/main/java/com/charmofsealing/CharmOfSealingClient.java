package com.charmofsealing;

import com.charmofsealing.client.screen.SealingScreen;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(
   modid = "charmofsealing",
   value = {Dist.CLIENT}
)
public final class CharmOfSealingClient {
   @SubscribeEvent
   public static void registerScreens(RegisterMenuScreensEvent event) {
      event.register((MenuType)ModMenus.SEALING_MENU.get(), SealingScreen::new);
   }

   private CharmOfSealingClient() {
   }
}
