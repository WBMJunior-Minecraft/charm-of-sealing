package net.wbmjunior.charmofsealing.clienttest;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * A real-client test of the charm's screen on 1.21.1, where Fabric has no client game test API. It makes a
 * world, opens the charm, and clicks the on/off button and Save through the screen's own mouse handling,
 * checking the screen and the player's health without closing the screen. Runs only when the
 * charmofsealing.clienttest system property is set, and quits the game when done.
 */
public final class ClientScreenTest implements ClientModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("Charm of Sealing client test");
    private static final ResourceLocation MAX_HEALTH = ResourceLocation.withDefaultNamespace("max_health");
    private static final ResourceLocation MOVEMENT_SPEED = ResourceLocation.withDefaultNamespace("movement_speed");
    private static final ResourceLocation LUCK = ResourceLocation.withDefaultNamespace("luck");
    private static final ResourceLocation WATER_MOVEMENT = ResourceLocation.withDefaultNamespace("water_movement_efficiency");

    private final List<String> failures = new ArrayList<>();
    private int step;
    private boolean[] blurred;
    private int[] pointed;
    private int wait;
    private int ticks;

    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("charmofsealing.clienttest")) return;
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(Minecraft mc) {
        ticks++;
        if (ticks > 20 * 240) {
            failures.add("the test finished in time (stuck at step " + step + ")");
            finish(mc);
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        try {
            run(mc);
        } catch (Throwable t) {
            LOG.error("CHARM CLIENTTEST FAIL: step {} threw", step, t);
            failures.add("step " + step + " threw " + t);
            finish(mc);
        }
    }

    private void run(Minecraft mc) throws Exception {
        switch (step) {
            case 0 -> {
                // Wait for loading to finish. A first launch shows the accessibility screen before the title screen.
                if (mc.getOverlay() != null || mc.screen == null) return;
                if (!(mc.screen instanceof TitleScreen)) {
                    LOG.info("CHARM CLIENTTEST starting from {}", mc.screen.getClass().getSimpleName());
                    mc.options.onboardAccessibility = false;
                    mc.setScreen(new TitleScreen());
                    return;
                }
                List<String> packs = mc.getResourcePackRepository().getAvailablePacks().stream()
                        .filter(pack -> pack.getId().contains(CharmOfSealing.MOD_ID) && !pack.getCompatibility().isCompatible())
                        .map(pack -> pack.getId() + " is " + pack.getCompatibility()).toList();
                check(packs.isEmpty(), "the game takes the mod's resources as made for this version " + packs);
                LevelSettings settings = new LevelSettings("charm-clienttest", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                        true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("charm-clienttest", settings, new WorldOptions(1L, false, false),
                        WorldPresets::createNormalWorldDimensions, mc.screen);
                step = 1;
            }
            case 1 -> {
                if (mc.player == null || mc.level == null || mc.screen != null || mc.getSingleplayerServer() == null) return;
                // Hand the player a charm, then open it once the client has the charm in hand, as a right-click would.
                runOnServer(mc, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CharmOfSealing.charm.get())));
                step = 10;
                wait = 10;
            }
            case 10 -> {
                if (!CharmOfSealingItem.isCharm(mc.player.getMainHandItem())) return;
                runOnServer(mc, player -> CharmOfSealingItem.openMenu(player, InteractionHand.MAIN_HAND));
                step = 2;
                wait = 10;
            }
            case 2 -> {
                if (!(mc.screen instanceof SealingScreen screen)) return;
                check(!screen.getMenu().profile().active(), "a new charm starts off");
                check(text(screen, "toggleButton").equals("Turn on"), "the button on an off charm says Turn on");
                working(screen).put(MAX_HEALTH, SealEntry.ofRatio(0.5));
                call(screen, "recomputeDirty");
                click(screen, "toggleButton");
                step = 3;
                wait = 20;
            }
            case 3 -> {
                SealingScreen screen = screen(mc);
                SealProfile profile = screen.getMenu().profile();
                check(profile.active(), "Turn on shows the charm on while the screen is still open");
                check(text(screen, "toggleButton").equals("Turn off"), "the button on a charm that is on says Turn off");
                check(profile.entry(MAX_HEALTH).ratio().equals(Optional.of(0.5)), "turning the charm on saves the unsaved 50% health seal");
                check(!(Boolean) call(screen, "dirty"), "nothing is left unsaved after turning on");
                float[] health = onServer(mc, player -> new float[] {player.getMaxHealth(), player.getHealth()});
                LOG.info("CHARM CLIENTTEST max health {}, health {}", health[0], health[1]);
                check(Math.abs(health[0] - 10f) < 0.01f, "a 50% health seal halves max health");
                check(health[1] <= 10.01f, "health drops to the sealed max");
                check(mc.player.getMaxHealth() <= 10.01f && mc.player.getHealth() <= 10.01f, "the client sees 10 max health");
                working(screen).put(MAX_HEALTH, SealEntry.ofRatio(0.75));
                call(screen, "recomputeDirty");
                click(screen, "saveButton");
                step = 4;
                wait = 20;
            }
            case 4 -> {
                SealingScreen screen = screen(mc);
                check(screen.getMenu().profile().entry(MAX_HEALTH).ratio().equals(Optional.of(0.75)),
                        "Save puts the changed seal on the charm while the screen is open");
                float max = onServer(mc, ServerPlayer::getMaxHealth);
                check(Math.abs(max - 15f) < 0.01f, "the saved 75% health seal sets max health to 15");
                click(screen, "toggleButton");
                step = 5;
                wait = 20;
            }
            case 5 -> {
                SealingScreen screen = screen(mc);
                check(!screen.getMenu().profile().active(), "Turn off shows the charm off while the screen is still open");
                check(text(screen, "toggleButton").equals("Turn on"), "the button says Turn on again");
                float max = onServer(mc, ServerPlayer::getMaxHealth);
                check(Math.abs(max - 20f) < 0.01f, "turning the charm off gives back full max health");
                // One stat that belongs to a preset: the preset's chip must stay unlit. Movement speed is in Swimming.
                working(screen).put(MOVEMENT_SPEED, SealEntry.ofCeiling(0.05));
                call(screen, "updatePresetChips");
                AbstractWidget swimming = swimmingChip(screen);
                check(!lit(swimming), "sealing only movement speed leaves the Swimming preset unlit");
                double x = swimming.getX() + swimming.getWidth() / 2.0;
                double y = swimming.getY() + swimming.getHeight() / 2.0;
                screen.mouseClicked(x, y, 0);
                screen.mouseReleased(x, y, 0);
                step = 6;
                wait = 2;
            }
            case 6 -> {
                SealingScreen screen = screen(mc);
                check(lit(swimmingChip(screen)), "clicking a half-set preset seals the rest and lights it");
                check(working(screen).containsKey(WATER_MOVEMENT), "the preset adds the stats that were missing");
                check(SealEntry.ofCeiling(0.05).equals(working(screen).get(MOVEMENT_SPEED)), "the preset keeps the movement speed seal already set");
                // The second search in one visit must not start with the first one's words.
                call(screen, "openPicker");
                ((EditBox) field(screen, "search")).setValue("luck");
                call(screen, "showMain");
                call(screen, "openPicker");
                check(((EditBox) field(screen, "search")).getValue().isEmpty(), "the search box is empty when the picker opens again");
                call(screen, "showMain");
                // Attack damage is a stat the server never tells the client, so the screen needs help to show it.
                // Closed first and opened a little later, or the server could still be closing the old screen.
                mc.player.closeContainer();
                step = 60;
                wait = 10;
            }
            case 60 -> {
                runOnServer(mc, player -> {
                    player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 600, 1));
                    CharmOfSealingItem.openMenu(player, InteractionHand.MAIN_HAND);
                });
                step = 7;
                wait = 20;
            }
            case 7 -> {
                SealingScreen screen = screen(mc);
                double real = onServer(mc, player -> player.getAttributeValue(Attributes.ATTACK_DAMAGE));
                Object row = ((Map<?, ?>) field(screen, "byId")).get(ResourceLocation.withDefaultNamespace("attack_damage"));
                Method unsealed = SealingScreen.class.getDeclaredMethod("unsealed", row.getClass());
                unsealed.setAccessible(true);
                double shown = (Double) unsealed.invoke(screen, row);
                check(Math.abs(real - shown) < 1.0E-6, "the screen shows the real attack damage (" + real + ", not " + shown + ")");
                screen.onClose();
                step = 8;
                wait = 20;
            }
            case 8 -> {
                double after = mc.player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                check(Math.abs(after - 1.0) < 1.0E-6, "closing the screen puts the client's own attack damage back (" + after + ")");
                runOnServer(mc, player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CharmOfSealing.charm.get())));
                step = 79;
                wait = 10;
            }
            case 79 -> {
                runOnServer(mc, player -> CharmOfSealingItem.openMenu(player, InteractionHand.MAIN_HAND));
                step = 80;
                wait = 20;
            }
            case 80 -> {
                // The server's rules change while the screen is open, as when someone else reloads the config.
                SealingScreen screen = screen(mc);
                check(stats(screen).containsKey(MAX_HEALTH), "max health can be sealed by default");
                rules(mc, "minecraft:max_health", true);
                step = 81;
                wait = 20;
            }
            case 81 -> {
                SealingScreen screen = screen(mc);
                check(!stats(screen).containsKey(MAX_HEALTH) && stats(screen).containsKey(MOVEMENT_SPEED),
                        "an open screen stops offering a stat the server no longer allows");
                // And they change without the screen hearing of it before Save is pressed.
                rules(mc, "minecraft:movement_speed", false);
                working(screen).put(MOVEMENT_SPEED, SealEntry.ofCeiling(0.05));
                working(screen).put(LUCK, SealEntry.ofCeiling(0.5));
                call(screen, "recomputeDirty");
                click(screen, "saveButton");
                step = 82;
                wait = 20;
            }
            case 82 -> {
                SealingScreen screen = screen(mc);
                check(screen.getMenu().profile().seals().keySet().equals(Set.of(LUCK)), "the server leaves out the stat it doesn't allow");
                check(working(screen).keySet().equals(Set.of(LUCK)), "the screen shows what was really saved (" + working(screen).keySet() + ")");
                check(!(Boolean) call(screen, "dirty"), "and doesn't call it unsaved");
                boolean[] blurred = new boolean[1];
                this.blurred = blurred;
                mc.setScreen(new SealingScreen(screen.getMenu(), mc.player.getInventory(), screen.getTitle()) {
                    @Override
                    protected void renderBlurredBackground(float partialTick) {
                        blurred[0] = true;
                        super.renderBlurredBackground(partialTick);
                    }
                });
                step = 83;
                wait = 20;
            }
            case 83 -> {
                check(!blurred[0], "the world behind the screen stays sharp, as with the game's own item screens");
                CharmConfig.setForTest(new CharmConfig());
                // The pointer on the first seal in the list, which should say what the seal does.
                AbstractWidget list = (AbstractWidget) field(screen(mc), "sealList");
                point(mc, list.getX() + 20, list.getY() + 4);
                step = 84;
                wait = 5;
            }
            case 84 -> {
                AbstractWidget list = (AbstractWidget) field(screen(mc), "sealList");
                pointed = above(mc, list.getX() + 20, list.getY() + 4);
                point(mc, 1, 1);
                step = 85;
                wait = 5;
            }
            case 85 -> {
                AbstractWidget list = (AbstractWidget) field(screen(mc), "sealList");
                int[] plain = above(mc, list.getX() + 20, list.getY() + 4);
                int changed = 0;
                for (int i = 0; i < plain.length; i++) if (plain[i] != pointed[i]) changed++;
                check(changed > plain.length / 2, "pointing at a seal in the list shows what it does (" + changed + " of " + plain.length + " pixels)");
                finish(mc);
            }
            default -> {
            }
        }
    }

    /** Moves the game's pointer to this spot on the screen, in the screen's own units. */
    private static void point(Minecraft mc, int x, int y) throws Exception {
        double scale = mc.getWindow().getGuiScale();
        for (String axis : new String[] {"xpos", "ypos"}) {
            Field f = MouseHandler.class.getDeclaredField(axis);
            f.setAccessible(true);
            f.setDouble(mc.mouseHandler, (axis.equals("xpos") ? x : y) * scale);
        }
    }

    /** What the last frame shows just above and to the right of a spot, where the game puts tooltips. */
    private static int[] above(Minecraft mc, int x, int y) {
        int scale = (int) mc.getWindow().getGuiScale();
        try (NativeImage image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int w = 26 * scale;
            int h = 9 * scale;
            int[] out = new int[w * h];
            for (int i = 0; i < out.length; i++) out[i] = image.getPixelRGBA((x + 14) * scale + i % w, (y - 14) * scale + i / w);
            return out;
        }
    }

    /** Changes the server's config to one unsealable stat, and tells the player only if asked to. */
    private static void rules(Minecraft mc, String unsealable, boolean tell) {
        runOnServer(mc, player -> {
            var config = new CharmConfig();
            config.unsealableStats = new ArrayList<>(List.of(unsealable));
            CharmConfig.setForTest(config);
            if (tell) CharmOfSealing.sendRules(player);
        });
    }

    private static Map<?, ?> stats(SealingScreen screen) throws Exception {
        return (Map<?, ?>) field(screen, "byId");
    }

    private void finish(Minecraft mc) {
        step = 99;
        if (failures.isEmpty()) LOG.info("CHARM CLIENTTEST PASSED");
        else LOG.error("CHARM CLIENTTEST FAILED: {}", failures);
        mc.stop();
    }

    private void check(boolean ok, String what) {
        if (ok) {
            LOG.info("CHARM CLIENTTEST ok: {}", what);
        } else {
            LOG.error("CHARM CLIENTTEST FAIL: {}", what);
            failures.add(what);
        }
    }

    private static AbstractWidget swimmingChip(SealingScreen screen) throws Exception {
        return (AbstractWidget) ((java.util.List<?>) field(screen, "presetChips")).get(0);
    }

    private static boolean lit(AbstractWidget chip) throws Exception {
        Field f = chip.getClass().getDeclaredField("lit");
        f.setAccessible(true);
        return f.getBoolean(chip);
    }

    private static SealingScreen screen(Minecraft mc) {
        if (mc.screen instanceof SealingScreen screen) return screen;
        throw new AssertionError("The charm's screen isn't open: " + mc.screen);
    }

    /** Clicks the middle of a widget through the screen's own mouse handling, as a left click. */
    private static void click(SealingScreen screen, String name) throws Exception {
        AbstractWidget w = (AbstractWidget) field(screen, name);
        double x = w.getX() + w.getWidth() / 2.0;
        double y = w.getY() + w.getHeight() / 2.0;
        boolean handled = screen.mouseClicked(x, y, 0);
        screen.mouseReleased(x, y, 0);
        LOG.info("CHARM CLIENTTEST clicked {} ({}): handled {}", name, w.getMessage().getString(), handled);
    }

    private static String text(SealingScreen screen, String name) throws Exception {
        return ((AbstractWidget) field(screen, name)).getMessage().getString();
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, SealEntry> working(SealingScreen screen) throws Exception {
        return (Map<ResourceLocation, SealEntry>) field(screen, "working");
    }

    private static Object field(SealingScreen screen, String name) throws Exception {
        Field f = SealingScreen.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(screen);
    }

    private static Object call(SealingScreen screen, String name) throws Exception {
        Method m = SealingScreen.class.getDeclaredMethod(name);
        m.setAccessible(true);
        return m.invoke(screen);
    }

    private interface PlayerFn<T> {
        T apply(ServerPlayer player);
    }

    private interface PlayerAction {
        void accept(ServerPlayer player);
    }

    private static void runOnServer(Minecraft mc, PlayerAction action) {
        onServer(mc, p -> {
            action.accept(p);
            return null;
        });
    }

    private static <T> T onServer(Minecraft mc, PlayerFn<T> fn) {
        var server = mc.getSingleplayerServer();
        AtomicReference<T> result = new AtomicReference<>();
        server.submit(() -> result.set(fn.apply(server.getPlayerList().getPlayers().get(0)))).join();
        return result.get();
    }
}
