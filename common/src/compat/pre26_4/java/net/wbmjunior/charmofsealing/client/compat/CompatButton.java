package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button that draws itself. This copy is for 26.1 to 26.3, where drawing gets the mouse position. */
public abstract class CompatButton extends Button {
    protected CompatButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected final void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        drawButton(g, mouseX, mouseY);
    }

    protected abstract void drawButton(GuiGraphicsExtractor g, int mouseX, int mouseY);
}
