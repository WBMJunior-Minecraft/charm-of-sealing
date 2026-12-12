package net.wbmjunior.charmofsealing.platform;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;

import java.nio.file.Path;
import java.util.Optional;

/** The few things common code needs from the loader. */
public interface Platform {
    String loaderName();

    boolean isModLoaded(String modId);

    /** Caps that versions before 2.0 stored on the player, if any are left. */
    Optional<PlayerSealingData> legacyData(Player player);

    void setLegacyData(Player player, PlayerSealingData data);

    void clearLegacyData(Player player);

    /** Sends a payload from the client to the server. Only called on the client. */
    void sendToServer(CustomPacketPayload payload);

    /** Sends a payload to one player, if their game can take it. */
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** The folder for config files. */
    Path configDir();

    /** A mod's display name, if a mod with this id is loaded. */
    default Optional<String> modName(String modId) {
        return Optional.empty();
    }

    /** How the game shows this attribute's value, if the loader has a way to say so. */
    default Optional<Component> formatAttribute(Attribute attribute, double value) {
        return Optional.empty();
    }
}
