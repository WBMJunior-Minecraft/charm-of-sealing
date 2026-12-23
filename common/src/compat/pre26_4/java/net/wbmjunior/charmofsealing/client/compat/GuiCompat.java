package net.wbmjunior.charmofsealing.client.compat;

import com.mojang.blaze3d.platform.InputConstants;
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

    /** Whether a click is the left mouse button, which is 0 up to 26.2 and 1 from 26.3 on. */
    public static boolean isLeftClick(MouseButtonEvent event) {
        return event.button() == InputConstants.MOUSE_BUTTON_LEFT;
    }
}
