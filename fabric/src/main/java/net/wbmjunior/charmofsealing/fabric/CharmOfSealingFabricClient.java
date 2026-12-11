package net.wbmjunior.charmofsealing.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.wbmjunior.charmofsealing.CharmOfSealing;

/** Fabric client entry point: the settings screen and sending its changes. */
public final class CharmOfSealingFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricPlatform.clientSender = ClientPlayNetworking::send;
        ScreenRegistration.register(CharmOfSealing.menu.get());
    }
}
