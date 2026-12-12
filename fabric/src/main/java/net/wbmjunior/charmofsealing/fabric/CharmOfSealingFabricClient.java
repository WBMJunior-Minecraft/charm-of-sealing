package net.wbmjunior.charmofsealing.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.network.CharmStatePayload;
import net.wbmjunior.charmofsealing.network.SealRulesPayload;

/** Fabric client entry point: the settings screen, sending its changes and taking the server's rules. */
public final class CharmOfSealingFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FabricPlatform.clientSender = ClientPlayNetworking::send;
        CharmOfSealing.shiftDown = () -> Minecraft.getInstance().hasShiftDown();
        // Fabric runs play payload handlers on the client thread.
        ClientPlayNetworking.registerGlobalReceiver(SealRulesPayload.TYPE, (payload, context) -> SealRulesPayload.handle(payload));
        ClientPlayNetworking.registerGlobalReceiver(CharmStatePayload.TYPE, (payload, context) -> CharmStatePayload.handle(payload, context.player()));
        ScreenRegistration.register(CharmOfSealing.menu.get());
    }
}
