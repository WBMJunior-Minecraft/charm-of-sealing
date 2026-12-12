package net.wbmjunior.charmofsealing.client.compat;

import org.lwjgl.glfw.GLFW;

/** 26.x hands widgets a key press as one event. On 1.21.1 it comes as three numbers, gathered here. */
public record KeyEvent(int key, int scancode, int modifiers) {
    public boolean hasControlDown() {
        return (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
    }
}
