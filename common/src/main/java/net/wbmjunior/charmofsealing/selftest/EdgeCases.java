package net.wbmjunior.charmofsealing.selftest;

import com.mojang.serialization.DynamicOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.TagValueInput;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.event.SealingEnforcer;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;
import net.wbmjunior.charmofsealing.seal.AttributeCatalog;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The self-test's harder cases: other modifiers pushing a stat past its range, hand-edited charms, what a
 * seal costs in packets, and leaving, dying and changing dimension while a seal is active.
 */
final class EdgeCases {
    private static final Identifier OTHER = Identifier.fromNamespaceAndPath("charmofsealing_selftest", "other");
    private static final Identifier OTHER_2 = Identifier.fromNamespaceAndPath("charmofsealing_selftest", "other_2");
    private static final String NAME = "CharmCarol";

    private final SelfTest test;
    private final MinecraftServer server;
    private ServerPlayer carol;
    private EmbeddedChannel channel;
    /** NeoForge's creative flight stat; Fabric has none. */
    private Holder<Attribute> flight;

    EdgeCases(SelfTest test, MinecraftServer server) {
        this.test = test;
        this.server = server;
    }

    void plan() {
        test.then(0, "edge cases: join", () -> {
            join();
            wear(Map.of(id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05), id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(10.0)));
        });
        everyStat();
        test.then(3, "a plain charm again", () ->
                wear(Map.of(id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05), id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(10.0))));
        test.then(10, "steady seal", () -> attributePackets());
        test.then(40, "steady seal, 40 ticks later", () -> {
            int packets = attributePackets().size();
            test.check("a seal that isn't changing sends no attribute updates (" + packets + " in 40 ticks)", packets == 0);
            test.checkNear("and still holds", value(Attributes.MOVEMENT_SPEED), 0.05);
            other(Attributes.MOVEMENT_SPEED, OTHER, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        });
        test.then(3, "another mod doubles a sealed stat", () -> {
            test.checkNear("a boost added while a seal is steady is still capped", value(Attributes.MOVEMENT_SPEED), 0.05);
            wear(Map.of(id(Attributes.MOVEMENT_SPEED), SealEntry.ofRatio(0.5)));
        });
        test.then(3, "percentage follows a boost", () -> {
            test.checkNear("a 50% seal follows a doubled speed", value(Attributes.MOVEMENT_SPEED), 0.1);
            clear(Attributes.MOVEMENT_SPEED);
        });
        test.then(3, "percentage follows a boost ending", () -> {
            test.checkNear("a 50% seal follows the boost ending", value(Attributes.MOVEMENT_SPEED), 0.05);
            carol.getAttribute(Attributes.MOVEMENT_SPEED).removeModifiers();
        });
        test.then(3, "another mod strips every modifier", () -> {
            test.checkNear("a seal comes back after another mod removes it", value(Attributes.MOVEMENT_SPEED), 0.05);
            other(Attributes.ARMOR, OTHER, 40.0, AttributeModifier.Operation.ADD_VALUE);
            other(Attributes.KNOCKBACK_RESISTANCE, OTHER, 1.5, AttributeModifier.Operation.ADD_VALUE);
            wear(Map.of(id(Attributes.ARMOR), SealEntry.ofCeiling(25.0), id(Attributes.KNOCKBACK_RESISTANCE), SealEntry.ofCeiling(0.9)));
        });
        test.then(3, "gear past the stat's own limit", () -> {
            test.checkNear("40 points of armor (the game allows 30) are capped at 25", value(Attributes.ARMOR), 25.0);
            test.checkNear("150% knockback resistance (the game allows 100%) is capped at 90%", value(Attributes.KNOCKBACK_RESISTANCE), 0.9);
            clear(Attributes.ARMOR);
            clear(Attributes.KNOCKBACK_RESISTANCE);
            other(Attributes.LUCK, OTHER, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            other(Attributes.LUCK, OTHER_2, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            other(Attributes.ARMOR, OTHER, 5.0, AttributeModifier.Operation.ADD_VALUE);
            wear(Map.of(id(Attributes.LUCK), SealEntry.ofFloor(2.0),
                    id(Attributes.ARMOR), new SealEntry(Optional.of(6.0), Optional.of(10.0))));
        });
        test.then(3, "floors", () -> {
            test.checkNear("a floor of 2 on zero luck gives 2, even with luck multipliers", value(Attributes.LUCK), 2.0);
            test.check("a floor above the ceiling never lifts a stat past the ceiling (" + value(Attributes.ARMOR) + ")", value(Attributes.ARMOR) <= 6.0 + 1.0E-6);
            clear(Attributes.LUCK);
            clear(Attributes.ARMOR);
            flight = AttributeCatalog.byId(Identifier.fromNamespaceAndPath("neoforge", "creative_flight")).map(AttributeCatalog.Entry::holder).orElse(null);
            if (flight == null) return;
            other(flight, OTHER, 1.0, AttributeModifier.Operation.ADD_VALUE);
            carol.getAbilities().flying = true;
            Map<Identifier, SealEntry> seals = new HashMap<>();
            for (Identifier stat : SealDefinitions.sealableStats(SealDefinitions.FLIGHT, SealRules.DEFAULT)) seals.put(stat, SealEntry.ofCeiling(0.0));
            wear(seals);
        });
        test.then(3, "flight from another mod", () -> {
            if (flight != null) {
                test.check("the Flight preset stops flight that another mod gives", value(flight) == 0.0 && !carol.getAbilities().flying);
                wear(Map.of());
            }
        });
        test.then(3, "flight comes back", () -> {
            if (flight != null) {
                test.check("and gives it back when the seal lifts", value(flight) > 0.0);
                clear(flight);
            }
            wear(Map.of(id(Attributes.MAX_HEALTH), SealEntry.ofRatio(-1.0),
                    id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(Double.NaN),
                    id(Attributes.ARMOR), SealEntry.ofRatio(Double.NaN),
                    id(Attributes.STEP_HEIGHT), SealEntry.ofCeiling(Double.NEGATIVE_INFINITY),
                    id(Attributes.LUCK), SealEntry.ofFloor(Double.POSITIVE_INFINITY)));
        });
        test.then(3, "hand-edited limits", () -> {
            double health = value(Attributes.MAX_HEALTH);
            test.check("a negative percentage never raises the stat (max health " + health + ")", health >= 1.0 && health <= 20.0);
            test.checkNear("a limit that isn't a number is ignored", value(Attributes.MOVEMENT_SPEED), 0.1);
            double step = value(Attributes.STEP_HEIGHT);
            test.check("an endless limit stays in the stat's range (" + step + ")", step >= 0.0 && step <= 0.6 + 1.0E-6);
            test.check("an endless floor leaves a real number (" + value(Attributes.LUCK) + ")", Double.isFinite(value(Attributes.LUCK)));
            wear(Map.of());
        });
        test.then(3, "hand-edited limits lift", () -> {
            test.checkNear("max health is back to 20", value(Attributes.MAX_HEALTH), 20.0);
            dataChecks();
            configFileChecks();
            wear(Map.of(id(Attributes.MOVEMENT_SPEED), SealEntry.ofCeiling(0.05), id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(10.0)));
            other(Attributes.ATTACK_DAMAGE, OTHER, 7.0, AttributeModifier.Operation.ADD_VALUE);
        });
        test.then(3, "what the screen is told", () -> {
            attributePackets();
            CharmOfSealingItem.openMenu(carol, InteractionHand.MAIN_HAND);
            Double shown = null;
            for (var snapshot : attributePackets()) {
                if (snapshot.attribute().equals(Attributes.ATTACK_DAMAGE)) {
                    shown = snapshot.base();
                    for (AttributeModifier m : snapshot.modifiers()) shown += m.amount();
                }
            }
            // Apothic Attributes makes the game send it to everyone, and then the charm has nothing to add.
            if (!Attributes.ATTACK_DAMAGE.value().isClientSyncable()) {
                test.check("opening the charm tells the client its real attack damage, which the game never sends (" + shown + ")",
                        shown != null && Math.abs(shown - 8.0) < 1.0E-6);
            }
            carol.closeContainer();
            clear(Attributes.ATTACK_DAMAGE);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    "execute in minecraft:the_nether run tp " + NAME + " 0 100 0");
        });
        test.then(5, "changing dimension", () -> {
            carol = server.getPlayerList().getPlayerByName(NAME);
            test.check("the player is in the Nether", carol.level() == server.getLevel(net.minecraft.world.level.Level.NETHER));
            test.checkNear("seals hold after changing dimension", value(Attributes.MOVEMENT_SPEED), 0.05);
            carol = server.getPlayerList().respawn(carol, true, Entity.RemovalReason.CHANGED_DIMENSION);
        });
        test.then(3, "coming back from the End", () -> {
            test.checkNear("seals hold after coming back from the End", value(Attributes.MOVEMENT_SPEED), 0.05);
            CharmOfSealingItem.setProfile(carol.getMainHandItem(), CharmOfSealingItem.profile(carol.getMainHandItem()).withActive(false));
        });
        test.then(3, "off after coming back from the End", () -> {
            test.checkNear("and lift when the charm is switched off", value(Attributes.MOVEMENT_SPEED), 0.1);
            CharmOfSealingItem.setProfile(carol.getMainHandItem(), CharmOfSealingItem.profile(carol.getMainHandItem()).withActive(true));
        });
        test.then(3, "leaving with a seal on", () -> {
            test.checkNear("the seal is on before leaving", value(Attributes.MOVEMENT_SPEED), 0.05);
            server.getPlayerList().remove(carol);
            test.check("a seal isn't saved with the player, so a crash or removing the mod can't leave it stuck", !savedPlayer().contains("charmofsealing:seal_minecraft"));
            join();
        });
        test.then(3, "joining again", () -> {
            test.check("the charm keeps its seals and stays on after rejoining", CharmOfSealingItem.profile(carol.getMainHandItem()).active()
                    && CharmOfSealingItem.profile(carol.getMainHandItem()).seals().size() == 2);
            test.checkNear("the seals apply again after rejoining", value(Attributes.MOVEMENT_SPEED), 0.05);
            carol.setHealth(0.0f);
            carol.getInventory().clearContent();
            carol = server.getPlayerList().respawn(carol, false, Entity.RemovalReason.KILLED);
        });
        test.then(3, "dying and losing the charm", () -> {
            test.checkNear("seals are gone after dying and losing the charm", value(Attributes.MOVEMENT_SPEED), 0.1);
            test.checkNear("and max health is back to 20", value(Attributes.MAX_HEALTH), 20.0);
        });
    }

    /** Seals every stat the player has, those of other mods included, first at half and then at a set value, boosted and not. */
    private void everyStat() {
        Map<Identifier, Double> plain = new HashMap<>();
        for (boolean boosted : new boolean[] {false, true}) {
            String when = boosted ? "with a boost" : "as it is";
            Map<Identifier, Double> before = new HashMap<>();
            Map<Identifier, SealEntry> limits = new HashMap<>();
            test.then(3, "every stat " + when + ": no seal", () -> wear(Map.of()));
            test.then(3, "every stat " + when + ": seal at half", () -> {
                for (AttributeCatalog.Entry stat : AttributeCatalog.forPlayer(carol)) {
                    if (!boosted) plain.put(stat.id(), value(stat.holder()));
                    if (boosted && !stat.isBoolean()) {
                        other(stat.holder(), OTHER, 0.7, AttributeModifier.Operation.ADD_VALUE);
                        other(stat.holder(), OTHER_2, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
                    }
                    before.put(stat.id(), value(stat.holder()));
                    limits.put(stat.id(), stat.isBoolean() ? SealEntry.ofCeiling(0.0) : SealEntry.ofRatio(0.5));
                }
                wear(limits);
            });
            test.then(3, "every stat " + when + ": sealed at half", () -> {
                checkEvery(when + ", at 50%", before, limits);
                for (AttributeCatalog.Entry stat : AttributeCatalog.forPlayer(carol)) {
                    double from = Math.max(stat.min(), -10.0);
                    limits.put(stat.id(), SealEntry.ofCeiling(stat.isBoolean() ? 0.0 : from + (before.get(stat.id()) - from) * 0.3));
                }
                wear(limits);
            });
            test.then(3, "every stat " + when + ": sealed at a value", () -> {
                checkEvery(when + ", at a set value", before, limits);
                for (AttributeCatalog.Entry stat : AttributeCatalog.forPlayer(carol)) clear(stat.holder());
                wear(Map.of());
            });
            test.then(3, "every stat " + when + ": free again", () -> {
                List<String> wrong = new ArrayList<>();
                for (AttributeCatalog.Entry stat : AttributeCatalog.forPlayer(carol)) {
                    double now = value(stat.holder());
                    if (Math.abs(now - plain.get(stat.id())) > 1.0E-6) wrong.add(stat.id() + " " + now + ", not " + plain.get(stat.id()));
                }
                test.check("every stat " + when + " comes back when its seal goes " + wrong, wrong.isEmpty());
                carol.setHealth(carol.getMaxHealth());
            });
        }
    }

    private void checkEvery(String what, Map<Identifier, Double> before, Map<Identifier, SealEntry> limits) {
        List<String> wrong = new ArrayList<>();
        for (AttributeCatalog.Entry stat : AttributeCatalog.forPlayer(carol)) {
            double unsealed = before.get(stat.id());
            double expected = stat.holder().value().sanitizeValue(limits.get(stat.id()).target(unsealed).orElse(unsealed));
            double now = value(stat.holder());
            if (Math.abs(now - expected) > 1.0E-6 * Math.max(1.0, Math.abs(expected))) wrong.add(stat.id() + " " + now + ", not " + expected + " (from " + unsealed + ")");
        }
        test.check("all " + before.size() + " stats are held " + what + " " + wrong, wrong.isEmpty());
    }

    /** A damaged config file must never be overwritten: what's in it is the owner's work. */
    private void configFileChecks() {
        Path file = CharmConfig.file();
        String good = null;
        try {
            good = Files.readString(file);
            CharmConfig inUse = new CharmConfig();
            inUse.charmWorksFrom = CharmConfig.WORKS_CHARM_SLOT;
            for (String damaged : List.of(
                    "{\n  \"charmWorksFrom\": \"charm_slot\",\n  \"unsealableStats\": [\"minecraft:max_hea",
                    "[1, 2]", "\u0000\u0000\u0000\u0000")) {
                CharmConfig.setForTest(inUse);
                Files.writeString(file, damaged);
                String problem = CharmConfig.reload();
                CharmConfig.refreshClient();
                test.check("a damaged config file is reported and left as it is: " + damaged.replace('\n', ' ').replace('\u0000', '0'),
                        problem != null && Files.readString(file).equals(damaged));
                test.check("and the settings in use stay", CharmConfig.get().rules().charmSlotOnly());
            }
            String typo = "{\"charmWorksFrom\": \"charmslot\", \"unsealableStats\": [\"max health\", \"minecraft:luck\"]}";
            Files.writeString(file, typo);
            String problem = CharmConfig.reload();
            test.check("a config value with a typo is reported and not deleted from the file", problem != null && Files.readString(file).equals(typo));
            test.check("and the values without a typo count", !SealRules.server().canSeal(id(Attributes.LUCK)));
            // The wrong kind of value, or a setting that doesn't exist: named in the report, and the rest of the file counts.
            for (String[] wrong : new String[][] {
                    {"allowFloors", "\"allowFloors\": \"yes\""}, {"allowFloors", "\"allowFloors\": 1"},
                    {"unsealableStats", "\"unsealableStats\": \"minecraft:luck\""}, {"unsealableStats", "\"unsealableStats\": [[\"minecraft:luck\"]]"},
                    {"charmWorksFrom", "\"charmWorksFrom\": [\"charm_slot\"]"}, {"client", "\"client\": true"},
                    {"showStatIds", "\"client\": {\"showStatIds\": \"on\"}"}, {"showstatids", "\"client\": {\"showstatids\": true}"},
                    {"allowfloors", "\"allowfloors\": true"}}) {
                String text = "{" + wrong[1] + ", \"" + (wrong[0].equals("unsealableStats") ? "allowFloors\": true}" : "unsealableStats\": [\"minecraft:armor\"]}");
                CharmConfig.setForTest(new CharmConfig());
                Files.writeString(file, text);
                String report = CharmConfig.reload();
                test.check("a wrong setting is named and not deleted from the file: " + text + " (" + report + ")",
                        report != null && report.contains(wrong[0]) && Files.readString(file).equals(text));
                test.check("and the rest of the file counts", wrong[0].equals("unsealableStats")
                        ? CharmConfig.get().allowFloors : !SealRules.server().canSeal(id(Attributes.ARMOR)));
            }
        } catch (IOException e) {
            test.check("the config file can be read and written: " + e, false);
        } finally {
            try {
                if (good != null) Files.writeString(file, good);
            } catch (IOException e) {
                test.check("the config file can be put back: " + e, false);
            }
            CharmConfig.setForTest(new CharmConfig());
        }
    }

    private void dataChecks() {
        // The config file may still name a stat the way Minecraft did before 1.21.2.
        CharmConfig config = new CharmConfig();
        config.unsealableStats = new ArrayList<>(List.of("generic.max_health"));
        CharmConfig.setForTest(config);
        test.check("a config that lists generic.max_health also blocks max_health", !SealRules.server().canSeal(id(Attributes.MAX_HEALTH)));
        CharmConfig.setForTest(new CharmConfig());

        Set<Identifier> long_ = new HashSet<>();
        for (int i = 0; i < 1100; i++) long_.add(Identifier.fromNamespaceAndPath("somemod", "stat_" + i));
        test.check("a very long list of unsealable stats can be sent to players", survives(SealRules.STREAM_CODEC, new SealRules(false, false, long_)));

        // Packets from a client that sends anything it likes.
        Map<Identifier, SealEntry> odd = new HashMap<>();
        odd.put(id(Attributes.MOVEMENT_SPEED), new SealEntry(Optional.of(Double.NEGATIVE_INFINITY), Optional.of(Double.NaN), Optional.of(-5.0)));
        odd.put(id(Attributes.MAX_HEALTH), SealEntry.ofCeiling(-Double.MAX_VALUE));
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, odd), carol);
        SealProfile saved = CharmOfSealingItem.profile(carol.getMainHandItem());
        test.check("the server keeps a client's percentage at 1% or more and drops endless values",
                saved.entry(id(Attributes.MOVEMENT_SPEED)).equals(SealEntry.ofRatio(SealEntry.MIN_RATIO)));
        test.check("the server keeps a client's limit in the stat's range", saved.ceiling(id(Attributes.MAX_HEALTH)).equals(Optional.of(1.0)));
        ItemStack mine = carol.getMainHandItem();
        carol.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STONE));
        UpdateSealsPayload.handle(new UpdateSealsPayload(InteractionHand.MAIN_HAND, odd), carol);
        test.check("saving seals onto something that isn't a charm does nothing", !carol.getMainHandItem().has(CharmOfSealing.sealProfile.get()));
        carol.setItemInHand(InteractionHand.MAIN_HAND, mine);

        // A charm made by a command or an editor can hold more seals than the screen would ever save.
        Map<Identifier, SealEntry> many = new HashMap<>();
        for (int i = 0; i < SealProfile.MAX_SEALS + 1; i++) many.put(Identifier.fromNamespaceAndPath("somemod", "stat_" + i), SealEntry.ofCeiling(1.0));
        test.check("a charm with more than " + SealProfile.MAX_SEALS + " seals can still be sent to its owner",
                survives(SealProfile.STREAM_CODEC, new SealProfile(many, true)));

        // One bad seal in saved data.
        DynamicOps<Tag> ops = server.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack stack = new ItemStack(CharmOfSealing.charm.get());
        CharmOfSealingItem.setProfile(stack, SealProfile.EMPTY.withSeals(Map.of(id(Attributes.LUCK), SealEntry.ofCeiling(1.0))).withActive(true));
        CompoundTag tag = (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
        CompoundTag bad = new CompoundTag();
        bad.putString("ceiling", "lots");
        CompoundTag components = (CompoundTag) tag.get("components");
        CompoundTag profile = (CompoundTag) components.get("charmofsealing:seal_profile");
        ((CompoundTag) profile.get("seals")).put("minecraft:armor", bad);
        ItemStack loaded = ItemStack.CODEC.parse(ops, tag).resultOrPartial(s -> {}).orElse(ItemStack.EMPTY);
        test.check("a charm with one unreadable seal isn't lost", CharmOfSealingItem.isCharm(loaded));
        test.check("and keeps its other seals", CharmOfSealingItem.profile(loaded).ceiling(id(Attributes.LUCK)).equals(Optional.of(1.0)));
    }

    // ---- helpers

    /** Whether this value gets through the network unchanged. */
    private static <T> boolean survives(StreamCodec<ByteBuf, T> codec, T value) {
        ByteBuf buf = Unpooled.buffer();
        try {
            codec.encode(buf, value);
            return codec.decode(buf).equals(value);
        } catch (RuntimeException e) {
            CharmOfSealing.LOG.info("CHARM SELFTEST   sending it failed: {}", e.toString());
            return false;
        } finally {
            buf.release();
        }
    }

    private void join() {
        // A real login reads the saved player before it joins; a fake one has to do it here.
        carol = test.join(NAME, player -> server.getPlayerList().loadPlayerData(new NameAndId(player.getGameProfile()))
                .ifPresent(tag -> player.load(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), tag))));
        channel = test.lastChannel();
    }

    private void wear(Map<Identifier, SealEntry> seals) {
        ItemStack charm = new ItemStack(CharmOfSealing.charm.get());
        CharmOfSealingItem.setProfile(charm, new SealProfile(seals, true));
        carol.setItemInHand(InteractionHand.MAIN_HAND, charm);
    }

    private void other(Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation operation) {
        carol.getAttribute(attribute).addTransientModifier(new AttributeModifier(id, amount, operation));
    }

    private void clear(Holder<Attribute> attribute) {
        carol.getAttribute(attribute).removeModifier(OTHER);
        carol.getAttribute(attribute).removeModifier(OTHER_2);
    }

    private double value(Holder<Attribute> attribute) {
        return carol.getAttributeValue(attribute);
    }

    /** Takes everything sent to the player so far and returns the attribute updates about them. */
    private List<ClientboundUpdateAttributesPacket.AttributeSnapshot> attributePackets() {
        List<ClientboundUpdateAttributesPacket.AttributeSnapshot> out = new ArrayList<>();
        channel.runPendingTasks();
        for (Object o = channel.readOutbound(); o != null; o = channel.readOutbound()) collect(o, out);
        return out;
    }

    private void collect(Object packet, List<ClientboundUpdateAttributesPacket.AttributeSnapshot> out) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            bundle.subPackets().forEach(p -> collect(p, out));
        } else if (packet instanceof ClientboundUpdateAttributesPacket update && update.getEntityId() == carol.getId()) {
            out.addAll(update.getValues());
        }
    }

    private String savedPlayer() {
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(carol.getUUID() + ".dat");
        try {
            String text = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).toString();
            test.check("the player was saved with the charm", text.contains("charmofsealing:charm_of_sealing"));
            return text;
        } catch (IOException e) {
            test.check("the saved player can be read: " + e, false);
            return "";
        }
    }

    private static Identifier id(Holder<Attribute> attribute) {
        return attribute.unwrapKey().orElseThrow().identifier();
    }
}
