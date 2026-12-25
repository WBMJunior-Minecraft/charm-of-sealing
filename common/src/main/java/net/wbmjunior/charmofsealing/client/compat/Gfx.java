package net.wbmjunior.charmofsealing.client.compat;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The drawing calls the screen uses, with the names 26.x gives them. On 1.21.1 they draw straight
 * onto GuiGraphics, so the screen code can stay the same as on the main branch.
 */
public final class Gfx {
    private final GuiGraphics g;

    public Gfx(GuiGraphics g) {
        this.g = g;
    }

    public void text(Font font, Component text, int x, int y, int colour, boolean shadow) {
        g.drawString(font, text, x, y, colour, shadow);
    }

    public void text(Font font, String text, int x, int y, int colour, boolean shadow) {
        g.drawString(font, text, x, y, colour, shadow);
    }

    public void text(Font font, FormattedCharSequence text, int x, int y, int colour, boolean shadow) {
        g.drawString(font, text, x, y, colour, shadow);
    }

    public void fill(int x1, int y1, int x2, int y2, int colour) {
        g.fill(x1, y1, x2, y2, colour);
    }

    public void outline(int x, int y, int width, int height, int colour) {
        g.renderOutline(x, y, width, height, colour);
    }

    public void enableScissor(int x1, int y1, int x2, int y2) {
        g.enableScissor(x1, y1, x2, y2);
    }

    public void disableScissor() {
        g.disableScissor();
    }

    /** Hands the tooltip to the open screen, which draws it last. Widgets draw with a Gfx of their own, so it can't be kept here. */
    public void setTooltipForNextFrame(Font font, List<FormattedCharSequence> lines, int x, int y) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen != null) screen.setTooltipForNextRenderPass(lines);
    }
}
