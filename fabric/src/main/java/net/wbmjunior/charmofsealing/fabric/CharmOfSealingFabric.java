package net.wbmjunior.charmofsealing.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.effect.ServerMobEffectEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.network.CharmStatePayload;
import net.wbmjunior.charmofsealing.network.SealRulesPayload;
import net.wbmjunior.charmofsealing.network.ToggleCharmPayload;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;

/** Fabric entry point. It registers the content and forwards loader events to the shared code. */
public final class CharmOfSealingFabric implements ModInitializer {
    static AttachmentType<PlayerSealingData> legacyData;

    @Override
    public void onInitialize() {
        ResourceKey<Item> charmKey = ResourceKey.create(Registries.ITEM, CharmOfSealing.id(CharmOfSealing.CHARM_NAME));
        Item charm = Registry.register(BuiltInRegistries.ITEM, charmKey,
                new CharmOfSealingItem(new Item.Properties().setId(charmKey).stacksTo(1)));
        DataComponentType<SealProfile> sealProfile = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                CharmOfSealing.id(CharmOfSealing.SEAL_PROFILE_NAME),
                DataComponentType.<SealProfile>builder().persistent(SealProfile.CODEC).networkSynchronized(SealProfile.STREAM_CODEC).build());
        MenuType<SealingMenu> menu = Registry.register(BuiltInRegistries.MENU, CharmOfSealing.id(CharmOfSealing.MENU_NAME),
                new MenuType<>(SealingMenu::new, FeatureFlags.VANILLA_SET));
        legacyData = AttachmentRegistry.create(CharmOfSealing.id(CharmOfSealing.LEGACY_DATA_NAME),
                builder -> builder.persistent(PlayerSealingData.CODEC));
        CharmOfSealing.charm = () -> charm;
        CharmOfSealing.sealProfile = () -> sealProfile;
        CharmOfSealing.menu = () -> menu;
        CharmOfSealing.init(new FabricPlatform());
        CuriosAccess.init();

        PayloadTypeRegistry.serverboundPlay().register(UpdateSealsPayload.TYPE, UpdateSealsPayload.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ToggleCharmPayload.TYPE, ToggleCharmPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SealRulesPayload.TYPE, SealRulesPayload.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(CharmStatePayload.TYPE, CharmStatePayload.STREAM_CODEC);
        // Fabric runs play payload handlers on the server thread.
        ServerPlayNetworking.registerGlobalReceiver(UpdateSealsPayload.TYPE, (payload, context) ->
                UpdateSealsPayload.handle(payload, context.player()));
        ServerPlayNetworking.registerGlobalReceiver(ToggleCharmPayload.TYPE, (payload, context) ->
                ToggleCharmPayload.handle(payload, context.player()));

        // The vanilla tab keys are private on Fabric, so the tab is named by its id.
        CreativeModeTabEvents.modifyOutputEvent(ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                Identifier.withDefaultNamespace("tools_and_utilities"))).register(output -> output.accept(charm));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                CharmOfSealing.registerCommands(dispatcher));
        ServerLifecycleEvents.SERVER_STARTED.register(CharmOfSealing::onServerStarted);
        ServerTickEvents.END_SERVER_TICK.register(CharmOfSealing::onServerTick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> CharmOfSealing.onPlayerJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CharmOfSealing.onPlayerLeave(handler.player));
        ServerMobEffectEvents.ALLOW_ADD.register((effect, entity, context) -> CharmOfSealing.allowEffect(entity, effect));
    }
}
