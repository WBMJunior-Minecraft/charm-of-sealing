package net.wbmjunior.charmofsealing.clienttest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoader;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.screen.SealingScreen;
import net.wbmjunior.charmofsealing.compat.CuriosAccess;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.item.CharmOfSealingItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Plays through the charm's screen in a real NeoForge client: makes a world, right-clicks the charm, and uses
 * its screen with real key presses and clicks, sent to the window by xdotool. It lives in its own source set,
 * so it never ships in the mod's jar. CI runs it with ./gradlew :neoforge:runClientTest under a virtual display.
 */
@Mod(value = "charmofsealing_clienttest", dist = Dist.CLIENT)
public final class NeoForgeScreenTest {
    private static final Logger LOG = LoggerFactory.getLogger("Charm of Sealing screen test");
    private static final ResourceLocation SPEED = ResourceLocation.withDefaultNamespace("movement_speed");
    private static final int ROW_H = 14;
    private final List<String> failures = new ArrayList<>();
    private int step, wait, ticks, stuck, passed, frames, framesSeen;
    private String window;
    private boolean started;

    public NeoForgeScreenTest() {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> tick(Minecraft.getInstance()));
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post.class, e -> frames++);
    }

    private void tick(Minecraft mc) {
        ticks++;
        if (step == 99) return;
        // The game reads the mouse and keyboard once per frame. After a hiccup, like taking a screenshot, it runs up
        // to ten ticks in one frame, so a wait counts one tick per frame, and only once the input has been sent.
        if (UNSENT.get() > 0 || frames == framesSeen) return;
        framesSeen = frames;
        if (wait > 0) { wait--; return; }
        int before = step;
        try {
            run(mc);
        } catch (Throwable t) {
            LOG.error("CHARM CLIENTTEST step {} threw", step, t);
            check(false, "step " + step + " threw " + t);
            finish(mc);
        }
        stuck = step == before ? stuck + 1 : 0;
        if (stuck > 20 * 90) { check(false, "stuck at step " + step + ", screen " + ClientCompat.screen(mc)); finish(mc); }
    }

    private void next(int waitTicks) { step++; wait = waitTicks; }

    private void run(Minecraft mc) throws Exception {
        Screen s = ClientCompat.screen(mc);
        switch (step) {
            case 0 -> {
                if (ClientCompat.overlay(mc) != null || s == null) return;
                if (!started) {
                    LOG.info("CHARM CLIENTTEST Minecraft {}, NeoForge {}, Charm of Sealing {} from {}", v("minecraft"), v("neoforge"), v("charmofsealing"),
                            ModList.get().getModFileById("charmofsealing").getFile().getFilePath());
                    // Another mod's warning (Curios has one) also puts a screen before the title screen; only this mod's count.
                    List<ModLoadingIssue> issues = ModLoader.getLoadingIssues();
                    issues.forEach(i -> LOG.info("CHARM CLIENTTEST loading issue: {}", i));
                    check(issues.stream().noneMatch(i -> i.affectedMod() != null && i.affectedMod().getModId().equals("charmofsealing")),
                            "the mod loads without errors or warnings");
                }
                started = true;
                if (!(s instanceof TitleScreen)) { shot("0-first-screen"); ClientCompat.setScreen(mc, new TitleScreen()); return; }
                // The window can take a moment to show up.
                window = sh("xdotool", "search", "--onlyvisible", "--name", "Minecraft").lines().findFirst().orElse(null);
                if (window == null) {
                    if (ticks % 200 < 21) LOG.info("CHARM CLIENTTEST no window yet among:\n{}", sh("xwininfo", "-root", "-tree"));
                    wait = 20;
                    stuck += 20;
                    return;
                }
                sh("xdotool", "windowfocus", window);
                ClientCompat.createWorld(mc, s);
                next(20);
            }
            case 1 -> {
                if (mc.player == null || mc.level == null || s != null || mc.getSingleplayerServer() == null) {
                    if (s != null && ticks % 100 == 0) LOG.info("CHARM CLIENTTEST waiting at {}", s.getClass().getSimpleName());
                    return;
                }
                server(mc, p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CharmOfSealing.charm.get())));
                next(60);
            }
            case 2 -> {
                // A real right-click with the charm in hand.
                sh("xdotool", "mousedown", "3"); Thread.sleep(80); sh("xdotool", "mouseup", "3");
                next(15);
            }
            case 3 -> {
                if (!check(s instanceof SealingScreen, "right-clicking the charm opens its screen")) {
                    server(mc, p -> CharmOfSealingItem.openMenu(p, InteractionHand.MAIN_HAND));
                }
                next(15);
            }
            case 4 -> { if (!(s instanceof SealingScreen)) return; shot("1-open"); clickOn(mc, "addButton"); next(8); }
            case 5 -> {
                check("PICK".equals(f(s, "view").toString()), "clicking + Add a seal opens the stat picker");
                shot("2-picker");
                AbstractWidget list = w(s, "pickList");
                click(mc, list.getX() + 20, list.getY() + 1 + ROW_H + ROW_H / 2);
                next(8);
            }
            case 6 -> {
                if (!check(working(s).size() == 1, "clicking a stat in the picker adds a seal")) { key("Escape"); }
                next(8);
            }
            case 7 -> {
                AbstractWidget list = w(s, "sealList");
                click(mc, list.getX() + 20, list.getY() + 1 + ROW_H / 2);
                next(8);
            }
            case 8 -> {
                check(f(s, "selected") != null, "clicking a seal in the list selects it");
                shot("3-seal");
                later(() -> { sh("xdotool", "key", "Escape"); Thread.sleep(150); sh("xdotool", "key", "Delete"); });
                next(12);
            }
            case 9 -> {
                check(working(s).isEmpty(), "Delete removes the selected seal");
                key("ctrl+f");
                next(8);
            }
            case 10 -> { check("PICK".equals(f(s, "view").toString()), "Ctrl+F opens the stat picker"); type("movement_speed"); next(8); }
            case 11 -> { shot("4-search"); key("Return"); next(8); }
            case 12 -> {
                check(working(s).containsKey(SPEED), "typing a stat's name and Enter adds it (" + working(s).keySet() + ")");
                if (!s.getFocused().equals(f(s, "ceilingBox"))) { LOG.info("CHARM CLIENTTEST focus on {}", s.getFocused()); key("Return"); }
                next(8);
            }
            case 13 -> {
                check(s.getFocused() == f(s, "ceilingBox"), "the seal's limit box has the keyboard");
                key("ctrl+a"); type("0.05");
                next(8);
            }
            case 14 -> { shot("5-limit"); key("Escape"); next(8); }
            case 15 -> {
                check(s instanceof SealingScreen, "Escape in the limit box leaves the box, not the screen");
                check(s.getFocused() == f(s, "sealList"), "Escape goes back to the list");
                check(SealEntry.ofCeiling(0.05).equals(working(s).get(SPEED)), "the typed limit is on the seal (" + working(s).get(SPEED) + ")");
                key("ctrl+s");
                next(15);
            }
            case 16 -> {
                check(((SealingScreen) s).getMenu().profile().seals().containsKey(SPEED), "Ctrl+S saves the seal on the charm");
                near(speed(mc), 0.1, "the seal does nothing while the charm is off");
                clickOn(mc, "toggleButton");
                next(20);
            }
            case 17 -> {
                shot("6-on");
                check(((SealingScreen) s).getMenu().profile().active(), "clicking Turn on switches the charm on");
                near(speed(mc), 0.05, "the server holds movement speed at the limit");
                near(mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.05, "the client knows the sealed speed");
                key("Escape");
                next(10);
            }
            case 18 -> {
                check(s == null, "Escape closes the screen");
                sh("xdotool", "mousedown", "3"); Thread.sleep(80); sh("xdotool", "mouseup", "3");
                next(15);
            }
            case 19 -> {
                if (!check(s instanceof SealingScreen, "the charm opens again")) { finish(mc); return; }
                key("Down");
                next(8);
            }
            case 20 -> { check(f(s, "selected") != null, "the down arrow selects a seal"); key("Return"); next(8); }
            case 21 -> { check(s.getFocused() == f(s, "ceilingBox"), "Enter on a seal goes to its limit"); clickOn(mc, "toggleButton"); next(20); }
            case 22 -> {
                check(!((SealingScreen) s).getMenu().profile().active(), "clicking Turn off switches the charm off");
                near(speed(mc), 0.1, "movement speed comes back");
                double real = server2(mc, p -> p.getAttributeValue(Attributes.ATTACK_DAMAGE));
                LOG.info("CHARM CLIENTTEST attack damage on the server {}", real);
                AbstractWidget chip = (AbstractWidget) ((List<?>) f(s, "presetChips")).get(0);
                click(mc, chip.getX() + chip.getWidth() / 2, chip.getY() + chip.getHeight() / 2);
                next(8);
            }
            case 23 -> {
                check(working(s).size() >= 2 && SealEntry.ofCeiling(0.05).equals(working(s).get(SPEED)), "the Swimming preset adds its stats and keeps the speed seal (" + working(s).size() + " seals)");
                shot("7-preset");
                clickOn(mc, "saveButton");
                next(15);
            }
            case 24 -> {
                check(((SealingScreen) s).getMenu().profile().seals().size() >= 2, "clicking Save saves the preset");
                key("Escape");
                if (!ModList.get().isLoaded("curios")) { LOG.info("CHARM CLIENTTEST Curios not installed, skipping the charm slot"); finish(mc); return; }
                LOG.info("CHARM CLIENTTEST Curios found");
                server(mc, p -> {
                    ItemStack worn = p.getMainHandItem().copy();
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    CharmOfSealingItem.setProfile(worn, CharmOfSealingItem.profile(worn).withActive(true));
                    var slot = CuriosAccess.slots(p).stream().filter(c -> c.type().equals("charm")).findFirst();
                    if (slot.isPresent()) slot.get().set(worn);
                });
                next(20);
            }
            case 25 -> {
                near(speed(mc), 0.05, "a charm worn in the Curios charm slot seals");
                near(mc.player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.05, "and the client knows");
                key("e");
                next(20);
            }
            case 26 -> { shot("8-worn"); check(s != null, "the inventory opens with the charm worn"); finish(mc); }
            default -> { }
        }
    }

    private void finish(Minecraft mc) {
        step = 99;
        LOG.info(failures.isEmpty() ? "CHARM CLIENTTEST PASSED ({} checks)" : "CHARM CLIENTTEST FAILED ({} passed): " + failures, passed);
        mc.stop();
    }

    private boolean check(boolean ok, String what) {
        if (ok) { passed++; LOG.info("CHARM CLIENTTEST ok: {}", what); } else { failures.add(what); LOG.error("CHARM CLIENTTEST FAIL: {}", what); }
        return ok;
    }

    private void near(double is, double want, String what) { check(Math.abs(is - want) < 1e-6, what + " (" + is + ")"); }
    private static double speed(Minecraft mc) { return server2(mc, p -> p.getAttributeValue(Attributes.MOVEMENT_SPEED)); }
    private static String v(String mod) { return ModList.get().getModContainerById(mod).orElseThrow().getModInfo().getVersion().toString(); }

    private void clickOn(Minecraft mc, String name) throws Exception {
        AbstractWidget b = w(ClientCompat.screen(mc), name);
        click(mc, b.getX() + b.getWidth() / 2, b.getY() + b.getHeight() / 2);
    }

    private void click(Minecraft mc, int x, int y) throws Exception {
        var win = mc.getWindow();
        long px = Math.round((x + 0.5) * win.getScreenWidth() / win.getGuiScaledWidth());
        long py = Math.round((y + 0.5) * win.getScreenHeight() / win.getGuiScaledHeight());
        sh("xdotool", "mousemove", "--window", window, "" + px, "" + py);
        // The game handles input between ticks, so press from another thread after it has seen the move.
        later(() -> { sh("xdotool", "mousedown", "1"); Thread.sleep(70); sh("xdotool", "mouseup", "1"); });
    }

    private void key(String keys) { later(() -> sh("xdotool", "key", "--delay", "60", keys)); }
    private void type(String text) { later(() -> { Thread.sleep(120); sh("xdotool", "type", "--delay", "25", text); }); wait += 12; }

    private interface Job { void run() throws Exception; }
    private static final java.util.concurrent.ExecutorService INPUT = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "input"); t.setDaemon(true); return t; });
    private static final AtomicInteger UNSENT = new AtomicInteger();
    private static void later(Job job) {
        UNSENT.incrementAndGet();
        INPUT.submit(() -> {
            try { Thread.sleep(80); job.run(); } catch (Exception e) { LOG.error("CHARM CLIENTTEST input", e); } finally { UNSENT.decrementAndGet(); }
        });
    }

    private static void shot(String name) { try { sh("import", "-window", "root", Path.of("shot-" + name + ".png").toAbsolutePath().toString()); } catch (Exception e) { LOG.warn("no screenshot {}", name, e); } }

    private static String sh(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        p.waitFor();
        return out;
    }

    private static AbstractWidget w(Screen s, String name) throws Exception { return (AbstractWidget) f(s, name); }
    private static Map<?, ?> working(Screen s) throws Exception { return (Map<?, ?>) f(s, "working"); }
    private static Object f(Screen s, String name) throws Exception {
        if (!(s instanceof SealingScreen)) throw new AssertionError("the charm's screen isn't open: " + s);
        Field f = SealingScreen.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(s);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> a) { server2(mc, p -> { a.accept(p); return null; }); }
    private static <T> T server2(Minecraft mc, Function<ServerPlayer, T> fn) {
        var server = mc.getSingleplayerServer();
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> fn.apply(server.getPlayerList().getPlayers().get(0)), server).join();
    }
}
