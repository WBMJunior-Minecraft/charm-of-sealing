package net.wbmjunior.charmofsealing.clienttest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.InteractionHand;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Opens the charm's screen in a real client and uses it the way a player would: real mouse moves and
 * clicks, not calls into the screen. Checks that "+ Add a seal" opens the picker and that clicking a
 * stat there adds a seal for it. Screenshots of each step land in the run's screenshots folder.
 */
public class SealingScreenClientTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("Charm of Sealing screen test");
    private static final int ROW_H = 14;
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

            ctx.runOnClient(mc -> mc.gui.setScreen(null));
            ctx.waitTicks(2);
        }
        if (!failures.isEmpty()) throw new AssertionError("Charm of Sealing screen test failed: " + failures);
        LOG.info("CHARM CLIENTTEST PASSED");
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

    private static int workingSize(ClientGameTestContext ctx) {
        return ((Map<?, ?>) field(ctx, "working")).size();
    }

    private static AbstractWidget widget(ClientGameTestContext ctx, String name) {
        return (AbstractWidget) field(ctx, name);
    }

    private static Object field(ClientGameTestContext ctx, String name) {
        return ctx.computeOnClient(mc -> {
            Screen screen = mc.gui.screen();
            if (!(screen instanceof SealingScreen)) throw new AssertionError("The charm's screen isn't open: " + screen);
            try {
                Field f = SealingScreen.class.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(screen);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("The screen has no field " + name, e);
            }
        });
    }
}
