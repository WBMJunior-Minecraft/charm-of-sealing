package net.wbmjunior.charmofsealing.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.wbmjunior.charmofsealing.client.compat.CompatButton;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;

/** A flat toggle button for filters and modes. Lit means selected. */
final class ChipButton extends CompatButton {
    private static final int FILL_LIT = 0xFF4A3D1F;
    private static final int FILL_UNLIT = 0xFF222222;
    private static final int OUTLINE_HOVER = SealingScreen.COL_DIM;
    boolean lit;

    ChipButton(int x, int y, int width, int height, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress);
    }

    @Override
    protected void drawButton(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.fill(getX(), getY(), getX() + width, getY() + height, lit ? FILL_LIT : FILL_UNLIT);
        int outline = lit ? SealingScreen.COL_BRASS
                : (GuiCompat.isHighlighted(this) && active ? OUTLINE_HOVER : SealingScreen.COL_RULE);
        g.outline(getX(), getY(), width, height, outline);
        int text = !active ? SealingScreen.COL_MUTED : (lit ? SealingScreen.COL_BRASS : SealingScreen.COL_DIM);
        Font font = Minecraft.getInstance().font;
        String label = font.plainSubstrByWidth(getMessage().getString(), width - 6);
        g.text(font, label, getX() + (width - font.width(label)) / 2, getY() + (height - 8) / 2, text, false);
    }
}
