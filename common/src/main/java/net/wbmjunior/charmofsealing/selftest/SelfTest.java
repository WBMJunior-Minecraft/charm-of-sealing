package net.wbmjunior.charmofsealing.selftest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.DynamicOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.crafting.Recipe;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.command.CharmCommand;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.LegacyMigration;
import net.wbmjunior.charmofsealing.data.PlayerSealingData;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.event.SealingEnforcer;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.network.ToggleCharmPayload;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;
import net.wbmjunior.charmofsealing.seal.AttributeCatalog;
import net.wbmjunior.charmofsealing.seal.SealText;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Used only by the build server: when CHARM_SELFTEST is set, the server logs in two offline test
 * players once it has started, puts charms on them and checks that the seals apply and lift, tick by
 * tick, through the loader's own tick and effect events. It logs each check and a final
 * "CHARM SELFTEST PASSED" or "FAILED", then shuts down. Normal servers never run it.
 */
public final class SelfTest {
    /**
     * Prepares a test player's fake connection. NeoForge sets this so the test players accept every
     * mod's network messages, as a real client with the same mods would.
     */
    public static Consumer<Connection> selfTestConnection = connection -> {};

    private static final int TIMEOUT_TICKS = 2400;
    private static final Identifier SWORD = Identifier.fromNamespaceAndPath("charmofsealing_selftest", "sword");

    private static SelfTest running;

    private final MinecraftServer server;
    private final List<String> failures = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private final List<EmbeddedChannel> channels = new ArrayList<>();
    private int tick;
    private int nextAt;
    private int checks;
    private ServerPlayer alice;
    private ServerPlayer bob;
    private ItemStack charm;
    private CuriosAccess.SlotRef curiosSlot;

    private record Step(int delay, String name, Runnable action) {}

    private SelfTest(MinecraftServer server) {
        this.server = server;
    }

    public static boolean enabled() {
        return System.getenv("CHARM_SELFTEST") != null;
    }

    public static void onServerStarted(MinecraftServer server) {
        if (!enabled()) return;
        CharmOfSealing.LOG.info("CHARM SELFTEST starting on {}", CharmOfSealing.platform.loaderName());
        // The checks expect the default settings, whatever the server's config file says.
        CharmConfig.setForTest(new CharmConfig());
        running = new SelfTest(server);
        running.plan();
        running.nextAt = 20;
    }

    public static void onServerTick(MinecraftServer server) {
        if (running == null || running.server != server) return;
        running.tick();
    }

    private void tick() {
        tick++;
        if (tick > TIMEOUT_TICKS) {
            failures.add("timed out");
            finish();
            return;
        }
        if (tick < nextAt) return;
        if (steps.isEmpty()) {
            finish();
            return;
        }
        Step step = steps.remove(0);
        try {
            CharmOfSealing.LOG.info("CHARM SELFTEST step: {}", step.name());
            step.action().run();
        } catch (Throwable t) {
            CharmOfSealing.LOG.error("CHARM SELFTEST error in step {}", step.name(), t);
            failures.add(step.name() + ": " + t);
            steps.clear();
        }
        nextAt = tick + (steps.isEmpty() ? 1 : steps.get(0).delay());
    }

    private void finish() {
        running = null;
        if (failures.isEmpty()) {
            CharmOfSealing.LOG.info("CHARM SELFTEST PASSED ({} checks)", checks);
        } else {
            CharmOfSealing.LOG.error("CHARM SELFTEST FAILED ({} of {} checks): {}", failures.size(), checks, failures);
        }
        server.halt(false);
    }

    /** Waits this many ticks, then runs the action. Enforcement runs every tick, so 3 ticks is plenty. */
    void then(int delay, String name, Runnable action) {
        steps.add(new Step(delay, name, action));
    }

