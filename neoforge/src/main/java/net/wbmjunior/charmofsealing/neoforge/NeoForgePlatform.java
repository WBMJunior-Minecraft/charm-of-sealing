package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.extensions.IAttributeExtension;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;
import net.wbmjunior.charmofsealing.platform.Platform;

import java.util.Optional;
import java.util.function.Consumer;

final class NeoForgePlatform implements Platform {
    /** Set by the client entry point, so the server never loads client classes. */
    static Consumer<CustomPacketPayload> clientSender = payload -> {
        throw new IllegalStateException("Payloads can only be sent from the client");
    };

    @Override
    public String loaderName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get() != null && ModList.get().isLoaded(modId);
    }

    @Override
    public Optional<PlayerSealingData> legacyData(Player player) {
        return ((IAttachmentHolder) player).getExistingData(ModRegistries.LEGACY_DATA);
    }

    @Override
    public void setLegacyData(Player player, PlayerSealingData data) {
        ((IAttachmentHolder) player).setData(ModRegistries.LEGACY_DATA, data);
    }

    @Override
    public void clearLegacyData(Player player) {
        ((IAttachmentHolder) player).removeData(ModRegistries.LEGACY_DATA);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        clientSender.accept(payload);
    }

    @Override
    public Optional<Component> formatAttribute(Attribute attribute, double value) {
        // NeoForge formats attribute values the way item tooltips show them (percentages, units).
        return Optional.of(((IAttributeExtension) attribute)
                .toValueComponent(AttributeModifier.Operation.ADD_VALUE, value, TooltipFlag.NORMAL));
    }
}
