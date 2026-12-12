package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.PacketDistributor;
import net.wbmjunior.charmofsealing.CharmOfSealing;

/** NeoForge client entry point: the settings screen and sending its changes. */
@Mod(value = CharmOfSealing.MOD_ID, dist = Dist.CLIENT)
public final class CharmOfSealingNeoForgeClient {
    public CharmOfSealingNeoForgeClient(IEventBus modBus) {
        NeoForgePlatform.clientSender = payload -> PacketDistributor.sendToServer(payload);
        CharmOfSealing.shiftDown = Screen::hasShiftDown;
        ScreenRegistration.register(modBus, ModRegistries.MENU);
    }
}
