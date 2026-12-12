package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button that draws itself. This copy is for 1.21.1. */
public abstract class CompatButton extends Button {
    protected CompatButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected final void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawButton(new Gfx(g), mouseX, mouseY);
    }

    protected abstract void drawButton(Gfx g, int mouseX, int mouseY);
}
