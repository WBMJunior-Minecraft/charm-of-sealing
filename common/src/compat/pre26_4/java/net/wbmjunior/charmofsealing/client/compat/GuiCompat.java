package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;

/** Widget calls that changed in 26.4. This copy is for 26.1 to 26.3. */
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
}