    private void plan() {
        then(0, "registries and data", this::registries);
        then(0, "codecs", this::codecs);
        then(0, "join", () -> {
            alice = join("CharmAlice", null);
            charm = new ItemStack(CharmOfSealing.charm.get());
            alice.getInventory().setSelectedSlot(0);
            alice.getInventory().setItem(0, charm);
            charm = alice.getInventory().getItem(0);
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                    id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05),
                    id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(10.0))).withActive(true));
        });
        then(3, "ceiling seals apply", () -> {
            checkNear("movement speed is capped at 0.05", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
            checkNear("max health is capped at 10", value(alice, Attributes.MAX_HEALTH), 10.0);
            check("the seal's modifier is on the attribute",
                    alice.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SealingEnforcer.modifierIdFor(id(Attributes.MOVEMENT_SPEED))));
            ToggleCharmPayload.handle(new ToggleCharmPayload(InteractionHand.MAIN_HAND), alice);
            check("toggling switches the charm off", !CharmOfSealingItem.isActive(charm));
        });
        then(3, "seals lift when the charm is off", () -> {
            checkNear("movement speed is back to 0.1", value(alice, Attributes.MOVEMENT_SPEED), 0.1);
            checkNear("max health is back to 20", value(alice, Attributes.MAX_HEALTH), 20.0);
            check("the seal's modifier is gone",
                    !alice.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(SealingEnforcer.modifierIdFor(id(Attributes.MOVEMENT_SPEED))));
            alice.setHealth(20.0f);
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                    id(Attributes.MOVEMENT_SPEED), SealEntry.ofRatio(0.5),
                    id(Attributes.MAX_HEALTH), SealEntry.ofRatio(0.5),
                    id(Attributes.LUCK), SealEntry.ofFloor(2.0))).withActive(true));
        });
        then(3, "ratio and old floor seals", () -> {
            checkNear("a 50% seal halves movement speed", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
            checkNear("a 50% health seal halves max health", value(alice, Attributes.MAX_HEALTH), 10.0);
            check("a 50% health seal brings health down to the new max", alice.getHealth() <= 10.0f + 1.0E-4f);
            checkNear("an old floor seal lifts luck from 0 to 2", value(alice, Attributes.LUCK), 2.0);
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY);
        });
        then(3, "seals removed from the charm lift", () -> {
            checkNear("luck is back to 0 once the seal is gone", value(alice, Attributes.LUCK), 0.0);
            checkNear("movement speed is back to 0.1 once the seal is gone", value(alice, Attributes.MOVEMENT_SPEED), 0.1);
            alice.getAttribute(Attributes.ATTACK_DAMAGE).addTransientModifier(new AttributeModifier(SWORD, 5.0, AttributeModifier.Operation.ADD_VALUE));
            check("Strength can be applied while no charm is active", alice.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600)));
            alice.removeEffect(MobEffects.STRENGTH);
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                    id(Attributes.ATTACK_DAMAGE), SealEntry.ofCeiling(1.0))).withActive(true));
        });
        then(3, "one stat of a preset", () -> {
            checkNear("attack damage with a +5 weapon is capped at 1", value(alice, Attributes.ATTACK_DAMAGE), 1.0);
            SealProfile one = CharmOfSealingItem.profile(charm);
            check("sealing only attack damage doesn't count as the melee preset",
                    !SealDefinitions.fullySealed(SealDefinitions.MELEE, one, SealRules.DEFAULT) && SealDefinitions.sealedIn(one, SealRules.DEFAULT).isEmpty());
            check("the tooltip doesn't call melee sealed when only attack damage is",
                    CharmOfSealingItem.sealLines(one).size() == one.seals().size());
            check("sealing only attack damage doesn't block Strength", alice.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600)));
            Map<Identifier, SealEntry> all = new HashMap<>();
            for (Identifier stat : SealDefinitions.sealableStats(SealDefinitions.MELEE, SealRules.DEFAULT)) all.put(stat, SealEntry.ofRatio(1.0));
            all.put(id(Attributes.ATTACK_DAMAGE), SealEntry.ofCeiling(1.0));
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(all).withActive(true));
        });
        then(3, "melee preset", () -> {
            check("sealing every melee stat counts as the melee preset",
                    SealDefinitions.fullySealed(SealDefinitions.MELEE, CharmOfSealingItem.profile(charm), SealRules.DEFAULT));
            checkNear("attack damage with a +5 weapon is still capped at 1", value(alice, Attributes.ATTACK_DAMAGE), 1.0);
            check("the melee seal removes an existing Strength effect", !alice.hasEffect(MobEffects.STRENGTH));
            boolean added = alice.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 600));
            check("the melee seal blocks a new Strength effect", !added && !alice.hasEffect(MobEffects.STRENGTH));
            check("other effects still apply", alice.addEffect(new MobEffectInstance(MobEffects.SPEED, 600)));
            // Speed would change movement speed for the checks below.
            alice.removeAllEffects();
            alice.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(SWORD);
            updatePayload();
        });
        then(3, "settings screen", () -> {
            alice.setItemInHand(InteractionHand.MAIN_HAND, charm);
            charm = alice.getMainHandItem();
            charm.getItem().use(alice.level(), alice, InteractionHand.MAIN_HAND);
            check("using the charm opens its settings menu", alice.containerMenu instanceof SealingMenu);
            if (alice.containerMenu instanceof SealingMenu menu) {
                check("the menu is for the main hand", menu.hand() == InteractionHand.MAIN_HAND);
                check("the menu reads the charm's seals", menu.profile().equals(CharmOfSealingItem.profile(charm)));
                check("the menu stays open while the charm is held", menu.stillValid(alice));
            }
            alice.closeContainer();
            tooltipChecks();
        });
        then(0, "offhand", () -> {
            alice.getInventory().setItem(0, ItemStack.EMPTY);
            alice.setItemInHand(InteractionHand.OFF_HAND, charm);
            charm = alice.getOffhandItem();
            CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                    id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.07))).withActive(true));
        });
        then(3, "charm in the off hand", () -> {
            checkNear("a charm in the off hand seals too", value(alice, Attributes.MOVEMENT_SPEED), 0.07);
            ItemStack second = new ItemStack(CharmOfSealing.charm.get());
            CharmOfSealingItem.setProfile(second, SealProfile.EMPTY.withSeals(Map.of(
                    id(Attributes.MOVEMENT_SPEED), SealEntry.ofRatio(0.5),
                    id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(12.0))).withActive(true));
            alice.getInventory().setItem(1, second);
        });
        then(3, "two charms combine", () -> {
            checkNear("with two charms on, the stricter speed limit wins (50% of 0.1 under 0.07)", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
            checkNear("with two charms on, the second charm's health seal applies too", value(alice, Attributes.MAX_HEALTH), 12.0);
            ItemStack second = alice.getInventory().getItem(1);
            CharmOfSealingItem.setProfile(second, CharmOfSealingItem.profile(second).withActive(false));
        });
        then(3, "second charm off", () -> {
            checkNear("turning the second charm off leaves the first charm's speed seal", value(alice, Attributes.MOVEMENT_SPEED), 0.07);
            checkNear("turning the second charm off lifts its health seal", value(alice, Attributes.MAX_HEALTH), 20.0);
            ItemStack second = alice.getInventory().getItem(1);
            CharmOfSealingItem.setProfile(second, CharmOfSealingItem.profile(second).withActive(true));
            CharmOfSealingItem.setProfile(charm, CharmOfSealingItem.profile(charm).withActive(false));
        });
        then(3, "first charm off", () -> {
            checkNear("with only the second charm on, its speed seal applies", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
            checkNear("with only the second charm on, its health seal applies", value(alice, Attributes.MAX_HEALTH), 12.0);
            alice.getInventory().setItem(1, ItemStack.EMPTY);
            alice.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            alice.setHealth(20.0f);
        });
        then(3, "no charm", () -> {
            checkNear("dropping the charm lifts its seals", value(alice, Attributes.MOVEMENT_SPEED), 0.1);
            curiosSetup();
        });
        then(3, "curios", this::curiosCheck);
        then(0, "config file", this::configFile);
        then(0, "config: unsealable stats", this::unsealableSetup);
        then(3, "config: unsealable stats apply", this::unsealableCheck);
        then(0, "config: floors", this::floorChecks);
        then(0, "config: charm slot only", this::charmSlotSetup);
        then(3, "config: charm slot only, charm in the inventory", this::charmSlotInventoryCheck);
        then(3, "config: charm slot only, charm equipped", this::charmSlotEquippedCheck);
        then(0, "old data", this::legacyJoin);
        then(3, "old data moved", this::legacyCheck);
        new EdgeCases(this, server).plan();
    }

    // ---- steps

    private void registries() {
        Item item = CharmOfSealing.charm.get();
        check("the charm is registered as charmofsealing:charm_of_sealing",
                BuiltInRegistries.ITEM.getKey(item).equals(CharmOfSealing.id(CharmOfSealing.CHARM_NAME)));
        check("the charm stacks to 1", new ItemStack(item).getMaxStackSize() == 1);
        check("the seal profile component is registered as charmofsealing:seal_profile",
                CharmOfSealing.id(CharmOfSealing.SEAL_PROFILE_NAME).equals(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(CharmOfSealing.sealProfile.get())));
        check("the menu is registered as charmofsealing:sealing_menu",
                CharmOfSealing.id(CharmOfSealing.MENU_NAME).equals(BuiltInRegistries.MENU.getKey(CharmOfSealing.menu.get())));
        ResourceKey<Recipe<?>> recipe = ResourceKey.create(Registries.RECIPE, CharmOfSealing.id(CharmOfSealing.CHARM_NAME));
        check("the charm's recipe is loaded", server.getRecipeManager().byKey(recipe).isPresent());
        TagKey<Item> curiosCharm = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("curios", "charm"));
        check("the charm is in the curios:charm item tag", BuiltInRegistries.ITEM.wrapAsHolder(item).is(curiosCharm));
    }

    private void codecs() {
        SealProfile profile = SealProfile.EMPTY.withSeals(Map.of(
                Identifier.withDefaultNamespace("movement_speed"), SealEntry.ofCeiling(0.05),
                Identifier.withDefaultNamespace("max_health"), SealEntry.ofRatio(0.5),
                Identifier.fromNamespaceAndPath("somemod", "mana"), new SealEntry(Optional.of(3.0), Optional.of(1.0), Optional.of(0.25)))).withActive(true);

        DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag encoded = SealProfile.CODEC.encodeStart(ops, profile).getOrThrow();
        check("a seal profile survives saving", profile.equals(SealProfile.CODEC.parse(ops, encoded).getOrThrow()));

        ByteBuf buf = Unpooled.buffer();
        SealProfile.STREAM_CODEC.encode(buf, profile);
        check("a seal profile survives the network", profile.equals(SealProfile.STREAM_CODEC.decode(buf)));
        buf.release();

        ItemStack stack = new ItemStack(CharmOfSealing.charm.get());
        CharmOfSealingItem.setProfile(stack, profile);
        Tag savedStack = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, savedStack).getOrThrow();
        check("presets on a charm survive saving the item", CharmOfSealingItem.profile(loaded).equals(profile));

        CompoundTag old = new CompoundTag();
        CompoundTag seals = new CompoundTag();
        CompoundTag speed = new CompoundTag();
        speed.putDouble("ceiling", 0.05);
        seals.put("minecraft:generic.movement_speed", speed);
        CompoundTag reach = new CompoundTag();
        reach.putDouble("ratio", 0.5);
        seals.put("minecraft:player.block_interaction_range", reach);
        old.put("seals", seals);
        old.putBoolean("active", true);
        SealProfile upgraded = SealProfile.CODEC.parse(ops, old).getOrThrow();
        check("a 2.0.3 charm's generic.movement_speed seal loads as movement_speed",
                upgraded.ceiling(Identifier.withDefaultNamespace("movement_speed")).equals(Optional.of(0.05)));
        check("a 2.0.3 charm's player.block_interaction_range seal loads as block_interaction_range",
                upgraded.entry(Identifier.withDefaultNamespace("block_interaction_range")).ratio().equals(Optional.of(0.5)));
        check("a 2.0.3 charm stays switched on", upgraded.active());
    }

    private void updatePayload() {
        Map<Identifier, SealEntry> sent = new HashMap<>();
        sent.put(Identifier.withDefaultNamespace("not_a_real_attribute"), SealEntry.ofCeiling(1.0));
        sent.put(id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(99999.0));
        sent.put(id(Attributes.MAX_HEALTH), SealEntry.ofRatio(5.0));
        sent.put(id(Attributes.LUCK), SealEntry.ofCeiling(Double.NaN));
        sent.put(id(Attributes.ARMOR), SealEntry.EMPTY);
        alice.setItemInHand(InteractionHand.MAIN_HAND, charm);
        charm = alice.getMainHandItem();
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, sent), alice);
        SealProfile saved = CharmOfSealingItem.profile(charm);
        check("saving drops unknown attributes", saved.entry(Identifier.withDefaultNamespace("not_a_real_attribute")).isEmpty());
        check("saving clamps a value to the attribute's range", saved.ceiling(id(Attributes.MOVEMENT_SPEED)).equals(Optional.of(1024.0)));
        check("saving clamps a percentage to 100%", saved.entry(id(Attributes.MAX_HEALTH)).ratio().equals(Optional.of(1.0)));
        check("saving drops a value that isn't a number", saved.entry(id(Attributes.LUCK)).isEmpty());
        check("saving drops empty seals", !saved.seals().containsKey(id(Attributes.ARMOR)));
        check("saving keeps the charm switched on", saved.active());
    }

    private void tooltipChecks() {
        List<Component> lines = tooltip(charm);
        String text = String.join("\n", lines.stream().map(Component::getString).toList());
        check("the tooltip says whether the charm is on", !lines.isEmpty()
                && lines.get(0).getString().equals(Component.translatable("charmofsealing.tooltip.on").getString()));
        check("the tooltip lists each seal with its limit in plain words",
                text.contains(SealText.line(id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(1024.0)).getString()));
        ItemStack many = new ItemStack(CharmOfSealing.charm.get());
        Map<Identifier, SealEntry> seals = new HashMap<>();
        for (Holder<Attribute> a : List.of(Attributes.ARMOR, Attributes.LUCK, Attributes.MAX_HEALTH, Attributes.ATTACK_SPEED,
                Attributes.STEP_HEIGHT, Attributes.GRAVITY, Attributes.SCALE)) {
            seals.put(id(a), SealEntry.ofCeiling(1.0));
        }
        CharmOfSealingItem.setProfile(many, SealProfile.EMPTY.withSeals(seals));
        List<Component> long_ = tooltip(many);
        int total = CharmOfSealingItem.sealLines(CharmOfSealingItem.profile(many)).size();
        String shift = Component.translatable("charmofsealing.tooltip.shift", total).getString();
        check("a long tooltip is cut short with a line to hold Shift",
                long_.stream().anyMatch(c -> c.getString().equals(shift)) && long_.size() == 1 + CharmOfSealingItem.TOOLTIP_LINES + 2);
        check("the tooltip says when the charm is off", long_.get(0).getString().equals(Component.translatable("charmofsealing.tooltip.off").getString()));
    }

    private static List<Component> tooltip(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, lines::add, TooltipFlag.NORMAL);
        return lines;
    }

    private void configFile() {
        check("the config file is written", CharmConfig.file() != null && Files.exists(CharmConfig.file()));
        try {
            String text = Files.readString(CharmConfig.file());
            check("the config file lists every setting", text.contains("charmWorksFrom") && text.contains("allowFloors")
                    && text.contains("unsealableStats") && text.contains("showStatIds"));
        } catch (java.io.IOException e) {
            check("the config file can be read: " + e, false);
        }
        int before = CharmCommand.reloads;
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), CharmOfSealing.MOD_ID + " reload");
        check("/charmofsealing reload rereads the config", CharmCommand.reloads == before + 1);
        CharmConfig.setForTest(new CharmConfig());
        CharmConfig defaults = new CharmConfig();
        check("by default charms work from anywhere", !defaults.rules().charmSlotOnly());
        check("by default players can't set floors", !defaults.rules().allowFloors());
        SealRules rules = new SealRules(true, true, Set.of(id(Attributes.MAX_HEALTH)));
        ByteBuf buf = Unpooled.buffer();
        SealRules.STREAM_CODEC.encode(buf, rules);
        check("the server's rules survive the network", rules.equals(SealRules.STREAM_CODEC.decode(buf)));
        buf.release();
    }

    private void unsealableSetup() {
        CharmConfig config = new CharmConfig();
        config.unsealableStats = new ArrayList<>(List.of("minecraft:max_health"));
        CharmConfig.setForTest(config);
        alice.getInventory().setSelectedSlot(0);
        alice.getInventory().setItem(0, new ItemStack(CharmOfSealing.charm.get()));
        charm = alice.getInventory().getItem(0);
        CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05),
                id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(10.0))).withActive(true));
    }

    private void unsealableCheck() {
        checkNear("an unsealable stat isn't capped", value(alice, Attributes.MAX_HEALTH), 20.0);
        checkNear("other stats on the same charm still are", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
        check("an unsealable stat isn't offered in the screen's list",
                AttributeCatalog.forPlayer(alice).stream().noneMatch(e -> e.id().equals(id(Attributes.MAX_HEALTH))));
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, Map.of(
                id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.06),
                id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(12.0))), alice);
        SealProfile saved = CharmOfSealingItem.profile(charm);
        check("saving drops an unsealable stat", saved.entry(id(Attributes.MAX_HEALTH)).isEmpty());
        check("saving keeps the other stats", saved.ceiling(id(Attributes.MOVEMENT_SPEED)).equals(Optional.of(0.06)));
        CharmConfig.setForTest(new CharmConfig());
    }

    private void floorChecks() {
        CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                id(Attributes.LUCK), SealEntry.ofFloor(2.0))).withActive(true));
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, Map.of(
                id(Attributes.LUCK), SealEntry.ofFloor(2.0),
                id(Attributes.ARMOR), new SealEntry(Optional.of(10.0), Optional.of(5.0)))), alice);
        SealProfile saved = CharmOfSealingItem.profile(charm);
        check("with floors off, a floor already on the charm is kept", saved.floor(id(Attributes.LUCK)).equals(Optional.of(2.0)));
        check("with floors off, a new floor is dropped", saved.floor(id(Attributes.ARMOR)).isEmpty());
        check("with floors off, the ceiling next to a dropped floor is kept", saved.ceiling(id(Attributes.ARMOR)).equals(Optional.of(10.0)));
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, Map.of(
                id(Attributes.LUCK), SealEntry.ofFloor(3.0))), alice);
        check("with floors off, a changed floor is dropped", CharmOfSealingItem.profile(charm).entry(id(Attributes.LUCK)).isEmpty());
        CharmConfig config = new CharmConfig();
        config.allowFloors = true;
        CharmConfig.setForTest(config);
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, Map.of(
                id(Attributes.ARMOR), SealEntry.ofFloor(5.0))), alice);
        check("with floors on, a new floor is saved", CharmOfSealingItem.profile(charm).floor(id(Attributes.ARMOR)).equals(Optional.of(5.0)));
        CharmConfig.setForTest(new CharmConfig());
    }

    private void charmSlotSetup() {
        CharmConfig config = new CharmConfig();
        config.charmWorksFrom = CharmConfig.WORKS_CHARM_SLOT;
        CharmConfig.setForTest(config);
        CharmOfSealingItem.setProfile(charm, SealProfile.EMPTY.withSeals(Map.of(
                id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05))).withActive(true));
    }

    private void charmSlotInventoryCheck() {
        checkNear("with charm_slot, a charm in the inventory doesn't seal", value(alice, Attributes.MOVEMENT_SPEED), 0.1);
        ItemStack equipped = charm.copy();
        alice.getInventory().setItem(0, ItemStack.EMPTY);
        if (curiosSlot != null) {
            curiosSlot.set(equipped);
        } else {
            alice.setItemInHand(InteractionHand.OFF_HAND, equipped);
        }
    }

    private void charmSlotEquippedCheck() {
        checkNear(curiosSlot != null ? "with charm_slot, a charm in the Curios charm slot seals"
                : "with charm_slot and no Curios, a charm in the off hand seals", value(alice, Attributes.MOVEMENT_SPEED), 0.05);
        if (curiosSlot != null) curiosSlot.set(ItemStack.EMPTY);
        alice.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        CharmConfig.setForTest(new CharmConfig());
    }

    private void curiosSetup() {
        if (!CuriosAccess.available()) {
            CharmOfSealing.LOG.info("CHARM SELFTEST Curios not installed, skipping the Curios checks");
            return;
        }
        CharmOfSealing.LOG.info("CHARM SELFTEST Curios found");
        curiosSlot = CuriosAccess.slots(alice).stream().filter(s -> s.type().equals("charm")).findFirst().orElse(null);
        check("players get a Curios charm slot", curiosSlot != null);
        if (curiosSlot == null) return;
        ItemStack worn = new ItemStack(CharmOfSealing.charm.get());
        CharmOfSealingItem.setProfile(worn, SealProfile.EMPTY.withSeals(Map.of(
                id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.06))).withActive(true));
        curiosSlot.set(worn);
    }

    private void curiosCheck() {
        if (curiosSlot == null) return;
        checkNear("a charm in the Curios charm slot seals too", value(alice, Attributes.MOVEMENT_SPEED), 0.06);
        curiosSlot.set(ItemStack.EMPTY);
    }

    private void legacyJoin() {
        bob = join("CharmBob", player -> {
            ItemStack old = new ItemStack(CharmOfSealing.charm.get());
            CompoundTag custom = new CompoundTag();
            custom.putBoolean(LegacyMigration.LEGACY_ACTIVE_TAG, true);
            old.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
            // A second charm that was off, in front of the one that was on.
            player.getInventory().setItem(2, new ItemStack(CharmOfSealing.charm.get()));
            player.getInventory().setItem(5, old);
            CharmOfSealing.platform.setLegacyData(player, new PlayerSealingData(Map.of(
                    Identifier.withDefaultNamespace("generic.max_health"), 8.0)));
        });
    }

    private void legacyCheck() {
        ItemStack moved = bob.getInventory().getItem(5);
        SealProfile profile = CharmOfSealingItem.profile(moved);
        check("old per-player caps move onto the charm on join", profile.ceiling(Identifier.withDefaultNamespace("max_health")).equals(Optional.of(8.0)));
        check("the old on/off switch carries over", profile.active());
        check("with two old charms, the caps go onto the one that was on", CharmOfSealingItem.profile(bob.getInventory().getItem(2)).seals().isEmpty());
        check("the old per-player data is cleared", CharmOfSealing.platform.legacyData(bob).map(PlayerSealingData::isEmpty).orElse(true));
        checkNear("the moved caps apply", value(bob, Attributes.MAX_HEALTH), 8.0);
    }

    // ---- helpers

    ServerPlayer join(String name, Consumer<ServerPlayer> beforeJoin) {
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(uuid, name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        // A subclass marks it as a fake player, so NeoForge doesn't expect its login-time config sync.
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault()) {};
        if (beforeJoin != null) beforeJoin.accept(player);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        channels.add(new EmbeddedChannel(connection));
        selfTestConnection.accept(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    /** The fake connection of the player who joined last. Everything sent to them can be read from it. */
    EmbeddedChannel lastChannel() {
        return channels.get(channels.size() - 1);
    }

    private static Identifier id(Holder<Attribute> attribute) {
        return attribute.unwrapKey().orElseThrow().identifier();
    }

    private static double value(ServerPlayer player, Holder<Attribute> attribute) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance == null ? Double.NaN : instance.getValue();
    }

    void checkNear(String what, double actual, double expected) {
        boolean ok = near(actual, expected);
        check(what, ok);
        if (!ok) CharmOfSealing.LOG.error("CHARM SELFTEST   expected {} but was {}", expected, actual);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1.0E-6;
    }

    void check(String what, boolean ok) {
        checks++;
        CharmOfSealing.LOG.info("CHARM SELFTEST {} {}", ok ? "ok  " : "FAIL", what);
        if (!ok) failures.add(what);
    }
}
