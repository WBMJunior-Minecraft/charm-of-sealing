package net.wbmjunior.charmofsealing.fabric;

import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;
import net.wbmjunior.charmofsealing.platform.Platform;

import java.util.Optional;
import java.util.function.Consumer;

final class FabricPlatform implements Platform {
    /** Set by the client entry point, so the server never loads client classes. */
    static Consumer<CustomPacketPayload> clientSender = payload -> {
        throw new IllegalStateException("Payloads can only be sent from the client");
    };

    @Override
    public String loaderName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public Optional<PlayerSealingData> legacyData(Player player) {
        return Optional.ofNullable(((AttachmentTarget) player).getAttached(CharmOfSealingFabric.legacyData));
    }

    @Override
    public void setLegacyData(Player player, PlayerSealingData data) {
        ((AttachmentTarget) player).setAttached(CharmOfSealingFabric.legacyData, data);
    }

    @Override
    public void clearLegacyData(Player player) {
        ((AttachmentTarget) player).removeAttached(CharmOfSealingFabric.legacyData);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        clientSender.accept(payload);
    }
}
