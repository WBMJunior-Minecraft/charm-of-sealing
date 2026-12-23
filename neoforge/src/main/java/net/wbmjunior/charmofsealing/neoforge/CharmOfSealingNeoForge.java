package net.wbmjunior.charmofsealing.neoforge;

import net.minecraft.network.protocol.configuration.ServerConfigurationPacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.ConfigSync;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.network.CharmStatePayload;
import net.wbmjunior.charmofsealing.network.SealRulesPayload;
import net.wbmjunior.charmofsealing.network.ToggleCharmPayload;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;
import net.wbmjunior.charmofsealing.selftest.SelfTest;

import java.lang.reflect.Proxy;

/** NeoForge entry point. It registers the content and forwards loader events to the shared code. */
@Mod(CharmOfSealing.MOD_ID)
public final class CharmOfSealingNeoForge {
    public CharmOfSealingNeoForge(IEventBus modBus) {
        ModRegistries.register(modBus);
        CharmOfSealing.charm = ModRegistries.CHARM::get;
        CharmOfSealing.sealProfile = ModRegistries.SEAL_PROFILE;
        CharmOfSealing.menu = ModRegistries.MENU;
        CharmOfSealing.init(new NeoForgePlatform());
        CuriosAccess.init();
        // Fake players in the self-test need NeoForge's network setup to receive packets.
        SelfTest.selfTestConnection = connection -> {
            NetworkRegistry.configureMockConnection(connection);
            // A player who respawned is a plain ServerPlayer, and NeoForge then insists that their login synced configs.
            ConfigSync.syncAllConfigs((ServerConfigurationPacketListener) Proxy.newProxyInstance(CharmOfSealingNeoForge.class.getClassLoader(),
                    new Class<?>[] {ServerConfigurationPacketListener.class},
                    (self, method, args) -> method.getName().equals("getConnection") ? connection : null));
        };

        modBus.addListener(RegisterPayloadHandlersEvent.class, CharmOfSealingNeoForge::registerPayloads);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(ModRegistries.CHARM);
            }
        });

        IEventBus bus = NeoForge.EVENT_BUS;
        bus.addListener(RegisterCommandsEvent.class, event -> CharmOfSealing.registerCommands(event.getDispatcher()));
        bus.addListener(ServerStartedEvent.class, event -> CharmOfSealing.onServerStarted(event.getServer()));
        bus.addListener(ServerTickEvent.Post.class, event -> CharmOfSealing.onServerTick(event.getServer()));
        bus.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) CharmOfSealing.onPlayerJoin(player);
        });
        bus.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) CharmOfSealing.onPlayerLeave(player);
        });
        bus.addListener(MobEffectEvent.Applicable.class, event -> {
            if (!CharmOfSealing.allowEffect(event.getEntity(), event.getEffectInstance())) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
            }
        });
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // Handlers run on the server thread.
        PayloadRegistrar registrar = event.registrar(CharmOfSealing.MOD_ID).versioned("3");
        registrar.playToServer(UpdateSealsPayload.TYPE, UpdateSealsPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                UpdateSealsPayload.handle(payload, player);
            }
        });
        // Runs on the client thread and touches no client classes, so it can be registered on both sides.
        registrar.playToClient(SealRulesPayload.TYPE, SealRulesPayload.STREAM_CODEC, (payload, context) -> SealRulesPayload.handle(payload));
        registrar.playToClient(CharmStatePayload.TYPE, CharmStatePayload.STREAM_CODEC, (payload, context) -> CharmStatePayload.handle(payload, context.player()));
        registrar.playToServer(ToggleCharmPayload.TYPE, ToggleCharmPayload.STREAM_CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) {
                ToggleCharmPayload.handle(payload, player);
            }
        });
    }
}
