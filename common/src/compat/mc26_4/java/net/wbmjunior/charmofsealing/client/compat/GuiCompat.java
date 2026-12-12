package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;

/** Widget calls that changed in 26.4. This copy is for 26.4 and later. */
public final class GuiCompat {
    private GuiCompat() {}

    public static void setVisible(AbstractWidget widget, boolean visible) {
        widget.setVisible(visible);
    }

    public static boolean isVisible(AbstractWidget widget) {
        return widget.isVisible();
    }

    public static boolean isHighlighted(AbstractWidget widget) {
        return widget.isHighlighted();
    }

    /** Whether a click is the left mouse button. 26.4 numbers mouse buttons from 1, so the left button is no longer 0. */
    public static boolean isLeftClick(MouseButtonEvent event) {
        return event.isLeftMouse();
    }
}
