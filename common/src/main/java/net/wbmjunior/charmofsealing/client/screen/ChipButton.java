package net.wbmjunior.charmofsealing.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.wbmjunior.charmofsealing.client.compat.CompatButton;
import net.wbmjunior.charmofsealing.client.compat.Gfx;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;
import net.wbmjunior.charmofsealing.client.compat.KeyEvent;
import net.wbmjunior.charmofsealing.client.compat.MouseButtonEvent;

/**
 * The screen's flat button. Lit means selected or on; the accent colour is brass unless set otherwise
 * (green for the charm's on switch). A light outline shows where the mouse or keyboard focus is.
 */
final class ChipButton extends CompatButton {
    private static final int FILL_UNLIT = 0xFF222222;
    private static final int FILL_HOVER = 0xFF2E2E2E;
    boolean lit;
    private int accent = SealingScreen.COL_BRASS;
    private int litFill = 0xFF4A3D1F;

    ChipButton(int x, int y, int width, int height, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress);
    }

    ChipButton accent(int colour, int fill) {
        this.accent = colour;
        this.litFill = fill;
        return this;
    }

    /** The width a label needs, with room on both sides. */
    static int widthFor(Font font, Component label) {
        return font.width(label) + 12;
    }

    @Override
    protected void drawButton(Gfx g, int mouseX, int mouseY) {
        boolean highlighted = GuiCompat.isHighlighted(this) && active;
        g.fill(getX(), getY(), getX() + width, getY() + height, lit ? litFill : (highlighted ? FILL_HOVER : FILL_UNLIT));
        int outline = highlighted ? SealingScreen.COL_TEXT : (lit ? accent : SealingScreen.COL_RULE);
        g.outline(getX(), getY(), width, height, outline);
        int text = !active ? SealingScreen.COL_MUTED : (lit ? accent : SealingScreen.COL_TEXT);
        Font font = Minecraft.getInstance().font;
        String label = font.plainSubstrByWidth(getMessage().getString(), width - 6);
        g.text(font, label, getX() + (width - font.width(label)) / 2, getY() + (height - 8) / 2, text, false);
    }
}
