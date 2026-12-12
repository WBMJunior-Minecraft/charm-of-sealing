package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** A widget that draws itself. This copy is for 26.4 and later, where the mouse position is on the extractor. */
public abstract class CompatWidget extends AbstractWidget {
    protected CompatWidget(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected final void extractWidgetRenderState(GuiGraphicsExtractor g) {
        draw(g, g.mouseX(), g.mouseY());
    }

    protected abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY);
}
