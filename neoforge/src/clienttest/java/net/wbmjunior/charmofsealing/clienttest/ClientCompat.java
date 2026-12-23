package net.wbmjunior.charmofsealing.clienttest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The few client calls that moved between 26.1 and 26.2. */
final class ClientCompat {
    static Screen screen(Minecraft mc) { return (Screen) get(mc, "screen", "screen"); }
    static Object overlay(Minecraft mc) { return get(mc, "getOverlay", "overlay"); }

    private static Object get(Minecraft mc, String old, String now) {
        try {
            try { return mc.gui.getClass().getMethod(now).invoke(mc.gui); } catch (NoSuchMethodException e) { }
            try { return Minecraft.class.getMethod(old).invoke(mc); } catch (NoSuchMethodException e) { }
            return Minecraft.class.getField(old).get(mc);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    static void setScreen(Minecraft mc, Screen s) {
        try {
            try { mc.gui.getClass().getMethod("setScreen", Screen.class).invoke(mc.gui, s); }
            catch (NoSuchMethodException e) { Minecraft.class.getMethod("setScreen", Screen.class).invoke(mc, s); }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    static void createWorld(Minecraft mc, Screen from) {
        mc.createWorldOpenFlows().createFreshLevel("charm-clienttest", new LevelSettings("charm-clienttest", GameType.SURVIVAL,
                new LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(1L, false, false), WorldPresets::createNormalWorldDimensions, from);
    }
}
