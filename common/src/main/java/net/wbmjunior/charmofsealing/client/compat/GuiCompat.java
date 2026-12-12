package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;

/** Widget calls that differ between versions. This copy is for 1.21.1. */
public final class GuiCompat {
    private GuiCompat() {}

    public static void setVisible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    public static boolean isVisible(AbstractWidget widget) {
        return widget.visible;
    }

    public static boolean isHighlighted(AbstractWidget widget) {
        return widget.isHoveredOrFocused();
    }

    /** Whether a click is the left mouse button. GLFW's numbering, where the left button is 0. */
    public static boolean isLeftClick(MouseButtonEvent event) {
        return event.button() == 0;
    }

    public static boolean keyPressed(EditBox box, KeyEvent event) {
        return box.keyPressed(event.key(), event.scancode(), event.modifiers());
    }
}
