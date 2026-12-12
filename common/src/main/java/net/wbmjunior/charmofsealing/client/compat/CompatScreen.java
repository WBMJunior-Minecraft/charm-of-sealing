package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A screen with drawing hooks: drawBackground runs after the dimmed background and before the
 * widgets, drawForeground after the widgets. This copy is for 1.21.1, and it also turns the old
 * mouse and key calls into 26.x-style events.
 */
public abstract class CompatScreen extends Screen {
    private Gfx frame;

    protected CompatScreen(Component title) {
        super(title);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        drawBackground(gfx(g), mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Gfx gfx = gfx(g);
        drawForeground(gfx, mouseX, mouseY);
        gfx.drawTooltip(font);
        frame = null;
    }

    private Gfx gfx(GuiGraphics g) {
        if (frame == null || frame.graphics() != g) frame = new Gfx(g);
        return frame;
    }

    protected abstract void drawBackground(Gfx g, int mouseX, int mouseY);

    protected abstract void drawForeground(Gfx g, int mouseX, int mouseY);

    @Override
    public final boolean mouseClicked(double x, double y, int button) {
        return mouseClicked(new MouseButtonEvent(x, y, button), false);
    }

    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return super.mouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public final boolean keyPressed(int key, int scancode, int modifiers) {
        return keyPressed(new KeyEvent(key, scancode, modifiers));
    }

    public boolean keyPressed(KeyEvent event) {
        return super.keyPressed(event.key(), event.scancode(), event.modifiers());
    }
}
