package net.wbmjunior.charmofsealing;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.wbmjunior.charmofsealing.command.CharmCommand;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.LegacyMigration;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.event.SealingEnforcer;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.network.CharmStatePayload;
import net.wbmjunior.charmofsealing.network.SealRulesPayload;
import net.wbmjunior.charmofsealing.platform.Platform;
import net.wbmjunior.charmofsealing.selftest.SelfTest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Loader-independent entry points. The Fabric and NeoForge modules register the content, fill in the
 * suppliers below and forward their events here, so the mod's behaviour lives in common code.
 */
public final class CharmOfSealing {
    public static final String MOD_ID = "charmofsealing";
    public static final Logger LOG = LoggerFactory.getLogger("Charm of Sealing");

    /** Registry names. They match 2.0.3, so items and data from older worlds still load. */
    public static final String CHARM_NAME = "charm_of_sealing";
    public static final String SEAL_PROFILE_NAME = "seal_profile";
    public static final String MENU_NAME = "sealing_menu";
    public static final String LEGACY_DATA_NAME = "sealing_data";

    public static Supplier<Item> charm;
    public static Supplier<DataComponentType<SealProfile>> sealProfile;
    public static Supplier<MenuType<SealingMenu>> menu;
    public static Platform platform;
    /** Whether Shift is held. The client entry points set this; on a server it's always false. */
    public static BooleanSupplier shiftDown = () -> false;

    private CharmOfSealing() {}

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /** Called by the loader module once its content is registered. */
    public static void init(Platform loaderPlatform) {
        platform = loaderPlatform;
        CharmConfig.init(loaderPlatform.configDir());
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        CharmCommand.register(dispatcher);
    }

    /** Sends the server's charm rules to a player, so their charm screen follows the config. */
    public static void sendRules(ServerPlayer player) {
        if (platform != null) platform.sendToPlayer(player, new SealRulesPayload(SealRules.server()));
    }

    /** Tells a player's client what the charm in this hand holds now, so an open charm screen keeps up. */
    public static void sendCharmState(ServerPlayer player, InteractionHand hand, SealProfile profile) {
        if (platform != null) platform.sendToPlayer(player, new CharmStatePayload(hand, profile));
    }

    public static void onServerStarted(MinecraftServer server) {
        SelfTest.onServerStarted(server);
    }

    /** Called at the end of every server tick. */
    public static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SealingEnforcer.tick(player);
        }
        SelfTest.onServerTick(server);
    }

    public static void onPlayerJoin(ServerPlayer player) {
        LegacyMigration.onLogin(player);
        sendRules(player);
    }

    public static void onPlayerLeave(ServerPlayer player) {
        SealingEnforcer.forget(player);
    }

    /** Whether a mob effect may be applied. False when an active charm seals that effect. */
    public static boolean allowEffect(LivingEntity entity, MobEffectInstance effect) {
        return SealingEnforcer.allowEffect(entity, effect);
    }
}
