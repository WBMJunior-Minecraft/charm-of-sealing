package net.wbmjunior.charmofsealing.clienttest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The client calls that later versions moved, kept apart so the test itself matches the 26.x one. */
final class ClientCompat {
    static Screen screen(Minecraft mc) { return mc.screen; }
    static Object overlay(Minecraft mc) { return mc.getOverlay(); }
    static void setScreen(Minecraft mc, Screen s) { mc.setScreen(s); }
    static void createWorld(Minecraft mc, Screen from) {
        mc.createWorldOpenFlows().createFreshLevel("charm-clienttest", new LevelSettings("charm-clienttest", GameType.SURVIVAL, false, Difficulty.PEACEFUL,
                true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(1L, false, false), WorldPresets::createNormalWorldDimensions, from);
    }
}
