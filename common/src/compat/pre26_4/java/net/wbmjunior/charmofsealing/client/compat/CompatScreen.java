package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A screen with drawing hooks: drawBackground runs after the dimmed background and before the
 * widgets, drawForeground after the widgets. This copy is for 26.1 to 26.3.
 */
public abstract class CompatScreen extends Screen {
    protected CompatScreen(Component title) {
        super(title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        drawBackground(g, mouseX, mouseY);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        drawForeground(g, mouseX, mouseY);
    }

    protected abstract void drawBackground(GuiGraphicsExtractor g, int mouseX, int mouseY);

    protected abstract void drawForeground(GuiGraphicsExtractor g, int mouseX, int mouseY);
}
