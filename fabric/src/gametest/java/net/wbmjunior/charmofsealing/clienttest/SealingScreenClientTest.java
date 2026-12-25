package net.wbmjunior.charmofsealing.clienttest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Opens the charm's screen in a real client and uses it the way a player would: real mouse moves and
 * clicks, not calls into the screen. Checks that "+ Add a seal" opens the picker and that clicking a
 * stat there adds a seal for it, and that the on/off button and Save change the charm while the screen
 * stays open, with the player's health sealed to match. Screenshots of each step land in the run's screenshots folder.
 */
public class SealingScreenClientTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("Charm of Sealing screen test");
    private static final int ROW_H = 14;
    private static final int LEFT_CTRL = 64;
    private static final java.util.List<String> failures = new java.util.ArrayList<>();

    @Override
    public void runTest(ClientGameTestContext ctx) {
        ctx.getInput().resizeWindow(1280, 720);
        ctx.waitTicks(2);
        try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("give @a charmofsealing:charm_of_sealing");
            ctx.waitTicks(5);
            world.getServer().runOnServer(server ->
                    CharmOfSealingItem.openMenu(server.getPlayerList().getPlayers().get(0), InteractionHand.MAIN_HAND));
            ctx.waitForScreen(SealingScreen.class);
            ctx.waitTicks(5);
            ctx.takeScreenshot("charm-1-main");

            // Open the picker with a real click on "+ Add a seal".
            AbstractWidget add = widget(ctx, "addButton");
            clickCentre(ctx, add, "the Add a seal button");
            if (!check(ctx, "PICK".equals(field(ctx, "view").toString()), "+ Add a seal opens the picker")) {
                directClick(ctx, add.getX() + add.getWidth() / 2, add.getY() + add.getHeight() / 2, "the Add a seal button");
            }
            ctx.takeScreenshot("charm-2-picker");

            // Click the first stat in the picker. Row 0 can be a group header, so click row 1 when it is.
            AbstractWidget pick = widget(ctx, "pickList");
            int working = workingSize(ctx);
            int rowY = pick.getY() + 1 + ROW_H + ROW_H / 2;
            clickAt(ctx, pick.getX() + 20, rowY, "a stat in the picker");
            ctx.takeScreenshot("charm-3-after-picking");
            check(ctx, "MAIN".equals(field(ctx, "view").toString()), "clicking a stat in the picker goes back to the seal list");
            if (!check(ctx, workingSize(ctx) == working + 1, "clicking a stat in the picker adds a seal for it")) {
                directClick(ctx, pick.getX() + 20, rowY, "a stat in the picker");
            }

            // Back in the main view, click the new seal in the list and check it stays selected.
            AbstractWidget seals = widget(ctx, "sealList");
            clickAt(ctx, seals.getX() + 20, seals.getY() + 1 + ROW_H / 2, "the first seal in the list");
            check(ctx, field(ctx, "selected") != null, "clicking a seal in the list selects it");
            ctx.takeScreenshot("charm-4-seal-selected");

            // A 50% health seal, as if set in the editor, then the on/off button pressed with a real click
            // while the seal is still unsaved. The screen must show the charm on without being closed, the
            // seal must be saved, and the player's health must be sealed.
            ctx.runOnClient(mc -> {
                working(mc).put(MAX_HEALTH, SealEntry.ofRatio(0.5));
                call(mc, "recomputeDirty");
            });
            check(ctx, !clientProfile(ctx).active(), "a new charm starts off");
            check(ctx, buttonText(ctx, "toggleButton").equals(Component.translatable("charmofsealing.screen.turn_on").getString()),
                    "the button on an off charm says Turn on");
            clickCentre(ctx, widget(ctx, "toggleButton"), "the Turn on button");
            ctx.waitTicks(10);
            ctx.takeScreenshot("charm-5-turned-on");
            check(ctx, clientProfile(ctx).active(), "Turn on shows the charm on while the screen is still open");
            check(ctx, buttonText(ctx, "toggleButton").equals(Component.translatable("charmofsealing.screen.turn_off").getString()),
                    "the button on a charm that is on says Turn off");
            check(ctx, clientProfile(ctx).entry(MAX_HEALTH).ratio().equals(Optional.of(0.5)),
                    "turning the charm on saves the unsaved 50% health seal");
            check(ctx, !(Boolean) ctx.computeOnClient(mc -> call(mc, "dirty")), "nothing is left unsaved after turning on");
            float[] health = world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().get(0);
                return new float[] {player.getMaxHealth(), player.getHealth()};
            });
            LOG.info("CHARM CLIENTTEST max health {}, health {}", health[0], health[1]);
            check(ctx, Math.abs(health[0] - 10.0f) < 0.01f, "a 50% health seal halves the player's max health");
            check(ctx, health[1] <= 10.0f + 0.01f, "the player's health drops to the sealed max");

            // Change the seal and save it with a real click on Save: the screen must keep up.
            ctx.runOnClient(mc -> {
                working(mc).put(MAX_HEALTH, SealEntry.ofRatio(0.75));
                call(mc, "recomputeDirty");
            });
            clickCentre(ctx, widget(ctx, "saveButton"), "the Save button");
            ctx.waitTicks(10);
            check(ctx, clientProfile(ctx).entry(MAX_HEALTH).ratio().equals(Optional.of(0.75)),
                    "Save puts the changed seal on the charm while the screen is open");
            float maxAfterSave = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getMaxHealth());
            check(ctx, Math.abs(maxAfterSave - 15.0f) < 0.01f, "the saved 75% health seal sets max health to 15");

            // Turn it off again with a real click.
            clickCentre(ctx, widget(ctx, "toggleButton"), "the Turn off button");
            ctx.waitTicks(10);
            ctx.takeScreenshot("charm-6-turned-off");
            check(ctx, !clientProfile(ctx).active(), "Turn off shows the charm off while the screen is still open");
            float maxOff = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getMaxHealth());
            check(ctx, Math.abs(maxOff - 20.0f) < 0.01f, "turning the charm off gives back full max health");

            // One stat that belongs to a preset: the preset's chip must stay unlit. Movement speed is in Swimming.
            ctx.runOnClient(mc -> {
                working(mc).put(MOVEMENT_SPEED, SealEntry.ofCeiling(0.05));
                call(mc, "updatePresetChips");
            });
            AbstractWidget swimming = (AbstractWidget) ((java.util.List<?>) field(ctx, "presetChips")).get(0);
            check(ctx, !lit(ctx, swimming), "sealing only movement speed leaves the Swimming preset unlit");
            clickCentre(ctx, swimming, "the Swimming preset");
            ctx.waitTicks(2);
            ctx.takeScreenshot("charm-7-swimming-preset");
            check(ctx, lit(ctx, swimming), "clicking a half-set preset seals the rest and lights it");
            check(ctx, ctx.computeOnClient(mc -> working(mc).containsKey(WATER_MOVEMENT)), "the preset adds the stats that were missing");
            check(ctx, ctx.computeOnClient(mc -> SealEntry.ofCeiling(0.05).equals(working(mc).get(MOVEMENT_SPEED))),
                    "the preset keeps the movement speed seal already set");

            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(2);
            keyboard(ctx, world);
            hiddenStats(ctx, world);
            rulesChange(ctx, world);
            travel(ctx, world);
        }
        if (!failures.isEmpty()) throw new AssertionError("Charm of Sealing screen test failed: " + failures);
        LOG.info("CHARM CLIENTTEST PASSED");
    }

    /** Uses the screen from the keyboard only, with real key presses. */
    private static void keyboard(ClientGameTestContext ctx, TestSingleplayerContext world) {
        open(ctx, world, null);
        control(ctx, InputConstants.KEY_F);
        check(ctx, "PICK".equals(field(ctx, "view").toString()), "Ctrl+F opens the stat picker");
        if ("MAIN".equals(field(ctx, "view").toString())) ctx.runOnClient(mc -> call(mc, "openPicker"));
        ctx.getInput().typeChars("luck");
        ctx.waitTicks(2);
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.waitTicks(2);
        check(ctx, ctx.computeOnClient(mc -> working(mc).containsKey(LUCK)), "Enter in the search box adds the first stat found");
        if ("PICK".equals(field(ctx, "view").toString())) {
            ctx.runOnClient(mc -> {
                working(mc).put(LUCK, SealEntry.ofCeiling(0.0));
                call(mc, "showMain");
            });
        }
        ctx.runOnClient(mc -> call(mc, "openPicker"));
        ctx.waitTicks(2);
        check(ctx, ctx.computeOnClient(mc -> ((EditBox) fieldOf(mc, "search")).getValue()).isEmpty(), "the search box is empty when the picker opens again");
        ctx.runOnClient(mc -> call(mc, "showMain"));
        control(ctx, InputConstants.KEY_S);
        ctx.waitTicks(5);
        check(ctx, clientProfile(ctx).seals().containsKey(LUCK), "Ctrl+S saves the seals");

        // Reopened, the list has the focus. Down selects the seal, Enter goes to its box, Escape leaves the box.
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
        open(ctx, world, null);
        ctx.getInput().pressKey(InputConstants.KEY_DOWN);
        ctx.waitTicks(2);
        check(ctx, field(ctx, "selected") != null, "the down arrow selects a seal in the list");
        ctx.getInput().pressKey(InputConstants.KEY_RETURN);
        ctx.waitTicks(2);
        check(ctx, focused(ctx, "ceilingBox"), "Enter on a seal goes to its limit");
        if (!focused(ctx, "ceilingBox")) {
            if (ctx.computeOnClient(mc -> mc.gui.screen() == null)) open(ctx, world, null);
            clickAt(ctx, widget(ctx, "sealList").getX() + 20, widget(ctx, "sealList").getY() + 1 + ROW_H / 2, "the first seal");
        }
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitTicks(2);
        check(ctx, focused(ctx, "sealList"), "Escape leaves the limit box");
        if (!focused(ctx, "sealList")) ctx.runOnClient(mc -> mc.gui.screen().setFocused((GuiEventListener) fieldOf(mc, "sealList")));
        int before = workingSize(ctx);
        ctx.getInput().pressKey(InputConstants.KEY_DELETE);
        ctx.waitTicks(2);
        check(ctx, workingSize(ctx) == before - 1, "Delete removes the selected seal");
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
        ctx.waitTicks(2);
        open(ctx, world, null);
        ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
        ctx.waitTicks(3);
        check(ctx, ctx.computeOnClient(mc -> mc.gui.screen() == null), "Escape closes the screen");
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
    }

    /** Attack damage is a stat the server never tells the client, so the screen needs help to show it. */
    private static void hiddenStats(ClientGameTestContext ctx, TestSingleplayerContext world) {
        open(ctx, world, "effect give @a minecraft:strength 600 1");
        double real = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().get(0).getAttributeValue(Attributes.ATTACK_DAMAGE));
        double shown = ctx.computeOnClient(mc -> {
            try {
                Object row = ((Map<?, ?>) fieldOf(mc, "byId")).get(Identifier.withDefaultNamespace("attack_damage"));
                Method unsealed = SealingScreen.class.getDeclaredMethod("unsealed", row.getClass());
                unsealed.setAccessible(true);
                return (Double) unsealed.invoke(mc.gui.screen(), row);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        LOG.info("CHARM CLIENTTEST attack damage: server {}, screen {}", real, shown);
        check(ctx, Math.abs(real - shown) < 1.0E-6, "the screen shows the real attack damage (" + real + ", not " + shown + ")");
        ctx.runOnClient(mc -> mc.gui.screen().onClose());
        ctx.waitTicks(5);
        double after = ctx.computeOnClient(mc -> mc.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        check(ctx, Math.abs(after - 1.0) < 1.0E-6, "closing the screen puts the client's own attack damage back (" + after + ")");
    }

    /** The server's rules can change while the screen is open, as when someone else reloads the config. */
    private static void rulesChange(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("clear @a");
        world.getServer().runCommand("give @a charmofsealing:charm_of_sealing");
        ctx.waitTicks(5);
        open(ctx, world, null);
        check(ctx, stats(ctx).containsKey(MAX_HEALTH), "max health can be sealed by default");
        rules(world, "minecraft:max_health", true);
        ctx.waitTicks(10);
        check(ctx, !stats(ctx).containsKey(MAX_HEALTH) && stats(ctx).containsKey(MOVEMENT_SPEED),
                "an open screen stops offering a stat the server no longer allows");
        // And they change without the screen hearing of it before Save is pressed.
        rules(world, "minecraft:movement_speed", false);
        ctx.runOnClient(mc -> {
            working(mc).put(MOVEMENT_SPEED, SealEntry.ofCeiling(0.05));
            working(mc).put(LUCK, SealEntry.ofCeiling(0.5));
            call(mc, "recomputeDirty");
        });
        clickCentre(ctx, widget(ctx, "saveButton"), "the Save button");
        ctx.waitTicks(10);
        check(ctx, clientProfile(ctx).seals().keySet().equals(Set.of(LUCK)), "the server leaves out the stat it doesn't allow");
        String shown = ctx.computeOnClient(mc -> working(mc).keySet().toString());
        check(ctx, shown.equals(Set.of(LUCK).toString()), "the screen shows what was really saved (" + shown + ")");
        check(ctx, !(Boolean) ctx.computeOnClient(mc -> call(mc, "dirty")), "and doesn't call it unsaved");
        world.getServer().runOnServer(server -> CharmConfig.setForTest(new CharmConfig()));
        ctx.runOnClient(mc -> mc.gui.setScreen(null));
        ctx.waitTicks(3);
    }

    /** Changes the server's config to one unsealable stat, and tells the player only if asked to. */
    private static void rules(TestSingleplayerContext world, String unsealable, boolean tell) {
        world.getServer().runOnServer(server -> {
            var config = new CharmConfig();
            config.unsealableStats = new ArrayList<>(List.of(unsealable));
            CharmConfig.setForTest(config);
            if (tell) CharmOfSealing.sendRules(server.getPlayerList().getPlayers().get(0));
        });
    }

    private static Map<?, ?> stats(ClientGameTestContext ctx) {
        return (Map<?, ?>) field(ctx, "byId");
    }

    /** The wearer's own game must know about the seal after a portal and after dying, or they'd move at the wrong speed. */
    private static void travel(ClientGameTestContext ctx, TestSingleplayerContext world) {
        world.getServer().runCommand("gamerule keep_inventory true");
        world.getServer().runOnServer(server -> CharmOfSealingItem.setProfile(server.getPlayerList().getPlayers().get(0).getMainHandItem(),
                SealProfile.EMPTY.withSeals(Map.of(MOVEMENT_SPEED, SealEntry.ofCeiling(0.05))).withActive(true)));
        ctx.waitTicks(10);
        checkClientSpeed(ctx, "the client knows the seal");
        world.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 120 0");
        ctx.waitTicks(60);
        checkClientSpeed(ctx, "the client knows the seal after going to the Nether");
        world.getServer().runCommand("kill @a");
        ctx.waitTicks(10);
        ctx.runOnClient(mc -> {
            mc.player.respawn();
            mc.gui.setScreen(null);
        });
        ctx.waitTicks(60);
        check(ctx, ctx.computeOnClient(mc -> mc.player.isAlive()), "the player respawned");
        checkClientSpeed(ctx, "the client knows the seal after dying with keepInventory");
    }

    private static void checkClientSpeed(ClientGameTestContext ctx, String what) {
        double speed = ctx.computeOnClient(mc -> mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED));
        check(ctx, Math.abs(speed - 0.05) < 1.0E-6, what + " (speed " + speed + ")");
    }

    private static void open(ClientGameTestContext ctx, TestSingleplayerContext world, String command) {
        if (command != null) world.getServer().runCommand(command);
        ctx.waitTicks(3);
        world.getServer().runOnServer(server ->
                CharmOfSealingItem.openMenu(server.getPlayerList().getPlayers().get(0), InteractionHand.MAIN_HAND));
        ctx.waitForScreen(SealingScreen.class);
        ctx.waitTicks(3);
    }

    private static void control(ClientGameTestContext ctx, int key) {
        // The test API's key presses never carry Ctrl, so this one goes straight to the screen.
        ctx.runOnClient(mc -> mc.gui.screen().keyPressed(new KeyEvent(key, 0, LEFT_CTRL, false)));
        ctx.waitTicks(2);
    }

    private static boolean focused(ClientGameTestContext ctx, String widget) {
        return ctx.computeOnClient(mc -> mc.gui.screen() instanceof SealingScreen screen && screen.getFocused() == fieldOf(mc, widget));
    }

    private static void clickCentre(ClientGameTestContext ctx, AbstractWidget w, String what) {
        clickAt(ctx, w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2, what);
    }

    /** Moves the real cursor to this GUI position and clicks the left button, logging what's under it. */
    private static void clickAt(ClientGameTestContext ctx, int guiX, int guiY, String what) {
        double[] window = ctx.computeOnClient(mc -> {
            var win = mc.getWindow();
            double sx = (double) win.getScreenWidth() / win.getGuiScaledWidth();
            double sy = (double) win.getScreenHeight() / win.getGuiScaledHeight();
            return new double[] {(guiX + 0.5) * sx, (guiY + 0.5) * sy};
        });
        ctx.getInput().setCursorPos(window[0], window[1]);
        ctx.waitTicks(2);
        String under = ctx.computeOnClient(mc -> {
            var win = mc.getWindow();
            double mx = mc.mouseHandler.getScaledXPos(win);
            double my = mc.mouseHandler.getScaledYPos(win);
            return String.format("%s; the game puts the mouse at %.1f,%.1f (window %dx%d, screen %dx%d, gui %dx%d, scale %d), over %s",
                    describe(mc.gui.screen(), mc.gui.screen().getChildAt(guiX + 0.5, guiY + 0.5).orElse(null)),
                    mx, my, win.getWidth(), win.getHeight(), win.getScreenWidth(), win.getScreenHeight(),
                    win.getGuiScaledWidth(), win.getGuiScaledHeight(), win.getGuiScale(),
                    describe(mc.gui.screen(), mc.gui.screen().getChildAt(mx, my).orElse(null)));
        });
        LOG.info("CHARM CLIENTTEST clicking {} at {},{}: the screen sends a click there to {}", what, guiX, guiY, under);
        ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTicks(3);
        LOG.info("CHARM CLIENTTEST after clicking {}: view {}, {} seals, focus on {}", what, field(ctx, "view"), workingSize(ctx),
                ctx.computeOnClient(mc -> describe(mc.gui.screen(), mc.gui.screen().getFocused())));
    }

    /** Sends a click straight to the screen, skipping the mouse, to tell input problems from screen problems. */
    private static boolean directClick(ClientGameTestContext ctx, int guiX, int guiY, String what) {
        boolean handled = ctx.computeOnClient(mc -> mc.gui.screen().mouseClicked(
                new MouseButtonEvent(guiX + 0.5, guiY + 0.5, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false));
        ctx.runOnClient(mc -> mc.gui.screen().mouseReleased(new MouseButtonEvent(guiX + 0.5, guiY + 0.5, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0))));
        ctx.waitTicks(2);
        LOG.info("CHARM CLIENTTEST sent a click on {} straight to the screen: handled {}, view {}, {} seals", what, handled,
                field(ctx, "view"), workingSize(ctx));
        return handled;
    }

    private static String describe(Screen screen, GuiEventListener child) {
        if (child == null) return "nothing";
        String name = child.getClass().getSimpleName();
        for (Class<?> c = screen.getClass(); c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                try {
                    f.setAccessible(true);
                    if (f.get(screen) == child) return name + " (" + f.getName() + ")";
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return name;
    }

    private static boolean check(ClientGameTestContext ctx, boolean ok, String what) {
        if (ok) {
            LOG.info("CHARM CLIENTTEST ok: {}", what);
            return true;
        }
        LOG.error("CHARM CLIENTTEST FAIL: {}", what);
        failures.add(what);
        return false;
    }

    private static final Identifier MAX_HEALTH = Identifier.withDefaultNamespace("max_health");
    private static final Identifier LUCK = Identifier.withDefaultNamespace("luck");
    private static final Identifier MOVEMENT_SPEED = Identifier.withDefaultNamespace("movement_speed");
    private static final Identifier WATER_MOVEMENT = Identifier.withDefaultNamespace("water_movement_efficiency");

    private static boolean lit(ClientGameTestContext ctx, AbstractWidget chip) {
        return ctx.computeOnClient(mc -> {
            try {
                Field f = chip.getClass().getDeclaredField("lit");
                f.setAccessible(true);
                return f.getBoolean(chip);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("The preset chip has no field lit", e);
            }
        });
    }

    private static SealProfile clientProfile(ClientGameTestContext ctx) {
        return ctx.computeOnClient(mc -> {
            if (!(mc.gui.screen() instanceof SealingScreen screen)) throw new AssertionError("The charm's screen isn't open: " + mc.gui.screen());
            return screen.getMenu().profile();
        });
    }

    private static String buttonText(ClientGameTestContext ctx, String name) {
        AbstractWidget w = widget(ctx, name);
        return ctx.computeOnClient(mc -> w.getMessage().getString());
    }

    @SuppressWarnings("unchecked")
    private static Map<Identifier, SealEntry> working(net.minecraft.client.Minecraft mc) {
        try {
            Field f = SealingScreen.class.getDeclaredField("working");
            f.setAccessible(true);
            return (Map<Identifier, SealEntry>) f.get(mc.gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("The screen has no field working", e);
        }
    }

    private static Object call(net.minecraft.client.Minecraft mc, String method) {
        try {
            Method m = SealingScreen.class.getDeclaredMethod(method);
            m.setAccessible(true);
            return m.invoke(mc.gui.screen());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("The screen has no method " + method, e);
        }
    }

    private static int workingSize(ClientGameTestContext ctx) {
        return ((Map<?, ?>) field(ctx, "working")).size();
    }

    private static AbstractWidget widget(ClientGameTestContext ctx, String name) {
        return (AbstractWidget) field(ctx, name);
    }

    private static Object field(ClientGameTestContext ctx, String name) {
        return ctx.computeOnClient(mc -> fieldOf(mc, name));
    }

    private static Object fieldOf(net.minecraft.client.Minecraft mc, String name) {
        Screen screen = mc.gui.screen();
        if (!(screen instanceof SealingScreen)) throw new AssertionError("The charm's screen isn't open: " + screen);
        try {
            Field f = SealingScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("The screen has no field " + name, e);
        }
    }
}
