package net.wbmjunior.charmofsealing.client.compat;

import net.minecraft.client.gui.components.AbstractWidget;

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
}
