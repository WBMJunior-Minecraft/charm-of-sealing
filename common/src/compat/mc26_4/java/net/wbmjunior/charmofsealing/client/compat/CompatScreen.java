package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A screen with drawing hooks: drawBackground runs after the dimmed background and before the
 * widgets, drawForeground after the widgets. This copy is for 26.4 and later.
 */
public abstract class CompatScreen extends Screen {
    protected CompatScreen(Component title) {
        super(title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        super.extractBackground(g);
        drawBackground(g, g.mouseX(), g.mouseY());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        drawForeground(g, g.mouseX(), g.mouseY());
    }

    protected abstract void drawBackground(GuiGraphicsExtractor g, int mouseX, int mouseY);

    protected abstract void drawForeground(GuiGraphicsExtractor g, int mouseX, int mouseY);
}
